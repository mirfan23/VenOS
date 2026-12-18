package com.vendsar.venos.usage

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.usage.UsageEvents.Event
import android.app.usage.UsageEventsQuery
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import java.time.Instant
import java.time.ZoneId

internal data class AppUsageSession(val packageName: String, val start: Long, val end: Long) {
    val duration get() = end - start

    fun within(from: Long, until: Long): AppUsageSession? {
        val clippedStart = maxOf(from, start)
        val clippedEnd = minOf(until, end)
        return if (clippedEnd > clippedStart) copy(start = clippedStart, end = clippedEnd) else null
    }
}

internal data class AppUsageEvent(
    val type: Int,
    val time: Long,
    val packageName: String?,
    val activity: String?,
)

internal class AppUsageSessionCollector(
    private val packages: Set<String>,
    private val onSession: (AppUsageSession) -> Unit,
) {
    private var foreground: Pair<String, String?>? = null
    private var active: AppUsageSession? = null
    private var paused: AppUsageSession? = null
    private var interactive = true
    private var unlocked = true

    val unfinishedStart: Long? get() = active?.start

    fun accept(event: AppUsageEvent) {
        val (type, time, packageName, activity) = event
        when (type) {
            Event.ACTIVITY_RESUMED -> {
                val app = packageName ?: return
                if ((foreground?.first ?: paused?.packageName) != app) {
                    finish(time)
                    flushPaused()
                }
                foreground = app to activity
                begin(time)
            }
            Event.ACTIVITY_PAUSED -> {
                if (foreground != (packageName to activity)) return
                paused = active?.takeIf { time >= it.start }?.copy(end = time)
                active = null
                foreground = null
            }
            Event.SCREEN_NON_INTERACTIVE, Event.KEYGUARD_SHOWN,
            Event.DEVICE_STARTUP, Event.DEVICE_SHUTDOWN -> {
                finish(time)
                flushPaused()
                when (type) {
                    Event.SCREEN_NON_INTERACTIVE -> interactive = false
                    Event.KEYGUARD_SHOWN -> unlocked = false
                    else -> {
                        foreground = null
                        interactive = type == Event.DEVICE_STARTUP
                        unlocked = type == Event.DEVICE_STARTUP
                    }
                }
            }
            Event.SCREEN_INTERACTIVE -> {
                interactive = true
                begin(time)
            }
            Event.KEYGUARD_HIDDEN -> {
                unlocked = true
                begin(time)
            }
        }
    }

    private fun begin(time: Long) {
        val app = foreground?.first ?: return
        if (!interactive || !unlocked || app !in packages || active != null) return
        val handoff = paused?.takeIf { it.packageName == app && time - it.end in 0..1_000 }
        if (handoff != null) paused = null else flushPaused()
        active = AppUsageSession(app, handoff?.start ?: time, time)
    }

    private fun finish(time: Long) {
        active?.let { if (time > it.start) onSession(it.copy(end = time)) }
        active = null
    }

    fun flushPaused() {
        paused?.let { if (it.duration > 0) onSession(it) }
        paused = null
    }
}

internal val appUsageEventTypes = intArrayOf(
    Event.ACTIVITY_RESUMED, Event.ACTIVITY_PAUSED, Event.SCREEN_INTERACTIVE,
    Event.SCREEN_NON_INTERACTIVE, Event.KEYGUARD_SHOWN, Event.KEYGUARD_HIDDEN,
    Event.DEVICE_SHUTDOWN, Event.DEVICE_STARTUP,
)

internal fun Context.hasAppUsageAccess(): Boolean? {
    val ops = getSystemService(AppOpsManager::class.java) ?: return null
    return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName) ==
        AppOpsManager.MODE_ALLOWED
}

@SuppressLint("WrongConstant") // The callers supply arrays of UsageEvents.Event constants.
internal fun Context.readAppUsageEvents(
    from: Long,
    until: Long,
    types: IntArray = appUsageEventTypes,
    consume: (AppUsageEvent) -> Unit,
): Boolean {
    val usage = getSystemService(UsageStatsManager::class.java) ?: return false
    val events = if (Build.VERSION.SDK_INT >= 35) {
        usage.queryEvents(UsageEventsQuery.Builder(from, until).setEventTypes(*types).build())
    } else {
        usage.queryEvents(from, until)
    } ?: return false
    val event = Event()
    while (events.getNextEvent(event)) {
        if (event.eventType in types) {
            consume(AppUsageEvent(event.eventType, event.timeStamp, event.packageName, event.className))
        }
    }
    return true
}

internal sealed interface AppUsageToday {
    data object Loading : AppUsageToday
    data object PermissionRequired : AppUsageToday
    data object Unavailable : AppUsageToday
    data class Ready(val duration: Long) : AppUsageToday
}

internal fun Context.readAppUsageToday(packages: Set<String>): AppUsageToday {
    val allowed = hasAppUsageAccess() ?: return AppUsageToday.Unavailable
    if (!allowed) return AppUsageToday.PermissionRequired

    val now = System.currentTimeMillis()
    val zone = ZoneId.systemDefault()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val midnight = today.atStartOfDay(zone).toInstant().toEpochMilli()
    val lookback = today.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    var total = 0L
    val collector = AppUsageSessionCollector(packages - packageName) { session ->
        total += session.within(midnight, now)?.duration ?: 0L
    }
    return try {
        if (!readAppUsageEvents(lookback, now, consume = collector::accept)) return AppUsageToday.Unavailable
        collector.flushPaused()
        AppUsageToday.Ready(total)
    } catch (_: SecurityException) {
        AppUsageToday.PermissionRequired
    }
}
