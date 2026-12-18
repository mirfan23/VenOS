package com.vendsar.venos.clock

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import com.vendsar.venos.ClockModeActivity
import com.vendsar.venos.FocusAlarmReceiver
import com.vendsar.venos.FocusAlarmService
import com.vendsar.venos.R
import com.vendsar.venos.TimerAlarmService
import com.vendsar.venos.VenosLanguage

internal data class FocusSession(val deadline: Long, val duration: Long, val pausedRemaining: Long) {
    val paused: Boolean get() = pausedRemaining > 0L
    fun remaining(now: Long): Long = if (paused) pausedRemaining else (deadline - now).coerceAtLeast(0L)
}

internal enum class CountdownTimer(
    private val prefsName: String,
    private val alarmScheme: String,
    private val runningChannel: String,
    private val ringChannel: String,
    private val runningNotification: Int,
    val ringNotificationId: Int,
    private val title: Int,
    private val pausedTitle: Int,
    private val doneTitle: Int,
    private val ringTitle: Int,
    val service: Class<out Service>,
) {
    Focus(
        "focus_timer", "venos-focus", "focus_countdown", "focus_alarm", 7010, 7011,
        R.string.clock_focus, R.string.clock_focus_paused, R.string.clock_focus_done,
        R.string.clock_focus_alarm_channel, FocusAlarmService::class.java,
    ),
    Timer(
        "clock_timer", "venos-timer", "clock_countdown", "clock_timer_alarm", 7012, 7013,
        R.string.clock_timer, R.string.clock_timer_paused, R.string.clock_timer_done,
        R.string.clock_timer_alarm, TimerAlarmService::class.java,
    );

    companion object {
        const val StopAction = "com.vendsar.venos.STOP_FOCUS"
        const val Deadline = "deadline"
        const val OpenTimerPage = "open_timer_page"
        private const val StartedOnBoot = "boot"
        private const val Duration = "duration"
        private const val PausedRemaining = "paused_remaining"
    }
    val changes = MutableStateFlow(0L)

    private fun settings(context: Context) = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
    private fun boot(context: Context) = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    private fun alarms(context: Context) = context.getSystemService(AlarmManager::class.java)
    private fun notifications(context: Context) = context.getSystemService(NotificationManager::class.java)
    private fun strings(context: Context) = VenosLanguage.activityContext(context)

    fun canSchedule(context: Context): Boolean = Build.VERSION.SDK_INT < 31 || alarms(context).canScheduleExactAlarms()

    fun session(context: Context): FocusSession? {
        val prefs = settings(context)
        val end = prefs.getLong(Deadline, 0L)
        if (end == 0L || prefs.getInt(StartedOnBoot, -1) != boot(context)) return null
        val duration = prefs.getLong(Duration, (end - SystemClock.elapsedRealtime()).coerceAtLeast(1L))
        return FocusSession(end, duration, prefs.getLong(PausedRemaining, 0L))
    }

    private fun alarmIntent(context: Context, deadline: Long) = Intent(context, FocusAlarmReceiver::class.java)
        .setData(Uri.fromParts(alarmScheme, deadline.toString(), null))
        .putExtra(Deadline, deadline)

    private fun openClock(context: Context) = PendingIntent.getActivity(
        context, ordinal, Intent(context, ClockModeActivity::class.java)
            .putExtra(OpenTimerPage, this == Timer)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun stopIntent(context: Context, deadline: Long) = PendingIntent.getBroadcast(
        context, 0, alarmIntent(context, deadline).setAction(StopAction), PendingIntent.FLAG_IMMUTABLE,
    )

    fun start(context: Context, duration: Long): Boolean =
        duration > 0L && session(context) == null && schedule(context, duration, duration)

    fun pause(context: Context) {
        val current = session(context) ?: return
        val remaining = current.remaining(SystemClock.elapsedRealtime())
        if (current.paused || remaining == 0L) return
        if (!settings(context).edit().putLong(PausedRemaining, remaining).commit()) return
        cancelAlarm(context, current.deadline)
        changes.value++
        showCountdown(context)
    }

    fun resume(context: Context): Boolean {
        val current = session(context)?.takeIf { it.paused } ?: return false
        return schedule(context, current.duration, current.pausedRemaining)
    }

    private fun schedule(context: Context, duration: Long, remaining: Long): Boolean {
        if (!canSchedule(context)) return false
        val end = SystemClock.elapsedRealtime() + remaining
        val pending = PendingIntent.getBroadcast(context, 0, alarmIntent(context, end), PendingIntent.FLAG_IMMUTABLE)
        try {
            alarms(context).setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, end, pending)
        } catch (_: SecurityException) {
            pending.cancel()
            return false
        }
        val saved = settings(context).edit().putLong(Deadline, end).putLong(Duration, duration)
            .remove(PausedRemaining).putInt(StartedOnBoot, boot(context)).commit()
        if (!saved) {
            cancelAlarm(context, end)
            return false
        }
        changes.value++
        showCountdown(context)
        return true
    }

    fun showCountdown(context: Context) {
        val current = session(context) ?: return
        val remaining = current.remaining(SystemClock.elapsedRealtime())
        if (remaining <= 0L) return
        val manager = notifications(context)
        if (!manager.areNotificationsEnabled()) return
        val locale = strings(context)
        manager.createNotificationChannel(NotificationChannel(
            runningChannel, locale.getString(title), NotificationManager.IMPORTANCE_LOW,
        ))
        manager.notify(runningNotification, Notification.Builder(context, runningChannel)
            .setSmallIcon(R.drawable.clock_mode)
            .setContentTitle(locale.getString(if (current.paused) pausedTitle else title))
            .setContentIntent(openClock(context))
            .setWhen(System.currentTimeMillis() + remaining)
            .setUsesChronometer(!current.paused)
            .setChronometerCountDown(true)
            .setShowWhen(!current.paused)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, locale.getString(if (this == Focus) R.string.clock_focus_end else R.string.clock_reset), stopIntent(context, current.deadline)).build())
            .build())
    }

    fun ringNotification(context: Context, end: Long): Notification {
        val manager = notifications(context)
        val locale = strings(context)
        manager.createNotificationChannel(NotificationChannel(
            ringChannel, locale.getString(ringTitle), NotificationManager.IMPORTANCE_HIGH,
        ).apply { setSound(null, null) })
        return Notification.Builder(context, ringChannel)
            .setSmallIcon(R.drawable.clock_mode)
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentTitle(locale.getString(doneTitle))
            .setContentIntent(openClock(context))
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, locale.getString(R.string.clock_focus_stop_alarm), stopIntent(context, end)).build())
            .build()
    }

    fun hideCountdown(context: Context) {
        notifications(context).cancel(runningNotification)
    }

    fun stop(context: Context, expected: Long? = session(context)?.deadline) {
        if (expected == null || expected != session(context)?.deadline) return
        if (!settings(context).edit().remove(Deadline).remove(Duration).remove(PausedRemaining).commit()) return
        cancelAlarm(context, expected)
        hideCountdown(context)
        context.stopService(Intent(context, service))
        changes.value++
    }

    private fun cancelAlarm(context: Context, deadline: Long) {
        PendingIntent.getBroadcast(context, 0, alarmIntent(context, deadline),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE)?.let {
            alarms(context).cancel(it)
            it.cancel()
        }
    }
}

internal val FocusTimer = CountdownTimer.Focus
internal val ClockTimer = CountdownTimer.Timer
