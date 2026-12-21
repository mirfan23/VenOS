package com.vendsar.venos.smartspace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmartSpaceSettingsTest {
    private class FakeStorage : SmartSpaceStorage {
        var opacity: Float? = null
        var order: List<SmartSection>? = null
        override fun saveOpacity(opacity: Float) { this.opacity = opacity }
        override fun saveOrder(order: List<SmartSection>) { this.order = order }
    }

    private val storage = FakeStorage()

    @Test
    fun opacityIsClampedAndSavedOnRelease() {
        val settings = SmartSpaceSettings(storage, opacity = 2f, order = SmartSection.entries)
        assertEquals(SmartSpaceSettings.MaxOpacity, settings.opacity, 0f)
        settings.previewOpacity(.5f)
        assertNull(storage.opacity)
        settings.saveOpacity()
        assertEquals(.5f, storage.opacity)
    }

    @Test
    fun reorderingIsShownAndSaved() {
        val settings = SmartSpaceSettings(storage, opacity = .65f, order = SmartSection.entries)
        val reordered = SmartSection.entries.reversed()
        settings.changeOrder(reordered)
        assertEquals(reordered, settings.order)
        assertEquals(reordered, storage.order)
    }
}
