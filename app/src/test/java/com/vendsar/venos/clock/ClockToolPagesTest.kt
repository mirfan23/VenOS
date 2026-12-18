package com.vendsar.venos.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockToolPagesTest {
    @Test
    fun pagerRepeatsAllThreePagesAndUsesTheNearestCopy() {
        val clock = ClockPage.Clock.centerIndex
        assertEquals(ClockPage.Timer, ClockPage.at(clock + 1))
        assertEquals(ClockPage.Stopwatch, ClockPage.at(clock + 2))
        assertEquals(ClockPage.Clock, ClockPage.at(clock + 3))
        assertEquals(ClockPage.Stopwatch, ClockPage.at(clock - 1))
        assertEquals(ClockPage.Timer, ClockPage.at(clock - 2))
        assertEquals(ClockPage.Clock, ClockPage.at(clock - 3))
        assertEquals(clock - 1, ClockPage.Stopwatch.nearestIndex(clock))
        assertEquals(clock + 1, ClockPage.Timer.nearestIndex(clock))
    }

    @Test
    fun pagerCanReturnToTheSamePageFromBothEdges() {
        for (index in listOf(0, ClockPage.pageCount - 1)) {
            assertTrue(ClockPage.needsRecentering(index))
            val page = ClockPage.at(index)
            assertEquals(page, ClockPage.at(page.centerIndex))
            for (target in ClockPage.entries) {
                val nearest = target.nearestIndex(index)
                assertTrue(nearest in 0 until ClockPage.pageCount)
                assertEquals(target, ClockPage.at(nearest))
            }
        }
    }

    @Test
    fun timerAcceptsSecondsAndRejectsInvalidFields() {
        assertEquals(5_000L, clockTimerDuration("", "", "05"))
        assertEquals(3_723_000L, clockTimerDuration("01", "02", "03"))
        assertNull(clockTimerDuration("00", "00", "00"))
        assertNull(clockTimerDuration("01", "60", "00"))
        assertNull(clockTimerDuration("01", "02", "60"))
    }

    @Test
    fun stopwatchCarriesElapsedTimeAcrossPauseAndResume() {
        val firstRun = StopwatchReading(startedAt = 2_000L)
        val paused = StopwatchReading(firstRun.elapsedAt(3_237L))
        assertEquals(1_237L, paused.elapsedAt(10_000L))
        val resumed = paused.copy(startedAt = 10_000L)
        assertEquals("00:01.75", clockStopwatchTime(resumed.elapsedAt(10_520L)))
        assertEquals("01:00:00.01", clockStopwatchTime(3_600_010L))
    }
}
