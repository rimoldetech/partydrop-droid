package tech.rimolde.partydrop.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipboardTextTest {
    @Test fun shortTextWhole() {
        val (text, cut) = ClipboardText.lastChars("a\nb\n", max = 10)
        assertEquals("a\nb\n", text)
        assertFalse(cut)
    }

    @Test fun longTextKeepsTheNewestWholeLines() {
        val log = (1..100).joinToString("\n") { "line $it" }
        val (text, cut) = ClipboardText.lastChars(log, max = 30)
        assertTrue(cut)
        assertTrue(text.length <= 30)
        assertTrue(text, text.startsWith("line "))
        assertTrue(text.endsWith("line 100"))
    }

    @Test fun oneHugeLineIsStillCut() {
        val (text, cut) = ClipboardText.lastChars("x".repeat(50), max = 20)
        assertTrue(cut)
        assertEquals(20, text.length)
    }

    @Test fun limitStaysWellUnderAndroids() = assertTrue(ClipboardText.MAX_CHARS * 2 < 1_000_000)
}
