package com.vendsar.venos.launcher

import android.content.pm.PackageManager
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal class LauncherIcons(
    private val packages: PackageManager,
    private val launcherApps: LauncherApps? = null,
) {
    private data class Key(val appKey: String, val sourcePath: String, val pixels: Int)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val worker = Dispatchers.IO.limitedParallelism(2)
    private val cache = object : LruCache<Key, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: Key, value: Bitmap) = value.allocationByteCount
    }

    fun cached(app: LauncherApp, pixels: Int): Bitmap? = cache.get(Key(app.key, app.sourcePath, pixels))

    suspend fun load(app: LauncherApp, pixels: Int): Bitmap = withContext(worker) {
        render(app, pixels)
    }

    suspend fun warm(apps: List<LauncherApp>, pixels: Int) = withContext(worker) {
        apps.forEach { app ->
            ensureActive()
            render(app, pixels)
        }
    }

    private fun render(app: LauncherApp, pixels: Int): Bitmap {
        val key = Key(app.key, app.sourcePath, pixels)
        cache.get(key)?.let { return it }
        val drawable = try {
            val badged = if (app.profileSerial != null && app.user != null) {
                runCatching {
                    launcherApps?.getActivityList(app.component.packageName, app.user)
                        ?.firstOrNull { it.componentName == app.component }?.getBadgedIcon(0)
                }.getOrNull()
            } else null
            badged ?: packages.getActivityIcon(app.component)
        } catch (_: PackageManager.NameNotFoundException) {
            packages.defaultActivityIcon
        }
        return drawable.toBitmap(pixels, pixels).also {
            it.prepareToDraw()
            cache.put(key, it)
        }
    }
}
