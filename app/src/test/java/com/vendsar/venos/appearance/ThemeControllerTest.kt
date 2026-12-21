package com.vendsar.venos.appearance

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeControllerTest {
    private class FakeSource : ThemeSource {
        val results = ArrayDeque<LauncherPalette?>()
        var fallback: LauncherPalette? = null
        val loads = mutableListOf<Pair<AdaptiveMode, Int?>>()
        var imported = false
        var cleared = 0

        override fun load(mode: AdaptiveMode, custom: Int?): LauncherPalette? {
            loads += mode to custom
            return if (results.isEmpty()) fallback else results.removeFirst()
        }

        override fun hasImport() = imported
        override fun clearImport() { cleared++; imported = false }
    }

    private class FakePreferences(var mode: AdaptiveMode = AdaptiveMode.Intelligent, var custom: Int? = null) : ThemePreferences {
        override fun mode() = mode
        override fun custom() = custom
        override fun saveMode(mode: AdaptiveMode) { this.mode = mode }
        override fun saveCustom(color: Int) { custom = color }
    }

    private val wallpaper = LauncherPalette(Color(0xFF3366CC))
    private val source = FakeSource()
    private val preferences = FakePreferences()

    private fun controller(retryDelays: List<Long> = listOf(0L, 0L, 0L, 0L)) = ThemeController(
        source, preferences, CoroutineScope(Dispatchers.Unconfined), Dispatchers.Unconfined, retryDelays,
    )

    @Test
    fun startReadsTheSavedChoicesAndLoadsTheirPalette() {
        preferences.mode = AdaptiveMode.Atmospheric
        preferences.custom = 0x123456
        source.fallback = wallpaper
        source.imported = true
        val theme = controller()

        theme.start()

        assertEquals(AdaptiveMode.Atmospheric, theme.mode)
        assertEquals(0x123456, theme.custom)
        assertEquals(wallpaper, theme.palette)
        assertTrue(theme.hasReference)
        assertEquals(listOf(AdaptiveMode.Atmospheric to 0x123456), source.loads)
    }

    @Test
    fun retriesUntilTheWallpaperColoursArriveThenStops() {
        source.results += listOf(null, null, wallpaper)
        val theme = controller()

        theme.refresh()

        assertEquals(wallpaper, theme.palette)
        assertEquals(3, source.loads.size)
    }

    @Test
    fun fallsBackToTheDefaultPaletteWhenColoursNeverArrive() {
        source.results += wallpaper
        val theme = controller()
        theme.refresh()
        source.imported = true

        theme.refresh()

        assertEquals(LauncherPalette.Default, theme.palette)
        assertFalse(theme.hasReference)
        assertEquals(1 + ThemeController.DefaultRetryDelays.size, source.loads.size)
    }

    @Test
    fun choosingACustomColourSavesItAndSwitchesToCustom() {
        source.fallback = wallpaper
        val theme = controller()

        theme.selectCustom(0xFF8800)

        assertEquals(AdaptiveMode.Custom, theme.mode)
        assertEquals(AdaptiveMode.Custom, preferences.mode)
        assertEquals(0xFF8800, preferences.custom)
        assertEquals(AdaptiveMode.Custom to 0xFF8800, source.loads.last())
    }

    @Test
    fun anUnusableReferencePhotoKeepsThePaletteAndReportsIt() {
        val theme = controller()
        var reported = 0

        theme.importReference({ false }) { reported++ }

        assertEquals(1, reported)
        assertTrue(source.loads.isEmpty())
    }

    @Test
    fun aUsableReferencePhotoReloadsThePalette() {
        source.fallback = wallpaper
        val theme = controller()

        theme.importReference({ source.imported = true; true }) { error("photo should be usable") }

        assertEquals(wallpaper, theme.palette)
        assertTrue(theme.hasReference)
    }

    @Test
    fun clearingTheReferenceRemovesItAndReloads() {
        source.imported = true
        source.fallback = wallpaper
        val theme = controller()

        theme.clearReference()

        assertEquals(1, source.cleared)
        assertFalse(theme.hasReference)
        assertEquals(1, source.loads.size)
    }

    @Test
    fun stoppingCancelsAPendingRetry() {
        val theme = controller(retryDelays = listOf(0L, 100L))
        theme.refresh()
        theme.stop()
        source.fallback = wallpaper

        Thread.sleep(300)

        assertEquals(LauncherPalette.Default, theme.palette)
        assertEquals(1, source.loads.size)
    }
}
