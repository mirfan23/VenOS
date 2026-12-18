package com.vendsar.venos

import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import com.vendsar.venos.launcher.AppBadgeKey
import com.vendsar.venos.launcher.badgeCounts
import com.vendsar.venos.media.SmartTrack
import com.vendsar.venos.media.MusicListeningHistory
import com.vendsar.venos.media.activeMediaControllers
import com.vendsar.venos.media.track

/** Supplies media access and launcher badge counts without using notification message bodies. */
internal class MediaAccessService : NotificationListenerService() {
    companion object {
        private val counts = kotlinx.coroutines.flow.MutableStateFlow<Map<AppBadgeKey, Int>>(emptyMap())
        val badges: kotlinx.coroutines.flow.StateFlow<Map<AppBadgeKey, Int>> = counts
        private val currentPlayingTrack = kotlinx.coroutines.flow.MutableStateFlow<SmartTrack?>(null)
        val playingTrack: kotlinx.coroutines.flow.StateFlow<SmartTrack?> = currentPlayingTrack
    }

    private fun refreshBadges(ranking: RankingMap = currentRanking) {
        counts.value = runCatching { badgeCounts(activeNotifications.orEmpty(), ranking) }.getOrDefault(emptyMap())
    }

    private val sessionManager get() = getSystemService(MediaSessionManager::class.java)
    private val mediaHandler = Handler(Looper.getMainLooper())
    private val listeningCheckpoint = Runnable { refreshListening(activeMediaControllers()) }
    private val observedSessions = mutableMapOf<MediaSession.Token, MediaController>()
    private val mediaCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = refreshMedia()
        override fun onPlaybackStateChanged(state: PlaybackState?) = refreshMedia()
        override fun onSessionDestroyed() = refreshMedia()
    }
    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { syncSessions(it.orEmpty()) }

    private fun syncSessions(sessions: List<MediaController>) {
        val tokens = sessions.map { it.sessionToken }.toSet()
        for (token in observedSessions.keys.toList() - tokens) {
            observedSessions.remove(token)?.unregisterCallback(mediaCallback)
        }
        for (session in sessions) {
            if (session.sessionToken !in observedSessions) {
                session.registerCallback(mediaCallback, Handler(Looper.getMainLooper()))
                observedSessions[session.sessionToken] = session
            }
        }
        refreshMedia(sessions)
    }

    private fun refreshMedia(sessions: List<MediaController> = activeMediaControllers()) {
        currentPlayingTrack.value = sessions.firstNotNullOfOrNull { it.track()?.takeIf(SmartTrack::playing) }
        refreshListening(sessions)
        VenOSWidget.update(this)
    }

    private fun refreshListening(sessions: List<MediaController>) {
        mediaHandler.removeCallbacks(listeningCheckpoint)
        if (MusicListeningHistory.observeSessions(this, sessions)) {
            mediaHandler.postDelayed(listeningCheckpoint, 20_000)
        }
    }

    override fun onListenerConnected() {
        refreshBadges()
        runCatching {
            sessionManager.addOnActiveSessionsChangedListener(
                sessionsChanged, ComponentName(this, MediaAccessService::class.java), Handler(Looper.getMainLooper()),
            )
        }
        syncSessions(activeMediaControllers())
    }

    private fun clearSessionObservers() {
        mediaHandler.removeCallbacks(listeningCheckpoint)
        MusicListeningHistory.disconnect(this)
        sessionManager.removeOnActiveSessionsChangedListener(sessionsChanged)
        for (session in observedSessions.values) session.unregisterCallback(mediaCallback)
        observedSessions.clear()
        currentPlayingTrack.value = null
    }

    override fun onListenerDisconnected() {
        counts.value = emptyMap()
        clearSessionObservers()
        VenOSWidget.update(this)
    }

    override fun onDestroy() {
        clearSessionObservers()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: android.service.notification.StatusBarNotification?, rankingMap: RankingMap) {
        refreshBadges(rankingMap)
        VenOSWidget.update(this)
    }

    override fun onNotificationRemoved(sbn: android.service.notification.StatusBarNotification?, rankingMap: RankingMap) {
        refreshBadges(rankingMap)
        VenOSWidget.update(this)
    }

    override fun onNotificationRankingUpdate(rankingMap: RankingMap) = refreshBadges(rankingMap)
}
