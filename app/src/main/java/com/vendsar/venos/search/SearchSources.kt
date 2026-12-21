package com.vendsar.venos.search

import android.Manifest
import android.annotation.SuppressLint
import android.app.SearchManager
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Size
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A photo, video, or audio file found by name. Documents are outside the media permission. */
internal data class FileResult(
    val uri: Uri,
    val name: String,
    val mime: String?,
    val size: Long,
    val folder: String?,
    val visual: Boolean,
)

/** The runtime permissions that let the search read media file names on this Android version. */
@SuppressLint("InlinedApi") // Each branch only names permissions that exist on its Android versions.
internal fun fileSearchPermissions(sdk: Int = Build.VERSION.SDK_INT): Array<String> = when {
    sdk >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
    )
    sdk >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO,
    )
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

/** True when any media permission is granted, including access to only the photos the user selected. */
internal fun hasFileAccess(context: Context): Boolean = fileSearchPermissions().any {
    ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
}

/** Media files whose name contains [query], newest first. Empty without permission or on any error. */
internal suspend fun searchFiles(resolver: ContentResolver, query: String, limit: Int = 8): List<FileResult> =
    withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.RELATIVE_PATH,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
        )
        val arguments = Bundle().apply {
            putString(
                ContentResolver.QUERY_ARG_SQL_SELECTION,
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ? ESCAPE '\\' AND " +
                    "${MediaStore.Files.FileColumns.MEDIA_TYPE} != ${MediaStore.Files.FileColumns.MEDIA_TYPE_NONE}",
            )
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(likePattern(query)))
            putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(MediaStore.Files.FileColumns.DATE_MODIFIED))
            putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
            putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
        }
        runCatching {
            resolver.query(collection, projection, arguments, null)?.use { cursor ->
                val id = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val name = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val mime = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
                val bytes = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val folder = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.RELATIVE_PATH)
                val type = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
                buildList {
                    while (cursor.moveToNext() && size < limit) {
                        val mediaType = cursor.getInt(type)
                        val base = when (mediaType) {
                            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                            MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                            else -> collection
                        }
                        add(
                            FileResult(
                                uri = ContentUris.withAppendedId(base, cursor.getLong(id)),
                                name = cursor.getString(name).orEmpty(),
                                mime = cursor.getString(mime),
                                size = cursor.getLong(bytes),
                                folder = cursor.getString(folder)?.trimEnd('/'),
                                visual = mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE ||
                                    mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO,
                            ),
                        )
                    }
                }
            }.orEmpty()
        }.getOrDefault(emptyList())
    }

internal suspend fun fileThumbnail(resolver: ContentResolver, file: FileResult, pixels: Int): Bitmap? =
    if (!file.visual) null else withContext(Dispatchers.IO) {
        runCatching { resolver.loadThumbnail(file.uri, Size(pixels, pixels), null) }.getOrNull()
    }

internal fun openFileIntent(file: FileResult): Intent = Intent(Intent.ACTION_VIEW)
    .setDataAndType(file.uri, file.mime ?: "*/*")
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)

/** Apps that can search inside themselves. [packageName] is null for the web, which is always offered. */
internal enum class AppSearchTarget(val packageName: String?) {
    Web(null),
    PlayStore("com.android.vending"),
    YouTube("com.google.android.youtube"),
    Maps("com.google.android.apps.maps"),
    Spotify("com.spotify.music"),
    ;

    /** The intents to try in order. Nothing is sent anywhere until the user taps this target. */
    fun intents(query: String): List<Intent> {
        val text = query.trim()
        val encoded = Uri.encode(text)
        return when (this) {
            Web -> listOf(
                Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, text),
                Intent(Intent.ACTION_VIEW, "https://www.google.com/search?q=$encoded".toUri()),
            )
            PlayStore -> listOf(
                Intent(Intent.ACTION_VIEW, "market://search?q=$encoded&c=apps".toUri()).setPackage(packageName),
            )
            YouTube -> listOf(
                Intent(Intent.ACTION_SEARCH).setPackage(packageName).putExtra(SearchManager.QUERY, text),
                Intent(Intent.ACTION_VIEW, "https://www.youtube.com/results?search_query=$encoded".toUri()).setPackage(packageName),
            )
            Maps -> listOf(
                Intent(Intent.ACTION_VIEW, "geo:0,0?q=$encoded".toUri()).setPackage(packageName),
            )
            Spotify -> listOf(
                Intent(Intent.ACTION_VIEW, "spotify:search:$encoded".toUri()).setPackage(packageName),
            )
        }.map { it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    }
}

/** Starts the first of [intents] that an installed app accepts. */
internal fun startFirst(context: Context, intents: List<Intent>): Boolean =
    intents.any { intent -> runCatching { context.startActivity(intent) }.isSuccess }
