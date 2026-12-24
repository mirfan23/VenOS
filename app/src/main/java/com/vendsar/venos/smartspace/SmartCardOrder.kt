package com.vendsar.venos.smartspace

import androidx.annotation.StringRes
import com.vendsar.venos.R

internal enum class SmartSection(@param:StringRes val title: Int) {
    Weather(R.string.smart_section_weather), Agenda(R.string.smart_section_agenda), Media(R.string.smart_section_media),
    Navigation(R.string.smart_section_navigation), Device(R.string.smart_section_device),
    AppUsage(R.string.smart_section_app_usage),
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
