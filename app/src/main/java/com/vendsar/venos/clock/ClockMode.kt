package com.vendsar.venos.clock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.SystemClock
import android.text.format.DateFormat
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Date
import kotlin.math.roundToInt
import com.vendsar.venos.MediaAccessService
import com.vendsar.venos.NavigationService
import com.vendsar.venos.R
import com.vendsar.venos.media.track

@Composable
internal fun ClockMode(
    resumed: Boolean,
    windowFocused: Boolean,
    close: () -> Unit,
    start: (CountdownTimer, Long) -> Boolean,
    requestExactAlarm: () -> Unit,
    timerPageRequested: Boolean,
    onTimerPageOpened: () -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val timeFormat = remember(context, configuration) { DateFormat.getTimeFormat(context) }
    val dateFormat = remember(context, configuration) { DateFormat.getLongDateFormat(context) }
    var wallTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var elapsed by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val changes by FocusTimer.changes.collectAsState()
    val session = remember(context, resumed, changes) { FocusTimer.session(context) }
    val canSchedule = remember(context, resumed) { FocusTimer.canSchedule(context) }
    var panelOpen by rememberSaveable { mutableStateOf(false) }
    var confirmingEnd by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf(false) }
    var controlsLocked by rememberSaveable { mutableStateOf(false) }
    var backProgress by remember { mutableStateOf<Float?>(null) }
    var edgeDragActive by remember { mutableStateOf(false) }
    var panelMounted by remember { mutableStateOf(false) }
    val timerDraft = rememberClockTimerDraft()
    val stopwatch = remember(context) { ClockStopwatchState(context) }
    val pager = rememberPagerState(
        initialPage = if (timerPageRequested) ClockPage.Timer.centerIndex else ClockPage.Clock.centerIndex,
    ) { ClockPage.pageCount }
    val page = ClockPage.at(pager.currentPage)
    val scope = rememberCoroutineScope()
    fun goToPage(target: ClockPage) {
        scope.launch { pager.animateScrollToPage(target.nearestIndex(pager.currentPage)) }
    }
    LaunchedEffect(pager.settledPage) {
        val settled = pager.settledPage
        if (ClockPage.needsRecentering(settled)) {
            // The centered copy looks identical and shares the same tool state.
            pager.scrollToPage(ClockPage.at(settled).centerIndex)
        }
    }
    LaunchedEffect(timerPageRequested, controlsLocked, panelOpen, panelMounted) {
        if (timerPageRequested && !controlsLocked && !panelOpen && !panelMounted) {
            pager.animateScrollToPage(ClockPage.Timer.nearestIndex(pager.currentPage))
            onTimerPageOpened()
        }
    }
    val focus = LocalFocusManager.current
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    var windowWidth by remember { mutableIntStateOf(0) }
    val animatedPanelOffset by animateFloatAsState(
        backProgress ?: 0f, if (backProgress != null) snap() else tween(230), label = "Focus panel Back",
    )
    val exitDirection = when {
        backProgress == null -> direction
        (backProgress ?: 0f) < 0f -> -1
        else -> 1
    }
    fun closePanel() {
        focus.clearFocus()
        panelOpen = false
    }

    val routePanelEdge = panelOpen && resumed && windowFocused && !imeVisible && !confirmingEnd
    DisposableEffect(routePanelEdge) {
        if (routePanelEdge) {
            NavigationService.setClockPanelBackHandler { progress, committed ->
                edgeDragActive = progress != null
                if (panelOpen) {
                    if (committed) closePanel() else backProgress = progress
                }
            }
        }
        onDispose {
            if (routePanelEdge) {
                NavigationService.setClockPanelBackHandler(null)
                edgeDragActive = false
                if (panelOpen) backProgress = null
            }
        }
    }

    // The system Home gesture and power button remain available in Clock Mode.
    BackHandler(enabled = page != ClockPage.Clock && !controlsLocked && !panelMounted) {
        goToPage(ClockPage.Clock)
    }
    BackHandler(enabled = controlsLocked) {}
    PredictiveBackHandler(enabled = (panelOpen || panelMounted) && !confirmingEnd) { events ->
        var committed = false
        try {
            events.collect { event ->
                if (panelOpen && !edgeDragActive) {
                    val fromRight = event.swipeEdge == BackEventCompat.EDGE_RIGHT
                    val distance = if (fromRight) windowWidth - event.touchX else event.touchX
                    val progress = if (windowWidth > 0 && distance.isFinite()) {
                        (distance / windowWidth).coerceIn(0f, 1f)
                    } else event.progress * .30f
                    backProgress = if (fromRight) -progress else progress
                }
            }
            if (panelOpen && !edgeDragActive) {
                committed = true
                closePanel()
            }
        } finally {
            if (!committed && panelOpen && !edgeDragActive) backProgress = null
        }
    }

    LaunchedEffect(resumed, session) {
        if (!resumed) return@LaunchedEffect
        while (true) {
            wallTime = System.currentTimeMillis()
            elapsed = SystemClock.elapsedRealtime()
            val nextClockTick = 1_000 - wallTime % 1_000
            val deadline = session?.deadline ?: 0L
            val nextTimerTick = if (session?.paused == false && elapsed < deadline) 1 + (deadline - elapsed - 1) % 1_000 else nextClockTick
            delay(minOf(nextClockTick, nextTimerTick))
        }
    }

    val remaining = session?.remaining(elapsed) ?: 0L
    val phase = when {
        session == null -> FocusPanelPhase.Setup
        session.paused -> FocusPanelPhase.Paused
        remaining == 0L -> FocusPanelPhase.Complete
        else -> FocusPanelPhase.Running
    }
    Box(Modifier.fillMaxSize().background(Color.Black).onSizeChanged { windowWidth = it.width }) {
        BoxWithConstraints(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 14.dp, vertical = 4.dp)
                .then(if (panelOpen) Modifier.semantics { hideFromAccessibility() } else Modifier),
        ) {
            val fontScale = LocalDensity.current.fontScale
            val clockHeight = maxHeight
            val clockWidth = maxWidth
            VerticalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                userScrollEnabled = resumed && windowFocused && !controlsLocked &&
                    !panelOpen && !panelMounted && !imeVisible && !confirmingEnd,
            ) { index ->
                val settled = pager.settledPage == index
                Box(
                    Modifier.fillMaxSize().then(
                        if (settled) Modifier else Modifier.semantics { hideFromAccessibility() },
                    ),
                ) {
                    when (ClockPage.at(index)) {
                        ClockPage.Clock -> {
                            val now = Date(wallTime)
                            val time = timeFormat.format(now)
                            val clockSize = (minOf(
                                clockWidth.value / (time.length.coerceAtLeast(5) * .68f),
                                clockHeight.value * .48f,
                            ) / fontScale).sp
                            Column(
                                modifier = Modifier.align(Alignment.Center).fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(dateFormat.format(now), color = Color(0xFFB2B5A9),
                                    style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                                Text(time, color = MaterialTheme.colorScheme.onSurface, fontSize = clockSize,
                                    fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, maxLines = 1)
                            }
                        }
                        ClockPage.Timer -> ClockCountdownPage(
                            draft = timerDraft,
                            visible = settled && resumed,
                            controlsEnabled = !controlsLocked,
                            canSchedule = canSchedule,
                            onStart = { start(ClockTimer, it) },
                            onPermission = requestExactAlarm,
                        )
                        ClockPage.Stopwatch -> ClockStopwatchPage(
                            state = stopwatch,
                            visible = settled && resumed,
                            controlsEnabled = !controlsLocked,
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = !controlsLocked && !panelOpen,
                modifier = Modifier.align(Alignment.TopCenter),
                enter = fadeIn(), exit = fadeOut(),
            ) {
                ClockPagePicker(page, enabled = !controlsLocked && !panelOpen && !panelMounted, onSelect = ::goToPage)
            }
            AnimatedVisibility(
                visible = !controlsLocked, modifier = Modifier.align(Alignment.TopStart),
                enter = fadeIn(), exit = fadeOut(),
            ) {
                IconButton(
                    onClick = { if (page == ClockPage.Clock) close() else goToPage(ClockPage.Clock) },
                    enabled = !controlsLocked && !panelOpen && !panelMounted,
                ) {
                    Icon(painterResource(R.drawable.ss_back),
                        stringResource(if (page == ClockPage.Clock) R.string.clock_mode_exit else R.string.clock_page_clock),
                        tint = MaterialTheme.colorScheme.onSurface)
                }
            }
            AnimatedContent(
                targetState = controlsLocked,
                modifier = Modifier.align(Alignment.TopEnd),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "Clock controls lock",
            ) { locked ->
                if (locked) {
                    HoldToUnlock(
                        enabled = controlsLocked && resumed && !panelOpen,
                        unlock = { controlsLocked = false },
                    )
                } else {
                    TextButton(onClick = { controlsLocked = true }, enabled = !controlsLocked && !panelOpen) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(painterResource(R.drawable.clock_unlocked), contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(stringResource(R.string.clock_controls_lock))
                        }
                    }
                }
            }
            ClockPlayingTrack(Modifier.align(Alignment.BottomStart).widthIn(max = maxWidth * .30f)
                .padding(horizontal = 10.dp, vertical = 12.dp))
            ClockBatteryStatus(resumed, Modifier.align(Alignment.BottomEnd).padding(horizontal = 10.dp, vertical = 12.dp))
            AnimatedVisibility(
                visible = ClockPage.at(pager.settledPage) == ClockPage.Clock && !pager.isScrollInProgress,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = fadeIn(), exit = fadeOut(),
            ) {
                AnimatedContent(
                    targetState = phase,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "Focus timer state",
                ) { shown ->
                    val label = when (shown) {
                        FocusPanelPhase.Setup -> stringResource(R.string.clock_focus)
                        FocusPanelPhase.Running -> stringResource(R.string.clock_focus_left, focusCountdown(remaining))
                        FocusPanelPhase.Paused -> stringResource(R.string.clock_focus_paused) + " · " + focusCountdown(remaining)
                        FocusPanelPhase.Complete -> stringResource(R.string.clock_focus_done)
                    }
                    if (controlsLocked) {
                        if (shown != FocusPanelPhase.Setup) Text(label, color = MaterialTheme.colorScheme.primary)
                    } else {
                        FilledTonalButton(
                            onClick = {
                                backProgress = null
                                error = false
                                panelOpen = true
                            },
                            enabled = !panelOpen && !panelMounted && page == ClockPage.Clock && shown == phase,
                        ) { Text(label) }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = panelOpen,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(220)),
        ) {
            // Keep Back routed to the outgoing panel until both the overlay and its animation finish.
            DisposableEffect(Unit) {
                panelMounted = true
                onDispose { panelMounted = false }
            }
            FocusTimerPanel(
                panelMotion = Modifier.animateEnterExit(
                    enter = slideInHorizontally(tween(250)) { it / 14 * direction },
                    exit = slideOutHorizontally(tween(220)) { it / 5 * exitDirection },
                ).graphicsLayer {
                    translationX = windowWidth * (backProgress ?: animatedPanelOffset)
                },
                phase = phase,
                session = session,
                remaining = remaining,
                interactive = panelOpen && backProgress == null && !confirmingEnd,
                canSchedule = canSchedule,
                error = error,
                onClose = ::closePanel,
                onPermission = requestExactAlarm,
                onStart = { duration ->
                    elapsed = SystemClock.elapsedRealtime()
                    error = !start(FocusTimer, duration)
                },
                onPause = { FocusTimer.pause(context) },
                onResume = {
                    elapsed = SystemClock.elapsedRealtime()
                    error = !FocusTimer.resume(context)
                },
                onEnd = {
                    if (phase == FocusPanelPhase.Complete) {
                        FocusTimer.stop(context)
                        closePanel()
                    } else confirmingEnd = true
                },
            )
        }
    }

    if (confirmingEnd) {
        AlertDialog(
            onDismissRequest = { confirmingEnd = false },
            title = { Text(stringResource(R.string.clock_focus_cancel_title)) },
            text = { Text(stringResource(R.string.clock_focus_cancel_desc)) },
            confirmButton = {
                TextButton(onClick = {
                    FocusTimer.stop(context)
                    confirmingEnd = false
                    closePanel()
                }) { Text(stringResource(R.string.clock_focus_end)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingEnd = false }) { Text(stringResource(R.string.clock_focus_keep)) }
            },
        )
    }
}

@Composable
private fun ClockPlayingTrack(modifier: Modifier) {
    val playingTrack by MediaAccessService.playingTrack.collectAsState()
    AnimatedContent(
        targetState = playingTrack,
        modifier = modifier,
        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
        label = "Clock now playing",
    ) { track ->
        if (track != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(
                    painterResource(R.drawable.ss_music), contentDescription = null,
                    modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.primary,
                )
                Column {
                    Text(track.title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    track.artist?.takeIf(String::isNotBlank)?.let { artist ->
                        Text(artist, color = Color(0xFFB2B5A9), style = MaterialTheme.typography.labelMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

private data class ClockBattery(val percent: Int, val charging: Boolean)

@Composable
private fun ClockBatteryStatus(resumed: Boolean, modifier: Modifier) {
    val context = LocalContext.current.applicationContext
    var battery by remember { mutableStateOf<ClockBattery?>(null) }
    DisposableEffect(context, resumed) {
        if (!resumed) return@DisposableEffect onDispose {}
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 0)
                battery = if (scale > 0 && level in 0..scale &&
                    intent.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true)
                ) {
                    val charging = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN) ==
                        BatteryManager.BATTERY_STATUS_CHARGING
                    ClockBattery((level * 100f / scale).roundToInt(), charging)
                } else null
            }
        }
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { context.unregisterReceiver(receiver) }
    }
    battery?.let { state ->
        val label = stringResource(
            if (state.charging) R.string.clock_battery_charging else R.string.clock_battery_level,
            state.percent,
        )
        val tint by animateColorAsState(
            if (state.charging) MaterialTheme.colorScheme.primary else Color(0xFFB2B5A9),
            label = "Clock battery charging tint",
        )
        Row(
            modifier.clearAndSetSemantics { contentDescription = label },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Crossfade(state.charging, label = "Clock battery charging icon") { charging ->
                Icon(
                    painterResource(if (charging) R.drawable.clock_battery_charging else R.drawable.clock_battery),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = tint,
                )
            }
            Text(stringResource(R.string.clock_battery_percent, state.percent),
                style = MaterialTheme.typography.labelLarge, color = tint)
        }
    }
}

private const val UnlockHoldMillis = 2_000L

@Composable
private fun HoldToUnlock(enabled: Boolean, unlock: () -> Unit) {
    val onUnlock by rememberUpdatedState(unlock)
    var holdStartedAt by remember { mutableLongStateOf(0L) }
    var progress by remember { mutableFloatStateOf(0f) }
    val label = stringResource(R.string.clock_controls_unlock)
    LaunchedEffect(enabled, holdStartedAt) {
        if (!enabled) {
            holdStartedAt = 0L
            return@LaunchedEffect
        }
        val startedAt = holdStartedAt
        if (startedAt == 0L) return@LaunchedEffect
        while (holdStartedAt == startedAt && progress < 1f) {
            withFrameNanos {
                if (holdStartedAt == startedAt) {
                    progress = ((SystemClock.uptimeMillis() - startedAt).toFloat() / UnlockHoldMillis).coerceIn(0f, 1f)
                }
            }
        }
        if (holdStartedAt == startedAt) {
            holdStartedAt = 0L
            onUnlock()
        }
    }

    Box(
        modifier = Modifier.heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (enabled) onLongClick(label = label) {
                    if (holdStartedAt == 0L) {
                        progress = 0f
                        holdStartedAt = SystemClock.uptimeMillis()
                    }
                    true
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    progress = 0f
                    holdStartedAt = SystemClock.uptimeMillis()
                    try {
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed || change.isConsumed ||
                                event.changes.any { it.id != down.id && it.pressed } ||
                                change.position.x !in 0f..size.width.toFloat() ||
                                change.position.y !in 0f..size.height.toFloat()
                            ) break
                        } while (holdStartedAt != 0L)
                    } finally {
                        holdStartedAt = 0L
                    }
                }
            }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(
                painterResource(R.drawable.clock_locked), contentDescription = null,
                modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary,
            )
            Text(label, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
        AnimatedVisibility(
            visible = enabled && holdStartedAt != 0L, modifier = Modifier.matchParentSize(),
            enter = fadeIn(), exit = fadeOut(),
        ) {
            Box(Modifier.fillMaxSize()) {
                LinearProgressIndicator(
                    progress = { progress }, modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                )
            }
        }
    }
}
