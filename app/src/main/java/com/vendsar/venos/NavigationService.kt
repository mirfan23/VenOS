package com.vendsar.venos

import androidx.annotation.StringRes
import android.accessibilityservice.AccessibilityButtonController
import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.Manifest
import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.content.res.Configuration
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.vendsar.venos.navigation.InterruptedReconnect
import com.vendsar.venos.navigation.interruptedReconnect
import com.vendsar.venos.navigation.NavigationEdges
import com.vendsar.venos.navigation.NavigationLog

internal class NavigationService : AccessibilityService() {
    private val edges by lazy { NavigationEdges(this) }
    private var foregroundPackage: CharSequence? = null
    private val handler = Handler(Looper.getMainLooper())
    private var observingBarMode = false
    private var observingScreen = false
    private val screenObserver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refreshEdges(when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> "layar mati"
                Intent.ACTION_USER_PRESENT -> "layar dibuka"
                else -> "layar menyala"
            })
        }
    }
    private var unbound = false
    private var usingSystemButtonsAfterZoneFailure = false
    private var guardBound = false
    private var guardReady = false
    private val buttonGuard = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            guardReady = true
            refreshEdges("penjaga tombol tersambung")
        }

        override fun onServiceDisconnected(name: ComponentName) {
            guardReady = false
            restoreButtonsIfHome()
        }

        override fun onBindingDied(name: ComponentName) {
            onServiceDisconnected(name)
            releaseButtonGuard()
            updateButtonGuard()
        }
    }

    private fun updateButtonGuard() {
        val needed = !unbound && keepsGestureBar(this) && canScheduleRecovery(this)
        if (needed && !guardBound) {
            guardBound = bindService(Intent(this, NavigationButtonGuard::class.java), buttonGuard, BIND_AUTO_CREATE)
        } else if (!needed) {
            releaseButtonGuard()
        }
    }

    private fun releaseButtonGuard() {
        if (guardBound) unbindService(buttonGuard)
        guardBound = false
        guardReady = false
    }
    private val barSettingObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) = refreshEdges("bilah")
    }
    private val restoreBarMode = Runnable {
        if (shouldRestoreGestureBar() && !edges.gestureBarEnabled()) setGestureBar(true)
    }

    private fun shouldRestoreGestureBar(): Boolean =
        guardReady && foregroundPackage != SystemUi && canUseGestureBar() && !usingSystemButtonsAfterZoneFailure

    private fun canUseGestureBar(): Boolean =
        !unbound && connected === this && gesturesEnabled(this) && hasConsent(this) &&
            !isBankingPaused(this) &&
            keepsGestureBar(this) &&
            checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED &&
            getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME) &&
            screenAvailable()

    private fun screenAvailable(): Boolean =
        getSystemService(PowerManager::class.java).isInteractive &&
            !getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked

    private fun setGestureBar(enabled: Boolean): Boolean =
        runCatching {
            Settings.Global.putInt(contentResolver, NavigationEdges.GestureBarSetting, if (enabled) 1 else 0)
        }.getOrDefault(false)

    private fun fallBackToSystemButtons() {
        if (!canUseGestureBar() || !edges.gestureBarEnabled() || !setGestureBar(false)) return
        usingSystemButtonsAfterZoneFailure = true
        handler.removeCallbacks(restoreBarMode)
        edges.hide()
        NavigationLog.record(this, "Tombol sistem dipulihkan karena zona gestur tidak siap", failure = true)
    }

    private fun refreshGesturePreference() {
        usingSystemButtonsAfterZoneFailure = false
        updateButtonGuard()
        refreshEdges("pengaturan")
    }

    private fun restoreButtonsIfHome() {
        handler.removeCallbacks(restoreBarMode)
        if (checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED &&
            getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME) && edges.gestureBarEnabled()
        ) setGestureBar(false)
    }

    fun handleLauncherHomeGesture() {
        if (launcherHomeVisible) launcherHomeAction?.invoke()
    }

    private fun refreshEdges(trigger: String) {
        if (unbound) return
        if (shouldRestoreGestureBar() && !edges.gestureBarEnabled() && !handler.hasCallbacks(restoreBarMode)) {
            handler.postDelayed(restoreBarMode, 550)
        }
        val active = foregroundPackage
        val unlocked = screenAvailable()
        val reason = when {
            isBankingPaused(this) -> "navigasi bank".also { edges.hide() }
            !gesturesEnabled(this) || !hasConsent(this) -> "nonaktif".also { edges.hide() }
            !unlocked -> "terkunci".also { edges.hide() }
            usingSystemButtonsAfterZoneFailure -> "tombol sistem".also { edges.hide() }
            active == SystemUi -> "jendela SystemUI".also { edges.hide() }
            clockPanelBack != null && edges.gestureBarEnabled() -> "Focus Timer".also {
                if (!edges.show(homeOnly = true, panelOnly = true, onPanelBack = clockPanelBack)) fallBackToSystemButtons()
            }
            launcherHomeVisible && edges.gestureBarEnabled() -> "Home".also {
                if (!edges.show(homeOnly = true, onPanelBack = queueEdgeBack)) fallBackToSystemButtons()
            }
            launcherForeground -> "VenOS di depan".also { edges.hide() }
            active == packageName -> "jendela VenOS".also { edges.hide() }
            else -> "aplikasi lain".also { if (!edges.show()) fallBackToSystemButtons() }
        }
        recordDecision(trigger, reason)
    }

    private var lastDecision: String? = null

    private fun recordDecision(trigger: String, reason: String) {
        val result = "${edges.installedCount()} zona terpasang"
        android.util.Log.i(LogTag, "trigger=$trigger reason=$reason source=$lastSource installed=${edges.installedCount()}")
        val decision = "$reason|$result"
        if (decision == lastDecision) return
        lastDecision = decision
        NavigationLog.record(this, "Zona · $reason · $result · pemicu $trigger · sumber $lastSource")
        NavigationLog.recordStage(this, "last_edges", "$reason · $result · pemicu $trigger")
        handler.removeCallbacks(verifyZones)
        if (edges.installedCount() > 0) handler.postDelayed(verifyZones, 1_000)
    }

    private val verifyZones = Runnable {
        val installed = edges.installedCount()
        val ready = edges.readyCount()
        android.util.Log.i(LogTag, "verify installed=$installed ready=$ready")
        if (ready < installed) {
            NavigationLog.record(this, "Zona · $ready dari $installed zona siap 1 detik setelah dipasang", failure = true)
            fallBackToSystemButtons()
        }
    }

    private var lastSource = "belum ada"

    private fun describeSource(event: AccessibilityEvent): String = when (event.packageName) {
        packageName -> "VenOS"
        SystemUi -> "SystemUI ${event.className?.toString()?.substringAfterLast('.') ?: "?"} " +
            "perubahan ${event.contentChangeTypes}"
        else -> "aplikasi lain"
    }

    private val buttonCallback = object : AccessibilityButtonController.AccessibilityButtonCallback() {
        override fun onClicked(controller: AccessibilityButtonController) {
            if (hasConsent(this@NavigationService)) {
                val action = shortcutAction(this@NavigationService)
                performLoggedAction(action.action, "Pintasan · ${getString(action.label)}")
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        unbound = false
        usingSystemButtonsAfterZoneFailure = false
        systemUiWasInFront = windowPreferences.getBoolean(SystemUiInFront, false)
        if (systemUiWasInFront) foregroundPackage = SystemUi
        if (hasConsent(this) && !isBankingPaused(this)) {
            NavigationLog.serviceStarted(this)
            connected = this
            NavigationLog.record(this, "Layanan navigasi terhubung")
            NavigationRecoveryJob.updateSchedule(this)
            if (keepsGestureBar(this)) restoreButtonsIfHome()
            updateButtonGuard()
            QuickControlsWidget.refresh(this)
            accessibilityButtonController.registerAccessibilityButtonCallback(buttonCallback)
            if (!observingBarMode) {
                contentResolver.registerContentObserver(
                    Settings.Global.getUriFor(NavigationEdges.GestureBarSetting), false, barSettingObserver,
                )
                observingBarMode = true
            }
            if (!observingScreen) {
                val filter = IntentFilter(Intent.ACTION_SCREEN_OFF).apply {
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_USER_PRESENT)
                }
                ContextCompat.registerReceiver(this, screenObserver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
                observingScreen = true
            }
            refreshEdges("tersambung")
        } else disableSelf()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            onWindowsChanged(event.windowChanges)
            return
        }
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val source = event.packageName ?: return
        val kind = classifyWindowEvent(source, event.className, event.contentChangeTypes)
        when (kind) {
            WindowEvent.App -> foregroundPackage = source.also { appBeforeSystemUi = it }
            WindowEvent.SystemUiPanel -> foregroundPackage = source
            WindowEvent.SystemUiPanelClosed -> foregroundPackage = appBeforeSystemUi
            WindowEvent.SystemUiPassive -> Unit
        }
        rememberSystemUiWindow()
        if (kind != WindowEvent.SystemUiPassive) clearSystemUiFocusCheck()
        lastSource = describeSource(event)
        refreshEdges(
            when (kind) {
                WindowEvent.SystemUiPanelClosed -> "panel SystemUI tertutup"
                WindowEvent.SystemUiPassive -> "event SystemUI diabaikan"
                else -> "event"
            },
        )
        if (kind == WindowEvent.SystemUiPanel) startSystemUiFocusCheck()
    }

    /** Aplikasi terakhir di luar SystemUI. HyperOS tidak selalu mengirim event baru dari aplikasi itu setelah shade tertutup. */
    private var appBeforeSystemUi: CharSequence? = null

    // HyperOS memakai jendela NotificationShade untuk panel dan heads-up. Panel mengambil fokus input, heads-up dan
    // jendela SystemUI kecil lain tidak. TYPE_WINDOWS_CHANGED memberi tahu kapan fokus berubah tanpa membaca isi jendela.
    private var lastWindowsChangeAt: Long? = null
    private var lastFocusChangeAt: Long? = null
    private var systemUiEventAt: Long? = null
    private var systemUiWithoutFocus = false
    private val windowPreferences by lazy { getSharedPreferences("navigation", Context.MODE_PRIVATE) }
    private var systemUiWasInFront = false

    // Keep native buttons after a restart under an open shade until a window event clears it.
    private fun rememberSystemUiWindow() {
        val inFront = foregroundPackage == SystemUi
        if (inFront == systemUiWasInFront) return
        systemUiWasInFront = inFront
        windowPreferences.edit { putBoolean(SystemUiInFront, inFront) }
    }

    private fun onWindowsChanged(changes: Int) {
        val now = android.os.SystemClock.uptimeMillis()
        lastWindowsChangeAt = now
        if (changes and FocusChanges == 0) return
        lastFocusChangeAt = now
        if (systemUiWithoutFocus && foregroundPackage != SystemUi) {
            systemUiWithoutFocus = false
            foregroundPackage = SystemUi
            rememberSystemUiWindow()
            refreshEdges("fokus berpindah saat SystemUI tampil")
        }
    }

    private fun startSystemUiFocusCheck() {
        systemUiEventAt = android.os.SystemClock.uptimeMillis()
        handler.removeCallbacks(checkSystemUiFocus)
        handler.postDelayed(checkSystemUiFocus, SystemUiFocusGraceMs)
    }

    private fun clearSystemUiFocusCheck() {
        handler.removeCallbacks(checkSystemUiFocus)
        systemUiEventAt = null
        systemUiWithoutFocus = false
    }

    private val checkSystemUiFocus = Runnable {
        val eventAt = systemUiEventAt ?: return@Runnable
        systemUiEventAt = null
        val focus = systemUiFocus(eventAt, android.os.SystemClock.uptimeMillis(), lastFocusChangeAt, lastWindowsChangeAt)
        android.util.Log.i(LogTag, "systemui focus=$focus")
        when (focus) {
            SystemUiFocus.Taken -> NavigationLog.recordStage(this, "last_systemui", "panel mengambil fokus")
            SystemUiFocus.Unknown -> NavigationLog.record(this, "Zona · fokus SystemUI tidak dapat dipastikan, zona tetap disembunyikan")
            // Setelah layanan tersambung ulang, aplikasi di depan bisa belum pernah mengirim event. Status launcher
            // dan keyguard tetap diperiksa di refreshEdges, jadi aplikasi yang belum dikenal diperlakukan sebagai aplikasi lain.
            SystemUiFocus.NotTaken -> if (foregroundPackage == SystemUi) {
                systemUiWithoutFocus = true
                foregroundPackage = appBeforeSystemUi
                rememberSystemUiWindow()
                refreshEdges("SystemUI tampil tanpa mengambil fokus")
            }
        }
    }
    override fun onInterrupt() {
        NavigationLog.record(this, "Layanan navigasi diinterupsi Android", failure = true)
    }

    fun diagnosticStatus(): String {
        if (unbound) return getString(R.string.nav_service_unbinding)
        val zoneStatus = edges.status()
        if (android.os.Build.VERSION.SDK_INT < 30) return zoneStatus
        val available = systemActions.map { it.id }.toSet()
        val actions = listOf(SystemNavigationAction.Back, SystemNavigationAction.Home, SystemNavigationAction.Recents)
            .filter { it.action in available }.joinToString { getString(it.label) }
        return getString(R.string.nav_actions_available, zoneStatus, actions.ifBlank { getString(R.string.nav_actions_none) })
    }

    fun performLoggedAction(action: Int, label: String): Boolean {
        val started = android.os.SystemClock.elapsedRealtime()
        val result = runCatching { performGlobalAction(action) }
        val elapsed = android.os.SystemClock.elapsedRealtime() - started
        val outcome = result.fold(
            onSuccess = { if (it) "diterima Android" else "ditolak Android" },
            onFailure = { "gagal (${it.javaClass.simpleName})" },
        )
        NavigationLog.record(this, "$label · $outcome · ${elapsed} ms", failure = !result.getOrDefault(false))
        NavigationLog.recordStage(this, "last_action", "$label · $outcome")
        return result.getOrDefault(false)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        edges.hide()
        lastDecision = null
        refreshEdges("konfigurasi")
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        unbound = true
        handler.removeCallbacks(verifyZones)
        clearSystemUiFocusCheck()
        edges.hide()
        if (connected === this && keepsGestureBar(this)) restoreButtonsIfHome()
        releaseButtonGuard()
        if (connected === this && gesturesEnabled(this)) {
            NavigationLog.record(this, "Android melepas koneksi layanan navigasi", failure = true)
        }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (connected === this && keepsGestureBar(this)) restoreButtonsIfHome()
        releaseButtonGuard()
        handler.removeCallbacks(restoreBarMode)
        handler.removeCallbacks(verifyZones)
        clearSystemUiFocusCheck()
        if (observingScreen) {
            unregisterReceiver(screenObserver)
            observingScreen = false
        }
        if (observingBarMode) {
            contentResolver.unregisterContentObserver(barSettingObserver)
            observingBarMode = false
        }
        edges.hide()
        if (connected === this) {
            accessibilityButtonController.unregisterAccessibilityButtonCallback(buttonCallback)
            connected = null
            NavigationLog.serviceStopped(this)
            NavigationLog.record(this, "Layanan navigasi berhenti")
            QuickControlsWidget.refresh(this)
            if (unbound) recoverIfNeeded(applicationContext, "Layanan dilepas")
        }
        super.onDestroy()
    }

    companion object {
        internal const val SystemUi = "com.android.systemui"
        private const val SystemUiInFront = "system_ui_in_front"

        /**
         * Di HyperOS, shade dan Pusat kontrol mengirim event dari root FrameLayout. Saat shade tertutup,
         * SystemUI mengirim PANE_DISAPPEARED setelah event aplikasi di bawahnya. Perpindahan aplikasi juga
         * memicu event dari jendela SystemUI berkelas View biasa yang tidak mengambil fokus, kadang setelah
         * event aplikasi tujuan. Keduanya tidak berarti SystemUI menutupi aplikasi.
         */
        internal fun classifyWindowEvent(source: CharSequence, className: CharSequence?, changeTypes: Int): WindowEvent = when {
            source != SystemUi -> WindowEvent.App
            changeTypes and AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_DISAPPEARED != 0 &&
                changeTypes and AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_APPEARED == 0 -> WindowEvent.SystemUiPanelClosed
            className?.toString() == PlainView -> WindowEvent.SystemUiPassive
            else -> WindowEvent.SystemUiPanel
        }

        private const val PlainView = "android.view.View"

        /** Batas waktu sebelum event SystemUI tempat perubahan fokus masih dianggap terkait. */
        internal const val SystemUiFocusLeadMs = 500L
        /** Waktu tunggu sesudah event SystemUI untuk perubahan fokus yang datang terlambat. */
        internal const val SystemUiFocusGraceMs = 300L
        private const val FocusChanges = AccessibilityEvent.WINDOWS_CHANGE_FOCUSED

        /**
         * Panel dianggap mengambil fokus bila fokus berubah dalam jendela waktu di sekitar event SystemUI.
         * Bila tidak ada perubahan fokus tetapi event jendela lain terbukti sampai, SystemUI tampil tanpa fokus.
         * Tanpa event jendela sama sekali, hasilnya tidak dapat dipastikan dan zona tetap disembunyikan.
         */
        internal fun systemUiFocus(eventAt: Long, checkedAt: Long, lastFocusAt: Long?, lastWindowsAt: Long?): SystemUiFocus {
            val from = eventAt - SystemUiFocusLeadMs
            return when {
                lastFocusAt != null && lastFocusAt in from..checkedAt -> SystemUiFocus.Taken
                lastWindowsAt != null && lastWindowsAt in from..checkedAt -> SystemUiFocus.NotTaken
                else -> SystemUiFocus.Unknown
            }
        }
        private const val LogTag = "VenOSNav"

        var connected by mutableStateOf<NavigationService?>(null)
            private set

        fun lockScreen() {
            connected?.takeIf { hasConsent(it) }?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        }

        var navigationZonePreview by mutableStateOf(false)
            private set

        fun updateNavigationZonePreview(enabled: Boolean) {
            navigationZonePreview = enabled
            connected?.edges?.redraw()
        }

        private var launcherForeground = false
        private var launcherHomeVisible = false
        private var launcherHomeAction: (() -> Unit)? = null

        private var queueEdgeBack: ((Float?, Boolean) -> Unit)? = null
        private var clockPanelBack: ((Float?, Boolean) -> Unit)? = null

        fun setClockPanelBackHandler(handler: ((Float?, Boolean) -> Unit)?) {
            clockPanelBack = handler
            connected?.refreshEdges("focus-timer")
        }

        fun setQueueEdgeBackHandler(handler: ((Float?, Boolean) -> Unit)?) {
            queueEdgeBack = handler
            connected?.refreshEdges("antrean")
        }

        fun setLauncherVisibility(foreground: Boolean, homeVisible: Boolean, onHome: (() -> Unit)? = null) {
            launcherForeground = foreground
            launcherHomeVisible = homeVisible
            launcherHomeAction = onHome.takeIf { homeVisible }
            connected?.refreshEdges("launcher")
        }

        fun shortcutAction(context: Context): SystemNavigationAction {
            val stored = context.getSharedPreferences("navigation", Context.MODE_PRIVATE).getString("shortcut", null)
            return SystemNavigationAction.entries.firstOrNull { it.name == stored } ?: SystemNavigationAction.Recents
        }

        fun setShortcutAction(context: Context, action: SystemNavigationAction) {
            context.getSharedPreferences("navigation", Context.MODE_PRIVATE).edit { putString("shortcut", action.name) }
        }

        fun needsSystemButtons(context: Context): Boolean =
            isBankingPaused(context) || (connected == null && hasConsent(context) && gesturesEnabled(context))

        private const val EnabledServices = Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES

        private fun configuredServices(context: Context): List<String> =
            Settings.Secure.getString(context.contentResolver, EnabledServices).orEmpty()
                .split(':').filter { it.isNotBlank() }

        private fun isVenOSService(context: Context, value: String): Boolean =
            ComponentName.unflattenFromString(value) == ComponentName(context, NavigationService::class.java)

        fun isEnabledInSettings(context: Context): Boolean =
            configuredServices(context).any { isVenOSService(context, it) }

        private const val BankingPaused = "banking_navigation_paused"

        fun isBankingPaused(context: Context): Boolean =
            context.getSharedPreferences("navigation", Context.MODE_PRIVATE).getBoolean(BankingPaused, false)

        private fun setBankingPaused(context: Context, paused: Boolean): Boolean {
            val edit = context.getSharedPreferences("navigation", Context.MODE_PRIVATE).edit()
            if (paused) edit.putBoolean(BankingPaused, true) else edit.remove(BankingPaused)
            return edit.commit()
        }

        /** Set while a reconnect has removed VenOS from the accessibility list and not yet added it back. */
        private const val ReconnectPending = "navigation_reconnect_pending"

        private fun isReconnectPending(context: Context): Boolean =
            context.getSharedPreferences("navigation", Context.MODE_PRIVATE).getBoolean(ReconnectPending, false)

        // The KTX edit drops commit()'s result, which tells whether the marker reached disk.
        @SuppressLint("UseKtx")
        private fun setReconnectPending(context: Context, pending: Boolean): Boolean {
            val edit = context.getSharedPreferences("navigation", Context.MODE_PRIVATE).edit()
            if (pending) edit.putBoolean(ReconnectPending, true) else edit.remove(ReconnectPending)
            return edit.commit()
        }

        /**
         * Adds VenOS back when a reconnect removed it and the process died before adding it back, for example after a
         * force-stop. A service the user turned off has no marker and stays off.
         */
        private suspend fun finishInterruptedReconnect(context: Context) = reconnectLock.withLock {
            val action = interruptedReconnect(
                pending = isReconnectPending(context),
                registered = isEnabledInSettings(context),
                consent = hasConsent(context),
                bankingPaused = isBankingPaused(context),
                canWriteSettings = hasRecoveryPermission(context),
            )
            when (action) {
                InterruptedReconnect.None, InterruptedReconnect.Wait -> Unit
                InterruptedReconnect.Forget -> setReconnectPending(context, false)
                InterruptedReconnect.AddBack -> if (setRegistered(context, true)) {
                    setReconnectPending(context, false)
                    NavigationLog.record(context, "Layanan navigasi didaftarkan kembali setelah penyambungan ulang terputus", failure = true)
                }
            }
        }

        private fun setRegistered(context: Context, enabled: Boolean): Boolean = try {
            val existing = configuredServices(context)
            val remaining = existing.filterNot { isVenOSService(context, it) }
            val updated = if (enabled) remaining + ComponentName(context, NavigationService::class.java).flattenToString() else remaining
            Settings.Secure.putString(context.contentResolver, EnabledServices, updated.joinToString(":"))
        } catch (_: SecurityException) {
            false
        }

        /** Disable the real Android service and wait for it to detach before starting a banking app. */
        suspend fun pauseForBanking(context: Context): Boolean = reconnectLock.withLock {
            if (!isEnabledInSettings(context) && connected == null && !isBankingPaused(context)) return@withLock true
            if (!hasRecoveryPermission(context) || !hasConsent(context)) return@withLock false
            if (!setBankingPaused(context, true)) return@withLock false
            NavigationRecoveryJob.updateSchedule(context)
            if (!setRegistered(context, false)) return@withLock false
            connected?.disableSelf()
            restoreOwnedSystemButtons(context)
            repeat(30) {
                val buttonsReady = !context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME) ||
                    Settings.Global.getInt(context.contentResolver, NavigationEdges.GestureBarSetting, 0) == 0
                if (!isEnabledInSettings(context) && connected == null && buttonsReady) {
                    QuickControlsWidget.refresh(context)
                    NavigationLog.record(context, "Navigasi VenOS dijeda untuk perbankan")
                    return@withLock true
                }
                delay(100)
            }
            false
        }

        /** Called by the foreground launcher after the user leaves the bank. */
        suspend fun resumeAfterBanking(context: Context): Boolean = reconnectLock.withLock {
            if (!isBankingPaused(context)) return@withLock true
            if (!hasConsent(context)) return@withLock setBankingPaused(context, false)
            if (!hasRecoveryPermission(context)) return@withLock false
            if (!setBankingPaused(context, false)) return@withLock false
            if (!setRegistered(context, true)) {
                setBankingPaused(context, true)
                return@withLock false
            }
            NavigationRecoveryJob.updateSchedule(context)
            QuickControlsWidget.refresh(context)
            NavigationLog.record(context, "Navigasi VenOS diaktifkan kembali dari Home")
            true
        }

        fun toggleFromQuickControl(context: Context): Boolean {
            connected?.let {
                it.disableSelf()
                return true
            }
            if (!hasConsent(context) || !hasRecoveryPermission(context)) return false
            // The user decides the service state from here on.
            setReconnectPending(context, false)

            val changed = try {
                val existing = configuredServices(context)
                val updated = if (existing.any { isVenOSService(context, it) }) {
                    existing.filterNot { isVenOSService(context, it) }
                } else {
                    existing + ComponentName(context, NavigationService::class.java).flattenToString()
                }
                Settings.Secure.putString(context.contentResolver, EnabledServices, updated.joinToString(":"))
            } catch (_: SecurityException) {
                false
            }
            if (changed) QuickControlsWidget.refresh(context)
            return changed
        }

        fun canReconnect(context: Context): Boolean =
            needsSystemButtons(context) &&
                hasRecoveryPermission(context) && runCatching { isEnabledInSettings(context) }.getOrDefault(false)

        fun canScheduleRecovery(context: Context): Boolean =
            hasConsent(context) && gesturesEnabled(context) && hasRecoveryPermission(context) &&
                !isBankingPaused(context) &&
                context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)

        private fun hasRecoveryPermission(context: Context): Boolean =
            context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

        private val reconnectLock = Mutex()
        private val recoveryScope = CoroutineScope(Dispatchers.Main)
        private var recoveryJob: Job? = null

        fun recoverIfNeeded(context: Context, trigger: String): Job? {
            val app = context.applicationContext
            if (!needsSystemButtons(app) || !canScheduleRecovery(app)) return null
            recoveryJob?.takeIf { it.isActive }?.let { return it }
            return recoveryScope.launch {
                delay(2_000)
                if (!needsSystemButtons(app) || !canScheduleRecovery(app)) return@launch
                restoreButtonsIfDisconnected(app)
                finishInterruptedReconnect(app)
                if (!canReconnect(app)) return@launch
                NavigationLog.record(app, "$trigger · mencoba tersambung ulang", failure = true)
                if (reconnect(app)) {
                    NavigationLog.record(app, "$trigger · gestur tersambung ulang")
                } else if (connected == null) {
                    NavigationLog.record(app, "$trigger · penyambungan ulang gagal", failure = true)
                }
            }.also { recoveryJob = it }
        }

        suspend fun reconnect(context: Context): Boolean = reconnectLock.withLock {
            connected != null || reconnectRegisteredService(context)
        }

        private suspend fun reconnectRegisteredService(context: Context): Boolean {
            if (!canReconnect(context)) return false
            val resolver = context.contentResolver
            try {
                val existing = configuredServices(context)
                val service = existing.firstOrNull { isVenOSService(context, it) } ?: return false
                val remaining = existing.filterNot { isVenOSService(context, it) }
                // The marker outlives the process, so VenOS can add itself back if it dies before the finally block.
                if (!setReconnectPending(context, true)) return false
                if (!Settings.Secure.putString(resolver, EnabledServices, remaining.joinToString(":"))) {
                    setReconnectPending(context, false)
                    return false
                }
                try {
                    delay(500)
                } finally {
                    withContext(NonCancellable) {
                        val current = configuredServices(context)
                        val settled = when {
                            current.any { isVenOSService(context, it) } -> true
                            hasConsent(context) && !isBankingPaused(context) ->
                                Settings.Secure.putString(resolver, EnabledServices, (current + service).joinToString(":"))
                            else -> true
                        }
                        if (settled) setReconnectPending(context, false)
                    }
                }
                repeat(16) {
                    if (connected != null) return true
                    delay(250)
                }
            } catch (_: SecurityException) {
                return false
            }
            return connected != null
        }

        fun restoreButtonsIfDisconnected(context: Context) {
            if (connected == null && gesturesEnabled(context) && keepsGestureBar(context) && restoreOwnedSystemButtons(context)
            ) {
                NavigationLog.record(context, "Tombol sistem dipulihkan saat layanan navigasi terputus")
            }
        }

        fun restoreOwnedSystemButtons(context: Context): Boolean =
            hasRecoveryPermission(context) &&
                context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME) &&
                runCatching {
                    Settings.Global.getInt(context.contentResolver, NavigationEdges.GestureBarSetting, 0) == 1 &&
                        Settings.Global.putInt(context.contentResolver, NavigationEdges.GestureBarSetting, 0)
                }.getOrDefault(false)

        fun keepsGestureBar(context: Context): Boolean =
            context.getSharedPreferences("navigation", Context.MODE_PRIVATE).getBoolean("keep_gesture_bar", true)

        fun setKeepsGestureBar(context: Context, enabled: Boolean) {
            context.getSharedPreferences("navigation", Context.MODE_PRIVATE).edit { putBoolean("keep_gesture_bar", enabled) }
            if (!enabled) connected?.restoreButtonsIfHome()
            connected?.refreshGesturePreference()
        }

        fun gesturesEnabled(context: Context): Boolean =
            context.getSharedPreferences("navigation", Context.MODE_PRIVATE).getBoolean("edge_gestures", false)

        fun setGesturesEnabled(context: Context, enabled: Boolean) {
            context.getSharedPreferences("navigation", Context.MODE_PRIVATE).edit { putBoolean("edge_gestures", enabled) }
            NavigationRecoveryJob.updateSchedule(context)
            if (!enabled && keepsGestureBar(context)) connected?.restoreButtonsIfHome()
            connected?.refreshGesturePreference()
        }

        fun hasConsent(context: Context): Boolean =
            context.getSharedPreferences("navigation", Context.MODE_PRIVATE)
                .getBoolean("consent", false)

        fun setConsent(context: Context, enabled: Boolean) {
            context.getSharedPreferences("navigation", Context.MODE_PRIVATE)
                .edit { putBoolean("consent", enabled) }
            if (!enabled) {
                setGesturesEnabled(context, false)
                connected?.let {
                    NavigationLog.serviceStopped(it)
                    NavigationLog.record(it, "Izin navigasi dinonaktifkan di VenOS")
                    it.disableSelf()
                }
                connected = null
                QuickControlsWidget.refresh(context)
            }
        }
    }
}


internal enum class SystemNavigationAction(@param:StringRes val label: Int, val action: Int) {
    Recents(R.string.nav_action_recents, AccessibilityService.GLOBAL_ACTION_RECENTS),
    ControlCenter(R.string.nav_action_control_center, AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS),
    Back(R.string.nav_action_back, AccessibilityService.GLOBAL_ACTION_BACK),
    Home(R.string.nav_action_home, AccessibilityService.GLOBAL_ACTION_HOME),
}

internal enum class WindowEvent { App, SystemUiPanel, SystemUiPanelClosed, SystemUiPassive }

internal enum class SystemUiFocus { Taken, NotTaken, Unknown }
