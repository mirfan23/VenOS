package com.vendsar.venos.smartspace

import org.junit.Assert.assertEquals
import org.junit.Test

class SmartCardOrderTest {
    @Test
    fun savedOrderIgnoresUnknownAndDuplicateSectionsAndAppendsMissingSections() {
        assertEquals(
            listOf(SmartSection.Media, SmartSection.Weather, SmartSection.Agenda, SmartSection.Navigation, SmartSection.Device,
                SmartSection.AppUsage),
            readSmartOrder("Media|removed|Media|Weather"),
        )
    }

    @Test
    fun draggingMovesASectionWithoutDroppingOtherSections() {
        val initial = readSmartOrder(null)
        val moved = initial.moveSmartSection(SmartSection.Weather, SmartSection.Agenda)
        assertEquals(listOf(SmartSection.Agenda, SmartSection.Weather), moved.take(2))
        assertEquals(initial.drop(2), moved.drop(2))
        assertEquals(initial, moved.moveSmartSection(SmartSection.Weather, SmartSection.Agenda))
    }
}
