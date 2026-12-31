package com.magnetflow.core.designsystem.skins

import androidx.compose.ui.graphics.Color
import com.magnetflow.core.designsystem.theme.AppSkin
import com.magnetflow.core.designsystem.theme.MagnetColorTokens

object OledSkin : AppSkin {
    override val id: String = "oled"
    override val displayName: String = "纯粹墨黑"
    override val swatchColor: Color = Color(0xFF18181B)

    override val dark: MagnetColorTokens = MagnetColorTokens(
        bgCanvas = Color(0xFF000000),
        bgSurface = Color(0xFF0F0F11),
        bgElevated = Color(0xFF18181B),
        bgRecessed = Color(0xFFFFFFFF).copy(alpha = 0.075f),
        hairline = Color(0xFFFFFFFF).copy(alpha = 0.075f),
        hairlineStrong = Color(0xFFFFFFFF).copy(alpha = 0.16f),
        inkPrimary = Color(0xFFFFFFFF),
        inkSecondary = Color(0xFF8E8E95),
        inkMuted = Color(0xFF55555D),
        actionBg = Color(0xFFFFFFFF),
        actionFg = Color(0xFF000000),
        accent = Color(0xFFFFFFFF),
        accentSoft = Color(0xFFFFFFFF).copy(alpha = 0.12f),
        switchOnTrack = Color(0xFFFFFFFF),
        switchOnThumb = Color(0xFF000000),
        switchOffTrack = Color(0xFFFFFFFF).copy(alpha = 0.16f),
        switchOffThumb = Color(0xFF8E8E95),
        progress = Color(0xFFFFFFFF),
        glassBar = Color(0xFF000000).copy(alpha = 0.70f),
        glassSheet = Color(0xFF121216).copy(alpha = 0.60f),
        sheetRim = Color(0xFFFFFFFF).copy(alpha = 0.18f),
        sheetCardBg = Color(0xFFFFFFFF).copy(alpha = 0.06f),
        folderBack = Color(0xFF2C2C32),
        folderFront = Color(0xFF44444E),
        folderRim = Color(0xFFFFFFFF).copy(alpha = 0.24f),
        kwAccentFg = Color(0xFFFACC15),
        kwAccentBg = Color(0xFFEAB308).copy(alpha = 0.20f),
        kwAccentLine = Color(0xFFEAB308),
        isDark = true,
    )

    override val light: MagnetColorTokens = MagnetColorTokens(
        bgCanvas = Color(0xFFFFFFFF),
        bgSurface = Color(0xFFF7F7F9),
        bgElevated = Color(0xFFFFFFFF),
        bgRecessed = Color(0xFF000000).copy(alpha = 0.045f),
        hairline = Color(0xFF000000).copy(alpha = 0.065f),
        hairlineStrong = Color(0xFF000000).copy(alpha = 0.14f),
        inkPrimary = Color(0xFF09090B),
        inkSecondary = Color(0xFF52525B),
        inkMuted = Color(0xFF8E8E96),
        actionBg = Color(0xFF09090B),
        actionFg = Color(0xFFFFFFFF),
        accent = Color(0xFF09090B),
        accentSoft = Color(0xFF09090B).copy(alpha = 0.08f),
        switchOnTrack = Color(0xFF09090B),
        switchOnThumb = Color(0xFFFFFFFF),
        switchOffTrack = Color(0xFF000000).copy(alpha = 0.12f),
        switchOffThumb = Color(0xFFFFFFFF),
        progress = Color(0xFF09090B),
        glassBar = Color(0xFFFFFFFF).copy(alpha = 0.76f),
        glassSheet = Color(0xFFFFFFFF).copy(alpha = 0.56f),
        sheetRim = Color(0xFFFFFFFF).copy(alpha = 0.92f),
        sheetCardBg = Color(0xFFFFFFFF).copy(alpha = 0.54f),
        folderBack = Color(0xFF8E8E98),
        folderFront = Color(0xFFCBCBD4),
        folderRim = Color(0xFF09090B).copy(alpha = 0.18f),
        kwAccentFg = Color(0xFFB45309),
        kwAccentBg = Color(0xFFB45309).copy(alpha = 0.13f),
        kwAccentLine = Color(0xFFB45309),
        isDark = false,
    )
}
