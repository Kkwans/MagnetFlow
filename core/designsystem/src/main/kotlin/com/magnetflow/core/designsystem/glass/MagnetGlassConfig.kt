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
    val borderWidth: Dp = 0.5.dp,
)

object MagnetGlassConfig {
    fun specFor(
        style: GlassStyle,
        tokens: MagnetColorTokens,
        role: GlassRole,
        apiLevel: Int,
    ): MagnetGlassSpec {
        if (style == GlassStyle.SOLID) {
            val solidColor = when (role) {
                GlassRole.DROPUP, GlassRole.PLAYER_DOCK -> if (tokens.isDark) Color(0xFF18181D) else tokens.bgSurface
                GlassRole.BAR, GlassRole.SHEET -> tokens.bgSurface
            }
            return MagnetGlassSpec(
                blurEnabled = false,
                blurRadius = 0.dp,
                noiseFactor = 0f,
                tintColor = solidColor,
                fallbackColor = solidColor,
                borderColor = tokens.hairline,
            )
        }

        val isLiquid = style == GlassStyle.LIQUID
        val baseColor = when (role) {
            GlassRole.BAR -> tokens.glassBar
            GlassRole.SHEET -> tokens.glassSheet
            GlassRole.DROPUP -> Color(0xFF18181E)
            GlassRole.PLAYER_DOCK -> Color(0xFF121216)
        }

        val tintAlpha = when (role) {
            GlassRole.BAR -> if (isLiquid) (if (tokens.isDark) 0.62f else 0.72f) else (if (tokens.isDark) 0.78f else 0.86f)
            GlassRole.SHEET -> if (isLiquid) (if (tokens.isDark) 0.66f else 0.74f) else (if (tokens.isDark) 0.86f else 0.92f)
            GlassRole.DROPUP -> if (isLiquid) 0.70f else 0.88f
            GlassRole.PLAYER_DOCK -> if (isLiquid) 0.54f else 0.76f
        }

        val blurRadius = when (role) {
            GlassRole.BAR -> if (isLiquid) 32.dp else 16.dp
            GlassRole.SHEET -> if (isLiquid) 40.dp else 16.dp
            GlassRole.DROPUP -> if (isLiquid) 40.dp else 16.dp
            GlassRole.PLAYER_DOCK -> if (isLiquid) 28.dp else 16.dp
        }

        val supportsRenderEffect = apiLevel >= 31
        val fallbackColor = baseColor.copy(alpha = 0.92f)
        val borderColor = when (role) {
            GlassRole.SHEET -> tokens.sheetRim
            GlassRole.DROPUP, GlassRole.PLAYER_DOCK -> Color.White.copy(alpha = 0.16f)
            GlassRole.BAR -> if (tokens.isDark) Color.White.copy(alpha = 0.14f) else tokens.hairline
        }

        return MagnetGlassSpec(
            blurEnabled = supportsRenderEffect,
            blurRadius = if (supportsRenderEffect) blurRadius else 0.dp,
            noiseFactor = if (supportsRenderEffect && isLiquid) 0.03f else 0f,
            tintColor = baseColor.copy(alpha = tintAlpha),
            fallbackColor = fallbackColor,
            borderColor = borderColor,
        )
    }

    fun toHazeBlurStyle(spec: MagnetGlassSpec): HazeBlurStyle = HazeBlurStyle {
        blurRadius(spec.blurRadius)
        noiseFactor(spec.noiseFactor)
        backgroundColor(spec.fallbackColor)
        colorEffects(listOf(HazeColorEffect.tint(spec.tintColor)))
        fallbackColorEffect(HazeColorEffect.tint(spec.fallbackColor))
    }
}
