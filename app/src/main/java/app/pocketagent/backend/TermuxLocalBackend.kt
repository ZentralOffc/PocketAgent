package app.pocketagent.backend

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import kotlin.coroutines.resume

private const val TERMUX_HOME = "/data/data/com.termux/files/home"
private const val TERMUX_BASH = "/data/data/com.termux/files/usr/bin/bash"
private const val ACTION_RUN = "com.termux.RUN_COMMAND"
private const val SERVICE = "com.termux.app.RunCommandService"

/**
 * Runs commands in Termux through the RUN_COMMAND intent and reads results back with a PendingIntent.
 *
 * Known limits (see PRD risks):
 *  - Result Bundles travel through Binder: keep stdout small. Large output is truncated here.
 *  - On Android 12+ the service start can be refused when PocketAgent is in the background.
 *    Keep the chat screen visible while a command runs, or surface [ExecResult.error].
 */
class TermuxLocalBackend(private val ctx: Context) : ExecutionBackend {
    override val label = "Termux"

    private val maxChars = 60_000

    override suspend fun run(command: String, workDir: String, timeoutMs: Long): ExecResult {
        if (!TermuxHealth.installed(ctx)) return failed("Termux tidak terpasang")
        if (!TermuxHealth.permissionGranted(ctx)) return failed("Izin RUN_COMMAND belum diberikan")

        val action = "app.pocketagent.TERMUX_RESULT." + UUID.randomUUID()
        // Termux can need many seconds to wake up after being idle, so short timeouts only cause false failures.
        val limit = maxOf(timeoutMs, 60_000L)
        val result = withTimeoutOrNull(limit) {
            suspendCancellableCoroutine<ExecResult> { cont ->
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(c: Context, i: Intent) {
                        runCatching { ctx.unregisterReceiver(this) }
                        if (cont.isActive) cont.resume(parse(i))
                    }
                }
                ContextCompat.registerReceiver(ctx, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
                cont.invokeOnCancellation { runCatching { ctx.unregisterReceiver(receiver) } }

                // Result intent must be mutable so Termux can attach the result Bundle.
                val flags = PendingIntent.FLAG_ONE_SHOT or
                    (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                val pending = PendingIntent.getBroadcast(
                    ctx, action.hashCode(), Intent(action).setPackage(ctx.packageName), flags,
                )
                val intent = Intent(ACTION_RUN).apply {
                    setClassName(TERMUX_PKG, SERVICE)
                    putExtra("com.termux.RUN_COMMAND_PATH", TERMUX_BASH)
                    putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-lc", command))
                    putExtra("com.termux.RUN_COMMAND_WORKDIR", resolve(workDir))
                    putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)
                    putExtra("com.termux.RUN_COMMAND_PENDING_INTENT", pending)
                }
                try {
                    ctx.startForegroundService(intent)
                } catch (e: Exception) {
                    runCatching { ctx.unregisterReceiver(receiver) }
                    if (cont.isActive) cont.resume(failed(e.message ?: e.javaClass.simpleName))
                }
            }
        }
        return result ?: failed("Waktu habis setelah ${limit / 1000} detik. Buka Termux sekali lalu coba lagi.")
    }

    override suspend fun readFile(path: String): String {
        val r = run("cat -- ${quote(path)}", "~")
        if (!r.ok) error(r.error ?: r.stderr.ifBlank { "Gagal membaca $path" })
        return r.stdout
    }

    override suspend fun writeFile(path: String, content: String) {
        // Base64 keeps quoting and newlines safe through the argument vector.
        val b64 = android.util.Base64.encodeToString(content.toByteArray(), android.util.Base64.NO_WRAP)
        val r = run("mkdir -p -- \"\$(dirname -- ${quote(path)})\" && echo '$b64' | base64 -d > ${quote(path)}", "~")
        if (!r.ok) error(r.error ?: r.stderr.ifBlank { "Gagal menulis $path" })
    }

    private fun parse(i: Intent): ExecResult {
        val b = i.getBundleExtra("result") ?: return failed("Termux tidak mengirim hasil")
        val out = b.getString("stdout").orEmpty()
        val err = b.getString("stderr").orEmpty()
        val termuxErr = b.getInt("err", -1)
        val hasCode = b.containsKey("exitCode")
        val code = b.getInt("exitCode", -1)
        val tooLong = out.length > maxChars || err.length > maxChars
        return ExecResult(
            stdout = out.take(maxChars),
            stderr = err.take(maxChars),
            exitCode = code,
            truncated = tooLong,
            // Termux uses err=-1 (unset) / 0 for success and other values for launch failures.
            error = when {
                termuxErr > 0 -> b.getString("errmsg") ?: "Termux error $termuxErr"
                !hasCode -> "Termux tidak mengirim exit code (err=$termuxErr, errmsg=${b.getString("errmsg")}, keys=${b.keySet().joinToString()})"
                else -> null
            },
        )
    }

    private fun resolve(dir: String) = when {
        dir == "~" -> TERMUX_HOME
        dir.startsWith("~/") -> TERMUX_HOME + dir.removePrefix("~")
        else -> dir
    }

    private fun quote(s: String) = q(s)
    private fun failed(msg: String) = ExecResult("", "", -1, error = msg)
}
