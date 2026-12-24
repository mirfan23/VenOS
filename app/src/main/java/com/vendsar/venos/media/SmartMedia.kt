package com.vendsar.venos.media

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.view.KeyEvent
import android.widget.Toast
import android.support.v4.media.MediaDescriptionCompat
import android.support.v4.media.session.MediaControllerCompat
import android.support.v4.media.session.MediaSessionCompat
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.edit
import com.vendsar.venos.MediaAccessService
import com.vendsar.venos.R
import com.vendsar.venos.entertainment.EntertainmentQueueItem
import com.vendsar.venos.widgetPreferences

internal data class SmartTrack(val title: String, val artist: String?, val playing: Boolean)

internal fun Context.mediaAccessAllowed(): Boolean =
    getSystemService(NotificationManager::class.java)
        .isNotificationListenerAccessGranted(ComponentName(this, MediaAccessService::class.java))

internal var Context.preferredMediaPackage: String?
    get() = widgetPreferences().getString("media_package", null)
    set(value) = widgetPreferences().edit { putString("media_package", value) }

internal fun Context.mediaAppName(packageName: String): String = runCatching {
    packageManager.getApplicationInfo(packageName, 0).loadLabel(packageManager).toString()
}.getOrDefault(packageName)

internal fun Context.activeMediaControllers(): List<MediaController> {
    if (!mediaAccessAllowed()) return emptyList()
    return runCatching {
        getSystemService(MediaSessionManager::class.java)
            .getActiveSessions(ComponentName(this, MediaAccessService::class.java))
    }.getOrDefault(emptyList())
}

internal fun Context.activeMediaController(): MediaController? {
    val preferred = preferredMediaPackage
    val sessions = activeMediaControllers().filter { preferred == null || it.packageName == preferred }
    return sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        ?: sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PAUSED }
        ?: sessions.firstOrNull()
}

internal const val YouTubeMusicPackage = "com.google.android.apps.youtube.music"

internal enum class EntertainmentQueueControl(val actionKeyword: String) {
    Shuffle("shuffle"),
    Repeat("repeat"),
    Clear("clear queue"),
    ;

    fun matches(action: PlaybackState.CustomAction): Boolean =
        if (this == Clear) action.name.toString().trim().equals(actionKeyword, ignoreCase = true)
        else action.action.contains(actionKeyword, ignoreCase = true) ||
            action.name.toString().startsWith("$actionKeyword ", ignoreCase = true)
}

internal data class EntertainmentQueueAction(
    val control: EntertainmentQueueControl,
    val id: String,
    val name: String,
)

internal data class EntertainmentPlayback(
    val token: MediaSession.Token,
    val track: SmartTrack?,
    val artwork: android.graphics.Bitmap?,
    val playing: Boolean,
    val actions: Long,
    val queue: List<EntertainmentQueueItem>,
    val activeQueueId: Long?,
    val mediaId: String?,
    val positionMs: Long?,
    val positionUpdatedAtMs: Long?,
    val playbackSpeed: Float,
    val durationMs: Long?,
    val queueActions: List<EntertainmentQueueAction>,
    val removableQueueIds: Set<Long>,
    val awaitingPosition: Boolean = false,
) {
    fun supports(action: Long): Boolean = actions and action != 0L ||
        (action in listOf(PlaybackState.ACTION_PLAY, PlaybackState.ACTION_PAUSE) &&
            actions and PlaybackState.ACTION_PLAY_PAUSE != 0L)

    val canSelectQueue: Boolean get() = supports(PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM)

    /** Whether tapping the queue row [id] can play it, as [queueJump] decides from this snapshot. */
    fun canPlayQueueItem(id: Long): Boolean = queueJump(
        queue.map(EntertainmentQueueItem::id), activeQueueId, id,
        canSelect = canSelectQueue, canSkipNext = supports(PlaybackState.ACTION_SKIP_TO_NEXT),
    ) != null
    val canSeek: Boolean get() = !awaitingPosition && durationMs != null && supports(PlaybackState.ACTION_SEEK_TO)
    val itemIdentity get() = listOf(mediaId, activeQueueId, track?.title, track?.artist)

    fun positionAt(elapsedRealtimeMs: Long): Long? = positionMs?.takeUnless { awaitingPosition }?.let { position ->
        val elapsed = if (playing && positionUpdatedAtMs != null) {
            (elapsedRealtimeMs - positionUpdatedAtMs).coerceAtLeast(0)
        } else 0L
        (position + elapsed * playbackSpeed.toDouble()).toLong().coerceIn(0L, durationMs ?: Long.MAX_VALUE)
    }
}

/** How to reach a queue row: the session's own selection, or a number of skips forward. */
internal sealed interface QueueJump {
    data class Select(val id: Long) : QueueJump
    data class SkipNext(val count: Int) : QueueJump
}

/** The most skips one tap sends, so a long radio queue cannot start a long burst of tracks. */
internal const val MaxQueueSkips = 50

/**
 * How to play the queue row [target] from [queueIds] while [activeId] plays. A session that offers selection
 * ([canSelect]) selects it. Otherwise a row after the playing one is reached by skipping forward once per row
 * between them: YouTube Music shares only the playing track and those after it, and drops tracks once passed.
 * Returns null for the playing row, a row before it, a row no longer in the queue, or when the playing row is
 * unknown, so a tap never plays a track other than the one tapped.
 */
internal fun queueJump(queueIds: List<Long>, activeId: Long?, target: Long, canSelect: Boolean, canSkipNext: Boolean): QueueJump? {
    if (target < 0 || target == activeId || queueIds.count { it == target } != 1) return null
    if (canSelect) return QueueJump.Select(target)
    if (!canSkipNext || activeId == null || queueIds.count { it == activeId } != 1) return null
    val steps = queueIds.indexOf(target) - queueIds.indexOf(activeId)
    return if (steps in 1..MaxQueueSkips) QueueJump.SkipNext(steps) else null
}

internal fun Context.youtubeMusicController(): MediaController? =
    activeMediaControllers().filter { it.packageName == YouTubeMusicPackage }
        .let { sessions -> sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: sessions.firstOrNull() }

internal fun MediaController.entertainmentPlayback(previous: EntertainmentPlayback? = null): EntertainmentPlayback {
    val state = playbackState
    val media = metadata
    val queueItems = queue.orEmpty()
    val artwork = media?.description?.iconBitmap
    val activeQueueId = state?.activeQueueItemId?.takeIf { it >= 0 }
    val duration = media?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.takeIf { it > 0 }
    val snapshot = EntertainmentPlayback(
        token = sessionToken,
        track = media?.smartTrack(state),
        artwork = artwork,
        playing = state?.state == PlaybackState.STATE_PLAYING,
        actions = state?.actions ?: 0L,
        queue = queueItems.mapNotNull { entry ->
            val description = entry.description
            val title = description.title?.toString()?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            val isCurrent = entry.queueId == activeQueueId
            EntertainmentQueueItem(
                id = entry.queueId,
                title = title,
                artist = description.subtitle?.toString(),
                artwork = description.iconBitmap ?: artwork.takeIf { isCurrent },
                durationMs = description.extras?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.takeIf { it > 0 }
                    ?: duration.takeIf { isCurrent },
            )
        },
        activeQueueId = activeQueueId,
        mediaId = media?.description?.mediaId,
        positionMs = state?.position?.takeIf { it >= 0 },
        positionUpdatedAtMs = state?.lastPositionUpdateTime?.takeIf { it > 0 },
        playbackSpeed = state?.playbackSpeed?.takeIf { it.isFinite() } ?: 0f,
        durationMs = duration,
        removableQueueIds = if (flags and MediaSessionCompat.FLAG_HANDLES_QUEUE_COMMANDS.toLong() != 0L) {
            queueItems.groupBy { it.description.mediaId }.values.mapNotNull { matches ->
                matches.singleOrNull()?.takeIf { it.queueId >= 0 && !it.description.mediaId.isNullOrBlank() }?.queueId
            }.toSet()
        } else emptySet(),
        queueActions = EntertainmentQueueControl.entries.mapNotNull { control ->
            state?.customActions?.firstOrNull(control::matches)?.let {
                EntertainmentQueueAction(control, it.action, it.name.toString())
            }
        },
    )
    // Metadata and position can arrive separately when changing tracks.
    val stalePosition = previous != null && previous.token == snapshot.token &&
        (previous.awaitingPosition || previous.itemIdentity != snapshot.itemIdentity) &&
        previous.positionUpdatedAtMs == snapshot.positionUpdatedAtMs && previous.positionMs == snapshot.positionMs
    return if (stalePosition) snapshot.copy(awaitingPosition = true) else snapshot
}

internal fun MediaController.removeEntertainmentQueueItem(context: Context, id: Long): Boolean {
    val items = queue.orEmpty()
    val item = items.singleOrNull { it.queueId == id } ?: return false
    val mediaId = item.description.mediaId?.takeIf(String::isNotBlank) ?: return false
    if (items.count { it.description.mediaId == mediaId } != 1) return false
    val token = MediaSessionCompat.Token.fromToken(sessionToken) ?: return false
    val controller = MediaControllerCompat(context, token)
    if (controller.flags and MediaSessionCompat.FLAG_HANDLES_QUEUE_COMMANDS.toLong() == 0L) return false
    controller.removeQueueItem(MediaDescriptionCompat.fromMediaDescription(item.description))
    return true
}

internal fun Context.playInactiveMedia(source: String? = preferredMediaPackage) {
    val unavailable = getString(R.string.media_resume_unavailable)
    val error = if (Build.VERSION.SDK_INT < 33 || !mediaAccessAllowed()) unavailable else runCatching {
        val manager = getSystemService(MediaSessionManager::class.java)
        val target = source ?: manager.mediaKeyEventSessionPackageName
        if (target.isBlank()) return@runCatching unavailable

        val active = activeMediaControllers().firstOrNull { it.packageName == target }
        if (active != null) {
            active.transportControls.play()
            return@runCatching null
        }

        // Only Android can wake its last receiver without a session token.
        val route = manager.mediaKeyEventSessionPackageName
        if (route != target) {
            return@runCatching if (route.isBlank()) unavailable else getString(
                R.string.media_resume_other_source, mediaAppName(route), mediaAppName(target),
            )
        }
        val audio = getSystemService(AudioManager::class.java)
        val down = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY)
        audio.dispatchMediaKeyEvent(down)
        if (manager.mediaKeyEventSessionPackageName == target) {
            audio.dispatchMediaKeyEvent(KeyEvent.changeAction(down, KeyEvent.ACTION_UP))
        }
        null
    }.getOrElse { unavailable }
    if (error != null) Toast.makeText(this, error, Toast.LENGTH_LONG).show()
}

internal fun MediaController.sendTransportKey(code: Int) {
    when (code) {
        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> transportControls.skipToPrevious()
        KeyEvent.KEYCODE_MEDIA_NEXT -> transportControls.skipToNext()
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
            if (playbackState?.state == PlaybackState.STATE_PLAYING) transportControls.pause()
            else transportControls.play()
        }
    }
}

internal fun Context.musicLaunchIntent(session: MediaController?): Intent? {
    val source = session?.packageName ?: preferredMediaPackage
    if (source != null) return packageManager.getLaunchIntentForPackage(source)
    val music = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)
    return music.takeIf { it.resolveActivity(packageManager) != null }
}

internal fun Context.installedMusicPackages(): List<String> {
    val music = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC)
    val launchers = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val browser = Intent("android.media.browse.MediaBrowserService")
    return buildSet {
        for (activity in packageManager.queryIntentActivities(music, 0)) add(activity.activityInfo.packageName)
        for (service in packageManager.queryIntentServices(browser, 0)) add(service.serviceInfo.packageName)
        for (activity in packageManager.queryIntentActivities(launchers, 0)) {
            val app = activity.activityInfo.applicationInfo
            if (app.category == ApplicationInfo.CATEGORY_AUDIO) add(app.packageName)
        }
        // Some releases omit music intent filters and do not declare an audio category.
        add("com.google.android.apps.youtube.music")
        add("com.spotify.music")
        for (session in activeMediaControllers()) add(session.packageName)
    }.filter { packageManager.getLaunchIntentForPackage(it) != null }
        .sortedBy { mediaAppName(it).lowercase() }
}

internal fun MediaController.track(): SmartTrack? = metadata?.smartTrack(playbackState)

private fun MediaMetadata.smartTrack(state: PlaybackState?): SmartTrack? {
    val title = description.title?.toString()?.takeIf(String::isNotBlank)
        ?: getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf(String::isNotBlank)
        ?: return null
    val artist = getString(MediaMetadata.METADATA_KEY_ARTIST) ?: description.subtitle?.toString()
    return SmartTrack(title, artist, state?.state == PlaybackState.STATE_PLAYING)
}

internal class LocalSmartPlayer(private val context: Context) {
    private val preferences = context.getSharedPreferences("smart_media", Context.MODE_PRIVATE)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { change -> if (change < 0) pause() }
        .build()
    private var player: MediaPlayer? = null
    var audioSessionId by mutableStateOf(0)
        private set
    private var ready = false
    private var preparing = false
    var track by mutableStateOf(preferences.getString("title", null)?.let { SmartTrack(it, null, false) })
        private set

    fun pick(uri: Uri) {
        val title = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull()?.takeIf(String::isNotBlank) ?: "Audio lokal"
        val previous = preferences.getString("uri", null)
        release()
        preferences.edit { putString("uri", uri.toString()); putString("title", title) }
        if (previous != null && previous != uri.toString()) {
            runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(previous), android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        track = SmartTrack(title, null, false)
        play()
    }

    fun clear() {
        val uri = preferences.getString("uri", null)
        release()
        preferences.edit { clear() }
        track = null
        if (uri != null) {
            runCatching {
                context.contentResolver.releasePersistableUriPermission(
                    Uri.parse(uri), android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }
    }

    fun toggle(): Boolean {
        if (track == null) return false
        if (track?.playing == true) pause() else play()
        return true
    }

    fun seekBy(duration: Int) {
        if (ready) player?.let { it.seekTo((it.currentPosition + duration).coerceIn(0, it.duration.coerceAtLeast(0))) }
    }

    private fun play() {
        if (player != null && !ready) return
        if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            Toast.makeText(context, "Perangkat belum mengizinkan pemutaran audio.", Toast.LENGTH_SHORT).show()
            return
        }
        if (ready) {
            player?.start()
            track = track?.copy(playing = true)
            return
        }
        val uri = preferences.getString("uri", null) ?: return
        val next = MediaPlayer()
        player = next
        preparing = true
        runCatching {
            next.setAudioAttributes(attributes)
            next.setDataSource(context, Uri.parse(uri))
            next.setOnPreparedListener {
                ready = true
                audioSessionId = it.audioSessionId
                if (preparing) {
                    it.start()
                    track = track?.copy(playing = true)
                }
                preparing = false
            }
            next.setOnCompletionListener {
                it.seekTo(0)
                track = track?.copy(playing = false)
                audio.abandonAudioFocusRequest(focus)
            }
            next.setOnErrorListener { _, _, _ ->
                audioFailed()
                true
            }
            next.prepareAsync()
        }.onFailure { audioFailed() }
    }

    private fun audioFailed() {
        release()
        Toast.makeText(context, "Audio tidak dapat diputar. Pilih file audio lagi.", Toast.LENGTH_SHORT).show()
    }

    fun pause() {
        if (ready && player?.isPlaying == true) player?.pause()
        preparing = false
        track = track?.copy(playing = false)
        audio.abandonAudioFocusRequest(focus)
    }

    fun release() {
        player?.release()
        player = null
        audioSessionId = 0
        ready = false
        preparing = false
        track = track?.copy(playing = false)
        audio.abandonAudioFocusRequest(focus)
    }
}
