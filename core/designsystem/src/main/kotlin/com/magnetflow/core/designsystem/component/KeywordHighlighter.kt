package com.magnetflow.core.designsystem.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.magnetflow.core.designsystem.theme.MagnetColorTokens
import com.magnetflow.core.model.KeywordHighlightColor
import com.magnetflow.core.model.KeywordHighlightStyle

data class KwHighlightPalette(
    val fg: Color,
    val bg: Color,
    val line: Color,
)

object KeywordHighlighter {

    fun paletteFor(
        colorOption: KeywordHighlightColor,
        tokens: MagnetColorTokens,
    ): KwHighlightPalette = when (colorOption) {
        KeywordHighlightColor.ACCENT -> KwHighlightPalette(
            fg = tokens.kwAccentFg,
            bg = tokens.kwAccentBg,
            line = tokens.kwAccentLine,
        )
        KeywordHighlightColor.AMBER -> if (tokens.isDark) {
            KwHighlightPalette(Color(0xFFFCD34D), Color(0xFFF59E0B).copy(alpha = 0.22f), Color(0xFFF59E0B))
        } else {
            KwHighlightPalette(Color(0xFFB45309), Color(0xFFF59E0B).copy(alpha = 0.18f), Color(0xFFD97706))
        }
        KeywordHighlightColor.EMERALD -> if (tokens.isDark) {
            KwHighlightPalette(Color(0xFF6EE7B7), Color(0xFF10B981).copy(alpha = 0.22f), Color(0xFF10B981))
        } else {
            KwHighlightPalette(Color(0xFF047857), Color(0xFF10B981).copy(alpha = 0.16f), Color(0xFF059669))
        }
        KeywordHighlightColor.SKY -> if (tokens.isDark) {
            KwHighlightPalette(Color(0xFF7DD3FC), Color(0xFF38BDF8).copy(alpha = 0.22f), Color(0xFF38BDF8))
        } else {
            KwHighlightPalette(Color(0xFF0369A1), Color(0xFF0EA5E9).copy(alpha = 0.16f), Color(0xFF0284C7))
        }
        KeywordHighlightColor.ROSE -> if (tokens.isDark) {
            KwHighlightPalette(Color(0xFFFDA4AF), Color(0xFFF43F5E).copy(alpha = 0.22f), Color(0xFFF43F5E))
        } else {
            KwHighlightPalette(Color(0xFFBE123C), Color(0xFFF43F5E).copy(alpha = 0.14f), Color(0xFFE11D48))
        }
    }

    fun tokenize(query: String): List<String> = query
        .trim()
        .split(Regex("[\\s,，、/|+._-]+"))
        .map { it.trim() }
        .filter { it.length >= 2 || (it.length == 1 && it[0].code > 0x2E80) }
        .distinctBy { it.lowercase() }
        .sortedByDescending { it.length }

    fun buildHighlightedTitle(
        title: String,
        query: String,
        style: KeywordHighlightStyle,
        colorOption: KeywordHighlightColor,
        tokens: MagnetColorTokens,
    ): AnnotatedString {
        if (title.isBlank() || query.isBlank()) return AnnotatedString(title)
        val kwTokens = tokenize(query)
        if (kwTokens.isEmpty()) return AnnotatedString(title)

        val palette = paletteFor(colorOption, tokens)
        val spanStyle = when (style) {
            KeywordHighlightStyle.TEXT -> SpanStyle(
                color = palette.fg,
                fontWeight = FontWeight.SemiBold,
            )
            KeywordHighlightStyle.PILL -> SpanStyle(
                color = palette.fg,
                background = palette.bg,
                fontWeight = FontWeight.SemiBold,
            )
            KeywordHighlightStyle.UNDERLINE -> SpanStyle(
                color = palette.fg,
                textDecoration = TextDecoration.Underline,
                fontWeight = FontWeight.SemiBold,
            )
        }

        val lowerTitle = title.lowercase()
        val matched = BooleanArray(title.length)
        for (token in kwTokens) {
            val lowerToken = token.lowercase()
            var start = 0
            while (start < lowerTitle.length) {
                val idx = lowerTitle.indexOf(lowerToken, start)
                if (idx < 0) break
                val end = (idx + lowerToken.length).coerceAtMost(title.length)
                for (i in idx until end) matched[i] = true
                start = end
            }
        }

        return buildAnnotatedString {
            append(title)
            var i = 0
            while (i < matched.size) {
                if (matched[i]) {
                    var j = i + 1
                    while (j < matched.size && matched[j]) j++
                    addStyle(spanStyle, i, j)
                    i = j
                } else {
                    i++
                }
            }
        }
    }
}
