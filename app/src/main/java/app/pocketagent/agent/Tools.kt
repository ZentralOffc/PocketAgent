package app.pocketagent.agent

/** The 7 tools from the PRD (section 4). */
sealed interface ToolCall {
    val name: String

    data class RunTerminal(val command: String, val workingDir: String?, val timeoutMs: Long = 120_000) : ToolCall {
        override val name = "run_terminal"
    }
    data class ReadFile(val path: String, val startLine: Int? = null, val endLine: Int? = null) : ToolCall {
        override val name = "read_file"
    }
    data class ApplyDiff(val path: String, val searchBlock: String, val replaceBlock: String) : ToolCall {
        override val name = "apply_diff"
    }
    data class WriteFile(val path: String, val content: String) : ToolCall {
        override val name = "write_file"
    }
    data class ListProjectTree(val depth: Int = 3) : ToolCall {
        override val name = "list_project_tree"
    }
    data class LoadSkill(val skillName: String) : ToolCall {
        override val name = "load_skill"
    }
    data class GitCommitAndPush(val message: String, val push: Boolean) : ToolCall {
        override val name = "git_commit_and_push"
    }
}

data class ToolResult(val ok: Boolean, val output: String)

object ToolPrompt {
    /**
     * Instruction block for the XML fallback (works with any model, no native function calling needed).
     * TODO: add native JSON function calling for providers that support it and fall back to this.
     */
    fun xmlInstructions(skillIndex: String): String = """
Kamu agen coding yang bekerja di proyek pengguna. Untuk bertindak, tulis SATU blok seperti ini lalu berhenti:

<tool_call>
{"name": "<nama_tool>", "args": { ... }}
</tool_call>

Tool:
- run_terminal {command, working_dir, timeout_ms}
- read_file {path, start_line, end_line}
- apply_diff {path, search_block, replace_block}
- write_file {path, content}
- list_project_tree {depth}
- load_skill {skill_name}
- git_commit_and_push {message, push}

Lingkungan kerja biasanya Termux di Android: tidak ada sudo, paket dipasang dengan `pkg install -y <nama>` (mis. unzip, git, nodejs, python). Kalau perintah tidak ditemukan, pasang paketnya lalu ulangi. Tidak ada /tmp: pakai ${"$"}PREFIX/tmp atau folder proyek untuk log. Server latar belakang: `nohup setsid <perintah> > server.log 2>&1 < /dev/null &`, lalu cek dengan curl.

Hasil tool akan dikirim kembali sebagai <tool_result>. Jangan menebak isi berkas: baca dulu.
Kalau tidak perlu tool lagi, jawab pengguna dengan teks biasa tanpa <tool_call>.

Skill tersedia (muat isinya dengan load_skill bila relevan):
$skillIndex
""".trim()
}
