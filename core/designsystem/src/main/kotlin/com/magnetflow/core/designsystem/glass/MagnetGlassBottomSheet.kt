package com.magnetflow.core.designsystem.glass

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import com.magnetflow.core.designsystem.theme.MagnetTheme

@Composable
fun MagnetGlassBottomSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    showHandle: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val hostState = LocalMagnetSheetHost.current
    if (hostState != null) {
        val latestOnDismiss by rememberUpdatedState(onDismissRequest)
        val latestContent by rememberUpdatedState(content)
        val sheetState = remember(hostState) {
            MagnetSheetState(
                token = Any(),
                initialVisible = visible,
                initialShowHandle = showHandle,
                initialOnDismissRequest = { latestOnDismiss() },
                initialContent = { latestContent() },
            )
        }

        // Sync visibility & handle strictly via LaunchedEffect — never mutate SnapshotStateList in SideEffect
        LaunchedEffect(visible) {
            sheetState.visible = visible
        }
        LaunchedEffect(showHandle) {
            sheetState.showHandle = showHandle
        }

        DisposableEffect(hostState, sheetState) {
            hostState.register(sheetState)
            onDispose {
                hostState.unregister(sheetState.token)
            }
        }
    } else {
        MagnetGlassSheetLayer(
            visible = visible,
            onDismissRequest = onDismissRequest,
            showHandle = showHandle,
            hazeState = MagnetTheme.hazeState,
            modifier = modifier,
            content = content,
        )
    }
}
