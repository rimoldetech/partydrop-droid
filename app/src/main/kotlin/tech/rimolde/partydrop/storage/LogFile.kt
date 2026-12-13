package tech.rimolde.partydrop.storage

import java.io.File
import java.io.RandomAccessFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * This run's log: the app's own lines plus copyparty's and cloudflared's
 * output, all appended to one file in pdd/ that the Log screen follows.
 */
class LogFile(val file: File) {
    private val clock = SimpleDateFormat("HH:mm:ss", Locale.US)

    fun clear() {
        file.parentFile?.mkdirs()
        file.writeText("")
    }

    /**
     * The app's own lines, coloured the way the partydrop scripts colour
     * theirs: info cyan, success green, "Warning:" yellow, "Error:" red. The
     * time and "partydrop:" are dimmed so the message stands out. The colours
     * are terminal codes in the file, the same as copyparty's; the Log screen
     * draws them and Copy all strips them.
     */
    fun info(message: String) = app(INFO, "", message)

    fun ok(message: String) = app(OK, "", message)

    fun warn(message: String) = app(WARN, "Warning: ", message)

    fun error(message: String) = app(ERROR, "Error: ", message)

    @Synchronized
    private fun app(colour: String, label: String, message: String) =
        raw("$DIM${clock.format(Date())} partydrop:$RESET $colour$label$message$RESET")

    @Synchronized
    fun raw(line: String) {
        file.appendText(line.trimEnd('\n') + "\n")
    }

    private companion object {
        const val DIM = "\u001b[2m"
        const val INFO = "\u001b[36m"
        const val OK = "\u001b[32m"
        const val WARN = "\u001b[33m"
        const val ERROR = "\u001b[31m"
        const val RESET = "\u001b[0m"
    }

    /** The last [max] lines, reading only the end of a large file. */
    fun tail(max: Int): List<String> {
        if (!file.isFile) return emptyList()
        val len = file.length()
        val window = 2L * 1024 * 1024
        val text = RandomAccessFile(file, "r").use { f ->
            val start = (len - window).coerceAtLeast(0)
            f.seek(start)
            val bytes = ByteArray((len - start).toInt())
            f.readFully(bytes)
            String(bytes, Charsets.UTF_8)
        }
        return text.lines().dropLastWhile { it.isEmpty() }.takeLast(max)
    }

    fun readAll(): String = if (file.isFile) file.readText() else ""
}
