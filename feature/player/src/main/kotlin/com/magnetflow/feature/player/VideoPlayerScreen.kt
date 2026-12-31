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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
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
import com.magnetflow.core.designsystem.glass.MagnetGlassBottomSheet
import com.magnetflow.core.designsystem.glass.MagnetGlassSurface
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class PlayerMenuTab {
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
    var activeDrawer by remember { mutableStateOf(PlayerMenuTab.NONE) }
    var portraitSheet by remember { mutableStateOf(PlayerMenuTab.NONE) }
    var showOnlineSubSearch by remember { mutableStateOf(false) }
    var onlineSubQuery by remember { mutableStateOf("") }
    var isLongPressingSpeed by remember { mutableStateOf(false) }
    var previousSpeedBeforeLongPress by remember { mutableFloatStateOf(1.0f) }
    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var dragSeekTargetMs by remember { mutableLongStateOf(-1L) }
    var boundSurface by remember { mutableStateOf<Surface?>(null) }
    var boundEngine by remember { mutableStateOf<com.magnetflow.core.player.PlayerEngine?>(null) }
    var surfaceSize by remember { mutableStateOf(0 to 0) }

    val videoHazeState = rememberHazeState()

    LaunchedEffect(infoHash, fileIndex) {
        viewModel.load(infoHash, fileIndex)
    }

    LaunchedEffect(state.streamUrl, boundSurface) {
        val activeEngine = viewModel.activeEngine()
        val surface = boundSurface
        if (activeEngine != null && surface != null && boundEngine !== activeEngine) {
            boundEngine?.detachSurface()
            activeEngine.attachSurface(surface)
            if (surfaceSize.first > 0 && surfaceSize.second > 0) {
                activeEngine.setSurfaceSize(surfaceSize.first, surfaceSize.second)
            }
            boundEngine = activeEngine
        }
    }

    LaunchedEffect(state.subtitleMessage) {
        state.subtitleMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearSubtitleMessage()
        }
    }

    LaunchedEffect(controlsVisible, state.playerState.isPlaying, activeDrawer, state.controlsHideSec) {
        if (controlsVisible && state.playerState.isPlaying && activeDrawer == PlayerMenuTab.NONE && !isLocked) {
            delay(state.controlsHideSec.coerceIn(2, 15) * 1000L)
            controlsVisible = false
        }
    }

    LaunchedEffect(isLocked, lockIconVisible, state.lockHideSec) {
        if (isLocked && lockIconVisible) {
            delay(state.lockHideSec.coerceIn(1, 10) * 1000L)
            lockIconVisible = false
        }
    }

    LaunchedEffect(gestureHudText) {
        if (gestureHudText != null) {
            delay(900L)
            gestureHudText = null
        }
    }

    fun applyOrientation(fullscreen: Boolean) {
        isFullscreen = fullscreen
        portraitSheet = PlayerMenuTab.NONE
        activeDrawer = PlayerMenuTab.NONE
        activity?.let { act ->
            act.requestedOrientation = if (fullscreen) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (fullscreen) controller.hide(WindowInsetsCompat.Type.systemBars())
            else controller.show(WindowInsetsCompat.Type.systemBars())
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
            portraitSheet != PlayerMenuTab.NONE -> portraitSheet = PlayerMenuTab.NONE
            activeDrawer != PlayerMenuTab.NONE -> activeDrawer = PlayerMenuTab.NONE
            isLocked -> lockIconVisible = true
            isFullscreen -> applyOrientation(false)
            else -> onBack()
        }
    }

    val tele = state.streamTelemetry
    val liveRateLabel = if (tele.downloadRateBytesPerSec > 0L) {
        formatSpeed(tele.downloadRateBytesPerSec)
    } else ""
    val liveStatusLine = when {
        state.errorMessage != null || state.playerState.error != null -> "连接中断"
        state.isPreparing || state.playerState.isBuffering -> buildList {
            add(tele.stage.ifBlank { "缓冲中…" })
            if (tele.peers > 0) add("${tele.peers} 节点")
            if (liveRateLabel.isNotBlank()) add(liveRateLabel)
        }.joinToString(" · ")
        liveRateLabel.isNotBlank() -> "$liveRateLabel · 边下边播"
        else -> "边下边播"
    }

    val chipBg = Color.White.copy(alpha = 0.11f)
    val chipBorder = Color.White.copy(alpha = 0.18f)
    val selectedBg = Color.White.copy(alpha = 0.92f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (isFullscreen) Color.Black else colors.bgCanvas),
    ) {
        // 1:1 Prototype Ambient Cover Glow behind Portrait Top Bar & Cinema Stage
        if (!isFullscreen && state.playerAmbientGlow && !state.coverUrl.isNullOrBlank()) {
            Box(modifier = Modifier.fillMaxWidth().height(420.dp)) {
                AsyncImage(
                    model = state.coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (colors.isDark) 0.44f else 0.28f)
                        .blur(70.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, colors.bgCanvas))),
                )
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // 1:1 Prototype Portrait Top Bar
            if (!isFullscreen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.bgRecessed)
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回", tint = colors.inkPrimary, modifier = Modifier.size(18.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.title.ifBlank { "正在准备…" },
                            color = colors.inkPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = liveStatusLine,
                            color = colors.inkMuted,
                            style = MaterialTheme.typography.labelMedium.tnum(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 1.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.bgRecessed)
                            .clickable {
                                runCatching { activity?.enterPictureInPictureMode() }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.PictureInPictureAlt, "画中画", tint = colors.inkPrimary, modifier = Modifier.size(17.dp))
                    }
                }
            }

            // 16:9 Cinema Stage (Rounded 20dp floating card in portrait, full-bleed in fullscreen)
            Box(
                modifier = Modifier
                    .then(
                        if (isFullscreen) Modifier.fillMaxSize()
                        else Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .shadow(elevation = 16.dp, shape = RoundedCornerShape(20.dp), clip = false)
                            .clip(RoundedCornerShape(20.dp))
                            .aspectRatio(16f / 9f),
                    )
                    .background(Color.Black)
                    .hazeSource(videoHazeState)
                    .pointerInput(isLocked, state.doubleTapSec, state.longPressSpeed, state.playerState.durationMs) {
                        detectTapGestures(
                            onTap = {
                                when {
                                    isLocked -> lockIconVisible = !lockIconVisible
                                    activeDrawer != PlayerMenuTab.NONE -> activeDrawer = PlayerMenuTab.NONE
                                    else -> controlsVisible = !controlsVisible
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
                                if (dragSeekTargetMs >= 0L) viewModel.seekTo(dragSeekTargetMs)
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
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                    val surface = Surface(st)
                                    boundSurface?.release()
                                    boundSurface = surface
                                    surfaceSize = w to h
                                    val active = viewModel.activeEngine()
                                    if (active != null) {
                                        active.attachSurface(surface)
                                        active.setSurfaceSize(w, h)
                                        boundEngine = active
                                    }
                                }
                                override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                                    surfaceSize = w to h
                                    boundEngine?.setSurfaceSize(w, h)
                                }
                                override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                    boundEngine?.detachSurface()
                                    boundEngine = null
                                    boundSurface?.release()
                                    boundSurface = null
                                    return true
                                }
                                override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                // Subtle cinema gradient scrim
                if (!isLocked && (controlsVisible || !isFullscreen)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = if (isFullscreen) 0.45f else 0.15f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.78f),
                                    ),
                                ),
                            ),
                    )
                }

                // Long-press speed pill
                androidx.compose.animation.AnimatedVisibility(
                    visible = isLongPressingSpeed,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .border(0.75.dp, chipBorder, CircleShape)
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                    ) {
                        Text("${"%.1f".format(state.longPressSpeed)}x 快进中", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Gesture HUD
                androidx.compose.animation.AnimatedVisibility(
                    visible = gestureHudText != null && !isLongPressingSpeed,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.68f))
                            .border(0.75.dp, chipBorder, CircleShape)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text(gestureHudText.orEmpty(), color = Color.White, style = MaterialTheme.typography.labelLarge.tnum())
                    }
                }

                // Live Buffer Pill / Error State / Single Centered Play-Pause
                when {
                    state.errorMessage != null || state.playerState.error != null -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center).padding(horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = state.errorMessage ?: state.playerState.error.orEmpty(),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .clickable { viewModel.load(state.infoHash, state.fileIndex, forceReload = true) }
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                ) {
                                    Text("重试连接", color = Color.Black, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(chipBg)
                                        .border(0.75.dp, chipBorder, CircleShape)
                                        .clickable { viewModel.switchEngineAndRetry() }
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                ) {
                                    Text("切换内核", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }

                    state.isPreparing || state.playerState.isBuffering -> {
                        Row(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.56f))
                                .border(0.75.dp, chipBorder, CircleShape)
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = Color.White)
                            Text(
                                text = liveStatusLine,
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium).tnum(),
                                maxLines = 1,
                            )
                        }
                    }

                    controlsVisible && !isLocked -> {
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
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }

                // Auto-hiding left-center lock button (Fullscreen ONLY, NO bottom lock text!)
                androidx.compose.animation.AnimatedVisibility(
                    visible = isFullscreen && ((isLocked && lockIconVisible) || (!isLocked && controlsVisible)),
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 20.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.52f))
                            .border(0.75.dp, chipBorder, CircleShape)
                            .clickable {
                                if (isLocked) {
                                    isLocked = false
                                    controlsVisible = true
                                } else {
                                    isLocked = true
                                    lockIconVisible = true
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = if (isLocked) "解锁" else "锁屏",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // Stage Bottom Scrub Bar (always shown in portrait, auto-hidden in fullscreen)
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isLocked && (controlsVisible || !isFullscreen),
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (isFullscreen) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopCenter)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowBack,
                                    "退出全屏",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp).clickable { applyOrientation(false) },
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
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            val dur = state.playerState.durationMs.coerceAtLeast(1L)
                            val pos = if (dragSeekTargetMs >= 0L) dragSeekTargetMs else state.playerState.positionMs
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(formatPlayerTime(pos), color = Color.White.copy(alpha = 0.92f), style = MaterialTheme.typography.labelSmall.tnum())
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
                                    modifier = Modifier.weight(1f).height(22.dp),
                                )
                                Text(formatPlayerTime(dur), color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.labelSmall.tnum())
                                if (!isFullscreen) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.45f))
                                            .clickable { applyOrientation(true) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Fullscreen, "全屏", tint = Color.White, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }

                            if (isFullscreen) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Icon(
                                            if (state.playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            "播放/暂停",
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp).clickable(onClick = viewModel::togglePlayPause),
                                        )
                                        if (state.playlist.size > 1) {
                                            Icon(Icons.Rounded.SkipPrevious, "上一集", tint = Color.White, modifier = Modifier.size(22.dp).clickable(onClick = viewModel::playPrevEpisode))
                                            Icon(Icons.Rounded.SkipNext, "下一集", tint = Color.White, modifier = Modifier.size(22.dp).clickable(onClick = viewModel::playNextEpisode))
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        if (state.playlist.size > 1) {
                                            Text("选集", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.clickable { activeDrawer = PlayerMenuTab.EPISODES })
                                        }
                                        Text("字幕", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.clickable { showOnlineSubSearch = false; activeDrawer = PlayerMenuTab.SUBTITLE })
                                        Text("音轨", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.clickable { activeDrawer = PlayerMenuTab.AUDIO })
                                        Text(
                                            text = formatSpeedChip(state.playerState.playbackSpeed),
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium).tnum(),
                                            modifier = Modifier.clickable { activeDrawer = PlayerMenuTab.SPEED },
                                        )
                                        Icon(Icons.Rounded.Settings, "设置", tint = Color.White, modifier = Modifier.size(19.dp).clickable { activeDrawer = PlayerMenuTab.SETTINGS })
                                        Icon(Icons.Rounded.FullscreenExit, "退出全屏", tint = Color.White, modifier = Modifier.size(22.dp).clickable { applyOrientation(false) })
                                    }
                                }
                            }
                        }
                    }
                }

                // Fullscreen Unified Dark Liquid-Glass Side Drawer
                androidx.compose.animation.AnimatedVisibility(
                    visible = isFullscreen && activeDrawer != PlayerMenuTab.NONE,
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
                        PlayerMenuContent(
                            tab = activeDrawer,
                            state = state,
                            isDarkGlass = true,
                            showOnlineSubSearch = showOnlineSubSearch,
                            onlineSubQuery = onlineSubQuery,
                            onChangeOnlineSubQuery = { onlineSubQuery = it },
                            onToggleOnlineSubSearch = { showOnlineSubSearch = it },
                            onClose = { activeDrawer = PlayerMenuTab.NONE },
                            viewModel = viewModel,
                        )
                    }
                }
            }

            // 1:1 Prototype Portrait Action Pills (Open IN-PLACE Frosted Bottom Sheets — NEVER force fullscreen!)
            if (!isFullscreen) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item {
                        PortraitPillButton(label = formatSpeedChip(state.playerState.playbackSpeed), icon = null) {
                            portraitSheet = PlayerMenuTab.SPEED
                        }
                    }
                    item {
                        PortraitPillButton(label = "字幕", icon = Icons.Rounded.ClosedCaption) {
                            showOnlineSubSearch = false
                            portraitSheet = PlayerMenuTab.SUBTITLE
                        }
                    }
                    item {
                        PortraitPillButton(label = "音轨", icon = Icons.Rounded.Audiotrack) {
                            portraitSheet = PlayerMenuTab.AUDIO
                        }
                    }
                    item {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colors.bgRecessed)
                                .clickable { portraitSheet = PlayerMenuTab.SETTINGS },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Tune, "播放设置", tint = colors.inkPrimary, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.hairline))

                // 16-Frame Progressive Sprite Preview Strip
                if (state.spriteFrames.any { it != null }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("进度预览", color = colors.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Text(
                                text = if (state.spriteExpanded) "收起" else "全部 16 帧",
                                color = colors.inkMuted,
                                fontSize = 12.sp,
                                modifier = Modifier.clickable(onClick = viewModel::toggleSpriteExpanded),
                            )
                        }
                        if (state.spriteExpanded) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(4),
                                modifier = Modifier.fillMaxWidth().height(200.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                itemsIndexed(state.spriteFrames) { idx, bmp ->
                                    val ts = state.spriteTimestamps.getOrNull(idx) ?: 0L
                                    Box(
                                        modifier = Modifier
                                            .aspectRatio(16f / 9f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.bgRecessed)
                                            .clickable { viewModel.seekTo(ts) },
                                    ) {
                                        if (bmp != null) {
                                            Image(bmp.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        }
                                        Text(
                                            formatPlayerTime(ts),
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp).background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(4.dp)).padding(horizontal = 3.dp),
                                        )
                                    }
                                }
                            }
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                itemsIndexed(state.spriteFrames) { idx, bmp ->
                                    val ts = state.spriteTimestamps.getOrNull(idx) ?: 0L
                                    Box(
                                        modifier = Modifier
                                            .width(86.dp)
                                            .aspectRatio(16f / 9f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.bgRecessed)
                                            .clickable { viewModel.seekTo(ts) },
                                    ) {
                                        if (bmp != null) {
                                            Image(bmp.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        }
                                        Text(
                                            formatPlayerTime(ts),
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp).background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(4.dp)).padding(horizontal = 3.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.hairline))
                }

                // Playlist Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text("播放列表 (${state.playlist.size})", color = colors.inkMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 8.dp))
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(state.playlist, key = { it.index }) { ep ->
                            val active = ep.index == state.fileIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.bgRecessed else Color.Transparent)
                                    .clickable { viewModel.load(state.infoHash, ep.index, forceReload = true) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ep.name,
                                        color = if (active) colors.inkPrimary else colors.inkSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(formatSpeedOrSize(ep.sizeBytes), color = colors.inkMuted, style = MaterialTheme.typography.labelSmall.tnum(), modifier = Modifier.padding(top = 2.dp))
                                }
                                if (active) {
                                    Box(Modifier.size(6.dp).clip(CircleShape).background(colors.inkPrimary))
                                }
                            }
                        }
                    }
                }
            }
        }

        // In-Place Portrait Frosted Bottom Sheet (NO forced fullscreen!)
        MagnetGlassBottomSheet(
            visible = !isFullscreen && portraitSheet != PlayerMenuTab.NONE,
            onDismissRequest = { portraitSheet = PlayerMenuTab.NONE },
        ) {
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                PlayerMenuContent(
                    tab = portraitSheet,
                    state = state,
                    isDarkGlass = false,
                    showOnlineSubSearch = showOnlineSubSearch,
                    onlineSubQuery = onlineSubQuery,
                    onChangeOnlineSubQuery = { onlineSubQuery = it },
                    onToggleOnlineSubSearch = { showOnlineSubSearch = it },
                    onClose = { portraitSheet = PlayerMenuTab.NONE },
                    viewModel = viewModel,
                )
            }
        }
    }
}

@Composable
private fun PortraitPillButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    onClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(CircleShape)
            .background(colors.bgRecessed)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) {
            Icon(icon, null, tint = colors.inkSecondary, modifier = Modifier.size(15.dp))
        }
        Text(
            text = label,
            color = colors.inkPrimary,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium).tnum(),
        )
    }
}

@Composable
private fun PlayerMenuContent(
    tab: PlayerMenuTab,
    state: VideoPlayerUiState,
    isDarkGlass: Boolean,
    showOnlineSubSearch: Boolean,
    onlineSubQuery: String,
    onChangeOnlineSubQuery: (String) -> Unit,
    onToggleOnlineSubSearch: (Boolean) -> Unit,
    onClose: () -> Unit,
    viewModel: VideoPlayerViewModel,
) {
    val colors = MagnetTheme.colors
    val fg = if (isDarkGlass) Color.White else colors.inkPrimary
    val fgMuted = if (isDarkGlass) Color.White.copy(alpha = 0.65f) else colors.inkMuted
    val chipBg = if (isDarkGlass) Color.White.copy(alpha = 0.11f) else colors.bgRecessed
    val chipBorder = if (isDarkGlass) Color.White.copy(alpha = 0.18f) else colors.hairline
    val selBg = if (isDarkGlass) Color.White.copy(alpha = 0.92f) else colors.actionBg
    val selFg = if (isDarkGlass) Color.Black else colors.actionFg

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isDarkGlass) Modifier.fillMaxHeight().background(Color(0xFF141519).copy(alpha = 0.84f)) else Modifier)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = when (tab) {
                    PlayerMenuTab.EPISODES -> "选集 (${state.playlist.size})"
                    PlayerMenuTab.SUBTITLE -> if (showOnlineSubSearch) "在线搜索字幕" else "字幕"
                    PlayerMenuTab.AUDIO -> "音轨"
                    PlayerMenuTab.SPEED -> "播放倍速"
                    PlayerMenuTab.SETTINGS -> "播放设置"
                    PlayerMenuTab.NONE -> ""
                },
                color = fg,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (isDarkGlass) {
                Icon(Icons.Rounded.Close, "关闭", tint = fgMuted, modifier = Modifier.size(20.dp).clickable(onClick = onClose))
            }
        }

        when (tab) {
            PlayerMenuTab.SPEED -> {
                val speed = state.playerState.playbackSpeed
                listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).chunked(3).forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { preset ->
                            val active = kotlin.math.abs(speed - preset) < 0.005f
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) selBg else chipBg)
                                    .border(0.75.dp, if (active) Color.Transparent else chipBorder, RoundedCornerShape(10.dp))
                                    .clickable { viewModel.setSpeed(preset) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("${preset}x", color = if (active) selFg else fg, style = MaterialTheme.typography.labelLarge.tnum())
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("自定义微调", color = fgMuted, fontSize = 12.sp)
                    Text("${"%.2f".format(speed)}x", color = fg, style = MaterialTheme.typography.titleSmall.tnum())
                }
                Slider(
                    value = speed.coerceIn(0.10f, 5.00f),
                    onValueChange = { viewModel.setSpeed((it * 100f).roundToInt() / 100f) },
                    valueRange = 0.10f..5.00f,
                    colors = SliderDefaults.colors(
                        thumbColor = fg,
                        activeTrackColor = fg,
                        inactiveTrackColor = fgMuted.copy(alpha = 0.25f),
                    ),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "-0.01" to { viewModel.setSpeed((speed - 0.01f).coerceIn(0.10f, 5.00f)) },
                        "1.0x" to { viewModel.setSpeed(1.0f) },
                        "+0.01" to { viewModel.setSpeed((speed + 0.01f).coerceIn(0.10f, 5.00f)) },
                    ).forEach { (label, act) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(chipBg)
                                .border(0.75.dp, chipBorder, RoundedCornerShape(10.dp))
                                .clickable(onClick = act),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, color = fg, style = MaterialTheme.typography.labelLarge.tnum())
                        }
                    }
                }
            }

            PlayerMenuTab.SUBTITLE -> {
                if (!showOnlineSubSearch) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(chipBg).border(0.75.dp, chipBorder, RoundedCornerShape(12.dp)).clickable { viewModel.selectSubtitleTrack(-1) }.padding(horizontal = 14.dp, vertical = 11.dp),
                        ) {
                            Text("关闭字幕", color = fg, fontSize = 13.sp)
                        }
                        state.playerState.subtitleTracks.forEach { track ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (track.selected) selBg else chipBg).border(0.75.dp, if (track.selected) Color.Transparent else chipBorder, RoundedCornerShape(12.dp)).clickable { viewModel.selectSubtitleTrack(track.id) }.padding(horizontal = 14.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(track.title, color = if (track.selected) selFg else fg, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (track.selected) Icon(Icons.Rounded.Check, null, tint = selFg, modifier = Modifier.size(16.dp))
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(chipBg).border(0.75.dp, chipBorder, RoundedCornerShape(12.dp)).clickable {
                                onChangeOnlineSubQuery(state.title)
                                onToggleOnlineSubSearch(true)
                                viewModel.searchOnlineSubtitles(state.title)
                            }.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("在线搜索字幕", color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Icon(Icons.Rounded.ChevronRight, null, tint = fgMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.weight(1f).height(36.dp).clip(CircleShape).background(chipBg).border(0.75.dp, chipBorder, CircleShape).padding(horizontal = 12.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            BasicTextField(
                                value = onlineSubQuery,
                                onValueChange = onChangeOnlineSubQuery,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(color = fg, fontSize = 12.5.sp),
                                cursorBrush = SolidColor(fg),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Box(
                            modifier = Modifier.size(36.dp).clip(CircleShape).background(selBg).clickable { viewModel.searchOnlineSubtitles(onlineSubQuery) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Search, "搜索", tint = selFg, modifier = Modifier.size(17.dp))
                        }
                    }
                    if (state.isSearchingSubtitles) {
                        Box(Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = fg)
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.onlineSubtitles.take(8).forEach { sub ->
                                Column(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(chipBg).border(0.75.dp, chipBorder, RoundedCornerShape(12.dp)).clickable { viewModel.downloadAndAttachSubtitle(sub) }.padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Text(sub.title, color = fg, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${sub.source} · ${sub.language} · ${sub.format.uppercase()}", color = fgMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                                }
                            }
                            if (state.subtitleSearchError != null) {
                                Text(state.subtitleSearchError, color = fgMuted, fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }

            PlayerMenuTab.AUDIO -> {
                if (state.playerState.audioTracks.isEmpty()) {
                    Text("当前视频仅包含默认音轨", color = fgMuted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.playerState.audioTracks.forEach { track ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (track.selected) selBg else chipBg).border(0.75.dp, if (track.selected) Color.Transparent else chipBorder, RoundedCornerShape(12.dp)).clickable { viewModel.selectAudioTrack(track.id) }.padding(horizontal = 14.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(track.title, color = if (track.selected) selFg else fg, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (track.selected) Icon(Icons.Rounded.Check, null, tint = selFg, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            PlayerMenuTab.EPISODES -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.playlist, key = { it.index }) { ep ->
                        val active = ep.index == state.fileIndex
                        Box(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (active) selBg else chipBg).border(0.75.dp, if (active) Color.Transparent else chipBorder, RoundedCornerShape(12.dp)).clickable {
                                viewModel.load(state.infoHash, ep.index, forceReload = true)
                                onClose()
                            }.padding(horizontal = 14.dp, vertical = 11.dp),
                        ) {
                            Text(ep.name, color = if (active) selFg else fg, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            PlayerMenuTab.SETTINGS -> {
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(chipBg).border(0.75.dp, chipBorder, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("播放器氛围取色", color = fg, fontSize = 13.sp)
                    MagnetSatinSwitch(checked = state.playerAmbientGlow, onCheckedChange = viewModel::setPlayerAmbientGlow)
                }
                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(chipBg).border(0.75.dp, chipBorder, RoundedCornerShape(12.dp)).clickable { viewModel.switchEngineAndRetry() }.padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Text("切换播放内核（当前：${state.activeEngineType.name}）", color = fg, fontSize = 13.sp)
                }
            }

            PlayerMenuTab.NONE -> Unit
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

private fun formatSpeed(bps: Long): String {
    return when {
        bps >= 1024L * 1024L -> "%.1f MB/s".format(bps / (1024.0 * 1024.0))
        bps >= 1024L -> "${bps / 1024L} KB/s"
        else -> "$bps B/s"
    }
}

private fun formatSpeedOrSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) "%.2f GB".format(mb / 1024.0) else "%.1f MB".format(mb)
}

private fun formatSpeedChip(speed: Float): String =
    if (kotlin.math.abs(speed - 1.0f) < 0.005f) "1.0x" else "${"%.2f".format(speed).trimEnd('0').trimEnd('.')}x"
