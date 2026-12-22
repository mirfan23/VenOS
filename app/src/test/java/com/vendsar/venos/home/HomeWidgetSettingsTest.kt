package com.vendsar.venos.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeWidgetSettingsTest {
    private class FakeStorage : HomeWidgetStorage {
        val saved = mutableListOf<Pair<String, Boolean>>()
        override fun saveCompactClock(enabled: Boolean) { saved += "clock" to enabled }
        override fun saveSearchPill(show: Boolean) { saved += "search" to show }
    }

    @Test
    fun togglesAreSavedAsChanged() {
        val storage = FakeStorage()
        val settings = HomeWidgetSettings(storage, HomeWidgetPreferences())
        settings.changeCompactClock(true)
        settings.showSearchPill(false)
        assertTrue(settings.compactClock)
        assertFalse(settings.searchPill)
        assertEquals(listOf("clock" to true, "search" to false), storage.saved)
    }

    @Test
    fun searchPillIsOnByDefault() {
        assertTrue(HomeWidgetSettings(FakeStorage(), HomeWidgetPreferences()).searchPill)
    }
}
