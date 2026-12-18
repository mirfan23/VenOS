package com.vendsar.venos.media

import android.content.Context
import android.content.pm.ApplicationInfo
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.SystemClock
import android.util.AtomicFile
import android.util.Log
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.Executors
import org.json.JSONArray
import org.json.JSONException

private val musicPackages = setOf(
    YouTubeMusicPackage, "com.spotify.music", "com.apple.android.music",
    "com.soundcloud.android", "deezer.android.app", "com.aspiro.tidal",
    "com.amazon.mp3", "com.gaana", "com.tencent.ibg.joox", "com.rhmsoft.pulsar",
)

internal fun isMusicStatsPackage(packageName: String, category: Int) =
    packageName in musicPackages || category == ApplicationInfo.CATEGORY_AUDIO

internal data class MusicListeningSlice(
    val playId: String,
    val packageName: String,
    val title: String?,
    val artist: String?,
    val start: Long,
    val end: Long,
)

internal object MusicListeningHistory {
    private data class MediaItem(val packageName: String, val mediaId: String?, val title: String?, val artist: String?)
    private data class Observation(val item: MediaItem, val playing: Boolean)
    private data class Active(val item: MediaItem, val playId: String, val wallStart: Long, val elapsedStart: Long)

    private val worker = Executors.newSingleThreadExecutor()
    private var active: Active? = null
    private var lastItem: MediaItem? = null
    private var playId: String? = null
    private var identity: MediaSession.Token? = null

    @Suppress("DEPRECATION")
    fun observeSessions(context: Context, sessions: List<MediaController>): Boolean {
        val eligible = sessions.filter { session ->
            val category = runCatching { context.packageManager.getApplicationInfo(session.packageName, 0).category }
                .getOrDefault(ApplicationInfo.CATEGORY_UNDEFINED)
            isMusicStatsPackage(session.packageName, category)
        }
        val controller = eligible.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: eligible.firstOrNull { it.packageName == lastObservedPackage }
        val state = controller?.playbackState?.state
        val observation = controller?.takeIf { state != PlaybackState.STATE_STOPPED && state != PlaybackState.STATE_ERROR }
            ?.let {
                val metadata = it.metadata
                val track = it.track()
                Observation(
                    MediaItem(it.packageName, metadata?.getString(MediaMetadata.METADATA_KEY_MEDIA_ID), track?.title, track?.artist),
                    state == PlaybackState.STATE_PLAYING,
                )
            }
        val sessionId = controller?.sessionToken
        lastObservedPackage = observation?.item?.packageName
        update(context, observation, sessionId)
        return observation?.playing == true
    }

    // Session callbacks and checkpoints both run on the notification listener's main thread.
    private var lastObservedPackage: String? = null

    fun disconnect(context: Context) {
        lastObservedPackage = null
        update(context, null, null)
    }

    private fun update(context: Context, observation: Observation?, sessionId: MediaSession.Token?) {
        val now = System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtime()
        val app = context.applicationContext
        worker.execute {
            val current = active
            var item = observation?.item
            if (item != null && item.title == null && identity == sessionId && lastItem?.packageName == item.packageName) {
                item = lastItem
            }
            val changed = item != lastItem || sessionId != identity
            val elapsedDuration = current?.let { elapsed - it.elapsedStart } ?: 0L
            val adjustedEnd = current?.let { it.wallStart + elapsedDuration } ?: now
            val clockChanged = kotlin.math.abs(adjustedEnd - now) > 5_000
            if (changed || observation?.playing != true || clockChanged) active = null
            if (changed) {
                lastItem = item
                identity = sessionId
                playId = null
            }
            if (active == null && observation?.playing == true && item != null) {
                val id = playId ?: UUID.randomUUID().toString().also { playId = it }
                active = Active(item, id, now, elapsed)
            }
            if (current != null && elapsedDuration > 0) {
                val slice = MusicListeningSlice(
                    current.playId, current.item.packageName, current.item.title, current.item.artist,
                    current.wallStart, adjustedEnd,
                )
                runCatching { store(app, slice, now) }.onFailure { Log.w("MusicListeningHistory", "Could not store listening time", it) }
            }
        }
    }

    @Synchronized
    fun read(context: Context): List<MusicListeningSlice> = read(file(context))

    @Synchronized
    private fun store(context: Context, slice: MusicListeningSlice, now: Long) {
        val file = file(context)
        val zone = ZoneId.systemDefault()
        val cutoff = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            .minusDays(29).atStartOfDay(zone).toInstant().toEpochMilli()
        val previous = read(file).filter { it.end > cutoff && (it.start != slice.start || it.playId != slice.playId) }
        val rows = JSONArray()
        for (entry in previous + slice) {
            rows.put(JSONArray().put(entry.playId).put(entry.packageName).put(entry.title ?: "")
                .put(entry.artist ?: "").put(entry.start).put(entry.end))
        }
        val output = file.startWrite()
        try {
            output.write(rows.toString().encodeToByteArray())
            file.finishWrite(output)
        } catch (error: IOException) {
            file.failWrite(output)
            throw error
        }
    }

    private fun file(context: Context) = AtomicFile(File(context.noBackupFilesDir, "music-listening.json"))

    private fun read(file: AtomicFile): List<MusicListeningSlice> = try {
        val rows = JSONArray(file.readFully().decodeToString())
        (0 until rows.length()).mapNotNull { index ->
            val row = rows.optJSONArray(index) ?: return@mapNotNull null
            val start = row.optLong(4)
            val end = row.optLong(5)
            if (start <= 0 || end <= start) return@mapNotNull null
            MusicListeningSlice(row.getString(0), row.getString(1), row.optString(2).takeIf(String::isNotBlank),
                row.optString(3).takeIf(String::isNotBlank), start, end)
        }
    } catch (_: FileNotFoundException) {
        emptyList()
    } catch (_: JSONException) {
        emptyList()
    }
}
