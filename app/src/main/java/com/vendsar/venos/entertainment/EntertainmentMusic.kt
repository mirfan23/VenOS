package com.vendsar.venos.entertainment

import com.vendsar.venos.R
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vendsar.venos.media.EntertainmentPlayback
import com.vendsar.venos.media.EntertainmentQueueAction
import com.vendsar.venos.media.QueueJump
import com.vendsar.venos.media.YouTubeMusicPackage
import com.vendsar.venos.media.entertainmentPlayback
import com.vendsar.venos.media.playInactiveMedia
import com.vendsar.venos.media.queueJump
import com.vendsar.venos.media.removeEntertainmentQueueItem
import com.vendsar.venos.media.youtubeMusicController
import kotlinx.coroutines.delay

/**
 * The YouTube Music player in Entertainment Mode. [follow] tracks the YouTube Music session while the mode is
 * open; the controls check that the session the user sees is still the one playing before acting on it.
 */
@Stable
internal class EntertainmentMusic(
    private val context: Context,
    private val open: (Intent) -> Boolean,
    private val notify: (String) -> Unit,
) {
    var playback by mutableStateOf<EntertainmentPlayback?>(null)
        private set
    private var controller: MediaController? = null

    /** Follows the YouTube Music session until cancelled: polls every second and listens for its changes. */
    suspend fun follow() {
        var registered: Pair<MediaController, MediaController.Callback>? = null
        try {
            while (true) {
                val latest = context.youtubeMusicController()
                if (latest?.sessionToken != controller?.sessionToken) controller = latest
                val current = controller
                if (registered?.first !== current) {
                    registered?.let { (session, callback) -> session.unregisterCallback(callback) }
                    registered = current?.let { it to callbackFor(it).also(it::registerCallback) }
                }
                refresh(current)
                delay(1_000)
            }
        } finally {
            registered?.let { (session, callback) -> session.unregisterCallback(callback) }
        }
    }

    private fun callbackFor(session: MediaController) = object : MediaController.Callback() {
        private fun update() {
            if (controller?.sessionToken == session.sessionToken) refresh(session)
        }
        override fun onMetadataChanged(metadata: MediaMetadata?) = update()
        override fun onPlaybackStateChanged(state: PlaybackState?) = update()
        override fun onQueueChanged(queue: MutableList<MediaSession.QueueItem>?) = update()
        override fun onSessionDestroyed() {
            if (controller?.sessionToken == session.sessionToken) {
                controller = null
                refresh(null)
            }
        }
    }

    private fun refresh(session: MediaController?) {
        playback = session?.entertainmentPlayback(playback)
    }

    private fun withSession(action: (MediaController, EntertainmentPlayback) -> Boolean) {
        val session = context.youtubeMusicController()
        val completed = session != null && session.sessionToken == playback?.token &&
            runCatching { action(session, session.entertainmentPlayback(playback)) }.getOrDefault(false)
        if (!completed) notify(context.getString(R.string.ent_music_controls_unavailable))
        refresh(context.youtubeMusicController())
    }

    /** Runs a transport [action] such as [PlaybackState.ACTION_PLAY]. Play starts YouTube Music when it is idle. */
    fun control(action: Long) {
        if (action == PlaybackState.ACTION_PLAY && playback == null) {
            context.playInactiveMedia(YouTubeMusicPackage)
            return
        }
        withSession { session, current ->
            if (!current.supports(action)) false
            else {
                when (action) {
                    PlaybackState.ACTION_SKIP_TO_PREVIOUS -> session.transportControls.skipToPrevious()
                    PlaybackState.ACTION_SKIP_TO_NEXT -> session.transportControls.skipToNext()
                    PlaybackState.ACTION_PAUSE -> session.transportControls.pause()
                    PlaybackState.ACTION_PLAY -> session.transportControls.play()
                }
                true
            }
        }
    }

    /** Seeks the item [shown] to [position], unless another item is playing now. */
    fun seek(shown: EntertainmentPlayback, position: Long) = withSession { session, current ->
        val duration = current.durationMs
        if (duration == null || !current.canSeek || shown.token != current.token ||
            shown.itemIdentity != current.itemIdentity
        ) false
        else {
            session.transportControls.seekTo(position.coerceIn(0L, duration))
            true
        }
    }

    fun runQueueAction(shown: EntertainmentQueueAction) = withSession { session, current ->
        val action = session.playbackState?.customActions?.firstOrNull {
            it.action == shown.id && it.name.toString() == shown.name && shown.control.matches(it)
        }
        if (action == null || shown !in current.queueActions) false
        else {
            session.transportControls.sendCustomAction(action, action.extras)
            true
        }
    }

    fun removeQueueItem(shown: EntertainmentPlayback, id: Long) = withSession { session, current ->
        shown.token == current.token && id in current.removableQueueIds &&
            session.removeEntertainmentQueueItem(context, id)
    }

    /**
     * Plays the queue row [id]. The jump is worked out again from the session's queue as it is now, by the row's
     * ID, so tracks that ended or were added since the tap are counted correctly.
     */
    fun selectQueueItem(id: Long) = withSession { session, current ->
        val jump = queueJump(
            session.queue.orEmpty().map { it.queueId }, current.activeQueueId, id,
            canSelect = current.canSelectQueue, canSkipNext = current.supports(PlaybackState.ACTION_SKIP_TO_NEXT),
        )
        when (jump) {
            is QueueJump.Select -> session.transportControls.skipToQueueItem(jump.id)
            is QueueJump.SkipNext -> repeat(jump.count) { session.transportControls.skipToNext() }
            null -> Unit
        }
        jump != null
    }

    fun openApp() = openDestination(null)

    fun search(query: String) = openDestination(
        Uri.parse("https://music.youtube.com/search").buildUpon().appendQueryParameter("q", query).build(),
    )

    fun openLibrary() = openDestination(Uri.parse("https://music.youtube.com/library"))

    private fun openDestination(destination: Uri?) {
        if (destination != null && open(Intent(Intent.ACTION_VIEW, destination).setPackage(YouTubeMusicPackage))) return
        if (destination == null && context.packageManager.getLaunchIntentForPackage(YouTubeMusicPackage)?.let(open) == true) return
        if (open(Intent(Intent.ACTION_VIEW, destination ?: Uri.parse("https://music.youtube.com")))) return
        notify(context.getString(R.string.ent_music_open_failed))
    }
}
