package com.magnetflow.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.magnetflow.core.designsystem.glass.GlassRole
import com.magnetflow.core.designsystem.glass.MagnetGlassConfig
import com.magnetflow.core.designsystem.skins.DarkroomSkin
import com.magnetflow.core.designsystem.skins.SkinRegistry
import com.magnetflow.core.designsystem.theme.AppSkin
import com.magnetflow.core.designsystem.theme.MagnetColorTokens
import com.magnetflow.core.designsystem.theme.MagnetMotion
import com.magnetflow.core.model.GlassStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SkinRegistryAndTokensTest {

    @Test
    fun builtInFourSkinsAreRegisteredAndDistinct() {
        val ids = SkinRegistry.all().map { it.id }
        assertTrue(ids.containsAll(listOf("darkroom", "oled", "editorial", "sage")))
        for (skin in SkinRegistry.all()) {
            assertNotEquals(skin.dark.bgCanvas, skin.light.bgCanvas)
            assertTrue(skin.dark.isDark)
            assertFalse(skin.light.isDark)
            // Guard against harsh pure neon green switches
            assertNotEquals(Color(0xFF00FF00), skin.dark.switchOnTrack)
            assertNotEquals(Color(0xFF34C759), skin.dark.switchOnTrack)
        }
    }

    @Test
    fun unknownSkinFallsBackToDarkroom() {
        assertEquals(DarkroomSkin, SkinRegistry.get("non_existent_skin"))
    }

    @Test
    fun customSkinCanBeRegistered() {
        val customId = "test_custom_skin"
        val custom = object : AppSkin {
            override val id: String = customId
            override val displayName: String = "测试皮肤"
            override val swatchColor: Color = Color(0xFF445566)
            override val dark: MagnetColorTokens = DarkroomSkin.dark
            override val light: MagnetColorTokens = DarkroomSkin.light
        }
        SkinRegistry.register(custom)
        assertEquals(custom, SkinRegistry.get(customId))
    }

    @Test
    fun glassStyleSpecsMatchV20LiquidThresholds() {
        val liquidDark = MagnetGlassConfig.specFor(GlassStyle.LIQUID, DarkroomSkin.dark, GlassRole.BAR, apiLevel = 34)
        assertTrue(liquidDark.blurEnabled)
        assertEquals(28.dp, liquidDark.blurRadius)
        assertEquals(0.035f, liquidDark.noiseFactor)
        assertEquals(0.48f, liquidDark.tintColor.alpha, 0.005f)

        val liquidLight = MagnetGlassConfig.specFor(GlassStyle.LIQUID, DarkroomSkin.light, GlassRole.BAR, apiLevel = 34)
        assertEquals(0.56f, liquidLight.tintColor.alpha, 0.005f)

        val playerDockLight = MagnetGlassConfig.specFor(GlassStyle.LIQUID, DarkroomSkin.light, GlassRole.PLAYER_DOCK, apiLevel = 34)
        assertTrue(playerDockLight.blurEnabled)
        assertEquals(0.50f, playerDockLight.tintColor.alpha, 0.005f)

        val soft = MagnetGlassConfig.specFor(GlassStyle.SOFT, DarkroomSkin.dark, GlassRole.BAR, apiLevel = 34)
        assertTrue(soft.blurEnabled)
        assertEquals(14.dp, soft.blurRadius)
        assertEquals(0f, soft.noiseFactor)
        assertEquals(0.68f, soft.tintColor.alpha, 0.005f)

        val custom = MagnetGlassConfig.specFor(GlassStyle.LIQUID, DarkroomSkin.dark, GlassRole.BAR, customOpacity = 35, customBlur = 18, apiLevel = 34)
        assertEquals(0.35f, custom.tintColor.alpha, 0.005f)
        assertEquals(18.dp, custom.blurRadius)

        val solid = MagnetGlassConfig.specFor(GlassStyle.SOLID, DarkroomSkin.dark, GlassRole.BAR, apiLevel = 34)
        assertFalse(solid.blurEnabled)
        assertEquals(0.dp, solid.blurRadius)
    }

    @Test
    fun reducedMotionRespectsPrefAndSystem() {
        assertFalse(MagnetMotion.effectiveReducedMotion(prefReduced = false, systemDisabled = false))
        assertTrue(MagnetMotion.effectiveReducedMotion(prefReduced = true, systemDisabled = false))
        assertTrue(MagnetMotion.effectiveReducedMotion(prefReduced = false, systemDisabled = true))
    }
}
