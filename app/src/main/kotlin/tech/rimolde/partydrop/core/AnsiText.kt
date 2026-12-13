package tech.rimolde.partydrop.core

/** A terminal colour: one of the 256 numbered ones, an exact RGB, or the app's accent. */
sealed class TermColor {
    data class Indexed(val n: Int) : TermColor()
    data class Rgb(val r: Int, val g: Int, val b: Int) : TermColor()
    data object Accent : TermColor()
}

data class AnsiStyle(
    val fg: TermColor? = null,
    val bg: TermColor? = null,
    val bold: Boolean = false,
    val dim: Boolean = false,
)

data class AnsiSpan(val text: String, val style: AnsiStyle)

/**
 * Reads terminal colour codes (SGR, "ESC [ ... m") out of a line of text, so
 * the Log screen can show copyparty's colours without a terminal.
 */
object AnsiText {
    private val SGR = Regex("\u001b\\[([0-9;]*)m")

    // Anything else starting with ESC, in case one slips past the Python side.
    private val ANY_ESCAPE = Regex("\u001b(\\[[0-?]*[ -/]*[@-~]|\\][^\u0007\u001b]*(\u0007|\u001b\\\\)?|.)?")

    /** [line] split into styled pieces, starting from [start]; also returns the style it ends on. */
    fun parse(line: String, start: AnsiStyle = AnsiStyle()): Pair<List<AnsiSpan>, AnsiStyle> {
        val spans = mutableListOf<AnsiSpan>()
        var style = start
        var at = 0
        for (m in SGR.findAll(line)) {
            addPlain(spans, line.substring(at, m.range.first), style)
            style = apply(style, m.groupValues[1])
            at = m.range.last + 1
        }
        addPlain(spans, line.substring(at), style)
        return spans to style
    }

    /** [text] with every escape code taken out, for copying and sharing. */
    fun strip(text: String): String = ANY_ESCAPE.replace(text, "")

    private fun addPlain(spans: MutableList<AnsiSpan>, text: String, style: AnsiStyle) {
        val clean = ANY_ESCAPE.replace(text, "")
        if (clean.isNotEmpty()) spans.add(AnsiSpan(clean, style))
    }

    fun apply(style: AnsiStyle, params: String): AnsiStyle {
        val codes = if (params.isEmpty()) listOf(0) else params.split(';').map { it.toIntOrNull() ?: 0 }
        var s = style
        var i = 0
        while (i < codes.size) {
            val c = codes[i]
            when (c) {
                0 -> s = AnsiStyle()
                1 -> s = s.copy(bold = true)
                2 -> s = s.copy(dim = true)
                22 -> s = s.copy(bold = false, dim = false)
                in 30..37 -> s = s.copy(fg = TermColor.Indexed(c - 30))
                39 -> s = s.copy(fg = null)
                in 40..47 -> s = s.copy(bg = TermColor.Indexed(c - 40))
                49 -> s = s.copy(bg = null)
                in 90..97 -> s = s.copy(fg = TermColor.Indexed(c - 90 + 8))
                in 100..107 -> s = s.copy(bg = TermColor.Indexed(c - 100 + 8))
                38, 48 -> {
                    val (color, used) = extended(codes, i + 1)
                    if (color != null) s = if (c == 38) s.copy(fg = color) else s.copy(bg = color)
                    i += used
                }
            }
            i++
        }
        return s
    }

    /** "5;n" or "2;r;g;b" after a 38 or 48: the colour and how many codes it took. */
    private fun extended(codes: List<Int>, from: Int): Pair<TermColor?, Int> = when (codes.getOrNull(from)) {
        5 -> codes.getOrNull(from + 1)?.let { TermColor.Indexed(it.coerceIn(0, 255)) to 2 } ?: (null to 1)
        2 -> if (from + 3 < codes.size) {
            TermColor.Rgb(codes[from + 1].coerceIn(0, 255), codes[from + 2].coerceIn(0, 255), codes[from + 3].coerceIn(0, 255)) to 4
        } else {
            null to codes.size - from
        }
        else -> null to 0
    }
}
