package com.magnetflow.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import com.magnetflow.core.model.CoverFallbackStyle
import com.magnetflow.core.model.CoverIconStyle
import com.magnetflow.core.model.MediaCategory

enum class CoverMediaKind {
    VIDEO,
    AUDIO,
    IMAGE,
    ARCHIVE,
}

fun CoverMediaKind.chineseLabel(): String = when (this) {
    CoverMediaKind.VIDEO -> "视频"
    CoverMediaKind.AUDIO -> "音频"
    CoverMediaKind.IMAGE -> "图集"
    CoverMediaKind.ARCHIVE -> "压缩包"
}

fun inferCoverMediaKind(
    title: String,
    primaryType: MediaCategory = MediaCategory.OTHER,
    videoCount: Int = 0,
    imageCount: Int = 0,
): CoverMediaKind {
    if (videoCount > 0 || primaryType == MediaCategory.VIDEO) return CoverMediaKind.VIDEO
    if (primaryType == MediaCategory.AUDIO) return CoverMediaKind.AUDIO
    if (imageCount > 0 || primaryType == MediaCategory.IMAGE) return CoverMediaKind.IMAGE
    if (primaryType == MediaCategory.ARCHIVE) return CoverMediaKind.ARCHIVE
    val lower = title.lowercase()
    return when {
        listOf(
            ".mp4", ".mkv", ".avi", ".mov", ".wmv", ".ts", ".m2ts", ".rmvb",
            "1080p", "2160p", "720p", "4k", "hevc", "x265", "x264", "bluray",
            "web-dl", "bdrip", "remux", "hdtv",
        ).any { lower.contains(it) } -> CoverMediaKind.VIDEO
        listOf(".flac", ".mp3", ".aac", ".wav", ".ape", ".dsd", "ost", "hi-res", "无损")
            .any { lower.contains(it) } -> CoverMediaKind.AUDIO
        listOf(".jpg", ".jpeg", ".png", ".webp", ".dng", ".raw", "图集", "写真", "壁纸", "comic", "manga")
            .any { lower.contains(it) } -> CoverMediaKind.IMAGE
        else -> CoverMediaKind.ARCHIVE
    }
}

/**
 * Unified frosted dark overlay pill for resolution & size badges on both real covers
 * and fallback covers, guaranteeing crisp contrast in both light and dark modes.
 */
@Composable
fun MagnetCoverOverlayPill(
    text: String,
    modifier: Modifier = Modifier,
    fontSizeSp: Float = 10f,
    fontWeight: FontWeight = FontWeight.Medium,
    cornerRadius: Dp = 6.dp,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0x940E0E12))
            .border(0.5.dp, Color.White.copy(alpha = 0.16f), shape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            color = Color.White.copy(alpha = 0.96f),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = fontSizeSp.sp,
                fontWeight = fontWeight,
            ).tnum(),
            maxLines = 1,
        )
    }
}

/**
 * Unified cover fallback surface + customizable iconography shared across Home,
 * Search Results (Masonry / Card / List), Library (Favorites / History), Detail, and Settings previews.
 */
@Composable
fun MagnetCoverFallback(
    kind: CoverMediaKind,
    modifier: Modifier = Modifier,
    style: CoverFallbackStyle = MagnetTheme.coverFallbackStyle,
    iconStyle: CoverIconStyle = MagnetTheme.coverIconStyle,
    showIconBackdrop: Boolean = MagnetTheme.coverIconBackdrop,
    compactRow: Boolean = false,
    compactSizeText: String = "",
    iconSizeUnboxed: Dp = 44.dp,
    iconSizeBoxed: Dp = 24.dp,
    backdropSize: Dp = 48.dp,
    backdropCorner: Dp = 15.dp,
) {
    val colors = MagnetTheme.colors
    val isDark = colors.isDark

    val (gradStart, gradEnd, glowColor, fgColor) = when (style) {
        CoverFallbackStyle.SATIN -> {
            if (isDark) {
                QuadColors(
                    start = lerp(colors.bgSurface, colors.inkPrimary, 0.08f),
                    end = lerp(colors.bgCanvas, colors.bgSurface, 0.24f),
                    glow = colors.inkPrimary.copy(alpha = 0.11f),
                    fg = colors.inkPrimary.copy(alpha = 0.88f),
                )
            } else {
                QuadColors(
                    start = lerp(colors.bgSurface, colors.inkPrimary, 0.025f),
                    end = lerp(colors.bgSurface, colors.inkPrimary, 0.09f),
                    glow = Color.White.copy(alpha = 0.92f),
                    fg = colors.inkPrimary.copy(alpha = 0.86f),
                )
            }
        }
        CoverFallbackStyle.AMBIENT -> {
            if (isDark) {
                when (kind) {
                    CoverMediaKind.VIDEO -> QuadColors(Color(0xFF1B2436), Color(0xFF101521), Color(0x425C94FF), Color(0xFF8EB8FF))
                    CoverMediaKind.AUDIO -> QuadColors(Color(0xFF271D34), Color(0xFF161020), Color(0x42B680FF), Color(0xFFC99EFF))
                    CoverMediaKind.IMAGE -> QuadColors(Color(0xFF162B26), Color(0xFF0E1B18), Color(0x3D52CCA8), Color(0xFF72D6B7))
                    CoverMediaKind.ARCHIVE -> QuadColors(Color(0xFF2B2217), Color(0xFF19140E), Color(0x3DE8AE60), Color(0xFFE7B875))
                }
            } else {
                when (kind) {
                    CoverMediaKind.VIDEO -> QuadColors(Color(0xFFE3ECFA), Color(0xFFD0DFF5), Color(0xB8FFFFFF), Color(0xFF2B5FB8))
                    CoverMediaKind.AUDIO -> QuadColors(Color(0xFFEEE5FA), Color(0xFFDFD0F4), Color(0xB8FFFFFF), Color(0xFF6F3DB8))
                    CoverMediaKind.IMAGE -> QuadColors(Color(0xFFE0F3EC), Color(0xFFCAE7DD), Color(0xB8FFFFFF), Color(0xFF1B7F62))
                    CoverMediaKind.ARCHIVE -> QuadColors(Color(0xFFF6ECE0), Color(0xFFEAD8C2), Color(0xB8FFFFFF), Color(0xFF9C621D))
                }
            }
        }
    }

    val topRimColor = if (isDark) {
        Color.White.copy(alpha = if (style == CoverFallbackStyle.AMBIENT) 0.13f else 0.09f)
    } else {
        Color.White.copy(alpha = 0.88f)
    }

    val backdropFill = if (isDark) Color.White.copy(alpha = 0.085f) else Color.White.copy(alpha = 0.72f)
    val backdropRim = if (isDark) Color.White.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.92f)
    val cutoutSurface = lerp(gradStart, gradEnd, 0.4f)

    Box(
        modifier = modifier.background(Brush.linearGradient(listOf(gradStart, gradEnd))),
        contentAlignment = Alignment.Center,
    ) {
        // Subtle studio top-left radial bloom + hairline specular top edge
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor, Color.Transparent),
                    center = Offset(size.width * 0.26f, size.height * 0.18f),
                    radius = maxOf(size.width, size.height) * 0.72f,
                ),
            )
            drawLine(
                color = topRimColor,
                start = Offset(0f, 0.5f),
                end = Offset(size.width, 0.5f),
                strokeWidth = 1f,
            )
        }

        if (compactRow) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconWithOptionalBackdrop(
                        kind = kind,
                        iconStyle = iconStyle,
                        tint = fgColor,
                        cutoutColor = cutoutSurface,
                        showBackdrop = showIconBackdrop,
                        iconSize = if (showIconBackdrop) 18.dp else 28.dp,
                        backdropSize = 34.dp,
                        backdropCorner = 10.dp,
                        backdropFill = backdropFill,
                        backdropRim = backdropRim,
                    )
                    Text(
                        text = kind.chineseLabel(),
                        color = fgColor,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.25.sp,
                        maxLines = 1,
                    )
                }
                if (compactSizeText.isNotBlank()) {
                    MagnetCoverOverlayPill(text = compactSizeText, fontSizeSp = 10f)
                }
            }
        } else {
            IconWithOptionalBackdrop(
                kind = kind,
                iconStyle = iconStyle,
                tint = fgColor,
                cutoutColor = cutoutSurface,
                showBackdrop = showIconBackdrop,
                iconSize = if (showIconBackdrop) iconSizeBoxed else iconSizeUnboxed,
                backdropSize = backdropSize,
                backdropCorner = backdropCorner,
                backdropFill = backdropFill,
                backdropRim = backdropRim,
            )
        }
    }
}

@Composable
private fun IconWithOptionalBackdrop(
    kind: CoverMediaKind,
    iconStyle: CoverIconStyle,
    tint: Color,
    cutoutColor: Color,
    showBackdrop: Boolean,
    iconSize: Dp,
    backdropSize: Dp,
    backdropCorner: Dp,
    backdropFill: Color,
    backdropRim: Color,
) {
    if (showBackdrop) {
        val shape = RoundedCornerShape(backdropCorner)
        Box(
            modifier = Modifier
                .size(backdropSize)
                .clip(shape)
                .background(backdropFill)
                .border(0.75.dp, backdropRim, shape),
            contentAlignment = Alignment.Center,
        ) {
            MagnetCoverMediaIcon(
                kind = kind,
                style = iconStyle,
                tint = tint,
                cutoutColor = cutoutColor,
                modifier = Modifier.size(iconSize),
            )
        }
    } else {
        MagnetCoverMediaIcon(
            kind = kind,
            style = iconStyle,
            tint = tint,
            cutoutColor = cutoutColor,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Resolution-independent Canvas icons across 4 curated icon packs:
 * EDITORIAL (胶片物象), GEOMETRIC (极简几何), SOLID (饱满实心), GLYPH (轻盈线条).
 */
@Composable
fun MagnetCoverMediaIcon(
    kind: CoverMediaKind,
    style: CoverIconStyle,
    tint: Color,
    modifier: Modifier = Modifier,
    cutoutColor: Color = MagnetTheme.colors.bgSurface,
) {
    Canvas(modifier = modifier) {
        val u = minOf(size.width, size.height) / 24f
        val ox = (size.width - 24f * u) / 2f
        val oy = (size.height - 24f * u) / 2f
        fun pt(x: Float, y: Float) = Offset(ox + x * u, oy + y * u)

        when (style) {
            CoverIconStyle.EDITORIAL -> drawEditorialIcon(kind, u, ::pt, tint, cutoutColor)
            CoverIconStyle.GEOMETRIC -> drawGeometricIcon(kind, u, ::pt, tint)
            CoverIconStyle.SOLID -> drawSolidIcon(kind, u, ::pt, tint, cutoutColor)
            CoverIconStyle.GLYPH -> drawGlyphIcon(kind, u, ::pt, tint)
        }
    }
}

private fun DrawScope.drawEditorialIcon(
    kind: CoverMediaKind,
    u: Float,
    pt: (Float, Float) -> Offset,
    tint: Color,
    cutout: Color,
) {
    when (kind) {
        CoverMediaKind.VIDEO -> {
            // Cinema Clapperboard with angled top slate + play prism
            drawRoundRect(
                color = tint.copy(alpha = tint.alpha * 0.22f),
                topLeft = pt(2.5f, 8.5f),
                size = Size(19f * u, 12f * u),
                cornerRadius = CornerRadius(3f * u, 3f * u),
            )
            drawRoundRect(
                color = tint,
                topLeft = pt(2.5f, 4f),
                size = Size(19f * u, 4.8f * u),
                cornerRadius = CornerRadius(2.2f * u, 2.2f * u),
            )
            listOf(7.2f, 12.6f, 18f).forEach { sx ->
                drawLine(
                    color = cutout,
                    start = pt(sx, 4f),
                    end = pt(sx - 1.8f, 8.5f),
                    strokeWidth = 1.5f * u,
                    cap = StrokeCap.Round,
                )
            }
            val play = Path().apply {
                moveTo(pt(10.3f, 11.4f).x, pt(10.3f, 11.4f).y)
                lineTo(pt(15.6f, 14.5f).x, pt(15.6f, 14.5f).y)
                lineTo(pt(10.3f, 17.6f).x, pt(10.3f, 17.6f).y)
                close()
            }
            drawPath(play, color = tint)
        }
        CoverMediaKind.AUDIO -> {
            // Hi-Fi Vinyl Record + Tonearm
            val center = pt(11f, 12.5f)
            drawCircle(color = tint.copy(alpha = tint.alpha * 0.20f), radius = 8.4f * u, center = center)
            drawCircle(color = tint, radius = 8.4f * u, center = center, style = Stroke(width = 1.6f * u))
            drawArc(
                color = tint.copy(alpha = tint.alpha * 0.55f),
                startAngle = 210f,
                sweepAngle = 55f,
                useCenter = false,
                topLeft = pt(5.6f, 7.1f),
                size = Size(10.8f * u, 10.8f * u),
                style = Stroke(width = 1.35f * u, cap = StrokeCap.Round),
            )
            drawCircle(color = tint, radius = 3.0f * u, center = center)
            drawCircle(color = cutout, radius = 1.05f * u, center = center)
            val arm = Path().apply {
                moveTo(pt(20.2f, 5.2f).x, pt(20.2f, 5.2f).y)
                lineTo(pt(20.2f, 12.4f).x, pt(20.2f, 12.4f).y)
                lineTo(pt(17.4f, 14.8f).x, pt(17.4f, 14.8f).y)
            }
            drawPath(arm, color = tint, style = Stroke(width = 1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(color = tint, radius = 1.4f * u, center = pt(20.2f, 5.2f))
        }
        CoverMediaKind.IMAGE -> {
            // Dual layered photo stack + mountain & sun
            rotate(degrees = 6f, pivot = pt(13.5f, 10f)) {
                drawRoundRect(
                    color = tint.copy(alpha = tint.alpha * 0.18f),
                    topLeft = pt(6f, 3.2f),
                    size = Size(15f * u, 13.5f * u),
                    cornerRadius = CornerRadius(2.8f * u, 2.8f * u),
                )
            }
            drawRoundRect(
                color = tint.copy(alpha = tint.alpha * 0.24f),
                topLeft = pt(2.8f, 6f),
                size = Size(16.4f * u, 14f * u),
                cornerRadius = CornerRadius(3f * u, 3f * u),
            )
            drawRoundRect(
                color = tint,
                topLeft = pt(2.8f, 6f),
                size = Size(16.4f * u, 14f * u),
                cornerRadius = CornerRadius(3f * u, 3f * u),
                style = Stroke(width = 1.6f * u),
            )
            drawCircle(color = tint, radius = 1.45f * u, center = pt(7.6f, 10.4f))
            val peaks = Path().apply {
                moveTo(pt(4.6f, 18.2f).x, pt(4.6f, 18.2f).y)
                lineTo(pt(9.0f, 13.4f).x, pt(9.0f, 13.4f).y)
                lineTo(pt(11.8f, 16.4f).x, pt(11.8f, 16.4f).y)
                lineTo(pt(14.3f, 13.8f).x, pt(14.3f, 13.8f).y)
                lineTo(pt(17.5f, 18.2f).x, pt(17.5f, 18.2f).y)
                close()
            }
            drawPath(peaks, color = tint)
        }
        CoverMediaKind.ARCHIVE -> {
            // Zipper archive folder
            val folder = Path().apply {
                moveTo(pt(5.5f, 4f).x, pt(5.5f, 4f).y)
                lineTo(pt(9.8f, 4f).x, pt(9.8f, 4f).y)
                lineTo(pt(12.2f, 6.4f).x, pt(12.2f, 6.4f).y)
                lineTo(pt(18.5f, 6.4f).x, pt(18.5f, 6.4f).y)
                quadraticTo(pt(21f, 6.4f).x, pt(21f, 6.4f).y, pt(21f, 8.9f).x, pt(21f, 8.9f).y)
                lineTo(pt(21f, 17.5f).x, pt(21f, 17.5f).y)
                quadraticTo(pt(21f, 20f).x, pt(21f, 20f).y, pt(18.5f, 20f).x, pt(18.5f, 20f).y)
                lineTo(pt(5.5f, 20f).x, pt(5.5f, 20f).y)
                quadraticTo(pt(3f, 20f).x, pt(3f, 20f).y, pt(3f, 17.5f).x, pt(3f, 17.5f).y)
                lineTo(pt(3f, 6.5f).x, pt(3f, 6.5f).y)
                quadraticTo(pt(3f, 4f).x, pt(3f, 4f).y, pt(5.5f, 4f).x, pt(5.5f, 4f).y)
                close()
            }
            drawPath(folder, color = tint.copy(alpha = tint.alpha * 0.22f))
            drawPath(folder, color = tint, style = Stroke(width = 1.6f * u, join = StrokeJoin.Round))
            drawLine(
                color = tint,
                start = pt(12f, 6.8f),
                end = pt(12f, 15.2f),
                strokeWidth = 2f * u,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.6f * u, 2.2f * u), 0f),
            )
            drawRoundRect(
                color = tint,
                topLeft = pt(10.2f, 13.5f),
                size = Size(3.6f * u, 4.2f * u),
                cornerRadius = CornerRadius(1.1f * u, 1.1f * u),
            )
        }
    }
}

private fun DrawScope.drawGeometricIcon(
    kind: CoverMediaKind,
    u: Float,
    pt: (Float, Float) -> Offset,
    tint: Color,
) {
    when (kind) {
        CoverMediaKind.VIDEO -> {
            drawRoundRect(
                color = tint,
                topLeft = pt(2.5f, 5f),
                size = Size(19f * u, 14f * u),
                cornerRadius = CornerRadius(3f * u, 3f * u),
                style = Stroke(width = 1.7f * u),
            )
            val sprocket = tint.copy(alpha = tint.alpha * 0.65f)
            drawLine(sprocket, pt(6.2f, 5f), pt(6.2f, 19f), strokeWidth = 1.4f * u)
            drawLine(sprocket, pt(17.8f, 5f), pt(17.8f, 19f), strokeWidth = 1.4f * u)
            drawLine(sprocket, pt(2.8f, 9.6f), pt(6.2f, 9.6f), strokeWidth = 1.4f * u)
            drawLine(sprocket, pt(2.8f, 14.4f), pt(6.2f, 14.4f), strokeWidth = 1.4f * u)
            drawLine(sprocket, pt(17.8f, 9.6f), pt(21.2f, 9.6f), strokeWidth = 1.4f * u)
            drawLine(sprocket, pt(17.8f, 14.4f), pt(21.2f, 14.4f), strokeWidth = 1.4f * u)
            val play = Path().apply {
                moveTo(pt(10.4f, 9.2f).x, pt(10.4f, 9.2f).y)
                lineTo(pt(15.1f, 12f).x, pt(15.1f, 12f).y)
                lineTo(pt(10.4f, 14.8f).x, pt(10.4f, 14.8f).y)
                close()
            }
            drawPath(play, color = tint)
        }
        CoverMediaKind.AUDIO -> {
            val bars = listOf(
                Triple(3f, 9.5f, 5f) to 0.6f,
                Triple(7f, 6f, 12f) to 0.85f,
                Triple(11f, 3.5f, 17f) to 1.0f,
                Triple(15f, 6.8f, 10.4f) to 0.85f,
                Triple(19f, 9f, 6f) to 0.6f,
            )
            bars.forEach { (geom, alphaMul) ->
                drawRoundRect(
                    color = tint.copy(alpha = tint.alpha * alphaMul),
                    topLeft = pt(geom.first, geom.second),
                    size = Size(2.4f * u, geom.third * u),
                    cornerRadius = CornerRadius(1.2f * u, 1.2f * u),
                )
            }
        }
        CoverMediaKind.IMAGE -> {
            drawRoundRect(
                color = tint,
                topLeft = pt(3f, 4.5f),
                size = Size(18f * u, 15f * u),
                cornerRadius = CornerRadius(3.2f * u, 3.2f * u),
                style = Stroke(width = 1.7f * u),
            )
            drawCircle(color = tint, radius = 4f * u, center = pt(12f, 12f), style = Stroke(width = 1.7f * u))
            drawCircle(color = tint, radius = 1.5f * u, center = pt(12f, 12f))
            drawCircle(color = tint, radius = 1.0f * u, center = pt(17.2f, 8.2f))
        }
        CoverMediaKind.ARCHIVE -> {
            val hex = Path().apply {
                moveTo(pt(12f, 3.2f).x, pt(12f, 3.2f).y)
                lineTo(pt(19.6f, 7.4f).x, pt(19.6f, 7.4f).y)
                lineTo(pt(19.6f, 16.6f).x, pt(19.6f, 16.6f).y)
                lineTo(pt(12f, 20.8f).x, pt(12f, 20.8f).y)
                lineTo(pt(4.4f, 16.6f).x, pt(4.4f, 16.6f).y)
                lineTo(pt(4.4f, 7.4f).x, pt(4.4f, 7.4f).y)
                close()
            }
            drawPath(hex, color = tint, style = Stroke(width = 1.7f * u, join = StrokeJoin.Round))
            val inner = tint.copy(alpha = tint.alpha * 0.72f)
            drawLine(inner, pt(12f, 12f), pt(12f, 20.8f), strokeWidth = 1.5f * u)
            drawLine(inner, pt(12f, 12f), pt(19.6f, 7.4f), strokeWidth = 1.5f * u)
            drawLine(inner, pt(12f, 12f), pt(4.4f, 7.4f), strokeWidth = 1.5f * u)
            drawLine(tint, pt(8.3f, 5.3f), pt(15.8f, 9.6f), strokeWidth = 1.6f * u, cap = StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawSolidIcon(
    kind: CoverMediaKind,
    u: Float,
    pt: (Float, Float) -> Offset,
    tint: Color,
    cutout: Color,
) {
    when (kind) {
        CoverMediaKind.VIDEO -> {
            drawRoundRect(
                color = tint,
                topLeft = pt(2.5f, 4.5f),
                size = Size(19f * u, 15f * u),
                cornerRadius = CornerRadius(3f * u, 3f * u),
            )
            val play = Path().apply {
                moveTo(pt(9.6f, 8.8f).x, pt(9.6f, 8.8f).y)
                lineTo(pt(15.6f, 12f).x, pt(15.6f, 12f).y)
                lineTo(pt(9.6f, 15.2f).x, pt(9.6f, 15.2f).y)
                close()
            }
            drawPath(play, color = cutout)
        }
        CoverMediaKind.AUDIO -> {
            // Dual-beam eighth notes
            val beam = Path().apply {
                moveTo(pt(9.2f, 6.2f).x, pt(9.2f, 6.2f).y)
                lineTo(pt(19.2f, 4.1f).x, pt(19.2f, 4.1f).y)
                lineTo(pt(19.2f, 7.4f).x, pt(19.2f, 7.4f).y)
                lineTo(pt(9.2f, 9.5f).x, pt(9.2f, 9.5f).y)
                close()
            }
            drawPath(beam, color = tint)
            drawLine(tint, pt(10.2f, 6.8f), pt(10.2f, 17.5f), strokeWidth = 2.1f * u, cap = StrokeCap.Round)
            drawLine(tint, pt(18.2f, 5.2f), pt(18.2f, 15.8f), strokeWidth = 2.1f * u, cap = StrokeCap.Round)
            drawCircle(color = tint, radius = 3.1f * u, center = pt(7.8f, 17.6f))
            drawCircle(color = tint, radius = 3.1f * u, center = pt(15.8f, 15.9f))
        }
        CoverMediaKind.IMAGE -> {
            drawRoundRect(
                color = tint,
                topLeft = pt(3f, 4f),
                size = Size(18f * u, 16f * u),
                cornerRadius = CornerRadius(2.8f * u, 2.8f * u),
            )
            drawCircle(color = cutout, radius = 1.7f * u, center = pt(8.5f, 9.4f))
            val peaks = Path().apply {
                moveTo(pt(5.2f, 17.8f).x, pt(5.2f, 17.8f).y)
                lineTo(pt(8.8f, 12.8f).x, pt(8.8f, 12.8f).y)
                lineTo(pt(11.3f, 15.3f).x, pt(11.3f, 15.3f).y)
                lineTo(pt(14.6f, 11.4f).x, pt(14.6f, 11.4f).y)
                lineTo(pt(18.8f, 17.8f).x, pt(18.8f, 17.8f).y)
                close()
            }
            drawPath(peaks, color = cutout)
        }
        CoverMediaKind.ARCHIVE -> {
            drawRoundRect(
                color = tint,
                topLeft = pt(3f, 4.5f),
                size = Size(18f * u, 4.4f * u),
                cornerRadius = CornerRadius(1.5f * u, 1.5f * u),
            )
            drawRoundRect(
                color = tint,
                topLeft = pt(4.8f, 10.2f),
                size = Size(14.4f * u, 9.6f * u),
                cornerRadius = CornerRadius(2f * u, 2f * u),
            )
            drawLine(
                color = cutout,
                start = pt(9.5f, 13.8f),
                end = pt(14.5f, 13.8f),
                strokeWidth = 1.8f * u,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.drawGlyphIcon(
    kind: CoverMediaKind,
    u: Float,
    pt: (Float, Float) -> Offset,
    tint: Color,
) {
    val stroke = Stroke(width = 1.65f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (kind) {
        CoverMediaKind.VIDEO -> {
            drawRoundRect(
                color = tint,
                topLeft = pt(2.8f, 4.8f),
                size = Size(18.4f * u, 14.4f * u),
                cornerRadius = CornerRadius(3.2f * u, 3.2f * u),
                style = stroke,
            )
            val play = Path().apply {
                moveTo(pt(10.2f, 9.4f).x, pt(10.2f, 9.4f).y)
                lineTo(pt(14.8f, 12f).x, pt(14.8f, 12f).y)
                lineTo(pt(10.2f, 14.6f).x, pt(10.2f, 14.6f).y)
                close()
            }
            drawPath(play, color = tint, style = stroke)
        }
        CoverMediaKind.AUDIO -> {
            drawArc(
                color = tint,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = pt(4f, 5.5f),
                size = Size(16f * u, 16f * u),
                style = stroke,
            )
            drawRoundRect(
                color = tint,
                topLeft = pt(3f, 13f),
                size = Size(3.5f * u, 6f * u),
                cornerRadius = CornerRadius(1.75f * u, 1.75f * u),
                style = stroke,
            )
            drawRoundRect(
                color = tint,
                topLeft = pt(17.5f, 13f),
                size = Size(3.5f * u, 6f * u),
                cornerRadius = CornerRadius(1.75f * u, 1.75f * u),
                style = stroke,
            )
        }
        CoverMediaKind.IMAGE -> {
            drawRoundRect(
                color = tint,
                topLeft = pt(3f, 4.5f),
                size = Size(18f * u, 15f * u),
                cornerRadius = CornerRadius(3f * u, 3f * u),
                style = stroke,
            )
            drawCircle(color = tint, radius = 1.4f * u, center = pt(8.5f, 9.5f), style = stroke)
            val peaks = Path().apply {
                moveTo(pt(3.4f, 18.6f).x, pt(3.4f, 18.6f).y)
                lineTo(pt(8.5f, 13.8f).x, pt(8.5f, 13.8f).y)
                lineTo(pt(11f, 16.3f).x, pt(11f, 16.3f).y)
                lineTo(pt(16.2f, 11.1f).x, pt(16.2f, 11.1f).y)
                lineTo(pt(20.6f, 15.5f).x, pt(20.6f, 15.5f).y)
            }
            drawPath(peaks, color = tint, style = stroke)
        }
        CoverMediaKind.ARCHIVE -> {
            drawRoundRect(
                color = tint,
                topLeft = pt(3f, 4.5f),
                size = Size(18f * u, 4.2f * u),
                cornerRadius = CornerRadius(1.5f * u, 1.5f * u),
                style = stroke,
            )
            val body = Path().apply {
                moveTo(pt(4.8f, 8.7f).x, pt(4.8f, 8.7f).y)
                lineTo(pt(4.8f, 18f).x, pt(4.8f, 18f).y)
                quadraticTo(pt(4.8f, 20f).x, pt(4.8f, 20f).y, pt(6.8f, 20f).x, pt(6.8f, 20f).y)
                lineTo(pt(17.2f, 20f).x, pt(17.2f, 20f).y)
                quadraticTo(pt(19.2f, 20f).x, pt(19.2f, 20f).y, pt(19.2f, 18f).x, pt(19.2f, 18f).y)
                lineTo(pt(19.2f, 8.7f).x, pt(19.2f, 8.7f).y)
            }
            drawPath(body, color = tint, style = stroke)
            drawLine(tint, pt(10f, 13f), pt(14f, 13f), strokeWidth = 1.65f * u, cap = StrokeCap.Round)
        }
    }
}

private data class QuadColors(
    val start: Color,
    val end: Color,
    val glow: Color,
    val fg: Color,
)
