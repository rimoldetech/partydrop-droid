package tech.rimolde.partydrop.core

import org.junit.Assert.assertEquals
import org.junit.Test

class LogHighlightsTest {
    @Test fun appLinesGetTheAccent() {
        val spans = LogHighlights.spans(listOf("01:02:03 partydrop: Stopping.")).single()
        assertEquals(TermColor.Accent, spans.first().style.fg)
        assertEquals("01:02:03 partydrop:", spans.first().text)
        assertEquals(" Stopping.", spans[1].text)
    }

    @Test fun cloudflaredLevels() {
        val lines = listOf(
            "cloudflared: 2026-12-13T07:03:02Z ERR Failed to fetch features",
            "cloudflared: 2026-12-13T07:03:02Z WRN The user running",
            "cloudflared: 2026-12-13T07:03:02Z INF Starting metrics server",
        )
        val levels = LogHighlights.spans(lines).map { spans -> spans.first { it.text in setOf("ERR", "WRN", "INF") } }
        assertEquals(TermColor.Indexed(1), levels[0].style.fg)
        assertEquals(TermColor.Indexed(3), levels[1].style.fg)
        assertEquals(true, levels[2].style.dim)
    }

    @Test fun copypartyColoursCarryAcrossLines() {
        val out = LogHighlights.spans(listOf("\u001b[36mbanner", "still cyan\u001b[0m", "plain"))
        assertEquals(TermColor.Indexed(6), out[1].first().style.fg)
        assertEquals(AnsiStyle(), out[2].single().style)
    }

    @Test fun otherLinesAsTheyAre() {
        assertEquals(listOf(AnsiSpan("[SFX] found early", AnsiStyle())), LogHighlights.spans(listOf("[SFX] found early")).single())
        assertEquals(emptyList<AnsiSpan>(), LogHighlights.spans(listOf("")).single())
    }
}
