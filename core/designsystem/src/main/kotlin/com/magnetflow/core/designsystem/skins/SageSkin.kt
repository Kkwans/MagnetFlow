package com.magnetflow.core.designsystem.skins

import androidx.compose.ui.graphics.Color
import com.magnetflow.core.designsystem.theme.AppSkin
import com.magnetflow.core.designsystem.theme.MagnetColorTokens

object SageSkin : AppSkin {
    override val id: String = "sage"
    override val displayName: String = "莫奈灰绿"
    override val swatchColor: Color = Color(0xFF528270)

    override val dark: MagnetColorTokens = MagnetColorTokens(
        bgCanvas = Color(0xFF0E1211),
        bgSurface = Color(0xFF161C1A),
        bgElevated = Color(0xFF1E2724),
        bgRecessed = Color(0xFFDCF0E8).copy(alpha = 0.065f),
        hairline = Color(0xFFDCF0E8).copy(alpha = 0.07f),
        hairlineStrong = Color(0xFFDCF0E8).copy(alpha = 0.15f),
        inkPrimary = Color(0xFFECF3F0),
        inkSecondary = Color(0xFF92A49C),
        inkMuted = Color(0xFF5B6B64),
        actionBg = Color(0xFFDCEEE6),
        actionFg = Color(0xFF0E1211),
        accent = Color(0xFF68B692),
        accentSoft = Color(0xFF68B692).copy(alpha = 0.13f),
        switchOnTrack = Color(0xFF7CC4A2),
        switchOnThumb = Color(0xFF0E1211),
        switchOffTrack = Color(0xFFDCF0E8).copy(alpha = 0.15f),
        switchOffThumb = Color(0xFF92A49C),
        progress = Color(0xFF68B692),
        glassBar = Color(0xFF0E1211).copy(alpha = 0.70f),
        glassSheet = Color(0xFF161D1A).copy(alpha = 0.58f),
        sheetRim = Color(0xFFDCF0E8).copy(alpha = 0.18f),
        sheetCardBg = Color(0xFFDCF0E8).copy(alpha = 0.06f),
        folderBack = Color(0xFF2F5246),
        folderFront = Color(0xFF467364),
        folderRim = Color(0xFFECF3F0).copy(alpha = 0.22f),
        kwAccentFg = Color(0xFF5EEAD4),
        kwAccentBg = Color(0xFF5EEAD4).copy(alpha = 0.20f),
        kwAccentLine = Color(0xFF5EEAD4),
        isDark = true,
    )

    override val light: MagnetColorTokens = MagnetColorTokens(
        bgCanvas = Color(0xFFF1F5F3),
        bgSurface = Color(0xFFFFFFFF),
        bgElevated = Color(0xFFFFFFFF),
        bgRecessed = Color(0xFF142820).copy(alpha = 0.05f),
        hairline = Color(0xFF142820).copy(alpha = 0.07f),
        hairlineStrong = Color(0xFF142820).copy(alpha = 0.15f),
        inkPrimary = Color(0xFF13201B),
        inkSecondary = Color(0xFF54665E),
        inkMuted = Color(0xFF889992),
        actionBg = Color(0xFF1C3B30),
        actionFg = Color(0xFFFFFFFF),
        accent = Color(0xFF2E6B53),
        accentSoft = Color(0xFF2E6B53).copy(alpha = 0.10f),
        switchOnTrack = Color(0xFF2E6B53),
        switchOnThumb = Color(0xFFFFFFFF),
        switchOffTrack = Color(0xFF142820).copy(alpha = 0.13f),
        switchOffThumb = Color(0xFFFFFFFF),
        progress = Color(0xFF2E6B53),
        glassBar = Color(0xFFF1F5F3).copy(alpha = 0.74f),
        glassSheet = Color(0xFFF8FCFA).copy(alpha = 0.58f),
        sheetRim = Color(0xFFFFFFFF).copy(alpha = 0.92f),
        sheetCardBg = Color(0xFFFFFFFF).copy(alpha = 0.54f),
        folderBack = Color(0xFF6D9485),
        folderFront = Color(0xFFA9C4B9),
        folderRim = Color(0xFF13201B).copy(alpha = 0.18f),
        kwAccentFg = Color(0xFF0F766E),
        kwAccentBg = Color(0xFF0F766E).copy(alpha = 0.13f),
        kwAccentLine = Color(0xFF0F766E),
        isDark = false,
    )
}
