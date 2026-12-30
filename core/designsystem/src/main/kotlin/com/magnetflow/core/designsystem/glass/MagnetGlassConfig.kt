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
    fun specFor(
        style: GlassStyle,
        tokens: MagnetColorTokens,
        role: GlassRole,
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
                borderColor = if (role == GlassRole.PLAYER_DOCK) Color.White.copy(alpha = 0.14f) else tokens.hairline,
                borderWidth = 0.5.dp,
            )
        }

        val isLiquid = style == GlassStyle.LIQUID
        val baseColor = when (role) {
            GlassRole.BAR -> if (tokens.isDark) Color(0xFF141418) else Color(0xFFFFFFFF)
            GlassRole.SHEET -> if (tokens.isDark) Color(0xFF18181E) else Color(0xFFFAFAFC)
            GlassRole.DROPUP -> if (tokens.isDark) Color(0xFF16161C) else Color(0xFFFCFCFE)
            // Always dark cinema frosted glass so white player text remains legible in light mode
            GlassRole.PLAYER_DOCK -> Color(0xFF101015)
        }

        val liquidAlpha = when (role) {
            GlassRole.BAR -> if (tokens.isDark) 0.52f else 0.56f
            GlassRole.SHEET -> if (tokens.isDark) 0.64f else 0.68f
            GlassRole.DROPUP -> if (tokens.isDark) 0.62f else 0.72f
            GlassRole.PLAYER_DOCK -> 0.50f
        }

        val tintAlpha = if (isLiquid) liquidAlpha else (liquidAlpha + 0.14f).coerceAtMost(0.86f)
        val blurRadius = when (role) {
            GlassRole.BAR -> if (isLiquid) 28.dp else 18.dp
            GlassRole.SHEET -> if (isLiquid) 36.dp else 18.dp
            GlassRole.DROPUP -> if (isLiquid) 32.dp else 18.dp
            GlassRole.PLAYER_DOCK -> if (isLiquid) 28.dp else 18.dp
        }

        val borderColor = when (role) {
            GlassRole.PLAYER_DOCK -> Color.White.copy(alpha = 0.16f)
            GlassRole.SHEET -> if (tokens.isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.85f)
            GlassRole.DROPUP -> if (tokens.isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.08f)
            GlassRole.BAR -> if (tokens.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)
        }

        return MagnetGlassSpec(
            blurEnabled = true,
            blurRadius = blurRadius,
            noiseFactor = if (isLiquid) 0.04f else 0f,
            tintColor = baseColor.copy(alpha = tintAlpha),
            fallbackColor = baseColor.copy(alpha = 0.90f),
            borderColor = borderColor,
            borderWidth = if (isLiquid) 0.75.dp else 0.5.dp,
        )
    }

    fun toHazeBlurStyle(spec: MagnetGlassSpec): HazeBlurStyle = HazeBlurStyle {
        blurRadius(spec.blurRadius)
        noiseFactor(spec.noiseFactor)
        // CRITICAL: keep backgroundColor transparent so Haze actually shows blurred pixels behind tint
        backgroundColor(if (spec.blurEnabled) Color.Transparent else spec.fallbackColor)
        colorEffects(listOf(HazeColorEffect.tint(spec.tintColor)))
        fallbackColorEffect(HazeColorEffect.tint(spec.fallbackColor))
    }
}
