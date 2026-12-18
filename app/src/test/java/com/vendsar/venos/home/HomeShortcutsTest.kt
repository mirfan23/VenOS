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
    fun oneExtraRowIsAvailableForEveryGridSize() {
        assertEquals(15, homeSlotCount(3, emptyList()))
        assertEquals(16, homeSlotCount(4, emptyList()))
        assertEquals(20, homeSlotCount(5, emptyList()))
    }

    @Test
    fun fiveColumnsCanFillTheEntireExtraRow() {
        val occupied = List(15) { "app-$it" }
        val capacity = homeSlotCount(5, occupied)
        val filled = (16..20).fold(occupied) { layout, index ->
            layout.toggleHomeSlot("app-$index", capacity)
        }
        assertEquals(listOf("app-16", "app-17", "app-18", "app-19", "app-20"), filled.takeLast(5))
        assertEquals(filled, filled.toggleHomeSlot("extra", capacity))
    }

    @Test
    fun switchingColumnsKeepsPreviouslyOccupiedLastSlotVisible() {
        val filled = listOf("clock").setHomeSlot(19, "camera")
        assertEquals(20, homeSlotCount(3, filled))
        assertEquals(20, homeSlotCount(4, filled))
        assertEquals("camera", filled[19])
        assertEquals(15, homeSlotCount(3, filled.toggleHomeSlot("camera")))
    }
}
