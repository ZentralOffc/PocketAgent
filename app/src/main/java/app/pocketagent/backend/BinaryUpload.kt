package app.pocketagent.backend

import android.util.Base64

private const val CHUNK = 48 * 1024

/**
 * Writes raw bytes to [path] on the backend through shell + base64, in chunks, so photos,
 * videos and zips can reach Termux or an SSH host. Returns false on the first failed chunk.
 */
suspend fun ExecutionBackend.writeBytes(path: String, bytes: ByteArray): Boolean {
    val dir = path.substringBeforeLast('/', ".")
    if (!run("mkdir -p ${q(dir)} && : > ${q(path)}", "~", 20_000).ok) return false
    var off = 0
    while (off < bytes.size) {
        val end = minOf(off + CHUNK, bytes.size)
        val b64 = Base64.encodeToString(bytes.copyOfRange(off, end), Base64.NO_WRAP)
        if (!run("printf %s '$b64' | base64 -d >> ${q(path)}", "~", 60_000).ok) return false
        off = end
    }
    return true
}
