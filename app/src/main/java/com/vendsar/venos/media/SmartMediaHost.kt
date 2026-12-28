package com.vendsar.venos.media

import com.vendsar.venos.R
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.session.MediaController
import android.service.notification.NotificationListenerService
import android.view.KeyEvent
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vendsar.venos.MediaAccessService
import com.vendsar.venos.VenOSWidget
import kotlinx.coroutines.delay

/**
 * The media shown on Home and in Smart Space: either the session of the chosen music app or an audio file
 * played by VenOS itself ([local]). [follow] polls the active session while the launcher is visible.
 */
@Stable
internal class SmartMediaHost(
    private val context: Context,
    private val open: (Intent) -> Boolean,
    private val notify: (String) -> Unit,
) {
    val local = LocalSmartPlayer(context)

    /** Whether VenOS may read media sessions (notification access). */
    var access by mutableStateOf(false)
        private set
    /** The music app chosen in Smart Space, or null for whichever app plays. */
    var preferredApp by mutableStateOf<String?>(null)
        private set
    var session by mutableStateOf<MediaController?>(null)
        private set
    var remoteTrack by mutableStateOf<SmartTrack?>(null)
        private set

    /** Whether the local audio file is shown instead of a session. */
    val localSelected: Boolean
        get() = preferredApp == null && local.track != null && (local.track?.playing == true || session == null)
    val track: SmartTrack? get() = if (localSelected) local.track else remoteTrack
    val connectedApp: String? get() = session?.packageName.takeUnless { localSelected }

    /** Reads access and the chosen app again. Call when the launcher resumes, since both change in Settings. */
    fun checkAccess() {
        access = context.mediaAccessAllowed()
        preferredApp = context.preferredMediaPackage
        if (access) runCatching {
            NotificationListenerService.requestRebind(ComponentName(context, MediaAccessService::class.java))
        }
    }

    /** Polls the active session every 2 seconds until cancelled. Clears it when not [visible] or without access. */
    suspend fun follow(visible: Boolean) {
        if (!visible || !access) {
            session = null
            remoteTrack = null
            return
        }
        while (true) {
            syncSession()
            delay(2_000)
        }
    }

    private fun syncSession() {
        session = context.activeMediaController()
        remoteTrack = session?.track()
    }

    fun selectApp(packageName: String?) {
        context.preferredMediaPackage = packageName
        preferredApp = packageName
        syncSession()
        VenOSWidget.update(context)
    }

    /** Sends a media key: to the local file, else to the active session, else to Android's media route. */
    fun sendKey(code: Int) {
        if (localSelected) {
            when (code) {
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> local.toggle()
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> local.seekBy(-15_000)
                KeyEvent.KEYCODE_MEDIA_NEXT -> local.seekBy(15_000)
            }
            return
        }
        val active = context.activeMediaController()
        if (active != null) {
            runCatching { active.sendTransportKey(code) }.onFailure { notify(context.getString(R.string.msg_media_control_unavailable)) }
            return
        }
        if (code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
            context.playInactiveMedia()
            return
        }
        if (context.preferredMediaPackage != null) return
        val audio = context.getSystemService(AudioManager::class.java)
        runCatching {
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        }.onFailure { notify(context.getString(R.string.msg_media_control_unavailable)) }
    }

    /** Opens the app behind the active session or the chosen music app. Returns false when there is none. */
    fun openSource(): Boolean {
        val active = context.activeMediaController()
        if (context.musicLaunchIntent(active)?.let(open) == true) return true
        return active?.sessionActivity?.let { runCatching { it.send() }.isSuccess } == true
    }

    fun release() = local.release()
}
