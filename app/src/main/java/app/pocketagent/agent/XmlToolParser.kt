package app.pocketagent.agent

import org.json.JSONObject

/** Extracts the first <tool_call>{json}</tool_call> block from model text. */
object XmlToolParser {
    private val block = Regex("<tool_call>\\s*(\\{.*?\\})\\s*</tool_call>", RegexOption.DOT_MATCHES_ALL)

    data class Parsed(val call: ToolCall?, val textBefore: String, val error: String? = null)

    fun parse(text: String): Parsed {
        val m = block.find(text) ?: return Parsed(null, text.trim())
        val before = text.substring(0, m.range.first).trim()
        return try {
            val j = JSONObject(m.groupValues[1])
            val a = j.optJSONObject("args") ?: JSONObject()
            val call: ToolCall = when (val name = j.getString("name")) {
                "run_terminal" -> ToolCall.RunTerminal(
                    a.getString("command"), a.optString("working_dir").ifBlank { null },
                    a.optLong("timeout_ms", 120_000),
                )
                "read_file" -> ToolCall.ReadFile(
                    a.getString("path"),
                    a.optInt("start_line", -1).takeIf { it > 0 }, a.optInt("end_line", -1).takeIf { it > 0 },
                )
                "apply_diff" -> ToolCall.ApplyDiff(a.getString("path"), a.getString("search_block"), a.getString("replace_block"))
                "write_file" -> ToolCall.WriteFile(a.getString("path"), a.getString("content"))
                "list_project_tree" -> ToolCall.ListProjectTree(a.optInt("depth", 3))
                "load_skill" -> ToolCall.LoadSkill(a.getString("skill_name"))
                "git_commit_and_push" -> ToolCall.GitCommitAndPush(a.getString("message"), a.optBoolean("push", false))
                else -> return Parsed(null, before, "Tool tidak dikenal: $name")
            }
            Parsed(call, before)
        } catch (e: Exception) {
            Parsed(null, before, "Format tool_call tidak valid: ${e.message}")
        }
    }
}
