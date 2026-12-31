package com.magnetflow.core.designsystem.glass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.magnetflow.core.designsystem.theme.MagnetColorTokens
import com.magnetflow.core.model.GlassStyle
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect

enum class GlassRole {
    BAR,
    SHEET,
    DROPUP,
    PLAYER_DOCK,
}

data class MagnetGlassSpec(
    val blurEnabled: Boolean,
    val blurRadius: Dp,
    val noiseFactor: Float,
    val tintColor: Color,
    val fallbackColor: Color,
    val borderColor: Color,
    val borderWidth: Dp = 0.75.dp,
)

object MagnetGlassConfig {
    fun defaultOpacityPercent(style: GlassStyle, isDark: Boolean): Int = when (style) {
        GlassStyle.LIQUID -> if (isDark) 48 else 56
        GlassStyle.SOFT -> if (isDark) 68 else 74
        GlassStyle.SOLID -> 100
    }

    fun defaultBlurDp(style: GlassStyle): Int = when (style) {
        GlassStyle.LIQUID -> 28
        GlassStyle.SOFT -> 14
        GlassStyle.SOLID -> 0
    }

    fun specFor(
        style: GlassStyle,
        tokens: MagnetColorTokens,
        role: GlassRole,
        customOpacity: Int = -1,
        customBlur: Int = -1,
        apiLevel: Int = 34,
    ): MagnetGlassSpec {
        if (style == GlassStyle.SOLID) {
            val solidColor = when (role) {
                GlassRole.DROPUP, GlassRole.PLAYER_DOCK -> Color(0xFF141418)
                GlassRole.BAR, GlassRole.SHEET -> tokens.bgSurface
            }
            return MagnetGlassSpec(
                blurEnabled = false,
                blurRadius = 0.dp,
                noiseFactor = 0f,
                tintColor = solidColor,
                fallbackColor = solidColor,
                borderColor = if (role == GlassRole.PLAYER_DOCK) Color.White.copy(alpha = 0.14f) else tokens.hairlineStrong,
                borderWidth = 0.75.dp,
            )
        }

        val isLiquid = style == GlassStyle.LIQUID
        val baseColor = when (role) {
            GlassRole.BAR -> tokens.bgSurface
            GlassRole.SHEET -> tokens.bgSurface
            GlassRole.DROPUP -> if (tokens.isDark) Color(0xFF16161C) else Color(0xFFFCFCFE)
            // Always dark cinema frosted glass so white player text remains legible in light mode
            GlassRole.PLAYER_DOCK -> Color(0xFF101015)
        }

        val effectiveOpPct = if (customOpacity in 25..95) customOpacity else defaultOpacityPercent(style, tokens.isDark)
        val effectiveBlurDp = if (customBlur in 4..36) customBlur else defaultBlurDp(style)

        val tintAlpha = when (role) {
            GlassRole.BAR -> (effectiveOpPct / 100f).coerceIn(0.25f, 0.95f)
            GlassRole.SHEET -> ((effectiveOpPct + 6) / 100f).coerceIn(0.30f, 0.96f)
            GlassRole.DROPUP -> ((effectiveOpPct + 8) / 100f).coerceIn(0.32f, 0.96f)
            GlassRole.PLAYER_DOCK -> 0.50f
        }

        val blurRadius = when (role) {
            GlassRole.PLAYER_DOCK -> if (isLiquid) 28.dp else 14.dp
            else -> effectiveBlurDp.dp
        }

        val borderColor = when (role) {
            GlassRole.PLAYER_DOCK -> Color.White.copy(alpha = 0.16f)
            GlassRole.SHEET -> tokens.sheetRim
            GlassRole.DROPUP -> if (tokens.isDark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.65f)
            GlassRole.BAR -> if (tokens.isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.48f)
        }

        return MagnetGlassSpec(
            blurEnabled = true,
            blurRadius = blurRadius,
            noiseFactor = if (isLiquid) 0.035f else 0f,
            tintColor = baseColor.copy(alpha = tintAlpha),
            fallbackColor = baseColor.copy(alpha = (tintAlpha + 0.18f).coerceAtMost(0.92f)),
            borderColor = borderColor,
            borderWidth = 0.75.dp,
        )
    }

    fun toHazeBlurStyle(spec: MagnetGlassSpec): HazeBlurStyle = HazeBlurStyle {
        blurRadius(spec.blurRadius)
        noiseFactor(spec.noiseFactor)
        backgroundColor(if (spec.blurEnabled) Color.Transparent else spec.fallbackColor)
        colorEffects(listOf(HazeColorEffect.tint(spec.tintColor)))
        fallbackColorEffect(HazeColorEffect.tint(spec.fallbackColor))
    }
}
