package com.vendsar.venos.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.zIndex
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

/** The parts Home used to stack above its icons, before widgets joined the grid. Read only to move old layouts. */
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

internal sealed interface HomeEditTarget {
    data object Remove : HomeEditTarget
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
    /** Where the dragged item sat when the drag began, in the root. */
    val originBounds: Rect = Rect.Zero,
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
        // While an item is dragged, another item the page previews in its slot must not take over its handle,
        // or the finger would be measured from that item instead of the lifted one.
        if (drag?.source == source && handles[source]?.isAttached == true) return
        handles[source] = coordinates
    }

    fun update(source: HomeEditTarget, point: Offset, label: String) {
        val handle = handles[source]?.takeIf { it.isAttached } ?: return
        val position = handle.localToRoot(point)
        val previous = drag?.takeIf { it.source == source }
        if (previous == null) incomingCell = null
        drag = HomeEditMove(
            source, targetAt(source, position), position, label,
            previous?.origin ?: position,
            previous?.originBounds ?: handle.boundsInRoot(),
        )
    }

    /**
     * The cell where an item dragged to another page lands there, under the finger when it fits, written by
     * that page as it draws the landing place, so the drop and the preview agree.
     */
    var incomingCell: Int? = null

    private fun targetAt(source: HomeEditTarget, position: Offset): HomeEditTarget? =
        positions[HomeEditTarget.Remove]?.takeIf { it.isAttached && it.boundsInRoot().contains(position) }
            ?.let { HomeEditTarget.Remove }
            ?: edgeDropPage?.let { HomeEditTarget.Page(it) } ?: positions.entries.firstOrNull { (key, coordinates) ->
            key != source &&
                (key::class == source::class || (key is HomeEditTarget.Page && source !is HomeEditTarget.Dock)) &&
                coordinates.isAttached &&
                coordinates.boundsInRoot().contains(position)
        }?.key

    /** The drag that just ended, for a drop that needs to know how far the finger went. */
    var lastMove: HomeEditMove? = null
        private set

    fun clear() {
        drag?.let { lastMove = it }
        drag = null
        edgeDropPage = null
    }
}

@Composable
internal fun Modifier.homeEditTarget(
    board: HomeEditBoard?,
    target: HomeEditTarget,
    showIdleBorder: Boolean = true,
    empty: Boolean = false,
    /** False while a widget or large folder moves: its landing box shows where it goes, not single cells. */
    marks: Boolean = true,
): Modifier {
    if (board == null) return this
    val destination = marks && board.drag?.target == target
    val source = marks && board.drag?.source == target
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
internal fun HomeEditGhost(move: HomeEditMove, lifted: Boolean = false) {
    if (lifted) {
        LiftedGhost(move)
        return
    }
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

/**
 * A widget or large folder carried to another page, where the item itself stays behind on its own page:
 * a glass card of its size under the finger, named after it.
 */
@Composable
private fun LiftedGhost(move: HomeEditMove) {
    val palette = LocalLauncherPalette.current
    val density = LocalDensity.current
    val bounds = move.originBounds
    val delta = move.position - move.origin
    Box(
        Modifier.offset { IntOffset((bounds.left + delta.x).roundToInt(), (bounds.top + delta.y).roundToInt()) }
            .size(with(density) { DpSize(bounds.width.toDp(), bounds.height.toDp()) })
            .padding(4.dp)
            .graphicsLayer { scaleX = LiftedScale; scaleY = LiftedScale }
            .background(palette.glass, RoundedCornerShape(20.dp))
            .border(2.dp, palette.accent, RoundedCornerShape(20.dp))
            .semantics { hideFromAccessibility() },
        contentAlignment = Alignment.Center,
    ) {
        Text(move.label, color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * Lifts a widget or large folder off the grid while [board] drags it: it grows a little, casts a shadow and
 * moves with the finger. On release it glides from where the finger left it into its cell, together with
 * the slide of the grid when it moved to another cell.
 */
@Composable
internal fun Modifier.liftedByDrag(board: HomeEditBoard?, source: HomeEditTarget): Modifier {
    val move = board?.drag?.takeIf { it.source == source }
    val dragging = move != null
    val left = remember { arrayOf(Offset.Zero) }
    if (move != null) left[0] = move.position - move.origin
    val settle = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    LaunchedEffect(dragging) {
        if (dragging || left[0] == Offset.Zero) return@LaunchedEffect
        settle.snapTo(left[0])
        left[0] = Offset.Zero
        settle.animateTo(Offset.Zero, tween(260, easing = FastOutSlowInEasing))
    }
    val raise by animateFloatAsState(if (dragging) 1f else 0f, tween(180, easing = FastOutSlowInEasing), label = "Angkat item")
    // Carried to another page, the item would show at the edge of its own page as it follows the finger; a card
    // of its size stands in for it there instead.
    val away = dragging && board?.edgeDropPage != null
    return zIndex(if (dragging || raise > 0f) 3f else 0f).graphicsLayer {
        val offset = when {
            move != null -> move.position - move.origin
            left[0] != Offset.Zero -> left[0]
            else -> settle.value
        }
        translationX = offset.x
        translationY = offset.y
        alpha = if (away) 0f else 1f
        scaleX = 1f + (LiftedScale - 1f) * raise
        scaleY = scaleX
        shadowElevation = 14.dp.toPx() * raise
        shape = RoundedCornerShape(22.dp)
        clip = false
    }
}

private const val LiftedScale = 1.04f
