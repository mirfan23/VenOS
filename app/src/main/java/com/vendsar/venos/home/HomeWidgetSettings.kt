package com.vendsar.venos.home

import android.content.SharedPreferences
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

internal data class HomeWidgetPreferences(
    val compactClock: Boolean = false,
    val searchPill: Boolean = true,
)

internal interface HomeWidgetStorage {
    fun saveCompactClock(enabled: Boolean)
    fun saveSearchPill(show: Boolean)
}

/**
 * How the Home clock is drawn and whether a search pill sits above the Dock. The widgets themselves live in the
 * Home grid, in [HomeLayoutStore].
 */
@Stable
internal class HomeWidgetSettings(private val storage: HomeWidgetStorage, initial: HomeWidgetPreferences) {
    var compactClock by mutableStateOf(initial.compactClock)
        private set
    var searchPill by mutableStateOf(initial.searchPill)
        private set

    fun changeCompactClock(enabled: Boolean) {
        compactClock = enabled
        storage.saveCompactClock(enabled)
    }

    fun showSearchPill(show: Boolean) {
        searchPill = show
        storage.saveSearchPill(show)
    }
}

/** Uses the keys LauncherBackup also reads. */
internal class PreferencesHomeWidgetStorage(private val preferences: SharedPreferences) : HomeWidgetStorage {
    fun load() = HomeWidgetPreferences(
        compactClock = preferences.getBoolean("home_compact_clock", false),
        searchPill = preferences.getBoolean("home_search_pill", true),
    )

    override fun saveCompactClock(enabled: Boolean) = preferences.edit { putBoolean("home_compact_clock", enabled) }
    override fun saveSearchPill(show: Boolean) = preferences.edit { putBoolean("home_search_pill", show) }
}
