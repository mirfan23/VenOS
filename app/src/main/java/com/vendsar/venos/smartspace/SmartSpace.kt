package com.vendsar.venos.smartspace

import android.Manifest
import android.app.ActivityManager
import android.media.AudioManager
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.provider.CalendarContract
import android.text.format.Formatter
import android.view.KeyEvent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.vendsar.venos.PlaybackBeatService
import com.vendsar.venos.R
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.card
import com.vendsar.venos.appearance.glassEdge
import com.vendsar.venos.appearance.inset
import com.vendsar.venos.appearance.WeatherEffect
import com.vendsar.venos.drawer.drawerEdgeSwipe
import com.vendsar.venos.entertainment.UsageLinkChevron
import com.vendsar.venos.entertainment.usageDuration
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.media.SmartTrack
import com.vendsar.venos.media.installedMusicPackages
import com.vendsar.venos.media.mediaAppName
import com.vendsar.venos.media.rememberMusicSpectrum
import com.vendsar.venos.usage.AppUsageToday
import com.vendsar.venos.usage.readAppUsageToday
import com.vendsar.venos.weather.CurrentWeather
import com.vendsar.venos.weather.formatTimeIn

internal data class AgendaEntry(val id: Long, val title: String, val start: Long, val allDay: Boolean)

internal fun Context.canReadAgenda() =
    ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

internal fun Context.todayAgenda(): List<AgendaEntry> {
    val today = LocalDate.now()
    val zone = ZoneId.systemDefault()
    val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
    ContentUris.appendId(uri, today.atStartOfDay(zone).toInstant().toEpochMilli())
    ContentUris.appendId(uri, today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
    return contentResolver.query(
        uri.build(), arrayOf(CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN, CalendarContract.Instances.ALL_DAY),
        "${CalendarContract.Instances.VISIBLE} = 1", null, CalendarContract.Instances.BEGIN,
    )?.use { cursor ->
        buildList {
            while (size < 6 && cursor.moveToNext()) {
                add(AgendaEntry(cursor.getLong(0), cursor.getString(1) ?: getString(R.string.smart_event_untitled), cursor.getLong(2), cursor.getInt(3) == 1))
            }
        }
    }.orEmpty()
}

@Composable
internal fun SmartSpace(
    weather: CurrentWeather?,
    weatherUpdatedAt: Long?,
    weatherOffline: Boolean,
    weatherRefreshing: Boolean,
    weatherDetailsRequested: Boolean,
    weatherDetailsOpened: () -> Unit,
    openBattery: () -> Unit,
    openStorage: () -> Unit,
    openUsageAccess: () -> Unit,
    openDigitalWellbeing: () -> Unit,
    refreshWeather: () -> Unit,
    location: String?,
    apps: List<LauncherApp>,
    resumed: Boolean,
    calendarAllowed: Boolean,
    requestCalendar: () -> Unit,
    openEvent: (AgendaEntry) -> Unit,
    openCalendar: () -> Unit,
    chooseWeather: () -> Unit,
    openMusic: () -> Unit,
    preferredMusicApp: String?,
    connectedMusicApp: String?,
    selectMusicApp: (String?) -> Unit,
    onMedia: (Int) -> Unit,
    openSettings: () -> Unit,
    developerMode: Boolean?,
    openDeveloper: () -> Unit,
    navigationAvailable: Boolean,
    openNavigationSettings: () -> Unit,
    openRecents: () -> Unit,
    openControlCenter: () -> Unit,
    mediaTrack: SmartTrack?,
    mediaAccess: Boolean,
    localMediaSelected: Boolean,
    beatPermission: Boolean,
    beatEnabled: Boolean,
    connectPlayback: () -> Unit,
    stopPlayback: () -> Unit,
    audioSessionId: Int,
    requestBeat: () -> Unit,
    requestMediaAccess: () -> Unit,
    pickAudio: () -> Unit,
    clearAudio: (() -> Unit)?,
    openApp: (LauncherApp) -> Unit,
    close: () -> Unit,
    onSwipeProgress: (Float?) -> Unit,
    opacity: Float,
    order: List<SmartSection>,
    onOrderChanged: (List<SmartSection>) -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalLauncherPalette.current
    val dateFormatter = remember(context) { android.text.format.DateFormat.getTimeFormat(context) }
    val forecast = weather?.bmkgForecast
    var forecastNow by remember(forecast, resumed) { mutableStateOf(Instant.now()) }
    LaunchedEffect(forecast, resumed) {
        if (forecast == null || !resumed) return@LaunchedEffect
        while (true) {
            val now = Instant.now()
            forecastNow = now
            val boundary = when {
                forecast.isUpcoming(now) -> forecast.slot
                !forecast.isExpired(now) -> forecast.expiresAt
                else -> break
            }
            delay((boundary.toEpochMilli() - now.toEpochMilli()).coerceIn(1L, 60_000L))
        }
    }
    val upcomingForecast = forecast?.isUpcoming(forecastNow) == true
    val expiredForecast = forecast?.isExpired(forecastNow) == true
    val forecastLabel = forecast?.let {
        val status = when {
            upcomingForecast -> stringResource(R.string.ui_smart_forecast_next)
            expiredForecast -> stringResource(R.string.ui_smart_forecast_expired)
            else -> stringResource(R.string.ui_smart_forecast)
        }
        "$status · ${it.formatTimeIn(it.slot, context)}"
    } ?: stringResource(R.string.ui_smart_forecast_unknown).takeIf { weather?.source == "BMKG" }
    val forecastLocation = forecast?.location?.takeIf(String::isNotBlank) ?: location
    var chooseMusic by rememberSaveable { mutableStateOf(false) }
    if (chooseMusic && resumed) MusicAppDialog(
        preferred = preferredMusicApp,
        connected = connectedMusicApp,
        onDismiss = { chooseMusic = false },
        onSelect = { source ->
            selectMusicApp(source)
            chooseMusic = false
        },
    )
    var weatherExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var agenda by remember { mutableStateOf<List<AgendaEntry>?>(null) }
    var battery by remember { mutableStateOf<Int?>(null) }
    var ram by remember { mutableStateOf<RamSummary?>(null) }
    var musicActive by remember { mutableStateOf(false) }
    LaunchedEffect(resumed) {
        if (!resumed) return@LaunchedEffect
        val audio = context.getSystemService(AudioManager::class.java)
        while (true) {
            musicActive = audio.isMusicActive
            delay(700)
        }
    }
    val appUsagePackages = remember(apps) {
        apps.asSequence().filter { it.profileSerial == null }.map { it.component.packageName }.toSet()
    }
    var appUsage by remember { mutableStateOf<AppUsageToday>(AppUsageToday.Loading) }
    LaunchedEffect(resumed, appUsagePackages) {
        if (!resumed || appUsagePackages.isEmpty()) return@LaunchedEffect
        do {
            appUsage = withContext(Dispatchers.IO) { context.readAppUsageToday(appUsagePackages) }
            if (appUsage == AppUsageToday.PermissionRequired) break
            delay(60_000)
        } while (true)
    }
    val playing = mediaTrack?.playing ?: (preferredMusicApp == null && !localMediaSelected && musicActive)
    val weatherTint = when (weather?.effect) {
        WeatherEffect.Clear -> if (weather.daylight) Color(0xFFFFCD79) else Color(0xFF9BB8FF)
        WeatherEffect.Rain -> Color(0xFF70CFFA)
        WeatherEffect.Storm -> Color(0xFFC7A9FF)
        WeatherEffect.Snow -> Color(0xFFC4EEFD)
        WeatherEffect.Cloudy -> lerp(palette.accent, Color(0xFF9AC7DD), .35f)
        else -> palette.accent
    }
    val mediaTint = if (playing) lerp(palette.accent, Color(0xFFC8A7FC), .45f) else palette.accent
    val smartBackdrop by animateColorAsState(
        lerp(palette.scrim, weatherTint, .09f),
        label = "Warna Smart Space",
    )
    var storage by remember { mutableStateOf<StorageSummary?>(null) }
    LaunchedEffect(resumed, calendarAllowed) {
        if (!calendarAllowed) agenda = null
        if (!resumed) return@LaunchedEffect
        while (true) {
            val stats = withContext(Dispatchers.IO) {
                val capacity = context.getSystemService(BatteryManager::class.java)
                    .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).takeIf { it in 0..100 }
                val disk = StatFs(Environment.getDataDirectory().absolutePath)
                val free = disk.availableBytes
                val used = if (disk.totalBytes > 0) (1.0 - free.toDouble() / disk.totalBytes).toFloat().coerceIn(0f, 1f) else null
                val memory = ActivityManager.MemoryInfo()
                context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
                val ramReading = if (memory.totalMem > 0) {
                    val usedRam = (memory.totalMem - memory.availMem).coerceAtLeast(0)
                    RamSummary(Formatter.formatShortFileSize(context, usedRam),
                        Formatter.formatShortFileSize(context, memory.totalMem),
                        (usedRam.toDouble() / memory.totalMem).toFloat().coerceIn(0f, 1f))
                } else null
                SmartStats(capacity, StorageSummary(Formatter.formatShortFileSize(context, free), used),
                    ramReading, if (calendarAllowed) runCatching { context.todayAgenda() }.getOrNull() else null)
            }
            battery = stats.battery
            storage = stats.storage
            ram = stats.ram
            agenda = stats.agenda
            delay(60_000)
        }
    }
    val actions = listOf(
        stringResource(R.string.smart_action_weather) to chooseWeather, stringResource(R.string.smart_action_calendar) to openCalendar,
        stringResource(R.string.smart_action_music) to openMusic, stringResource(R.string.smart_action_settings) to openSettings,
        stringResource(R.string.smart_action_developer) to openDeveloper, stringResource(R.string.smart_action_recents) to openRecents,
        stringResource(R.string.smart_action_control_center) to openControlCenter,
    )
    val term = query.trim()
    val list = rememberLazyListState()
    var editing by remember { mutableStateOf(false) }
    LaunchedEffect(weatherDetailsRequested, resumed) {
        if (weatherDetailsRequested && resumed) {
            weatherExpanded = true
            query = ""
            editing = false
            val index = order.indexOf(SmartSection.Weather)
            if (index >= 0) list.requestScrollToItem(index + 1)
            weatherDetailsOpened()
        }
    }
    val reorder = rememberSmartReorder(list, onOrderChanged)
    val displayedOrder = if (reorder.drag != null) reorder.preview else order
    Surface(
        Modifier.fillMaxSize().then(
            if (!editing) Modifier.drawerEdgeSwipe(close, allowInnerLeftSwipe = true,
                onInnerLeftProgress = onSwipeProgress) else Modifier,
        ),
        color = smartBackdrop.copy(alpha = opacity),
        contentColor = SmartInk,
    ) {
        LazyColumn(
            Modifier.fillMaxSize().safeDrawingPadding(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            state = list,
        ) {
            item(key = "smart-header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Smart Space", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                    if (term.isEmpty()) {
                        TextButton(onClick = { editing = !editing }) { Text(stringResource(if (editing) R.string.launcher_done else R.string.ui_smart_reorder)) }
                    }
                    SmartIconButton(R.drawable.ic_venos_studio, stringResource(R.string.smart_open_studio), openSettings)
                }
                if (editing && term.isEmpty()) {
                    Text(stringResource(R.string.ui_reorder_cards), color = SmartMuted)
                }
                SmartSearchField(
                    enabled = !editing,
                    value = query, onValueChange = { query = it },
                    label = { Text(stringResource(R.string.ui_search_hint)) },
                    leadingIcon = { SmartIcon(R.drawable.ss_search, tint = SmartMuted) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
            if (term.isNotEmpty()) {
                val appResults = apps.filter {
                    it.displayName.contains(term, true) || it.component.packageName.contains(term, true)
                }.take(10)
                val events = agenda.orEmpty().filter { it.title.contains(term, true) }
                val shortcuts = actions.filter { it.first.contains(term, true) }
                item {
                    SmartCard(stringResource(R.string.ui_search_results), R.drawable.ss_search) {
                        if (appResults.isEmpty() && events.isEmpty() && shortcuts.isEmpty()) Text(stringResource(R.string.ui_no_results))
                        appResults.forEach { app -> TextButton(onClick = { openApp(app) }) { Text(app.displayName) } }
                        events.forEach { entry -> TextButton(onClick = { openEvent(entry) }) { Text(entry.title) } }
                        shortcuts.forEach { (label, action) -> TextButton(onClick = action) { Text(label) } }
                    }
                }
            } else {
                items(displayedOrder, key = { it.name }) { section ->
                    val lifted = reorder.drag?.section == section
                    val placement = Modifier.animateItem(
                        placementSpec = if (lifted) null else androidx.compose.animation.core.spring(),
                    )
                    Column(placement.liftSmartCard(section, reorder)) {
                        if (editing) SmartReorderHandle(section, displayedOrder, reorder, onOrderChanged)
                        when (section) {
                            SmartSection.Weather ->
                                SmartCard(stringResource(R.string.ui_weather), weatherIcon(weather), stringResource(R.string.ui_weather_settings) to chooseWeather, tint = weatherTint,
                                    backdrop = { SmartWeatherBackdrop(weather, resumed, Modifier.matchParentSize(),
                                        showParticles = !upcomingForecast && !expiredForecast) }) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        SmartIcon(weatherIcon(weather), Modifier.size(50.dp), tint = weatherTint)
                                        Column {
                                            if (weather != null) {
                                                Text("${weather.temperature.roundToInt()}°", style = MaterialTheme.typography.displaySmall)
                                            }
                                            Text(weather?.description(context) ?: stringResource(R.string.ui_weather_unavailable), style = MaterialTheme.typography.titleMedium)
                                            forecastLocation?.let { Text(it, color = SmartMuted) }
                                            weather?.let {
                                                Crossfade(targetState = forecastLabel, label = "Jam prakiraan") { label ->
                                                    Text(stringResource(R.string.ui_smart_source) + " · " + it.source + (label?.let { " | $it" } ?: ""),
                                                        color = SmartMuted, style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                            if (weatherOffline && weather != null) {
                                                Text(stringResource(R.string.ui_smart_refresh_delay), color = SmartMuted, style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TextButton(onClick = { weatherExpanded = !weatherExpanded }) {
                                            Text(if (weatherExpanded) stringResource(R.string.ui_smart_hide_detail) else stringResource(R.string.ui_smart_weather_detail))
                                        }
                                        if (location != null) {
                                            TextButton(onClick = refreshWeather, enabled = !weatherRefreshing) {
                                                Text(if (weatherRefreshing) stringResource(R.string.ui_smart_refreshing) else stringResource(R.string.ui_smart_refresh))
                                            }
                                        }
                                    }
                                    androidx.compose.animation.AnimatedVisibility(visible = weatherExpanded) {
                                        Column {
                                            forecast?.issuedAt?.let {
                                                Text(stringResource(R.string.smart_bmkg_issued, forecast.formatTimeIn(it, context)), color = SmartMuted)
                                            }
                                            weatherUpdatedAt?.let {
                                                val fetched = forecast?.formatTimeIn(Instant.ofEpochMilli(it), context)
                                                    ?: dateFormatter.format(java.util.Date(it))
                                                Text(stringResource(R.string.smart_fetched, fetched), color = SmartMuted)
                                            }
                                            Text(
                                                stringResource(
                                                    if (weatherRefreshing) R.string.smart_weather_loading
                                                    else if (weatherOffline) R.string.smart_weather_offline
                                                    else if (weather == null) R.string.smart_weather_choose
                                                    else if (upcomingForecast) R.string.smart_weather_upcoming
                                                    else if (expiredForecast) R.string.smart_weather_expired
                                                    else if (weather.daylight) R.string.smart_weather_day else R.string.smart_weather_night,
                                                ),
                                                color = SmartMuted,
                                            )
                                        }
                                    }
                                }
                            SmartSection.Agenda ->
                                SmartCard(stringResource(R.string.ui_agenda_today), R.drawable.ss_calendar, stringResource(R.string.ui_calendar_open) to openCalendar) {
                                    when {
                                        !calendarAllowed -> TextButton(onClick = requestCalendar) { Text(stringResource(R.string.ui_calendar_access)) }
                                        agenda == null -> Text(stringResource(R.string.ui_agenda_unavailable), color = SmartMuted)
                                        agenda.orEmpty().isEmpty() -> Text(stringResource(R.string.ui_agenda_empty), color = SmartMuted)
                                        else -> agenda.orEmpty().forEach { entry ->
                                            val time = if (entry.allDay) stringResource(R.string.smart_all_day)
                                            else android.text.format.DateFormat.getTimeFormat(context).format(entry.start)
                                            TextButton(onClick = { openEvent(entry) }) {
                                                Column(Modifier.fillMaxWidth()) {
                                                    Text(entry.title, color = SmartInk)
                                                    Text(time, color = SmartMuted, style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                        }
                                    }
                                }
                            SmartSection.Media -> {
                                val captureActive by PlaybackBeatService.active.collectAsState()
                                val captured = PlaybackBeatService.frame.collectAsState()
                                val canAnalyze = beatEnabled && beatPermission && (!localMediaSelected || audioSessionId > 0)
                                val direct = rememberMusicSpectrum(resumed && canAnalyze && !captureActive, audioSessionId)
                                val source = if (captureActive) captured else direct
                                val synced by remember(source) { derivedStateOf { source.value.audible } }
                                var waiting by remember { mutableStateOf(true) }
                                LaunchedEffect(beatEnabled, resumed, captureActive, localMediaSelected) {
                                    waiting = true
                                    if (beatEnabled && resumed) delay(1400)
                                    waiting = false
                                }
                                SmartCard(
                                    stringResource(R.string.smart_section_media),
                                    R.drawable.ss_music,
                                    tint = mediaTint,
                                    headerActions = {
                                        MusicSourceButton(
                                            packageName = preferredMusicApp ?: connectedMusicApp,
                                            automatic = preferredMusicApp == null,
                                            onClick = { chooseMusic = true },
                                        )
                                        MediaOptions(
                                            followBeat = beatPermission && beatEnabled,
                                            requestBeat = requestBeat,
                                            audioConnected = captureActive,
                                            canConnect = beatPermission && beatEnabled && !localMediaSelected,
                                            connectPlayback = connectPlayback,
                                            stopPlayback = stopPlayback,
                                            pickAudio = pickAudio,
                                            clearAudio = clearAudio,
                                            openMusic = openMusic,
                                            requestMediaAccess = if (mediaAccess) null else requestMediaAccess,
                                        )
                                    },
                                ) {
                                    if (mediaTrack != null) {
                                        Text(mediaTrack.title, style = MaterialTheme.typography.titleMedium, maxLines = 2,
                                            overflow = TextOverflow.Ellipsis)
                                        mediaTrack.artist?.takeIf(String::isNotBlank)?.let { Text(it, color = SmartMuted) }
                                    } else {
                                        val status = when {
                                            mediaAccess && preferredMusicApp != null && connectedMusicApp == null ->
                                                stringResource(R.string.ui_smart_connect_music, context.mediaAppName(preferredMusicApp))
                                            playing -> stringResource(R.string.ui_smart_playing)
                                            else -> stringResource(R.string.ui_media_empty)
                                        }
                                        Text(status, color = SmartMuted)
                                    }
                                    MusicMotion(beatEnabled, source, Modifier.fillMaxWidth().height(48.dp))
                                    if (!mediaAccess && !localMediaSelected) {
                                        TextButton(onClick = requestMediaAccess) { Text(stringResource(R.string.ui_media_titles_access)) }
                                    }
                                    if (beatPermission && beatEnabled) {
                                        val status = when {
                                            synced -> stringResource(R.string.smart_beat_synced)
                                            waiting -> null
                                            localMediaSelected && !playing -> stringResource(R.string.smart_beat_play_track)
                                            localMediaSelected -> stringResource(R.string.smart_beat_file_unknown)
                                            !playing -> stringResource(R.string.smart_beat_play_music)
                                            captureActive -> stringResource(R.string.ui_audio_unavailable)
                                            else -> stringResource(R.string.smart_beat_connect)
                                        }
                                        status?.let {
                                            Text(it, color = SmartMuted, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                        SmartIconButton(R.drawable.ss_previous, stringResource(if (localMediaSelected) R.string.smart_rewind_15 else R.string.smart_previous)) {
                                            onMedia(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                                        }
                                        SmartIconButton(R.drawable.ss_play_pause, stringResource(if (playing) R.string.smart_pause else R.string.smart_play)) {
                                            onMedia(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                                        }
                                        SmartIconButton(R.drawable.ss_next, stringResource(if (localMediaSelected) R.string.smart_forward_15 else R.string.smart_next)) {
                                            onMedia(KeyEvent.KEYCODE_MEDIA_NEXT)
                                        }
                                    }
                                }
                            }
                            SmartSection.Navigation ->
                                SmartCard(stringResource(R.string.ui_navigation), R.drawable.ss_settings) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        TextButton(onClick = openRecents) { Text(stringResource(R.string.ui_recents)) }
                                        TextButton(onClick = openControlCenter) { Text(stringResource(R.string.ui_control_center)) }
                                    }
                                    if (!navigationAvailable) {
                                        TextButton(onClick = openNavigationSettings) { Text(stringResource(R.string.ui_setup_navigation)) }
                                    }
                                    TextButton(onClick = openDeveloper) {
                                        Text(when (developerMode) {
                                            true -> stringResource(R.string.smart_developer_on)
                                            false -> stringResource(R.string.smart_developer_off)
                                            null -> stringResource(R.string.smart_developer_open)
                                        })
                                    }
                                }
                            SmartSection.AppUsage ->
                                SmartCard(
                                    stringResource(R.string.smart_app_usage_today),
                                    R.drawable.usage_chart,
                                    cardAction = if (resumed && !editing) {
                                        stringResource(R.string.usage_open_digital_wellbeing) to openDigitalWellbeing
                                    } else null,
                                    headerActions = { UsageLinkChevron() },
                                ) {
                                    Crossfade(targetState = appUsage, label = "App usage today") { usage ->
                                        when (usage) {
                                            AppUsageToday.Loading ->
                                                Text(stringResource(R.string.smart_app_usage_loading), color = SmartMuted)
                                            AppUsageToday.Unavailable ->
                                                Text(stringResource(R.string.smart_app_usage_unavailable), color = SmartMuted)
                                            AppUsageToday.PermissionRequired -> Column {
                                                Text(stringResource(R.string.smart_app_usage_permission), color = SmartMuted)
                                                TextButton(onClick = openUsageAccess, enabled = resumed && !editing) {
                                                    Text(stringResource(R.string.game_usage_permission_action))
                                                }
                                            }
                                            is AppUsageToday.Ready -> Text(
                                                usageDuration(usage.duration),
                                                style = MaterialTheme.typography.headlineMedium,
                                            )
                                        }
                                    }
                                }
                            SmartSection.Device ->
                                SmartCard(
                                    stringResource(R.string.ui_device), R.drawable.ss_battery,
                                    tint = if ((battery ?: 100) < 20) Color(0xFFFFA889) else palette.accent,
                                ) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        DeviceTile(Modifier.weight(1f), stringResource(R.string.ui_battery), R.drawable.ss_battery, stringResource(R.string.ui_battery_settings), openBattery) {
                                            Box(Modifier.size(60.dp), contentAlignment = Alignment.Center) {
                                                battery?.let { reading ->
                                                    val progress by animateFloatAsState(reading / 100f, label = stringResource(R.string.ui_battery))
                                                    CircularProgressIndicator(
                                                        progress = { progress }, modifier = Modifier.size(60.dp),
                                                        color = palette.accent, trackColor = SmartTrackColor, strokeWidth = 4.dp,
                                                    )
                                                }
                                                Text(battery?.let { "$it%" } ?: "—", style = MaterialTheme.typography.titleMedium)
                                            }
                                        }
                                        DeviceTile(Modifier.weight(1f), stringResource(R.string.ui_free_storage), R.drawable.ss_storage, stringResource(R.string.ui_storage_settings), openStorage) {
                                            Text(storage?.free ?: "—", style = MaterialTheme.typography.titleLarge, maxLines = 1,
                                                overflow = TextOverflow.Ellipsis)
                                            storage?.used?.let { used ->
                                                LinearProgressIndicator(
                                                    progress = { used }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                                    color = palette.accent, trackColor = SmartTrackColor,
                                                )
                                            }
                                        }
                                    }
                                    DeviceTile(Modifier.fillMaxWidth(), stringResource(R.string.ui_smart_ram_used), R.drawable.ss_ram) {
                                        Text(ram?.let { it.used + " / " + it.total } ?: "—",
                                            style = MaterialTheme.typography.titleMedium)
                                        ram?.let { reading ->
                                            LinearProgressIndicator(
                                                progress = { reading.fraction }, modifier = Modifier.fillMaxWidth(),
                                                color = palette.accent, trackColor = SmartTrackColor,
                                            )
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

private data class SmartStats(
    val battery: Int?, val storage: StorageSummary, val ram: RamSummary?, val agenda: List<AgendaEntry>?,
)
private data class RamSummary(val used: String, val total: String, val fraction: Float)
private data class StorageSummary(val free: String, val used: Float?)
private val SmartInk = Color(0xFFF4F7FB)
private val SmartMuted = Color(0xFFC4CEDC)
private val SmartTrackColor = Color(0xFF3B4759)

private fun weatherIcon(weather: CurrentWeather?): Int = when (weather?.effect) {
    WeatherEffect.Clear -> if (weather.daylight) R.drawable.ss_sun else R.drawable.ss_cloud
    WeatherEffect.Rain, WeatherEffect.Storm -> R.drawable.ss_rain
    else -> R.drawable.ss_cloud
}

@Composable
private fun SmartIcon(id: Int, modifier: Modifier = Modifier.size(22.dp), tint: Color = SmartInk) {
    Icon(painterResource(id), contentDescription = null, modifier = modifier, tint = tint)
}

@Composable
private fun SmartIconButton(id: Int, label: String, action: () -> Unit) {
    IconButton(onClick = action) {
        Icon(painterResource(id), contentDescription = label, tint = SmartInk)
    }
}

@Composable
private fun MusicAppDialog(
    preferred: String?,
    connected: String?,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalLauncherPalette.current
    var packages by remember { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(context) {
        packages = withContext(Dispatchers.IO) { context.installedMusicPackages() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panel,
        title = { Text(stringResource(R.string.smart_music_source)) },
        icon = { Icon(painterResource(R.drawable.ss_music), contentDescription = null, tint = palette.accent) },
        text = {
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 300.dp).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    MusicAppRow(
                        name = stringResource(R.string.smart_music_automatic),
                        detail = stringResource(R.string.smart_music_automatic_detail),
                        packageName = null,
                        selected = preferred == null,
                        onClick = { onSelect(null) },
                    )
                }
                val installed = packages
                if (installed == null) {
                    item { CircularProgressIndicator(Modifier.size(24.dp), color = palette.accent) }
                } else if (installed.isEmpty()) {
                    item { Text(stringResource(R.string.smart_music_none)) }
                } else {
                    items(installed, key = { it }) { packageName ->
                        MusicAppRow(
                            name = context.mediaAppName(packageName),
                            detail = if (packageName == connected) stringResource(R.string.smart_music_connected) else null,
                            packageName = packageName,
                            selected = packageName == preferred,
                            onClick = { onSelect(packageName) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.smart_close)) } },
    )
}

@Composable
private fun rememberMusicAppIcon(packageName: String?): androidx.compose.ui.graphics.ImageBitmap? {
    val context = LocalContext.current
    return remember(context, packageName) {
        packageName?.let {
            runCatching { context.packageManager.getApplicationIcon(it).toBitmap(96, 96).asImageBitmap() }.getOrNull()
        }
    }
}

@Composable
private fun MusicSourceButton(packageName: String?, automatic: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalLauncherPalette.current
    val icon = rememberMusicAppIcon(packageName)
    val name = remember(context, packageName) { packageName?.let(context::mediaAppName) }
    val source = if (automatic) listOfNotNull(stringResource(R.string.smart_music_automatic), name).joinToString(" · ") else name.orEmpty()
    val chooseLabel = stringResource(R.string.smart_music_choose, source)
    IconButton(
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = chooseLabel },
    ) {
        if (icon == null) {
            Icon(painterResource(R.drawable.ss_music), contentDescription = null, tint = palette.accent)
        } else {
            Box(Modifier.size(28.dp)) {
                Image(icon, contentDescription = null, Modifier.fillMaxSize().clip(RoundedCornerShape(7.dp)))
                if (automatic) {
                    Box(Modifier.align(Alignment.BottomEnd).size(8.dp)
                        .background(palette.accent, CircleShape).border(1.dp, palette.panel, CircleShape))
                }
            }
        }
    }
}

@Composable
private fun MusicAppRow(
    name: String,
    detail: String?,
    packageName: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(16.dp)
    val icon = rememberMusicAppIcon(packageName)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) palette.accent.copy(alpha = .14f) else Color.White.copy(alpha = .05f))
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Image(icon, contentDescription = null, Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)))
        } else {
            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ss_music), contentDescription = null, tint = palette.accent)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleSmall)
            detail?.let { Text(it, color = SmartMuted, style = MaterialTheme.typography.bodySmall) }
        }
        RadioButton(selected = selected, onClick = null)
    }
}

@Composable
private fun MediaOptions(
    followBeat: Boolean,
    requestBeat: () -> Unit,
    audioConnected: Boolean,
    canConnect: Boolean,
    connectPlayback: () -> Unit,
    stopPlayback: () -> Unit,
    pickAudio: () -> Unit,
    clearAudio: (() -> Unit)?,
    openMusic: () -> Unit,
    requestMediaAccess: (() -> Unit)?,
) {
    var expanded by remember { mutableStateOf(false) }
    fun perform(action: () -> Unit) {
        expanded = false
        action()
    }
    Box {
        SmartIconButton(R.drawable.ss_more, stringResource(R.string.smart_media_options)) { expanded = true }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(if (followBeat) R.string.smart_follow_beat_on else R.string.smart_follow_beat)) },
                onClick = { perform(requestBeat) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(if (audioConnected) R.string.smart_audio_disconnect else R.string.smart_audio_connect)) },
                enabled = audioConnected || canConnect,
                onClick = { perform(if (audioConnected) stopPlayback else connectPlayback) },
            )
            DropdownMenuItem(text = { Text(stringResource(R.string.smart_audio_pick)) }, onClick = { perform(pickAudio) })
            clearAudio?.let { action ->
                DropdownMenuItem(text = { Text(stringResource(R.string.smart_audio_release)) }, onClick = { perform(action) })
            }
            DropdownMenuItem(text = { Text(stringResource(R.string.smart_open_music)) }, onClick = { perform(openMusic) })
            requestMediaAccess?.let { action ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.ui_media_titles_access)) },
                    onClick = { perform(action) },
                )
            }
        }
    }
}

@Composable
private fun SmartCard(
    title: String,
    icon: Int,
    action: Pair<String, () -> Unit>? = null,
    backdrop: (@Composable androidx.compose.foundation.layout.BoxScope.() -> Unit)? = null,
    headerActions: (@Composable () -> Unit)? = null,
    tint: Color? = null,
    cardAction: Pair<String, () -> Unit>? = null,
    content: @Composable () -> Unit,
) {
    val palette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(22.dp)
    val accent by animateColorAsState(tint ?: palette.accent, label = title)
    Surface(
        Modifier.fillMaxWidth().glassEdge(shape, BorderStroke(1.dp, lerp(SmartTrackColor, accent, .35f))).then(
            if (cardAction != null) Modifier.clip(shape).clickable(
                onClickLabel = cardAction.first, role = Role.Button, onClick = cardAction.second,
            ) else Modifier,
        ),
        shape = shape, color = palette.card, contentColor = SmartInk,
    ) {
        Box(Modifier.clip(shape).background(
            Brush.linearGradient(listOf(accent.copy(alpha = .04f), accent.copy(alpha = .23f))),
        )) {
            backdrop?.invoke(this)
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SmartIcon(icon, tint = accent)
                    Text(title, Modifier.weight(1f).padding(start = 9.dp), style = MaterialTheme.typography.titleMedium)
                    action?.let { (label, open) -> SmartIconButton(R.drawable.ss_settings, label, open) }
                    headerActions?.invoke()
                }
                content()
            }
        }
    }
}

@Composable
private fun DeviceTile(
    modifier: Modifier,
    label: String,
    icon: Int,
    actionLabel: String? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(modifier.then(
        if (onClick != null) Modifier.clickable(onClickLabel = actionLabel, role = Role.Button, onClick = onClick)
        else Modifier,
    ), shape = RoundedCornerShape(15.dp), color = LocalLauncherPalette.current.inset, contentColor = SmartInk) {
        Column(
            Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SmartIcon(icon, tint = SmartMuted)
            Text(label, color = SmartMuted, style = MaterialTheme.typography.labelMedium)
            content()
        }
    }
}
