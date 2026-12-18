package com.vendsar.venos.media

import android.app.usage.UsageEvents.Event
import com.vendsar.venos.usage.AppUsageEvent
import com.vendsar.venos.usage.AppUsageSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicBackgroundUsageTest {
    private val music = "music.app"

    @Test
    fun overlappingServicesExcludeOnScreenTimeAndClipAtThePeriodBoundary() {
        val collector = MusicBackgroundCollector(setOf(music))
        collector.accept(AppUsageEvent(Event.FOREGROUND_SERVICE_START, 10, music, "Player"))
        collector.accept(AppUsageEvent(Event.FOREGROUND_SERVICE_START, 20, music, "SecondService"))
        collector.accept(AppUsageEvent(Event.ACTIVITY_RESUMED, 30, music, "NowPlaying"))
        collector.accept(AppUsageEvent(Event.FOREGROUND_SERVICE_STOP, 40, music, "Player"))
        collector.accept(AppUsageEvent(Event.ACTIVITY_PAUSED, 50, music, "NowPlaying"))
        collector.accept(AppUsageEvent(Event.FOREGROUND_SERVICE_STOP, 80, music, "SecondService"))

        val history = MusicBackgroundUsage.Ready(collector.completed())
        assertEquals(listOf(AppUsageSession(music, 10, 30), AppUsageSession(music, 50, 80)), history.sessions)
        assertEquals(40L, history.durationSince(20))
        assertEquals(20L, history.durationSince(60))
        assertEquals(0L, history.durationSince(80))
    }

    @Test
    fun aServiceContinuesWhenTheScreenLocksButStopsAtShutdown() {
        val collector = MusicBackgroundCollector(setOf(music))
        collector.accept(AppUsageEvent(Event.ACTIVITY_RESUMED, 10, music, "NowPlaying"))
        collector.accept(AppUsageEvent(Event.FOREGROUND_SERVICE_START, 12, music, "Player"))
        collector.accept(AppUsageEvent(Event.SCREEN_NON_INTERACTIVE, 20, null, null))
        collector.accept(AppUsageEvent(Event.KEYGUARD_SHOWN, 21, null, null))
        assertEquals(listOf(AppUsageSession(music, 20, 45)), collector.ongoing(45))
        assertTrue(collector.completed().isEmpty())
        collector.accept(AppUsageEvent(Event.DEVICE_SHUTDOWN, 50, null, null))
        collector.accept(AppUsageEvent(Event.DEVICE_STARTUP, 100, null, null))
        assertEquals(listOf(AppUsageSession(music, 20, 50)), collector.completed())
        assertTrue(collector.ongoing(120).isEmpty())
    }

    @Test
    fun periodTotalCountsConcurrentMusicAppsOnlyOnce() {
        val history = MusicBackgroundUsage.Ready(
            listOf(AppUsageSession(music, 10, 60), AppUsageSession("another.player", 40, 80)),
        )
        assertEquals(10L, history.earliest)
        assertEquals(70L, history.durationSince(0))
        assertEquals(25L, history.durationSince(55))
    }
}
