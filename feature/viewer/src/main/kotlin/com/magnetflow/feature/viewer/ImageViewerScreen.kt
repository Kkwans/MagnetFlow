package com.magnetflow.feature.viewer

import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.magnetflow.core.designsystem.glass.GlassRole
import com.magnetflow.core.designsystem.glass.MagnetGlassSurface
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import com.magnetflow.core.model.GlassStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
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

    LaunchedEffect(infoHash) {
        viewModel.load(infoHash)
    }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        when {
            state.isLoading -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp).align(Alignment.Center),
                    strokeWidth = 2.dp,
                    color = Color.White,
                )
            }

            state.images.isEmpty() -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("暂无可预览的图片", color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp)
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable(onClick = onBack)
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                    ) {
                        Text("返回", color = Color.White, fontSize = 13.sp)
                    }
                }
            }

            else -> {
                val safeInitial = startIndex.coerceIn(0, (state.images.size - 1).coerceAtLeast(0))
                val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { state.images.size })
                val currentImage = state.images[pagerState.currentPage]
                val viewerHazeState = rememberHazeState()

                Box(modifier = Modifier.fillMaxSize().hazeSource(viewerHazeState)) {
                    // Dual-layer Crossfade Ambient Blurred Background (Zero Flicker!)
                    if (ambientGlow && glassStyle != GlassStyle.SOLID && Build.VERSION.SDK_INT >= 31) {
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
                                    .alpha(0.45f)
                                    .blur(64.dp),
                            )
                        }
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
                    }

                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        val item = state.images[page]
                        ZoomableAsyncImage(
                            model = item.url,
                            contentDescription = item.title,
                            onClick = { hudVisible = !hudVisible },
                            modifier = Modifier.fillMaxSize(),
                        )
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
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            ) {
                                itemsIndexed(state.images) { idx, item ->
                                    val active = idx == pagerState.currentPage
                                    AsyncImage(
                                        model = item.url,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .alpha(if (active) 1f else 0.48f)
                                            .then(
                                                if (active) Modifier.border(2.dp, Color.White, RoundedCornerShape(10.dp))
                                                else Modifier,
                                            )
                                            .clickable {
                                                scope.launch { pagerState.animateScrollToPage(idx) }
                                            },
                                    )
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
                if (Build.VERSION.SDK_INT >= 29) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MagnetFlow")
                }
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@runCatching false
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            true
        }.getOrDefault(false)
    }
