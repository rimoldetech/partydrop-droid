package tech.rimolde.partydrop.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tech.rimolde.partydrop.storage.LogFile

class LogHighlightsTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun appLinesUseTheScriptsColours() {
        val log = LogFile(tmp.newFile("server.log"))
        log.info("Starting copyparty")
        log.ok("Ready")
        log.warn("No tunnel")
        log.error("No folder picked yet.")
        val lines = LogHighlights.spans(log.tail(10))
        fun message(i: Int) = lines[i].last { it.text.isNotBlank() }
        assertEquals(AnsiSpan("Starting copyparty", AnsiStyle(fg = TermColor.Indexed(6))), message(0))
        assertEquals(AnsiSpan("Ready", AnsiStyle(fg = TermColor.Indexed(2))), message(1))
        assertEquals(AnsiSpan("Warning: No tunnel", AnsiStyle(fg = TermColor.Indexed(3))), message(2))
        assertEquals(AnsiSpan("Error: No folder picked yet.", AnsiStyle(fg = TermColor.Indexed(1))), message(3))
        assertTrue(lines[0].first().text.endsWith("partydrop:"))
        assertTrue(lines[0].first().style.dim)
    }

    @Test fun appLinesCopyAsPlainText() {
        val log = LogFile(tmp.newFile("server.log"))
        log.warn("No tunnel")
        assertTrue(Regex("""\d\d:\d\d:\d\d partydrop: Warning: No tunnel\n""").matches(AnsiText.strip(log.readAll())))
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
