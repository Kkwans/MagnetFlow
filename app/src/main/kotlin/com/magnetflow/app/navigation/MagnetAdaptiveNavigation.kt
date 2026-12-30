package com.magnetflow.app.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MenuOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.model.ThemeMode

/**
 * 80dp compact side navigation rail for MEDIUM (600..839dp) and collapsed EXPANDED/LARGE windows.
 */
@Composable
fun MagnetNavigationRail(
    activeTab: MagnetTopTab,
    canToggleExpand: Boolean,
    onToggleExpand: () -> Unit,
    onTabSelected: (MagnetTopTab) -> Unit,
    onOpenSearch: () -> Unit,
    currentThemeMode: ThemeMode,
    onCycleTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MagnetTheme.colors
    Row(modifier = modifier.fillMaxHeight().background(colors.bgCanvas)) {
        Column(
            modifier = Modifier
                .width(80.dp)
                .fillMaxHeight()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (canToggleExpand) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onToggleExpand),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = "展开侧边栏",
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.bgRecessed)
                    .clickable(role = Role.Button, onClick = onOpenSearch),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "搜索",
                    tint = colors.inkPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .selectableGroup(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MagnetTopTab.entries.forEach { tab ->
                    RailNavPill(
                        tab = tab,
                        selected = tab == activeTab,
                        onClick = { onTabSelected(tab) },
                    )
                }
            }

            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(0.5.dp)
                    .background(colors.hairline),
            )
            Spacer(modifier = Modifier.height(8.dp))

            val themeIcon = when (currentThemeMode) {
                ThemeMode.FOLLOW_SYSTEM -> Icons.Rounded.Contrast
                ThemeMode.LIGHT -> Icons.Rounded.LightMode
                ThemeMode.DARK -> Icons.Rounded.DarkMode
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onCycleTheme),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = themeIcon,
                    contentDescription = "切换深浅模式",
                    tint = colors.inkSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .width(0.5.dp)
                .fillMaxHeight()
                .background(colors.hairline),
        )
    }
}

@Composable
private fun RailNavPill(
    tab: MagnetTopTab,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 600f),
        label = "rail_pill_scale",
    )
    val tint = if (selected) colors.inkPrimary else colors.inkMuted
    Column(
        modifier = Modifier
            .size(width = 58.dp, height = 52.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) colors.accentSoft else Color.Transparent)
            .then(
                if (selected) Modifier.border(0.5.dp, colors.hairlineStrong, RoundedCornerShape(14.dp))
                else Modifier,
            )
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics { contentDescription = "${tab.label}导航" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(21.dp),
        )
        Text(
            text = tab.label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 232dp persistent collapsible sidebar for EXPANDED/LARGE tablet and desktop windows.
 */
@Composable
fun MagnetExpandedSidebar(
    activeTab: MagnetTopTab,
    onCollapse: () -> Unit,
    onTabSelected: (MagnetTopTab) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenDownloads: () -> Unit,
    currentThemeMode: ThemeMode,
    onSelectThemeMode: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MagnetTheme.colors
    Row(modifier = modifier.fillMaxHeight().background(colors.bgCanvas)) {
        Column(
            modifier = Modifier
                .width(232.dp)
                .fillMaxHeight()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 2.dp, top = 2.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "MagnetFlow",
                    color = colors.inkPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onCollapse),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MenuOpen,
                        contentDescription = "收起侧边栏",
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(colors.bgRecessed)
                    .clickable(role = Role.Button, onClick = onOpenSearch)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Search, null, tint = colors.inkMuted, modifier = Modifier.size(16.dp))
                Text("搜索磁力资源", color = colors.inkMuted, fontSize = 12.5.sp, maxLines = 1)
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                MagnetTopTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    val tint = if (selected) colors.inkPrimary else colors.inkSecondary
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) colors.accentSoft else Color.Transparent)
                            .then(
                                if (selected) Modifier.border(0.5.dp, colors.hairlineStrong, RoundedCornerShape(12.dp))
                                else Modifier,
                            )
                            .clickable(role = Role.Tab) { onTabSelected(tab) }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(tab.icon, null, tint = tint, modifier = Modifier.size(20.dp))
                        Text(
                            text = tab.label,
                            color = tint,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp, horizontal = 4.dp)
                        .height(0.5.dp)
                        .background(colors.hairline),
                )

                Text(
                    text = "快捷入口",
                    color = colors.inkMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button, onClick = onOpenDownloads)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.Download, null, tint = colors.inkSecondary, modifier = Modifier.size(18.dp))
                    Text("下载管理", color = colors.inkSecondary, fontSize = 13.sp)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(colors.hairline),
            )
            Spacer(modifier = Modifier.height(10.dp))

            // 3-Segment Theme Switcher (mirrors FilewayExpandedRail)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.bgRecessed)
                    .padding(3.dp)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                listOf(
                    ThemeMode.FOLLOW_SYSTEM to "系统",
                    ThemeMode.LIGHT to "浅色",
                    ThemeMode.DARK to "深色",
                ).forEach { (mode, label) ->
                    val chosen = currentThemeMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (chosen) colors.bgSurface else Color.Transparent)
                            .then(
                                if (chosen) Modifier.border(0.5.dp, colors.hairlineStrong, RoundedCornerShape(9.dp))
                                else Modifier,
                            )
                            .selectable(
                                selected = chosen,
                                role = Role.RadioButton,
                                onClick = { onSelectThemeMode(mode) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (chosen) colors.inkPrimary else colors.inkMuted,
                            fontSize = 11.5.sp,
                            fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .width(0.5.dp)
                .fillMaxHeight()
                .background(colors.hairline),
        )
    }
}

/** Hardware keyboard shortcuts for tablet + keyboard workflows. */
fun Modifier.magnetHardwareShortcuts(
    onSearch: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    val ctrlOrMeta = event.isCtrlPressed || event.isMetaPressed
    when {
        ctrlOrMeta && event.key == Key.F && onSearch != null -> {
            onSearch(); true
        }
        event.key == Key.Escape && onBack != null -> {
            onBack(); true
        }
        else -> false
    }
}
