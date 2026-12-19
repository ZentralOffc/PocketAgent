package app.pocketagent.backend

/** One way to run commands and touch files: Termux on this phone, or a remote host over SSH. */
interface ExecutionBackend {
    val label: String
    suspend fun run(command: String, workDir: String, timeoutMs: Long = 120_000): ExecResult
    suspend fun readFile(path: String): String
    suspend fun writeFile(path: String, content: String)
}

data class ExecResult(
    val stdout: String,
    val stderr: String,
    val exitCode: Int,
    /** True when output was cut to fit the Intent size limit. */
    val truncated: Boolean = false,
    /** Set when the command never ran (Termux missing, permission denied, timeout). */
    val error: String? = null,
) {
    val ok get() = error == null && exitCode == 0
}
