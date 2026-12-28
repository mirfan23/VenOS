package com.vendsar.venos

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.vendsar.venos.media.MusicSpectrum
import com.vendsar.venos.media.PlaybackFft
import com.vendsar.venos.media.SpectrumFrame

internal class PlaybackBeatService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var projection: MediaProjection? = null
    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() { stopSelf() }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == StopConnection) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (projection != null) return START_NOT_STICKY
        val data = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra(ProjectionData, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(ProjectionData)
        }
        if (data == null || checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            stopSelf()
            return START_NOT_STICKY
        }
        val notification = getSystemService(NotificationManager::class.java)
        notification.createNotificationChannel(NotificationChannel(Channel, getString(R.string.msg_visualizer_channel), NotificationManager.IMPORTANCE_LOW))
        val disconnect = PendingIntent.getService(
            this, 0, Intent(this, PlaybackBeatService::class.java).setAction(StopConnection),
            PendingIntent.FLAG_IMMUTABLE,
        )
        startForeground(NotificationId, Notification.Builder(this, Channel)
            .setSmallIcon(R.drawable.ic_venos)
            .setContentTitle(getString(R.string.msg_visualizer_title))
            .setContentText(getString(R.string.msg_visualizer_text))
            .addAction(Notification.Action.Builder(null, getString(R.string.msg_visualizer_disconnect), disconnect).build())
            .setOngoing(true).build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        val session = runCatching {
            getSystemService(MediaProjectionManager::class.java).getMediaProjection(Activity.RESULT_OK, data)
        }.getOrNull()
        if (session == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        projection = session
        session.registerCallback(projectionCallback, Handler(Looper.getMainLooper()))
        val configuration = AudioPlaybackCaptureConfiguration.Builder(session)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .build()
        val format = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SampleRate).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build()
        activeState.value = true
        scope.launch {
            smartSpaceVisible.collectLatest { visible ->
                if (!visible) return@collectLatest
                while (isActive) {
                    readVisibleAudio(configuration, format)
                    delay(350)
                }
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun readVisibleAudio(
        configuration: AudioPlaybackCaptureConfiguration,
        format: AudioFormat,
    ) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            stopSelf()
            return
        }
        val audio = runCatching {
            val min = AudioRecord.getMinBufferSize(SampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            AudioRecord.Builder().setAudioFormat(format)
                .setBufferSizeInBytes(maxOf(min, SampleSize * 4))
                .setAudioPlaybackCaptureConfig(configuration).build()
        }.getOrNull() ?: return
        val fft = PlaybackFft(SampleSize)
        val spectrum = MusicSpectrum()
        val samples = ShortArray(SampleSize)
        try {
            audio.startRecording()
            var offset = 0
            while (currentCoroutineContext().isActive) {
                val received = audio.read(samples, offset, samples.size - offset, AudioRecord.READ_NON_BLOCKING)
                if (received < 0) break
                offset += received
                if (offset == samples.size) {
                    frameState.value = spectrum.read(fft.convert(samples), SampleRate)
                    offset = 0
                } else if (received == 0) {
                    delay(8)
                }
            }
        } catch (_: IllegalStateException) {
            // The audio route can disappear independently of the approved projection.
        } finally {
            runCatching { audio.stop() }
            audio.release()
            frameState.value = SpectrumFrame()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        projection?.let { session ->
            session.unregisterCallback(projectionCallback)
            session.stop()
        }
        projection = null
        frameState.value = SpectrumFrame()
        activeState.value = false
        super.onDestroy()
    }

    companion object {
        const val ProjectionData = "projection_data"
        private const val StopConnection = "com.vendsar.venos.STOP_PLAYBACK_BEAT"
        private const val Channel = "venos_beats"
        private const val NotificationId = 402
        private const val SampleRate = 44_100
        private const val SampleSize = 2048
        private val frameState = MutableStateFlow(SpectrumFrame())
        private val activeState = MutableStateFlow(false)
        private val smartSpaceVisible = MutableStateFlow(false)

        fun setSmartSpaceVisible(visible: Boolean) {
            smartSpaceVisible.value = visible
        }
        val frame = frameState.asStateFlow()
        val active = activeState.asStateFlow()
    }
}
