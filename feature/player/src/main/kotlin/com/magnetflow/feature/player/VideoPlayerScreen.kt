package com.magnetflow.feature.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.SurfaceTexture
import android.media.AudioManager
import android.view.Surface
import android.view.TextureView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.magnetflow.core.designsystem.component.MagnetSatinSwitch
import com.magnetflow.core.designsystem.glass.GlassRole
import com.magnetflow.core.designsystem.glass.MagnetGlassSurface
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class PlayerDrawerTab {
    NONE,
    EPISODES,
    SUBTITLE,
    AUDIO,
    SPEED,
    SETTINGS,
}

@Composable
fun VideoPlayerScreen(
    infoHash: String,
    fileIndex: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VideoPlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MagnetTheme.colors
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }

    var isFullscreen by remember { mutableStateOf(false) }
    var isLocked by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var lockIconVisible by remember { mutableStateOf(true) }
    var activeDrawer by remember { mutableStateOf(PlayerDrawerTab.NONE) }
    var showOnlineSubSearch by remember { mutableStateOf(false) }
    var onlineSubQuery by remember { mutableStateOf("") }
    var isLongPressingSpeed by remember { mutableStateOf(false) }
    var previousSpeedBeforeLongPress by remember { mutableFloatStateOf(1.0f) }
    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var dragSeekTargetMs by remember { mutableLongStateOf(-1L) }

    val videoHazeState = rememberHazeState()

    LaunchedEffect(infoHash, fileIndex) {
        viewModel.load(infoHash, fileIndex)
    }

    LaunchedEffect(state.subtitleMessage) {
        state.subtitleMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearSubtitleMessage()
        }
    }

    // Auto-hide controls after controlsHideSec
    LaunchedEffect(controlsVisible, state.playerState.isPlaying, activeDrawer, state.controlsHideSec) {
        if (controlsVisible && state.playerState.isPlaying && activeDrawer == PlayerDrawerTab.NONE && !isLocked) {
            delay(state.controlsHideSec.coerceIn(2, 15) * 1000L)
            controlsVisible = false
        }
    }

    // Auto-hide unlock icon after lockHideSec (NO "已锁定屏幕" banner!)
    LaunchedEffect(isLocked, lockIconVisible, state.lockHideSec) {
        if (isLocked && lockIconVisible) {
            delay(state.lockHideSec.coerceIn(1, 10) * 1000L)
            lockIconVisible = false
        }
    }

    // Clear transient gesture HUD
    LaunchedEffect(gestureHudText) {
        if (gestureHudText != null) {
            delay(900L)
            gestureHudText = null
        }
    }

    fun applyOrientation(fullscreen: Boolean) {
        isFullscreen = fullscreen
        activity?.let { act ->
            act.requestedOrientation = if (fullscreen) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (fullscreen) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(act.window, act.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler {
        when {
            activeDrawer != PlayerDrawerTab.NONE -> activeDrawer = PlayerDrawerTab.NONE
            isLocked -> lockIconVisible = true
            isFullscreen -> applyOrientation(false)
            else -> onBack()
        }
    }

    val chipBg = Color.White.copy(alpha = 0.11f)
    val chipBorder = Color.White.copy(alpha = 0.18f)
    val selectedBg = Color.White.copy(alpha = 0.92f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (isFullscreen) Color.Black else colors.bgCanvas),
    ) {
        // Subtle ambient cover glow behind portrait player
        if (!isFullscreen && state.playerAmbientGlow && !state.coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = state.coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .alpha(if (colors.isDark) 0.28f else 0.18f)
                    .blur(64.dp),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, colors.bgCanvas))),
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Video Viewport + Gesture Layer
            Box(
                modifier = Modifier
                    .then(
                        if (isFullscreen) Modifier.fillMaxSize()
                        else Modifier.fillMaxWidth().statusBarsPadding().aspectRatio(16f / 9f),
                    )
                    .background(Color.Black)
                    .hazeSource(videoHazeState)
                    .pointerInput(isLocked, state.doubleTapSec, state.longPressSpeed, state.playerState.durationMs) {
                        detectTapGestures(
                            onTap = {
                                if (isLocked) {
                                    lockIconVisible = !lockIconVisible
                                } else if (activeDrawer != PlayerDrawerTab.NONE) {
                                    activeDrawer = PlayerDrawerTab.NONE
                                } else {
                                    controlsVisible = !controlsVisible
                                }
                            },
                            onDoubleTap = { offset ->
                                if (isLocked) return@detectTapGestures
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                when {
                                    offset.x < w * 0.35f -> {
                                        viewModel.seekRelative(-(state.doubleTapSec * 1000L))
                                        gestureHudText = "快退 ${state.doubleTapSec}s"
                                    }
                                    offset.x > w * 0.65f -> {
                                        viewModel.seekRelative(state.doubleTapSec * 1000L)
                                        gestureHudText = "快进 ${state.doubleTapSec}s"
                                    }
                                    else -> viewModel.togglePlayPause()
                                }
                            },
                            onLongPress = {
                                if (isLocked) return@detectTapGestures
                                previousSpeedBeforeLongPress = state.playerState.playbackSpeed
                                viewModel.setSpeed(state.longPressSpeed)
                                isLongPressingSpeed = true
                            },
                            onPress = {
                                tryAwaitRelease()
                                if (isLongPressingSpeed) {
                                    viewModel.setSpeed(previousSpeedBeforeLongPress)
                                    isLongPressingSpeed = false
                                }
                            },
                        )
                    }
                    .pointerInput(isLocked, state.playerState.durationMs) {
                        if (isLocked) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragStart = {
                                viewModel.setUserSeeking(true)
                                dragSeekTargetMs = state.playerState.positionMs
                            },
                            onDragEnd = {
                                if (dragSeekTargetMs >= 0L) {
                                    viewModel.seekTo(dragSeekTargetMs)
                                }
                                dragSeekTargetMs = -1L
                                viewModel.setUserSeeking(false)
                            },
                            onDragCancel = {
                                dragSeekTargetMs = -1L
                                viewModel.setUserSeeking(false)
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                val dur = state.playerState.durationMs.coerceAtLeast(1L)
                                val deltaMs = (dragAmount / size.width.coerceAtLeast(1)) * 90_000f
                                dragSeekTargetMs = (dragSeekTargetMs + deltaMs.toLong()).coerceIn(0L, dur)
                                gestureHudText = "${formatPlayerTime(dragSeekTargetMs)} / ${formatPlayerTime(dur)}"
                            },
                        )
                    }
                    .pointerInput(isLocked) {
                        if (isLocked) return@pointerInput
                        detectVerticalDragGestures { change, dragAmount ->
                            val isLeftHalf = change.position.x < size.width / 2f
                            if (isLeftHalf) {
                                activity?.window?.let { win ->
                                    val lp = win.attributes
                                    val cur = if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness
                                    val next = (cur - dragAmount / size.height.coerceAtLeast(1)).coerceIn(0.05f, 1.0f)
                                    lp.screenBrightness = next
                                    win.attributes = lp
                                    gestureHudText = "亮度 ${(next * 100).roundToInt()}%"
                                }
                            } else {
                                audioManager?.let { am ->
                                    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                    val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                                    if (kotlin.math.abs(dragAmount) > 12f) {
                                        val next = (cur + if (dragAmount < 0) 1 else -1).coerceIn(0, max)
                                        am.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                        gestureHudText = "音量 ${(next * 100f / max).roundToInt()}%"
                                    }
                                }
                            }
                        }
                    },
            ) {
                // TextureView surface for smooth predictive back & frosted overlay compositing
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                    viewModel.activeEngine()?.attachSurface(Surface(st))
                                }
                                override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit
                                override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                    viewModel.activeEngine()?.detachSurface()
                                    return true
                                }
                                override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                            }
                        }
                    },
                    update = { tv ->
                        tv.surfaceTexture?.let { viewModel.activeEngine()?.attachSurface(Surface(it)) }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                // Long-press speed pill
                androidx.compose.animation.AnimatedVisibility(
                    visible = isLongPressingSpeed,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 20.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .border(0.75.dp, chipBorder, CircleShape)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "${"%.1f".format(state.longPressSpeed)}x 快进中",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                // Transient gesture HUD (seek / volume / brightness / double-tap)
                androidx.compose.animation.AnimatedVisibility(
                    visible = gestureHudText != null && !isLongPressingSpeed,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.68f))
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = gestureHudText.orEmpty(),
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall.tnum(),
                        )
                    }
                }

                // Buffering / Error indicator (hide center Play/Pause so they never overlap)
                when {
                    state.isPreparing || state.playerState.isBuffering -> {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center).size(36.dp),
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                        )
                    }
                    state.errorMessage != null || state.playerState.error != null -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = state.errorMessage ?: state.playerState.error.orEmpty(),
                                color = Color.White,
                                fontSize = 13.sp,
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(chipBg)
                                    .border(0.75.dp, chipBorder, CircleShape)
                                    .clickable { viewModel.switchEngineAndRetry() }
                                    .padding(horizontal = 16.dp, vertical = 7.dp),
                            ) {
                                Text("切换内核重试", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    controlsVisible && !isLocked -> {
                        // Single clean centered Play/Pause button (NO ±10s flanking buttons!)
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.48f))
                                .border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                .clickable(onClick = viewModel::togglePlayPause),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (state.playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (state.playerState.isPlaying) "暂停" else "播放",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                }

                // Lock screen button ONLY (NO "已锁定屏幕" banner!)
                androidx.compose.animation.AnimatedVisibility(
                    visible = isLocked && lockIconVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 20.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .border(0.75.dp, chipBorder, CircleShape)
                            .clickable {
                                isLocked = false
                                controlsVisible = true
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Lock, "解锁", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }

                // Top & Bottom Overlay Controls (hidden when locked)
                androidx.compose.animation.AnimatedVisibility(
                    visible = controlsVisible && !isLocked,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Top bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                "返回",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp).clickable {
                                    if (isFullscreen) applyOrientation(false) else onBack()
                                },
                            )
                            Text(
                                text = state.title,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isFullscreen) {
                                Icon(
                                    Icons.Rounded.LockOpen,
                                    "锁屏",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp).clickable {
                                        isLocked = true
                                        lockIconVisible = true
                                    },
                                )
                            }
                        }

                        // Bottom bar (Fileway layout in fullscreen)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            val dur = state.playerState.durationMs.coerceAtLeast(1L)
                            val pos = if (dragSeekTargetMs >= 0L) dragSeekTargetMs else state.playerState.positionMs
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(formatPlayerTime(pos), color = Color.White, style = MaterialTheme.typography.labelMedium.tnum())
                                Slider(
                                    value = (pos.toFloat() / dur).coerceIn(0f, 1f),
                                    onValueChange = { frac ->
                                        viewModel.setUserSeeking(true)
                                        dragSeekTargetMs = (frac * dur).toLong()
                                    },
                                    onValueChangeFinished = {
                                        if (dragSeekTargetMs >= 0L) viewModel.seekTo(dragSeekTargetMs)
                                        dragSeekTargetMs = -1L
                                        viewModel.setUserSeeking(false)
                                    },
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color.White,
                                        activeTrackColor = Color.White,
                                        inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                                    ),
                                    modifier = Modifier.weight(1f).height(24.dp),
                                )
                                Text(formatPlayerTime(dur), color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium.tnum())
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                // Left: Play/Pause + icon-only Prev/Next
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(
                                        if (state.playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        "播放/暂停",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp).clickable(onClick = viewModel::togglePlayPause),
                                    )
                                    if (state.playlist.size > 1) {
                                        Icon(
                                            Icons.Rounded.SkipPrevious,
                                            "上一集",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp).clickable(onClick = viewModel::playPrevEpisode),
                                        )
                                        Icon(
                                            Icons.Rounded.SkipNext,
                                            "下一集",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp).clickable(onClick = viewModel::playNextEpisode),
                                        )
                                    }
                                }

                                // Right: Sub / Audio / Speed / Settings / Fullscreen
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if (isFullscreen) {
                                        if (state.playlist.size > 1) {
                                            Text("选集", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.clickable { activeDrawer = PlayerDrawerTab.EPISODES })
                                        }
                                        Text("字幕", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.clickable { showOnlineSubSearch = false; activeDrawer = PlayerDrawerTab.SUBTITLE })
                                        Text("音轨", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.clickable { activeDrawer = PlayerDrawerTab.AUDIO })
                                        Text(
                                            text = if (kotlin.math.abs(state.playerState.playbackSpeed - 1f) < 0.01f) "倍速" else "${"%.2f".format(state.playerState.playbackSpeed)}x",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium).tnum(),
                                            modifier = Modifier.clickable { activeDrawer = PlayerDrawerTab.SPEED },
                                        )
                                        Icon(
                                            Icons.Rounded.Settings,
                                            "设置",
                                            tint = Color.White,
                                            modifier = Modifier.size(19.dp).clickable { activeDrawer = PlayerDrawerTab.SETTINGS },
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                        contentDescription = if (isFullscreen) "退出全屏" else "全屏",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp).clickable { applyOrientation(!isFullscreen) },
                                    )
                                }
                            }
                        }
                    }
                }

                // Unified Dark Liquid-Glass Right Side Drawer (Fullscreen)
                androidx.compose.animation.AnimatedVisibility(
                    visible = isFullscreen && activeDrawer != PlayerDrawerTab.NONE,
                    enter = slideInHorizontally { it } + fadeIn(),
                    exit = slideOutHorizontally { it } + fadeOut(),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(320.dp),
                ) {
                    MagnetGlassSurface(
                        modifier = Modifier.fillMaxSize(),
                        role = GlassRole.PLAYER_DOCK,
                        hazeState = videoHazeState,
                        showBorder = true,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF141519).copy(alpha = 0.84f))
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = when (activeDrawer) {
                                        PlayerDrawerTab.EPISODES -> "选集"
                                        PlayerDrawerTab.SUBTITLE -> if (showOnlineSubSearch) "在线搜索字幕" else "字幕"
                                        PlayerDrawerTab.AUDIO -> "音轨"
                                        PlayerDrawerTab.SPEED -> "倍速"
                                        PlayerDrawerTab.SETTINGS -> "播放设置"
                                        PlayerDrawerTab.NONE -> ""
                                    },
                                    color = Color.White,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Icon(
                                    Icons.Rounded.Close,
                                    "关闭",
                                    tint = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp).clickable { activeDrawer = PlayerDrawerTab.NONE },
                                )
                            }

                            when (activeDrawer) {
                                PlayerDrawerTab.SPEED -> {
                                    val speed = state.playerState.playbackSpeed
                                    val presets = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                                    // 3x2 symmetric grid
                                    presets.chunked(3).forEach { row ->
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            row.forEach { preset ->
                                                val active = kotlin.math.abs(speed - preset) < 0.005f
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(38.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(if (active) selectedBg else chipBg)
                                                        .border(0.75.dp, if (active) Color.Transparent else chipBorder, RoundedCornerShape(10.dp))
                                                        .clickable { viewModel.setSpeed(preset) },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = "${preset}x",
                                                        color = if (active) Color.Black else Color.White,
                                                        style = MaterialTheme.typography.labelLarge.tnum(),
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("精细倍速", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                                        Text(
                                            text = "${"%.2f".format(speed)}x",
                                            color = Color.White,
                                            style = MaterialTheme.typography.titleSmall.tnum(),
                                        )
                                    }
                                    Slider(
                                        value = speed.coerceIn(0.10f, 5.00f),
                                        onValueChange = { raw ->
                                            val rounded = (raw * 100f).roundToInt() / 100f
                                            viewModel.setSpeed(rounded)
                                        },
                                        valueRange = 0.10f..5.00f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = Color.White,
                                            activeTrackColor = Color.White,
                                            inactiveTrackColor = Color.White.copy(alpha = 0.2f),
                                        ),
                                    )
                                    // 3 physical fine-tune buttons: -0.01 / 1.0x / +0.01
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(
                                            "-0.01" to { viewModel.setSpeed((speed - 0.01f).coerceIn(0.10f, 5.00f)) },
                                            "1.0x" to { viewModel.setSpeed(1.0f) },
                                            "+0.01" to { viewModel.setSpeed((speed + 0.01f).coerceIn(0.10f, 5.00f)) },
                                        ).forEach { (label, action) ->
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(36.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(chipBg)
                                                    .border(0.75.dp, chipBorder, RoundedCornerShape(10.dp))
                                                    .clickable(onClick = action),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge.tnum())
                                            }
                                        }
                                    }
                                }

                                PlayerDrawerTab.SUBTITLE -> {
                                    if (!showOnlineSubSearch) {
                                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            item {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(chipBg)
                                                        .border(0.75.dp, chipBorder, RoundedCornerShape(12.dp))
                                                        .clickable { viewModel.selectSubtitleTrack(-1) }
                                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                                ) {
                                                    Text("关闭字幕", color = Color.White, fontSize = 13.sp)
                                                }
                                            }
                                            items(state.playerState.subtitleTracks, key = { it.id }) { track ->
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(if (track.selected) selectedBg else chipBg)
                                                        .border(0.75.dp, if (track.selected) Color.Transparent else chipBorder, RoundedCornerShape(12.dp))
                                                        .clickable { viewModel.selectSubtitleTrack(track.id) }
                                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                                ) {
                                                    Text(track.title, color = if (track.selected) Color.Black else Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                            item {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(chipBg)
                                                        .border(0.75.dp, chipBorder, RoundedCornerShape(12.dp))
                                                        .clickable {
                                                            onlineSubQuery = state.title
                                                            showOnlineSubSearch = true
                                                            viewModel.searchOnlineSubtitles(state.title)
                                                        }
                                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text("在线搜索字幕", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                                    Icon(Icons.Rounded.ChevronRight, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(36.dp)
                                                    .clip(CircleShape)
                                                    .background(chipBg)
                                                    .border(0.75.dp, chipBorder, CircleShape)
                                                    .padding(horizontal = 12.dp),
                                                contentAlignment = Alignment.CenterStart,
                                            ) {
                                                BasicTextField(
                                                    value = onlineSubQuery,
                                                    onValueChange = { onlineSubQuery = it },
                                                    singleLine = true,
                                                    textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.White, fontSize = 12.5.sp),
                                                    cursorBrush = SolidColor(Color.White),
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(selectedBg)
                                                    .clickable { viewModel.searchOnlineSubtitles(onlineSubQuery) },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(Icons.Rounded.Search, "搜索", tint = Color.Black, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        if (state.isSearchingSubtitles) {
                                            Box(Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
                                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = Color.White)
                                            }
                                        } else {
                                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(state.onlineSubtitles, key = { it.id }) { sub ->
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .background(chipBg)
                                                            .border(0.75.dp, chipBorder, RoundedCornerShape(12.dp))
                                                            .clickable { viewModel.downloadAndAttachSubtitle(sub) }
                                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                                    ) {
                                                        Text(sub.title, color = Color.White, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text("${sub.source} · ${sub.language} · ${sub.format.uppercase()}", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                PlayerDrawerTab.AUDIO -> {
                                    if (state.playerState.audioTracks.isEmpty()) {
                                        Text("当前视频仅包含默认音轨", color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp)
                                    } else {
                                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(state.playerState.audioTracks, key = { it.id }) { track ->
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(if (track.selected) selectedBg else chipBg)
                                                        .border(0.75.dp, if (track.selected) Color.Transparent else chipBorder, RoundedCornerShape(12.dp))
                                                        .clickable { viewModel.selectAudioTrack(track.id) }
                                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                                ) {
                                                    Text(track.title, color = if (track.selected) Color.Black else Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                    }
                                }

                                PlayerDrawerTab.EPISODES -> {
                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(state.playlist, key = { it.index }) { ep ->
                                            val active = ep.index == state.fileIndex
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(if (active) selectedBg else chipBg)
                                                    .border(0.75.dp, if (active) Color.Transparent else chipBorder, RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        viewModel.load(state.infoHash, ep.index, forceReload = true)
                                                        activeDrawer = PlayerDrawerTab.NONE
                                                    }
                                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                            ) {
                                                Text(ep.name, color = if (active) Color.Black else Color.White, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }

                                PlayerDrawerTab.SETTINGS -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(chipBg)
                                            .border(0.75.dp, chipBorder, RoundedCornerShape(12.dp))
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("播放器氛围取色", color = Color.White, fontSize = 13.sp)
                                        MagnetSatinSwitch(
                                            checked = state.playerAmbientGlow,
                                            onCheckedChange = viewModel::setPlayerAmbientGlow,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(chipBg)
                                            .border(0.75.dp, chipBorder, RoundedCornerShape(12.dp))
                                            .clickable { viewModel.switchEngineAndRetry() }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                    ) {
                                        Text("切换内核（当前：${state.activeEngineType.name}）", color = Color.White, fontSize = 13.sp)
                                    }
                                }

                                PlayerDrawerTab.NONE -> Unit
                            }
                        }
                    }
                }
            }

            // Portrait Info & Action Strip below video
            if (!isFullscreen) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = state.title.ifBlank { "加载中…" },
                        color = colors.inkPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(
                            Icons.Rounded.ClosedCaption to "字幕",
                            Icons.Rounded.Audiotrack to "音轨",
                            Icons.Rounded.Speed to "${"%.1f".format(state.playerState.playbackSpeed)}x",
                        ).forEachIndexed { idx, (icon, label) ->
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.bgRecessed)
                                    .clickable {
                                        applyOrientation(true)
                                        activeDrawer = when (idx) {
                                            0 -> PlayerDrawerTab.SUBTITLE
                                            1 -> PlayerDrawerTab.AUDIO
                                            else -> PlayerDrawerTab.SPEED
                                        }
                                    },
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(icon, null, tint = colors.inkPrimary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(label, color = colors.inkPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    if (state.playlist.size > 1) {
                        Text("选集（${state.playlist.size}）", color = colors.inkSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(state.playlist, key = { it.index }) { ep ->
                                val active = ep.index == state.fileIndex
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (active) colors.actionBg else colors.bgSurface)
                                        .border(0.5.dp, colors.hairline, RoundedCornerShape(14.dp))
                                        .clickable { viewModel.load(state.infoHash, ep.index, forceReload = true) }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(Icons.Rounded.VideoLibrary, null, tint = if (active) colors.actionFg else colors.inkMuted, modifier = Modifier.size(16.dp))
                                    Text(ep.name, color = if (active) colors.actionFg else colors.inkPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatPlayerTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
