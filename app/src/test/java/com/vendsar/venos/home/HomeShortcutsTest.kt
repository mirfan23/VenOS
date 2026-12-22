package com.vendsar.venos.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeShortcutsTest {
    @Test
    fun placementRetainsEmptySlotsBeforeTheDestination() {
        assertEquals(listOf("clock", "_", "_", "camera"), listOf("clock").setHomeSlot(3, "camera"))
    }

    @Test
    fun removalPreservesOtherPositionsAndTrimsTrailingEmptySlots() {
        val shortcuts = listOf("clock", "_", "maps")
        assertEquals(listOf("_", "_", "maps"), shortcuts.toggleHomeSlot("clock"))
        assertEquals(listOf("clock"), shortcuts.toggleHomeSlot("maps"))
    }

    @Test
    fun fallbackPinReusesVacantSlotAndRespectsCapacity() {
        assertEquals(listOf("clock", "camera", "maps"), listOf("clock", "_", "maps").toggleHomeSlot("camera"))
        val full = List(HomeShortcutLimit) { "app-$it" }
        assertEquals(full, full.toggleHomeSlot("extra"))
        assertEquals(full, full.setHomeSlot(MaxHomeSlots, "extra"))
    }

    @Test
    fun capacityIsColumnsTimesRows() {
        assertEquals(18, homeSlotCount(3, 6))
        assertEquals(24, homeSlotCount(4, defaultHomeRows(4)))
        assertEquals(35, homeSlotCount(5, defaultHomeRows(5)))
        assertEquals(MaxHomeSlots, homeSlotCount(5, MaxHomeRows))
    }

    @Test
    fun aFullGridTakesNoMore() {
        val capacity = homeSlotCount(5, 7)
        val filled = (0 until capacity).fold(emptyList<String>()) { layout, index -> layout.toggleHomeSlot("app-$index", capacity) }
        assertEquals("app-34", filled.last())
        assertEquals(filled, filled.toggleHomeSlot("extra", capacity))
    }
}
