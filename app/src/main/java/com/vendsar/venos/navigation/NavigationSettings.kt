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
            modifier = Modifier.semantics { contentDescription = "Warnai zona navigasi bawah" },
        )
    }
    Text("Kembali ke Home atau buka aplikasi lain dengan gestur VenOS aktif. Warna menunjukkan zona sapuan. Area kanan yang kosong tetap transparan.")
    deviceInfo.forEach { Text(it) }
    Text("Aplikasi terdeteksi · ${host.detectedApps}")
    Text("Navigasi uji · " + when {
        connected -> "Terhubung"
        host.navigationConsent -> "Menunggu aktivasi di Pengaturan"
        else -> "Nonaktif"
    })
    if (host.navigationMessage.isNotEmpty()) Text(host.navigationMessage)
    if (!host.navigationConsent) {
        OutlinedButton(onClick = { state.confirm = true }) { Text("Siapkan uji navigasi") }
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
        ) { Text(if (state.reconnecting) "Menyambungkan…" else "Sambungkan ulang navigasi") }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { host.openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS) }) {
            Text("Pengaturan aksesibilitas")
        }
        TextButton(onClick = {
            host.setNavigationConsent(false)
            host.navigationMessage = "Uji navigasi dimatikan."
        }) { Text("Cabut persetujuan") }
    }
    if (!connected) return
    NavigationPad(host::runNavigation)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Gestur lintas aplikasi", Modifier.weight(1f))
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
            Text("Sembunyikan tiga tombol di VenOS", Modifier.weight(1f))
            Switch(checked = state.keepGestureBar, onCheckedChange = {
                NavigationService.setKeepsGestureBar(context, it)
                state.keepGestureBar = it
            })
        }
    }
    if (state.edgeGestures) Text("Geser dari samping untuk Kembali. Geser naik dari bawah untuk Home, atau tahan sebelum melepas untuk Recents.")
    Text("Tindakan tombol aksesibilitas")
    Text("Pilih aksi di sini, lalu tambahkan pintasan VenOS di Pengaturan aksesibilitas Android.")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SystemNavigationAction.entries.forEach { action ->
            FilterChip(
                selected = state.shortcutAction == action,
                onClick = {
                    state.shortcutAction = action
                    NavigationService.setShortcutAction(context, action)
                },
                label = { Text(action.label) },
            )
        }
    }
}

@Composable
internal fun NavigationConsentDialog(host: NavigationSettingsHost, state: NavigationSettingsState) {
    if (!state.confirm) return
    AlertDialog(
        onDismissRequest = { state.confirm = false },
        title = { Text("Izinkan uji navigasi?") },
        text = {
            Text("VenOS memakai aksi aksesibilitas Android untuk Kembali, Home, aplikasi terbaru, dan pusat kontrol. Tombol aksesibilitas Android juga dapat menjalankan satu aksi pilihan saat aplikasi lain terbuka. Layanan tidak membaca isi layar.")
        },
        confirmButton = {
            TextButton(onClick = {
                host.setNavigationConsent(true)
                state.confirm = false
                host.openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            }) { Text("Setuju dan buka Pengaturan") }
        },
        dismissButton = { TextButton(onClick = { state.confirm = false }) { Text("Batal") } },
    )
}

@Composable
private fun NavigationLogButton() {
    val context = LocalContext.current
    var failuresOnly by remember { mutableStateOf<Boolean?>(null) }
    TextButton(onClick = { failuresOnly = true }) {
        Text("Lihat log navigasi")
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
                    "Layanan terhubung · ${service.diagnosticStatus()}"
                } else {
                    "Layanan tidak terhubung"
                }
                lastSwipe = NavigationLog.lastStage(context, "last_swipe")
                lastAction = NavigationLog.lastStage(context, "last_action")
                entriesToShow = NavigationLog.read(context, failuresOnly = failures)
                delay(2_000)
            }
        }
        AlertDialog(
            onDismissRequest = { failuresOnly = null },
            title = { Text("Log navigasi") },
            text = {
                Column(
                    Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(status)
                    Text("Sapuan di zona terakhir · ${lastSwipe ?: "belum tercatat"}")
                    Text("Aksi terakhir · ${lastAction ?: "belum tercatat"}")
                    TextButton(onClick = { failuresOnly = !failures }) {
                        Text(if (failures) "Tampilkan semua catatan" else "Tampilkan kegagalan saja")
                    }
                    if (entriesToShow.isEmpty()) Text(if (failures) "Belum ada kegagalan tercatat." else "Belum ada catatan navigasi.")
                    entriesToShow.forEach { Text(it) }
                }
            },
            confirmButton = { TextButton(onClick = { failuresOnly = null }) { Text("Tutup") } },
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
            Text("Geser samping untuk Back, ke atas untuk Home, atau ke bawah untuk Recents.")
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { runNavigation(AccessibilityService.GLOBAL_ACTION_BACK) }) { Text("Back") }
        TextButton(onClick = { runNavigation(AccessibilityService.GLOBAL_ACTION_HOME) }) { Text("Home") }
        TextButton(onClick = { runNavigation(AccessibilityService.GLOBAL_ACTION_RECENTS) }) { Text("Recents") }
        TextButton(onClick = { runNavigation(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS) }) { Text("Pusat kontrol") }
    }
}
