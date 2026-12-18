package com.vendsar.venos.entertainment

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.usage.AppUsageSession
import com.vendsar.venos.usage.AppUsageSessionCollector
import com.vendsar.venos.usage.hasAppUsageAccess
import com.vendsar.venos.usage.readAppUsageEvents

private val umaMusumePackages = setOf("com.cygames.umamusume", "jp.co.cygames.umamusume")

internal fun String.isUmaMusumePackage() = lowercase() in umaMusumePackages

internal fun LauncherApp.isEntertainmentGame() =
    category == ApplicationInfo.CATEGORY_GAME || component.packageName.isUmaMusumePackage()

internal enum class GameUsagePeriod(val days: Long) {
    Today(1), Week(7), Month(30);

    val centerPage: Int get() = entries.size * 50 + ordinal

    fun nearestPage(from: Int): Int {
        val distance = (ordinal - atPage(from).ordinal + entries.size) % entries.size
        val forward = from + distance
        val backward = forward - entries.size
        return when {
            backward < 0 -> forward
            forward >= pageCount -> backward
            distance <= entries.size - distance -> forward
            else -> backward
        }
    }

    companion object {
        val pageCount: Int get() = entries.size * 101

        fun atPage(page: Int): GameUsagePeriod = entries[page % entries.size]

        fun needsRecentering(page: Int): Boolean = page < entries.size || page >= pageCount - entries.size
    }
}

internal sealed interface GameUsage {
    data object Loading : GameUsage
    data object PermissionRequired : GameUsage
    data object Unavailable : GameUsage
    data class Ready(
        val now: Long,
        val zone: ZoneId,
        val sessions: List<AppUsageSession>,
        val olderPlayTime: Long = 0,
    ) : GameUsage {
        val today: LocalDate get() = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()

        fun forPeriod(period: GameUsagePeriod): List<AppUsageSession> {
            val start = today.minusDays(period.days - 1).atStartOfDay(zone).toInstant().toEpochMilli()
            return sessions.mapNotNull { it.within(start, now) }
        }
    }
}

internal data class OlderGameUsage(val packageName: String, val start: Long, val end: Long, val duration: Long)

internal fun selectOlderGameUsage(
    entries: List<OlderGameUsage>,
    packages: Set<String>,
    from: Long,
    cutoff: Long,
): List<OlderGameUsage> = entries
    .filter { it.packageName in packages && it.start >= from && it.end <= cutoff && it.start < it.end && it.duration > 0 }
    .groupBy(OlderGameUsage::packageName).values.flatMap { weeks ->
        var nextStart = cutoff
        weeks.sortedWith(compareByDescending<OlderGameUsage> { it.start }.thenByDescending { it.end })
            .filter { week ->
                (week.end <= nextStart).also { if (it) nextStart = week.start }
            }
    }

internal object GameUsageHistory {
    private data class Cache(
        val queriedAt: Long,
        val unfinishedStart: Long?,
        val packages: Set<String>,
        val sessions: List<AppUsageSession>,
        val olderUsage: List<OlderGameUsage>,
    )

    @Synchronized
    fun refresh(context: Context, packages: Set<String>, entertainment: Boolean = false): GameUsage {
        val allowed = context.hasAppUsageAccess() ?: return GameUsage.Unavailable
        if (!allowed) return GameUsage.PermissionRequired
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        if (packages.isEmpty()) return GameUsage.Ready(now, zone, emptyList())
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val oldest = today.minusDays(GameUsagePeriod.Month.days).atStartOfDay(zone).toInstant().toEpochMilli()
        val monthStart = today.minusDays(GameUsagePeriod.Month.days - 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val file = AtomicFile(File(context.noBackupFilesDir, if (entertainment) "entertainment-usage.json" else "game-usage.json"))
        val cache = try {
            readCache(file)
        } catch (_: IOException) {
            return GameUsage.Unavailable
        } catch (_: JSONException) {
            null
        }
        val resumeAt = cache?.queriedAt?.takeIf { it in oldest..now && cache.packages.containsAll(packages) }
        val from = if (resumeAt == null) oldest else {
            maxOf(oldest, minOf(resumeAt - 600_000L, cache.unfinishedStart ?: resumeAt))
        }
        val sessions = cache?.sessions.orEmpty()
            .filter { it.end > oldest && it.start < now }
            .associateByTo(linkedMapOf()) { it.packageName to it.start }
        val collector = AppUsageSessionCollector(packages) { session ->
            sessions[session.packageName to session.start] = session
        }
        try {
            if (!context.readAppUsageEvents(from, now, consume = collector::accept)) return GameUsage.Unavailable
            collector.flushPaused()
        } catch (_: SecurityException) {
            return GameUsage.PermissionRequired
        }
        if (entertainment && cache == null) {
            // The older game cache can contain completed sessions Android has already discarded.
            val earliest = sessions.values.minOfOrNull(AppUsageSession::start) ?: now
            val games = runCatching {
                readCache(AtomicFile(File(context.noBackupFilesDir, "game-usage.json")))
            }
            games.getOrNull()?.sessions.orEmpty()
                .filter { it.end in (oldest + 1)..earliest && it.packageName in packages }
                .forEach { sessions.putIfAbsent(it.packageName to it.start, it) }
        }
        val recorded = sessions.values.toList()
        val visible = recorded.filter { it.packageName in packages }
        // Whole weekly buckets can fill the earlier gap without counting any recorded session again.
        val cutoff = minOf(
            today.atStartOfDay(zone).toInstant().toEpochMilli(),
            visible.minOfOrNull(AppUsageSession::start) ?: now,
        )
        val weekly = try {
            if (!entertainment && cutoff > monthStart) {
                context.getSystemService(UsageStatsManager::class.java)
                    ?.queryUsageStats(UsageStatsManager.INTERVAL_WEEKLY, monthStart, cutoff).orEmpty()
                    .map { OlderGameUsage(it.packageName, it.firstTimeStamp, it.lastTimeStamp, it.totalTimeInForeground) }
            } else emptyList()
        } catch (_: SecurityException) {
            emptyList()
        }
        val older = selectOlderGameUsage(weekly + cache?.olderUsage.orEmpty(), packages, monthStart, cutoff)
        try {
            writeCache(file, Cache(now, collector.unfinishedStart, packages, recorded, older))
        } catch (_: IOException) {
            return GameUsage.Unavailable
        }
        return GameUsage.Ready(now, zone, visible, older.sumOf(OlderGameUsage::duration))
    }

    private fun readCache(file: AtomicFile): Cache? {
        val json = try {
            JSONObject(file.readFully().decodeToString())
        } catch (_: FileNotFoundException) {
            return null
        }
        val packages = json.getJSONArray("packages")
        val entries = json.getJSONArray("sessions")
        val olderEntries = json.optJSONArray("olderUsage") ?: JSONArray()
        return Cache(
            queriedAt = json.getLong("queriedAt"),
            unfinishedStart = json.optLong("unfinishedStart").takeIf { it > 0 },
            packages = (0 until packages.length()).map(packages::getString).toSet(),
            sessions = (0 until entries.length()).map { index ->
                val entry = entries.getJSONArray(index)
                AppUsageSession(entry.getString(0), entry.getLong(1), entry.getLong(2))
            },
            olderUsage = (0 until olderEntries.length()).map { index ->
                val entry = olderEntries.getJSONArray(index)
                OlderGameUsage(entry.getString(0), entry.getLong(1), entry.getLong(2), entry.getLong(3))
            },
        )
    }

    private fun writeCache(file: AtomicFile, cache: Cache) {
        val entries = JSONArray()
        for (session in cache.sessions) {
            entries.put(JSONArray().put(session.packageName).put(session.start).put(session.end))
        }
        val olderEntries = JSONArray()
        for (week in cache.olderUsage) {
            olderEntries.put(JSONArray().put(week.packageName).put(week.start).put(week.end).put(week.duration))
        }
        val bytes = JSONObject().put("queriedAt", cache.queriedAt)
            .put("unfinishedStart", cache.unfinishedStart)
            .put("packages", JSONArray(cache.packages))
            .put("sessions", entries)
            .put("olderUsage", olderEntries)
            .toString().encodeToByteArray()
        val output = file.startWrite()
        try {
            output.write(bytes)
            file.finishWrite(output)
        } catch (failure: IOException) {
            file.failWrite(output)
            throw failure
        }
    }
}
