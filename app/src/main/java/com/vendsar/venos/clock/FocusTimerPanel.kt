package com.vendsar.venos.clock

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import com.vendsar.venos.R

internal enum class FocusPanelPhase { Setup, Running, Paused, Complete }

private enum class FocusDurationMode(val label: Int) {
    Quick(R.string.clock_focus_quick), Custom(R.string.clock_focus_custom),
}

private data class FocusPreset(val minutes: Int, val title: Int, val description: Int)

private val focusPresets = listOf(
    FocusPreset(15, R.string.clock_focus_preset_reset, R.string.clock_focus_preview_reset),
    FocusPreset(25, R.string.clock_focus_preset_pomodoro, R.string.clock_focus_preview_pomodoro),
    FocusPreset(50, R.string.clock_focus_preset_deep, R.string.clock_focus_preview_deep),
    FocusPreset(90, R.string.clock_focus_preset_long, R.string.clock_focus_preview_long),
)

internal fun focusCountdown(remaining: Long): String {
    val seconds = (remaining + 999) / 1_000
    return if (seconds >= 3_600) {
        String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3_600, seconds / 60 % 60, seconds % 60)
    } else String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60)
}

@Composable
internal fun FocusTimerPanel(
    panelMotion: Modifier,
    phase: FocusPanelPhase,
    session: FocusSession?,
    remaining: Long,
    interactive: Boolean,
    canSchedule: Boolean,
    error: Boolean,
    onClose: () -> Unit,
    onPermission: () -> Unit,
    onStart: (Long) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onEnd: () -> Unit,
) {
    var mode by rememberSaveable { mutableStateOf(FocusDurationMode.Quick) }
    var preset by rememberSaveable { mutableIntStateOf(25) }
    var hours by rememberSaveable { mutableStateOf("00") }
    var minutes by rememberSaveable { mutableStateOf("25") }
    val focus = LocalFocusManager.current
    val chosen = focusPresets.first { it.minutes == preset }
    val minuteValue = minutes.toIntOrNull() ?: 0
    val hourValue = hours.toIntOrNull() ?: 0
    val custom = mode == FocusDurationMode.Custom
    val total = if (custom) hourValue * 60 + minuteValue else preset
    val valid = total > 0 && (!custom || minuteValue < 60)
    val setup = phase == FocusPanelPhase.Setup
    val color = MaterialTheme.colorScheme
    val pane = stringResource(R.string.clock_focus)
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .70f))
            .clickable(interactionSource = null, indication = null, enabled = interactive, onClick = onClose))
        BoxWithConstraints(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 20.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            val panelHeight = maxHeight
            val compact = panelHeight < 375.dp
            val spacing = if (compact) 12.dp else 20.dp
            Surface(
                modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth()
                    .height(minOf(panelHeight, 374.dp))
                    .then(panelMotion)
                    .semantics { paneTitle = pane }
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.dp, Color(0xFF363C37)),
                color = Color(0xD91A1D1B),
                contentColor = color.onSurface,
            ) {
                Row(Modifier.fillMaxSize()) {
                    Box(
                        Modifier.weight(.43f)
                            .background(Color(0x52101613))
                            .fillMaxHeight()
                            .padding(spacing),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
                        ) {
                            val time = if (!setup) focusCountdown(remaining) else if (custom) {
                                String.format(Locale.ROOT, "%02d:%02d", hourValue, minuteValue)
                            } else preset.toString()
                            val unit = when {
                                !setup -> R.string.clock_focus_time_left
                                custom -> R.string.clock_focus_hhmm
                                else -> R.string.clock_focus_minutes
                            }
                            val fraction = if (setup) 1f else (remaining.toFloat() / (session?.duration ?: 1L)).coerceIn(0f, 1f)
                            val ringProgress by animateFloatAsState(fraction, tween(230), label = "Focus ring progress")
                            Box(
                                Modifier.size((panelHeight * .49f).coerceIn(76.dp, 174.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Canvas(Modifier.fillMaxSize().padding(3.dp)) {
                                    val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                                    drawCircle(Color(0xFF364038), radius = size.minDimension / 2f - stroke.width / 2f, style = stroke)
                                    val inset = stroke.width / 2f
                                    drawArc(
                                        color.primary, -90f, ringProgress * 360f, false,
                                        topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                                        size = androidx.compose.ui.geometry.Size(size.width - stroke.width, size.height - stroke.width),
                                        style = stroke,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(time, color = color.onSurface, fontWeight = FontWeight.Medium,
                                        fontFamily = FontFamily.Monospace, fontSize = when {
                                            panelHeight < 255.dp -> if (time.length > 5) 15.sp else 20.sp
                                            compact -> if (time.length > 5) 23.sp else 30.sp
                                            else -> if (time.length > 5) 30.sp else 42.sp
                                        }, maxLines = 1)
                                    Text(stringResource(unit), color = color.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                                }
                            }
                            AnimatedContent(
                                targetState = when {
                                    !setup -> when (phase) {
                                        FocusPanelPhase.Paused -> R.string.clock_focus_paused
                                        FocusPanelPhase.Complete -> R.string.clock_focus_done
                                        else -> R.string.clock_focus_running
                                    }
                                    custom -> R.string.clock_focus_custom_session
                                    else -> chosen.title
                                },
                                transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                                label = "Focus session name",
                            ) { title ->
                                Text(stringResource(title), style = MaterialTheme.typography.titleMedium,
                                    color = color.onSurface, textAlign = TextAlign.Center)
                            }
                            if (!compact && setup) {
                                Text(stringResource(if (custom) R.string.clock_focus_preview_custom else chosen.description),
                                    style = MaterialTheme.typography.bodySmall, color = color.onSurfaceVariant,
                                    textAlign = TextAlign.Center)
                            }
                        }
                    }
                    Column(
                        Modifier.weight(.57f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(spacing),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.clock_focus), modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            IconButton(onClick = onClose, enabled = interactive) {
                                Icon(painterResource(R.drawable.entertainment_remove), stringResource(R.string.clock_focus_close))
                            }
                        }
                        AnimatedContent(
                            targetState = setup,
                            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                            label = "Focus setup and session",
                        ) { choosing ->
                            val active = interactive && choosing == setup
                            if (choosing) {
                                Column(verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)) {
                                    val shell = RoundedCornerShape(13.dp)
                                    Row(Modifier.fillMaxWidth().clip(shell)
                                        .background(Color(0xFF101411)).selectableGroup().padding(4.dp)) {
                                        FocusDurationMode.entries.forEach { option ->
                                            val selected = option == mode
                                            Box(
                                                Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp))
                                                    .background(if (selected) Color(0xFF313C31) else Color.Transparent)
                                                    .selectable(selected, enabled = active, role = Role.Tab, onClick = {
                                                        focus.clearFocus()
                                                        mode = option
                                                    }).padding(horizontal = 6.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(stringResource(option.label), color = if (selected) color.primary else color.onSurfaceVariant,
                                                    style = MaterialTheme.typography.labelLarge)
                                            }
                                        }
                                    }
                                    AnimatedContent(
                                        targetState = mode,
                                        transitionSpec = {
                                            val way = if (targetState.ordinal > initialState.ordinal) direction else -direction
                                            (fadeIn(tween(170)) + slideInHorizontally(tween(200)) { it / 10 * way }) togetherWith
                                                (fadeOut(tween(130)) + slideOutHorizontally(tween(180)) { -it / 10 * way })
                                        },
                                        label = "Focus duration input",
                                    ) { input ->
                                        if (input == FocusDurationMode.Quick) {
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                focusPresets.chunked(2).forEach { row ->
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        row.forEach { item ->
                                                            val selected = preset == item.minutes
                                                            val shape = RoundedCornerShape(12.dp)
                                                            Surface(
                                                                Modifier.weight(1f).clip(shape).selectable(
                                                                    selected, enabled = active && input == mode,
                                                                    role = Role.RadioButton, onClick = { preset = item.minutes },
                                                                ),
                                                                shape = shape,
                                                                border = BorderStroke(1.dp, if (selected) color.primary.copy(alpha = .65f) else Color(0xFF3B443D)),
                                                                color = if (selected) Color(0xFF29352A) else Color(0xFF202622),
                                                            ) {
                                                                Column(Modifier.heightIn(min = 50.dp).padding(horizontal = 10.dp, vertical = 5.dp),
                                                                    verticalArrangement = Arrangement.Center) {
                                                                    Text(stringResource(R.string.clock_focus_preset, item.minutes),
                                                                        color = if (selected) color.primary else color.onSurface,
                                                                        style = MaterialTheme.typography.titleSmall)
                                                                    Text(stringResource(item.title), color = color.onSurfaceVariant,
                                                                        style = MaterialTheme.typography.labelSmall)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                DurationField(hours, { hours = it }, R.string.clock_focus_hours, Modifier.weight(1f),
                                                    active && input == mode, onDone = { focus.clearFocus() })
                                                Text(":", style = MaterialTheme.typography.headlineMedium)
                                                DurationField(minutes, { minutes = it }, R.string.clock_focus_minutes, Modifier.weight(1f),
                                                    active && input == mode, minuteValue >= 60, onDone = { focus.clearFocus() })
                                            }
                                        }
                                    }
                                    if (!canSchedule || error || !valid) {
                                        Text(stringResource(when {
                                            !canSchedule -> R.string.clock_focus_alarm_permission
                                            error -> R.string.clock_focus_start_failed
                                            else -> R.string.clock_focus_invalid
                                        }), style = MaterialTheme.typography.bodySmall, color = color.onSurfaceVariant)
                                    }
                                    Button(
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                        enabled = active && (!canSchedule || valid),
                                        onClick = {
                                            focus.clearFocus()
                                            if (canSchedule) onStart(total * 60_000L) else onPermission()
                                        },
                                    ) {
                                        val duration = if (total < 60) stringResource(R.string.clock_focus_preset, total)
                                            else stringResource(R.string.clock_focus_duration_hours, total / 60, total % 60)
                                        Text(if (canSchedule && valid) stringResource(R.string.clock_focus_start_duration, duration)
                                            else stringResource(if (canSchedule) R.string.clock_focus_start else R.string.clock_focus_allow_alarm))
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(stringResource(when (phase) {
                                        FocusPanelPhase.Paused -> R.string.clock_focus_paused_detail
                                        FocusPanelPhase.Complete -> R.string.clock_focus_complete_detail
                                        else -> R.string.clock_focus_running_detail
                                    }), style = MaterialTheme.typography.bodyMedium, color = color.onSurfaceVariant)
                                    if (error || (phase == FocusPanelPhase.Paused && !canSchedule)) {
                                        Text(stringResource(if (canSchedule) R.string.clock_focus_start_failed else R.string.clock_focus_alarm_permission),
                                            style = MaterialTheme.typography.bodySmall, color = color.onSurfaceVariant)
                                    }
                                    if (phase != FocusPanelPhase.Complete) {
                                        Button(
                                            onClick = {
                                                if (phase == FocusPanelPhase.Paused) {
                                                    if (canSchedule) onResume() else onPermission()
                                                } else onPause()
                                            },
                                            enabled = active,
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                        ) {
                                            Text(stringResource(when {
                                                phase != FocusPanelPhase.Paused -> R.string.clock_focus_pause
                                                canSchedule -> R.string.clock_focus_resume
                                                else -> R.string.clock_focus_allow_alarm
                                            }))
                                        }
                                    }
                                    OutlinedButton(onClick = onEnd, enabled = active, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                        Text(stringResource(if (phase == FocusPanelPhase.Complete) R.string.clock_focus_stop_alarm else R.string.clock_focus_end))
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

@Composable
private fun DurationField(
    value: String,
    onValue: (String) -> Unit,
    label: Int,
    modifier: Modifier,
    enabled: Boolean,
    invalid: Boolean = false,
    onDone: () -> Unit,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val name = stringResource(label)
        OutlinedTextField(
            value = value,
            onValueChange = { onValue(it.filter { char -> char in '0'..'9' }.take(2)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            enabled = enabled,
            shape = RoundedCornerShape(12.dp),
            textStyle = MaterialTheme.typography.headlineSmall.copy(textAlign = TextAlign.Center, fontFamily = FontFamily.Monospace),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            isError = invalid,
            placeholder = { Text("00", Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
            label = { Text(name) },
        )
    }
}
