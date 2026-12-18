package com.vendsar.venos.weather

import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeSkyTest {
    @Test
    fun sunMovesAcrossTheSkyDuringTheDay() {
        assertEquals(0f, homeSunProgress(LocalTime.of(6, 0))!!, .001f)
        assertEquals(.25f, homeSunProgress(LocalTime.of(9, 0))!!, .001f)
        assertEquals(.5f, homeSunProgress(LocalTime.NOON)!!, .001f)
        assertEquals(.75f, homeSunProgress(LocalTime.of(15, 0))!!, .001f)
        assertEquals(1f, homeSunProgress(LocalTime.of(18, 0))!!, .001f)
    }

    @Test
    fun sunIsHiddenAtNight() {
        assertNull(homeSunProgress(LocalTime.of(5, 59)))
        assertNull(homeSunProgress(LocalTime.of(18, 1)))
        assertNull(homeSunProgress(LocalTime.MIDNIGHT))
    }
}
