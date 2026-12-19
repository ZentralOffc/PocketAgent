package app.pocketagent.backend

/** POSIX single-quote escaping that still lets a leading "~" expand to $HOME. */
fun q(path: String): String {
    fun sq(s: String) = "'" + s.replace("'", "'\\''") + "'"
    return when {
        path == "~" -> "\"\$HOME\""
        path.startsWith("~/") -> "\"\$HOME\"" + sq(path.substring(1))
        else -> sq(path)
    }
}
