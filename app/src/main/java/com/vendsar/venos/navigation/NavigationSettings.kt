package com.vendsar.venos.navigation

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vendsar.venos.NavigationService
import com.vendsar.venos.R
import com.vendsar.venos.SystemNavigationAction
import kotlinx.coroutines.delay
import kotlin.math.abs

/** What the navigation settings need from the Activity: consent, the shared status message and actions. */
internal interface NavigationSettingsHost {
    val navigationConsent: Boolean
    fun setNavigationConsent(granted: Boolean)
    var navigationMessage: String
    val detectedApps: Int
    /** Reconnects in a scope that outlives the Studio page, then calls [onDone]. */
    fun reconnectNavigation(onDone: () -> Unit)
    fun runNavigation(action: Int)
    fun openSettings(action: String)
}

/** UI state of the navigation settings, kept for as long as Studio is shown, across its pages. */
@Stable
internal class NavigationSettingsState(
    val connected: Boolean,
    confirm: MutableState<Boolean>,
    reconnecting: MutableState<Boolean>,
    shortcutAction: MutableState<SystemNavigationAction>,
    edgeGestures: MutableState<Boolean>,
    keepGestureBar: MutableState<Boolean>,
) {
    var confirm by confirm
    var reconnecting by reconnecting
    var shortcutAction by shortcutAction
    var edgeGestures by edgeGestures
    var keepGestureBar by keepGestureBar
    val active get() = connected && edgeGestures
}

@Composable
internal fun rememberNavigationSettingsState(): NavigationSettingsState {
    val context = LocalContext.current
    val connected = NavigationService.connected != null
    val confirm = rememberSaveable { mutableStateOf(false) }
    val reconnecting = remember { mutableStateOf(false) }
    val shortcutAction = remember { mutableStateOf(NavigationService.shortcutAction(context)) }
    val edgeGestures = remember(connected) { mutableStateOf(NavigationService.gesturesEnabled(context)) }
    val keepGestureBar = remember(connected) { mutableStateOf(NavigationService.keepsGestureBar(context)) }
    return NavigationSettingsState(connected, confirm, reconnecting, shortcutAction, edgeGestures, keepGestureBar)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NavigationDiagnostics(host: NavigationSettingsHost, state: NavigationSettingsState, deviceInfo: List<String>) {
    val context = LocalContext.current
    val connected = state.connected
    val highlightDescription = stringResource(R.string.nav_zone_highlight_description)
    NavigationLogButton()
    TextButton(onClick = { host.openSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) }) {
        Text(stringResource(R.string.studio_badge_access))
    }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.studio_nav_highlight), Modifier.weight(1f))
        Switch(
            checked = NavigationService.navigationZonePreview,
            onCheckedChange = NavigationService::updateNavigationZonePreview,
            modifier = Modifier.semantics { contentDescription = highlightDescription },
        )
    }
    Text(stringResource(R.string.nav_zone_highlight_hint))
    deviceInfo.forEach { Text(it) }
    Text(stringResource(R.string.nav_detected_apps, host.detectedApps))
    Text(stringResource(R.string.nav_test_status, stringResource(when {
        connected -> R.string.nav_status_connected
        host.navigationConsent -> R.string.nav_status_waiting
        else -> R.string.nav_status_off
    })))
    if (host.navigationMessage.isNotEmpty()) Text(host.navigationMessage)
    if (!host.navigationConsent) {
        OutlinedButton(onClick = { state.confirm = true }) { Text(stringResource(R.string.nav_set_up_test)) }
        return
    }
    if (!connected && NavigationService.canReconnect(context)) {
        OutlinedButton(
            enabled = !state.reconnecting,
            onClick = {
                state.reconnecting = true
                host.navigationMessage = ""
                host.reconnectNavigation { state.reconnecting = false }
            },
        ) { Text(stringResource(if (state.reconnecting) R.string.nav_reconnecting else R.string.nav_reconnect)) }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { host.openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS) }) {
            Text(stringResource(R.string.nav_accessibility_settings))
        }
        TextButton(onClick = {
            host.setNavigationConsent(false)
            host.navigationMessage = context.getString(R.string.nav_test_turned_off)
        }) { Text(stringResource(R.string.nav_revoke_consent)) }
    }
    if (!connected) return
    NavigationPad(host::runNavigation)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.nav_cross_app_gestures), Modifier.weight(1f))
        Switch(checked = state.edgeGestures, onCheckedChange = {
            NavigationService.setGesturesEnabled(context, it)
            state.edgeGestures = it
        })
    }
    if (state.edgeGestures && context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
        PackageManager.PERMISSION_GRANTED
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.nav_hide_three_buttons), Modifier.weight(1f))
            Switch(checked = state.keepGestureBar, onCheckedChange = {
                NavigationService.setKeepsGestureBar(context, it)
                state.keepGestureBar = it
            })
        }
    }
    if (state.edgeGestures) Text(stringResource(R.string.nav_edge_gestures_hint))
    Text(stringResource(R.string.nav_shortcut_title))
    Text(stringResource(R.string.nav_shortcut_hint))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SystemNavigationAction.entries.forEach { action ->
            FilterChip(
                selected = state.shortcutAction == action,
                onClick = {
                    state.shortcutAction = action
                    NavigationService.setShortcutAction(context, action)
                },
                label = { Text(stringResource(action.label)) },
            )
        }
    }
}

@Composable
internal fun NavigationConsentDialog(host: NavigationSettingsHost, state: NavigationSettingsState) {
    if (!state.confirm) return
    AlertDialog(
        onDismissRequest = { state.confirm = false },
        title = { Text(stringResource(R.string.nav_consent_title)) },
        text = {
            Text(stringResource(R.string.nav_consent_text))
        },
        confirmButton = {
            TextButton(onClick = {
                host.setNavigationConsent(true)
                state.confirm = false
                host.openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            }) { Text(stringResource(R.string.nav_consent_accept)) }
        },
        dismissButton = { TextButton(onClick = { state.confirm = false }) { Text(stringResource(R.string.ent_cancel)) } },
    )
}

@Composable
private fun NavigationLogButton() {
    val context = LocalContext.current
    var failuresOnly by remember { mutableStateOf<Boolean?>(null) }
    TextButton(onClick = { failuresOnly = true }) {
        Text(stringResource(R.string.nav_log_open))
    }
    failuresOnly?.let { failures ->
        var entriesToShow by remember(failures) {
            mutableStateOf(NavigationLog.read(context, failuresOnly = failures))
        }
        var status by remember { mutableStateOf("") }
        var lastSwipe by remember { mutableStateOf<String?>(null) }
        var lastAction by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(failures) {
            while (true) {
                val service = NavigationService.connected
                status = if (service != null) {
                    context.getString(R.string.nav_service_connected, service.diagnosticStatus())
                } else {
                    context.getString(R.string.nav_service_disconnected)
                }
                lastSwipe = NavigationLog.lastStage(context, "last_swipe")
                lastAction = NavigationLog.lastStage(context, "last_action")
                entriesToShow = NavigationLog.read(context, failuresOnly = failures)
                delay(2_000)
            }
        }
        AlertDialog(
            onDismissRequest = { failuresOnly = null },
            title = { Text(stringResource(R.string.nav_log_title)) },
            text = {
                Column(
                    Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(status)
                    Text(stringResource(R.string.nav_last_swipe, lastSwipe ?: stringResource(R.string.nav_not_recorded)))
                    Text(stringResource(R.string.nav_last_action, lastAction ?: stringResource(R.string.nav_not_recorded)))
                    TextButton(onClick = { failuresOnly = !failures }) {
                        Text(stringResource(if (failures) R.string.nav_log_show_all else R.string.nav_log_show_failures))
                    }
                    if (entriesToShow.isEmpty()) Text(stringResource(if (failures) R.string.nav_log_no_failures else R.string.nav_log_empty))
                    entriesToShow.forEach { Text(it) }
                }
            },
            confirmButton = { TextButton(onClick = { failuresOnly = null }) { Text(stringResource(R.string.nav_log_close)) } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NavigationPad(runNavigation: (Int) -> Unit) {
    val threshold = with(LocalDensity.current) { 56.dp.toPx() }
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
        Box(
            modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp)
                .pointerInput(threshold) {
                    var distance = Offset.Zero
                    detectDragGestures(
                        onDragStart = { distance = Offset.Zero },
                        onDragEnd = {
                            val horizontal = abs(distance.x)
                            val vertical = abs(distance.y)
                            when {
                                horizontal >= threshold && horizontal > vertical ->
                                    runNavigation(AccessibilityService.GLOBAL_ACTION_BACK)
                                distance.y <= -threshold ->
                                    runNavigation(AccessibilityService.GLOBAL_ACTION_HOME)
                                distance.y >= threshold ->
                                    runNavigation(AccessibilityService.GLOBAL_ACTION_RECENTS)
                            }
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            distance += amount
                        },
                    )
                }.padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.nav_pad_hint))
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { runNavigation(AccessibilityService.GLOBAL_ACTION_BACK) }) { Text(stringResource(R.string.nav_action_back)) }
        TextButton(onClick = { runNavigation(AccessibilityService.GLOBAL_ACTION_HOME) }) { Text(stringResource(R.string.nav_action_home)) }
        TextButton(onClick = { runNavigation(AccessibilityService.GLOBAL_ACTION_RECENTS) }) { Text(stringResource(R.string.nav_action_recents)) }
        TextButton(onClick = { runNavigation(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS) }) { Text(stringResource(R.string.nav_action_control_center)) }
    }
}
