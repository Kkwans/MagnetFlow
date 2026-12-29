package com.magnetflow.core.designsystem.theme

import androidx.compose.ui.graphics.Color

interface AppSkin {
    val id: String
    val displayName: String
    val swatchColor: Color
    val dark: MagnetColorTokens
    val light: MagnetColorTokens

    fun colors(darkTheme: Boolean): MagnetColorTokens = if (darkTheme) dark else light
}
