package com.magnetflow.core.designsystem.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Responsive window width buckets driven solely by real-time available window bounds,
 * mirroring Fileway's adaptive layout contract.
 */
enum class MagnetWindowClass {
    /** < 600dp: phone portrait, folded outer screen, or narrow split-screen window. */
    COMPACT,

    /** 600dp..839dp: 8"-11" tablet portrait or unfolded foldable. */
    MEDIUM,

    /** 840dp..1199dp: 10"-12" tablet landscape, primary dual-pane workspace. */
    EXPANDED,

    /** >= 1200dp: 12.4"-14.6" large tablet landscape or desktop windowing. */
    LARGE,
}

enum class MagnetHeightClass {
    COMPACT,
    MEDIUM,
    EXPANDED,
}

@Immutable
data class MagnetWindowLayout(
    val widthDp: Int,
    val heightDp: Int,
    val windowClass: MagnetWindowClass,
    val heightClass: MagnetHeightClass,
) {
    val isCompact: Boolean get() = windowClass == MagnetWindowClass.COMPACT
    val isMedium: Boolean get() = windowClass == MagnetWindowClass.MEDIUM
    val isExpanded: Boolean get() = windowClass == MagnetWindowClass.EXPANDED
    val isLarge: Boolean get() = windowClass == MagnetWindowClass.LARGE

    /** Show side NavigationRail / Sidebar instead of floating bottom bar on >= 600dp windows. */
    val useNavigationRail: Boolean get() = windowClass != MagnetWindowClass.COMPACT

    /** Default to an expanded 232dp text sidebar on >= 1200dp displays. */
    val useExpandedSidebarDefault: Boolean get() = windowClass == MagnetWindowClass.LARGE

    /** Enable resizable Master-Detail dual-pane workspace on >= 840dp windows. */
    val useDualPane: Boolean get() = windowClass == MagnetWindowClass.EXPANDED || windowClass == MagnetWindowClass.LARGE

    /** Bound modal glass sheets to centered 520dp floating panels on tablets. */
    val useBoundedModalSheet: Boolean get() = windowClass != MagnetWindowClass.COMPACT

    val horizontalPadding: Dp get() = if (isCompact) 20.dp else 28.dp
    val contentMaxWidth: Dp get() = 760.dp

    companion object {
        val CompactDefault = from(widthDp = 412, heightDp = 915, smallestScreenWidthDp = 412)

        fun from(
            widthDp: Int,
            heightDp: Int,
            smallestScreenWidthDp: Int = minOf(widthDp, heightDp),
        ): MagnetWindowLayout {
            val safeWidth = widthDp.coerceAtLeast(1)
            val safeHeight = heightDp.coerceAtLeast(1)
            val safeSmallestWidth = smallestScreenWidthDp.coerceAtLeast(1)
            val phoneLandscape = safeHeight < 480 || (safeSmallestWidth < 580 && safeHeight < 520)
            val wClass = when {
                phoneLandscape || safeWidth < 600 -> MagnetWindowClass.COMPACT
                safeWidth < 840 -> MagnetWindowClass.MEDIUM
                safeWidth < 1200 -> MagnetWindowClass.EXPANDED
                else -> MagnetWindowClass.LARGE
            }
            val hClass = when {
                safeHeight < 480 -> MagnetHeightClass.COMPACT
                safeHeight < 900 -> MagnetHeightClass.MEDIUM
                else -> MagnetHeightClass.EXPANDED
            }
            return MagnetWindowLayout(
                widthDp = safeWidth,
                heightDp = safeHeight,
                windowClass = wClass,
                heightClass = hClass,
            )
        }
    }
}

val LocalMagnetWindowLayout = staticCompositionLocalOf { MagnetWindowLayout.CompactDefault }

@Composable
fun rememberMagnetWindowLayout(): MagnetWindowLayout {
    val container = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val widthDp = if (container.width > 0) {
        with(density) { container.width.toDp().value.toInt() }
    } else {
        configuration.screenWidthDp
    }
    val heightDp = if (container.height > 0) {
        with(density) { container.height.toDp().value.toInt() }
    } else {
        configuration.screenHeightDp
    }
    val smallestWidthDp = configuration.smallestScreenWidthDp
        .takeIf { it > 0 }
        ?: minOf(widthDp, heightDp)
    return remember(widthDp, heightDp, smallestWidthDp) {
        MagnetWindowLayout.from(
            widthDp = widthDp,
            heightDp = heightDp,
            smallestScreenWidthDp = smallestWidthDp,
        )
    }
}
