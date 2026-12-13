package tech.rimolde.partydrop.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import tech.rimolde.partydrop.core.AnsiSpan
import tech.rimolde.partydrop.core.TermColor

/** Turns terminal colours into on-screen ones that read well on this theme. */
class LogColors(private val dark: Boolean, private val accent: Color) {
    // The 16 basic colours, adjusted per theme: black stays visible on dark,
    // white stays visible on light, and the rest keep enough contrast.
    private val basic = if (dark) {
        listOf(
            0xFF8C8C8C, 0xFFF2635C, 0xFF67D96B, 0xFFE5D45C, 0xFF7C8CFF, 0xFFE07CE0, 0xFF5CD6E0, 0xFFD0D0D0,
            0xFFA8A8A8, 0xFFFF8A85, 0xFF8AF08E, 0xFFFFF07A, 0xFFA0ACFF, 0xFFFF9EFF, 0xFF85F0FA, 0xFFFFFFFF,
        )
    } else {
        listOf(
            0xFF202020, 0xFFC4302B, 0xFF2E7D32, 0xFF8D6E00, 0xFF2F4FD1, 0xFF9C27B0, 0xFF00796B, 0xFF616161,
            0xFF757575, 0xFFE03C36, 0xFF388E3C, 0xFFA67C00, 0xFF3F63E8, 0xFFB03CC0, 0xFF00838F, 0xFF424242,
        )
    }.map { Color(it) }

    fun color(c: TermColor): Color = when (c) {
        is TermColor.Accent -> accent
        is TermColor.Rgb -> Color(c.r, c.g, c.b)
        is TermColor.Indexed -> when (val n = c.n) {
            in 0..15 -> basic[n]
            in 16..231 -> {
                val i = n - 16
                fun level(v: Int) = if (v == 0) 0 else 55 + v * 40
                Color(level(i / 36), level(i / 6 % 6), level(i % 6))
            }
            else -> (8 + (n - 232) * 10).let { Color(it, it, it) }
        }
    }

    fun line(spans: List<AnsiSpan>): AnnotatedString = buildAnnotatedString {
        for (span in spans) {
            val s = span.style
            var fg = s.fg?.let(::color) ?: Color.Unspecified
            if (s.dim) fg = (if (fg == Color.Unspecified) basic[8] else fg).copy(alpha = 0.7f)
            withStyle(
                SpanStyle(
                    color = fg,
                    background = s.bg?.let(::color) ?: Color.Unspecified,
                    fontWeight = if (s.bold) FontWeight.Bold else null,
                ),
            ) { append(span.text) }
        }
    }

    companion object {
        @Composable
        fun forTheme(): LogColors {
            val scheme = MaterialTheme.colorScheme
            val dark = scheme.background.luminance() < 0.5f
            return remember(dark, scheme.primary) { LogColors(dark, scheme.primary) }
        }
    }
}
