package com.magnetflow.core.designsystem.adaptive

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magnetflow.core.designsystem.component.OpticalChevronRight
import com.magnetflow.core.designsystem.glass.GlassRole
import com.magnetflow.core.designsystem.glass.MagnetGlassSurface
import com.magnetflow.core.designsystem.theme.MagnetTheme
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Immutable
data class MagnetSplitPaneSpec(
    val defaultRatio: Float = 0.42f,
    val minLeftDp: Float = 320f,
    val minRightDp: Float = 360f,
    val collapseLeftDp: Float = 160f,
    val dividerDp: Float = 12f,
)

@Immutable
data class MagnetSplitPaneLayoutResult(
    val canSplit: Boolean,
    val leftWidthDp: Float,
    val dividerWidthDp: Float,
    val rightWidthDp: Float,
    val effectiveRatio: Float,
)

@Immutable
data class MagnetSplitDragStep(
    val ratio: Float,
    val collapsed: Boolean,
    val snappedAnchor: Float?,
)

object MagnetSplitPaneMath {
    val SnapAnchors = floatArrayOf(0.35f, 0.50f, 0.65f)
    const val SnapThreshold = 0.015f

    fun minimumSplitWidthDp(spec: MagnetSplitPaneSpec): Float =
        spec.minLeftDp + spec.minRightDp + spec.dividerDp

    fun clampRatio(
        desiredRatio: Float,
        totalWidthDp: Float,
        spec: MagnetSplitPaneSpec,
    ): Float {
        val usable = (totalWidthDp - spec.dividerDp).coerceAtLeast(1f)
        val minRatio = (spec.minLeftDp / usable).coerceIn(0.15f, 0.85f)
        val maxRatio = (1f - spec.minRightDp / usable).coerceIn(minRatio, 0.85f)
        return desiredRatio.coerceIn(minRatio, maxRatio)
    }

    fun computeLayout(
        totalWidthDp: Float,
        ratio: Float,
        leftCollapsed: Boolean,
        spec: MagnetSplitPaneSpec,
    ): MagnetSplitPaneLayoutResult {
        val safeTotal = totalWidthDp.coerceAtLeast(0f)
        val canSplit = safeTotal >= minimumSplitWidthDp(spec)
        if (!canSplit) {
            return MagnetSplitPaneLayoutResult(
                canSplit = false,
                leftWidthDp = safeTotal,
                dividerWidthDp = 0f,
                rightWidthDp = 0f,
                effectiveRatio = 1f,
            )
        }
        if (leftCollapsed) {
            return MagnetSplitPaneLayoutResult(
                canSplit = true,
                leftWidthDp = 0f,
                dividerWidthDp = 0f,
                rightWidthDp = safeTotal,
                effectiveRatio = 0f,
            )
        }
        val effective = clampRatio(ratio, safeTotal, spec)
        val usable = (safeTotal - spec.dividerDp).coerceAtLeast(0f)
        val left = (usable * effective).coerceIn(spec.minLeftDp, usable - spec.minRightDp)
        val right = (usable - left).coerceAtLeast(spec.minRightDp)
        return MagnetSplitPaneLayoutResult(
            canSplit = true,
            leftWidthDp = left,
            dividerWidthDp = spec.dividerDp,
            rightWidthDp = right,
            effectiveRatio = effective,
        )
    }

    fun applyDragDelta(
        currentRatio: Float,
        rawLeftWidthDp: Float,
        deltaDp: Float,
        totalWidthDp: Float,
        spec: MagnetSplitPaneSpec,
    ): MagnetSplitDragStep {
        val usable = (totalWidthDp - spec.dividerDp).coerceAtLeast(1f)
        val candidateLeft = rawLeftWidthDp + deltaDp
        if (candidateLeft <= spec.collapseLeftDp) {
            return MagnetSplitDragStep(
                ratio = clampRatio(currentRatio, totalWidthDp, spec),
                collapsed = true,
                snappedAnchor = null,
            )
        }
        val clamped = clampRatio(candidateLeft / usable, totalWidthDp, spec)
        val snapped = SnapAnchors.firstOrNull { abs(it - clamped) <= SnapThreshold }
        return MagnetSplitDragStep(
            ratio = snapped ?: clamped,
            collapsed = false,
            snappedAnchor = snapped,
        )
    }
}

object MagnetTabletLayoutStore {
    private const val PREFS_NAME = "magnetflow-tablet-layout"
    private const val PREFIX_RATIO = "split_ratio_"
    private const val KEY_SIDEBAR_EXPANDED = "sidebar_expanded"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun readRatio(context: Context, sceneKey: String, defaultRatio: Float): Float {
        val value = prefs(context).getFloat(PREFIX_RATIO + sceneKey, -1f)
        return if (value in 0.15f..0.85f) value else defaultRatio
    }

    fun saveRatio(context: Context, sceneKey: String, ratio: Float) {
        if (ratio in 0.15f..0.85f) {
            prefs(context).edit().putFloat(PREFIX_RATIO + sceneKey, ratio).apply()
        }
    }

    fun readSidebarExpanded(context: Context, defaultExpanded: Boolean): Boolean =
        prefs(context).getBoolean(KEY_SIDEBAR_EXPANDED, defaultExpanded)

    fun saveSidebarExpanded(context: Context, expanded: Boolean) {
        prefs(context).edit().putBoolean(KEY_SIDEBAR_EXPANDED, expanded).apply()
    }
}

@Stable
interface MagnetSplitController {
    val leftCollapsed: Boolean
    fun expandLeftPane()
    fun collapseLeftPane()
    fun toggleLeftPane()
    fun resetRatio()
}

val LocalMagnetSplitController = staticCompositionLocalOf<MagnetSplitController?> { null }

@Stable
class MagnetSplitWorkspaceState(
    val sceneKey: String,
    val spec: MagnetSplitPaneSpec,
    initialRatio: Float,
    private val onPersistRatio: (Float) -> Unit,
) : MagnetSplitController {
    var ratio by mutableFloatStateOf(initialRatio)
        internal set
    override var leftCollapsed by mutableStateOf(false)
        internal set
    internal var rawDragLeftDp by mutableFloatStateOf(0f)
    internal var lastSnappedAnchor by mutableStateOf<Float?>(null)

    fun updateRatio(newRatio: Float, persist: Boolean = false) {
        ratio = newRatio
        if (persist) onPersistRatio(newRatio)
    }

    fun persistCurrentRatio() {
        onPersistRatio(ratio)
    }

    override fun expandLeftPane() {
        leftCollapsed = false
    }

    override fun collapseLeftPane() {
        leftCollapsed = true
    }

    override fun toggleLeftPane() {
        leftCollapsed = !leftCollapsed
    }

    override fun resetRatio() {
        leftCollapsed = false
        ratio = spec.defaultRatio
        onPersistRatio(spec.defaultRatio)
    }
}

@Composable
fun rememberMagnetSplitWorkspaceState(
    sceneKey: String,
    spec: MagnetSplitPaneSpec = MagnetSplitPaneSpec(),
): MagnetSplitWorkspaceState {
    val context = LocalContext.current
    val initial = remember(sceneKey, spec.defaultRatio) {
        MagnetTabletLayoutStore.readRatio(context, sceneKey, spec.defaultRatio)
    }
    return remember(sceneKey, spec) {
        MagnetSplitWorkspaceState(
            sceneKey = sceneKey,
            spec = spec,
            initialRatio = initial,
            onPersistRatio = { MagnetTabletLayoutStore.saveRatio(context, sceneKey, it) },
        )
    }
}

/**
 * Resizable Master-Detail workspace for MagnetFlow tablet screens, modeled after Fileway's
 * SplitWorkspace with 12dp visual gap, 28dp touch zone, magnetic snap anchors (35%/50%/65%),
 * live ratio HUD pill, double-tap spring reset, and extreme-left collapse with edge restore pill.
 */
@Composable
fun MagnetSplitWorkspace(
    state: MagnetSplitWorkspaceState,
    modifier: Modifier = Modifier,
    listPane: @Composable () -> Unit,
    detailPane: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val colors = MagnetTheme.colors

    var lastTotalWidthDp by remember { mutableFloatStateOf(0f) }
    var draggingDivider by remember { mutableStateOf(false) }
    var dragPendingCollapse by remember { mutableStateOf(false) }
    var lastDividerCenterX by remember { mutableFloatStateOf(0f) }

    CompositionLocalProvider(LocalMagnetSplitController provides state) {
        Box(modifier = modifier.fillMaxSize()) {
            Layout(
                modifier = Modifier.fillMaxSize(),
                content = {
                    Box(Modifier.fillMaxSize()) { listPane() }
                    MagnetSplitDividerHandle(
                        onDragStart = {
                            draggingDivider = true
                            dragPendingCollapse = false
                            val layout = MagnetSplitPaneMath.computeLayout(
                                totalWidthDp = lastTotalWidthDp,
                                ratio = state.ratio,
                                leftCollapsed = state.leftCollapsed,
                                spec = state.spec,
                            )
                            state.rawDragLeftDp = layout.leftWidthDp
                            state.lastSnappedAnchor = null
                        },
                        onDragDeltaPx = { deltaPx ->
                            if (lastTotalWidthDp <= 0f) return@MagnetSplitDividerHandle
                            val deltaDp = with(density) { deltaPx.toDp().value }
                            val step = MagnetSplitPaneMath.applyDragDelta(
                                currentRatio = state.ratio,
                                rawLeftWidthDp = state.rawDragLeftDp,
                                deltaDp = deltaDp,
                                totalWidthDp = lastTotalWidthDp,
                                spec = state.spec,
                            )
                            state.rawDragLeftDp += deltaDp
                            if (step.collapsed) {
                                dragPendingCollapse = true
                                if (!state.leftCollapsed) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    state.collapseLeftPane()
                                }
                            } else {
                                dragPendingCollapse = false
                                state.updateRatio(step.ratio, persist = false)
                                if (step.snappedAnchor != null && step.snappedAnchor != state.lastSnappedAnchor) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                state.lastSnappedAnchor = step.snappedAnchor
                            }
                        },
                        onDragEnd = {
                            draggingDivider = false
                            dragPendingCollapse = false
                            state.persistCurrentRatio()
                            state.lastSnappedAnchor = null
                        },
                        onDoubleTap = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val start = state.ratio
                            val target = state.spec.defaultRatio
                            scope.launch {
                                val anim = Animatable(start)
                                anim.animateTo(
                                    targetValue = target,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                ) {
                                    state.updateRatio(value, persist = false)
                                }
                                state.resetRatio()
                            }
                        },
                    )
                    Box(Modifier.fillMaxSize()) { detailPane() }
                },
            ) { measurables, constraints ->
                val totalWidthPx = constraints.maxWidth
                val totalHeightPx = constraints.maxHeight
                val totalWidthDp = with(density) { totalWidthPx.toDp().value }
                lastTotalWidthDp = totalWidthDp

                val result = MagnetSplitPaneMath.computeLayout(
                    totalWidthDp = totalWidthDp,
                    ratio = state.ratio,
                    leftCollapsed = state.leftCollapsed,
                    spec = state.spec,
                )

                val listMeasurable = measurables[0]
                val dividerMeasurable = measurables[1]
                val detailMeasurable = measurables[2]

                if (!result.canSplit) {
                    val zero = Constraints.fixed(0, 0)
                    detailMeasurable.measure(zero)
                    dividerMeasurable.measure(zero)
                    val listPlaceable = listMeasurable.measure(Constraints.fixed(totalWidthPx, totalHeightPx))
                    return@Layout layout(totalWidthPx, totalHeightPx) {
                        listPlaceable.placeRelative(0, 0)
                    }
                }

                if (state.leftCollapsed) {
                    val zero = Constraints.fixed(0, 0)
                    listMeasurable.measure(zero)
                    dividerMeasurable.measure(zero)
                    val detailPlaceable = detailMeasurable.measure(Constraints.fixed(totalWidthPx, totalHeightPx))
                    return@Layout layout(totalWidthPx, totalHeightPx) {
                        detailPlaceable.placeRelative(0, 0)
                    }
                }

                val dividerPx = with(density) { result.dividerWidthDp.dp.roundToPx() }
                val hitDividerPx = with(density) { 28.dp.roundToPx() }.coerceAtLeast(dividerPx)
                val leftPx = with(density) { result.leftWidthDp.dp.roundToPx() }
                    .coerceIn(0, (totalWidthPx - dividerPx).coerceAtLeast(0))
                val rightPx = (totalWidthPx - leftPx - dividerPx).coerceAtLeast(0)
                lastDividerCenterX = leftPx + dividerPx / 2f

                val listPlaceable = listMeasurable.measure(Constraints.fixed(leftPx, totalHeightPx))
                val detailPlaceable = detailMeasurable.measure(Constraints.fixed(rightPx, totalHeightPx))
                val dividerPlaceable = dividerMeasurable.measure(Constraints.fixed(hitDividerPx, totalHeightPx))

                layout(totalWidthPx, totalHeightPx) {
                    listPlaceable.placeRelative(0, 0)
                    detailPlaceable.placeRelative(leftPx + dividerPx, 0)
                    val hitOffsetX = leftPx + (dividerPx - hitDividerPx) / 2
                    dividerPlaceable.placeRelative(hitOffsetX, 0, zIndex = 2f)
                }
            }

            // Live split ratio HUD pill while dragging divider
            AnimatedVisibility(
                visible = draggingDivider && !state.leftCollapsed,
                enter = fadeIn() + scaleIn(initialScale = 0.92f),
                exit = fadeOut() + scaleOut(targetScale = 0.92f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        val halfPx = with(density) { 52.dp.roundToPx() }
                        val maxX = with(density) { (lastTotalWidthDp.dp.roundToPx() - halfPx * 2).coerceAtLeast(0) }
                        IntOffset(
                            x = (lastDividerCenterX.roundToInt() - halfPx).coerceIn(12, maxX),
                            y = with(density) { 48.dp.roundToPx() },
                        )
                    },
            ) {
                val leftPct = (state.ratio * 100f).roundToInt().coerceIn(15, 85)
                val rightPct = 100 - leftPct
                MagnetGlassSurface(
                    role = GlassRole.DROPUP,
                    shape = CircleShape,
                ) {
                    Text(
                        text = if (dragPendingCollapse) "已折叠左栏" else "$leftPct% · $rightPct%",
                        color = colors.inkPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            // Edge restore pill when left pane is collapsed
            AnimatedVisibility(
                visible = state.leftCollapsed,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 8.dp),
            ) {
                var swipeAccum by remember { mutableFloatStateOf(0f) }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.bgSurface.copy(alpha = 0.94f))
                        .border(0.5.dp, colors.hairlineStrong, CircleShape)
                        .clickable(role = Role.Button, onClickLabel = "展开左侧列表") {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            state.expandLeftPane()
                        }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragStart = { swipeAccum = 0f },
                                onHorizontalDrag = { _, dragAmount ->
                                    swipeAccum += dragAmount
                                    if (swipeAccum > 28f) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        state.expandLeftPane()
                                    }
                                },
                            )
                        }
                        .padding(horizontal = 9.dp, vertical = 14.dp)
                        .semantics { contentDescription = "展开左侧列表" },
                    contentAlignment = Alignment.Center,
                ) {
                    OpticalChevronRight(
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(width = 7.dp, height = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MagnetSplitDividerHandle(
    onDragStart: () -> Unit,
    onDragDeltaPx: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDoubleTap: () -> Unit,
) {
    val colors = MagnetTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val dragged by interactionSource.collectIsDraggedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    val active = dragged || hovered

    val pillWidth by animateDpAsState(
        targetValue = if (active) 5.dp else 3.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "splitPillWidth",
    )
    val pillHeight by animateDpAsState(
        targetValue = if (active) 54.dp else 34.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "splitPillHeight",
    )
    val pillColor by animateColorAsState(
        targetValue = if (active) colors.inkPrimary else colors.inkMuted.copy(alpha = 0.45f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "splitPillColor",
    )
    val lineColor by animateColorAsState(
        targetValue = if (active) colors.hairlineStrong else colors.hairline,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "splitLineColor",
    )

    val draggableState = rememberDraggableState { delta -> onDragDeltaPx(delta) }
    val context = LocalContext.current
    val resizeIcon = remember(context) {
        PointerIcon(
            android.view.PointerIcon.getSystemIcon(
                context,
                android.view.PointerIcon.TYPE_HORIZONTAL_DOUBLE_ARROW,
            ),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(28.dp)
            .pointerHoverIcon(resizeIcon)
            .hoverable(interactionSource)
            .draggable(
                state = draggableState,
                orientation = Orientation.Horizontal,
                interactionSource = interactionSource,
                onDragStarted = { onDragStart() },
                onDragStopped = { onDragEnd() },
            )
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { onDoubleTap() })
            }
            .semantics { contentDescription = "拖动调整左右分栏宽度，双击恢复默认比例" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .width(0.5.dp)
                .fillMaxHeight()
                .background(lineColor),
        )
        Box(
            Modifier
                .width(pillWidth)
                .height(pillHeight)
                .clip(RoundedCornerShape(999.dp))
                .background(pillColor),
        )
    }
}
