package com.magnetflow.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class MagnetColorTokens(
    val bgCanvas: Color,
    val bgSurface: Color,
    val bgElevated: Color,
    val bgRecessed: Color,
    val hairline: Color,
    val hairlineStrong: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val actionBg: Color,
    val actionFg: Color,
    val accent: Color,
    val accentSoft: Color,
    val switchOnTrack: Color,
    val switchOnThumb: Color,
    val switchOffTrack: Color,
    val switchOffThumb: Color,
    val progress: Color,
    val glassBar: Color,
    val glassSheet: Color,
    val sheetRim: Color,
    val sheetCardBg: Color,
    val folderBack: Color,
    val folderFront: Color,
    val folderRim: Color,
    val kwAccentFg: Color,
    val kwAccentBg: Color,
    val kwAccentLine: Color,
    val isDark: Boolean,
)
