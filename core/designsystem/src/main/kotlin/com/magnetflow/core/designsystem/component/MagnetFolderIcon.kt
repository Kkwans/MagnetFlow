package com.magnetflow.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.magnetflow.core.designsystem.theme.MagnetTheme

enum class MagnetFolderIconSize(val width: Dp, val height: Dp) {
    SM(width = 30.dp, height = 24.dp),
    MD(width = 44.dp, height = 36.dp),
    LG(width = 64.dp, height = 52.dp),
}

/**
 * Refined Swiss-minimal dual-layer dimensional folder icon crafted specifically
 * for both Light and Dark surfaces (replaces the flat v15 prototype SVG per user feedback).
 *
 * - Light mode: warm sandstone-silver back tab + luminous ivory front pocket + subtle crease & top highlight.
 * - Dark mode: deep brushed graphite back tab + rich satin obsidian-slate front body + crisp specular rim
 *   so it reads clearly and elegantly against dark cards without muddy gray flatness.
 */
@Composable
fun MagnetFolderIcon(
    size: MagnetFolderIconSize = MagnetFolderIconSize.LG,
    modifier: Modifier = Modifier,
) {
    val isDark = MagnetTheme.colors.isDark

    val backTop = if (isDark) Color(0xFF4A4E59) else Color(0xFFCAC6BC)
    val backBottom = if (isDark) Color(0xFF2E3139) else Color(0xFFB5B1A6)
    val frontTop = if (isDark) Color(0xFF5D6270) else Color(0xFFF6F4EF)
    val frontMid = if (isDark) Color(0xFF434752) else Color(0xFFEBE8E0)
    val frontBottom = if (isDark) Color(0xFF343741) else Color(0xFFDCD8CE)
    val sheetColor = if (isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.88f)
    val topRim = if (isDark) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.92f)
    val outlineColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)
    val shadowColor = if (isDark) Color.Black.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.11f)
    val creaseColor = if (isDark) Color.Black.copy(alpha = 0.30f) else Color.Black.copy(alpha = 0.06f)

    Canvas(modifier = modifier.size(width = size.width, height = size.height)) {
        val w = this.size.width
        val h = this.size.height
        val scale = w / 64f
        val rBack = 7f * scale
        val rFront = 8.5f * scale

        // Soft grounding shadow under folder base
        drawRoundRect(
            color = shadowColor,
            topLeft = Offset(3f * scale, h - 5.5f * scale),
            size = Size(w - 6f * scale, 5.5f * scale),
            cornerRadius = CornerRadius(4f * scale, 4f * scale),
        )

        // Back body with sculpted shoulder tab
        val backPath = Path().apply {
            val topY = 5f * scale
            val tabEndX = 24f * scale
            val shoulderX = 31f * scale
            val bodyTopY = 12f * scale
            val rightX = w - 2f * scale
            val bottomY = h - 3.5f * scale

            moveTo(2f * scale + rBack, topY)
            lineTo(tabEndX, topY)
            cubicTo(
                tabEndX + 3.2f * scale, topY,
                shoulderX - 2.6f * scale, bodyTopY,
                shoulderX + 1f * scale, bodyTopY,
            )
            lineTo(rightX - rBack, bodyTopY)
            arcTo(
                rect = Rect(rightX - rBack * 2, bodyTopY, rightX, bodyTopY + rBack * 2),
                startAngleDegrees = -90f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )
            lineTo(rightX, bottomY - rBack)
            arcTo(
                rect = Rect(rightX - rBack * 2, bottomY - rBack * 2, rightX, bottomY),
                startAngleDegrees = 0f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )
            lineTo(2f * scale + rBack, bottomY)
            arcTo(
                rect = Rect(2f * scale, bottomY - rBack * 2, 2f * scale + rBack * 2, bottomY),
                startAngleDegrees = 90f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )
            lineTo(2f * scale, topY + rBack)
            arcTo(
                rect = Rect(2f * scale, topY, 2f * scale + rBack * 2, topY + rBack * 2),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )
            close()
        }
        drawPath(
            path = backPath,
            brush = Brush.verticalGradient(
                colors = listOf(backTop, backBottom),
                startY = 5f * scale,
                endY = h - 3f * scale,
            ),
        )

        // Subtle inner document edge peeking between back & front pocket
        drawRoundRect(
            color = sheetColor,
            topLeft = Offset(7.5f * scale, 14.5f * scale),
            size = Size(w - 15f * scale, 6f * scale),
            cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale),
        )

        // Front pocket shadow crease
        val frontTopY = 17.5f * scale
        drawRoundRect(
            color = creaseColor,
            topLeft = Offset(2f * scale, frontTopY - 1.2f * scale),
            size = Size(w - 4f * scale, 4f * scale),
            cornerRadius = CornerRadius(rFront, rFront),
        )

        // Front dimensional satin body
        val frontRect = Size(w - 4f * scale, h - frontTopY - 3f * scale)
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(frontTop, frontMid, frontBottom),
                startY = frontTopY,
                endY = h - 3f * scale,
            ),
            topLeft = Offset(2f * scale, frontTopY),
            size = frontRect,
            cornerRadius = CornerRadius(rFront, rFront),
        )

        // Top specular rim highlight on front pocket (gives crisp glass/metal depth in dark mode)
        drawLine(
            color = topRim,
            start = Offset(2f * scale + rFront * 0.85f, frontTopY + 0.8f * scale),
            end = Offset(w - 2f * scale - rFront * 0.85f, frontTopY + 0.8f * scale),
            strokeWidth = (1.1f * scale).coerceAtLeast(1f),
        )

        // Crisp hairline border around front pocket
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(2f * scale, frontTopY),
            size = frontRect,
            cornerRadius = CornerRadius(rFront, rFront),
            style = Stroke(width = (0.75f * scale).coerceAtLeast(0.75f)),
        )

        // Subtle Swiss minimalist emboss bar on lower-center of pocket (only on MD/LG)
        if (size != MagnetFolderIconSize.SM) {
            val barW = 14f * scale
            val barH = 2.2f * scale
            drawRoundRect(
                color = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.09f),
                topLeft = Offset((w - barW) / 2f, h - 13f * scale),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barH / 2f, barH / 2f),
            )
        }
    }
}
