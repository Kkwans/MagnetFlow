package com.magnetflow.core.designsystem.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.magnetflow.core.designsystem.component.MagnetSatinSwitch
import com.magnetflow.core.designsystem.component.OpticalChevronRight
import com.magnetflow.core.designsystem.glass.GlassRole
import com.magnetflow.core.designsystem.glass.MagnetGlassSurface
import com.magnetflow.core.designsystem.theme.MagnetFlowTheme
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import com.magnetflow.core.model.GlassStyle
import com.magnetflow.core.model.ThemeMode

@Composable
private fun DesignSystemSpecimen(
    title: String,
) {
    val colors = MagnetTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.bgCanvas)
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = title,
                color = colors.inkPrimary,
                style = MagnetTheme.colors.let { androidx.compose.material3.MaterialTheme.typography.titleMedium },
            )
            MagnetGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                role = GlassRole.BAR,
                shape = RoundedCornerShape(16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(text = "液态毛玻璃", color = colors.inkPrimary)
                        Text(
                            text = "11.8 MB/s · 2.4 GB",
                            color = colors.inkSecondary,
                            style = androidx.compose.material3.MaterialTheme.typography.bodySmall.tnum(),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MagnetSatinSwitch(checked = true, onCheckedChange = {})
                        OpticalChevronRight()
                    }
                }
            }
        }
    }
}

@Preview(name = "Darkroom - Dark - Liquid", showBackground = true)
@Composable
private fun PreviewDarkroomDarkLiquid() {
    MagnetFlowTheme(themeMode = ThemeMode.DARK, skinId = "darkroom", glassStyle = GlassStyle.LIQUID) {
        DesignSystemSpecimen("暗室胶片 · 深色 · 液态")
    }
}

@Preview(name = "Darkroom - Light - Soft", showBackground = true)
@Composable
private fun PreviewDarkroomLightSoft() {
    MagnetFlowTheme(themeMode = ThemeMode.LIGHT, skinId = "darkroom", glassStyle = GlassStyle.SOFT) {
        DesignSystemSpecimen("暗室胶片 · 浅色 · 雾面")
    }
}

@Preview(name = "OLED - Dark - Solid", showBackground = true)
@Composable
private fun PreviewOledDarkSolid() {
    MagnetFlowTheme(themeMode = ThemeMode.DARK, skinId = "oled", glassStyle = GlassStyle.SOLID) {
        DesignSystemSpecimen("纯粹墨黑 · 深色 · 纯色")
    }
}

@Preview(name = "Editorial - Light - Liquid", showBackground = true)
@Composable
private fun PreviewEditorialLightLiquid() {
    MagnetFlowTheme(themeMode = ThemeMode.LIGHT, skinId = "editorial", glassStyle = GlassStyle.LIQUID) {
        DesignSystemSpecimen("暖纸书墨 · 浅色 · 液态")
    }
}

@Preview(name = "Sage - Dark - Liquid", showBackground = true)
@Composable
private fun PreviewSageDarkLiquid() {
    MagnetFlowTheme(themeMode = ThemeMode.DARK, skinId = "sage", glassStyle = GlassStyle.LIQUID) {
        DesignSystemSpecimen("莫奈灰绿 · 深色 · 液态")
    }
}
