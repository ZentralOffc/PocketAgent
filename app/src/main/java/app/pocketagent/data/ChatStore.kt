package app.pocketagent.data

import android.content.Context
import app.pocketagent.ui.screens.AttachedFile
import app.pocketagent.ui.screens.ChatItem
import app.pocketagent.ui.screens.DiffLine
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class ChatMeta(val id: String, val title: String, val updatedAt: Long, val preview: String)
data class ChatSession(val id: String, val title: String, val updatedAt: Long, val items: List<ChatItem>)

/**
 * Chats as one JSON file each in filesDir/chats/<id>.json. Approval cards are never saved:
 * they only exist while the agent waits for an answer.
 */
class ChatStore(ctx: Context) {
    private val dir = File(ctx.filesDir, "chats").apply { mkdirs() }
    private val safeId = Regex("[A-Za-z0-9-]{1,64}")

    private fun file(id: String): File? = if (safeId.matches(id)) File(dir, "$id.json") else null

    fun newId(): String = UUID.randomUUID().toString()

    fun list(): List<ChatMeta> = dir.listFiles { f -> f.extension == "json" }.orEmpty().mapNotNull { f ->
        runCatching {
            val o = JSONObject(f.readText())
            ChatMeta(o.getString("id"), o.getString("title"), o.getLong("updatedAt"), o.optString("preview"))
        }.getOrNull()
    }.sortedByDescending { it.updatedAt }

    fun load(id: String): ChatSession? = runCatching {
        val o = JSONObject(file(id)!!.readText())
        val a = o.getJSONArray("items")
        ChatSession(
            o.getString("id"), o.getString("title"), o.getLong("updatedAt"),
            (0 until a.length()).mapNotNull { decode(a.getJSONObject(it)) },
        )
    }.getOrNull()

    fun save(s: ChatSession) {
        val f = file(s.id) ?: return
        val items = s.items.filter { it !is ChatItem.Approval }
        val preview = items.lastOrNull { it is ChatItem.Agent || it is ChatItem.User }?.let {
            when (it) { is ChatItem.Agent -> it.text; is ChatItem.User -> it.text; else -> "" }
        }.orEmpty().replace('\n', ' ').take(120)
        val o = JSONObject().put("id", s.id).put("title", s.title).put("updatedAt", s.updatedAt)
            .put("preview", preview).put("items", JSONArray(items.map(::encode)))
        // Write to a temp file first so a crash never leaves a half-written chat.
        val tmp = File(dir, "${s.id}.tmp")
        tmp.writeText(o.toString())
        tmp.renameTo(f)
    }

    fun delete(id: String) { file(id)?.delete() }

    fun rename(id: String, title: String) {
        val s = load(id) ?: return
        save(s.copy(title = title.trim().ifBlank { s.title }))
    }

    private fun encode(i: ChatItem): JSONObject = when (i) {
        is ChatItem.User -> JSONObject().put("t", "user").put("text", i.text).put(
            "files", JSONArray(i.files.map {
                JSONObject().put("name", it.name).put("path", it.path).put("mime", it.mime).put("size", it.size)
            }),
        )
        is ChatItem.Agent -> JSONObject().put("t", "agent").put("text", i.text)
        is ChatItem.Step -> JSONObject().put("t", "step").put("text", i.text).put("ok", i.ok)
        is ChatItem.Diff -> JSONObject().put("t", "diff").put("file", i.file).put("added", i.added)
            .put("removed", i.removed).put("reviewable", i.reviewable).put(
                "lines", JSONArray(i.lines.map {
                    JSONObject().put("k", it.kind.name).put("text", it.text)
                }),
            )
        is ChatItem.Approval -> JSONObject().put("t", "approval")
    }

    private fun decode(o: JSONObject): ChatItem? = when (o.optString("t")) {
        "user" -> {
            val fa = o.optJSONArray("files") ?: JSONArray()
            ChatItem.User(
                o.getString("text"),
                (0 until fa.length()).map {
                    val f = fa.getJSONObject(it)
                    AttachedFile(f.getString("name"), f.getString("path"), f.getString("mime"), f.getLong("size"))
                },
            )
        }
        "agent" -> ChatItem.Agent(o.getString("text"))
        "step" -> ChatItem.Step(o.getString("text"), o.optBoolean("ok", true))
        "diff" -> {
            val la = o.getJSONArray("lines")
            ChatItem.Diff(
                o.getString("file"), o.getInt("added"), o.getInt("removed"),
                (0 until la.length()).map {
                    val l = la.getJSONObject(it)
                    DiffLine(DiffLine.Kind.valueOf(l.getString("k")), l.getString("text"))
                },
                o.optBoolean("reviewable"),
            )
        }
        else -> null
    }
}
