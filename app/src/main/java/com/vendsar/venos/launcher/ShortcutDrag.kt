package com.vendsar.venos.launcher

import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.vendsar.venos.home.EmptyHomeSlot
import com.vendsar.venos.home.HomeFolder
import com.vendsar.venos.home.gridPlacement
import com.vendsar.venos.home.homeSlotCount
import com.vendsar.venos.home.HomeWidget
import com.vendsar.venos.home.isHomeWidgetKey
import com.vendsar.venos.home.shownOnHome

internal data class ShortcutDrag(val app: LauncherApp, val position: Offset)

@Composable
internal fun Modifier.dragShortcut(
    app: LauncherApp,
    update: (ShortcutDrag?) -> Unit,
    finish: (ShortcutDrag) -> Unit,
    options: () -> Unit,
    tap: () -> Unit,
): Modifier {
    val haptic = LocalHapticFeedback.current
    val currentUpdate by rememberUpdatedState(update)
    val currentFinish by rememberUpdatedState(finish)
    val currentOptions by rememberUpdatedState(options)
    val currentTap by rememberUpdatedState(tap)
    val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    return onGloballyPositioned { coordinates[0] = it }.pointerInput(app.key, haptic) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val quick = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                TapRelease(waitForUpOrCancellation())
            }
            if (quick != null) {
                quick.change?.let {
                    it.consume()
                    currentTap()
                }
            } else {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                var active: ShortcutDrag? = null
                val completed = drag(down.id) { change ->
                    change.consume()
                    val position = coordinates[0]?.takeIf { it.isAttached }?.localToRoot(change.position)
                    if (position != null && (active != null ||
                            (change.position - down.position).getDistance() >= 8.dp.toPx())
                    ) {
                        val next = ShortcutDrag(app, position)
                        active = next
                        currentUpdate(next)
                    }
                }
                if (completed) {
                    val drop = active
                    if (drop == null) currentOptions() else currentFinish(drop)
                }
                currentUpdate(null)
            }
        }
    }
}

private data class TapRelease(val change: PointerInputChange?)

internal fun previewSlot(
    drag: ShortcutDrag,
    bounds: Rect,
    columns: Int,
    rows: Int,
    savedKeys: List<String>,
    folders: Map<String, HomeFolder> = emptyMap(),
    widgets: Map<String, HomeWidget> = emptyMap(),
    isApp: (String) -> Boolean = { true },
): Int? {
    if (bounds.width <= 0f || bounds.height <= 0f) return null
    // A cell left by an app since removed looks empty, so it is a free place, not an app to make a folder with.
    val keys = savedKeys.map { key -> key.takeIf { shownOnHome(it, folders, isApp) } ?: EmptyHomeSlot }
    val capacity = homeSlotCount(columns, rows)
    val x = ((drag.position.x - bounds.left) / bounds.width * columns).coerceIn(0f, columns.toFloat())
    val y = ((drag.position.y - bounds.top) / bounds.height * rows).coerceIn(0f, rows.toFloat())
    val column = x.toInt().coerceIn(0, columns - 1)
    val row = y.toInt().coerceIn(0, rows - 1)
    val underFinger = row * columns + column
    val placement = keys.gridPlacement(columns, rows, folders, widgets)
    // A large folder takes the app anywhere over it; a widget takes none, so the app goes to the closest free cell.
    val anchorUnder = (if (underFinger in placement.anchors) underFinger else placement.coveredAnchor(underFinger))
        ?.takeUnless { keys.getOrNull(it)?.let(::isHomeWidgetKey) == true }
    if (bounds.contains(drag.position) && anchorUnder != null) return anchorUnder
    val key = keys.getOrNull(underFinger)
    if (underFinger < capacity && key != null && key != EmptyHomeSlot && !isHomeWidgetKey(key) &&
        kotlin.math.abs(x - (column + .5f)) <= .32f && kotlin.math.abs(y - (row + .5f)) <= .36f
    ) return underFinger
    return (0 until capacity)
        .filter { placement.isFree(it) || keys.getOrNull(it) == drag.app.key }
        .minByOrNull {
            val dx = x - (it % columns + .5f)
            val dy = y - (it / columns + .5f)
            dx * dx + dy * dy
        }
}

@Composable
internal fun ShortcutDragIcon(drag: ShortcutDrag, icons: LauncherIcons) {
    AppTile(
        drag.app, icons,
        Modifier.offset {
            IntOffset((drag.position.x - 48.dp.toPx()).roundToInt(), (drag.position.y - 60.dp.toPx()).roundToInt())
        }.width(96.dp).semantics { hideFromAccessibility() },
        launch = {},
        framed = true,
    )
}
