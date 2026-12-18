package com.vendsar.venos.entertainment

import com.vendsar.venos.usage.AppUsageSession
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class EntertainmentStatsTest {
    @Test
    fun timelineSplitsSessionsAtBlockBoundariesAndExcludesUntrackedApps() {
        val day = LocalDate.of(2026, 12, 17)
        val zone = ZoneId.of("Asia/Jakarta")
        fun time(hour: Int, minute: Int) = day.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

        val categories = mapOf("video" to EntertainmentCategory.Video, "music" to EntertainmentCategory.Music)
        val sessions = listOf(
            AppUsageSession("video", time(3, 50), time(4, 10)),
            AppUsageSession("music", time(4, 10), time(4, 15)),
            AppUsageSession("untracked", time(4, 15), time(4, 20)),
        )
        val usage = GameUsage.Ready(time(12, 0), zone, sessions)
        val blocks = usage.entertainmentTimeline(GameUsagePeriod.Today, categories)
        assertEquals(6, blocks.size)
        assertEquals(600_000L, blocks[0].duration)
        assertEquals(900_000L, blocks[1].duration)
        assertEquals(1_500_000L, blocks.sumOf(EntertainmentUsageBlock::duration))
        assertEquals(listOf(EntertainmentCategory.Video, EntertainmentCategory.Music), blocks[1].categories.map { it.category })
    }

    @Test
    fun monthCoversThirtyLocalDaysAndClipsActivityFromEarlierDates() {
        val zone = ZoneId.of("America/New_York")
        val today = LocalDate.of(2026, 11, 20)
        fun midnight(daysAgo: Long) = today.minusDays(daysAgo).atStartOfDay(zone).toInstant().toEpochMilli()
        val session = AppUsageSession("game", midnight(35), midnight(27))
        val usage = GameUsage.Ready(midnight(0), zone, listOf(session))
        val blocks = usage.entertainmentTimeline(GameUsagePeriod.Month, mapOf("game" to EntertainmentCategory.Games))
        assertEquals(6, blocks.size)
        assertEquals(midnight(27) - midnight(29), blocks[0].duration)
        assertEquals(0L, blocks.drop(1).sumOf(EntertainmentUsageBlock::duration))
    }
}
