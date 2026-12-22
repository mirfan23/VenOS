package com.vendsar.venos.entertainment

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch
import com.vendsar.venos.R
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.glassBorder
import com.vendsar.venos.appearance.glassCard
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.launcher.LauncherIconSize
import com.vendsar.venos.launcher.LauncherIcons
import com.vendsar.venos.usage.AppUsageSession

@Composable
internal fun GameUsageDetails(
    usage: GameUsage,
    games: Map<String, LauncherApp>,
    icons: LauncherIcons,
    enabled: Boolean,
    openUsageAccess: () -> Unit,
    periodRequest: Pair<GameUsagePeriod, Int>? = null,
) {
    val palette = LocalLauncherPalette.current
    val pager = rememberPagerState(initialPage = GameUsagePeriod.Today.centerPage) { GameUsagePeriod.pageCount }
    val period = GameUsagePeriod.atPage(pager.settledPage)
    LaunchedEffect(periodRequest) {
        periodRequest?.first?.let { pager.animateScrollToPage(it.nearestPage(pager.currentPage)) }
    }
    val scope = rememberCoroutineScope()
    LaunchedEffect(pager.settledPage, pager.isScrollInProgress, enabled) {
        val settled = pager.settledPage
        if (enabled && !pager.isScrollInProgress && GameUsagePeriod.needsRecentering(settled)) {
            pager.scrollToPage(period.centerPage)
        }
    }
    var sort by rememberSaveable { mutableStateOf(GameUsageSort.Duration) }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.game_usage_title), style = MaterialTheme.typography.titleMedium)
        AnimatedContent(
            targetState = usage,
            contentKey = { it::class },
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "Game usage availability",
        ) { status ->
            when (status) {
                GameUsage.PermissionRequired -> {
                    Surface(color = LocalLauncherPalette.current.glassCard(), shape = RoundedCornerShape(18.dp), border = glassBorder()) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text(stringResource(R.string.game_usage_permission_body), style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = openUsageAccess, enabled = enabled) {
                                Text(stringResource(R.string.game_usage_permission_action))
                            }
                        }
                    }
                }
                GameUsage.Loading -> Text(stringResource(R.string.game_usage_loading))
                GameUsage.Unavailable -> Text(stringResource(R.string.game_usage_unavailable))
                is GameUsage.Ready -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = palette.glassCard(),
                        shape = RoundedCornerShape(16.dp),
                        border = glassBorder(BorderStroke(1.dp, palette.accent.copy(alpha = .14f))),
                    ) {
                        Row(Modifier.fillMaxWidth().selectableGroup().padding(3.dp)) {
                            for (option in GameUsagePeriod.entries) {
                                val label = when (option) {
                                    GameUsagePeriod.Today -> R.string.game_usage_today
                                    GameUsagePeriod.Week -> R.string.game_usage_week
                                    GameUsagePeriod.Month -> R.string.game_usage_month
                                }
                                GameUsageChoice(stringResource(label), period == option, enabled, Modifier.weight(1f)) {
                                    scope.launch { pager.animateScrollToPage(option.nearestPage(pager.currentPage)) }
                                }
                            }
                        }
                    }
                    val sessions = remember(status, period) { status.forPeriod(period) }
                    val rankings = remember(sessions) { gameRankings(sessions) }
                    Surface(
                        color = palette.glassCard(),
                        shape = RoundedCornerShape(20.dp),
                        border = glassBorder(BorderStroke(1.dp, palette.accent.copy(alpha = .14f))),
                    ) {
                        HorizontalPager(
                            state = pager,
                            modifier = Modifier.fillMaxWidth(),
                            beyondViewportPageCount = 1,
                            verticalAlignment = Alignment.Top,
                            userScrollEnabled = enabled,
                        ) { page ->
                            val settled = pager.settledPage == page
                            GamePeriodOverview(
                                usage = status,
                                period = GameUsagePeriod.atPage(page),
                                enabled = enabled && settled && !pager.isScrollInProgress,
                                modifier = if (settled) Modifier else Modifier.semantics { hideFromAccessibility() },
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = sessions.isNotEmpty(),
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.game_usage_rankings), style = MaterialTheme.typography.titleSmall)
                            Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                for (option in GameUsageSort.entries) {
                                    GameUsageChoice(stringResource(option.label), sort == option, enabled) { sort = option }
                                }
                            }
                            AnimatedContent(
                                targetState = GameRankingSelection(period, sort),
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "Game ranking order",
                            ) { selection ->
                                val rows = remember(status, selection, rankings) {
                                    val source = if (selection.period == period) rankings
                                        else gameRankings(status.forPeriod(selection.period))
                                    source.sortedWith(compareByDescending(selection.sort::value)
                                        .thenByDescending(GameRanking::duration).thenBy(GameRanking::packageName))
                                }
                                val peak = (rows.firstOrNull()?.let(selection.sort::value) ?: 0L).coerceAtLeast(1)
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    for (game in rows) {
                                        key(game.packageName) {
                                            GameRankingRow(
                                                game, games[game.packageName], icons, selection.sort,
                                                fraction = selection.sort.value(game).toFloat() / peak,
                                                usage = status,
                                                expanded = expanded == game.packageName,
                                                enabled = enabled && selection.period == period && selection.sort == sort,
                                            ) { expanded = if (expanded == game.packageName) null else game.packageName }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class GameUsageSort(@param:StringRes val label: Int) {
    Duration(R.string.game_usage_duration), Sessions(R.string.game_usage_session_sort);

    fun value(game: GameRanking): Long = when (this) {
        Duration -> game.duration
        Sessions -> game.sessions.size.toLong()
    }
}

private data class GameRankingSelection(val period: GameUsagePeriod, val sort: GameUsageSort)

@Composable
internal fun GameUsageChoice(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    select: () -> Unit,
) {
    val accent = LocalLauncherPalette.current.accent
    val background by animateColorAsState(
        if (selected) accent.copy(alpha = .2f) else accent.copy(alpha = 0f),
        label = "Game filter background",
    )
    val foreground by animateColorAsState(
        if (selected) accent else LocalContentColor.current.copy(alpha = .82f),
        label = "Game filter text",
    )
    Box(
        modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(background)
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = select)
            .padding(horizontal = 7.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = foreground, style = MaterialTheme.typography.labelLarge)
    }
}

private data class GameRanking(val packageName: String, val sessions: List<AppUsageSession>) {
    val duration = sessions.sumOf(AppUsageSession::duration)
}

private fun gameRankings(sessions: List<AppUsageSession>): List<GameRanking> =
    sessions.groupBy(AppUsageSession::packageName).map { (name, rows) -> GameRanking(name, rows) }

@Composable
private fun GamePeriodOverview(
    usage: GameUsage.Ready,
    period: GameUsagePeriod,
    enabled: Boolean,
    modifier: Modifier,
) {
    val palette = LocalLauncherPalette.current
    val format = DateTimeFormatter.ofPattern("d MMM", gameLocale())
    val rows = remember(usage, period) { usage.forPeriod(period) }
    val count = remember(rows) { rows.distinctBy(AppUsageSession::packageName).size }
    val older = if (period == GameUsagePeriod.Month) usage.olderPlayTime else 0L
    val includesEstimate = older > 0
    val firstDate = usage.today.minusDays(period.days - 1)
    val label = if (firstDate == usage.today) firstDate.format(format)
        else "${firstDate.format(format)} – ${usage.today.format(format)}"
    val secondary = LocalContentColor.current.copy(alpha = .79f)
    Column(modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(if (includesEstimate) R.string.game_usage_estimated_total else R.string.game_usage_total),
                    Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                )
                Text(label, color = secondary, style = MaterialTheme.typography.labelMedium)
            }
            Text(
                usageDuration(rows.sumOf(AppUsageSession::duration) + older),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (includesEstimate) {
                Text(
                    stringResource(R.string.game_usage_estimated_older, usageDuration(older)),
                    color = secondary, style = MaterialTheme.typography.bodySmall,
                )
                Text(stringResource(R.string.game_usage_recorded_details), color = secondary, style = MaterialTheme.typography.bodySmall)
            }
            if (rows.isNotEmpty()) {
                Text(
                    "${sessionCount(rows.size)} · ${pluralStringResource(R.plurals.game_usage_game_count, count, count)}",
                    color = secondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    stringResource(R.string.game_usage_longest_session, usageDuration(rows.maxOf(AppUsageSession::duration))),
                    color = secondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            } else if (!includesEstimate) {
                Text(stringResource(R.string.game_usage_empty_period), color = secondary, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (rows.isNotEmpty()) {
            HorizontalDivider(color = palette.accent.copy(alpha = .16f))
            GameActivityChart(usage, period, rows, enabled)
        }
    }
}

private data class GameActivityBin(val label: String, val caption: String, val duration: Long)

@Composable
private fun GameActivityChart(
    usage: GameUsage.Ready,
    period: GameUsagePeriod,
    sessions: List<AppUsageSession>,
    enabled: Boolean,
) {
    val locale = gameLocale()
    val palette = LocalLauncherPalette.current
    val bins = remember(usage.today, usage.zone, period, sessions, locale) { gameActivityBins(usage, period, sessions, locale) }
    val peak = bins.maxOf(GameActivityBin::duration).coerceAtLeast(1)
    var selected by remember(period) { mutableIntStateOf(bins.indices.maxBy { bins[it].duration }) }
    val detail = bins[selected]
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            stringResource(when (period) {
                GameUsagePeriod.Today -> R.string.game_usage_chart_hours
                GameUsagePeriod.Week -> R.string.game_usage_chart_days
                GameUsagePeriod.Month -> R.string.game_usage_chart_five_days
            }),
            style = MaterialTheme.typography.titleSmall,
        )
        Text("${detail.caption} · ${usageDuration(detail.duration)}", style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            bins.forEachIndexed { index, bin ->
                val fraction by animateFloatAsState(bin.duration.toFloat() / peak, label = "Play time")
                val shape = RoundedCornerShape(7.dp)
                val description = "${bin.caption} · ${usageDuration(bin.duration)}"
                Column(
                    Modifier.weight(1f).clip(shape)
                        .background(if (index == selected) palette.accent.copy(alpha = .13f) else Color.Transparent)
                        .selectable(index == selected, enabled = enabled, role = Role.RadioButton) { selected = index }
                        .semantics { contentDescription = description }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(Modifier.height(42.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.accent.copy(alpha = .16f)))
                        Box(Modifier.fillMaxWidth(.52f).fillMaxHeight(fraction)
                            .background(palette.accent, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)))
                    }
                    Text(bin.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Clip)
                }
            }
        }
    }
}

private fun gameActivityBins(
    usage: GameUsage.Ready,
    period: GameUsagePeriod,
    sessions: List<AppUsageSession>,
    locale: Locale,
): List<GameActivityBin> {
    val shortDate = DateTimeFormatter.ofPattern("d MMM", locale)
    val dayNumber = DateTimeFormatter.ofPattern("d", locale)
    val weekday = DateTimeFormatter.ofPattern("EEE", locale)
    fun LocalDate.midnight() = atStartOfDay(usage.zone).toInstant().toEpochMilli()
    fun total(from: Long, until: Long) = sessions.sumOf { it.within(from, until)?.duration ?: 0 }
    return when (period) {
        GameUsagePeriod.Today -> List(6) { index ->
            val startHour = index * 4
            val start = usage.today.atTime(startHour, 0).atZone(usage.zone).toInstant().toEpochMilli()
            val end = if (index == 5) usage.today.plusDays(1).midnight()
                else usage.today.atTime(startHour + 4, 0).atZone(usage.zone).toInstant().toEpochMilli()
            val label = "%02d".format(locale, startHour)
            val caption = "%02d:00–%02d:00".format(locale, startHour, startHour + 4)
            GameActivityBin(label, caption, total(start, end))
        }
        GameUsagePeriod.Week, GameUsagePeriod.Month -> {
            val step = if (period == GameUsagePeriod.Week) 1L else 5L
            val first = usage.today.minusDays(period.days - 1)
            List((period.days / step).toInt()) { index ->
                val start = first.plusDays(index * step)
                val end = start.plusDays(step)
                val label = start.format(if (step == 1L) weekday else dayNumber)
                val caption = if (step == 1L) start.format(shortDate)
                    else "${start.format(shortDate)} – ${end.minusDays(1).format(shortDate)}"
                GameActivityBin(label, caption, total(start.midnight(), end.midnight()))
            }
        }
    }
}

@Composable
private fun GameRankingRow(
    game: GameRanking,
    app: LauncherApp?,
    icons: LauncherIcons,
    sort: GameUsageSort,
    fraction: Float,
    usage: GameUsage.Ready,
    expanded: Boolean,
    enabled: Boolean,
    toggle: () -> Unit,
) {
    val palette = LocalLauncherPalette.current
    val dateTime = DateTimeFormatter.ofPattern("d MMM · HH:mm", gameLocale()).withZone(usage.zone)
    val duration = usageDuration(game.duration)
    val count = sessionCount(game.sessions.size)
    val expandedLabel = stringResource(if (expanded) R.string.game_usage_expanded else R.string.game_usage_collapsed)
    val chevronAngle by animateFloatAsState(if (expanded) 180f else 0f, label = "Game history chevron")
    val bar by animateFloatAsState(fraction, label = "Game ranking bar")
    Surface(color = palette.glassCard(), shape = RoundedCornerShape(14.dp), border = glassBorder()) {
        Column {
            Surface(
                onClick = toggle,
                enabled = enabled,
                color = Color.Transparent,
                modifier = Modifier.semantics { stateDescription = expandedLabel },
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GameRankingIcon(app, icons)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                app?.displayName ?: game.packageName,
                                Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    if (sort == GameUsageSort.Duration) duration else count,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Text(
                                    if (sort == GameUsageSort.Duration) count else duration,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LocalContentColor.current.copy(alpha = .79f),
                                )
                            }
                        }
                        Box(
                            Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(3.dp))
                                .background(palette.accent.copy(alpha = .13f)),
                        ) {
                            Box(Modifier.fillMaxWidth(bar).fillMaxHeight().background(palette.accent))
                        }
                    }
                    GameUsageChevron(chevronAngle)
                }
            }
            AnimatedVisibility(expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.game_usage_recent_sessions), style = MaterialTheme.typography.labelMedium)
                    for (session in game.sessions.sortedByDescending(AppUsageSession::start).take(3)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(dateTime.format(Instant.ofEpochMilli(session.start)), style = MaterialTheme.typography.bodySmall)
                            Text(usageDuration(session.duration), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GameRankingIcon(app: LauncherApp?, icons: LauncherIcons) {
    val palette = LocalLauncherPalette.current
    val pixels = with(LocalDensity.current) { LauncherIconSize.roundToPx() }
    var bitmap by remember(app, icons, pixels) { mutableStateOf(app?.let { icons.cached(it, pixels) }) }
    LaunchedEffect(app, icons, pixels) {
        if (app != null && bitmap == null) bitmap = icons.load(app, pixels)
    }
    val icon = remember(bitmap) { bitmap?.asImageBitmap() }
    Box(
        Modifier.size(34.dp).background(palette.accent.copy(alpha = .09f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(28.dp))
        else Icon(painterResource(R.drawable.entertainment_game), contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
    }
}

@Composable
internal fun UsageLinkChevron() {
    GameUsageChevron(if (LocalLayoutDirection.current == LayoutDirection.Ltr) -90f else 90f)
}

@Composable
private fun GameUsageChevron(angle: Float) {
    val accent = LocalLauncherPalette.current.accent
    Canvas(Modifier.size(14.dp).graphicsLayer { rotationZ = angle }) {
        val tip = Offset(size.width * .5f, size.height * .64f)
        val lineWidth = 1.55.dp.toPx()
        drawLine(accent, Offset(size.width * .22f, size.height * .37f), tip, lineWidth, StrokeCap.Round)
        drawLine(accent, tip, Offset(size.width * .78f, size.height * .37f), lineWidth, StrokeCap.Round)
    }
}

@Composable
private fun gameLocale(): Locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()

@Composable
internal fun usageDuration(millis: Long): String {
    val seconds = millis / 1_000
    return when {
        millis in 1..999 -> stringResource(R.string.game_usage_subsecond)
        seconds < 60 -> stringResource(R.string.game_usage_seconds, seconds)
        seconds < 3_600 -> stringResource(R.string.game_usage_minutes, seconds / 60)
        else -> stringResource(R.string.game_usage_hours, seconds / 3_600, seconds / 60 % 60)
    }
}

@Composable
private fun sessionCount(count: Int) = pluralStringResource(R.plurals.game_usage_session_count, count, count)
