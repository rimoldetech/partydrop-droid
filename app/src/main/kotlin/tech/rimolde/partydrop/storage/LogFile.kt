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

    /** One line from the app itself, marked so it stands out from copyparty's. */
    @Synchronized
    fun app(line: String) = raw("${clock.format(Date())} partydrop: $line")

    @Synchronized
    fun raw(line: String) {
        file.appendText(line.trimEnd('\n') + "\n")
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
