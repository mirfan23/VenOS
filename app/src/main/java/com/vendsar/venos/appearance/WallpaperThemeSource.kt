package com.vendsar.venos.appearance

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.os.Parcel
import android.content.Context
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.net.Uri
import android.util.LruCache
import androidx.core.content.edit
import java.io.IOException
import kotlin.math.roundToInt

internal class WallpaperThemeSource(context: Context) : ThemeSource {
    private val context = context.applicationContext
    private val manager = WallpaperManager.getInstance(this.context)
    private val imports = this.context.getSharedPreferences("wallpaper_theme_source", Context.MODE_PRIVATE)

    private data class CacheKey(val id: Int, val colors: WallpaperColors, val mode: AdaptiveMode)

    override fun load(mode: AdaptiveMode, custom: Int?): LauncherPalette? {
        if (mode == AdaptiveMode.Custom && custom != null) {
            return LauncherPalette.adaptive(AdaptiveColorEngine.fromCustom(custom))
        }

        val id = wallpaperId()
        if (mode != AdaptiveMode.Dominant && id > 0) {
            imported(id, mode)?.let { return LauncherPalette.adaptive(it) }
        }
        val colors = try {
            manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        } catch (_: SecurityException) {
            null
        }
        // HyperOS can publish the new wallpaper ID before computing the new colors.
        if (colors == null || id != wallpaperId()) return null
        if (mode == AdaptiveMode.Dominant) return LauncherPalette.from(colors)
        val atmospheric = mode == AdaptiveMode.Atmospheric

        val seeds = listOfNotNull(colors.primaryColor, colors.secondaryColor, colors.tertiaryColor)
            .map { it.toArgb() }
        val key = CacheKey(id, colors, mode)
        if (id > 0) cache.get(key)?.let { return it }

        val populations = wallpaperColorPopulations(colors, seeds)
        val adaptive = AdaptiveColorEngine.fromPopulations(populations, atmospheric)
            ?: AdaptiveColorEngine.fromSystem(seeds, atmospheric)
        val palette = adaptive?.let(LauncherPalette::adaptive) ?: LauncherPalette.Default
        if (id > 0 && id == wallpaperId()) cache.put(key, palette)
        return palette
    }

    data class Reference(val id: Int, val intelligent: AdaptiveColors, val atmospheric: AdaptiveColors)

    fun analyzeReference(uri: Uri, aspect: Double): Reference? {
        val id = wallpaperId()
        if (id <= 0) return null
        val image = readImage(aspect, ImageDecoder.createSource(context.contentResolver, uri)) ?: return null
        val intelligent = image.extract(false) ?: return null
        val atmosphere = image.extract(true) ?: return null
        return if (id == wallpaperId()) Reference(id, intelligent, atmosphere) else null
    }

    fun saveReference(reference: Reference) {
        imports.edit {
            clear()
            putString(importKey(reference.id, AdaptiveMode.Intelligent), reference.intelligent.serialize())
            putString(importKey(reference.id, AdaptiveMode.Atmospheric), reference.atmospheric.serialize())
        }
    }

    override fun clearImport() {
        imports.edit { clear() }
    }

    override fun hasImport(): Boolean = imported(wallpaperId(), AdaptiveMode.Intelligent) != null

    private fun wallpaperId() = manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)

    private fun imported(id: Int, mode: AdaptiveMode): AdaptiveColors? {
        val fields = imports.getString(importKey(id, mode), null)?.split(',') ?: return null
        val values = fields.mapNotNull(String::toIntOrNull)
        if (fields.size != 6 || values.size != 6) return null
        return AdaptiveColors(values[0], values[1], values[2], values[3], values[4], values[5])
    }

    private fun importKey(id: Int, mode: AdaptiveMode) = "v1:$id:${mode.name}"

    private fun AdaptiveColors.serialize() = listOf(base, surface, glass, primary, accent, atmosphere).joinToString(",")

    private data class Sample(val pixels: IntArray, val width: Int, val height: Int) {
        fun extract(atmospheric: Boolean) = AdaptiveColorEngine.fromPixels(pixels, width, height, atmospheric)
    }

    private fun readImage(aspect: Double, source: ImageDecoder.Source): Sample? {
        val bitmap = try {
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
                val scale = minOf(1.0, 192.0 / maxOf(info.size.width, info.size.height))
                val width = (info.size.width * scale).roundToInt().coerceAtLeast(1)
                val height = (info.size.height * scale).roundToInt().coerceAtLeast(1)
                decoder.setTargetSize(width, height)
                decoder.crop = centerCrop(width, height, aspect)
            }
        } catch (_: IOException) {
            return null
        } catch (_: SecurityException) {
            return null
        } catch (_: IllegalArgumentException) {
            return null
        }
        return try {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            Sample(pixels, bitmap.width, bitmap.height)
        } finally {
            bitmap.recycle()
        }
    }

    private fun centerCrop(width: Int, height: Int, aspect: Double): Rect {
        val cropWidth = (height * aspect).roundToInt().coerceIn(1, width)
        val cropHeight = (width / aspect).roundToInt().coerceIn(1, height)
        val left = (width - cropWidth) / 2
        val top = (height - cropHeight) / 2
        return Rect(left, top, left + cropWidth, top + cropHeight)
    }

    companion object {
        private val cache = LruCache<CacheKey, LauncherPalette>(24)
    }
}

// AOSP serializes the histogram with the public WallpaperColors Parcelable. OEMs may
// change the representation, so validate the public prefix and the entire parcel shape.
internal fun wallpaperColorPopulations(colors: WallpaperColors, main: List<Int>): Map<Int, Int> {
    val parcel = Parcel.obtain()
    try {
        colors.writeToParcel(parcel, 0)
        parcel.setDataPosition(0)
        if (parcel.dataAvail() < 12) return emptyMap()
        val mainCount = parcel.readInt()
        if (mainCount !in main.size..256 || main.isEmpty() || parcel.dataAvail() < mainCount * 4 + 8) return emptyMap()
        for (index in 0 until mainCount) {
            val value = parcel.readInt()
            if (index < main.size && main[index] != value) return emptyMap()
        }
        val count = parcel.readInt()
        if (count !in 1..256 || parcel.dataAvail() != count * 8 + 4) return emptyMap()
        val populations = mutableMapOf<Int, Int>()
        repeat(count) {
            val color = parcel.readInt()
            val population = parcel.readInt()
            if (population !in 0..100_000 || populations.put(color, population) != null) return emptyMap()
        }
        return populations
    } catch (_: RuntimeException) {
        return emptyMap()
    } finally {
        parcel.recycle()
    }
}
