package com.vendsar.venos.entertainment

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.vendsar.venos.media.MusicBackgroundHistory
import com.vendsar.venos.media.MusicBackgroundUsage
import com.vendsar.venos.media.MusicListeningHistory
import com.vendsar.venos.media.MusicListeningSlice
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Where usage statistics come from. [ContextEntertainmentUsage] reads Android usage history. */
internal interface EntertainmentUsageSource {
    fun games(packages: Set<String>): GameUsage
    fun entertainment(packages: Set<String>): GameUsage
    fun musicBackground(packages: Set<String>): MusicBackgroundUsage
    fun listening(): List<MusicListeningSlice>
}

/** The Entertainment Mode choices the user made, as saved. */
internal data class EntertainmentSettings(
    val appKeys: List<String>?,
    val lastGameKey: String?,
    val statsExtraPackages: Set<String>,
)

internal interface EntertainmentStorage {
    fun saveAppKeys(keys: List<String>?)
    fun saveLastGame(key: String)
    fun saveStatsExtraPackages(packages: Set<String>)
}

/**
 * The apps and statistics Entertainment Mode shows. The `follow…` functions keep the statistics current; each
 * refreshes off the main thread and then waits, until cancelled.
 */
@Stable
internal class EntertainmentHost(
    private val usage: EntertainmentUsageSource,
    private val storage: EntertainmentStorage,
    initial: EntertainmentSettings,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val pause: suspend (Long) -> Unit = { delay(it) },
) {
    /** The apps chosen for Entertainment Mode, or null for the automatic choice. */
    var appKeys by mutableStateOf(initial.appKeys)
        private set
    var lastGameKey by mutableStateOf(initial.lastGameKey)
        private set
    /** Apps the user added to the statistics besides the detected entertainment apps. */
    var statsExtraPackages by mutableStateOf(initial.statsExtraPackages)
        private set
    var gameUsage by mutableStateOf<GameUsage>(GameUsage.Loading)
        private set
    var entertainmentUsage by mutableStateOf<GameUsage>(GameUsage.Loading)
        private set
    var musicBackground by mutableStateOf<MusicBackgroundUsage>(MusicBackgroundUsage.Loading)
        private set
    var listening by mutableStateOf<List<MusicListeningSlice>?>(null)
        private set

    fun saveAppKeys(keys: List<String>?) {
        appKeys = keys
        storage.saveAppKeys(keys)
    }

    /** Remembers [key] as the last game opened from Entertainment Mode. */
    fun recordGame(key: String) {
        lastGameKey = key
        storage.saveLastGame(key)
    }

    fun saveStatsExtraPackages(packages: Set<String>) {
        statsExtraPackages = packages
        storage.saveStatsExtraPackages(packages)
    }

    /** Reads game usage once, and every minute while Entertainment Mode is [active]. */
    suspend fun followGames(packages: Set<String>, active: Boolean) {
        do {
            gameUsage = withContext(io) { usage.games(packages) }
            if (!active) break
            pause(UsageRefreshMillis)
        } while (true)
    }

    /** Reads background music usage once, and every minute while Entertainment Mode is [active]. */
    suspend fun followMusicBackground(packages: Set<String>, active: Boolean) {
        do {
            musicBackground = withContext(io) { usage.musicBackground(packages) }
            if (!active) break
            pause(UsageRefreshMillis)
        } while (true)
    }

    /** Reads usage of every app in the statistics every minute. Run only while Entertainment Mode is open. */
    suspend fun followEntertainmentUsage(packages: Set<String>) {
        while (true) {
            entertainmentUsage = withContext(io) { usage.entertainment(packages) }
            pause(UsageRefreshMillis)
        }
    }

    /** Reads the listening history every 10 seconds. Run only while Entertainment Mode is open. */
    suspend fun followListening() {
        while (true) {
            listening = withContext(io) { runCatching { usage.listening() }.getOrNull() }
            pause(ListeningRefreshMillis)
        }
    }

    companion object {
        const val UsageRefreshMillis = 60_000L
        const val ListeningRefreshMillis = 10_000L
    }
}

internal class ContextEntertainmentUsage(private val context: Context) : EntertainmentUsageSource {
    override fun games(packages: Set<String>) = GameUsageHistory.refresh(context, packages)
    override fun entertainment(packages: Set<String>) = GameUsageHistory.refresh(context, packages, entertainment = true)
    override fun musicBackground(packages: Set<String>) = MusicBackgroundHistory.refresh(context, packages)
    override fun listening() = MusicListeningHistory.read(context)
}

/** Reads and writes the keys [com.vendsar.venos.LauncherBackup] backs up. */
internal class PreferencesEntertainmentStorage(private val preferences: SharedPreferences) : EntertainmentStorage {
    fun load() = EntertainmentSettings(
        appKeys = preferences.getString("entertainment_apps", null)?.split('|')?.filter(String::isNotEmpty)?.distinct(),
        lastGameKey = preferences.getString("entertainment_last_game", null),
        statsExtraPackages = preferences.getStringSet("entertainment_stats_extra_apps", emptySet()).orEmpty().toSet(),
    )

    override fun saveAppKeys(keys: List<String>?) = preferences.edit {
        if (keys == null) remove("entertainment_apps") else putString("entertainment_apps", keys.joinToString("|"))
    }

    override fun saveLastGame(key: String) = preferences.edit { putString("entertainment_last_game", key) }

    override fun saveStatsExtraPackages(packages: Set<String>) =
        preferences.edit { putStringSet("entertainment_stats_extra_apps", packages) }
}
