package com.vendsar.venos.entertainment

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vendsar.venos.R
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.glassBorder
import com.vendsar.venos.appearance.glassCard
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.media.MusicBackgroundUsage
import com.vendsar.venos.media.MusicListeningSlice
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun EntertainmentTodayCard(
    usage: GameUsage,
    categories: Map<String, EntertainmentCategory>,
    enabled: Boolean,
    openStats: () -> Unit,
) {
    val accent = LocalLauncherPalette.current.accent
    val breakdown = remember(usage, categories) {
        (usage as? GameUsage.Ready)?.let { entertainmentBreakdown(it.forPeriod(GameUsagePeriod.Today), categories) }
    }
    StatsSurface(Modifier.clip(RoundedCornerShape(18.dp)).clickable(enabled = enabled, onClick = openStats)
        .testTag("entertainment-stats-today")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(painterResource(R.drawable.usage_chart), null, Modifier.size(20.dp), tint = accent)
            Text(stringResource(R.string.ent_stats_today), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.game_usage_view), color = accent, style = MaterialTheme.typography.labelLarge)
        }
        if (breakdown != null) {
            Text(usageDuration(breakdown.sumOf(EntertainmentCategoryUsage::duration)),
                style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            if (breakdown.isEmpty()) Text(stringResource(R.string.ent_stats_empty), style = MaterialTheme.typography.bodySmall)
            else {
                val labels = breakdown.take(3).map {
                    "${stringResource(it.category.label)} ${usageDuration(it.duration)}"
                }
                Text(labels.joinToString("  ·  "), style = MaterialTheme.typography.bodySmall)
            }
        } else Text(stringResource(usage.statsStatus()), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun EntertainmentStatsPage(
    modifier: Modifier,
    usage: GameUsage,
    apps: Map<String, LauncherApp>,
    categories: Map<String, EntertainmentCategory>,
    listState: LazyListState,
    period: GameUsagePeriod,
    onPeriod: (GameUsagePeriod) -> Unit,
    enabled: Boolean,
    openExtraApps: () -> Unit,
    openUsageAccess: () -> Unit,
    openDigitalWellbeing: () -> Unit,
    onDrillIn: (EntertainmentCategory) -> Unit,
    close: () -> Unit,
) {
    val palette = LocalLauncherPalette.current
    var expanded by rememberSaveable { mutableStateOf<EntertainmentCategory?>(null) }
    Column(modifier.entertainmentBackground(palette, overlay = true).testTag("entertainment-stats"),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = close, enabled = enabled) {
                Icon(painterResource(R.drawable.ss_back), stringResource(R.string.ent_stats_back))
            }
            Text(stringResource(R.string.ent_stats_title), Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            IconButton(onClick = openDigitalWellbeing, enabled = enabled) {
                Icon(painterResource(R.drawable.usage_chart), stringResource(R.string.usage_open_digital_wellbeing), tint = palette.accent)
            }
        }
        StatsPeriods(period, enabled, onPeriod)
        LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 12.dp)) {
            if (usage is GameUsage.Ready) {
                item("overview") {
                    AnimatedContent(period, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "Entertainment timeline") {
                        StatsTimeline(usage, categories, it, enabled && it == period)
                    }
                }
                item("breakdown-title") { Text(stringResource(R.string.ent_stats_breakdown), style = MaterialTheme.typography.titleMedium) }
                val breakdown = entertainmentBreakdown(usage.forPeriod(period), categories).associateBy { it.category }
                val sorted = EntertainmentCategory.entries.sortedByDescending { breakdown[it]?.duration ?: 0L }
                items(sorted, key = { it.name }) { category ->
                    val data = breakdown[category] ?: EntertainmentCategoryUsage(category, emptyList())
                    CategoryStatsRow(Modifier.animateItem(), data, apps, enabled, expanded == category,
                        toggle = { expanded = category.takeUnless { expanded == category } },
                        drillIn = { onDrillIn(category) })
                }
            } else item("usage-status") {
                StatsSurface {
                    Text(stringResource(usage.statsStatus()), style = MaterialTheme.typography.bodyMedium)
                    if (usage == GameUsage.PermissionRequired) TextButton(onClick = openUsageAccess, enabled = enabled) {
                        Text(stringResource(R.string.game_usage_permission_action))
                    }
                }
            }
            item("optional-apps") {
                StatsSurface {
                    Text(stringResource(R.string.ent_stats_other_hint), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = openExtraApps, enabled = enabled) {
                        Text(stringResource(R.string.ent_stats_edit_apps))
                    }
                }
            }

        }
    }
}

@Composable
private fun StatsPeriods(period: GameUsagePeriod, enabled: Boolean, onPeriod: (GameUsagePeriod) -> Unit) {
    val palette = LocalLauncherPalette.current
    Surface(color = palette.glassCard(), shape = RoundedCornerShape(16.dp),
        border = glassBorder(BorderStroke(1.dp, palette.accent.copy(alpha = .14f)))) {
        Row(Modifier.fillMaxWidth().selectableGroup().padding(3.dp)) {
            GameUsagePeriod.entries.forEach { option ->
                val label = when (option) {
                    GameUsagePeriod.Today -> R.string.game_usage_today
                    GameUsagePeriod.Week -> R.string.game_usage_week
                    GameUsagePeriod.Month -> R.string.game_usage_month
                }
                GameUsageChoice(stringResource(label), period == option, enabled, Modifier.weight(1f)) { onPeriod(option) }
            }
        }
    }
}

@Composable
private fun StatsTimeline(
    usage: GameUsage.Ready,
    categories: Map<String, EntertainmentCategory>,
    period: GameUsagePeriod,
    enabled: Boolean,
) {
    val blocks = remember(usage, categories, period) { usage.entertainmentTimeline(period, categories) }
    val total = blocks.sumOf(EntertainmentUsageBlock::duration)
    val maximum = blocks.maxOf(EntertainmentUsageBlock::duration).coerceAtLeast(1L)
    var selected by rememberSaveable(period) { mutableStateOf<Int?>(null) }
    val selectedIndex = selected ?: blocks.indexOfLast { it.duration > 0 }.takeIf { it >= 0 } ?: blocks.lastIndex
    val active = blocks[selectedIndex]
    val palette = LocalLauncherPalette.current
    val colors = EntertainmentCategory.entries.associateWith { it.color(palette.accent) }
    val title = when (period) {
        GameUsagePeriod.Today -> R.string.game_usage_chart_hours
        GameUsagePeriod.Week -> R.string.game_usage_chart_days
        GameUsagePeriod.Month -> R.string.game_usage_chart_five_days
    }
    StatsSurface {
        Text(stringResource(R.string.ent_stats_foreground), style = MaterialTheme.typography.labelLarge)
        Text(usageDuration(total), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.ent_stats_coverage), style = MaterialTheme.typography.bodySmall)
        HorizontalDivider(color = palette.accent.copy(alpha = .18f))
        Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
        Text("${active.label} · ${usageDuration(active.duration)}", style = MaterialTheme.typography.bodySmall, color = palette.accent)
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            blocks.forEachIndexed { index, block ->
                val isSelected = index == selectedIndex
                val description = "${block.label}, ${usageDuration(block.duration)}"
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) palette.accent.copy(alpha = .13f) else Color.Transparent)
                        .selectable(isSelected, enabled = enabled, role = Role.RadioButton) { selected = index }
                        .semantics { contentDescription = description }.padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Canvas(Modifier.height(54.dp).fillMaxWidth(.67f)) {
                        drawLine(palette.accent.copy(alpha = .22f), Offset(0f, size.height), Offset(size.width, size.height))
                        var bottom = size.height
                        for (entry in block.categories.sortedBy { it.category.ordinal }) {
                            val height = size.height * (entry.duration.toFloat() / maximum)
                            drawRect(colors.getValue(entry.category), Offset(0f, bottom - height), Size(size.width, height))
                            bottom -= height
                        }
                    }
                    Text(block.shortLabel, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        active.categories.chunked(2).forEach { entries ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                entries.forEach { entry ->
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(7.dp).background(colors.getValue(entry.category), RoundedCornerShape(3.dp)))
                        Text("${stringResource(entry.category.label)} ${usageDuration(entry.duration)}",
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (entries.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CategoryStatsRow(
    modifier: Modifier,
    data: EntertainmentCategoryUsage,
    apps: Map<String, LauncherApp>,
    enabled: Boolean,
    expanded: Boolean,
    toggle: () -> Unit,
    drillIn: () -> Unit,
) {
    val palette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(16.dp)
    val arrow by animateFloatAsState(if (expanded) 180f else 0f, label = "Category disclosure")
    val label = if (data.category == EntertainmentCategory.Music) R.string.ent_stats_music else R.string.game_usage_title
    Surface(modifier, shape = shape, color = palette.glassCard(), border = glassBorder()) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().clip(shape).clickable(enabled = enabled, onClick = toggle).padding(13.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(painterResource(data.category.icon), null, Modifier.size(19.dp), tint = data.category.color(palette.accent))
                Text(stringResource(data.category.label), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Text(usageDuration(data.duration), style = MaterialTheme.typography.labelLarge)
                Icon(painterResource(R.drawable.ss_back), stringResource(if (expanded) R.string.game_usage_expanded else R.string.game_usage_collapsed),
                    Modifier.size(16.dp).rotate(270f + arrow), tint = palette.accent)
            }
            AnimatedVisibility(expanded) {
                Column(Modifier.fillMaxWidth().padding(start = 13.dp, end = 13.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    if (data.apps.isEmpty()) Text(stringResource(R.string.ent_stats_empty), style = MaterialTheme.typography.bodySmall)
                    data.apps.forEach { app -> ReadingRow(apps[app.name]?.label ?: app.name, usageDuration(app.duration)) }
                    if (data.category in listOf(EntertainmentCategory.Music, EntertainmentCategory.Games)) {
                        TextButton(onClick = drillIn, enabled = enabled) { Text(stringResource(label)) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MusicStatsCard(
    slices: List<MusicListeningSlice>?,
    background: MusicBackgroundUsage,
    mediaAccess: Boolean,
    requestMediaAccess: () -> Unit,
    openUsageAccess: () -> Unit,
    enabled: Boolean,
    period: GameUsagePeriod,
    onPeriod: (GameUsagePeriod) -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val locale = LocalConfiguration.current.locales[0]
    val earliest = remember(slices) { slices?.minOfOrNull(MusicListeningSlice::start) }
    val coverageDate = earliest?.let {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(locale).format(Instant.ofEpochMilli(it).atZone(zone))
    }
    Column(Modifier.fillMaxWidth().testTag("entertainment-music-stats"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.ent_stats_music), style = MaterialTheme.typography.titleMedium)
        StatsPeriods(period, enabled, onPeriod)
        AnimatedContent(period, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "Listening period") { shown ->
            val start = LocalDate.now(zone).minusDays(shown.days - 1).atStartOfDay(zone).toInstant().toEpochMilli()
            val plays = remember(slices, start) {
                slices.orEmpty().mapNotNull { slice ->
                    val duration = slice.end - maxOf(slice.start, start)
                    if (duration > 0) slice to duration else null
                }
            }
            val count = plays.distinctBy { it.first.playId }.size
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MusicBackgroundCard(background, start, enabled, openUsageAccess)
                StatsSurface {
                    Text(stringResource(R.string.ent_stats_listening), style = MaterialTheme.typography.labelLarge)
                    if (slices == null) {
                        Text(stringResource(R.string.ent_stats_loading), style = MaterialTheme.typography.bodySmall)
                    } else if (plays.isNotEmpty()) {
                        Text(usageDuration(plays.sumOf { it.second }), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text(pluralStringResource(R.plurals.ent_stats_plays, count, count), style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text(stringResource(R.string.ent_stats_music_empty), style = MaterialTheme.typography.titleSmall)
                    }
                    coverageDate?.let {
                        Text(stringResource(R.string.ent_stats_music_first_record, it), style = MaterialTheme.typography.bodySmall)
                    }
                    Text(stringResource(R.string.ent_stats_music_coverage), style = MaterialTheme.typography.bodySmall)
                    if (!mediaAccess) TextButton(onClick = requestMediaAccess, enabled = enabled) {
                        Text(stringResource(R.string.ent_stats_music_access))
                    }
                    if (plays.isNotEmpty()) {
                        MusicRankings(R.string.ent_stats_tracks, plays) { slice -> slice.title?.let { it to slice.artist } }
                        MusicRankings(R.string.ent_stats_artists, plays) { slice -> slice.artist?.let { it to null } }
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicBackgroundCard(
    background: MusicBackgroundUsage,
    start: Long,
    enabled: Boolean,
    openUsageAccess: () -> Unit,
) {
    StatsSurface(Modifier.testTag("music-background-activity")) {
        Text(stringResource(R.string.ent_stats_music_background), style = MaterialTheme.typography.labelLarge)
        when (background) {
            MusicBackgroundUsage.Loading -> Text(stringResource(R.string.ent_stats_loading), style = MaterialTheme.typography.bodySmall)
            MusicBackgroundUsage.Unavailable -> Text(stringResource(R.string.ent_stats_music_background_unavailable), style = MaterialTheme.typography.bodySmall)
            MusicBackgroundUsage.PermissionRequired -> {
                Text(stringResource(R.string.game_usage_permission_short), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = openUsageAccess, enabled = enabled) {
                    Text(stringResource(R.string.game_usage_permission_action))
                }
            }
            is MusicBackgroundUsage.Ready -> {
                val duration = remember(background, start) { background.durationSince(start) }
                if (duration > 0) {
                    Text(usageDuration(duration), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                } else Text(stringResource(R.string.ent_stats_empty), style = MaterialTheme.typography.titleSmall)
                val locale = LocalConfiguration.current.locales[0]
                background.earliest?.let { first ->
                    val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
                        .format(Instant.ofEpochMilli(first).atZone(ZoneId.systemDefault()))
                    Text(stringResource(R.string.ent_stats_music_background_first, date), style = MaterialTheme.typography.bodySmall)
                }
                Text(stringResource(R.string.ent_stats_music_background_source), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun MusicRankings(
    label: Int,
    plays: List<Pair<MusicListeningSlice, Long>>,
    key: (MusicListeningSlice) -> Pair<String, String?>?,
) {
    val groups = plays.mapNotNull { (slice, duration) -> key(slice)?.let { it to duration } }
        .groupingBy { it.first }.fold(0L) { total, entry -> total + entry.second }
    Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
    if (groups.isEmpty()) Text(stringResource(R.string.ent_stats_music_no_metadata), style = MaterialTheme.typography.bodySmall)
    groups.entries.sortedByDescending { it.value }.take(5).forEach { (name, duration) ->
        ReadingRow(name.first, usageDuration(duration), name.second)
    }
}

@Composable
private fun ReadingRow(label: String, value: String, subtitle: String? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            subtitle?.let { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall) }
        }
        Text(value, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun StatsSurface(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val palette = LocalLauncherPalette.current
    Surface(modifier.fillMaxWidth(), color = palette.glassCard(), shape = RoundedCornerShape(18.dp),
        border = glassBorder(BorderStroke(1.dp, palette.accent.copy(alpha = .14f)))) {
        Column(Modifier.fillMaxWidth().padding(14.dp).animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

private fun EntertainmentCategory.color(accent: Color) = when (this) {
    EntertainmentCategory.Video -> accent
    EntertainmentCategory.Music -> Color(0xFF98CBB9)
    EntertainmentCategory.Games -> Color(0xFFD3B7EE)
    EntertainmentCategory.Other -> Color(0xFFE2C193)
}

private fun GameUsage.statsStatus() = when (this) {
    GameUsage.PermissionRequired -> R.string.game_usage_permission_short
    GameUsage.Unavailable -> R.string.ent_stats_unavailable
    else -> R.string.ent_stats_loading
}
