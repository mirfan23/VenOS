package com.vendsar.venos.appearance

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherPaletteTest {
    @Test
    fun darkSurfacesFollowWallpaperHue() {
        val warm = LauncherPalette(Color(0xFFFF5020))
        val cool = LauncherPalette(Color(0xFF3040FF))

        for (surface in listOf(warm.panel, warm.glass, warm.scrim)) {
            assertTrue(surface.red > surface.blue)
        }
        for (surface in listOf(cool.panel, cool.glass, cool.scrim)) {
            assertTrue(surface.blue > surface.red)
        }
    }

    @Test
    fun monochromeWallpaperKeepsPaletteNeutral() {
        val palette = LauncherPalette(Color.Gray)

        assertEquals(palette.panel.red, palette.panel.green, .001f)
        assertEquals(palette.panel.green, palette.panel.blue, .001f)
    }

    @Test
    fun accentTextHasContrastAgainstOpaqueGlassAndPanel() {
        for (seed in listOf(Color.Red, Color.Green, Color.Blue, Color.Gray, Color.Black, Color.White)) {
            val palette = LauncherPalette(seed)
            for (surface in listOf(palette.panel, palette.glass.copy(alpha = 1f))) {
                val contrast = (palette.accent.luminance() + .05f) / (surface.luminance() + .05f)
                assertTrue("Contrast for seed $seed was $contrast", contrast >= 4.5f)
            }
        }
    }
}
