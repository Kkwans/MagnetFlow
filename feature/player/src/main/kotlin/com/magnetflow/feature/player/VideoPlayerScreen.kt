package com.magnetflow.feature.player

import android.app.Activity
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.palette.graphics.Palette
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.magnetflow.core.designsystem.glass.GlassRole
import com.magnetflow.core.designsystem.glass.MagnetGlassBottomSheet
import com.magnetflow.core.designsystem.glass.MagnetGlassSurface
import com.magnetflow.core.designsystem.theme.MagnetMotion
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import com.magnetflow.core.model.GlassStyle
import com.magnetflow.core.model.PlayerEngineType
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay

private val SPEED_OPTIONS = listOf(3.0f, 2.0f, 1.5f, 1.25f, 1.0f, 0.75f)
private val SKIP_INTRO_OPTIONS = listOf(0, 15, 30, 90)

@Composable
fun VideoPlayerScreen(
    infoHash: String,
    fileIndex: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VideoPlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    val colors = MagnetTheme.colors
    val glassStyle = MagnetTheme.glassStyle

    var isFullscreen by remember { mutableStateOf(false) }
    var isLocked by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showTracksSheet by remember { mutableStateOf(false) }
    var showSkipIntroSheet by remember { mutableStateOf(false) }
    var showEpisodeDrawer by remember { mutableStateOf(false) }

    // Extract dynamic ambient color from cover image using Palette
    var extractedAmbientColor by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(state.coverUrl, state.playerAmbientGlow) {
        val url = state.coverUrl
        if (url.isNullOrBlank() || !state.playerAmbientGlow) {
            extractedAmbientColor = null
            return@LaunchedEffect
        }
        runCatching {
            val loader = ImageLoader(context)
            val req = ImageRequest.Builder(context)
                .data(url)
                .allowHardware(false)
                .size(128)
                .build()
            val bmp = loader.execute(req).image?.toBitmap() ?: return@runCatching
            val palette = Palette.from(bmp).generate()
            val rgb = palette.getVibrantColor(palette.getDominantColor(palette.getMutedColor(0)))
            if (rgb != 0) extractedAmbientColor = Color(rgb)
        }
    }

    LaunchedEffect(infoHash, fileIndex) {
        viewModel.load(infoHash, fileIndex)
    }

    val ps = state.playerState
    val isBufferingOrPreparing = state.isPreparing || ps.isBuffering
    val errorText = state.errorMessage ?: ps.error
    val hasError = errorText != null

    // Auto-hide transport controls after 3s of active playback
    LaunchedEffect(controlsVisible, ps.isPlaying, isBufferingOrPreparing, hasError, showSpeedMenu) {
        if (controlsVisible && ps.isPlaying && !isBufferingOrPreparing && !hasError && !showSpeedMenu) {
            delay(3_000L)
            controlsVisible = false
        }
    }

    DisposableEffect(isFullscreen) {
        if (activity != null) {
            val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
            if (isFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler(enabled = isFullscreen) {
        if (showEpisodeDrawer) showEpisodeDrawer = false
        else isFullscreen = false
    }

    val curIdx = state.playlist.indexOfFirst { it.index == state.fileIndex }.coerceAtLeast(0)
    val otherEngineLabel = if (state.activeEngineType == PlayerEngineType.LIBMPV) "Media3" else "libmpv"

    if (isFullscreen) {
        val playerHazeState = rememberHazeState()
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { if (!isLocked) controlsVisible = !controlsVisible },
                ),
        ) {
            // TextureView allows Haze 2.0 to blur live video pixels in real time
            Box(modifier = Modifier.fillMaxSize().hazeSource(playerHazeState)) {
                VideoSurfaceHost(viewModel = viewModel, modifier = Modifier.fillMaxSize())
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent, Color.Black.copy(alpha = 0.70f)),
                            ),
                        ),
                )
            }

            // Lock Screen Glass Button
            MagnetGlassSurface(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 20.dp)
                    .size(40.dp)
                    .clickable {
                        isLocked = !isLocked
                        showEpisodeDrawer = false
                        showSpeedMenu = false
                    },
                role = GlassRole.PLAYER_DOCK,
                shape = CircleShape,
                hazeState = playerHazeState,
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = "锁屏",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (!isLocked) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        GlassCircleButton(icon = Icons.AutoMirrored.Rounded.ArrowBack, sizeDp = 40, hazeState = playerHazeState) {
                            isFullscreen = false
                        }
                        Text(
                            text = state.title,
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    MagnetGlassSurface(
                        modifier = Modifier
                            .height(36.dp)
                            .clickable { showEpisodeDrawer = !showEpisodeDrawer },
                        role = GlassRole.PLAYER_DOCK,
                        shape = CircleShape,
                        hazeState = playerHazeState,
                    ) {
                        Box(Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                            Text("选集", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                // Mutually exclusive center overlay (buffering / error / transport)
                when {
                    isBufferingOrPreparing -> {
                        MagnetGlassSurface(
                            modifier = Modifier.align(Alignment.Center),
                            role = GlassRole.PLAYER_DOCK,
                            shape = CircleShape,
                            hazeState = playerHazeState,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                Text(
                                    text = if (state.isPreparing) "正在连接节点获取视频流…" else "正在缓冲视频流…",
                                    color = Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }

                    hasError -> {
                        PlayerErrorOverlay(
                            message = errorText.orEmpty(),
                            switchEngineLabel = "切换引擎 ($otherEngineLabel)",
                            hazeState = playerHazeState,
                            onRetry = { viewModel.load(infoHash, state.fileIndex, forceReload = true) },
                            onSwitchEngine = viewModel::switchEngineAndRetry,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }

                    controlsVisible -> {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(36.dp),
                        ) {
                            GlassCircleButton(icon = Icons.Rounded.Replay10, sizeDp = 48, hazeState = playerHazeState) { viewModel.seekRelative(-10_000L) }
                            GlassCircleButton(
                                icon = if (ps.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                sizeDp = 68,
                                hazeState = playerHazeState,
                                onClick = viewModel::togglePlayPause,
                            )
                            GlassCircleButton(icon = Icons.Rounded.Forward10, sizeDp = 48, hazeState = playerHazeState) { viewModel.seekRelative(10_000L) }
                        }
                    }
                }

                // Bottom Floating Liquid-Glass Control Dock
                MagnetGlassSurface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = 20.dp)
                        .widthIn(max = 760.dp)
                        .fillMaxWidth(),
                    role = GlassRole.PLAYER_DOCK,
                    shape = RoundedCornerShape(22.dp),
                    hazeState = playerHazeState,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ScrubberRow(
                            positionMs = ps.positionMs,
                            durationMs = ps.durationMs,
                            onSeek = viewModel::seekTo,
                            onSeekingChange = viewModel::setUserSeeking,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DockPill(Icons.Rounded.SkipPrevious, "上一集", enabled = curIdx > 0) {
                                    state.playlist.getOrNull(curIdx - 1)?.let { viewModel.load(infoHash, it.index) }
                                }
                                DockPill(Icons.Rounded.SkipNext, "下一集", enabled = curIdx + 1 < state.playlist.size) {
                                    state.playlist.getOrNull(curIdx + 1)?.let { viewModel.load(infoHash, it.index) }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box {
                                    Row(
                                        modifier = Modifier
                                            .height(32.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.12f))
                                            .clickable { showSpeedMenu = !showSpeedMenu }
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("${ps.playbackSpeed}x", color = Color.White, style = MaterialTheme.typography.bodySmall.tnum())
                                        Icon(Icons.Rounded.KeyboardArrowUp, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
                                    }
                                    UpwardSpeedDropUp(
                                        visible = showSpeedMenu,
                                        currentSpeed = ps.playbackSpeed,
                                        hazeState = playerHazeState,
                                        onSelect = {
                                            viewModel.setSpeed(it)
                                            showSpeedMenu = false
                                        },
                                        modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 42.dp),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.12f))
                                        .clickable { isFullscreen = false },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.FullscreenExit, "退出全屏", tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Landscape Episode Drawer — MUST use PLAYER_DOCK (dark cinema glass) so white text stays readable in light mode
            AnimatedVisibility(
                visible = showEpisodeDrawer,
                modifier = Modifier.align(Alignment.CenterEnd),
                enter = slideInHorizontally(tween(240, easing = MagnetMotion.StandardEasing)) { it } + fadeIn(tween(180)),
                exit = slideOutHorizontally(tween(200, easing = MagnetMotion.StandardEasing)) { it } + fadeOut(tween(160)),
            ) {
                MagnetGlassSurface(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(300.dp)
                        .padding(16.dp),
                    role = GlassRole.PLAYER_DOCK,
                    shape = RoundedCornerShape(26.dp),
                    hazeState = playerHazeState,
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("选集 (${state.playlist.size})", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "关闭",
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(20.dp).clickable { showEpisodeDrawer = false },
                            )
                        }
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(state.playlist, key = { it.index }) { entry ->
                                val active = entry.index == state.fileIndex
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (active) Color.White.copy(alpha = 0.16f) else Color.Transparent)
                                        .clickable {
                                            showEpisodeDrawer = false
                                            viewModel.load(infoHash, entry.index)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = entry.name,
                                        color = if (active) Color.White else Color.White.copy(alpha = 0.78f),
                                        fontSize = 13.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    // Portrait Video Player — Adaptive Light/Dark Theme + Dynamic Cover Ambient Glow
    val showAmbient = state.playerAmbientGlow && glassStyle != GlassStyle.SOLID && extractedAmbientColor != null
    val baseBg = if (colors.isDark) Color(0xFF0B0B0F) else colors.bgCanvas
    val targetGlow = extractedAmbientColor?.let { c ->
        if (colors.isDark) c.copy(alpha = 0.30f) else c.copy(alpha = 0.16f)
    } ?: Color.Transparent
    val animatedGlow by animateColorAsState(
        targetValue = if (showAmbient) targetGlow else Color.Transparent,
        animationSpec = tween(420),
        label = "player_ambient_color",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
            .navigationBarsPadding(),
    ) {
        if (showAmbient) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(animatedGlow, baseBg),
                        ),
                    ),
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Adaptive Top Bar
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
                        text = state.title.ifBlank { "视频播放" },
                        color = colors.inkPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            isBufferingOrPreparing -> "正在缓冲本地流…"
                            hasError -> "连接中断"
                            else -> "边下边播 · ${if (state.activeEngineType == PlayerEngineType.LIBMPV) "libmpv" else "Media3"}"
                        },
                        color = colors.inkMuted,
                        style = MaterialTheme.typography.labelMedium.tnum(),
                    )
                }
            }

            // 16:9 Cinema Stage (Pure Black Video Surface + Non-Overlapping State Overlays)
            val stageHazeState = rememberHazeState()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { controlsVisible = !controlsVisible },
                    ),
            ) {
                Box(modifier = Modifier.fillMaxSize().hazeSource(stageHazeState)) {
                    if (!state.isPreparing && !hasError) {
                        VideoSurfaceHost(viewModel = viewModel, modifier = Modifier.fillMaxSize())
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.18f), Color.Transparent, Color.Black.copy(alpha = 0.76f)),
                                ),
                            ),
                    )
                }

                // Strictly mutually exclusive center overlays — ZERO overlap
                when {
                    isBufferingOrPreparing -> {
                        MagnetGlassSurface(
                            modifier = Modifier.align(Alignment.Center),
                            role = GlassRole.PLAYER_DOCK,
                            shape = CircleShape,
                            hazeState = stageHazeState,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                Text(
                                    text = if (state.isPreparing) "正在连接节点获取视频流…" else "正在缓冲视频流…",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }

                    hasError -> {
                        PlayerErrorOverlay(
                            message = errorText.orEmpty(),
                            switchEngineLabel = "切换引擎 ($otherEngineLabel)",
                            hazeState = stageHazeState,
                            onRetry = { viewModel.load(infoHash, state.fileIndex, forceReload = true) },
                            onSwitchEngine = viewModel::switchEngineAndRetry,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }

                    controlsVisible -> {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                        ) {
                            GlassCircleButton(icon = Icons.Rounded.Replay10, sizeDp = 44, hazeState = stageHazeState) { viewModel.seekRelative(-10_000L) }
                            GlassCircleButton(
                                icon = if (ps.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                sizeDp = 58,
                                hazeState = stageHazeState,
                                onClick = viewModel::togglePlayPause,
                            )
                            GlassCircleButton(icon = Icons.Rounded.Forward10, sizeDp = 44, hazeState = stageHazeState) { viewModel.seekRelative(10_000L) }
                        }
                    }
                }

                // Floating MKV OP Chapter Skip Pill
                state.activeOpChapter?.let {
                    MagnetGlassSurface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 50.dp)
                            .clickable(onClick = viewModel::skipActiveOpeningChapter),
                        role = GlassRole.PLAYER_DOCK,
                        shape = CircleShape,
                        hazeState = stageHazeState,
                    ) {
                        Text(
                            text = "跳过片头",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                    }
                }

                // Bottom Scrubber & Fullscreen Button
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ScrubberRow(
                        positionMs = ps.positionMs,
                        durationMs = ps.durationMs,
                        onSeek = viewModel::seekTo,
                        onSeekingChange = viewModel::setUserSeeking,
                        modifier = Modifier.weight(1f),
                    )
                    GlassCircleButton(icon = Icons.Rounded.Fullscreen, sizeDp = 32, hazeState = stageHazeState) { isFullscreen = true }
                }
            }

            // Adaptive Control Pills (Speed uses Upward-Anchored Frosted Drop-Up)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    Row(
                        modifier = Modifier
                            .height(32.dp)
                            .clip(CircleShape)
                            .background(colors.bgRecessed)
                            .clickable { showSpeedMenu = !showSpeedMenu }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("${ps.playbackSpeed}x", color = colors.inkPrimary, style = MaterialTheme.typography.bodySmall.tnum())
                        Icon(Icons.Rounded.KeyboardArrowUp, null, tint = colors.inkSecondary, modifier = Modifier.size(13.dp))
                    }
                    UpwardSpeedDropUp(
                        visible = showSpeedMenu,
                        currentSpeed = ps.playbackSpeed,
                        onSelect = {
                            viewModel.setSpeed(it)
                            showSpeedMenu = false
                        },
                        modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 40.dp),
                    )
                }
                AdaptiveControlPill("字幕与音轨") { showTracksSheet = true }
                AdaptiveControlPill(if (state.skipIntroSec > 0) "跳过片头 ${state.skipIntroSec}s" else "跳过片头") {
                    showSkipIntroSheet = true
                }
            }

            Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.hairline))

            // 16-Frame Progressive Sprite Preview Strip / 4x4 Grid
            if (state.spriteTimestamps.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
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
                            modifier = Modifier.height(220.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            itemsIndexed(state.spriteTimestamps) { idx, ts ->
                                SpriteTile(
                                    bitmap = state.spriteFrames.getOrNull(idx),
                                    timestampMs = ts,
                                    onClick = { viewModel.seekTo(ts) },
                                    modifier = Modifier.aspectRatio(16f / 9f),
                                )
                            }
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            itemsIndexed(state.spriteTimestamps) { idx, ts ->
                                SpriteTile(
                                    bitmap = state.spriteFrames.getOrNull(idx),
                                    timestampMs = ts,
                                    onClick = { viewModel.seekTo(ts) },
                                    modifier = Modifier.width(86.dp).aspectRatio(16f / 9f),
                                )
                            }
                        }
                    }
                }
            }

            // Adaptive Playlist Section
            Text(
                text = "播放列表 (${state.playlist.size})",
                color = colors.inkMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(state.playlist, key = { it.index }) { entry ->
                    val active = entry.index == state.fileIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) colors.bgRecessed else Color.Transparent)
                            .clickable { viewModel.load(infoHash, entry.index) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = entry.name,
                            color = if (active) colors.inkPrimary else colors.inkSecondary,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Skip Intro Picker Sheet (safe with fixed MagnetGlassBottomSheet)
        MagnetGlassBottomSheet(visible = showSkipIntroSheet, onDismissRequest = { showSkipIntroSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                Text("跳过片头", color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
                SKIP_INTRO_OPTIONS.forEach { sec ->
                    val selected = state.skipIntroSec == sec
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                viewModel.setSkipIntroSec(sec)
                                showSkipIntroSheet = false
                            }
                            .padding(horizontal = 12.dp, vertical = 13.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(if (sec == 0) "关闭" else "跳过前 $sec 秒", color = colors.inkPrimary, fontSize = 14.sp)
                        if (selected) Icon(Icons.Rounded.Check, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Audio & Subtitle Track Sheet
        MagnetGlassBottomSheet(visible = showTracksSheet, onDismissRequest = { showTracksSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("字幕与音轨", color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                if (ps.audioTracks.isEmpty() && ps.subtitleTracks.isEmpty()) {
                    Text("视频加载完成后将显示可用音轨与字幕", color = colors.inkMuted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
                } else {
                    ps.subtitleTracks.forEach { track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectSubtitleTrack(track.id)
                                    showTracksSheet = false
                                }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("字幕: ${track.title}", color = colors.inkPrimary, fontSize = 13.5.sp)
                            if (track.selected) Icon(Icons.Rounded.Check, null, tint = colors.accent, modifier = Modifier.size(16.dp))
                        }
                    }
                    ps.audioTracks.forEach { track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectAudioTrack(track.id)
                                    showTracksSheet = false
                                }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("音轨: ${track.title}", color = colors.inkPrimary, fontSize = 13.5.sp)
                            if (track.selected) Icon(Icons.Rounded.Check, null, tint = colors.accent, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerErrorOverlay(
    message: String,
    switchEngineLabel: String,
    hazeState: HazeState?,
    onRetry: () -> Unit,
    onSwitchEngine: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MagnetGlassSurface(
        modifier = modifier.padding(horizontal = 20.dp),
        role = GlassRole.PLAYER_DOCK,
        shape = RoundedCornerShape(18.dp),
        hazeState = hazeState,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = message,
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("重试加载", color = Color.Black, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable(onClick = onSwitchEngine)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(switchEngineLabel, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun VideoSurfaceHost(viewModel: VideoPlayerViewModel, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                var currentSurface: Surface? = null
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        currentSurface?.release()
                        val s = Surface(surface)
                        currentSurface = s
                        viewModel.activeEngine()?.attachSurface(s)
                    }

                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        viewModel.activeEngine()?.detachSurface()
                        currentSurface?.release()
                        currentSurface = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun GlassCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    sizeDp: Int,
    hazeState: HazeState? = null,
    onClick: () -> Unit,
) {
    MagnetGlassSurface(
        modifier = Modifier
            .size(sizeDp.dp)
            .clickable(onClick = onClick),
        role = GlassRole.PLAYER_DOCK,
        shape = CircleShape,
        hazeState = hazeState,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size((sizeDp * 0.45f).dp))
        }
    }
}

@Composable
private fun AdaptiveControlPill(label: String, onClick: () -> Unit) {
    val colors = MagnetTheme.colors
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(colors.bgRecessed)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = colors.inkPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun DockPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (enabled) 0.12f else 0.05f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = Color.White.copy(alpha = if (enabled) 1f else 0.35f), modifier = Modifier.size(14.dp))
        Text(label, color = Color.White.copy(alpha = if (enabled) 1f else 0.35f), fontSize = 12.sp)
    }
}

@Composable
private fun UpwardSpeedDropUp(
    visible: Boolean,
    currentSpeed: Float,
    onSelect: (Float) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
) {
    val reducedMotion = MagnetTheme.reducedMotion
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (reducedMotion) {
            fadeIn(tween(1))
        } else {
            scaleIn(
                animationSpec = tween(MagnetMotion.DropupDurationMs, easing = MagnetMotion.StandardEasing),
                initialScale = 0.94f,
                transformOrigin = TransformOrigin(0.5f, 1f),
            ) + fadeIn(tween(MagnetMotion.QuickDurationMs))
        },
        exit = if (reducedMotion) {
            fadeOut(tween(1))
        } else {
            scaleOut(
                animationSpec = tween(MagnetMotion.QuickDurationMs, easing = MagnetMotion.StandardEasing),
                targetScale = 0.94f,
                transformOrigin = TransformOrigin(0.5f, 1f),
            ) + fadeOut(tween(120))
        },
    ) {
        MagnetGlassSurface(
            modifier = Modifier.width(96.dp),
            role = GlassRole.DROPUP,
            shape = RoundedCornerShape(16.dp),
            hazeState = hazeState,
        ) {
            Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SPEED_OPTIONS.forEach { rate ->
                    val selected = kotlin.math.abs(currentSpeed - rate) < 0.01f
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) MagnetTheme.colors.bgRecessed else Color.Transparent)
                            .clickable { onSelect(rate) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${rate}x",
                            color = if (selected) MagnetTheme.colors.inkPrimary else MagnetTheme.colors.inkSecondary,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            ).tnum(),
                        )
                        if (selected) {
                            Icon(Icons.Rounded.Check, null, tint = MagnetTheme.colors.inkPrimary, modifier = Modifier.size(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScrubberRow(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    onSeekingChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeDur = durationMs.coerceAtLeast(1L)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = formatPlayerTime(positionMs),
            color = Color.White.copy(alpha = 0.9f),
            style = MaterialTheme.typography.labelMedium.tnum(),
            modifier = Modifier.width(42.dp),
        )
        Slider(
            value = (positionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f),
            onValueChange = { frac ->
                onSeekingChange(true)
                onSeek((frac * safeDur).toLong())
            },
            onValueChangeFinished = { onSeekingChange(false) },
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.28f),
            ),
            modifier = Modifier.weight(1f).height(20.dp),
        )
        Text(
            text = formatPlayerTime(durationMs),
            color = Color.White.copy(alpha = 0.55f),
            style = MaterialTheme.typography.labelMedium.tnum(),
            modifier = Modifier.width(42.dp),
        )
    }
}

@Composable
private fun SpriteTile(
    bitmap: Bitmap?,
    timestampMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(3.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.Black.copy(alpha = 0.7f))
                .padding(horizontal = 4.dp, vertical = 1.dp),
        ) {
            Text(
                text = formatPlayerTime(timestampMs),
                color = Color.White,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp).tnum(),
            )
        }
    }
}

private fun formatPlayerTime(ms: Long): String {
    val total = (ms / 1_000L).coerceAtLeast(0L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
