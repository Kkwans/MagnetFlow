package com.magnetflow.core.designsystem.glass

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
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
        val token = remember { Any() }
        val latestOnDismiss by rememberUpdatedState(onDismissRequest)
        val latestContent by rememberUpdatedState(content)
        SideEffect {
            hostState.upsert(
                MagnetSheetEntry(
                    token = token,
                    visible = visible,
                    showHandle = showHandle,
                    onDismissRequest = { latestOnDismiss() },
                    content = { latestContent() },
                ),
            )
        }
        DisposableEffect(hostState, token) {
            onDispose {
                hostState.remove(token)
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
