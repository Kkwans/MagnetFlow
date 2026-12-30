package com.magnetflow.core.designsystem.glass

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.magnetflow.core.designsystem.adaptive.LocalMagnetWindowLayout
import com.magnetflow.core.designsystem.theme.MagnetMotion
import com.magnetflow.core.designsystem.theme.MagnetTheme
import dev.chrisbanes.haze.HazeState

@Stable
data class MagnetSheetEntry(
    val token: Any,
    val visible: Boolean,
    val showHandle: Boolean,
    val onDismissRequest: () -> Unit,
    val content: @Composable ColumnScope.() -> Unit,
)

@Stable
class MagnetSheetHostState {
    private val _entries = mutableStateListOf<MagnetSheetEntry>()
    val entries: List<MagnetSheetEntry> get() = _entries

    fun upsert(entry: MagnetSheetEntry) {
        val index = _entries.indexOfFirst { it.token === entry.token }
        if (index >= 0) {
            _entries[index] = entry
        } else {
            _entries.add(entry)
        }
    }

    fun remove(token: Any) {
        _entries.removeAll { it.token === token }
    }
}

val LocalMagnetSheetHost = staticCompositionLocalOf<MagnetSheetHostState?> { null }

@Composable
fun MagnetGlassSheetHostOverlay(
    hostState: MagnetSheetHostState,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
) {
    val entries = hostState.entries
    if (entries.isEmpty()) return

    Box(modifier = modifier.fillMaxSize()) {
        entries.forEach { entry ->
            key(entry.token) {
                BackHandler(enabled = entry.visible) {
                    entry.onDismissRequest()
                }
                MagnetGlassSheetLayer(
                    visible = entry.visible,
                    onDismissRequest = entry.onDismissRequest,
                    showHandle = entry.showHandle,
                    hazeState = hazeState,
                    content = entry.content,
                )
            }
        }
    }
}

@Composable
internal fun MagnetGlassSheetLayer(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    showHandle: Boolean,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val reducedMotion = MagnetTheme.reducedMotion
    val tokens = MagnetTheme.colors
    val windowLayout = LocalMagnetWindowLayout.current
    val boundedTablet = windowLayout.useBoundedModalSheet
    val sheetShape = if (boundedTablet) {
        RoundedCornerShape(24.dp)
    } else {
        RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(if (reducedMotion) 1 else MagnetMotion.QuickDurationMs)),
            exit = fadeOut(tween(if (reducedMotion) 1 else MagnetMotion.QuickDurationMs)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (tokens.isDark) 0.50f else 0.30f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissRequest,
                    ),
            )
        }

        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = if (reducedMotion) {
                fadeIn(tween(1))
            } else {
                slideInVertically(
                    animationSpec = tween(MagnetMotion.DetailDurationMs, easing = MagnetMotion.StandardEasing),
                    initialOffsetY = { it },
                ) + fadeIn(tween(MagnetMotion.QuickDurationMs))
            },
            exit = if (reducedMotion) {
                fadeOut(tween(1))
            } else {
                slideOutVertically(
                    animationSpec = tween(MagnetMotion.DropupDurationMs, easing = MagnetMotion.StandardEasing),
                    targetOffsetY = { it },
                ) + fadeOut(tween(MagnetMotion.QuickDurationMs))
            },
        ) {
            MagnetGlassSurface(
                modifier = modifier
                    .then(
                        if (boundedTablet) {
                            Modifier
                                .navigationBarsPadding()
                                .padding(horizontal = 24.dp, vertical = 20.dp)
                                .widthIn(max = 520.dp)
                                .fillMaxWidth()
                        } else {
                            Modifier.fillMaxWidth()
                        },
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                role = GlassRole.SHEET,
                shape = sheetShape,
                hazeState = hazeState,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (boundedTablet) Modifier else Modifier.navigationBarsPadding())
                        .padding(bottom = 16.dp),
                ) {
                    if (showHandle) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(36.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(tokens.inkMuted.copy(alpha = 0.45f)),
                            )
                        }
                    }
                    content()
                }
            }
        }
    }
}
