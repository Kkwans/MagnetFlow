package com.magnetflow.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.magnetflow.core.designsystem.theme.MagnetTheme

@Composable
fun OpticalChevronRight(
    modifier: Modifier = Modifier,
    tint: Color = MagnetTheme.colors.inkMuted,
) {
    Canvas(modifier = modifier.size(width = 7.dp, height = 12.dp)) {
        val sx = size.width / 7f
        val sy = size.height / 12f
        val path = Path().apply {
            moveTo(1f * sx, 1f * sy)
            lineTo(6f * sx, 6f * sy)
            lineTo(1f * sx, 11f * sy)
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(
                width = 1.7f * sx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}
