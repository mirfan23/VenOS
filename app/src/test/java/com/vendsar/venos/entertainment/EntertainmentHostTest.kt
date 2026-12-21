package com.vendsar.venos.entertainment

import com.vendsar.venos.media.MusicBackgroundUsage
import com.vendsar.venos.media.MusicListeningSlice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class EntertainmentHostTest {
    private class Stop : RuntimeException()

    private class FakeUsage : EntertainmentUsageSource {
        val requests = mutableListOf<Pair<String, Set<String>>>()
        var games: GameUsage = GameUsage.Unavailable
        var listening: () -> List<MusicListeningSlice> = { emptyList() }

        override fun games(packages: Set<String>): GameUsage { requests += "games" to packages; return games }
        override fun entertainment(packages: Set<String>): GameUsage {
            requests += "entertainment" to packages
            return GameUsage.PermissionRequired
        }
        override fun musicBackground(packages: Set<String>): MusicBackgroundUsage {
            requests += "music" to packages
            return MusicBackgroundUsage.Unavailable
        }
        override fun listening(): List<MusicListeningSlice> = listening.invoke()
    }

    private class FakeStorage : EntertainmentStorage {
        var appKeys: List<String>? = listOf("unset")
        var lastGame: String? = null
        var extras: Set<String>? = null
        override fun saveAppKeys(keys: List<String>?) { appKeys = keys }
        override fun saveLastGame(key: String) { lastGame = key }
        override fun saveStatsExtraPackages(packages: Set<String>) { extras = packages }
    }

    private val usage = FakeUsage()
    private val storage = FakeStorage()
    private val pauses = mutableListOf<Long>()

    private fun host(stopAfter: Int = 2) = EntertainmentHost(
        usage, storage, EntertainmentSettings(appKeys = null, lastGameKey = "a/b", statsExtraPackages = setOf("x")),
        Dispatchers.Unconfined,
        pause = {
            pauses += it
            if (pauses.size >= stopAfter) throw Stop()
        },
    )

    private fun untilStopped(block: suspend () -> Unit) = runBlocking {
        try { block() } catch (_: Stop) { }
    }

    @Test
    fun startsFromSavedSettingsAndLoadingStatistics() {
        val host = host()
        assertNull(host.appKeys)
        assertEquals("a/b", host.lastGameKey)
        assertEquals(setOf("x"), host.statsExtraPackages)
        assertSame(GameUsage.Loading, host.gameUsage)
        assertSame(GameUsage.Loading, host.entertainmentUsage)
        assertSame(MusicBackgroundUsage.Loading, host.musicBackground)
        assertNull(host.listening)
    }

    @Test
    fun choicesAreShownAndSaved() {
        val host = host()
        host.saveAppKeys(listOf("game/a", "music/b"))
        host.recordGame("game/a")
        host.saveStatsExtraPackages(setOf("video"))
        assertEquals(listOf("game/a", "music/b"), host.appKeys)
        assertEquals(listOf("game/a", "music/b"), storage.appKeys)
        assertEquals("game/a", host.lastGameKey)
        assertEquals("game/a", storage.lastGame)
        assertEquals(setOf("video"), host.statsExtraPackages)
        assertEquals(setOf("video"), storage.extras)

        host.saveAppKeys(null)
        assertNull(host.appKeys)
        assertNull(storage.appKeys)
    }

    @Test
    fun gameUsageIsReadOnceOutsideEntertainmentMode() {
        val host = host()
        untilStopped { host.followGames(setOf("game"), active = false) }
        assertEquals(listOf("games" to setOf("game")), usage.requests)
        assertSame(GameUsage.Unavailable, host.gameUsage)
        assertTrue(pauses.isEmpty())
    }

    @Test
    fun gameUsageRefreshesEveryMinuteInEntertainmentMode() {
        val host = host(stopAfter = 2)
        untilStopped { host.followGames(setOf("game"), active = true) }
        assertEquals(2, usage.requests.size)
        assertEquals(listOf(EntertainmentHost.UsageRefreshMillis, EntertainmentHost.UsageRefreshMillis), pauses)
    }

    @Test
    fun musicBackgroundFollowsTheSameRule() {
        val host = host()
        untilStopped { host.followMusicBackground(setOf("music"), active = false) }
        assertSame(MusicBackgroundUsage.Unavailable, host.musicBackground)
        assertEquals(listOf("music" to setOf("music")), usage.requests)
        untilStopped { host.followMusicBackground(setOf("music"), active = true) }
        assertEquals(3, usage.requests.size)
    }

    @Test
    fun entertainmentUsageRefreshesEveryMinute() {
        val host = host(stopAfter = 1)
        untilStopped { host.followEntertainmentUsage(setOf("game", "music")) }
        assertSame(GameUsage.PermissionRequired, host.entertainmentUsage)
        assertEquals(listOf("entertainment" to setOf("game", "music")), usage.requests)
        assertEquals(listOf(EntertainmentHost.UsageRefreshMillis), pauses)
    }

    @Test
    fun listeningRefreshesEveryTenSecondsAndClearsOnError() {
        val host = host(stopAfter = 1)
        untilStopped { host.followListening() }
        assertEquals(emptyList<MusicListeningSlice>(), host.listening)
        assertEquals(listOf(EntertainmentHost.ListeningRefreshMillis), pauses)

        usage.listening = { error("unreadable") }
        pauses.clear()
        untilStopped { host.followListening() }
        assertNull(host.listening)
    }
}
