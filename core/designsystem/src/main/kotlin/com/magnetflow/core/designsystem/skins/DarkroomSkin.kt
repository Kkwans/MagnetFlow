package com.magnetflow.core.designsystem.skins

import androidx.compose.ui.graphics.Color
import com.magnetflow.core.designsystem.theme.AppSkin
import com.magnetflow.core.designsystem.theme.MagnetColorTokens

object DarkroomSkin : AppSkin {
    override val id: String = "darkroom"
    override val displayName: String = "暗室胶片"
    override val swatchColor: Color = Color(0xFF8E8E98)

    override val dark: MagnetColorTokens = MagnetColorTokens(
        bgCanvas = Color(0xFF0B0B0D),
        bgSurface = Color(0xFF151518),
        bgElevated = Color(0xFF1E1E23),
        bgRecessed = Color(0xFFFFFFFF).copy(alpha = 0.065f),
        hairline = Color(0xFFFFFFFF).copy(alpha = 0.065f),
        hairlineStrong = Color(0xFFFFFFFF).copy(alpha = 0.15f),
        inkPrimary = Color(0xFFF5F5F7),
        inkSecondary = Color(0xFF9898A0),
        inkMuted = Color(0xFF606068),
        actionBg = Color(0xFFF5F5F7),
        actionFg = Color(0xFF0B0B0D),
        accent = Color(0xFFF5F5F7),
        accentSoft = Color(0xFFFFFFFF).copy(alpha = 0.10f),
        switchOnTrack = Color(0xFFE8E8ED),
        switchOnThumb = Color(0xFF0B0B0D),
        switchOffTrack = Color(0xFFFFFFFF).copy(alpha = 0.14f),
        switchOffThumb = Color(0xFF9898A0),
        progress = Color(0xFFF5F5F7),
        glassBar = Color(0xFF0E0E11).copy(alpha = 0.68f),
        glassSheet = Color(0xFF18181E).copy(alpha = 0.58f),
        sheetRim = Color(0xFFFFFFFF).copy(alpha = 0.18f),
        sheetCardBg = Color(0xFFFFFFFF).copy(alpha = 0.06f),
        folderBack = Color(0xFF3A3A44),
        folderFront = Color(0xFF525260),
        folderRim = Color(0xFFFFFFFF).copy(alpha = 0.22f),
        kwAccentFg = Color(0xFFF87171),
        kwAccentBg = Color(0xFFF87171).copy(alpha = 0.18f),
        kwAccentLine = Color(0xFFF87171),
        isDark = true,
    )

    override val light: MagnetColorTokens = MagnetColorTokens(
        bgCanvas = Color(0xFFF5F5F7),
        bgSurface = Color(0xFFFFFFFF),
        bgElevated = Color(0xFFFFFFFF),
        bgRecessed = Color(0xFF000000).copy(alpha = 0.05f),
        hairline = Color(0xFF000000).copy(alpha = 0.065f),
        hairlineStrong = Color(0xFF000000).copy(alpha = 0.14f),
        inkPrimary = Color(0xFF111114),
        inkSecondary = Color(0xFF63636D),
        inkMuted = Color(0xFF9A9AA6),
        actionBg = Color(0xFF111114),
        actionFg = Color(0xFFFFFFFF),
        accent = Color(0xFF111114),
        accentSoft = Color(0xFF111114).copy(alpha = 0.08f),
        switchOnTrack = Color(0xFF18181B),
        switchOnThumb = Color(0xFFFFFFFF),
        switchOffTrack = Color(0xFF000000).copy(alpha = 0.12f),
        switchOffThumb = Color(0xFFFFFFFF),
        progress = Color(0xFF111114),
        glassBar = Color(0xFFF5F5F7).copy(alpha = 0.74f),
        glassSheet = Color(0xFFFFFFFF).copy(alpha = 0.56f),
        sheetRim = Color(0xFFFFFFFF).copy(alpha = 0.92f),
        sheetCardBg = Color(0xFFFFFFFF).copy(alpha = 0.52f),
        folderBack = Color(0xFF9E9EA8),
        folderFront = Color(0xFFD4D4DC),
        folderRim = Color(0xFF111114).copy(alpha = 0.16f),
        kwAccentFg = Color(0xFFC83E37),
        kwAccentBg = Color(0xFFC83E37).copy(alpha = 0.12f),
        kwAccentLine = Color(0xFFC83E37),
        isDark = false,
    )
}
