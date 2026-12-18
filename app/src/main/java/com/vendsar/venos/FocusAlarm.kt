package com.vendsar.venos

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import com.vendsar.venos.clock.ClockTimer
import com.vendsar.venos.clock.CountdownTimer
import com.vendsar.venos.clock.FocusTimer

class FocusAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val timer = if (intent.data?.scheme == "venos-timer") ClockTimer else FocusTimer
        val end = intent.getLongExtra(CountdownTimer.Deadline, 0L)
        val current = timer.session(context) ?: return
        if (end != current.deadline) return
        if (intent.action == CountdownTimer.StopAction) {
            timer.stop(context, end)
        } else if (!current.paused && SystemClock.elapsedRealtime() >= end) {
            context.startForegroundService(Intent(context, timer.service).putExtra(CountdownTimer.Deadline, end))
        }
    }
}

class FocusAlarmService : ClockAlarmPlayback(focus = true)
class TimerAlarmService : ClockAlarmPlayback(focus = false)

abstract class ClockAlarmPlayback(focus: Boolean) : Service() {
    private val timer = if (focus) FocusTimer else ClockTimer
    private var ringtone: Ringtone? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val expire = Runnable { stopSelf() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val end = intent?.getLongExtra(CountdownTimer.Deadline, 0L) ?: 0L
        startForeground(timer.ringNotificationId, timer.ringNotification(this, end))
        val current = timer.session(this)
        if (current == null || end != current.deadline || current.paused) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        timer.hideCountdown(this)
        if (ringtone == null) {
            wakeLock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "VenOS:FocusAlarm")
                .apply { acquire(MaxRingMillis) }
            handler.postDelayed(expire, MaxRingMillis)
            ringtone = runCatching {
                val uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                RingtoneManager.getRingtone(this, uri)?.apply {
                    audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                    isLooping = true
                    play()
                }
            }.getOrNull()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(expire)
        ringtone?.stop()
        wakeLock?.takeIf { it.isHeld }?.release()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private companion object {
        const val MaxRingMillis = 10 * 60_000L
    }
}
