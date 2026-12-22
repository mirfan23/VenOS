package com.vendsar.venos.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.vendsar.venos.appearance.LocalLauncherPalette

internal enum class HomeBlock(val label: String) {
    Summary("Ringkasan Smart Space"), Controls("Kontrol Cepat"), Android("Widget Android"), Apps("Kisi aplikasi"),
}

internal fun homeBlocks(raw: String?, androidFirst: Boolean): List<HomeBlock> {
    val defaults = if (androidFirst) {
        listOf(HomeBlock.Android, HomeBlock.Summary, HomeBlock.Controls, HomeBlock.Apps)
    } else HomeBlock.entries.toList()
    val saved = raw?.split('|').orEmpty().mapNotNull { name -> HomeBlock.entries.firstOrNull { it.name == name } }
    return (saved + defaults).distinct()
}

internal fun List<HomeBlock>.placeBlock(source: HomeBlock, target: HomeBlock): List<HomeBlock> {
    val destination = indexOf(target)
    if (source == HomeBlock.Apps || source == target || source !in this || destination < 0) return this
    return toMutableList().apply {
        remove(source)
        add(destination, source)
    }
}

internal sealed interface HomeEditTarget {
    data object Remove : HomeEditTarget
    data class Block(val block: HomeBlock) : HomeEditTarget
    data class Grid(val slot: Int) : HomeEditTarget
    data class Dock(val slot: Int) : HomeEditTarget
    data class Page(val index: Int) : HomeEditTarget
}

internal data class HomeEditMove(
    val source: HomeEditTarget,
    val target: HomeEditTarget?,
    val position: Offset,
    val label: String,
    val origin: Offset = position,
)

@Stable
internal class HomeEditBoard {
    private val positions = mutableMapOf<HomeEditTarget, LayoutCoordinates>()
    private val handles = mutableMapOf<HomeEditTarget, LayoutCoordinates>()
    var edgeDropPage: Int? = null
        set(value) {
            if (field == value) return
            field = value
            drag = drag?.let { it.copy(target = targetAt(it.source, it.position)) }
        }
    var drag by mutableStateOf<HomeEditMove?>(null)
        private set

    fun register(target: HomeEditTarget, coordinates: LayoutCoordinates) {
        positions[target] = coordinates
    }

    fun registerHandle(source: HomeEditTarget, coordinates: LayoutCoordinates) {
        handles[source] = coordinates
    }

    fun update(source: HomeEditTarget, point: Offset, label: String) {
        val position = handles[source]?.takeIf { it.isAttached }?.localToRoot(point) ?: return
        drag = HomeEditMove(
            source, targetAt(source, position), position, label,
            drag?.takeIf { it.source == source }?.origin ?: position,
        )
    }

    private fun targetAt(source: HomeEditTarget, position: Offset): HomeEditTarget? =
        positions[HomeEditTarget.Remove]?.takeIf { it.isAttached && it.boundsInRoot().contains(position) }
            ?.let { HomeEditTarget.Remove }
            ?: edgeDropPage?.let { HomeEditTarget.Page(it) } ?: positions.entries.firstOrNull { (key, coordinates) ->
            key != source &&
                (key::class == source::class || (key is HomeEditTarget.Page && source !is HomeEditTarget.Dock)) &&
                coordinates.isAttached &&
                coordinates.boundsInRoot().contains(position)
        }?.key

    fun clear() { drag = null; edgeDropPage = null }
}

@Composable
internal fun Modifier.homeEditTarget(
    board: HomeEditBoard?,
    target: HomeEditTarget,
    showIdleBorder: Boolean = true,
    empty: Boolean = false,
): Modifier {
    if (board == null) return this
    val destination = board.drag?.target == target
    val source = board.drag?.source == target
    val accent = LocalLauncherPalette.current.accent
    val shape = RoundedCornerShape(13.dp)
    val border by animateColorAsState(
        when {
            destination -> accent
            source -> accent.copy(alpha = .72f)
            showIdleBorder && empty -> Color.White.copy(alpha = .085f)
            showIdleBorder -> Color.White.copy(alpha = .045f)
            else -> Color.Transparent
        },
        label = "Batas area edit",
    )
    val fill by animateColorAsState(
        when {
            destination -> accent.copy(alpha = .22f)
            // Empty cells show as faint rounded squares, as in HyperOS.
            showIdleBorder && empty -> Color.White.copy(alpha = .05f)
            else -> Color.Transparent
        },
        label = "Sorotan tujuan seret",
    )
    return onGloballyPositioned { board.register(target, it) }
        .background(fill, shape)
        .border(if (destination) 2.dp else 1.dp, border, shape)
}

@Composable
internal fun Modifier.homeEditDrag(
    board: HomeEditBoard,
    source: HomeEditTarget,
    label: String,
    onMove: (HomeEditTarget, HomeEditTarget) -> Unit,
): Modifier {
    val haptic = LocalHapticFeedback.current
    val commit by rememberUpdatedState(onMove)
    return onGloballyPositioned { board.registerHandle(source, it) }.pointerInput(board, source, label, haptic) {
        detectDragGestures(
            onDragStart = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
            onDrag = { change, _ ->
                change.consume()
                // Drag and target bounds are both measured in the root, including Studio's scale.
                board.update(source, change.position, label)
            },
            onDragCancel = board::clear,
            onDragEnd = {
                val target = board.drag?.target
                board.clear()
                if (target != null) commit(source, target)
            },
        )
    }
}

@Composable
internal fun Modifier.homeHoldDrag(
    board: HomeEditBoard,
    source: HomeEditTarget,
    label: String,
    onMove: (HomeEditTarget, HomeEditTarget) -> Unit,
    onHold: () -> Unit,
    /** Runs as soon as the press becomes long, while the finger is still down. */
    onPress: () -> Unit = {},
    /** Runs when the held item starts to move. */
    onDragStart: () -> Unit = {},
): Modifier {
    val haptic = LocalHapticFeedback.current
    val commit by rememberUpdatedState(onMove)
    val held by rememberUpdatedState(onHold)
    val pressed by rememberUpdatedState(onPress)
    val dragStarted by rememberUpdatedState(onDragStart)
    return onGloballyPositioned { board.registerHandle(source, it) }.pointerInput(board, source, label, haptic) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val interrupted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                var finger = down
                while (finger.id == down.id && finger.pressed &&
                    (finger.position - down.position).getDistance() <= viewConfiguration.touchSlop
                ) {
                    finger = awaitPointerEvent(PointerEventPass.Initial).changes.singleOrNull()
                        ?: return@withTimeoutOrNull true
                }
                true
            }
            if (interrupted != null) return@awaitEachGesture
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            pressed()
            try {
                var moving = false
                while (true) {
                    val finger = awaitPointerEvent(PointerEventPass.Initial).changes.singleOrNull() ?: break
                    if (finger.id != down.id || finger.isConsumed) break
                    finger.consume()
                    if (!moving && (finger.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        moving = true
                        dragStarted()
                        board.update(source, down.position, label)
                    }
                    if (moving) board.update(source, finger.position, label)
                    if (!finger.pressed) {
                        if (moving) board.drag?.target?.let { commit(source, it) } else held()
                        break
                    }
                }
            } finally {
                board.clear()
            }
        }
    }
}

@Composable
internal fun HomeEditGhost(move: HomeEditMove) {
    val palette = LocalLauncherPalette.current
    Box(
        Modifier.offset { IntOffset((move.position.x + 8.dp.toPx()).roundToInt(), (move.position.y - 34.dp.toPx()).roundToInt()) }
            .background(palette.panel, RoundedCornerShape(14.dp)).padding(horizontal = 10.dp, vertical = 6.dp)
            .semantics { hideFromAccessibility() },
    ) {
        Text(move.label, color = Color.White)
    }
}

internal fun List<String>.swapHomeSlots(source: Int, target: Int): List<String> {
    val item = getOrNull(source) ?: return this
    if (source == target || item == EmptyHomeSlot || target !in 0 until MaxHomeSlots) return this
    val replacement = getOrNull(target) ?: EmptyHomeSlot
    return setHomeSlot(target, item).setHomeSlot(source, replacement)
}
