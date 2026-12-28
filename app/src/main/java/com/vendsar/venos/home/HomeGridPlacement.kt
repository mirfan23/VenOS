package com.vendsar.venos.home

import kotlin.math.abs

internal val HomeFolder.isWide: Boolean get() = !span.isSingle

/** The cells a [span] covers from its top-left [anchor], or none when it would leave the grid. */
internal fun spanCells(anchor: Int, span: FolderSpan, columns: Int, capacity: Int): Set<Int> {
    if (anchor < 0 || span.width < 1 || span.height < 1 || anchor % columns + span.width > columns) return emptySet()
    val cells = (0 until span.height).flatMap { row -> (0 until span.width).map { column -> anchor + row * columns + column } }
    return if (cells.any { it >= capacity }) emptySet() else cells.toSet()
}

/** The largest span a folder anchored at [anchor] can take on a grid of [columns] by [capacity] cells. */
internal fun maxSpan(anchor: Int, columns: Int, capacity: Int): FolderSpan =
    FolderSpan(columns - anchor % columns, ((capacity - 1) / columns - anchor / columns + 1).coerceAtLeast(1))

/**
 * Where the items of one Home page sit. A folder larger than one cell is anchored at its top-left slot and
 * covers the others, which must be empty in [slots]. A folder that no longer fits is drawn as one cell.
 */
internal class HomeGridPlacement(
    private val slots: List<String>,
    private val columns: Int,
    val capacity: Int,
    spanOf: (Int, String) -> FolderSpan,
) {
    private val spans = buildMap {
        val reserved = mutableSetOf<Int>()
        slots.forEachIndexed { index, key ->
            if (key == EmptyHomeSlot || index in reserved) return@forEachIndexed
            val span = spanOf(index, key)
            if (span.isSingle) return@forEachIndexed
            val cells = spanCells(index, span, columns, capacity)
            if (cells.isNotEmpty() && cells.none { it in reserved } &&
                (cells - index).all { slots.getOrElse(it) { EmptyHomeSlot } == EmptyHomeSlot }
            ) {
                put(index, span)
                reserved += cells
            }
        }
    }
    val anchors: Set<Int> get() = spans.keys
    private val coveredBy = buildMap {
        spans.forEach { (anchor, span) -> (spanCells(anchor, span, columns, capacity) - anchor).forEach { put(it, anchor) } }
    }

    fun spanAt(anchor: Int): FolderSpan = spans[anchor] ?: FolderSpan.Single

    fun cellsOf(anchor: Int): Set<Int> = spanCells(anchor, spanAt(anchor), columns, capacity)

    fun coveredAnchor(index: Int): Int? = coveredBy[index]

    fun isFree(index: Int): Boolean =
        index in 0 until capacity && index !in coveredBy && slots.getOrElse(index) { EmptyHomeSlot } == EmptyHomeSlot

    /** The free place for [span] closest to [preferred], or the first one in reading order. */
    fun firstFree(span: FolderSpan = FolderSpan.Single, preferred: Int? = null): Int? {
        val matches = (0 until capacity).filter { index ->
            if (span.isSingle) isFree(index)
            else spanCells(index, span, columns, capacity).let { cells -> cells.isNotEmpty() && cells.all(::isFree) }
        }
        if (preferred == null) return matches.firstOrNull()
        return matches.minByOrNull { abs(it / columns - preferred / columns) + abs(it % columns - preferred % columns) }
    }
}

/** The cells an item covers: a folder's chosen size, a widget's size, otherwise one cell. */
internal fun itemSpan(key: String, folders: Map<String, HomeFolder>, widgets: Map<String, HomeWidget>): FolderSpan =
    folders[key]?.span ?: widgets[key]?.span ?: FolderSpan.Single

internal fun List<String>.gridPlacement(
    columns: Int, rows: Int, folders: Map<String, HomeFolder>, widgets: Map<String, HomeWidget> = emptyMap(),
): HomeGridPlacement =
    HomeGridPlacement(this, columns, homeSlotCount(columns, rows)) { _, key -> itemSpan(key, folders, widgets) }

internal fun List<String>.relocateWideFolder(
    index: Int, columns: Int, rows: Int, folders: Map<String, HomeFolder>, widgets: Map<String, HomeWidget> = emptyMap(),
): List<String>? {
    val id = getOrNull(index) ?: return null
    val span = itemSpan(id, folders, widgets)
    val cleared = setHomeSlot(index, EmptyHomeSlot)
    val free = cleared.gridPlacement(columns, rows, folders, widgets).firstFree(span, preferred = index) ?: return null
    return cleared.setHomeSlot(free, id)
}

internal fun List<String>.arrangeWideFolders(
    columns: Int, rows: Int, folders: Map<String, HomeFolder>, widgets: Map<String, HomeWidget> = emptyMap(),
): List<String> =
    filter { !itemSpan(it, folders, widgets).isSingle }.fold(this) { arranged, id ->
        val index = arranged.indexOf(id)
        if (index in arranged.gridPlacement(columns, rows, folders, widgets).anchors) arranged
        else arranged.relocateWideFolder(index, columns, rows, folders, widgets) ?: arranged
    }

/**
 * Moves the item at [source] to [target]. A one-cell item swaps places with what is there. A larger item takes
 * the cells at [target], and what it covers moves to the nearest free cells, as when a folder grows.
 */
internal fun List<String>.swapWithWideFolders(
    source: Int, target: Int, columns: Int, rows: Int,
    folders: Map<String, HomeFolder>, widgets: Map<String, HomeWidget> = emptyMap(),
): List<String> {
    val occupied = gridPlacement(columns, rows, folders, widgets)
    val key = getOrNull(source)?.takeUnless { it == EmptyHomeSlot } ?: return this
    val span = itemSpan(key, folders, widgets)
    if (!span.isSingle) return placeWide(source, target, span, columns, rows, folders, widgets) ?: this
    if (occupied.coveredAnchor(target) != null) return this
    val moved = swapHomeSlots(source, target)
    val movedPlacement = moved.gridPlacement(columns, rows, folders, widgets)
    val wideIds = occupied.anchors.map { this[it] }
    return if (wideIds.all { moved.indexOf(it) in movedPlacement.anchors }) moved else this
}

/** Puts the large item at [source] at [target], moving what it covers to the nearest free cells. */
private fun List<String>.placeWide(
    source: Int, target: Int, span: FolderSpan, columns: Int, rows: Int,
    folders: Map<String, HomeFolder>, widgets: Map<String, HomeWidget>,
): List<String>? {
    if (source == target) return null
    val key = this[source]
    val capacity = homeSlotCount(columns, rows)
    val cells = spanCells(target, span, columns, capacity)
    if (cells.isEmpty()) return null
    val without = setHomeSlot(source, EmptyHomeSlot)
    val before = without.gridPlacement(columns, rows, folders, widgets)
    val displaced = cells.mapNotNull { cell ->
        before.coveredAnchor(cell) ?: cell.takeIf { without.getOrElse(it) { EmptyHomeSlot } != EmptyHomeSlot }
    }.distinct().sortedWith(compareBy({ -before.spanAt(it).width * before.spanAt(it).height }, { it }))
    var slots = displaced.fold(without) { cleared, index -> cleared.setHomeSlot(index, EmptyHomeSlot) }.setHomeSlot(target, key)
    for (index in displaced) {
        val placement = slots.gridPlacement(columns, rows, folders, widgets)
        if (target !in placement.anchors) return null
        // Prefer the cells the moved item left, then the nearest free ones.
        val free = placement.firstFree(before.spanAt(index), preferred = source) ?: return null
        slots = slots.setHomeSlot(free, without[index])
    }
    val after = slots.gridPlacement(columns, rows, folders, widgets)
    if (target !in after.anchors) return null
    if (before.anchors.any { slots.indexOf(without[it]) !in after.anchors }) return null
    return slots
}

/** A page after a resize: its slots, and the folders and widgets with the new size. */
internal data class FolderResize(
    val slots: List<String>,
    val folders: Map<String, HomeFolder>,
    val widgets: Map<String, HomeWidget> = emptyMap(),
)

/**
 * Resizes the folder at [anchor] to [span]. Items in the cells it grows into move to the nearest free place,
 * larger folders first since they are hardest to fit, then in reading order; cells it gives up stay empty. Returns null when the span
 * leaves the grid or a moved item finds no room.
 */
internal fun List<String>.resizeFolder(
    anchor: Int, span: FolderSpan, columns: Int, rows: Int, folders: Map<String, HomeFolder>,
    widgets: Map<String, HomeWidget> = emptyMap(),
): FolderResize? = getOrNull(anchor)?.takeIf { it in folders }?.let { resizeItem(anchor, span, columns, rows, folders, widgets) }

/** Resizes the folder or widget at [anchor] to [span], as [resizeFolder] describes. */
internal fun List<String>.resizeItem(
    anchor: Int, span: FolderSpan, columns: Int, rows: Int, folders: Map<String, HomeFolder>,
    widgets: Map<String, HomeWidget> = emptyMap(),
): FolderResize? {
    val id = getOrNull(anchor) ?: return null
    val folder = folders[id]
    val widget = widgets[id]
    if (folder == null && widget == null) return null
    val updatedFolders = if (folder != null) folders + (id to folder.copy(span = span)) else folders
    val updatedWidgets = if (widget != null) widgets + (id to widget.copy(span = span)) else widgets
    val before = gridPlacement(columns, rows, folders, widgets)
    if (before.coveredAnchor(anchor) != null) return null
    val capacity = before.capacity
    val target = spanCells(anchor, span, columns, capacity)
    if (target.isEmpty()) return null
    if (span == before.spanAt(anchor) && (anchor in before.anchors || span.isSingle)) {
        return FolderResize(this, updatedFolders, updatedWidgets)
    }

    val displaced = (target - anchor).mapNotNull { cell ->
        before.coveredAnchor(cell)?.takeIf { it != anchor } ?: cell.takeIf { getOrElse(it) { EmptyHomeSlot } != EmptyHomeSlot }
    }.distinct().sortedWith(compareBy({ -before.spanAt(it).width * before.spanAt(it).height }, { it }))
    var slots = displaced.fold(this) { cleared, index -> cleared.setHomeSlot(index, EmptyHomeSlot) }
    for (index in displaced) {
        val key = this[index]
        val itemSpan = before.spanAt(index)
        val placement = slots.gridPlacement(columns, rows, updatedFolders, updatedWidgets)
        if (anchor !in placement.anchors && !span.isSingle) return null
        val free = placement.firstFree(itemSpan, preferred = index) ?: return null
        slots = slots.setHomeSlot(free, key)
    }
    val after = slots.gridPlacement(columns, rows, updatedFolders, updatedWidgets)
    if (!span.isSingle && anchor !in after.anchors) return null
    if (before.anchors.filter { it != anchor }.any { slots.indexOf(this[it]) !in after.anchors }) return null
    return FolderResize(slots, updatedFolders, updatedWidgets)
}

/**
 * Removes the folder at [anchor] and puts its apps back on the page: the first in the folder's own cell, the
 * rest in the free cells closest to it, in the folder's order. Returns null when the page has no room for all.
 */
internal fun List<String>.ungroupFolder(
    anchor: Int, columns: Int, rows: Int, folders: Map<String, HomeFolder>, widgets: Map<String, HomeWidget> = emptyMap(),
): FolderResize? {
    val id = getOrNull(anchor) ?: return null
    val folder = folders[id] ?: return null
    val remaining = folders - id
    var slots = setHomeSlot(anchor, EmptyHomeSlot)
    for (app in folder.apps) {
        val free = slots.gridPlacement(columns, rows, remaining, widgets).firstFree(preferred = anchor) ?: return null
        slots = slots.setHomeSlot(free, app)
    }
    return FolderResize(slots, remaining)
}

/**
 * The rows of a page as Home draws them. In landscape the Summary and Controls widgets sit beside the grid under the
 * clock, and a row that only they cover is left out, so the rest of the page gets the room. Slots keep their numbers.
 */
internal class HomeGridRows(val count: Int, val hidden: Set<Int> = emptySet()) {
    private val shown = (0 until count).filterNot(hidden::contains)

    /** How many rows are drawn. */
    val visible: Int get() = shown.size.coerceAtLeast(1)

    /** Where [row] is drawn, counted in drawn rows. */
    fun top(row: Int): Int = row - hidden.count { it < row }

    /** The row drawn at [top], kept on the page. */
    fun rowAt(top: Int): Int = if (shown.isEmpty()) 0 else shown[top.coerceIn(0, shown.lastIndex)]

    /** Whether an item at [anchor] of [span] stays clear of the rows left out. */
    fun fits(anchor: Int, span: FolderSpan, columns: Int): Boolean =
        (anchor / columns until anchor / columns + span.height).none { it in hidden }
}

/** The rows only the items anchored at [lifted] cover, which Home leaves out when it draws those items elsewhere. */
internal fun HomeGridPlacement.rowsCoveredOnlyBy(lifted: Collection<Int>, columns: Int, rows: Int): Set<Int> {
    val cells = lifted.flatMapTo(mutableSetOf()) { cellsOf(it).ifEmpty { setOf(it) } }
    return (0 until rows).filterTo(mutableSetOf()) { row -> (0 until columns).all { row * columns + it in cells } }
}
