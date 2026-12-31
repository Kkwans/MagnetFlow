package com.magnetflow.app.navigation

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magnetflow.core.designsystem.glass.GlassRole
import com.magnetflow.core.designsystem.glass.MagnetGlassSurface
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.model.NavBarStyle
import dev.chrisbanes.haze.HazeState

enum class MagnetTopTab(
    val label: String,
    val icon: ImageVector,
) {
    HOME("发现", Icons.Rounded.Explore),
    LIBRARY("片库", Icons.Rounded.Bookmark),
    SOURCES("搜索源", Icons.Rounded.Layers),
    SETTINGS("设置", Icons.Rounded.Tune),
}

@Composable
fun MagnetBottomNavBar(
    activeTab: MagnetTopTab,
    onTabSelected: (MagnetTopTab) -> Unit,
    hazeState: HazeState?,
    navBarStyle: NavBarStyle = NavBarStyle.FLOATING_PILL,
    modifier: Modifier = Modifier,
) {
    val colors = MagnetTheme.colors
    val labelShadow = if (colors.isDark) {
        Shadow(color = Color.Black.copy(alpha = 0.68f), offset = Offset(0f, 1.5f), blurRadius = 4f)
    } else {
        Shadow(color = Color.White.copy(alpha = 0.72f), offset = Offset(0f, 1f), blurRadius = 3f)
    }

    if (navBarStyle == NavBarStyle.FLOATING_PILL) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 14.dp),
        ) {
            MagnetGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .shadow(
                        elevation = 16.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.56f else 0.14f),
                        spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.64f else 0.18f),
                    ),
                shape = CircleShape,
                role = GlassRole.BAR,
                hazeState = hazeState,
                showBorder = true,
            ) {
                // Top specular highlight line (luminous liquid glass rim)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (colors.isDark) 0.22f else 0.72f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                ) {
                    val tabCount = MagnetTopTab.entries.size
                    val activeIndex = MagnetTopTab.entries.indexOf(activeTab).coerceAtLeast(0)
                    val tabWidth = maxWidth / tabCount
                    val pillOffset by animateDpAsState(
                        targetValue = tabWidth * activeIndex,
                        animationSpec = spring(
                            dampingRatio = 0.82f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        label = "nav_pill_offset",
                    )

                    // Sliding indicator capsule
                    Box(
                        modifier = Modifier
                            .offset(x = pillOffset)
                            .width(tabWidth)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(
                                if (colors.isDark) {
                                    Color.White.copy(alpha = 0.14f)
                                } else {
                                    colors.inkPrimary.copy(alpha = 0.11f)
                                },
                            ),
                    )

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MagnetTopTab.entries.forEach { tab ->
                            val active = tab == activeTab
                            // High-contrast 74% ink for unselected items so text stays sharp over bright covers
                            val tint = if (active) colors.inkPrimary else colors.inkPrimary.copy(alpha = 0.74f)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = { onTabSelected(tab) },
                                    ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = tint,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = tab.label,
                                    color = tint,
                                    style = TextStyle(
                                        fontSize = 10.5.sp,
                                        lineHeight = 12.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        shadow = labelShadow,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    ),
                                    modifier = Modifier.padding(top = 3.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        MagnetGlassSurface(
            modifier = modifier.fillMaxWidth(),
            role = GlassRole.BAR,
            hazeState = hazeState,
            showBorder = false,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(colors.hairlineStrong),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MagnetTopTab.entries.forEach { tab ->
                        val active = tab == activeTab
                        val tint = if (active) colors.inkPrimary else colors.inkPrimary.copy(alpha = 0.74f)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onTabSelected(tab) },
                                )
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = tint,
                                modifier = Modifier.size(21.dp),
                            )
                            Text(
                                text = tab.label,
                                color = tint,
                                style = TextStyle(
                                    fontSize = 11.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}
