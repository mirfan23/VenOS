package com.vendsar.venos.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeWidgetSettingsTest {
    private class FakeStorage : HomeWidgetStorage {
        val saved = mutableListOf<Pair<String, Boolean>>()
        override fun saveSummary(show: Boolean) { saved += "summary" to show }
        override fun saveQuickControls(show: Boolean) { saved += "controls" to show }
        override fun saveCompactClock(enabled: Boolean) { saved += "clock" to enabled }
        override fun saveSearchPill(show: Boolean) { saved += "search" to show }
    }

    @Test
    fun removingBuiltInWidgetsHidesAndSavesThem() {
        val storage = FakeStorage()
        val settings = HomeWidgetSettings(storage, HomeWidgetPreferences())
        assertTrue(settings.remove(HomeBlock.Summary))
        assertTrue(settings.remove(HomeBlock.Controls))
        assertFalse(settings.summary)
        assertFalse(settings.quickControls)
        assertEquals(listOf("summary" to false, "controls" to false), storage.saved)
    }

    @Test
    fun androidWidgetAndAppGridAreLeftToTheCaller() {
        val storage = FakeStorage()
        val settings = HomeWidgetSettings(storage, HomeWidgetPreferences())
        assertFalse(settings.remove(HomeBlock.Android))
        assertFalse(settings.remove(HomeBlock.Apps))
        assertTrue(settings.summary && settings.quickControls)
        assertTrue(storage.saved.isEmpty())
    }

    @Test
    fun togglesAreSavedAsChanged() {
        val storage = FakeStorage()
        val settings = HomeWidgetSettings(storage, HomeWidgetPreferences(summary = false))
        settings.showSummary(true)
        settings.changeCompactClock(true)
        settings.showSearchPill(false)
        assertTrue(settings.summary)
        assertTrue(settings.compactClock)
        assertFalse(settings.searchPill)
        assertEquals(listOf("summary" to true, "clock" to true, "search" to false), storage.saved)
    }

    @Test
    fun searchPillIsOnByDefault() {
        assertTrue(HomeWidgetSettings(FakeStorage(), HomeWidgetPreferences()).searchPill)
    }
}
