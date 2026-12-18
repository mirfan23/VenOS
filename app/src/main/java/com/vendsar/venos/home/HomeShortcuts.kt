package com.vendsar.venos.home

internal const val HomeShortcutLimit = 16
internal const val MaxHomeSlots = 20

internal fun homeSlotCount(columns: Int, slots: List<String>): Int {
    val defaultRows = if (columns == 3) 5 else 4
    val needed = maxOf(columns * defaultRows, slots.size)
    return (((needed + columns - 1) / columns) * columns).coerceAtMost(MaxHomeSlots)
}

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
