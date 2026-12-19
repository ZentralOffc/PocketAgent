package app.pocketagent.agent

enum class Tier { Auto, Session, Strict }

/** What the policy needs to know about the current workspace. */
data class Workspace(val root: String, val remoteProduction: Boolean = false)

/**
 * Tier rules from the PRD section C.
 *  Tier 1 (Auto): read-only tools and read-only shell.
 *  Tier 2 (Session): file edits inside the project and package installs. Asked once per session.
 *  Tier 3 (Strict): destructive, outside-project, network/publish. Asked every time.
 *
 * Shell classification is a conservative allowlist, not a parser of intent: anything not
 * recognized is Tier 3. Chaining (; && || | backticks $() redirects) takes the highest tier of every part.
 */
object PermissionPolicy {

    private val readOnly = setOf(
        "ls", "cat", "head", "tail", "wc", "pwd", "echo", "grep", "rg", "find", "tree", "stat", "file",
        "which", "env", "date", "du", "df", "diff", "sort", "uniq", "node --version", "npm --version",
    )
    private val readOnlyGit = setOf("status", "log", "diff", "show", "branch", "remote", "rev-parse", "ls-files")
    private val installers = listOf(
        Regex("^npm (install|i|ci)\\b"), Regex("^pnpm (install|i|add)\\b"), Regex("^yarn( install| add)?\\b"),
        Regex("^pkg install\\b"), Regex("^apt(-get)? install\\b"), Regex("^pip3? install\\b"),
    )
    private val destructive = Regex("""\b(rm|rmdir|chmod|chown|mv|dd|mkfs|kill|killall|systemctl|shutdown|reboot|sudo|su)\b""")
    private val network = Regex("""\b(curl|wget|ssh|scp|rsync|nc|git\s+(push|pull|fetch|clone)|gh|deploy|docker\s+push)\b""")

    fun forTool(call: ToolCall, ws: Workspace): Tier = when (call) {
        is ToolCall.ReadFile, is ToolCall.ListProjectTree, is ToolCall.LoadSkill ->
            if (outside(pathOf(call), ws)) Tier.Strict else Tier.Auto
        is ToolCall.WriteFile -> if (outside(call.path, ws)) Tier.Strict else Tier.Session
        is ToolCall.ApplyDiff -> if (outside(call.path, ws)) Tier.Strict else Tier.Session
        is ToolCall.RunTerminal -> forCommand(call.command, call.workingDir, ws)
        is ToolCall.GitCommitAndPush -> Tier.Strict
    }

    fun forCommand(command: String, workDir: String?, ws: Workspace): Tier {
        if (workDir != null && outside(workDir, ws)) return Tier.Strict
        // Any shell construct that hides a second command or writes elsewhere goes to the strict path.
        if (Regex("""`|\$\(|>\s*\S|<\(""").containsMatchIn(command)) return Tier.Strict
        val parts = command.split(Regex("""&&|\|\||;|\|""")).map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return Tier.Auto
        return parts.map { classify(it, ws) }.max()
    }

    private fun classify(cmd: String, ws: Workspace): Tier {
        if (destructive.containsMatchIn(cmd) || network.containsMatchIn(cmd)) return Tier.Strict
        if (installers.any { it.containsMatchIn(cmd) }) return Tier.Session
        val words = cmd.split(Regex("\\s+"))
        if (words[0] == "git") return if (words.getOrNull(1) in readOnlyGit) Tier.Auto else Tier.Strict
        if (words[0] in readOnly || cmd in readOnly) {
            // Absolute or parent-relative path arguments could point outside the project.
            val escapes = words.drop(1).any { !it.startsWith("-") && outside(it, ws) }
            return if (escapes) Tier.Strict else Tier.Auto
        }
        // Test and build runners write inside the project only.
        if (Regex("^(npm|pnpm|yarn) (run |test|start|build)").containsMatchIn(cmd)) return Tier.Session
        return Tier.Strict
    }

    /** Lexical check only. Symlinks are not resolved here: TODO resolve with `realpath` on the backend. */
    fun outside(path: String, ws: Workspace): Boolean {
        if (!path.startsWith("/") && !path.startsWith("~") && !path.contains("..")) return false
        val norm = normalize(path)
        val root = normalize(ws.root)
        return !(norm == root || norm.startsWith("$root/"))
    }

    private fun normalize(p: String): String {
        val out = ArrayDeque<String>()
        for (seg in p.split("/")) when (seg) {
            "", "." -> {}
            ".." -> if (out.isNotEmpty()) out.removeLast()
            else -> out.addLast(seg)
        }
        return (if (p.startsWith("/") || p.startsWith("~")) "/" else "") + out.joinToString("/")
    }

    private fun pathOf(c: ToolCall) = when (c) {
        is ToolCall.ReadFile -> c.path
        else -> "."
    }
}
