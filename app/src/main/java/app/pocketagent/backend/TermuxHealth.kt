package app.pocketagent.backend

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

const val TERMUX_PKG = "com.termux"
const val TERMUX_PERMISSION = "com.termux.permission.RUN_COMMAND"

enum class HealthStep { Installed, Permission, ExternalApps, Workspace }

data class HealthState(val passed: Set<HealthStep>, val error: String? = null) {
    val current: HealthStep? get() = HealthStep.entries.firstOrNull { it !in passed }
    val ready get() = current == null
}

object TermuxHealth {
    fun installed(ctx: Context): Boolean = try {
        ctx.packageManager.getPackageInfo(TERMUX_PKG, 0); true
    } catch (_: PackageManager.NameNotFoundException) { false }

    /** RUN_COMMAND is a runtime ("dangerous") permission: request it with ActivityResultContracts.RequestPermission. */
    fun permissionGranted(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, TERMUX_PERMISSION) == PackageManager.PERMISSION_GRANTED

    /**
     * Probe by running a harmless command. If allow-external-apps is off, Termux rejects the intent
     * and the result carries an error. Workspace is checked by running `test -d`.
     */
    suspend fun check(ctx: Context, backend: TermuxLocalBackend, workspace: String): HealthState {
        val ok = mutableSetOf<HealthStep>()
        if (!installed(ctx)) return HealthState(ok)
        ok += HealthStep.Installed
        if (!permissionGranted(ctx)) return HealthState(ok)
        ok += HealthStep.Permission
        // Cold-starting Termux can take a while, so give the probe time.
        val ping = backend.run("echo pocketagent-ok", "~", timeoutMs = 25_000)
        if (!ping.ok || !ping.stdout.contains("pocketagent-ok")) {
            val why = ping.error ?: ping.stderr.lineSequence().firstOrNull { it.isNotBlank() }
                ?: "Termux membalas dengan exit ${ping.exitCode} tanpa keluaran yang diharapkan"
            return HealthState(ok, error = why)
        }
        ok += HealthStep.ExternalApps
        if (backend.run("test -d ${q(workspace)}", "~", timeoutMs = 8_000).ok) ok += HealthStep.Workspace
        return HealthState(ok)
    }
}
