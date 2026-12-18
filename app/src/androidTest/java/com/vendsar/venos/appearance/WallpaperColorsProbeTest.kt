package com.vendsar.venos.appearance

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class WallpaperColorsProbeTest {
    @Test
    fun readsQuantizedColorPopulationsFromAndroid() {
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val colors = try {
            val pixels = IntArray(64 * 64) { if (it < 1024) Color.GREEN else Color.BLUE }
            bitmap.setPixels(pixels, 0, 64, 0, 0, 64, 64)
            WallpaperColors.fromBitmap(bitmap)
        } finally {
            bitmap.recycle()
        }
        val populations = wallpaperColorPopulations(colors, colors.swatches())
        assertTrue(populations.values.count { it > 0 } >= 2)
        assertTrue(populations.values.sum() > 0)
    }

    @Test
    fun rayquazaFromGalleryUsesDarkGreenPanelAndGoldAccent() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        assumeTrue(InstrumentationRegistry.getArguments().getString("rayquazaWallpaper") == "true")
        val context = instrumentation.targetContext
        val colors = requireNotNull(WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM))
        val populations = wallpaperColorPopulations(colors, colors.swatches())
        val palette = requireNotNull(AdaptiveColorEngine.fromPopulations(populations, false))
        assertTrue(Color.green(palette.surface) > Color.red(palette.surface))
        assertTrue(Color.green(palette.surface) > Color.blue(palette.surface))
        assertTrue(Color.red(palette.accent) > Color.green(palette.accent))
        assertTrue(Color.green(palette.accent) > Color.blue(palette.accent))

        val source = WallpaperThemeSource(context)
        assumeTrue(!source.hasImport())
        assertEquals(LauncherPalette.adaptive(palette), source.load(AdaptiveMode.Intelligent, null))
        instrumentation.sendStatus(0, Bundle().apply {
            putString("wallpaper", "bins=${populations.size} panel=#${(palette.surface and 0xFFFFFF).toString(16)} " +
                "accent=#${(palette.accent and 0xFFFFFF).toString(16)}")
        })
    }

    private fun WallpaperColors.swatches() = listOfNotNull(primaryColor, secondaryColor, tertiaryColor).map { it.toArgb() }
}
