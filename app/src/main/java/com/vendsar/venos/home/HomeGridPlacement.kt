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
    val capacity: Int = homeSlotCount(columns, slots),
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

internal fun List<String>.gridPlacement(columns: Int, folders: Map<String, HomeFolder>): HomeGridPlacement =
    HomeGridPlacement(this, columns) { _, key -> folders[key]?.span ?: FolderSpan.Single }

internal fun List<String>.relocateWideFolder(index: Int, columns: Int, folders: Map<String, HomeFolder>): List<String>? {
    val id = getOrNull(index) ?: return null
    val span = folders[id]?.span ?: return null
    val cleared = setHomeSlot(index, EmptyHomeSlot)
    val free = cleared.gridPlacement(columns, folders).firstFree(span, preferred = index) ?: return null
    return cleared.setHomeSlot(free, id)
}

internal fun List<String>.arrangeWideFolders(columns: Int, folders: Map<String, HomeFolder>): List<String> =
    filter { folders[it]?.isWide == true }.fold(this) { arranged, id ->
        val index = arranged.indexOf(id)
        if (index in arranged.gridPlacement(columns, folders).anchors) arranged
        else arranged.relocateWideFolder(index, columns, folders) ?: arranged
    }

internal fun List<String>.swapWithWideFolders(
    source: Int, target: Int, columns: Int, folders: Map<String, HomeFolder>,
): List<String> {
    val occupied = gridPlacement(columns, folders)
    if (occupied.coveredAnchor(target) != null) return this
    val moved = swapHomeSlots(source, target)
    val movedPlacement = moved.gridPlacement(columns, folders)
    val wideIds = occupied.anchors.map { this[it] }
    return if (wideIds.all { moved.indexOf(it) in movedPlacement.anchors }) moved else this
}

/** A page after a folder resize: its slots and the folders with the new size. */
internal data class FolderResize(val slots: List<String>, val folders: Map<String, HomeFolder>)

/**
 * Resizes the folder at [anchor] to [span]. Items in the cells it grows into move to the nearest free place,
 * larger folders first since they are hardest to fit, then in reading order; cells it gives up stay empty. Returns null when the span
 * leaves the grid or a moved item finds no room.
 */
internal fun List<String>.resizeFolder(
    anchor: Int, span: FolderSpan, columns: Int, folders: Map<String, HomeFolder>,
): FolderResize? {
    val id = getOrNull(anchor) ?: return null
    val folder = folders[id] ?: return null
    val before = gridPlacement(columns, folders)
    if (before.coveredAnchor(anchor) != null) return null
    val capacity = before.capacity
    val target = spanCells(anchor, span, columns, capacity)
    if (target.isEmpty()) return null
    val updatedFolders = folders + (id to folder.copy(span = span))
    if (span == before.spanAt(anchor) && (anchor in before.anchors || span.isSingle)) return FolderResize(this, updatedFolders)

    val displaced = (target - anchor).mapNotNull { cell ->
        before.coveredAnchor(cell)?.takeIf { it != anchor } ?: cell.takeIf { getOrElse(it) { EmptyHomeSlot } != EmptyHomeSlot }
    }.distinct().sortedWith(compareBy({ -before.spanAt(it).width * before.spanAt(it).height }, { it }))
    var slots = displaced.fold(this) { cleared, index -> cleared.setHomeSlot(index, EmptyHomeSlot) }
    for (index in displaced) {
        val key = this[index]
        val itemSpan = before.spanAt(index)
        val placement = slots.gridPlacement(columns, updatedFolders)
        if (anchor !in placement.anchors && !span.isSingle) return null
        val free = placement.firstFree(itemSpan, preferred = index) ?: return null
        slots = slots.setHomeSlot(free, key)
    }
    val after = slots.gridPlacement(columns, updatedFolders)
    if (!span.isSingle && anchor !in after.anchors) return null
    if (before.anchors.filter { it != anchor }.any { slots.indexOf(this[it]) !in after.anchors }) return null
    return FolderResize(slots, updatedFolders)
}

/**
 * Removes the folder at [anchor] and puts its apps back on the page: the first in the folder's own cell, the
 * rest in the free cells closest to it, in the folder's order. Returns null when the page has no room for all.
 */
internal fun List<String>.ungroupFolder(anchor: Int, columns: Int, folders: Map<String, HomeFolder>): FolderResize? {
    val id = getOrNull(anchor) ?: return null
    val folder = folders[id] ?: return null
    val remaining = folders - id
    var slots = setHomeSlot(anchor, EmptyHomeSlot)
    for (app in folder.apps) {
        val free = HomeGridPlacement(slots, columns, homeSlotCount(columns, this)) { _, key ->
            remaining[key]?.span ?: FolderSpan.Single
        }.firstFree(preferred = anchor) ?: return null
        slots = slots.setHomeSlot(free, app)
    }
    return FolderResize(slots, remaining)
}
