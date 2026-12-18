package com.vendsar.venos.entertainment

import android.content.pm.ApplicationInfo
import com.vendsar.venos.R
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.media.isMusicStatsPackage
import com.vendsar.venos.usage.AppUsageSession
import java.time.format.DateTimeFormatter

internal enum class EntertainmentCategory(val label: Int, val icon: Int) {
    Video(R.string.ent_stats_video, R.drawable.entertainment_video),
    Music(R.string.ent_tab_music, R.drawable.ss_music),
    Games(R.string.ent_tab_games, R.drawable.entertainment_game),
    Other(R.string.ent_stats_other, R.drawable.usage_chart),
}

private val videoPackages = setOf(
    "com.google.android.youtube", "com.netflix.mediaclient", "com.disney.disneyplus",
    "in.startv.hotstar.dplus", "com.amazon.avod.thirdpartyclient", "com.vidio.android",
    "com.viu.phone", "com.bstar.intl", "com.tencent.qqlivei18n", "com.iqiyi.i18n",
)

internal fun LauncherApp.entertainmentCategory(): EntertainmentCategory? = when {
    isEntertainmentGame() -> EntertainmentCategory.Games
    isMusicStatsPackage(component.packageName, category) -> EntertainmentCategory.Music
    component.packageName in videoPackages || category == ApplicationInfo.CATEGORY_VIDEO -> EntertainmentCategory.Video
    else -> null
}

internal fun List<LauncherApp>.primaryApps() =
    filter { it.profileSerial == null }.associateBy { it.component.packageName }

internal fun Map<String, LauncherApp>.entertainmentCategories(extras: Set<String>) =
    mapNotNull { (name, app) ->
        val category = app.entertainmentCategory() ?: EntertainmentCategory.Other.takeIf { name in extras }
        category?.let { name to it }
    }.toMap()

internal data class EntertainmentAppUsage(val name: String, val duration: Long)

internal data class EntertainmentCategoryUsage(
    val category: EntertainmentCategory,
    val apps: List<EntertainmentAppUsage>,
) {
    val duration = apps.sumOf(EntertainmentAppUsage::duration)
}

internal fun entertainmentBreakdown(
    sessions: List<AppUsageSession>,
    categories: Map<String, EntertainmentCategory>,
): List<EntertainmentCategoryUsage> =
    sessions.groupBy(AppUsageSession::packageName)
        .map { (name, sessions) -> EntertainmentAppUsage(name, sessions.sumOf(AppUsageSession::duration)) }
        .groupBy { categories[it.name] }
        .mapNotNull { (category, apps) ->
            category?.let { EntertainmentCategoryUsage(it, apps.sortedByDescending(EntertainmentAppUsage::duration)) }
        }
        .sortedByDescending(EntertainmentCategoryUsage::duration)

internal data class EntertainmentUsageBlock(
    val shortLabel: String,
    val label: String,
    val categories: List<EntertainmentCategoryUsage>,
) {
    val duration = categories.sumOf(EntertainmentCategoryUsage::duration)
}

internal fun GameUsage.Ready.entertainmentTimeline(
    period: GameUsagePeriod,
    categories: Map<String, EntertainmentCategory>,
): List<EntertainmentUsageBlock> {
    val sessions = forPeriod(period)
    val dateFormat = DateTimeFormatter.ofPattern("d MMM")
    val first = today.minusDays(period.days - 1)
    if (period == GameUsagePeriod.Today) {
        val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
        return (0..20 step 4).map { hour ->
            val start = today.atTime(hour, 0).atZone(zone)
            val end = if (hour == 20) today.plusDays(1).atStartOfDay(zone) else today.atTime(hour + 4, 0).atZone(zone)
            val from = start.toInstant().toEpochMilli()
            val until = end.toInstant().toEpochMilli()
            EntertainmentUsageBlock(
                start.format(timeFormat).take(2),
                "${start.format(timeFormat)}–${end.format(timeFormat)}",
                entertainmentBreakdown(sessions.mapNotNull { it.within(from, until) }, categories),
            )
        }
    }
    val step = if (period == GameUsagePeriod.Month) 5L else 1L
    return (0 until period.days step step).map { index ->
        val day = first.plusDays(index)
        val end = day.plusDays(step)
        val from = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val until = end.atStartOfDay(zone).toInstant().toEpochMilli()
        val label = if (step == 1L) day.format(dateFormat) else "${day.format(dateFormat)} – ${end.minusDays(1).format(dateFormat)}"
        EntertainmentUsageBlock(day.dayOfMonth.toString(), label,
            entertainmentBreakdown(sessions.mapNotNull { it.within(from, until) }, categories))
    }
}
