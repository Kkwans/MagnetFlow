package com.magnetflow.core.designsystem.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.magnetflow.core.designsystem.R
import com.magnetflow.core.designsystem.theme.MagnetTheme

enum class MagnetFolderIconSize(val width: Dp, val height: Dp) {
    SM(width = 28.dp, height = 24.dp),
    MD(width = 44.dp, height = 37.dp),
    LG(width = 64.dp, height = 54.dp),
}

/**
 * Clean dual-layer folder icon using official Microsoft Fluent UI System Icons
 * vector geometry (MIT license) — zero homemade Canvas shapes!
 *
 * Uses crisp sky-blue Finder/Fluent tones tailored for both Light and Dark cards.
 */
@Composable
fun MagnetFolderIcon(
    size: MagnetFolderIconSize = MagnetFolderIconSize.LG,
    modifier: Modifier = Modifier,
) {
    val isDark = MagnetTheme.colors.isDark
    val backTint = if (isDark) Color(0xFF4B84E8) else Color(0xFF2563EB)
    val frontTint = if (isDark) Color(0xFF7CB2FF) else Color(0xFF56A0FA)

    Box(modifier = modifier.size(width = size.width, height = size.height)) {
        Image(
            painter = painterResource(id = R.drawable.ic_fluent_folder_back),
            contentDescription = null,
            colorFilter = ColorFilter.tint(backTint),
            modifier = Modifier.fillMaxSize(),
        )
        Image(
            painter = painterResource(id = R.drawable.ic_fluent_folder_front),
            contentDescription = null,
            colorFilter = ColorFilter.tint(frontTint),
            modifier = Modifier.fillMaxSize(),
        )
    }
}
