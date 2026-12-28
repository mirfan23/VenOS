package com.vendsar.venos.home

import androidx.compose.foundation.layout.BoxScope
import com.vendsar.venos.appearance.glassEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.vendsar.venos.appearance.LocalLauncherPalette
import androidx.compose.ui.res.stringResource
import com.vendsar.venos.R
import kotlin.math.roundToInt

/** What Home needs from the layout to resize a folder on one page. */
internal class FolderResizeActions(
    /** The largest span a folder or widget anchored at a slot can take. */
    val maxSpan: (Int) -> FolderSpan,
    /** The smallest span it can take: one cell for a folder, the size its content needs for a widget. */
    val minSpan: (Int) -> FolderSpan = { FolderSpan.Single },
    /** Shows the page as it would be with the folder at a slot resized, or restores it with null. False when it does not fit. */
    val preview: (Int, FolderSpan?) -> Boolean,
    /** Saves the size shown by the preview. */
    val commit: (Int, FolderSpan) -> Unit,
)

/** The size, in cells, closest to [size] pixels, from [min] up to [max]. */
internal fun snappedSpan(
    size: Size, cellWidth: Float, cellHeight: Float, max: FolderSpan, min: FolderSpan = FolderSpan.Single,
): FolderSpan = FolderSpan(
    (size.width / cellWidth).roundToInt().coerceIn(min.width.coerceAtMost(max.width), max.width),
    (size.height / cellHeight).roundToInt().coerceIn(min.height.coerceAtMost(max.height), max.height),
)

/** Where the Home grid sits and how large its cells are, written by the grid as it lays out. */
internal class HomeGridGeometry {
    var coordinates: LayoutCoordinates? = null
    var cellWidth = 0f
    var cellHeight = 0f
    var columns = 1
    var compact = false
    /** The rows the grid draws, which leave out some in landscape. */
    var rows = HomeGridRows(1)

    /** The top-left corner of the cell at [index], in pixels from the grid's corner. */
    fun cellOrigin(index: Int): Offset {
        val columns = columns.coerceAtLeast(1)
        return Offset(cellWidth * (index % columns), cellHeight * rows.top(index / columns))
    }
}

/**
 * A folder being resized with its handle. [size] follows the finger in pixels while [span] is the closest size
 * that fits, which the page previews. After release [size] settles to [span] before the folder returns to the grid.
 */
@Stable
internal class FolderResizeState {
    var anchor by mutableStateOf<Int?>(null)
        private set
    var span by mutableStateOf(FolderSpan.Single)
        private set
    var size by mutableStateOf(Size.Zero)
        private set
    var dragging by mutableStateOf(false)
        private set
    private var start = Size.Zero

    fun begin(anchor: Int, span: FolderSpan, cellWidth: Float, cellHeight: Float) {
        this.anchor = anchor
        this.span = span
        start = Size(cellWidth * span.width, cellHeight * span.height)
        size = start
        dragging = true
    }

    fun follow(
        distance: Offset, cellWidth: Float, cellHeight: Float, max: FolderSpan, min: FolderSpan = FolderSpan.Single,
        fits: (FolderSpan) -> Boolean,
    ) {
        size = Size(
            (start.width + distance.x).coerceIn(cellWidth * (min.width - .25f).coerceAtMost(max.width.toFloat()), cellWidth * max.width),
            (start.height + distance.y).coerceIn(cellHeight * (min.height - .25f).coerceAtMost(max.height.toFloat()), cellHeight * max.height),
        )
        val closest = snappedSpan(size, cellWidth, cellHeight, max, min)
        if (closest != span && fits(closest)) span = closest
    }

    /** Settles to the chosen size, honoring Android's animator duration setting, then hands the folder back. */
    suspend fun settle(cellWidth: Float, cellHeight: Float) {
        dragging = false
        val from = size
        val to = Size(cellWidth * span.width, cellHeight * span.height)
        animate(0f, 1f, animationSpec = tween(220, easing = FastOutSlowInEasing)) { progress, _ ->
            size = Size(from.width + (to.width - from.width) * progress, from.height + (to.height - from.height) * progress)
        }
        anchor = null
    }
}

/**
 * Slides a grid item from the cell it last occupied to [index], so items pushed aside by a growing folder
 * move instead of jumping, and items new to the page grow in. [history] remembers the last slot of each key on this page and the row it was drawn at.
 */
@Composable
internal fun Modifier.slideFromLastCell(key: String, index: Int, geometry: HomeGridGeometry, history: MutableMap<String, Pair<Int, Int>>): Modifier {
    val columns = geometry.columns.coerceAtLeast(1)
    // Where the cell is drawn, which moves without the slot changing when a row is left out or comes back.
    val top = geometry.rows.top(index / columns)
    val start = remember(key, index, top) {
        val (previousIndex, previousTop) = history[key] ?: return@remember Offset.Zero
        if (previousIndex == index && previousTop == top) return@remember Offset.Zero
        Offset(
            (previousIndex % columns - index % columns) * geometry.cellWidth,
            (previousTop - top) * geometry.cellHeight,
        )
    }
    val offset = remember(key, index, top) { Animatable(start, Offset.VectorConverter) }
    LaunchedEffect(offset) {
        if (offset.value != Offset.Zero) offset.animateTo(Offset.Zero, tween(220, easing = FastOutSlowInEasing))
    }
    // An item new to a page already shown, such as an app out of an ungrouped folder, grows in.
    val appear = remember(key) { Animatable(if (history.isNotEmpty() && key !in history) 0f else 1f) }
    LaunchedEffect(appear) {
        if (appear.value < 1f) appear.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
    }
    SideEffect { history[key] = index to top }
    return graphicsLayer {
        translationX = offset.value.x
        translationY = offset.value.y
        alpha = appear.value
        scaleX = .8f + .2f * appear.value
        scaleY = scaleX
    }
}

/** The card of a folder drawn in [box], where its resize handle sits at the bottom-right corner. */
internal fun folderCardRect(box: Rect, single: Boolean, compact: Boolean, density: androidx.compose.ui.unit.Density): Rect =
    with(density) {
        val card = if (single) {
            val side = if (compact) 44.dp else 56.dp
            DpSize(side, side)
        } else folderCardSize(DpSize(box.width.toDp(), box.height.toDp()), compact)
        val labelAndPadding = (if (compact) 22.dp else 30.dp).toPx()
        val tileHeight = card.height.toPx() + labelAndPadding
        val left = box.left + (box.width - card.width.toPx()) / 2
        val top = box.top + (box.height - tileHeight) / 2 + (if (compact) 2.dp else 4.dp).toPx()
        Rect(left, top, left + card.width.toPx(), top + card.height.toPx())
    }

/**
 * Above the blurred Home after a long press on a folder: the folder itself, its Open and Edit menu, and the
 * resize handle at its corner. Dragging the handle resizes the folder; the menu goes away, as in HyperOS.
 * The gesture is read here, on a layer that does not move, so it keeps the finger while the folder grows.
 */
@Composable
internal fun FolderMenuOverlay(
    menuVisible: Boolean,
    card: Rect?,
    resizing: Boolean,
    folderCopy: @Composable () -> Unit,
    folderBox: Rect?,
    openFolder: () -> Unit,
    editFolder: () -> Unit,
    close: () -> Unit,
    beginResize: () -> Unit,
    followResize: (Offset) -> Unit,
    endResize: () -> Unit,
) {
    val density = LocalDensity.current
    val handleReach = with(density) { 30.dp.toPx() }
    val currentCard by rememberUpdatedState(card)
    val currentMenu by rememberUpdatedState(menuVisible)
    val begin by rememberUpdatedState(beginResize)
    val follow by rememberUpdatedState(followResize)
    val end by rememberUpdatedState(endResize)
    val dismiss by rememberUpdatedState(close)
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val corner = currentCard?.bottomRight
                if (currentMenu && corner != null && (down.position - corner).getDistance() <= handleReach) {
                    down.consume()
                    begin()
                    try {
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Initial).changes
                                .firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                            follow(change.position - down.position)
                        }
                    } finally {
                        end()
                    }
                } else {
                    val up = waitForUpOrCancellation(PointerEventPass.Final)
                    if (up != null && !up.isConsumed && currentMenu) dismiss()
                }
            }
        },
    ) {
        val box = folderBox
        if (menuVisible && box != null) {
            Box(
                Modifier.offset { IntOffset(box.left.roundToInt(), box.top.roundToInt()) }
                    .size(with(density) { DpSize(box.width.toDp(), box.height.toDp()) }),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) { folderCopy() }
            FolderMenu(box, card ?: box, openFolder, editFolder)
        }
        if ((menuVisible || resizing) && card != null) ResizeHandle(card.bottomRight)
    }
}

@Composable
private fun FolderMenu(box: Rect, card: Rect, open: () -> Unit, edit: () -> Unit) {
    val palette = LocalLauncherPalette.current
    val density = LocalDensity.current
    val shape = RoundedCornerShape(18.dp)
    val menuHeight = with(density) { 48.dp.toPx() }
    val gap = with(density) { 10.dp.toPx() }
    // Above the card when there is room, otherwise below the folder.
    val y = if (card.top - menuHeight - gap > 0f) card.top - menuHeight - gap else box.bottom + gap
    Row(
        Modifier.offset { IntOffset(card.left.roundToInt(), y.roundToInt()) }
            .clip(shape)
            .background(palette.scrim.copy(alpha = .86f), shape)
            .glassEdge(shape, androidx.compose.foundation.BorderStroke(.5.dp, Color.White.copy(alpha = .16f))),
    ) {
        listOf(stringResource(R.string.home_folder_open) to open, stringResource(R.string.home_folder_edit_short) to edit).forEach { (label, action) ->
            Text(
                label,
                Modifier.clickable(role = Role.Button, onClick = action).padding(horizontal = 18.dp, vertical = 13.dp),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/** A white quarter arc just outside the card's rounded bottom-right corner, the target for resizing. */
@Composable
internal fun ResizeHandle(corner: Offset) {
    val density = LocalDensity.current
    val side = 40.dp
    val resizeLabel = stringResource(R.string.home_folder_resize_handle)
    val sidePx = with(density) { side.toPx() }
    Canvas(
        Modifier.offset { IntOffset((corner.x - sidePx).roundToInt(), (corner.y - sidePx).roundToInt()) }
            .size(side)
            .semantics { contentDescription = resizeLabel },
    ) {
        val cornerRadius = 22.dp.toPx()
        val radius = cornerRadius + 5.dp.toPx()
        // The card corner's center of curvature; the arc runs outside it from the right edge to the bottom edge.
        val center = Offset(size.width - cornerRadius, size.height - cornerRadius)
        drawArc(
            Color.White, startAngle = 0f, sweepAngle = 90f, useCenter = false,
            topLeft = center - Offset(radius, radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(4.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

/**
 * The folder menu as seen from outside the page, so the footer drawn over the pager can blur with Home
 * and close the menu when touched.
 */
@Stable
internal class HomeFolderFocus {
    /** Closes the open folder menu; null while no menu is shown. */
    var dismiss by mutableStateOf<(() -> Unit)?>(null)
}

/** Blurs the footer with the folder menu and turns a touch on it into closing the menu. */
internal fun Modifier.blurredByFolderMenu(blur: () -> Float, dismiss: (() -> Unit)?): Modifier =
    graphicsLayer {
        val radius = 18.dp.toPx() * blur()
        renderEffect = if (radius > .5f) androidx.compose.ui.graphics.BlurEffect(
            radius, radius, androidx.compose.ui.graphics.TileMode.Decal,
        ) else null
    }.then(if (dismiss == null) Modifier else Modifier.pointerInput(dismiss) {
        awaitEachGesture {
            awaitFirstDown(pass = PointerEventPass.Initial).consume()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
            dismiss()
        }
    })

/**
 * Starts a resize when a finger lands on one of [handles], the card corners of the folders in this layout.
 * Read on the grid, which does not move, so the gesture survives the folder leaving its cell while it grows.
 */
@Composable
internal fun Modifier.folderHandles(
    handles: () -> List<Pair<Int, Offset>>,
    begin: (Int) -> Unit,
    follow: (Int, Offset) -> Unit,
    end: (Int) -> Unit,
): Modifier {
    val currentHandles by rememberUpdatedState(handles)
    val currentBegin by rememberUpdatedState(begin)
    val currentFollow by rememberUpdatedState(follow)
    val currentEnd by rememberUpdatedState(end)
    return pointerInput(Unit) {
        val reach = 30.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val index = currentHandles().filter { (_, corner) -> (down.position - corner).getDistance() <= reach }
                .minByOrNull { (_, corner) -> (down.position - corner).getDistance() }?.first ?: return@awaitEachGesture
            down.consume()
            currentBegin(index)
            try {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    if (!change.pressed) break
                    currentFollow(index, change.position - down.position)
                }
            } finally {
                currentEnd(index)
            }
        }
    }
}

/** The ⊖ that ungroups a folder and the arc that resizes it, around its card in a box of [box]. */
@Composable
internal fun BoxScope.FolderEditMarks(box: DpSize, single: Boolean, compact: Boolean, ungroupLabel: String, ungroup: () -> Unit) {
    val density = LocalDensity.current
    val card = with(density) { folderCardRect(Rect(0f, 0f, box.width.toPx(), box.height.toPx()), single, compact, density) }
    Box(Modifier.matchParentSize()) {
        ResizeHandle(card.bottomRight)
        HomeEditRemoveBadge(
            ungroupLabel,
            Modifier.offset { IntOffset((card.left - 16.dp.toPx()).roundToInt(), (card.top - 16.dp.toPx()).roundToInt()) },
            ungroup,
        )
    }
}
