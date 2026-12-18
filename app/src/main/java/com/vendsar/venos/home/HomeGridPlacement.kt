package com.vendsar.venos.home

internal val HomeFolder.isWide: Boolean get() = expanded || xxl

internal fun wideCells(anchor: Int, columns: Int, capacity: Int): Set<Int> =
    if (anchor < 0 || anchor % columns == columns - 1 || anchor + columns + 1 >= capacity) emptySet()
    else setOf(anchor, anchor + 1, anchor + columns, anchor + columns + 1)

internal class HomeGridPlacement(
    private val slots: List<String>,
    private val columns: Int,
    private val capacity: Int = homeSlotCount(columns, slots),
    isWide: (Int, String) -> Boolean,
) {
    val anchors = buildSet {
        val reserved = mutableSetOf<Int>()
        slots.forEachIndexed { index, key ->
            if (key != EmptyHomeSlot && isWide(index, key)) {
                val cells = wideCells(index, columns, capacity)
                if (cells.size == 4 && cells.none { it in reserved } &&
                    (cells - index).all { slots.getOrElse(it) { EmptyHomeSlot } == EmptyHomeSlot }
                ) {
                    add(index)
                    reserved += cells
                }
            }
        }
    }
    private val coveredBy = buildMap {
        anchors.forEach { anchor -> (wideCells(anchor, columns, capacity) - anchor).forEach { put(it, anchor) } }
    }

    fun coveredAnchor(index: Int): Int? = coveredBy[index]

    fun isFree(index: Int): Boolean =
        index in 0 until capacity && index !in coveredBy && slots.getOrElse(index) { EmptyHomeSlot } == EmptyHomeSlot

    fun firstFree(wide: Boolean, preferred: Int? = null): Int? {
        val matches = (0 until capacity).filter { index ->
            if (!wide) isFree(index)
            else wideCells(index, columns, capacity).let { cells -> cells.size == 4 && cells.all(::isFree) }
        }
        if (preferred == null) return matches.firstOrNull()
        return matches.minByOrNull {
            kotlin.math.abs(it / columns - preferred / columns) + kotlin.math.abs(it % columns - preferred % columns)
        }
    }
}

internal fun List<String>.gridPlacement(columns: Int, folders: Map<String, HomeFolder>): HomeGridPlacement =
    HomeGridPlacement(this, columns) { _, key -> folders[key]?.isWide == true }

internal fun List<String>.relocateWideFolder(index: Int, columns: Int, folders: Map<String, HomeFolder>): List<String>? {
    val id = getOrNull(index) ?: return null
    val cleared = setHomeSlot(index, EmptyHomeSlot)
    val free = cleared.gridPlacement(columns, folders).firstFree(wide = true, preferred = index) ?: return null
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
