package app.pocketagent.github

import app.pocketagent.backend.ExecutionBackend
import kotlinx.coroutines.delay

/**
 * GitHub login through the gh CLI device flow (PRD section G).
 * Termux returns command output only when the command exits, and `gh auth login` blocks until the
 * user authorizes. So the login runs in the background writing to a log file, and we poll the log.
 * TODO: verify on a real device, especially gh's behaviour when stdin is not a TTY.
 */
class GithubAuth(private val backend: ExecutionBackend) {
    private val log = "~/.pocketagent/gh.log"

    suspend fun ghInstalled(): Boolean = backend.run("command -v gh", "~", 10_000).ok

    /** Termux package manager. On an SSH host the user installs gh themselves. */
    suspend fun installGh(): Boolean = backend.run("pkg install -y gh", "~", 300_000).ok

    /** Returns the logged-in login name, or null. */
    suspend fun currentLogin(): String? {
        val r = backend.run("gh api user --jq .login", "~", 20_000)
        return if (r.ok) r.stdout.trim().ifBlank { null } else null
    }

    /** Starts the flow and returns the 8-character code (XXXX-XXXX) once gh prints it. */
    suspend fun begin(): String? {
        val cmd = "mkdir -p ~/.pocketagent && rm -f $log && " +
            "GIT_TERMINAL_PROMPT=0 BROWSER=true nohup sh -c '(echo; sleep 900) | gh auth login --web -h github.com -p https' " +
            "> $log 2>&1 < /dev/null & echo started"
        if (!backend.run(cmd, "~", 15_000).ok) return null
        repeat(15) {
            delay(1_000)
            val out = backend.run("cat $log", "~", 8_000).stdout
            Regex("[A-Z0-9]{4}-[A-Z0-9]{4}").find(out)?.let { return it.value }
        }
        return null
    }

    /** Polls until the user finished in the browser. Returns the login or null on timeout. */
    suspend fun awaitLogin(timeoutMs: Long = 300_000): String? {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            delay(3_000)
            currentLogin()?.let { login ->
                backend.run("gh auth setup-git", "~", 15_000) // so `git push` uses the gh token
                return login
            }
        }
        return null
    }

    companion object { const val VERIFY_URL = "https://github.com/login/device" }
}
