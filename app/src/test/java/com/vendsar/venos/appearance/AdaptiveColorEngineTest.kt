package com.vendsar.venos.appearance

import java.io.DataInputStream
import java.io.File
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class AdaptiveColorEngineTest {
    @Test
    fun centralMidtoneCanBeatLargeBrightBackgroundAndKeepIndependentAccent() {
        val colors = requireNotNull(AdaptiveColorEngine.fromPixels(scene(), 90, 90))
        assertTrue(green(colors.surface) > red(colors.surface))
        assertTrue(green(colors.primary) > red(colors.primary))
        assertTrue(red(colors.accent) > blue(colors.accent))
        assertTrue(red(colors.atmosphere) > green(colors.atmosphere))
        val atmospheric = requireNotNull(AdaptiveColorEngine.fromPixels(scene(), 90, 90, atmospheric = true))
        assertTrue(red(atmospheric.surface) > green(atmospheric.surface))
        assertEquals(colors.primary, atmospheric.primary)
    }

    @Test
    fun neutralTintStaysGrayAndTinySpeckDoesNotTakeOver() {
        val pixels = IntArray(64 * 64) { 0xFFBEBABB.toInt() }
        pixels[2000] = 0xFFFF0000.toInt()
        val palette = requireNotNull(AdaptiveColorEngine.fromPixels(pixels, 64, 64))
        for (color in listOf(palette.base, palette.surface, palette.primary, palette.accent)) {
            assertEquals(red(color), green(color))
            assertEquals(green(color), blue(color))
        }
        assertNull(AdaptiveColorEngine.fromPixels(IntArray(16), 4, 4))
        assertNull(AdaptiveColorEngine.fromSystem(emptyList(), false))
    }

    @Test
    fun reportedSystemSwatchesKeepTwoMeaningfulColorsAndSubtleSurface() {
        val colors = requireNotNull(AdaptiveColorEngine.fromSystem(
            listOf(0xFFBEBABB.toInt(), 0xFF526C39.toInt(), 0xFFC47243.toInt()), false,
        ))
        assertTrue(green(colors.primary) > red(colors.primary))
        assertTrue(red(colors.accent) > green(colors.accent))
        assertTrue(green(colors.surface) - red(colors.surface) in 1..15)
    }

    @Test
    fun automaticSwatchesPreferRepresentativeMidtoneOverBrightSky() {
        val swatches = listOf(0xFFE3CA9D.toInt(), 0xFF267558.toInt(), 0xFF303B55.toInt())
        val palette = requireNotNull(AdaptiveColorEngine.fromSystem(swatches, false))
        val atmospheric = requireNotNull(AdaptiveColorEngine.fromSystem(swatches, true))
        assertTrue(green(palette.surface) > red(palette.surface))
        assertTrue(red(palette.accent) > blue(palette.accent))
        assertTrue(red(atmospheric.surface) > blue(atmospheric.surface))
    }

    @Test
    fun automaticSwatchesPreferSupportedGreenOverDeepMutedWarmShadow() {
        val palette = requireNotNull(AdaptiveColorEngine.fromSystem(
            listOf(0xFF352126.toInt(), 0xFF72814C.toInt()), false,
        ))
        assertTrue(green(palette.surface) > red(palette.surface))
    }

    @Test
    fun opaqueRolesMeetContrastForSaturatedAndNeutralCustomSeeds() {
        for (r in 0..255 step 51) for (g in 0..255 step 51) for (b in 0..255 step 51) {
            val palette = AdaptiveColorEngine.fromCustom(0xFF000000.toInt() or (r shl 16) or (g shl 8) or b)
            for (surface in listOf(palette.base, palette.surface, palette.glass)) {
                for (ink in listOf(palette.primary, palette.accent, -1)) {
                    assertTrue(AdaptiveColorEngine.contrast(ink, surface) >= 4.5)
                }
            }
        }
    }

    @Test
    fun originalLandscapeAndCityPhotos() {
        val directory = System.getenv("VENOS_WALLPAPER_FIXTURES")
        assumeTrue("Set VENOS_WALLPAPER_FIXTURES to the directory containing the two sampled source photos", directory != null)
        val landscape = photo(File(directory, "83898.argb"))
        val city = photo(File(directory, "91873.argb"))
        println("Landscape: ${landscape.hex()}")
        println("City: ${city.hex()}")
        assertTrue("Landscape surface should lean green", green(landscape.surface) > red(landscape.surface))
        assertTrue("City surface should lean blue", blue(city.surface) > red(city.surface))
        assertTrue("City accent should lean warm", red(city.accent) > blue(city.accent))
        val citySurface = listOf(red(city.surface), green(city.surface), blue(city.surface))
        assertTrue("City surface should stay muted", citySurface.max() - citySurface.min() <= 19)
    }

    private fun photo(file: File): AdaptiveColors = DataInputStream(file.inputStream().buffered()).use { input ->
        val width = input.readInt()
        val height = input.readInt()
        val pixels = IntArray(width * height) { input.readInt() }
        requireNotNull(AdaptiveColorEngine.fromPixels(pixels, width, height))
    }

    private fun AdaptiveColors.hex() = listOf(base, surface, glass, primary, accent, atmosphere)
        .joinToString(" ") { "#%06X".format(it and 0xFFFFFF) }

    private fun scene() = IntArray(90 * 90) { index ->
        val x = index % 90
        val y = index / 90
        if (x in 24..64 && y in 27..72) 0xFF267558.toInt() else 0xFFEBAE53.toInt()
    }

    private fun red(color: Int) = color ushr 16 and 255
    private fun green(color: Int) = color ushr 8 and 255
    private fun blue(color: Int) = color and 255
}
