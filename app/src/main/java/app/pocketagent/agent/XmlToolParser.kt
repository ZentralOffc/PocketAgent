package app.pocketagent.agent

import org.json.JSONObject

/** Extracts the first <tool_call>{json}</tool_call> block from model text. */
object XmlToolParser {
    private val block = Regex("<\\s*[｜|]?\\s*tool_call\\s*>\\s*(\\{.*?\\})\\s*<\\s*/\\s*[｜|]?\\s*tool_call\\s*>", RegexOption.DOT_MATCHES_ALL)
    private val toolCallStart = Regex("<\\s*[｜|]?\\s*tool_call")

    data class Parsed(val call: ToolCall?, val textBefore: String, val error: String? = null)

    /** DeepSeek's native markup: <｜DSML｜invoke name="x"><｜DSML｜parameter name="k" string="true">v</｜DSML｜parameter>. The bar may be full-width or ASCII. */
    private const val BAR = "[｜|]"
    private val dsmlStart = Regex("<\\s*$BAR\\s*DSML\\s*$BAR")
    private val dsmlInvoke = Regex("<\\s*$BAR\\s*DSML\\s*$BAR\\s*invoke\\s+name\\s*=\\s*\"([^\"]+)\"\\s*>(.*?)(?:<\\s*/\\s*$BAR\\s*DSML\\s*$BAR\\s*invoke\\s*>|\\z)", RegexOption.DOT_MATCHES_ALL)
    private val dsmlParam = Regex("<\\s*$BAR\\s*DSML\\s*$BAR\\s*parameter\\s+name\\s*=\\s*\"([^\"]+)\"([^>]*)>(.*?)<\\s*/\\s*$BAR\\s*DSML\\s*$BAR\\s*parameter\\s*>", RegexOption.DOT_MATCHES_ALL)

    /** Text up to the first tool markup of either style. Used by the chat to hide half-streamed calls. */
    fun visiblePart(t: String): String {
        val a = toolCallStart.find(t)?.range?.first ?: -1
        val b = dsmlStart.find(t)?.range?.first ?: -1
        val cut = listOf(a, b).filter { it >= 0 }.minOrNull()
        return (if (cut != null) t.substring(0, cut) else t.replace(Regex("<[t｜|\\s]?[a-zA-Z_｜|\\s]*$"), "")).trim()
    }

    private fun parseDsml(text: String): Parsed? {
        val start = dsmlStart.find(text) ?: return null
        val before = text.substring(0, start.range.first).trim()
        val inv = dsmlInvoke.find(text) ?: return Parsed(null, before, "Format tool call tidak lengkap")
        return try {
            val name = inv.groupValues[1]
            var a = JSONObject()
            for (pm in dsmlParam.findAll(inv.groupValues[2])) {
                val key = pm.groupValues[1]
                val isString = !pm.groupValues[2].contains("\"false\"")
                val body = pm.groupValues[3]
                if (key == "args" && !isString) {
                    runCatching { JSONObject(body.trim()) }.onSuccess { a = it; return@onSuccess }
                    continue
                }
                if (isString) a.put(key, body) else a.put(key, runCatching { org.json.JSONTokener(body.trim()).nextValue() }.getOrDefault(body))
            }
            build(name, a)?.let { Parsed(it, before) } ?: Parsed(null, before, "Tool tidak dikenal: $name")
        } catch (e: Exception) {
            Parsed(null, before, "Format tool call tidak valid: ${e.message}")
        }
    }

    fun parse(text: String): Parsed {
        parseDsml(text)?.let { return it }
        val m = block.find(text) ?: return Parsed(null, text.trim())
        val before = text.substring(0, m.range.first).trim()
        return try {
            val j = JSONObject(m.groupValues[1])
            val a = j.optJSONObject("args") ?: JSONObject()
            val name = j.getString("name")
            val call = build(name, a) ?: return Parsed(null, before, "Tool tidak dikenal: $name")
            Parsed(call, before)
        } catch (e: Exception) {
            Parsed(null, before, "Format tool_call tidak valid: ${e.message}")
        }
    }

    private fun build(name: String, a: JSONObject): ToolCall? {
        return try {
            when (name) {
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
                else -> null
            }
        } catch (e: Exception) {
            throw e
        }
    }
}
