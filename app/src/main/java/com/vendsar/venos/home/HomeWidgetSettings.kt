package com.vendsar.venos.home

import android.content.SharedPreferences
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

internal data class HomeWidgetPreferences(
    val summary: Boolean = true,
    val quickControls: Boolean = true,
    val compactClock: Boolean = false,
    val searchPill: Boolean = true,
)

internal interface HomeWidgetStorage {
    fun saveSummary(show: Boolean)
    fun saveQuickControls(show: Boolean)
    fun saveCompactClock(enabled: Boolean)
    fun saveSearchPill(show: Boolean)
}

/** Which built-in Home widgets are shown, how the clock is drawn, and whether a search pill sits above the Dock. */
@Stable
internal class HomeWidgetSettings(private val storage: HomeWidgetStorage, initial: HomeWidgetPreferences) {
    var summary by mutableStateOf(initial.summary)
        private set
    var quickControls by mutableStateOf(initial.quickControls)
        private set
    var compactClock by mutableStateOf(initial.compactClock)
        private set
    var searchPill by mutableStateOf(initial.searchPill)
        private set

    fun showSummary(show: Boolean) {
        summary = show
        storage.saveSummary(show)
    }

    fun showQuickControls(show: Boolean) {
        quickControls = show
        storage.saveQuickControls(show)
    }

    fun changeCompactClock(enabled: Boolean) {
        compactClock = enabled
        storage.saveCompactClock(enabled)
    }

    fun showSearchPill(show: Boolean) {
        searchPill = show
        storage.saveSearchPill(show)
    }

    /** Hides a built-in widget. Returns false for blocks it does not own, which the caller removes itself. */
    fun remove(block: HomeBlock): Boolean = when (block) {
        HomeBlock.Summary -> { showSummary(false); true }
        HomeBlock.Controls -> { showQuickControls(false); true }
        HomeBlock.Android, HomeBlock.Apps -> false
    }
}

/** Uses the keys LauncherBackup also reads. */
internal class PreferencesHomeWidgetStorage(private val preferences: SharedPreferences) : HomeWidgetStorage {
    fun load() = HomeWidgetPreferences(
        summary = preferences.getBoolean("home_summary", true),
        quickControls = preferences.getBoolean("home_quick_controls", true),
        compactClock = preferences.getBoolean("home_compact_clock", false),
        searchPill = preferences.getBoolean("home_search_pill", true),
    )

    override fun saveSummary(show: Boolean) = preferences.edit { putBoolean("home_summary", show) }
    override fun saveQuickControls(show: Boolean) = preferences.edit { putBoolean("home_quick_controls", show) }
    override fun saveCompactClock(enabled: Boolean) = preferences.edit { putBoolean("home_compact_clock", enabled) }
    override fun saveSearchPill(show: Boolean) = preferences.edit { putBoolean("home_search_pill", show) }
}
