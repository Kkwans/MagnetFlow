package com.magnetflow.core.designsystem.glass

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.model.GlassStyle
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur

@Composable
fun MagnetGlassSurface(
    modifier: Modifier = Modifier,
    role: GlassRole = GlassRole.BAR,
    shape: Shape = RectangleShape,
    glassStyle: GlassStyle = MagnetTheme.glassStyle,
    customOpacity: Int = MagnetTheme.glassCustomOpacity,
    customBlur: Int = MagnetTheme.glassCustomBlur,
    hazeState: HazeState? = MagnetTheme.hazeState,
    showBorder: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = MagnetTheme.colors
    val spec = remember(glassStyle, tokens, role, customOpacity, customBlur) {
        MagnetGlassConfig.specFor(
            style = glassStyle,
            tokens = tokens,
            role = role,
            customOpacity = customOpacity,
            customBlur = customBlur,
            apiLevel = Build.VERSION.SDK_INT,
        )
    }

    val useHaze = spec.blurEnabled && hazeState != null
    val surfaceModifier = modifier
        .clip(shape)
        .then(
            if (useHaze) {
                val blurStyle = remember(spec) { MagnetGlassConfig.toHazeBlurStyle(spec) }
                Modifier.hazeBlur(HazeInput.Sources(hazeState), blurStyle)
            } else {
                Modifier.background(
                    color = if (glassStyle == GlassStyle.SOLID) spec.tintColor else spec.fallbackColor,
                    shape = shape,
                )
            },
        )
        .then(
            if (showBorder) {
                Modifier.border(BorderStroke(spec.borderWidth, spec.borderColor), shape)
            } else {
                Modifier
            },
        )

    Box(modifier = surfaceModifier, content = content)
}
