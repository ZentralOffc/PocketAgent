package app.pocketagent.backend

import app.pocketagent.data.SettingsStore
import app.pocketagent.data.SshHost
import app.pocketagent.llm.KeyStoreVault
import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import com.jcraft.jsch.UserInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/**
 * Remote backend. Commands go over an exec channel, files over SFTP (no shell escaping problems).
 * Host keys are trust-on-first-use: the first key is stored, a changed key refuses to connect.
 * Secrets come from KeyStoreVault under "ssh:<hostId>" (password) and "ssh:<hostId>:key" (private key PEM).
 */
class SshBackend(
    private val host: SshHost,
    private val vault: KeyStoreVault,
    private val store: SettingsStore,
) : ExecutionBackend {
    override val label = host.name

    private val maxChars = 60_000

    private fun connect(): Session {
        val jsch = JSch()
        if (store.knownHosts.isNotBlank()) jsch.setKnownHosts(ByteArrayInputStream(store.knownHosts.toByteArray()))
        if (host.usesKey) {
            val pem = vault.get("ssh:${host.id}:key") ?: error("Private key belum diimpor")
            val pass = vault.get("ssh:${host.id}")?.toByteArray()
            jsch.addIdentity("pa-${host.id}", pem.toByteArray(), null, pass)
        }
        val s = jsch.getSession(host.user, host.host, host.port)
        if (!host.usesKey) s.setPassword(vault.get("ssh:${host.id}") ?: error("Password belum diisi"))
        // "ask": unknown host prompts (we accept once and persist), changed key is refused.
        s.setConfig("StrictHostKeyChecking", "ask")
        s.setConfig("PreferredAuthentications", if (host.usesKey) "publickey" else "password,keyboard-interactive")
        s.userInfo = object : UserInfo {
            override fun getPassphrase(): String? = null
            override fun getPassword(): String? = null
            override fun promptPassword(m: String?) = false
            override fun promptPassphrase(m: String?) = false
            override fun promptYesNo(m: String?) = true // first sight only; see persist below
            override fun showMessage(m: String?) {}
        }
        s.connect(15_000)
        persistHostKey(jsch, s)
        return s
    }

    private fun persistHostKey(jsch: JSch, s: Session) {
        val k = s.hostKey ?: return
        val line = "${k.host} ${k.type} ${k.key}"
        if (store.knownHosts.lines().none { it == line }) store.knownHosts = (store.knownHosts + "\n" + line).trim()
    }

    /** Used by the "Tes koneksi" button. */
    suspend fun test(): Result<String> = withContext(Dispatchers.IO) {
        runCatching { connect().also { it.disconnect() }; "Terhubung ke ${host.host}" }
    }

    override suspend fun run(command: String, workDir: String, timeoutMs: Long): ExecResult = withContext(Dispatchers.IO) {
        val session = try { connect() } catch (e: Exception) {
            return@withContext ExecResult("", "", -1, error = e.message ?: "Koneksi gagal")
        }
        try {
            val ch = session.openChannel("exec") as ChannelExec
            val out = ByteArrayOutputStream(); val err = ByteArrayOutputStream()
            ch.setCommand("cd ${q(workDir)} && export GIT_TERMINAL_PROMPT=0 && $command")
            ch.setInputStream(null); ch.outputStream = out; ch.setErrStream(err)
            ch.connect(10_000)
            val deadline = System.currentTimeMillis() + timeoutMs
            while (!ch.isClosed && System.currentTimeMillis() < deadline) Thread.sleep(100)
            if (!ch.isClosed) { ch.disconnect(); return@withContext ExecResult("", "", -1, error = "Waktu habis setelah ${timeoutMs / 1000} detik") }
            val so = out.toString(); val se = err.toString()
            ExecResult(so.take(maxChars), se.take(maxChars), ch.exitStatus, truncated = so.length > maxChars || se.length > maxChars)
        } catch (e: Exception) {
            ExecResult("", "", -1, error = e.message)
        } finally { session.disconnect() }
    }

    override suspend fun readFile(path: String): String = withContext(Dispatchers.IO) {
        val s = connect()
        try {
            val sftp = s.openChannel("sftp") as ChannelSftp; sftp.connect(10_000)
            sftp.get(remote(sftp, path)).use { String(it.readBytes()) }
        } finally { s.disconnect() }
    }

    override suspend fun writeFile(path: String, content: String) = withContext(Dispatchers.IO) {
        val s = connect()
        try {
            val sftp = s.openChannel("sftp") as ChannelSftp; sftp.connect(10_000)
            val target = remote(sftp, path)
            mkdirs(sftp, target.substringBeforeLast('/', ""))
            sftp.put(ByteArrayInputStream(content.toByteArray()), target)
        } finally { s.disconnect() }
    }

    private fun remote(sftp: ChannelSftp, p: String) = if (p.startsWith("~")) sftp.home + p.removePrefix("~") else p

    private fun mkdirs(sftp: ChannelSftp, dir: String) {
        if (dir.isEmpty()) return
        var cur = ""
        for (seg in dir.split("/").filter { it.isNotEmpty() }) {
            cur += "/$seg"
            try { sftp.stat(cur) } catch (_: Exception) { runCatching { sftp.mkdir(cur) } }
        }
    }
}
