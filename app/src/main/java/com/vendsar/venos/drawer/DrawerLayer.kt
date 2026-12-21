package com.vendsar.venos.drawer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.launcher.LauncherIcons
import com.vendsar.venos.launcher.ShortcutDrag

/**
 * The app drawer as a launcher layer. It follows [motion] from the bottom or, for an edge swipe, from the side,
 * and opens as far as [previewPosition] while Studio previews it. Only the drawing moves, so the list keeps
 * stable touch coordinates during the gesture.
 */
@Composable
internal fun DrawerLayer(
    motion: DrawerMotion,
    previewPosition: () -> Float,
    open: Boolean,
    settings: DrawerSettings,
    apps: List<LauncherApp>,
    appsLoaded: Boolean,
    dock: List<LauncherApp>,
    icons: LauncherIcons,
    grid: List<LauncherApp>,
    gridFull: Boolean,
    dragging: Boolean,
    close: () -> Unit,
    onRelease: (position: Float, velocity: Float) -> Unit,
    launch: (LauncherApp) -> Unit,
    toggleGrid: (LauncherApp) -> Unit,
    toggleFavorite: (LauncherApp) -> Unit,
    updateDrag: (ShortcutDrag?) -> Unit,
    finishDrag: (ShortcutDrag) -> Unit,
    pickAppWidget: (LauncherApp) -> Unit,
    canPickAppWidget: (LauncherApp) -> Boolean,
    openEntertainment: () -> Unit,
) {
    // Gesture callbacks can outlive a composition; they settle toward the current screen.
    val currentlyOpen by rememberUpdatedState(open)
    Box(
        Modifier.fillMaxSize()
            .drawWithContent {
                val offset = motion.contentOffset(size.width, size.height, previewPosition())
                translate(left = offset.x, top = offset.y) { this@drawWithContent.drawContent() }
            }
            .then(if (!open) Modifier.semantics { hideFromAccessibility() } else Modifier),
    ) {
        AppDrawer(
            pickAppWidget = pickAppWidget,
            canPickAppWidget = canPickAppWidget,
            openEntertainment = openEntertainment,
            apps = apps,
            appsLoaded = appsLoaded,
            groupAllApps = settings.groupAllApps,
            folderSettings = settings.folders,
            updateFolders = settings::updateFolders,
            setGroupAllApps = settings::changeGroupAllApps,
            dock = dock,
            icons = icons,
            close = close,
            opacity = settings.opacity,
            shortUpCloses = settings.shortUpCloses,
            onCloseProgress = { distance ->
                if (distance != null) motion.dragVertically(1f - distance) else motion.endVertical(currentlyOpen)
            },
            onRelease = onRelease,
            onEdgeCloseProgress = { distance ->
                if (distance != null) motion.dragFromEdge(distance) else motion.endEdge(currentlyOpen)
            },
            launch = launch,
            grid = grid,
            gridFull = gridFull,
            dragging = dragging,
            updateDrag = updateDrag,
            finishDrag = finishDrag,
            toggleGrid = toggleGrid,
            toggleFavorite = toggleFavorite,
        )
    }
}
