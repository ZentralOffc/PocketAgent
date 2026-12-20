package app.pocketagent.data

import app.pocketagent.agent.SkillLoader
import app.pocketagent.backend.ExecutionBackend
import app.pocketagent.backend.q
import app.pocketagent.backend.writeBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.zip.ZipInputStream

enum class SkillErr { NotHttps, BadUrl, Network, TooBig, NotZipOrSkill, NoSkillMd, NoName, NoDescription, UnsafePath, TooManyFiles, WriteFailed }

class SkillInstallException(val code: SkillErr, val detail: String? = null) : Exception(detail)

/**
 * Installs a skill from a link or a zip into `~/.pocketagent/skills/<name>/` on the active backend.
 * Layout required: SKILL.md at the zip root (one wrapping folder is stripped) with `name` and
 * `description` in its front matter.
 */
object SkillInstaller {
    const val MAX_BYTES = 50L * 1024 * 1024
    private const val MAX_ENTRIES = 2000
    private const val MAX_SKILLS = 40
    private const val MAX_TEXT_FILE = 1L * 1024 * 1024 // a raw SKILL.md link
    private const val INLINE_WRITE_LIMIT = 24 * 1024

    /** Returns the installed skill name. */
    suspend fun fromUrl(url: String, backend: ExecutionBackend): String {
        val bytes = withContext(Dispatchers.IO) { download(toDownloadUrl(url.trim())) }
        return fromBytes(bytes, backend)
    }

    /** [bytes] is a zip or a plain SKILL.md. Returns the installed names (a repo can hold many skills). */
    suspend fun fromBytes(bytes: ByteArray, backend: ExecutionBackend): String {
        val files: Map<String, ByteArray> = withContext(Dispatchers.IO) {
            if (isZip(bytes)) stripWrapper(unzip(bytes))
            else {
                if (bytes.size > MAX_TEXT_FILE) throw SkillInstallException(SkillErr.NotZipOrSkill)
                mapOf("SKILL.md" to bytes)
            }
        }
        // Every folder that holds a SKILL.md is one skill. A single skill at the root is the common case.
        val roots = files.keys.filter { it == "SKILL.md" || it.endsWith("/SKILL.md") }
            .map { it.removeSuffix("SKILL.md").trimEnd('/') }
            // Skip skills nested inside another skill's folder (their assets), keep the outermost.
            .let { all -> all.filter { r -> all.none { o -> o != r && (o.isEmpty() || r.startsWith("$o/")) } } }
            .sorted()
        if (roots.isEmpty()) throw SkillInstallException(SkillErr.NoSkillMd)
        if (roots.size > MAX_SKILLS) throw SkillInstallException(SkillErr.TooManyFiles)
        val installed = ArrayList<String>()
        var firstError: SkillInstallException? = null
        for (root in roots) {
            val prefix = if (root.isEmpty()) "" else "$root/"
            val sub = files.filterKeys { it.startsWith(prefix) }.mapKeys { it.key.removePrefix(prefix) }
            try {
                installed += installOne(sub, backend)
            } catch (e: SkillInstallException) {
                // One bad skill in a repo must not block the others, unless nothing installs.
                if (roots.size == 1) throw e
                if (firstError == null) firstError = e
            }
        }
        if (installed.isEmpty()) throw firstError ?: SkillInstallException(SkillErr.NoSkillMd)
        return installed.joinToString(", ")
    }

    private suspend fun installOne(files: Map<String, ByteArray>, backend: ExecutionBackend): String {
        val skillMd = files["SKILL.md"] ?: throw SkillInstallException(SkillErr.NoSkillMd)
        val head = SkillLoader.parseHeader(String(skillMd, Charsets.UTF_8), "") ?: throw SkillInstallException(SkillErr.NoName)
        if (head.name.isBlank()) throw SkillInstallException(SkillErr.NoName)
        val folder = sanitize(head.name)
        if (folder.isEmpty()) throw SkillInstallException(SkillErr.NoName, head.name)
        write(folder, files, backend)
        return head.name
    }

    // ---- URL handling ----

    /** GitHub repo link becomes an archive zip, a blob link becomes the raw file. */
    internal fun toDownloadUrl(input: String): String {
        if (!input.startsWith("https://", ignoreCase = true)) {
            throw SkillInstallException(if (input.startsWith("http://", true)) SkillErr.NotHttps else SkillErr.BadUrl)
        }
        val u = runCatching { URL(input) }.getOrNull() ?: throw SkillInstallException(SkillErr.BadUrl)
        if (u.host.equals("github.com", true) || u.host.equals("www.github.com", true)) {
            val seg = u.path.split('/').filter { it.isNotEmpty() }
            if (seg.size >= 2) {
                val owner = seg[0]
                val repo = seg[1].removeSuffix(".git")
                when {
                    seg.size == 2 -> return "https://github.com/$owner/$repo/archive/HEAD.zip"
                    seg.size == 3 && seg[2] == "archive" -> {}
                    seg[2] == "tree" && seg.size >= 4 -> return "https://github.com/$owner/$repo/archive/${seg.drop(3).joinToString("/")}.zip"
                    seg[2] == "blob" && seg.size >= 5 ->
                        return "https://raw.githubusercontent.com/$owner/$repo/${seg.drop(3).joinToString("/")}"
                }
            }
        }
        return input
    }

    private fun download(url: String): ByteArray {
        var current = url
        repeat(6) {
            val conn = try {
                (URL(current).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false // follow by hand so every hop stays https
                    connectTimeout = 15_000; readTimeout = 30_000
                    setRequestProperty("User-Agent", "PocketAgent")
                }
            } catch (e: Exception) { throw SkillInstallException(SkillErr.BadUrl) }
            try {
                val code = try { conn.responseCode } catch (e: Exception) { throw SkillInstallException(SkillErr.Network, e.message) }
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location") ?: throw SkillInstallException(SkillErr.Network, "redirect")
                    val next = URL(URL(current), loc).toString()
                    if (!next.startsWith("https://", true)) throw SkillInstallException(SkillErr.NotHttps)
                    current = next
                    return@repeat
                }
                if (code !in 200..299) throw SkillInstallException(SkillErr.Network, "HTTP $code")
                if (conn.contentLengthLong > MAX_BYTES) throw SkillInstallException(SkillErr.TooBig)
                return try { conn.inputStream.use { readCapped(it) } }
                catch (e: SkillInstallException) { throw e }
                catch (e: Exception) { throw SkillInstallException(SkillErr.Network, e.message) }
            } finally { conn.disconnect() }
        }
        throw SkillInstallException(SkillErr.Network, "redirects")
    }

    /** Reads at most [MAX_BYTES]; one byte over means too big. */
    fun readCapped(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > MAX_BYTES) throw SkillInstallException(SkillErr.TooBig)
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    // ---- zip ----

    private fun isZip(b: ByteArray) = b.size > 3 && b[0] == 0x50.toByte() && b[1] == 0x4B.toByte() && b[2] == 3.toByte() && b[3] == 4.toByte()

    private fun safeName(raw: String): String? {
        val n = raw.replace('\\', '/')
        if (n.startsWith("/") || n.contains('\u0000')) return null
        if (n.length > 1 && n[1] == ':') return null // drive letter
        val parts = n.split('/').filter { it.isNotEmpty() && it != "." }
        if (parts.isEmpty() || parts.any { it == ".." }) return null
        return parts.joinToString("/")
    }

    /** ZIP-SLIP SAFE: unsafe names abort the install. Caps entry count and total uncompressed size. */
    internal fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val out = LinkedHashMap<String, ByteArray>()
        var total = 0L
        var entries = 0
        ZipInputStream(ByteArrayInputStream(bytes)).use { zin ->
            while (true) {
                val e = zin.nextEntry ?: break
                if (++entries > MAX_ENTRIES) throw SkillInstallException(SkillErr.TooManyFiles)
                val name = safeName(e.name) ?: throw SkillInstallException(SkillErr.UnsafePath, e.name)
                if (e.isDirectory) continue
                if (name.startsWith("__MACOSX/") || name.substringAfterLast('/') == ".DS_Store") continue
                val buf = ByteArrayOutputStream()
                val chunk = ByteArray(16 * 1024)
                while (true) {
                    val n = zin.read(chunk)
                    if (n < 0) break
                    total += n
                    if (total > MAX_BYTES) throw SkillInstallException(SkillErr.TooBig)
                    buf.write(chunk, 0, n)
                }
                out[name] = buf.toByteArray()
            }
        }
        if (out.isEmpty()) throw SkillInstallException(SkillErr.NotZipOrSkill)
        return out
    }

    /** One wrapping folder (GitHub archives, hand-made zips) is removed when SKILL.md is not at the root. */
    internal fun stripWrapper(files: Map<String, ByteArray>): Map<String, ByteArray> {
        if ("SKILL.md" in files) return files
        val tops = files.keys.map { it.substringBefore('/') }.toSet()
        if (tops.size != 1 || files.keys.any { '/' !in it }) return files
        val top = tops.first()
        return files.entries.associate { it.key.removePrefix("$top/") to it.value }
    }

    // ---- writing ----

    internal fun sanitize(name: String): String =
        name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(64)

    private fun isText(b: ByteArray): Boolean {
        if (b.any { it == 0.toByte() }) return false
        return try {
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b)); true
        } catch (e: Exception) { false }
    }

    private suspend fun write(folder: String, files: Map<String, ByteArray>, backend: ExecutionBackend) {
        val home = backend.run("printf %s \"\$HOME\"", "~", 10_000)
        if (!home.ok || home.stdout.isBlank()) throw SkillInstallException(SkillErr.WriteFailed, home.error ?: home.stderr.trim())
        val root = home.stdout.trim().trimEnd('/') + "/.pocketagent/skills/$folder"
        // Replace an older copy, then create every directory in one command.
        val dirs = files.keys.map { it.substringBeforeLast('/', "") }.toSet() + ""
        val mk = "rm -rf -- ${q(root)} && " + dirs.joinToString(" && ") { "mkdir -p -- ${q(if (it.isEmpty()) root else "$root/$it")}" }
        val r = backend.run(mk, "~", 30_000)
        if (!r.ok) throw SkillInstallException(SkillErr.WriteFailed, r.error ?: r.stderr.trim())
        for ((rel, data) in files) {
            val path = "$root/$rel"
            val ok = if (data.size <= INLINE_WRITE_LIMIT && isText(data)) {
                runCatching { backend.writeFile(path, String(data, Charsets.UTF_8)) }.isSuccess
            } else backend.writeBytes(path, data)
            if (!ok) throw SkillInstallException(SkillErr.WriteFailed, rel)
        }
    }
}
