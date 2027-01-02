package com.magnetflow.feature.viewer

import android.content.ContentValues
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.magnetflow.core.designsystem.glass.GlassRole
import com.magnetflow.core.designsystem.glass.MagnetGlassSurface
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import com.magnetflow.core.model.GlassStyle
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import java.net.URL

@Composable
fun ImageViewerScreen(
    infoHash: String,
    startIndex: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ImageViewerViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ambientGlow = MagnetTheme.ambientGlow
    val glassStyle = MagnetTheme.glassStyle
    var hudVisible by remember { mutableStateOf(true) }
    val retryCounts = remember { mutableStateMapOf<String, Int>() }

    LaunchedEffect(infoHash) {
        viewModel.load(infoHash)
    }

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF0A0A0D))) {
        when {
            state.isLoading -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.dp,
                        color = Color.White,
                    )
                    Text("正在准备图集…", color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp)
                }
            }

            state.images.isEmpty() -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BrokenImage,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(36.dp),
                    )
                    Text(
                        text = state.errorMessage ?: "暂无可预览的图片",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 14.sp,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable { viewModel.load(infoHash, forceRefresh = true) }
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                        ) {
                            Text("重试", color = Color.White, fontSize = 13.sp)
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable(onClick = onBack)
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                        ) {
                            Text("返回", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                        }
                    }
                }
            }

            else -> {
                val safeInitial = startIndex.coerceIn(0, (state.images.size - 1).coerceAtLeast(0))
                val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { state.images.size })
                var appliedDeferredStart by remember(infoHash, startIndex) { mutableStateOf(startIndex < state.images.size) }
                LaunchedEffect(state.images.size, startIndex) {
                    if (!appliedDeferredStart && startIndex in state.images.indices) {
                        appliedDeferredStart = true
                        pagerState.scrollToPage(startIndex)
                    }
                }
                val currentImage = state.images.getOrNull(pagerState.currentPage) ?: state.images.first()
                val viewerHazeState = rememberHazeState()

                Box(modifier = Modifier.fillMaxSize().hazeSource(viewerHazeState)) {
                    // Dual-layer Crossfade Ambient Blurred Background (Zero Flicker)
                    if (ambientGlow && glassStyle != GlassStyle.SOLID) {
                        Crossfade(
                            targetState = currentImage.url,
                            animationSpec = tween(320),
                            label = "viewer_ambient",
                        ) { url ->
                            AsyncImage(
                                model = url,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(0.42f)
                                    .blur(64.dp),
                            )
                        }
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.36f)))
                    }

                    HorizontalPager(
                        state = pagerState,
                        key = { page -> state.images.getOrNull(page)?.id ?: "page_$page" },
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        val item = state.images.getOrNull(page) ?: return@HorizontalPager
                        val retryKey = retryCounts[item.id] ?: 0
                        var pageLoadError by remember(item.id, retryKey) { mutableStateOf(false) }
                        var pageLoaded by remember(item.id, retryKey) { mutableStateOf(false) }
                        val zoomState = rememberZoomableImageState()

                        val request = remember(item.id, item.url, retryKey) {
                            ImageRequest.Builder(context)
                                .data(item.url)
                                .crossfade(true)
                                .apply {
                                    if (retryKey > 0) {
                                        memoryCachePolicy(CachePolicy.DISABLED)
                                        diskCachePolicy(CachePolicy.DISABLED)
                                    }
                                }
                                .listener(
                                    onStart = { _ ->
                                        pageLoadError = false
                                        pageLoaded = false
                                    },
                                    onSuccess = { _, _ ->
                                        pageLoadError = false
                                        pageLoaded = true
                                    },
                                    onError = { _, _ ->
                                        pageLoadError = true
                                        pageLoaded = false
                                    },
                                )
                                .build()
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { hudVisible = !hudVisible },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            ZoomableAsyncImage(
                                model = request,
                                state = zoomState,
                                contentDescription = item.title,
                                onClick = { hudVisible = !hudVisible },
                                modifier = Modifier.fillMaxSize(),
                            )

                            if (!pageLoaded && !pageLoadError && !zoomState.isImageDisplayed) {
                                MagnetGlassSurface(
                                    role = GlassRole.PLAYER_DOCK,
                                    shape = RoundedCornerShape(16.dp),
                                    hazeState = viewerHazeState,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.White,
                                        )
                                        Text(
                                            text = if (item.fileIndex != null) "正在加载本地流图片…" else "加载图片中…",
                                            color = Color.White.copy(alpha = 0.88f),
                                            fontSize = 12.5.sp,
                                        )
                                    }
                                }
                            }

                            if (pageLoadError) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.BrokenImage,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.55f),
                                        modifier = Modifier.size(38.dp),
                                    )
                                    Text(
                                        text = "图片加载失败或已超时",
                                        color = Color.White.copy(alpha = 0.78f),
                                        fontSize = 13.sp,
                                    )
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.16f))
                                            .clickable {
                                                retryCounts[item.id] = retryKey + 1
                                            }
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.Rounded.Refresh, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                        Text("点击重试", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }
                    }
                }

                // Top Frosted HUD
                AnimatedVisibility(
                    visible = hudVisible,
                    modifier = Modifier.align(Alignment.TopCenter),
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(160)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MagnetGlassSurface(
                            modifier = Modifier.size(36.dp).clickable(onClick = onBack),
                            role = GlassRole.PLAYER_DOCK,
                            shape = CircleShape,
                            hazeState = viewerHazeState,
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                        MagnetGlassSurface(
                            role = GlassRole.PLAYER_DOCK,
                            shape = CircleShape,
                            hazeState = viewerHazeState,
                        ) {
                            Text(
                                text = "${pagerState.currentPage + 1} / ${state.images.size}",
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium).tnum(),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                        Spacer(modifier = Modifier.size(36.dp))
                    }
                }

                // Bottom Filmstrip + Save Button
                AnimatedVisibility(
                    visible = hudVisible,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(160)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (state.images.size > 1) {
                            val stripState = rememberLazyListState()
                            LaunchedEffect(pagerState.currentPage, state.images.size) {
                                runCatching {
                                    stripState.animateScrollToItem(
                                        index = pagerState.currentPage.coerceIn(0, (state.images.size - 1).coerceAtLeast(0)),
                                        scrollOffset = -120,
                                    )
                                }
                            }
                            LazyRow(
                                state = stripState,
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                itemsIndexed(state.images, key = { _, it -> it.id }) { idx, item ->
                                    val active = idx == pagerState.currentPage
                                    var thumbState by remember(item.id) { mutableStateOf<AsyncImagePainter.State?>(null) }
                                    val intrinsicRatio = remember(thumbState) {
                                        val success = thumbState as? AsyncImagePainter.State.Success
                                        val size = success?.painter?.intrinsicSize
                                        if (size != null && size.width > 0f && size.height > 0f && size.width.isFinite() && size.height.isFinite()) {
                                            (size.width / size.height).coerceIn(0.5f, 2.4f)
                                        } else {
                                            1.45f
                                        }
                                    }
                                    val thumbHeightDp = 48.dp
                                    val targetWidthDp = (48f * intrinsicRatio).coerceIn(24f, 115f).dp
                                    val animatedWidth by animateDpAsState(
                                        targetValue = targetWidthDp,
                                        animationSpec = tween(180),
                                        label = "thumb_w_${item.id}",
                                    )
                                    Box(
                                        modifier = Modifier
                                            .height(thumbHeightDp)
                                            .width(animatedWidth)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(Color.White.copy(alpha = 0.08f))
                                            .alpha(if (active) 1f else 0.56f)
                                            .then(
                                                if (active) Modifier.border(2.dp, Color.White, RoundedCornerShape(9.dp))
                                                else Modifier,
                                            )
                                            .clickable {
                                                scope.launch { pagerState.animateScrollToPage(idx) }
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        val thumbReq = remember(item.id, item.url) {
                                            ImageRequest.Builder(context)
                                                .data(item.url)
                                                .build()
                                        }
                                        AsyncImage(
                                            model = thumbReq,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            onState = { thumbState = it },
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        if (thumbState is AsyncImagePainter.State.Loading) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(12.dp),
                                                strokeWidth = 1.5.dp,
                                                color = Color.White.copy(alpha = 0.55f),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        MagnetGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            role = GlassRole.PLAYER_DOCK,
                            shape = RoundedCornerShape(16.dp),
                            hazeState = viewerHazeState,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = currentImage.title,
                                    color = Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .clickable {
                                            scope.launch {
                                                val ok = saveImageToGallery(context, currentImage.url, "magnetflow_${System.currentTimeMillis()}.jpg")
                                                Toast.makeText(
                                                    context,
                                                    if (ok) "已保存至相册" else "保存失败",
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 7.dp),
                                ) {
                                    Text("保存原图", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private suspend fun saveImageToGallery(context: android.content.Context, url: String, fileName: String): Boolean =
    withContext(Dispatchers.IO) {
        runCatching {
            val bytes = URL(url).openStream().use { it.readBytes() }
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MagnetFlow")
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@runCatching false
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            true
        }.getOrDefault(false)
    }
