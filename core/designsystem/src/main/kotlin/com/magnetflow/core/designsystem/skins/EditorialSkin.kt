package com.magnetflow.core.designsystem.skins

import androidx.compose.ui.graphics.Color
import com.magnetflow.core.designsystem.theme.AppSkin
import com.magnetflow.core.designsystem.theme.MagnetColorTokens

object EditorialSkin : AppSkin {
    override val id: String = "editorial"
    override val displayName: String = "暖纸书墨"
    override val swatchColor: Color = Color(0xFFA88B68)

    override val dark: MagnetColorTokens = MagnetColorTokens(
        bgCanvas = Color(0xFF13110F),
        bgSurface = Color(0xFF1C1916),
        bgElevated = Color(0xFF26221E),
        bgRecessed = Color(0xFFF5EBDA).copy(alpha = 0.065f),
        hairline = Color(0xFFF5EBDA).copy(alpha = 0.07f),
        hairlineStrong = Color(0xFFF5EBDA).copy(alpha = 0.15f),
        inkPrimary = Color(0xFFF3ECE2),
        inkSecondary = Color(0xFFA39889),
        inkMuted = Color(0xFF6A6156),
        actionBg = Color(0xFFF3ECE2),
        actionFg = Color(0xFF13110F),
        accent = Color(0xFFD6B88D),
        accentSoft = Color(0xFFD6B88D).copy(alpha = 0.12f),
        switchOnTrack = Color(0xFFD6B88D),
        switchOnThumb = Color(0xFF13110F),
        switchOffTrack = Color(0xFFF5EBDA).copy(alpha = 0.15f),
        switchOffThumb = Color(0xFFA39889),
        progress = Color(0xFFD6B88D),
        glassBar = Color(0xFF13110F).copy(alpha = 0.70f),
        glassSheet = Color(0xFF1E1A16).copy(alpha = 0.58f),
        sheetRim = Color(0xFFF5EBDA).copy(alpha = 0.18f),
        sheetCardBg = Color(0xFFFFF8EC).copy(alpha = 0.06f),
        folderBack = Color(0xFF6B553E),
        folderFront = Color(0xFF947759),
        folderRim = Color(0xFFF3ECE2).copy(alpha = 0.24f),
        kwAccentFg = Color(0xFFE5A96D),
        kwAccentBg = Color(0xFFE5A96D).copy(alpha = 0.22f),
        kwAccentLine = Color(0xFFE5A96D),
        isDark = true,
    )

    override val light: MagnetColorTokens = MagnetColorTokens(
        bgCanvas = Color(0xFFF7F4EE),
        bgSurface = Color(0xFFFFFFFF),
        bgElevated = Color(0xFFFFFFFF),
        bgRecessed = Color(0xFF1E1812).copy(alpha = 0.05f),
        hairline = Color(0xFF1E1812).copy(alpha = 0.07f),
        hairlineStrong = Color(0xFF1E1812).copy(alpha = 0.15f),
        inkPrimary = Color(0xFF1C1917),
        inkSecondary = Color(0xFF6B645C),
        inkMuted = Color(0xFF9E958B),
        actionBg = Color(0xFF1C1917),
        actionFg = Color(0xFFFAF8F5),
        accent = Color(0xFF8C6239),
        accentSoft = Color(0xFF8C6239).copy(alpha = 0.10f),
        switchOnTrack = Color(0xFF8C6239),
        switchOnThumb = Color(0xFFFAF8F5),
        switchOffTrack = Color(0xFF1E1812).copy(alpha = 0.13f),
        switchOffThumb = Color(0xFFFFFFFF),
        progress = Color(0xFF8C6239),
        glassBar = Color(0xFFF7F4EE).copy(alpha = 0.74f),
        glassSheet = Color(0xFFFFFDF9).copy(alpha = 0.58f),
        sheetRim = Color(0xFFFFFFFF).copy(alpha = 0.92f),
        sheetCardBg = Color(0xFFFFFDF9).copy(alpha = 0.56f),
        folderBack = Color(0xFFB09678),
        folderFront = Color(0xFFD9C7B0),
        folderRim = Color(0xFF543E28).copy(alpha = 0.22f),
        kwAccentFg = Color(0xFFB45309),
        kwAccentBg = Color(0xFFB45309).copy(alpha = 0.14f),
        kwAccentLine = Color(0xFFB45309),
        isDark = false,
    )
}
