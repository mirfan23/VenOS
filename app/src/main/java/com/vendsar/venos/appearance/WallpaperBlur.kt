package com.vendsar.venos.appearance

import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

/**
 * Blurs the wallpaper behind the launcher window along with [position], in steps, since each change updates the
 * window. Skipped where Android has cross-window blur turned off, such as in battery saver.
 */
@Composable
internal fun WallpaperBlur(position: () -> Float) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val window = LocalActivity.current?.window ?: return
    val maxRadius = with(LocalDensity.current) { 28.dp.roundToPx() }
    var enabled by remember { mutableStateOf(false) }
    DisposableEffect(window) {
        val manager = window.context.getSystemService(WindowManager::class.java)
        val listener = java.util.function.Consumer<Boolean> { enabled = it }
        enabled = manager.isCrossWindowBlurEnabled
        manager.addCrossWindowBlurEnabledListener(listener)
        // Set once up front, so each later step only changes the radius.
        window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        onDispose {
            manager.removeCrossWindowBlurEnabledListener(listener)
            window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply { blurBehindRadius = 0 }
        }
    }
    LaunchedEffect(window, enabled) {
        if (!enabled) return@LaunchedEffect
        snapshotFlow { (position().coerceIn(0f, 1f) * BlurSteps).roundToInt() }.distinctUntilChanged().collect { step ->
            window.attributes = window.attributes.apply { blurBehindRadius = maxRadius * step / BlurSteps }
        }
    }
}

private const val BlurSteps = 8
