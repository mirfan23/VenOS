package com.vendsar.venos.smartspace

internal enum class SmartSection(val title: String) {
    Weather("Cuaca"), Agenda("Agenda hari ini"), Media("Media"), Navigation("Navigasi"), Device("Perangkat"),
    AppUsage("Penggunaan aplikasi"),
}

internal fun readSmartOrder(saved: String?): List<SmartSection> {
    val known = saved.orEmpty().split('|').mapNotNull { key ->
        SmartSection.entries.firstOrNull { it.name == key }
    }.distinct()
    return known + SmartSection.entries.filterNot(known::contains)
}

internal fun List<SmartSection>.moveSmartSection(section: SmartSection, target: SmartSection): List<SmartSection> {
    val from = indexOf(section)
    val to = indexOf(target)
    if (from < 0 || to < 0 || from == to) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}
