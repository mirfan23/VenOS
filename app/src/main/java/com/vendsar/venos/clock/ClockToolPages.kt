package com.vendsar.venos.clock

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import kotlinx.coroutines.delay
import java.util.Locale
import com.vendsar.venos.R

internal enum class ClockPage(val label: Int) {
    Stopwatch(R.string.clock_stopwatch), Clock(R.string.clock_page_clock), Timer(R.string.clock_timer);

    val centerIndex: Int get() = entries.size * 50 + ordinal

    fun nearestIndex(from: Int): Int {
        val forward = (ordinal - at(from).ordinal + entries.size) % entries.size
        val backward = forward - entries.size
        val preferred = if (forward <= -backward) from + forward else from + backward
        if (preferred in 0 until pageCount) return preferred
        return if (preferred < 0) from + forward else from + backward
    }

    companion object {
        val pageCount: Int get() = entries.size * 101
        fun at(index: Int): ClockPage = entries[index % entries.size]

        fun needsRecentering(index: Int): Boolean =
            index < entries.size || index >= pageCount - entries.size
    }
}

@Composable
internal fun ClockPagePicker(
    selected: ClockPage,
    enabled: Boolean,
    onSelect: (ClockPage) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (page in ClockPage.entries) {
            FilterChip(
                selected = page == selected,
                onClick = { onSelect(page) },
                label = { Text(stringResource(page.label)) },
                enabled = enabled,
            )
        }
    }
}

internal class ClockTimerDraft(
    hours: String = "00",
    minutes: String = "05",
    seconds: String = "00",
    failed: Boolean = false,
) {
    var hours by mutableStateOf(hours)
    var minutes by mutableStateOf(minutes)
    var seconds by mutableStateOf(seconds)
    var failed by mutableStateOf(failed)
}

@Composable
internal fun rememberClockTimerDraft(): ClockTimerDraft = rememberSaveable(
    saver = listSaver(
        save = { listOf(it.hours, it.minutes, it.seconds, it.failed) },
        restore = { ClockTimerDraft(it[0] as String, it[1] as String, it[2] as String, it[3] as Boolean) },
    ),
) { ClockTimerDraft() }

@Composable
internal fun ClockCountdownPage(
    draft: ClockTimerDraft,
    visible: Boolean,
    controlsEnabled: Boolean,
    canSchedule: Boolean,
    onStart: (Long) -> Boolean,
    onPermission: () -> Unit,
) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val changes by ClockTimer.changes.collectAsState()
    val session = remember(context, visible, changes) { ClockTimer.session(context) }
    val now = rememberClockElapsed(visible && session?.paused == false, 200L)
    val remaining = session?.remaining(now) ?: 0L
    val duration = clockTimerDuration(draft.hours, draft.minutes, draft.seconds)

    ClockToolLayout { readout ->
        if (session == null) {
            if (controlsEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (preset in listOf(1, 5, 10)) {
                        TextButton(onClick = {
                            focus.clearFocus()
                            draft.hours = "00"
                            draft.minutes = preset.toString().padStart(2, '0')
                            draft.seconds = "00"
                            draft.failed = false
                        }) { Text(stringResource(R.string.clock_focus_preset, preset)) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    ClockDurationField(draft.hours, R.string.clock_focus_hours) {
                        draft.hours = it
                        draft.failed = false
                    }
                    ClockDurationField(draft.minutes, R.string.clock_focus_minutes) {
                        draft.minutes = it
                        draft.failed = false
                    }
                    ClockDurationField(draft.seconds, R.string.clock_seconds) {
                        draft.seconds = it
                        draft.failed = false
                    }
                }
                if (draft.failed) {
                    Text(stringResource(R.string.clock_focus_start_failed), color = MaterialTheme.colorScheme.error)
                }
                if (canSchedule) {
                    Button(enabled = duration != null, onClick = {
                        focus.clearFocus()
                        if (duration != null) draft.failed = !onStart(duration)
                    }) { Text(stringResource(R.string.clock_start)) }
                } else {
                    Button(onClick = onPermission) { Text(stringResource(R.string.clock_focus_allow_alarm)) }
                }
            } else {
                Text(focusCountdown(duration ?: 0L), style = readout, maxLines = 1)
            }
        } else {
            val finished = remaining == 0L
            Text(
                stringResource(when {
                    finished -> R.string.clock_timer_done
                    session.paused -> R.string.clock_timer_paused
                    else -> R.string.clock_timer
                }),
                color = MaterialTheme.colorScheme.primary,
            )
            Text(focusCountdown(remaining), style = readout, maxLines = 1)
            if (draft.failed) {
                Text(stringResource(R.string.clock_focus_start_failed), color = MaterialTheme.colorScheme.error)
            }
            if (controlsEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!finished) {
                        if (session.paused && !canSchedule) {
                            Button(onClick = onPermission) { Text(stringResource(R.string.clock_focus_allow_alarm)) }
                        } else {
                            Button(onClick = {
                                if (session.paused) draft.failed = !ClockTimer.resume(context)
                                else ClockTimer.pause(context)
                            }) {
                                Text(stringResource(if (session.paused) R.string.clock_focus_resume else R.string.clock_focus_pause))
                            }
                        }
                    }
                    TextButton(onClick = {
                        draft.failed = false
                        ClockTimer.stop(context)
                    }) {
                        Text(stringResource(if (finished) R.string.clock_focus_stop_alarm else R.string.clock_reset))
                    }
                }
            }
        }
    }
}

@Composable
private fun ClockDurationField(value: String, label: Int, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { input -> if (input.length <= 2 && input.all(Char::isDigit)) onChange(input) },
        label = { Text(stringResource(label)) },
        modifier = Modifier.width(88.dp),
        singleLine = true,
        textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

internal fun clockTimerDuration(hours: String, minutes: String, seconds: String): Long? {
    val h = hours.ifEmpty { "0" }.toLongOrNull()?.takeIf { it in 0..99 } ?: return null
    val m = minutes.ifEmpty { "0" }.toLongOrNull()?.takeIf { it in 0..59 } ?: return null
    val s = seconds.ifEmpty { "0" }.toLongOrNull()?.takeIf { it in 0..59 } ?: return null
    return ((h * 3_600 + m * 60 + s) * 1_000).takeIf { it > 0L }
}

internal class ClockStopwatchState(context: Context) {
    private val preferences = context.getSharedPreferences("clock_stopwatch", Context.MODE_PRIVATE)
    private val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    var reading by mutableStateOf(
        if (preferences.getInt("boot", -2) == boot) StopwatchReading(
            preferences.getLong("elapsed", 0L), preferences.getLong("started_at", -1L),
        ) else StopwatchReading(),
    )
        private set

    fun save(next: StopwatchReading) {
        reading = next
        preferences.edit {
            putInt("boot", boot)
            putLong("elapsed", next.elapsed)
            putLong("started_at", next.startedAt)
        }
    }
}

@Composable
internal fun ClockStopwatchPage(state: ClockStopwatchState, visible: Boolean, controlsEnabled: Boolean) {
    val stopwatch = state.reading
    val now = rememberClockElapsed(visible && stopwatch.running, 32L)
    val duration = stopwatch.elapsedAt(now)

    ClockToolLayout { readout ->
        Text(stringResource(R.string.clock_stopwatch), color = MaterialTheme.colorScheme.primary)
        Text(clockStopwatchTime(duration), style = readout, maxLines = 1)
        if (controlsEnabled) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = {
                    val time = SystemClock.elapsedRealtime()
                    state.save(if (stopwatch.running) StopwatchReading(stopwatch.elapsedAt(time)) else stopwatch.copy(startedAt = time))
                }) {
                    Text(stringResource(when {
                        stopwatch.running -> R.string.clock_focus_pause
                        duration > 0L -> R.string.clock_focus_resume
                        else -> R.string.clock_start
                    }))
                }
                TextButton(
                    onClick = { state.save(StopwatchReading()) },
                    enabled = stopwatch.running || duration > 0L,
                ) { Text(stringResource(R.string.clock_reset)) }
            }
        }
    }
}

internal data class StopwatchReading(val elapsed: Long = 0L, val startedAt: Long = -1L) {
    val running: Boolean get() = startedAt >= 0L
    fun elapsedAt(now: Long): Long = elapsed + if (running) (now - startedAt).coerceAtLeast(0L) else 0L
}

internal fun clockStopwatchTime(millis: Long): String {
    val seconds = millis / 1_000
    val centiseconds = millis / 10 % 100
    return if (seconds >= 3_600) {
        String.format(Locale.ROOT, "%02d:%02d:%02d.%02d", seconds / 3_600, seconds / 60 % 60, seconds % 60, centiseconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d.%02d", seconds / 60, seconds % 60, centiseconds)
    }
}

@Composable
private fun rememberClockElapsed(active: Boolean, interval: Long): Long {
    var displayedTime by remember(active, interval) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(active, interval) {
        if (!active) return@LaunchedEffect
        while (true) {
            displayedTime = SystemClock.elapsedRealtime()
            delay(interval)
        }
    }
    return if (active) displayedTime else SystemClock.elapsedRealtime()
}

@Composable
private fun ClockToolLayout(content: @Composable (TextStyle) -> Unit) {
    BoxWithConstraints(
        Modifier.fillMaxSize().padding(top = 52.dp, bottom = 25.dp),
        contentAlignment = Alignment.Center,
    ) {
        val scroll = if (maxHeight < 185.dp) Modifier.verticalScroll(rememberScrollState()) else Modifier
        val fontScale = LocalDensity.current.fontScale
        val size = (minOf(maxWidth.value * .135f, maxHeight.value * .43f).coerceIn(31f, 116f) / fontScale).sp
        Column(
            modifier = scroll.padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            content(TextStyle(
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = size,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
            ))
        }
    }
}
