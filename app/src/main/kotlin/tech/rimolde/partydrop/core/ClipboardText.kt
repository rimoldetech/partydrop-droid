package tech.rimolde.partydrop.core

/**
 * Android passes clipboard text to the system in one message, and a message
 * over about 1 MB crashes the app. Copying a long log keeps its newest part.
 */
object ClipboardText {
    /** Room to spare under the limit: Android stores each character in two bytes. */
    const val MAX_CHARS = 200_000

    /** The end of [text], at most [max] characters, starting on a whole line; and whether it was cut. */
    fun lastChars(text: String, max: Int = MAX_CHARS): Pair<String, Boolean> {
        if (text.length <= max) return text to false
        val cut = text.substring(text.length - max)
        val lineStart = cut.indexOf('\n')
        return (if (lineStart in 0 until cut.length - 1) cut.substring(lineStart + 1) else cut) to true
    }
}
