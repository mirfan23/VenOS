package com.vendsar.venos.entertainment

import android.app.usage.UsageEvents.Event
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.vendsar.venos.usage.AppUsageEvent
import com.vendsar.venos.usage.AppUsageSession
import com.vendsar.venos.usage.AppUsageSessionCollector

class GameUsageTest {
    private val game = "com.cygames.umamusume"
    private val otherGame = "another.game"
    private val launcher = "com.vendsar.venos"

    @Test
    fun olderTotalsUseOnlyWholeNonOverlappingWeeksBeforeTheFirstSession() {
        val first = OlderGameUsage(game, 12, 20, 4)
        val second = OlderGameUsage(game, 20, 28, 5)
        val anotherGame = OlderGameUsage(otherGame, 20, 28, 6)
        val results = selectOlderGameUsage(
            listOf(
                first, second, second.copy(duration = 3), anotherGame,
                OlderGameUsage(game, 9, 12, 2), OlderGameUsage(game, 15, 25, 7),
                OlderGameUsage(game, 28, 34, 4), OlderGameUsage("untracked.app", 20, 28, 8),
            ),
            setOf(game, otherGame), from = 10, cutoff = 30,
        )
        assertEquals(setOf(first, second, anotherGame), results.toSet())
        assertEquals(15L, results.sumOf(OlderGameUsage::duration))
    }

    @Test
    fun gamePeriodsWrapInBothDirectionsAndPickerTakesTheShortPath() {
        val today = GameUsagePeriod.Today.centerPage
        val forward = listOf(GameUsagePeriod.Today, GameUsagePeriod.Week, GameUsagePeriod.Month, GameUsagePeriod.Today)
        assertEquals(forward, (today..today + 3).map(GameUsagePeriod::atPage))
        assertEquals(forward.reversed(), (today downTo today - 3).map(GameUsagePeriod::atPage))
        assertEquals(today - 1, GameUsagePeriod.Month.nearestPage(today))
        assertEquals(today + 1, GameUsagePeriod.Week.nearestPage(today))
    }

    @Test
    fun boundaryPagesCanRecenterWithoutChangingPeriod() {
        val count = GameUsagePeriod.pageCount
        for (page in listOf(0, count - 1)) {
            val current = GameUsagePeriod.atPage(page)
            assertTrue(GameUsagePeriod.needsRecentering(page))
            assertEquals(current, GameUsagePeriod.atPage(current.centerPage))
            for (period in GameUsagePeriod.entries) {
                val nearest = period.nearestPage(page)
                assertTrue(nearest in 0 until count)
                assertEquals(period, GameUsagePeriod.atPage(nearest))
            }
        }
    }

    @Test
    fun mergesInGameActivityHandoffAndEndsSessionOnAppSwitch() {
        val recorded = mutableListOf<AppUsageSession>()
        val collector = AppUsageSessionCollector(setOf(game), recorded::add)
        collector.accept(AppUsageEvent(Event.ACTIVITY_RESUMED, 1_000, game, "Splash"))
        collector.accept(AppUsageEvent(Event.ACTIVITY_PAUSED, 2_000, game, "Splash"))
        collector.accept(AppUsageEvent(Event.ACTIVITY_RESUMED, 2_100, game, "Main"))
        collector.accept(AppUsageEvent(Event.ACTIVITY_RESUMED, 60_000, launcher, "Home"))
        collector.accept(AppUsageEvent(Event.ACTIVITY_PAUSED, 60_001, game, "Main"))
        collector.flushPaused()

        assertEquals(listOf(AppUsageSession(game, 1_000, 60_000)), recorded)
        assertNull(collector.unfinishedStart)
    }

    @Test
    fun screenOffAndKeyguardTimeAreExcludedEvenIfGameDoesNotEmitAnotherResume() {
        val recorded = mutableListOf<AppUsageSession>()
        val collector = AppUsageSessionCollector(setOf(game), recorded::add)
        collector.accept(AppUsageEvent(Event.ACTIVITY_RESUMED, 1_000, game, "Main"))
        collector.accept(AppUsageEvent(Event.SCREEN_NON_INTERACTIVE, 5_000, null, null))
        collector.accept(AppUsageEvent(Event.KEYGUARD_SHOWN, 5_010, null, null))
        collector.accept(AppUsageEvent(Event.SCREEN_INTERACTIVE, 30_000, null, null))
        collector.accept(AppUsageEvent(Event.KEYGUARD_HIDDEN, 40_000, null, null))
        collector.accept(AppUsageEvent(Event.ACTIVITY_PAUSED, 50_000, game, "Main"))
        collector.flushPaused()

        assertEquals(listOf(AppUsageSession(game, 1_000, 5_000), AppUsageSession(game, 40_000, 50_000)), recorded)
    }

    @Test
    fun countsGameSwitchesAndLeavesUnfinishedSessionOpen() {
        val recorded = mutableListOf<AppUsageSession>()
        val collector = AppUsageSessionCollector(setOf(game, otherGame), recorded::add)
        collector.accept(AppUsageEvent(Event.ACTIVITY_RESUMED, 1_000, game, "Main"))
        collector.accept(AppUsageEvent(Event.ACTIVITY_PAUSED, 4_000, game, "Main"))
        collector.accept(AppUsageEvent(Event.ACTIVITY_RESUMED, 4_100, otherGame, "Main"))
        collector.accept(AppUsageEvent(Event.ACTIVITY_PAUSED, 7_000, otherGame, "Main"))
        collector.accept(AppUsageEvent(Event.ACTIVITY_RESUMED, 7_100, game, "Main"))
        collector.flushPaused()

        assertEquals(listOf(AppUsageSession(game, 1_000, 4_000), AppUsageSession(otherGame, 4_100, 7_000)), recorded)
        assertEquals(7_100L, collector.unfinishedStart)
    }

    @Test
    fun countsGameAndRegularAppTimeWithoutDoubleCountingOrIncludingLauncher() {
        val regularApp = "com.example.reader"
        var total = 0L
        val collector = AppUsageSessionCollector(setOf(game, regularApp)) { session ->
            total += session.within(2_000, 20_000)?.duration ?: 0
        }
        collector.accept(AppUsageEvent(Event.ACTIVITY_RESUMED, 1_000, regularApp, "Reader"))
        collector.accept(AppUsageEvent(Event.ACTIVITY_RESUMED, 6_000, game, "Game"))
        collector.accept(AppUsageEvent(Event.ACTIVITY_PAUSED, 6_020, regularApp, "Reader"))
        collector.accept(AppUsageEvent(Event.ACTIVITY_RESUMED, 11_000, launcher, "Home"))
        collector.accept(AppUsageEvent(Event.ACTIVITY_PAUSED, 19_000, launcher, "Home"))
        collector.flushPaused()

        assertEquals(9_000L, total)
    }

    @Test
    fun clipsUsageAtLocalMidnightForEachPeriod() {
        val zone = ZoneId.of("Asia/Jakarta")
        val date = LocalDate.of(2026, 12, 17)
        fun midnight(daysAgo: Long) = date.minusDays(daysAgo).atStartOfDay(zone).toInstant().toEpochMilli()
        val sessions = listOf(
            AppUsageSession(game, midnight(0) - 2_000, midnight(0) + 4_000),
            AppUsageSession(game, midnight(6) - 2_000, midnight(6) + 4_000),
            AppUsageSession(game, midnight(29) - 2_000, midnight(29) + 4_000),
        )
        val usage = GameUsage.Ready(midnight(0) + 60_000, zone, sessions)
        assertEquals(4_000L, usage.forPeriod(GameUsagePeriod.Today).sumOf(AppUsageSession::duration))
        assertEquals(10_000L, usage.forPeriod(GameUsagePeriod.Week).sumOf(AppUsageSession::duration))
        assertEquals(16_000L, usage.forPeriod(GameUsagePeriod.Month).sumOf(AppUsageSession::duration))
    }
}
