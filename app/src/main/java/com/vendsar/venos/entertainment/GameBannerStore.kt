package com.vendsar.venos.entertainment

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.SystemClock
import android.util.AtomicFile
import androidx.compose.runtime.mutableStateMapOf
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.URI
import java.nio.ByteBuffer
import java.security.MessageDigest
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.net.ssl.HttpsURLConnection

internal class GameBannerStore(private val context: Context) {
    private val automatic = File(context.cacheDir, "game-banners")
    private val overrides = File(context.noBackupFilesDir, "game-banners")
    private val revision = mutableStateMapOf<String, Int>()
    private val automaticLock = Mutex()

    fun revision(packageName: String): Int = revision[packageName] ?: 0

    suspend fun load(packageName: String, fetch: Boolean, bundled: Boolean): Bitmap? =
        withContext(Dispatchers.IO) {
            val name = key(packageName)
            readBanner(overrides, name)?.let { return@withContext it }
            if (bundled) return@withContext null
            readBanner(automatic, name)?.let { return@withContext it }
            if (!fetch) return@withContext null
            automaticLock.withLock {
                readBanner(automatic, name)?.let { return@withLock it }
                val listing = playListing(packageName) ?: return@withLock null
                val retry = File(automatic, "$name.retry")
                val now = System.currentTimeMillis()
                if (retry.lastModified() > now) return@withLock null
                val image = try {
                    loadLink(listing, automatic = true)
                } catch (_: IOException) {
                    postpone(retry, now + 60_000)
                    return@withLock null
                }
                ensureActive()
                if (image == null) {
                    postpone(retry, now + 6 * 60 * 60_000)
                } else {
                    if (saveBanner(automatic, name, image)) {
                        retry.delete()
                        val cacheLimit = 60
                        automatic.listFiles().orEmpty().filter { it.name.endsWith(".jpg") }
                            .sortedByDescending(File::lastModified).drop(cacheLimit).forEach { it.delete() }
                    }
                }
                image
            }
        }

    suspend fun hasOverride(packageName: String): Boolean = withContext(Dispatchers.IO) {
        File(overrides, "${key(packageName)}.jpg").exists()
    }

    suspend fun setLink(packageName: String, link: URI): Boolean = setOverride(packageName) {
        loadLink(link, automatic = false)
    }

    suspend fun setPhoto(packageName: String, uri: Uri): Boolean = setOverride(packageName) {
        decode(ImageDecoder.createSource(context.contentResolver, uri), landscape = false)
    }

    suspend fun reset(packageName: String): Boolean {
        val removed = withContext(Dispatchers.IO) {
            val file = File(overrides, "${key(packageName)}.jpg")
            !file.exists() || file.delete()
        }
        if (removed) revision[packageName] = revision(packageName) + 1
        return removed
    }

    private suspend fun setOverride(packageName: String, load: () -> Bitmap?): Boolean {
        val stored = withContext(Dispatchers.IO) {
            val image = try {
                load()
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) {
                null
            } ?: return@withContext false
            ensureActive()
            saveBanner(overrides, key(packageName), image)
        }
        if (stored) revision[packageName] = revision(packageName) + 1
        return stored
    }

    private fun loadLink(reference: URI, automatic: Boolean): Bitmap? {
        val started = SystemClock.elapsedRealtime()
        val play = reference.isPlayListing()
        val address = if (play) reference.canonicalPlayListing() ?: return null else reference
        val response = download(address, allowPlayOnly = play || automatic) ?: return null
        if (!response.type.contains("html") && !play) {
            decode(ImageDecoder.createSource(ByteBuffer.wrap(response.bytes)), landscape = automatic)?.let { return it }
        }
        if (response.type.startsWith("image/")) return null
        for (image in bannerImageLinks(response.bytes.toString(Charsets.UTF_8), response.address, play)) {
            if (SystemClock.elapsedRealtime() - started > 14_000) break
            val preview = image.playBannerPreview()?.takeIf { play }?.let { download(it, allowPlayOnly = true) }
            if (preview != null) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(preview.bytes, 0, preview.bytes.size, bounds)
                if (bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outWidth < 1.25 * bounds.outHeight) continue
            }
            val data = download(image, allowPlayOnly = play) ?: continue
            decode(ImageDecoder.createSource(ByteBuffer.wrap(data.bytes)), landscape = play)?.let { return it }
        }
        return null
    }

    private data class Response(val address: URI, val type: String, val bytes: ByteArray)

    private fun download(link: URI, allowPlayOnly: Boolean): Response? {
        var address = link
        repeat(4) {
            if (allowPlayOnly && !address.isPlayListing() && !address.isPlayBannerImage()) return null
            val connection = address.toURL().openConnection() as HttpsURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 4_000
                connection.readTimeout = 5_000
                connection.setRequestProperty("Accept", "text/html,image/*;q=0.9,*/*;q=0.1")
                val status = connection.responseCode
                if (status in 300..399) {
                    val target = connection.getHeaderField("Location") ?: return null
                    val redirect = runCatching { address.resolve(target) }.getOrNull() ?: return null
                    address = httpsBannerLink(redirect.toString()) ?: return null
                    return@repeat
                }
                if (status == 429 || status >= 500) throw IOException("Image source temporarily unavailable")
                if (status !in 200..299) return null
                val type = connection.contentType.orEmpty().lowercase()
                val limit = if (type.contains("html")) 5 * 1024 * 1024 else 10 * 1024 * 1024
                if (connection.contentLengthLong > limit) return null
                val output = ByteArrayOutputStream()
                connection.inputStream.use { input ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (output.size() > limit - count) return null
                        output.write(buffer, 0, count)
                    }
                }
                return Response(address, type, output.toByteArray())
            } finally {
                connection.disconnect()
            }
        }
        return null
    }

    private fun decode(source: ImageDecoder.Source, landscape: Boolean): Bitmap? = try {
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val (width, height) = info.size.let { it.width to it.height }
            if (landscape && (width < 400 || width < 1.25 * height)) throw IOException("Not landscape artwork")
            val factor = minOf(1.0, 1200.0 / maxOf(width, height))
            decoder.setTargetSize((width * factor).roundToInt().coerceAtLeast(1), (height * factor).roundToInt().coerceAtLeast(1))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }.also(Bitmap::prepareToDraw)
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun readBanner(directory: File, name: String): Bitmap? {
        val file = File(directory, "$name.jpg")
        if (!file.isFile) return null
        return decode(ImageDecoder.createSource(file), landscape = false)
    }

    private fun saveBanner(directory: File, name: String, image: Bitmap): Boolean {
        val file = AtomicFile(File(directory, "$name.jpg"))
        val stream = try {
            file.startWrite()
        } catch (_: IOException) {
            return false
        }
        return try {
            val success = image.compress(Bitmap.CompressFormat.JPEG, 85, stream)
            if (success) file.finishWrite(stream) else file.failWrite(stream)
            success
        } catch (_: IOException) {
            file.failWrite(stream)
            false
        }
    }

    private fun postpone(file: File, until: Long) {
        runCatching {
            file.parentFile?.mkdirs()
            file.createNewFile()
            file.setLastModified(until)
        }
    }

    private fun key(packageName: String): String = MessageDigest.getInstance("SHA-256")
        .digest(packageName.toByteArray()).joinToString("") { "%02x".format(it) }
}
