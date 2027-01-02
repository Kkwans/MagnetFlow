package com.magnetflow.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.magnetflow.core.designsystem.skins.DarkroomSkin
import com.magnetflow.core.designsystem.skins.SkinRegistry
import com.magnetflow.core.model.CoverFallbackStyle
import com.magnetflow.core.model.CoverIconStyle
import com.magnetflow.core.model.GlassStyle
import com.magnetflow.core.model.ThemeMode
import dev.chrisbanes.haze.HazeState

val LocalMagnetColors = staticCompositionLocalOf { DarkroomSkin.dark }
val LocalMagnetSkin = staticCompositionLocalOf<AppSkin> { DarkroomSkin }
val LocalMagnetGlassStyle = staticCompositionLocalOf { GlassStyle.LIQUID }
val LocalMagnetGlassCustomOpacity = staticCompositionLocalOf { -1 }
val LocalMagnetGlassCustomBlur = staticCompositionLocalOf { -1 }
val LocalMagnetHazeState = staticCompositionLocalOf<HazeState?> { null }
val LocalMagnetReducedMotion = staticCompositionLocalOf { false }
val LocalMagnetAmbientGlow = staticCompositionLocalOf { true }
val LocalMagnetCoverFallbackStyle = staticCompositionLocalOf { CoverFallbackStyle.SATIN }
val LocalMagnetCoverIconStyle = staticCompositionLocalOf { CoverIconStyle.EDITORIAL }
val LocalMagnetCoverIconBackdrop = staticCompositionLocalOf { false }

object MagnetTheme {
    val colors: MagnetColorTokens
        @Composable get() = LocalMagnetColors.current

    val skin: AppSkin
        @Composable get() = LocalMagnetSkin.current

    val glassStyle: GlassStyle
        @Composable get() = LocalMagnetGlassStyle.current

    val glassCustomOpacity: Int
        @Composable get() = LocalMagnetGlassCustomOpacity.current

    val glassCustomBlur: Int
        @Composable get() = LocalMagnetGlassCustomBlur.current

    val hazeState: HazeState?
        @Composable get() = LocalMagnetHazeState.current

    val reducedMotion: Boolean
        @Composable get() = LocalMagnetReducedMotion.current

    val ambientGlow: Boolean
        @Composable get() = LocalMagnetAmbientGlow.current

    val coverFallbackStyle: CoverFallbackStyle
        @Composable get() = LocalMagnetCoverFallbackStyle.current

    val coverIconStyle: CoverIconStyle
        @Composable get() = LocalMagnetCoverIconStyle.current

    val coverIconBackdrop: Boolean
        @Composable get() = LocalMagnetCoverIconBackdrop.current
}

@Composable
fun MagnetFlowTheme(
    themeMode: ThemeMode = ThemeMode.FOLLOW_SYSTEM,
    skinId: String = DarkroomSkin.id,
    glassStyle: GlassStyle = GlassStyle.LIQUID,
    glassCustomOpacity: Int = -1,
    glassCustomBlur: Int = -1,
    ambientGlow: Boolean = true,
    coverFallbackStyle: CoverFallbackStyle = CoverFallbackStyle.SATIN,
    coverIconStyle: CoverIconStyle = CoverIconStyle.EDITORIAL,
    coverIconBackdrop: Boolean = false,
    reducedMotion: Boolean = false,
    hazeState: HazeState? = null,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.FOLLOW_SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val skin = remember(skinId) { SkinRegistry.get(skinId) }
    val colors = remember(skin, useDark) { skin.colors(useDark) }
    val context = LocalContext.current
    val effectiveReduced = remember(reducedMotion, context) {
        MagnetMotion.effectiveReducedMotion(
            prefReduced = reducedMotion,
            systemDisabled = MagnetMotion.isSystemAnimatorDisabled(context),
        )
    }

    val m3Colors = remember(colors) {
        if (colors.isDark) {
            darkColorScheme(
                primary = colors.actionBg,
                onPrimary = colors.actionFg,
                secondary = colors.accent,
                onSecondary = colors.actionFg,
                background = colors.bgCanvas,
                onBackground = colors.inkPrimary,
                surface = colors.bgSurface,
                onSurface = colors.inkPrimary,
                surfaceVariant = colors.bgElevated,
                onSurfaceVariant = colors.inkSecondary,
                outline = colors.hairlineStrong,
                outlineVariant = colors.hairline,
            )
        } else {
            lightColorScheme(
                primary = colors.actionBg,
                onPrimary = colors.actionFg,
                secondary = colors.accent,
                onSecondary = colors.actionFg,
                background = colors.bgCanvas,
                onBackground = colors.inkPrimary,
                surface = colors.bgSurface,
                onSurface = colors.inkPrimary,
                surfaceVariant = colors.bgElevated,
                onSurfaceVariant = colors.inkSecondary,
                outline = colors.hairlineStrong,
                outlineVariant = colors.hairline,
            )
        }
    }

    CompositionLocalProvider(
        LocalMagnetColors provides colors,
        LocalMagnetSkin provides skin,
        LocalMagnetGlassStyle provides glassStyle,
        LocalMagnetGlassCustomOpacity provides glassCustomOpacity,
        LocalMagnetGlassCustomBlur provides glassCustomBlur,
        LocalMagnetHazeState provides hazeState,
        LocalMagnetReducedMotion provides effectiveReduced,
        LocalMagnetAmbientGlow provides ambientGlow,
        LocalMagnetCoverFallbackStyle provides coverFallbackStyle,
        LocalMagnetCoverIconStyle provides coverIconStyle,
        LocalMagnetCoverIconBackdrop provides coverIconBackdrop,
    ) {
        MaterialTheme(
            colorScheme = m3Colors,
            typography = MagnetTypography,
            content = content,
        )
    }
}
