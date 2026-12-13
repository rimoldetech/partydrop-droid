package tech.rimolde.partydrop.core

import org.junit.Assert.assertEquals
import org.junit.Test

class AnsiTextTest {
    private val esc = "\u001b"

    @Test fun plainTextIsOneSpan() {
        val (spans, end) = AnsiText.parse("hello")
        assertEquals(listOf(AnsiSpan("hello", AnsiStyle())), spans)
        assertEquals(AnsiStyle(), end)
    }

    @Test fun basicAndBrightColours() {
        val (spans, end) = AnsiText.parse("a$esc[33mb$esc[1;94mc$esc[0md")
        assertEquals(
            listOf(
                AnsiSpan("a", AnsiStyle()),
                AnsiSpan("b", AnsiStyle(fg = TermColor.Indexed(3))),
                AnsiSpan("c", AnsiStyle(fg = TermColor.Indexed(12), bold = true)),
                AnsiSpan("d", AnsiStyle()),
            ),
            spans,
        )
        assertEquals(AnsiStyle(), end)
    }

    @Test fun extendedColoursAndBackgrounds() {
        val (spans, _) = AnsiText.parse("$esc[38;5;208;48;2;1;2;3mx")
        assertEquals(AnsiStyle(fg = TermColor.Indexed(208), bg = TermColor.Rgb(1, 2, 3)), spans.single().style)
    }

    @Test fun styleCarriesToTheNextLine() {
        val (_, end) = AnsiText.parse("$esc[36mstarts here")
        val (spans, _) = AnsiText.parse("goes on", end)
        assertEquals(TermColor.Indexed(6), spans.single().style.fg)
    }

    @Test fun emptyCodeResets() = assertEquals(AnsiStyle(), AnsiText.apply(AnsiStyle(bold = true), ""))

    @Test fun stripLeavesPlainText() {
        assertEquals("a b c", AnsiText.strip("a $esc[1;31mb$esc[0m c$esc[A"))
    }

    @Test fun strayCodesNeverShow() {
        val (spans, _) = AnsiText.parse("x$esc[Ky")
        assertEquals("xy", spans.joinToString("") { it.text })
    }
}
