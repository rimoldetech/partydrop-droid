package tech.rimolde.partydrop.storage

import android.content.Context
import tech.rimolde.partydrop.core.AnsiText
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The log as a plain-text file in the app's cache, for sharing. A file goes to
 * the other app as a link, so its size doesn't matter, where the whole log as
 * text could pass Android's 1 MB limit and crash the app.
 */
object LogExport {
    /** The folder FileProvider shares from; see res/xml/shared_logs.xml. */
    private const val DIR = "shared"

    fun toFile(context: Context, log: File): File {
        val dir = File(context.cacheDir, DIR)
        dir.mkdirs()
        // Only the newest export is kept.
        dir.listFiles()?.forEach { it.delete() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val out = File(dir, "partydrop-log-$stamp.txt")
        out.bufferedWriter().use { w ->
            if (log.isFile) {
                log.bufferedReader().useLines { lines ->
                    lines.forEach { w.write(AnsiText.strip(it)); w.newLine() }
                }
            }
        }
        return out
    }
}
