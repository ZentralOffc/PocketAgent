package app.pocketagent.agent

import app.pocketagent.backend.ExecutionBackend
import app.pocketagent.backend.q

data class Skill(val name: String, val trigger: String, val description: String, val path: String)

/**
 * SKILL.md loader. Skills live in ~/.pocketagent/skills/ (global) and <project>/.pocketagent/skills/.
 * Only name + description go into the system prompt. Full text loads through load_skill.
 */
class SkillLoader(private val backend: ExecutionBackend, private val projectRoot: String) {

    suspend fun index(): List<Skill> {
        val dirs = listOf("~/.pocketagent/skills", "$projectRoot/.pocketagent/skills")
        val out = LinkedHashMap<String, Skill>() // project skill overrides global one with same name
        for (d in dirs) {
            // Flat `*.md` files and folder skills (`<name>/SKILL.md`).
            val r = backend.run("ls -1 -- ${q(d)}/*.md ${q(d)}/*/SKILL.md 2>/dev/null", "~", 10_000)
            r.stdout.lines().map { it.trim() }.filter { it.endsWith(".md") }.forEach { p ->
                val head = runCatching { backend.readFile(p) }.getOrNull() ?: return@forEach
                parseHeader(head, p)?.let { out[it.name] = it }
            }
        }
        return out.values.toList()
    }

    /** Removes a skill: its whole folder for `<name>/SKILL.md`, the single file otherwise. Returns success. */
    suspend fun delete(skill: Skill): Boolean {
        val p = skill.path
        if ("/.pocketagent/skills/" !in p || ".." in p) return false // never rm outside a skills dir
        val cmd = if (p.endsWith("/SKILL.md")) "rm -rf -- ${q(p.removeSuffix("/SKILL.md"))}" else "rm -f -- ${q(p)}"
        return backend.run(cmd, "~", 20_000).ok
    }

    suspend fun load(skill: Skill): String = backend.readFile(skill.path)

    fun promptIndex(skills: List<Skill>): String =
        if (skills.isEmpty()) "(belum ada)" else skills.joinToString("\n") { "- ${it.name}: ${it.description}" }

    companion object {
        /** Minimal YAML front matter: `key: value` lines between two `---` markers. */
        fun parseHeader(text: String, path: String): Skill? {
            val lines = text.trimStart('\uFEFF').lines()
            if (lines.firstOrNull()?.trim() != "---") return null
            val end = lines.drop(1).indexOfFirst { it.trim() == "---" }
            if (end < 0) return null
            val kv = lines.subList(1, end + 1).mapNotNull {
                val i = it.indexOf(':'); if (i < 0) null else it.substring(0, i).trim() to it.substring(i + 1).trim().trim('"')
            }.toMap()
            val name = kv["name"] ?: return null
            var desc = kv["description"].orEmpty()
            // YAML block style: `description: >` or `description:` followed by indented lines.
            if (desc.isEmpty() || desc in setOf(">", "|", ">-", "|-", ">+", "|+")) {
                val front = lines.subList(1, end + 1)
                val at = front.indexOfFirst { it.trimStart().startsWith("description:") }
                if (at >= 0) {
                    desc = front.drop(at + 1).takeWhile { it.startsWith(" ") || it.startsWith("\t") || it.isBlank() }
                        .joinToString(" ") { it.trim() }.trim()
                }
            }
            return Skill(name, kv["trigger"] ?: "/$name", desc, path)
        }
    }
}
