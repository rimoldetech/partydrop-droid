package tech.rimolde.partydrop.core

/**
 * Colours for a whole log. copyparty colours its own lines; the app's lines
 * and cloudflared's (which only colours its output in a terminal) get colours
 * here: the app's prefix in the accent colour, cloudflared's ERR red and WRN
 * yellow.
 */
object LogHighlights {
    private val APP_LINE = Regex("""^(\d\d:\d\d:\d\d partydrop:)(.*)$""")
    private val CLOUDFLARED_LEVEL = Regex("""^(cloudflared: \S+ )(ERR|WRN|INF|DBG)( .*)?$""")

    private val dim = AnsiStyle(dim = true)

    fun spans(lines: List<String>): List<List<AnsiSpan>> {
        var carry = AnsiStyle()
        return lines.map { line ->
            if (line.contains('\u001b') || carry != AnsiStyle()) {
                val (spans, end) = AnsiText.parse(line, carry)
                carry = end
                spans
            } else {
                ownColours(line)
            }
        }
    }

    private fun ownColours(line: String): List<AnsiSpan> {
        APP_LINE.matchEntire(line)?.let { m ->
            return listOf(
                AnsiSpan(m.groupValues[1], AnsiStyle(fg = TermColor.Accent, bold = true)),
                AnsiSpan(m.groupValues[2], AnsiStyle()),
            )
        }
        CLOUDFLARED_LEVEL.matchEntire(line)?.let { m ->
            val level = when (m.groupValues[2]) {
                "ERR" -> AnsiStyle(fg = TermColor.Indexed(1), bold = true)
                "WRN" -> AnsiStyle(fg = TermColor.Indexed(3), bold = true)
                else -> dim
            }
            return listOf(AnsiSpan(m.groupValues[1], dim), AnsiSpan(m.groupValues[2], level), AnsiSpan(m.groupValues[3], AnsiStyle()))
                .filter { it.text.isNotEmpty() }
        }
        return if (line.isEmpty()) emptyList() else listOf(AnsiSpan(line, AnsiStyle()))
    }
}
