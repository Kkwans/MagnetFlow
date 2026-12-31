package com.magnetflow.core.designsystem.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.magnetflow.core.designsystem.R
import com.magnetflow.core.designsystem.theme.MagnetTheme

enum class MagnetFolderIconSize {
    SM,
    LG,
}

/**
 * Skin- and theme-adaptive dual-layer vector folder icon bound to
 * [MagnetTheme.colors.folderBack] and [MagnetTheme.colors.folderFront].
 */
@Composable
fun MagnetFolderIcon(
    size: MagnetFolderIconSize = MagnetFolderIconSize.LG,
    modifier: Modifier = Modifier,
) {
    val colors = MagnetTheme.colors
    val width = if (size == MagnetFolderIconSize.LG) 54.dp else 28.dp
    val height = if (size == MagnetFolderIconSize.LG) 44.dp else 24.dp

    Box(modifier = modifier.size(width = width, height = height)) {
        Image(
            painter = painterResource(id = R.drawable.ic_fluent_folder_back),
            contentDescription = null,
            colorFilter = ColorFilter.tint(colors.folderBack),
            modifier = Modifier.matchParentSize(),
        )
        Image(
            painter = painterResource(id = R.drawable.ic_fluent_folder_front),
            contentDescription = null,
            colorFilter = ColorFilter.tint(colors.folderFront),
            modifier = Modifier.matchParentSize(),
        )
    }
}
