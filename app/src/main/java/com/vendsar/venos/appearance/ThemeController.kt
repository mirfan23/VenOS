package com.vendsar.venos.appearance

import android.content.SharedPreferences
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where palettes come from. [WallpaperThemeSource] reads the wallpaper and the saved reference photo. */
internal interface ThemeSource {
    /** The palette for [mode], or null while the wallpaper colours are not available yet. */
    fun load(mode: AdaptiveMode, custom: Int?): LauncherPalette?
    fun hasImport(): Boolean
    fun clearImport()
}

/** The Adaptive Theme choices the user made. */
internal interface ThemePreferences {
    fun mode(): AdaptiveMode
    fun custom(): Int?
    fun saveMode(mode: AdaptiveMode)
    fun saveCustom(color: Int)
    fun glassStyle(): GlassStyle = GlassStyle.Default
    fun saveGlassStyle(style: GlassStyle) {}
}

/**
 * The launcher palette and the Adaptive Theme choices behind it. Loading runs off the main thread and retries
 * a few times, because Android reports wallpaper colours late after the wallpaper changes.
 */
@Stable
internal class ThemeController(
    private val source: ThemeSource,
    private val preferences: ThemePreferences,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val retryDelays: List<Long> = DefaultRetryDelays,
) {
    var palette by mutableStateOf(LauncherPalette.Default)
        private set
    var mode by mutableStateOf(AdaptiveMode.Intelligent)
        private set
    var custom by mutableStateOf<Int?>(null)
        private set
    /** How panels look; applied over [palette] with [styled]. */
    var glassStyle by mutableStateOf(GlassStyle.Default)
        private set
    /** Whether a reference photo is saved for the current wallpaper. */
    var hasReference by mutableStateOf(false)
        private set

    private var refreshJob: Job? = null
    private var importJob: Job? = null

    /** Reads the saved choices and loads the palette. Call when the launcher becomes visible. */
    fun start() {
        custom = preferences.custom()
        mode = preferences.mode()
        glassStyle = preferences.glassStyle()
        refresh()
    }

    fun stop() {
        refreshJob?.cancel()
    }

    /** Loads the palette again, replacing a load still in progress. */
    fun refresh() {
        refreshJob?.cancel()
        val mode = mode
        val custom = custom
        refreshJob = scope.launch {
            for (wait in retryDelays) {
                delay(wait)
                val (next, reference) = withContext(io) { source.load(mode, custom) to source.hasImport() }
                if (next != null) {
                    palette = next
                    hasReference = reference
                    return@launch
                }
            }
            palette = LauncherPalette.Default
            hasReference = false
        }
    }

    fun selectMode(mode: AdaptiveMode) {
        this.mode = mode
        preferences.saveMode(mode)
        refresh()
    }

    fun selectGlassStyle(style: GlassStyle) {
        glassStyle = style
        preferences.saveGlassStyle(style)
    }

    fun selectCustom(color: Int) {
        custom = color
        preferences.saveCustom(color)
        selectMode(AdaptiveMode.Custom)
    }

    /**
     * Runs [import] off the main thread; it analyses and saves a reference photo and returns false when the
     * photo cannot be used. Replaces an import still in progress.
     */
    fun importReference(import: () -> Boolean, onUnusable: () -> Unit) {
        importJob?.cancel()
        importJob = scope.launch {
            if (withContext(io) { import() }) refresh() else onUnusable()
        }
    }

    fun clearReference() {
        importJob?.cancel()
        source.clearImport()
        refresh()
    }

    companion object {
        val DefaultRetryDelays = listOf(0L, 150L, 350L, 750L)
    }
}

/** Adaptive Theme choices in the launcher preferences, under the keys LauncherBackup also reads. */
internal class PreferencesThemePreferences(private val preferences: SharedPreferences) : ThemePreferences {
    override fun mode(): AdaptiveMode =
        AdaptiveMode.entries.firstOrNull { it.name == preferences.getString("adaptive_mode", null) } ?: AdaptiveMode.Intelligent

    override fun custom(): Int? =
        if (preferences.contains("adaptive_custom")) preferences.getInt("adaptive_custom", 0) else null

    override fun saveMode(mode: AdaptiveMode) = preferences.edit { putString("adaptive_mode", mode.name) }

    override fun saveCustom(color: Int) = preferences.edit { putInt("adaptive_custom", color) }

    override fun glassStyle(): GlassStyle =
        GlassStyle.entries.firstOrNull { it.name == preferences.getString("glass_style", null) } ?: GlassStyle.Default

    override fun saveGlassStyle(style: GlassStyle) = preferences.edit { putString("glass_style", style.name) }
}
