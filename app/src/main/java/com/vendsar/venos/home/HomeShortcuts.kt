package com.vendsar.venos.home

internal const val HomeShortcutLimit = 16
/** Rows of Home cells under the clock; Studio chooses between these. */
internal const val MinHomeRows = 4
internal const val MaxHomeRows = 8
internal const val MaxHomeSlots = 5 * MaxHomeRows

/** Rows a page starts with, as in HyperOS: 5 × 7, or 4 × 6 and 3 × 6. */
internal fun defaultHomeRows(columns: Int): Int = if (columns >= 5) 7 else 6

internal fun homeSlotCount(columns: Int, rows: Int): Int = (columns * rows).coerceAtMost(MaxHomeSlots)

internal const val EmptyHomeSlot = "_"

internal fun List<String>.setHomeSlot(index: Int, key: String): List<String> {
    if (index !in 0 until MaxHomeSlots) return this
    return List(maxOf(size, index + 1)) { slot ->
        if (slot == index) key else getOrNull(slot) ?: EmptyHomeSlot
    }.dropLastWhile { it == EmptyHomeSlot }
}

internal fun List<String>.toggleHomeSlot(key: String, capacity: Int = HomeShortcutLimit): List<String> {
    val existing = indexOf(key)
    if (existing >= 0) return setHomeSlot(existing, EmptyHomeSlot)
    val free = (0 until capacity).firstOrNull { getOrNull(it).let { key -> key == null || key == EmptyHomeSlot } }
    return if (free == null) this else setHomeSlot(free, key)
}
