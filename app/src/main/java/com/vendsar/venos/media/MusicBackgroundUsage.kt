package com.vendsar.venos.media

import android.app.usage.UsageEvents.Event
import android.content.Context
import android.util.AtomicFile
import android.util.Log
import com.vendsar.venos.usage.AppUsageEvent
import com.vendsar.venos.usage.AppUsageSession
import com.vendsar.venos.usage.AppUsageSessionCollector
import com.vendsar.venos.usage.appUsageEventTypes
import com.vendsar.venos.usage.hasAppUsageAccess
import com.vendsar.venos.usage.readAppUsageEvents
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import org.json.JSONArray
import org.json.JSONException

internal sealed interface MusicBackgroundUsage {
    data object Loading : MusicBackgroundUsage
    data object PermissionRequired : MusicBackgroundUsage
    data object Unavailable : MusicBackgroundUsage
    data class Ready(val sessions: List<AppUsageSession>) : MusicBackgroundUsage {
        val earliest: Long? get() = sessions.minOfOrNull(AppUsageSession::start)

        fun durationSince(start: Long): Long =
            unionUsageIntervals(sessions.mapNotNull { it.within(start, Long.MAX_VALUE) }).sumOf(AppUsageSession::duration)
    }
}

internal class MusicBackgroundCollector(private val packages: Set<String>) {
    private val activeServices = mutableMapOf<Pair<String, String?>, Long>()
    private val finishedServices = mutableListOf<AppUsageSession>()
    private val onScreen = mutableListOf<AppUsageSession>()
    private val usage = AppUsageSessionCollector(packages, onScreen::add)

    fun accept(event: AppUsageEvent) {
        usage.accept(event)
        when (event.type) {
            Event.DEVICE_STARTUP -> activeServices.clear()
            Event.DEVICE_SHUTDOWN -> {
                activeServices.forEach { (key, start) -> finish(key.first, start, event.time) }
                activeServices.clear()
            }
            Event.FOREGROUND_SERVICE_START, Event.FOREGROUND_SERVICE_STOP -> {
                val name = event.packageName?.takeIf { it in packages } ?: return
                val key = name to event.activity
                if (event.type == Event.FOREGROUND_SERVICE_START) activeServices.putIfAbsent(key, event.time)
                else activeServices.remove(key)?.let { finish(name, it, event.time) }
            }
        }
    }

    fun completed(): List<AppUsageSession> = backgroundOnly(finishedServices)

    fun ongoing(now: Long): List<AppUsageSession> = backgroundOnly(
        activeServices.mapNotNull { (key, start) -> AppUsageSession(key.first, start, now).takeIf { it.duration > 0 } },
    )

    private fun backgroundOnly(intervals: List<AppUsageSession>): List<AppUsageSession> {
        usage.flushPaused()
        return intervals.groupBy(AppUsageSession::packageName).flatMap { (name, services) ->
            val visible = unionUsageIntervals(onScreen.filter { it.packageName == name })
            unionUsageIntervals(services).flatMap { service -> withoutOnScreen(service, visible) }
        }
    }

    private fun finish(name: String, start: Long, end: Long) {
        if (end > start) finishedServices += AppUsageSession(name, start, end)
    }
}

private fun withoutOnScreen(service: AppUsageSession, visible: List<AppUsageSession>): List<AppUsageSession> {
    val remaining = mutableListOf<AppUsageSession>()
    var cursor = service.start
    for (interval in visible) {
        if (interval.end <= cursor) continue
        if (interval.start >= service.end) break
        if (interval.start > cursor) remaining += service.copy(start = cursor, end = interval.start)
        cursor = maxOf(cursor, interval.end)
    }
    if (cursor < service.end) remaining += service.copy(start = cursor)
    return remaining
}

// Callers that need a per-app total group by package before merging.
internal fun unionUsageIntervals(sessions: List<AppUsageSession>): List<AppUsageSession> {
    val merged = mutableListOf<AppUsageSession>()
    for (session in sessions.sortedBy(AppUsageSession::start)) {
        val previous = merged.lastOrNull()
        if (previous != null && session.start <= previous.end) {
            merged[merged.lastIndex] = previous.copy(end = maxOf(previous.end, session.end))
        } else merged += session
    }
    return merged
}

internal object MusicBackgroundHistory {
    private val eventTypes = appUsageEventTypes + intArrayOf(Event.FOREGROUND_SERVICE_START, Event.FOREGROUND_SERVICE_STOP)

    @Synchronized
    fun refresh(context: Context, packages: Set<String>): MusicBackgroundUsage {
        val allowed = context.hasAppUsageAccess() ?: return MusicBackgroundUsage.Unavailable
        if (!allowed) return MusicBackgroundUsage.PermissionRequired
        if (packages.isEmpty()) return MusicBackgroundUsage.Ready(emptyList())

        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val first = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            .minusDays(29).atStartOfDay(zone).toInstant().toEpochMilli()
        val collector = MusicBackgroundCollector(packages)
        try {
            // Read an extra day to include services started before the period boundary.
            if (!context.readAppUsageEvents(first - 86_400_000L, now, eventTypes, collector::accept)) {
                return MusicBackgroundUsage.Unavailable
            }
        } catch (_: SecurityException) {
            return MusicBackgroundUsage.PermissionRequired
        }
        val file = AtomicFile(File(context.noBackupFilesDir, "music-background-usage.json"))
        val archived = try {
            read(file)
        } catch (error: IOException) {
            Log.w("MusicBackgroundHistory", "Could not read saved usage", error)
            return MusicBackgroundUsage.Ready((collector.completed() + collector.ongoing(now)).mapNotNull { it.within(first, now) })
        }
        val sessions = (archived + collector.completed()).mapNotNull { it.within(first, now) }
            .groupBy(AppUsageSession::packageName).values.flatMap(::unionUsageIntervals)
        if (sessions != archived) try {
            save(file, sessions)
        } catch (error: IOException) {
            Log.w("MusicBackgroundHistory", "Could not save usage", error)
        }
        val current = collector.ongoing(now).mapNotNull { it.within(first, now) }
        return MusicBackgroundUsage.Ready(sessions.filter { it.packageName in packages } + current)
    }

    private fun read(file: AtomicFile): List<AppUsageSession> = try {
        val rows = JSONArray(file.readFully().decodeToString())
        (0 until rows.length()).map { index ->
            val entry = rows.getJSONArray(index)
            AppUsageSession(entry.getString(0), entry.getLong(1), entry.getLong(2))
        }
    } catch (_: FileNotFoundException) {
        emptyList()
    } catch (_: JSONException) {
        emptyList()
    }

    private fun save(file: AtomicFile, sessions: List<AppUsageSession>) {
        val rows = JSONArray()
        for (session in sessions) rows.put(JSONArray().put(session.packageName).put(session.start).put(session.end))
        val output = file.startWrite()
        try {
            output.write(rows.toString().encodeToByteArray())
            file.finishWrite(output)
        } catch (error: IOException) {
            file.failWrite(output)
            throw error
        }
    }
}
