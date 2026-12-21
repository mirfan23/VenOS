package com.vendsar.venos.launcher

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLauncherTest {
    private class Pending : PendingLaunch<String> {
        override var pendingApp: String? = null
    }

    private class Window(
        override var resumed: Boolean = true,
        override var focused: Boolean = true,
        override var multiWindow: Boolean = false,
    ) : LauncherWindow

    private class Navigation : BankingNavigation {
        val events = mutableListOf<String>()
        var pauses = true
        var resumes = true
        var paused = false
        override suspend fun pause(): Boolean {
            events += "pause"
            paused = pauses
            return pauses
        }
        override suspend fun resume(): Boolean {
            events += "resume"
            if (resumes) paused = false
            return resumes
        }
        override fun isPaused() = paused
        override fun pauseFailed() { events += "pause failed" }
        override fun resumeFailed() { events += "resume failed" }
    }

    private class Developer : DeveloperMode {
        val events = mutableListOf<String>()
        var on = true
        var hidden = false
        var hides = true
        var restores = true
        override fun hide(): Boolean {
            events += "hide"
            if (hides && on) { on = false; hidden = true }
            return hides
        }
        override fun isHidden() = hidden
        override fun restore(): Boolean {
            events += "restore"
            if (restores) { on = true; hidden = false }
            return restores
        }
        override fun hideFailed() { events += "hide failed" }
        override fun restoreFailed() { events += "restore failed" }
    }

    private val opened = mutableListOf<String>()
    private var opens = true
    private val window = Window()
    private val navigation = Navigation()
    private val pending = Pending()
    private val developer = Developer()
    private val waits = mutableListOf<Long>()
    private var scope = CoroutineScope(Dispatchers.Unconfined)

    private fun launcher() = AppLauncher(
        opener = { app -> opened += app; opens },
        navigation = navigation,
        window = window,
        state = pending,
        scope = scope,
        needsBankingPause = { it.startsWith("bank") },
        needsAttendancePause = { it.startsWith("attendance") },
        developerMode = developer,
        pause = { waits += it },
    )

    private fun AppLauncher<String>.followOnHome(): Int {
        var openedCalls = 0
        runBlocking { follow(onHome = true) { openedCalls++ } }
        return openedCalls
    }

    @Test
    fun ordinaryAppsOpenAtOnce() {
        val launcher = launcher()
        assertTrue(launcher.launch("maps"))
        assertEquals(listOf("maps"), opened)
        opens = false
        assertFalse(launcher.launch("broken"))
        assertTrue(navigation.events.isEmpty())
    }

    @Test
    fun bankingAppIsQueuedAndBlocksOtherLaunches() {
        val launcher = launcher()
        assertFalse(launcher.launch("bank"))
        assertEquals("bank", launcher.pendingApp)
        assertFalse(launcher.launch("maps"))
        assertTrue(opened.isEmpty())
    }

    @Test
    fun queuedBankingAppPausesNavigationThenOpens() {
        val launcher = launcher()
        launcher.launch("bank")
        assertEquals(1, launcher.followOnHome())
        assertEquals(listOf("pause"), navigation.events)
        assertEquals(listOf("bank"), opened)
        assertTrue(launcher.waitingForDeparture)
        assertNull(launcher.pendingApp)
        assertFalse(launcher.starting)
        assertTrue("No wait is needed while the window keeps focus", waits.isEmpty())

        // Navigation stays paused until the launcher is left and Home is shown again.
        launcher.followOnHome()
        assertEquals(listOf("pause"), navigation.events)
        launcher.leftLauncher()
        launcher.followOnHome()
        assertEquals(listOf("pause", "resume"), navigation.events)
    }

    @Test
    fun waitsForFocusAfterNavigationChanges() {
        pending.pendingApp = "bank"
        val launcher = AppLauncher(
            { app -> opened += app; opens },
            object : BankingNavigation by navigation {
                // Changing navigation briefly takes focus away from the launcher.
                override suspend fun pause(): Boolean = navigation.pause().also { window.focused = false }
            },
            window, pending, scope, { it.startsWith("bank") }, { false }, developer,
            { waits += it; if (waits.size == 3) window.focused = true },
        )
        assertEquals(1, launcher.followOnHome())
        assertEquals(List(3) { AppLauncher.FocusCheckMillis }, waits)
        assertEquals(listOf("bank"), opened)
        assertFalse(launcher.starting)
    }

    @Test
    fun givesUpAfterTwentyChecksAndKeepsNavigationPausedWhileUnfocused() {
        pending.pendingApp = "bank"
        val launcher = AppLauncher(
            { app -> opened += app; opens },
            object : BankingNavigation by navigation {
                override suspend fun pause(): Boolean = navigation.pause().also { window.focused = false }
            },
            window, pending, scope, { it.startsWith("bank") }, { false }, developer, { waits += it },
        )
        assertEquals(0, launcher.followOnHome())
        assertEquals(AppLauncher.FocusChecks, waits.size)
        assertTrue(opened.isEmpty())
        assertNull("The request is dropped so it does not repeat", launcher.pendingApp)
        assertEquals("Navigation is not restored while the window is unfocused", listOf("pause"), navigation.events)
        assertFalse(launcher.starting)
    }

    @Test
    fun pauseFailureIsReportedAndNothingOpens() {
        navigation.pauses = false
        val launcher = launcher()
        launcher.launch("bank")
        assertEquals(0, launcher.followOnHome())
        // Navigation is restored in case the failed pause changed it partway.
        assertEquals(listOf("pause", "pause failed", "resume"), navigation.events)
        assertTrue(opened.isEmpty())
        assertNull(launcher.pendingApp)
        assertFalse(launcher.starting)
    }

    @Test
    fun navigationReturnsAtOnceWhenTheBankingAppDoesNotOpen() {
        opens = false
        val launcher = launcher()
        launcher.launch("bank")
        assertEquals(0, launcher.followOnHome())
        assertEquals(listOf("pause", "resume"), navigation.events)
        assertFalse(launcher.waitingForDeparture)

        navigation.events.clear()
        window.multiWindow = true
        launcher.launch("bank")
        launcher.followOnHome()
        assertEquals("Split screen keeps navigation paused", listOf("pause"), navigation.events)
    }

    @Test
    fun restoringNavigationOnHomeReportsFailureAndRespectsTheWindow() {
        navigation.paused = true
        navigation.resumes = false
        val launcher = launcher()
        runBlocking { launcher.follow(onHome = false) {} }
        assertTrue(navigation.events.isEmpty())
        window.multiWindow = true
        launcher.followOnHome()
        assertTrue(navigation.events.isEmpty())
        window.multiWindow = false
        launcher.followOnHome()
        assertEquals(listOf("resume", "resume failed"), navigation.events)
    }

    @Test
    fun cancelledStartKeepsTheRequestForTheRecreatedLauncher() {
        scope = CoroutineScope(Dispatchers.Unconfined + Job())
        val stuck = object : BankingNavigation by navigation {
            override suspend fun pause(): Boolean = suspendCancellableCoroutine { }
        }
        pending.pendingApp = "bank"
        val launcher = AppLauncher(
            { app -> opened += app; opens }, stuck, window, pending, scope, { it.startsWith("bank") }, { false }, developer,
        )
        launcher.followOnHome()
        assertTrue(launcher.starting)
        scope.cancel()
        assertEquals("bank", pending.pendingApp)
        assertFalse(launcher.starting)
        assertTrue(navigation.events.isEmpty())
    }

    @Test
    fun attendanceAppOpensAtOnceWithDeveloperOptionsOff() {
        val launcher = launcher()
        assertTrue(launcher.launch("attendance"))
        assertEquals(listOf("attendance"), opened)
        assertEquals(listOf("hide"), developer.events)
        assertFalse(developer.on)
        assertTrue(navigation.events.isEmpty())

        // Still on the launcher: the launch returning to Home must not turn developer options back on.
        launcher.followOnHome()
        assertFalse(developer.on)
        assertFalse("Other launches wait until the launcher is left", launcher.launch("maps"))

        launcher.leftLauncher()
        launcher.followOnHome()
        assertEquals(listOf("hide", "restore"), developer.events)
        assertTrue(developer.on)
        assertTrue(navigation.events.isEmpty())
    }

    @Test
    fun developerOptionsThatWereOffStayOff() {
        developer.on = false
        val launcher = launcher()
        launcher.launch("attendance")
        launcher.leftLauncher()
        launcher.followOnHome()
        assertEquals(listOf("hide"), developer.events)
        assertFalse(developer.on)
    }

    @Test
    fun developerOptionsReturnAtOnceWhenTheAttendanceAppDoesNotOpen() {
        opens = false
        val launcher = launcher()
        assertFalse(launcher.launch("attendance"))
        assertEquals(listOf("hide", "restore"), developer.events)
        assertFalse(launcher.waitingForDeparture)
    }

    @Test
    fun attendanceAppStillOpensWhenDeveloperOptionsCannotChange() {
        developer.hides = false
        val launcher = launcher()
        assertTrue(launcher.launch("attendance"))
        assertEquals(listOf("hide", "hide failed"), developer.events)
    }

    @Test
    fun restoringDeveloperOptionsOnHomeReportsFailureAndRespectsTheWindow() {
        // Left over from a launcher that was killed while the attendance app was open.
        developer.hidden = true
        developer.on = false
        developer.restores = false
        val launcher = launcher()
        runBlocking { launcher.follow(onHome = false) {} }
        window.multiWindow = true
        launcher.followOnHome()
        assertTrue(developer.events.isEmpty())
        window.multiWindow = false
        launcher.followOnHome()
        assertEquals(listOf("restore", "restore failed"), developer.events)
    }
}
