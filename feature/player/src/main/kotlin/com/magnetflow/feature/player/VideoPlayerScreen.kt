package com.magnetflow.feature.player

import android.app.Activity
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.magnetflow.core.designsystem.glass.GlassRole
import com.magnetflow.core.designsystem.glass.MagnetGlassBottomSheet
import com.magnetflow.core.designsystem.glass.MagnetGlassSurface
import com.magnetflow.core.designsystem.theme.MagnetMotion
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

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

    var isFullscreen by remember { mutableStateOf(false) }
    var isLocked by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showTracksSheet by remember { mutableStateOf(false) }
    var showSkipIntroSheet by remember { mutableStateOf(false) }
    var showEpisodeDrawer by remember { mutableStateOf(false) }

    LaunchedEffect(infoHash, fileIndex) {
        viewModel.load(infoHash, fileIndex)
    }

    // Handle orientation & immersive bars for fullscreen cinema mode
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

    val ps = state.playerState
    val curIdx = state.playlist.indexOfFirst { it.index == state.fileIndex }.coerceAtLeast(0)

    if (isFullscreen) {
        val playerHazeState = rememberHazeState()
        // Landscape Cinema Fullscreen — 1:1 with prototype renderFullscreen()
        Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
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

                // Center Transport Cluster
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

            // Floating Deep Liquid-Glass Side Episode Drawer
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
                    role = GlassRole.SHEET,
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
                                    Text(entry.name, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    // Portrait Video Player — 1:1 with prototype renderPlayer()
    Box(modifier = modifier.fillMaxSize().background(Color(0xFF08080A))) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassCircleButton(icon = Icons.AutoMirrored.Rounded.ArrowBack, sizeDp = 36, onClick = onBack)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.title.ifBlank { "视频播放" },
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 16:9 Cinema Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black),
            ) {
                if (state.isPreparing) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.dp, color = Color.White)
                        Text("正在缓冲本地 HTTP 206 流…", color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
                    }
                } else if (state.errorMessage != null) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        modifier = Modifier.align(Alignment.Center).padding(20.dp),
                    )
                } else {
                    VideoSurfaceHost(viewModel = viewModel, modifier = Modifier.fillMaxSize())
                }

                // Center Frosted Transport Cluster
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    GlassCircleButton(icon = Icons.Rounded.Replay10, sizeDp = 44) { viewModel.seekRelative(-10_000L) }
                    GlassCircleButton(
                        icon = if (ps.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        sizeDp = 58,
                        onClick = viewModel::togglePlayPause,
                    )
                    GlassCircleButton(icon = Icons.Rounded.Forward10, sizeDp = 44) { viewModel.seekRelative(10_000L) }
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
                        .background(
                            Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))),
                        )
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
                    GlassCircleButton(icon = Icons.Rounded.Fullscreen, sizeDp = 32) { isFullscreen = true }
                }
            }

            // Compact Control Pills (Speed uses Upward-Anchored Frosted Drop-Up!)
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
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable { showSpeedMenu = !showSpeedMenu }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("${ps.playbackSpeed}x", color = Color.White, style = MaterialTheme.typography.bodySmall.tnum())
                        Icon(Icons.Rounded.KeyboardArrowUp, null, tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(13.dp))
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
                ControlPill("字幕与音轨") { showTracksSheet = true }
                ControlPill(if (state.skipIntroSec > 0) "跳过片头 ${state.skipIntroSec}s" else "跳过片头") {
                    showSkipIntroSheet = true
                }
            }

            Box(Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.08f)))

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
                        Text("进度预览", color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = if (state.spriteExpanded) "收起" else "全部 16 帧",
                            color = Color.White.copy(alpha = 0.55f),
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

            // Playlist Section
            Text(
                text = "播放列表 (${state.playlist.size})",
                color = Color.White.copy(alpha = 0.60f),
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
                            .background(if (active) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                            .clickable { viewModel.load(infoHash, entry.index) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = entry.name,
                            color = if (active) Color.White else Color.White.copy(alpha = 0.78f),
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

        // Skip Intro Picker Sheet
        MagnetGlassBottomSheet(visible = showSkipIntroSheet, onDismissRequest = { showSkipIntroSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                Text("跳过片头", color = MagnetTheme.colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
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
                        Text(if (sec == 0) "关闭" else "跳过前 $sec 秒", color = MagnetTheme.colors.inkPrimary, fontSize = 14.sp)
                        if (selected) Icon(Icons.Rounded.Check, null, tint = MagnetTheme.colors.accent, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Audio & Subtitle Track Sheet
        MagnetGlassBottomSheet(visible = showTracksSheet, onDismissRequest = { showTracksSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("字幕与音轨", color = MagnetTheme.colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                if (ps.audioTracks.isEmpty() && ps.subtitleTracks.isEmpty()) {
                    Text("视频加载完成后将显示可用音轨与字幕", color = MagnetTheme.colors.inkMuted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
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
                            Text("字幕: ${track.title}", color = MagnetTheme.colors.inkPrimary, fontSize = 13.5.sp)
                            if (track.selected) Icon(Icons.Rounded.Check, null, tint = MagnetTheme.colors.accent, modifier = Modifier.size(16.dp))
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
                            Text("音轨: ${track.title}", color = MagnetTheme.colors.inkPrimary, fontSize = 13.5.sp)
                            if (track.selected) Icon(Icons.Rounded.Check, null, tint = MagnetTheme.colors.accent, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoSurfaceHost(viewModel: VideoPlayerViewModel, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { ctx ->
            SurfaceView(ctx).apply {
                holder.addCallback(
                    object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            viewModel.activeEngine()?.attachSurface(holder.surface)
                        }

                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            viewModel.activeEngine()?.detachSurface()
                        }
                    },
                )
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
private fun ControlPill(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.10f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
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
                            .background(if (selected) Color.White.copy(alpha = 0.18f) else Color.Transparent)
                            .clickable { onSelect(rate) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${rate}x",
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            ).tnum(),
                        )
                        if (selected) {
                            Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(12.dp))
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
