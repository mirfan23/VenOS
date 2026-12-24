package com.vendsar.venos.search

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.provider.AlarmClock
import android.text.format.DateFormat
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.vendsar.venos.R
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.launcher.AppTile
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.launcher.LauncherIcons
import com.vendsar.venos.launcher.needsAttendancePause
import com.vendsar.venos.launcher.needsBankingPause
import java.util.Calendar
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val SuggestionCount = 5
private const val ShortcutRows = 4

// Shortcuts

/** A shortcut another app publishes for launchers, as the long-press menu of its icon shows it. */
internal data class SearchShortcut(val info: ShortcutInfo, val app: LauncherApp) {
    val label: String get() = info.shortLabel?.toString().orEmpty()
    val keywords: List<String> get() = listOfNotNull(info.longLabel?.toString(), app.displayName)
}

/**
 * The shortcuts of [apps], read while VenOS is the default launcher. Conversation shortcuts, which carry the
 * names of people, are left out, and so are banking and attendance apps: those must open through VenOS's own
 * steps, which a shortcut would skip.
 */
internal suspend fun loadSearchShortcuts(context: Context, apps: List<LauncherApp>): List<SearchShortcut> =
    withContext(Dispatchers.IO) {
        runCatching {
            val launcher = context.getSystemService(LauncherApps::class.java)
            if (!launcher.hasShortcutHostPermission()) return@runCatching emptyList()
            val eligible = apps.filterNot { it.needsBankingPause() || it.needsAttendancePause() }
            eligible.groupBy { it.user ?: Process.myUserHandle() }.flatMap { (user, profileApps) ->
                val byPackage = profileApps.groupBy { it.component.packageName }
                val query = LauncherApps.ShortcutQuery()
                    .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST)
                runCatching { launcher.getShortcuts(query, user).orEmpty() }.getOrDefault(emptyList())
                    .filter { shortcut ->
                        shortcut.isEnabled && !shortcut.shortLabel.isNullOrBlank() &&
                            (Build.VERSION.SDK_INT < 33 || !shortcut.isExcludedFromSurfaces(ShortcutInfo.SURFACE_LAUNCHER)) &&
                            shortcut.categories?.contains(ConversationCategory) != true
                    }
                    // Some apps publish one shortcut several times with other icons, such as YouTube's
                    // "search-shortcut-icon1" to "icon7": keep one per label, the one the app ranks first.
                    .sortedBy(ShortcutInfo::getRank)
                    .distinctBy { it.`package` + "/" + it.shortLabel }
                    .mapNotNull { shortcut ->
                        val owner = byPackage[shortcut.`package`]?.let { candidates ->
                            candidates.firstOrNull { it.component == shortcut.activity } ?: candidates.first()
                        }
                        owner?.let { SearchShortcut(shortcut, it) }
                    }
            }
        }.getOrDefault(emptyList())
    }

/** [ShortcutInfo.SHORTCUT_CATEGORY_CONVERSATION], which needs API 30. */
private const val ConversationCategory = "android.shortcut.conversation"

@Composable
internal fun ShortcutsCard(shortcuts: List<SearchShortcut>, modifier: Modifier, open: (SearchShortcut) -> Unit) {
    SearchCard(stringResource(R.string.search_shortcuts), modifier) {
        shortcuts.take(ShortcutRows).forEach { shortcut ->
            ResultRow(shortcut.label, shortcut.app.displayName, onClick = { open(shortcut) }) {
                ShortcutIcon(shortcut)
            }
        }
    }
}

@Composable
private fun ShortcutIcon(shortcut: SearchShortcut) {
    val context = LocalContext.current
    val pixels = with(LocalDensity.current) { 36.dp.roundToPx() }
    var bitmap by remember(shortcut.info.id, shortcut.info.`package`) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(shortcut.info.id, shortcut.info.`package`) {
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                context.getSystemService(LauncherApps::class.java)
                    .getShortcutBadgedIconDrawable(shortcut.info, context.resources.displayMetrics.densityDpi)
                    ?.toBitmap(pixels, pixels)
            }.getOrNull()
        }
    }
    val image = remember(bitmap) { bitmap?.asImageBitmap() }
    if (image != null) Image(image, null, Modifier.size(36.dp)) else SymbolBadge(R.drawable.search_shortcut)
}

internal fun startShortcut(context: Context, shortcut: SearchShortcut): Boolean = runCatching {
    context.getSystemService(LauncherApps::class.java).startShortcut(shortcut.info, null, null)
}.isSuccess

// Calculator

@Composable
internal fun CalculatorCard(expression: String, calculation: Calculation, modifier: Modifier, copy: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val result = remember(calculation, locale) { formatCalculation(calculation, locale) }
    val copyLabel = stringResource(R.string.search_calculator_copy)
    SearchCard(stringResource(R.string.search_calculator), modifier) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button, onClickLabel = copyLabel, onClick = copy)
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SymbolBadge(R.drawable.search_calculator)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    expression, color = Color.White.copy(alpha = .58f), style = MaterialTheme.typography.bodySmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "= $result", color = Color.White, style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Text(copyLabel, color = LocalLauncherPalette.current.accent, style = MaterialTheme.typography.labelLarge)
        }
    }
}

internal fun copyCalculation(context: Context, calculation: Calculation) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.search_calculator), calculation.plain))
    // From Android 13 the system shows its own confirmation.
    if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, R.string.search_calculator_copied, Toast.LENGTH_SHORT).show()
}

// Commands

/** The back flashlight, and whether it is on; null while it cannot be used. */
@Composable
internal fun rememberTorch(active: Boolean): Pair<() -> Boolean, Boolean?> {
    val context = LocalContext.current
    val camera = remember(context) { context.getSystemService(CameraManager::class.java) }
    val torchId = remember(camera) {
        runCatching {
            camera?.cameraIdList?.firstOrNull { id ->
                val characteristics = camera.getCameraCharacteristics(id)
                characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    characteristics.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            }
        }.getOrNull()
    }
    var enabled by remember(torchId) { mutableStateOf<Boolean?>(null) }
    DisposableEffect(camera, torchId, active) {
        if (!active || camera == null || torchId == null) return@DisposableEffect onDispose {}
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, on: Boolean) {
                if (cameraId == torchId) enabled = on
            }

            override fun onTorchModeUnavailable(cameraId: String) {
                if (cameraId == torchId) enabled = null
            }
        }
        val registered = runCatching { camera.registerTorchCallback(callback, Handler(Looper.getMainLooper())) }.isSuccess
        onDispose { if (registered) camera.unregisterTorchCallback(callback) }
    }
    val toggle: () -> Boolean = {
        val current = enabled
        camera != null && torchId != null && current != null &&
            runCatching { camera.setTorchMode(torchId, !current) }.isSuccess
    }
    return toggle to enabled
}

@Composable
internal fun CommandsCard(
    commands: List<SearchCommand>,
    torchOn: Boolean?,
    modifier: Modifier,
    run: (SearchCommand) -> Unit,
) {
    val context = LocalContext.current
    SearchCard(stringResource(R.string.search_commands), modifier) {
        commands.forEach { command ->
            when (command) {
                is SearchCommand.Alarm -> ResultRow(
                    stringResource(R.string.search_command_alarm, alarmTime(context, command)),
                    stringResource(R.string.search_command_in_clock),
                    onClick = { run(command) },
                ) { SymbolBadge(R.drawable.search_alarm) }
                is SearchCommand.Timer -> ResultRow(
                    stringResource(R.string.search_command_timer, timerLabel(context, command.seconds)),
                    stringResource(R.string.search_command_in_clock),
                    onClick = { run(command) },
                ) { SymbolBadge(R.drawable.search_timer) }
                SearchCommand.Torch -> if (torchOn != null) ResultRow(
                    stringResource(if (torchOn) R.string.search_command_torch_off else R.string.search_command_torch_on),
                    if (torchOn) stringResource(R.string.search_command_torch_is_on) else null,
                    onClick = { run(command) },
                ) { SymbolBadge(R.drawable.cc_flashlight) }
            }
        }
    }
}

private fun alarmTime(context: Context, alarm: SearchCommand.Alarm): String {
    val time = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, alarm.hour)
        set(Calendar.MINUTE, alarm.minute)
    }
    return DateFormat.getTimeFormat(context).format(time.time)
}

private fun timerLabel(context: Context, seconds: Int): String {
    val parts = timerParts(seconds)
    return listOfNotNull(
        parts.hours.takeIf { it > 0 }?.let { context.resources.getQuantityString(R.plurals.search_duration_hours, it, it) },
        parts.minutes.takeIf { it > 0 }?.let { context.resources.getQuantityString(R.plurals.search_duration_minutes, it, it) },
        parts.seconds.takeIf { it > 0 }?.let { context.resources.getQuantityString(R.plurals.search_duration_seconds, it, it) },
    ).joinToString(" ")
}

internal fun commandIntents(command: SearchCommand): List<Intent> = when (command) {
    is SearchCommand.Alarm -> listOf(
        Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, command.hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, command.minute)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
    is SearchCommand.Timer -> listOf(
        Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, command.seconds)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
    SearchCommand.Torch -> emptyList()
}

// Suggestions

@Composable
internal fun SuggestionsCard(apps: List<LauncherApp>, icons: LauncherIcons, modifier: Modifier, open: (LauncherApp) -> Unit) {
    SearchCard(stringResource(R.string.search_suggestions), modifier) {
        Row(Modifier.fillMaxWidth()) {
            apps.forEach { app -> AppTile(app, icons, Modifier.weight(1f), launch = { open(app) }) }
            repeat(SuggestionCount - apps.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

// Today

private data class SearchBattery(val percent: Int, val charging: Boolean)

/**
 * The date, the next alarm and the battery, each opening its own app or settings page: the calendar, the alarm
 * list, and battery usage. Read again whenever the search opens.
 */
@Composable
internal fun TodayCard(open: Boolean, modifier: Modifier, openIntents: (List<Intent>) -> Unit) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var nextAlarm by remember { mutableStateOf<Long?>(null) }
    var battery by remember { mutableStateOf<SearchBattery?>(null) }
    LaunchedEffect(open) {
        if (!open) return@LaunchedEffect
        now = System.currentTimeMillis()
        nextAlarm = runCatching { context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime }.getOrNull()
    }
    DisposableEffect(context, open) {
        if (!open) return@DisposableEffect onDispose {}
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 0)
                battery = if (scale > 0 && level in 0..scale && intent.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true)) {
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
                    SearchBattery(
                        (level * 100f / scale).roundToInt(),
                        status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
                    )
                } else null
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    val day = remember(now, locale) { DateFormat.format(DateFormat.getBestDateTimePattern(locale, "EEEE"), now).toString() }
    val date = remember(now, locale) { DateFormat.format(DateFormat.getBestDateTimePattern(locale, "dMMMM"), now).toString() }
    val alarmLabel = nextAlarm?.let { alarmLabel(context, it, now, locale) } ?: stringResource(R.string.search_today_no_alarm)
    SearchCard(null, modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button) {
                        openIntents(listOf(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)))
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text(day, color = Color.White.copy(alpha = .66f), style = MaterialTheme.typography.labelLarge, maxLines = 1)
                Text(date, color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                TodayFact(R.drawable.search_alarm, alarmLabel) {
                    openIntents(listOf(Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)))
                }
                battery?.let { state ->
                    TodayFact(
                        R.drawable.ss_battery,
                        stringResource(if (state.charging) R.string.search_today_battery_charging else R.string.search_today_battery, state.percent),
                    ) {
                        openIntents(listOf(Intent(BatteryUsageAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)))
                    }
                }
            }
        }
    }
}

private const val BatteryUsageAction = "android.intent.action.POWER_USAGE_SUMMARY"

@Composable
private fun TodayFact(icon: Int, label: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, Modifier.size(16.dp), tint = Color.White.copy(alpha = .80f))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White.copy(alpha = .90f), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
    }
}

/** The next alarm: its time today, "Besok" and its time tomorrow, else its weekday and time. */
private fun alarmLabel(context: Context, trigger: Long, now: Long, locale: java.util.Locale): String {
    val time = DateFormat.getTimeFormat(context).format(java.util.Date(trigger))
    val days = dayNumber(trigger) - dayNumber(now)
    return when {
        days <= 0 -> time
        days == 1L -> context.getString(R.string.search_today_tomorrow, time)
        else -> DateFormat.format(DateFormat.getBestDateTimePattern(locale, "EEE"), trigger).toString() + " " + time
    }
}

/** Whole days since 1970 in the phone's time zone, so a difference of one is tomorrow, also across a new year. */
private fun dayNumber(millis: Long): Long =
    java.util.concurrent.TimeUnit.MILLISECONDS.toDays(millis + java.util.TimeZone.getDefault().getOffset(millis))
