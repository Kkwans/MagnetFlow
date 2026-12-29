package com.magnetflow.core.designsystem.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing

object MagnetMotion {
    val StandardEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
    val PressEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    const val QuickDurationMs = 160
    const val DropupDurationMs = 200
    const val StandardDurationMs = 220
    const val DetailDurationMs = 240

    fun isSystemAnimatorDisabled(context: Context): Boolean {
        val scale = try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        } catch (_: Throwable) {
            1f
        }
        return scale == 0f
    }

    fun effectiveReducedMotion(prefReduced: Boolean, systemDisabled: Boolean): Boolean =
        prefReduced || systemDisabled
}
