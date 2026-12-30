package com.magnetflow.core.designsystem.theme

import androidx.compose.ui.graphics.Color

object MagnetSemanticColors {
    fun ok(isDark: Boolean): Color = if (isDark) Color(0xFF30B36B) else Color(0xFF1E874B)
    fun mid(isDark: Boolean): Color = if (isDark) Color(0xFFD69E2E) else Color(0xFFAD7211)
    fun slow(isDark: Boolean): Color = if (isDark) Color(0xFFD97736) else Color(0xFFBA5319)
    fun error(isDark: Boolean): Color = if (isDark) Color(0xFFDC5852) else Color(0xFFC43B35)
    fun warn(isDark: Boolean): Color = mid(isDark)

    fun latencyColor(latencyMs: Long, isDark: Boolean): Color = when {
        latencyMs < 500L -> ok(isDark)
        latencyMs <= 1_500L -> mid(isDark)
        else -> slow(isDark)
    }
}
