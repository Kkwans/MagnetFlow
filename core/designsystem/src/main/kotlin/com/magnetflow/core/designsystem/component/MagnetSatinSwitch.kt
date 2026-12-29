package com.magnetflow.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.magnetflow.core.designsystem.theme.MagnetMotion
import com.magnetflow.core.designsystem.theme.MagnetTheme

@Composable
fun MagnetSatinSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val tokens = MagnetTheme.colors
    val reducedMotion = MagnetTheme.reducedMotion
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val trackColor by animateColorAsState(
        targetValue = if (checked) tokens.switchOnTrack else tokens.switchOffTrack,
        animationSpec = tween(if (reducedMotion) 1 else MagnetMotion.DetailDurationMs, easing = MagnetMotion.StandardEasing),
        label = "satin_switch_track",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) tokens.switchOnThumb else tokens.switchOffThumb,
        animationSpec = tween(if (reducedMotion) 1 else MagnetMotion.StandardDurationMs, easing = MagnetMotion.StandardEasing),
        label = "satin_switch_thumb",
    )
    val thumbWidth by animateDpAsState(
        targetValue = if (pressed && !reducedMotion) 26.dp else 23.dp,
        animationSpec = tween(if (reducedMotion) 1 else MagnetMotion.QuickDurationMs, easing = MagnetMotion.StandardEasing),
        label = "satin_switch_thumb_width",
    )
    val thumbOffsetX by animateDpAsState(
        targetValue = when {
            checked && pressed && !reducedMotion -> 16.dp
            checked -> 19.dp
            else -> 0.dp
        },
        animationSpec = tween(if (reducedMotion) 1 else 260, easing = MagnetMotion.StandardEasing),
        label = "satin_switch_thumb_offset",
    )

    Box(
        modifier = modifier
            .size(width = 46.dp, height = 27.dp)
            .clip(CircleShape)
            .background(trackColor.copy(alpha = if (enabled) trackColor.alpha else trackColor.alpha * 0.5f))
            .then(
                if (checked) {
                    Modifier.border(0.5.dp, Color.Black.copy(alpha = 0.06f), CircleShape)
                } else {
                    Modifier
                },
            )
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = onCheckedChange,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = 2.dp + thumbOffsetX)
                .width(thumbWidth)
                .height(23.dp)
                .shadow(elevation = 1.dp, shape = CircleShape, clip = false)
                .clip(CircleShape)
                .background(thumbColor),
        )
    }
}
