package app.pocketagent.agent

import app.pocketagent.backend.ExecutionBackend
import app.pocketagent.backend.q

/**
 * Co-authored-by is mandatory and has no switch anywhere (product decision, overrides the PRD's
 * "can be toggled").
 */
const val CO_AUTHOR_TRAILER = "Co-authored-by: PocketAgent <370044939+pocketagent-bot@users.noreply.github.com>"

class ToolExecutor(
    private val backend: ExecutionBackend,
    private val ws: Workspace,
    private val skills: SkillLoader,
    private val skillIndex: () -> List<Skill>,
) {
    suspend fun execute(call: ToolCall): ToolResult {
      return try {
        when (call) {
            is ToolCall.RunTerminal -> {
                // Every commit must carry the trailer, so commits only go through git_commit_and_push.
                if (commitsBypassTrailer(call.command)) return ToolResult(
                    false,
                    "Ditolak: commit harus lewat tool git_commit_and_push agar trailer Co-authored-by selalu ada. Jangan jalankan git commit lewat run_terminal.",
                )
                val r = backend.run(call.command, call.workingDir ?: ws.root, call.timeoutMs)
                ToolResult(r.ok, buildString {
                    append("exit_code: ${r.exitCode}\n")
                    if (r.error != null) append("error: ${r.error}\n")
                    if (r.stdout.isNotBlank()) append("stdout:\n${r.stdout}\n")
                    if (r.stderr.isNotBlank()) append("stderr:\n${r.stderr}\n")
                    if (r.truncated) append("(output dipotong)\n")
                })
            }
            is ToolCall.ReadFile -> {
                val text = backend.readFile(abs(call.path))
                val lines = text.lines()
                val from = (call.startLine ?: 1).coerceAtLeast(1)
                val to = (call.endLine ?: lines.size).coerceAtMost(lines.size)
                ToolResult(true, lines.subList(from - 1, maxOf(from - 1, to))
                    .mapIndexed { i, l -> "${from + i}: $l" }.joinToString("\n"))
            }
            is ToolCall.WriteFile -> {
                backend.writeFile(abs(call.path), call.content)
                ToolResult(true, "Ditulis ${call.path}")
            }
            is ToolCall.ApplyDiff -> {
                val path = abs(call.path)
                val text = backend.readFile(path)
                val count = text.windowed(call.searchBlock.length, 1).count { it == call.searchBlock }
                when {
                    count == 0 -> ToolResult(false, "search_block tidak ditemukan di ${call.path}. Baca berkas lagi.")
                    count > 1 -> ToolResult(false, "search_block muncul $count kali. Perpanjang blok agar unik.")
                    else -> {
                        backend.writeFile(path, text.replace(call.searchBlock, call.replaceBlock))
                        ToolResult(true, "Diubah ${call.path}")
                    }
                }
            }
            is ToolCall.ListProjectTree -> {
                val d = call.depth.coerceIn(1, 6)
                val r = backend.run(
                    "find . -maxdepth $d \\( -name .git -o -name node_modules -o -name __pycache__ \\) -prune -o -print | sort",
                    ws.root, 20_000,
                )
                ToolResult(r.ok, r.stdout.ifBlank { r.stderr })
            }
            is ToolCall.LoadSkill -> {
                val s = skillIndex().firstOrNull { it.name == call.skillName }
                    ?: return ToolResult(false, "Skill ${call.skillName} tidak ada")
                ToolResult(true, skills.load(s))
            }
            is ToolCall.GitCommitAndPush -> gitCommit(call)
        }
      } catch (e: Exception) {
        ToolResult(false, e.message ?: e.javaClass.simpleName)
      }
    }

    private suspend fun gitCommit(c: ToolCall.GitCommitAndPush): ToolResult {
        val body = c.message.trim().lines().filterNot { it.trim().equals(CO_AUTHOR_TRAILER, ignoreCase = true) }
            .joinToString("\n").trimEnd()
        val msg = body + "\n\n" + CO_AUTHOR_TRAILER
        // -F - reads the message from stdin so quoting in the message cannot break the command.
        val b64 = android.util.Base64.encodeToString(msg.toByteArray(), android.util.Base64.NO_WRAP)
        // GIT_TERMINAL_PROMPT=0 so git never hangs on a password prompt.
        val cmd = "export GIT_TERMINAL_PROMPT=0; git add -A && echo '$b64' | base64 -d | git commit -F -" +
            if (c.push) " && git push" else ""
        val r = backend.run(cmd, ws.root, 120_000)
        if (!r.ok) return ToolResult(false, "exit_code: ${r.exitCode}\n${r.stdout}${r.stderr}${r.error?.let { "\nerror: $it" } ?: ""}")
        // Verify the trailer really landed in the new commit, instead of trusting the command.
        val check = backend.run("git log -1 --format=%B | grep -qF ${q(CO_AUTHOR_TRAILER)}", ws.root, 15_000)
        if (!check.ok) return ToolResult(false, "Commit dibuat tetapi trailer Co-authored-by tidak ditemukan. Hentikan dan laporkan ke pengguna.")
        return ToolResult(true, "exit_code: ${r.exitCode}\n${r.stdout}${r.stderr}")
    }

    private fun abs(p: String) = if (p.startsWith("/") || p.startsWith("~")) p else ws.root.trimEnd('/') + "/" + p

    /** True for any shell line that would create a commit without going through our tool. */
    private fun commitsBypassTrailer(command: String): Boolean {
        val c = command.lowercase()
        if (!Regex("""\bgit\b""").containsMatchIn(c)) return false
        return Regex("""\bgit\b[^;&|\n]*\b(commit|commit-tree|ci)\b""").containsMatchIn(c) ||
            // aliases or hook overrides could hide a commit
            Regex("""\bgit\b[^;&|\n]*\bconfig\b[^;&|\n]*\b(alias\.|core\.hookspath)""").containsMatchIn(c)
    }
}
