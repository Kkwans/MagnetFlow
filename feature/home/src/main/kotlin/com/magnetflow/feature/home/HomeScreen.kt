package com.magnetflow.feature.home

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.magnetflow.core.designsystem.adaptive.LocalMagnetWindowLayout
import com.magnetflow.core.designsystem.glass.GlassRole
import com.magnetflow.core.designsystem.glass.MagnetGlassBottomSheet
import com.magnetflow.core.designsystem.glass.MagnetGlassSurface
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import com.magnetflow.core.search.InfoHashNormalizer
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

@Composable
fun HomeScreen(
    onOpenSearchEntry: () -> Unit,
    onOpenDetail: (infoHash: String, magnetUri: String) -> Unit,
    onOpenPlayer: (infoHash: String, fileIndex: Int) -> Unit,
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MagnetTheme.colors
    val windowLayout = LocalMagnetWindowLayout.current
    var showManualMagnetSheet by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize().background(colors.bgCanvas),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(if (!windowLayout.isCompact) Modifier.widthIn(max = 1040.dp) else Modifier),
            contentPadding = PaddingValues(bottom = if (windowLayout.useNavigationRail) 36.dp else 104.dp),
        ) {
            // Header — 1:1 with prototype renderHome()
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "MagnetFlow",
                        color = colors.inkPrimary,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp,
                        ),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HeaderIconButton(
                            onClick = { showManualMagnetSheet = true },
                            contentDescription = "粘贴磁力链接",
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                tint = colors.inkSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        HeaderIconButton(
                            onClick = { viewModel.toggleDarkLight(colors.isDark) },
                            contentDescription = "切换深浅色",
                        ) {
                            Icon(
                                imageVector = if (colors.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = null,
                                tint = colors.inkSecondary,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            }

            // Read-only Search Trigger Capsule
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.bgRecessed)
                        .clickable(onClick = onOpenSearchEntry)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = colors.inkMuted,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = "搜索影片、动漫、图集或磁力链",
                        color = colors.inkMuted,
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Continue Watching Section
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "继续观看",
                            color = colors.inkSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val latest = state.latestPlayback
                        if (latest != null) {
                            Text(
                                text = "查看文件",
                                color = colors.inkMuted,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        onOpenDetail(
                                            latest.infoHash,
                                            InfoHashNormalizer.toMagnetUri(latest.infoHash, latest.fileName),
                                        )
                                    },
                            )
                        }
                    }

                    val latest = state.latestPlayback
                    if (latest != null) {
                        val progress = if (latest.durationMs > 0L) {
                            (latest.positionMs.toFloat() / latest.durationMs.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        val heroHazeState = rememberHazeState()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(22.dp))
                                .background(colors.bgSurface)
                                .clickable { onOpenPlayer(latest.infoHash, latest.fileIndex) },
                        ) {
                            Box(modifier = Modifier.fillMaxSize().hazeSource(heroHazeState)) {
                                if (!latest.coverUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = latest.coverUrl,
                                        contentDescription = latest.fileName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .then(if (state.nsfwBlur) Modifier.blur(20.dp) else Modifier),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    Color.Black.copy(alpha = 0.25f),
                                                    Color.Black.copy(alpha = 0.80f),
                                                ),
                                            ),
                                        ),
                                )
                            }
                            MagnetGlassSurface(
                                modifier = Modifier
                                    .size(52.dp)
                                    .align(Alignment.Center),
                                role = GlassRole.PLAYER_DOCK,
                                shape = CircleShape,
                                hazeState = heroHazeState,
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "继续播放",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .offset(x = 1.5.dp),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                            ) {
                                Text(
                                    text = latest.fileName,
                                    color = Color.White,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(3.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.25f)),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(progress)
                                                .height(3.dp)
                                                .clip(CircleShape)
                                                .background(Color.White),
                                        )
                                    }
                                    Text(
                                        text = formatTime(latest.positionMs),
                                        color = Color.White.copy(alpha = 0.78f),
                                        style = MaterialTheme.typography.labelMedium.tnum(),
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(colors.bgSurface)
                                .border(0.5.dp, colors.hairline, RoundedCornerShape(20.dp))
                                .padding(horizontal = 18.dp, vertical = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "暂无观看记录",
                                color = colors.inkSecondary,
                                fontSize = 13.5.sp,
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.actionBg)
                                    .clickable(onClick = onOpenSearchEntry)
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = "去搜索",
                                    color = colors.actionFg,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            // Recent Section (2-column grid)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "最近打开",
                            color = colors.inkSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "全部",
                            color = colors.inkMuted,
                            fontSize = 12.sp,
                            modifier = Modifier.clickable(onClick = onOpenLibrary),
                        )
                    }

                    if (state.recentItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.bgSurface)
                                .border(0.5.dp, colors.hairline, RoundedCornerShape(18.dp))
                                .padding(horizontal = 18.dp, vertical = 22.dp),
                        ) {
                            Text(
                                text = "打开过的磁力资源会显示在这里",
                                color = colors.inkMuted,
                                fontSize = 13.sp,
                            )
                        }
                    } else {
                        val columns = if (windowLayout.useDualPane) 3 else 2
                        val rows = state.recentItems.chunked(columns)
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            rows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    rowItems.forEach { item ->
                                        RecentTile(
                                            item = item,
                                            nsfwBlur = state.nsfwBlur,
                                            onClick = { onOpenDetail(item.infoHash, item.magnetUri) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat((columns - rowItems.size).coerceAtLeast(0)) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        ManualMagnetSheet(
            visible = showManualMagnetSheet,
            onDismiss = { showManualMagnetSheet = false },
            onOpenMagnet = { raw ->
                val parsed = viewModel.parseDirectMagnet(raw)
                if (parsed != null) {
                    showManualMagnetSheet = false
                    onOpenDetail(parsed.first, parsed.second)
                    true
                } else {
                    false
                }
            },
        )
    }
}

@Composable
private fun HeaderIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    content: @Composable () -> Unit,
) {
    val colors = MagnetTheme.colors
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(colors.bgRecessed)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun RecentTile(
    item: HomeRecentItem,
    nsfwBlur: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MagnetTheme.colors
    Column(modifier = modifier.clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.bgSurface),
        ) {
            if (!item.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = item.coverUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (nsfwBlur) Modifier.blur(20.dp) else Modifier),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                        ),
                    ),
            )
            item.sizeBadge?.let { badge ->
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.58f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = badge,
                        color = Color.White.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.labelSmall.tnum(),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = item.title,
            color = colors.inkPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = item.subtitle,
            color = colors.inkMuted,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp).tnum(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun ManualMagnetSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onOpenMagnet: (String) -> Boolean,
) {
    val colors = MagnetTheme.colors
    val clipboard = LocalClipboardManager.current
    var input by remember(visible) { mutableStateOf("") }
    var invalid by remember(visible) { mutableStateOf(false) }

    MagnetGlassBottomSheet(visible = visible, onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "打开磁力链接",
                color = colors.inkPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.bgRecessed)
                    .padding(14.dp),
            ) {
                if (input.isEmpty()) {
                    Text(
                        text = "粘贴 magnet:? 链接或 40 位 Hash",
                        color = colors.inkMuted,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                BasicTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        invalid = false
                    },
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        color = colors.inkPrimary,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                    ),
                    cursorBrush = SolidColor(colors.inkPrimary),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (invalid) {
                Text(
                    text = "未识别到有效的磁力链接或 InfoHash",
                    color = colors.inkSecondary,
                    fontSize = 12.sp,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(colors.bgRecessed)
                        .clickable {
                            val clipText = clipboard.getText()?.text.orEmpty()
                            if (clipText.isNotBlank()) {
                                input = clipText
                                invalid = false
                            }
                        }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "粘贴剪贴板",
                        color = colors.inkSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(colors.actionBg)
                        .clickable {
                            if (!onOpenMagnet(input)) {
                                invalid = true
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "立即打开",
                        color = colors.actionFg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
