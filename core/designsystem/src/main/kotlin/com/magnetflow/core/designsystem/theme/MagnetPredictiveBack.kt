package com.magnetflow.core.designsystem.theme

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * Fileway-style spatial card layer for Navigation Compose predictive back:
 * scales down slightly, gains dynamic rounded corners and elevation as the
 * transition scrubs from [EnterExitState.Visible] toward [EnterExitState.PostExit].
 */
@Composable
fun MagnetPredictiveBackSurface(
    scope: AnimatedContentScope,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        Box(modifier = modifier.fillMaxSize()) { content() }
        return
    }
    val exitProgress by scope.transition.animateFloat(
        transitionSpec = {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            )
        },
        label = "magnet_predictive_back_progress",
    ) { state ->
        when (state) {
            EnterExitState.PreEnter -> 0f
            EnterExitState.Visible -> 0f
            EnterExitState.PostExit -> 1f
        }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = exitProgress.coerceIn(0f, 1f)
                val scale = 1f - 0.07f * p
                scaleX = scale
                scaleY = scale
                clip = p > 0.001f
                if (clip) shape = RoundedCornerShape((24f * p).dp)
                if (p > 0.001f) shadowElevation = (16f * p).dp.toPx()
            },
    ) {
        content()
    }
}
