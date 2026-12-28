package com.vendsar.venos.launcher

import com.vendsar.venos.R
import android.content.Intent
import android.content.pm.LauncherApps
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Banking apps that refuse to run while an accessibility service is active. */
internal val BankingPackages = setOf("com.bca.mybca.omni.android", "com.bca")

internal fun LauncherApp.needsBankingPause() = component.packageName in BankingPackages

/** Attendance apps that warn and refuse to work while developer options are on. */
internal val AttendancePackages = setOf("com.kiselindonesia.marissa")

internal fun LauncherApp.needsAttendancePause() = component.packageName in AttendancePackages

/**
 * The banking app waiting to open. Kept in a ViewModel so it survives the recreation that changing system
 * navigation can cause.
 */
internal class BankingLaunchState : ViewModel(), PendingLaunch<LauncherApp> {
    override var pendingApp by mutableStateOf<LauncherApp?>(null)
}

/** Holds the banking app waiting to open. */
internal interface PendingLaunch<A> {
    var pendingApp: A?
}

/** Opens an app's main activity, reporting failures to the user. Returns whether it opened. */
internal fun interface AppOpener<A> {
    fun open(app: A): Boolean
}

/** Opens apps through [LauncherApps] for work and cloned profiles, otherwise with a main-activity intent. */
internal class LauncherAppOpener(
    private val launcherApps: LauncherApps,
    private val start: (Intent) -> Boolean,
    /** Shows a message, given as a string resource. */
    private val notify: (Int) -> Unit,
    /** Called after an app opened, so its launch can be remembered. */
    private val onOpened: (LauncherApp) -> Unit = {},
) : AppOpener<LauncherApp> {
    override fun open(app: LauncherApp): Boolean {
        val opened = if (app.user != null) {
            runCatching { launcherApps.startMainActivity(app.component, app.user, null, null) }.isSuccess
        } else start(Intent.makeMainActivity(app.component))
        if (opened) onOpened(app) else notify(R.string.msg_app_cannot_open)
        return opened
    }
}

/** VenOS navigation around banking apps, and the messages shown when it cannot change. */
internal interface BankingNavigation {
    /** Pauses the accessibility service. Returns false when it could not. */
    suspend fun pause(): Boolean
    /** Restores the accessibility service. Returns false when it could not. */
    suspend fun resume(): Boolean
    fun isPaused(): Boolean
    fun pauseFailed()
    fun resumeFailed()
}

/** The launcher window as banking needs to see it. */
internal interface LauncherWindow {
    val resumed: Boolean
    val focused: Boolean
    val multiWindow: Boolean
}

/**
 * Opens apps from Home, the drawer, and Entertainment Mode. Banking apps open in steps: the request waits until
 * the launcher is resumed and focused, VenOS navigation pauses, and the app opens once the window is back in
 * focus. Navigation resumes when the user returns to Home, or straight away when the app did not open.
 * Attendance apps open at once with developer options turned off; they come back on the same way as navigation.
 * Generic over the app type because [LauncherApp] needs Android classes that JVM tests cannot create.
 */
@Stable
internal class AppLauncher<A : Any>(
    private val opener: AppOpener<A>,
    private val navigation: BankingNavigation,
    private val window: LauncherWindow,
    private val state: PendingLaunch<A>,
    private val scope: CoroutineScope,
    private val needsBankingPause: (A) -> Boolean,
    private val needsAttendancePause: (A) -> Boolean,
    private val developerMode: DeveloperMode,
    private val pause: suspend (Long) -> Unit = { delay(it) },
) {
    /** A banking app is being prepared. */
    var starting by mutableStateOf(false)
        private set
    /** A banking or attendance app was opened and the launcher has not been left yet. */
    var waitingForDeparture by mutableStateOf(false)
        private set
    val pendingApp: A? get() = state.pendingApp

    private val busy get() = starting || waitingForDeparture || state.pendingApp != null

    /**
     * Opens [app] unless a banking launch is in progress. A banking app is only queued here, so the dialog or
     * menu it came from can finish closing first. Returns true when an app opened now.
     */
    fun launch(app: A): Boolean {
        if (busy) return false
        if (needsBankingPause(app)) {
            state.pendingApp = app
            return false
        }
        if (needsAttendancePause(app)) return openWithoutDeveloperMode(app)
        return opener.open(app)
    }

    private fun openWithoutDeveloperMode(app: A): Boolean {
        if (!developerMode.hide()) developerMode.hideFailed()
        // Keeps developer options off until the launcher is left and Home is shown again.
        waitingForDeparture = true
        val opened = opener.open(app)
        if (!opened) {
            waitingForDeparture = false
            restoreDeveloperMode()
        }
        return opened
    }

    private fun restoreDeveloperMode() {
        if (developerMode.isHidden() && !developerMode.restore()) developerMode.restoreFailed()
    }

    /** The launcher was left, or Home was pressed: a banking app that opened is no longer in front of it. */
    fun leftLauncher() {
        waitingForDeparture = false
    }

    /**
     * Runs the next banking step for the current window state: starts a queued banking app, or restores
     * navigation and developer options once the user is back on Home. [opened] is called when the banking app
     * opened.
     */
    suspend fun follow(onHome: Boolean, opened: () -> Unit) {
        val pending = state.pendingApp
        if (window.resumed && window.focused && !starting && pending != null) {
            startBanking(pending, opened)
            return
        }
        if (!window.resumed || !window.focused || !onHome || starting || waitingForDeparture || window.multiWindow) {
            return
        }
        if (navigation.isPaused() && !navigation.resume()) navigation.resumeFailed()
        restoreDeveloperMode()
    }

    private fun startBanking(app: A, onOpened: () -> Unit) {
        starting = true
        scope.launch {
            var opened = false
            var completed = false
            try {
                if (!navigation.pause()) {
                    completed = true
                    navigation.pauseFailed()
                    return@launch
                }
                // Changing system navigation can briefly recreate or defocus the launcher.
                repeat(FocusChecks) {
                    if (!window.resumed || !window.focused) pause(FocusCheckMillis)
                }
                completed = true
                if (!window.resumed || !window.focused) return@launch
                waitingForDeparture = true
                opened = opener.open(app)
                if (opened) onOpened() else waitingForDeparture = false
            } finally {
                if (completed) state.pendingApp = null
                if (completed && !opened && window.resumed && window.focused && !window.multiWindow) {
                    navigation.resume()
                }
                starting = false
            }
        }
    }

    companion object {
        const val FocusChecks = 20
        const val FocusCheckMillis = 100L
    }
}
