package com.vendsar.venos.launcher

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// LauncherApp needs android.content.ComponentName, which JVM tests cannot create, so shortcut drags are covered
// by the device tests instead.
class ShellStateTest {
    private fun surface(
        resumed: Boolean = true,
        focused: Boolean = true,
        onHome: Boolean = true,
        drawerVisible: Boolean = false,
        smartVisible: Boolean = false,
        studioVisible: Boolean = false,
        entertainmentCoversHome: Boolean = false,
        autoHideDock: Boolean = true,
    ) = ShellSurface(resumed, focused, onHome, drawerVisible, smartVisible, studioVisible, entertainmentCoversHome, autoHideDock)

    @Test
    fun idleHomeAllowsEveryGesture() {
        val conditions = ShellState().conditions(surface())
        assertTrue(conditions.homePinch)
        assertTrue(conditions.homeLongPress)
        assertTrue(conditions.homeAtmosphere)
        assertTrue(conditions.dockGesture)
    }

    @Test
    fun pickersBlockHomeGesturesAndReadTheCurrentState() {
        val shell = ShellState()
        val conditions = shell.conditions(surface())
        shell.pickWidget()
        assertTrue(shell.pickerOpen)
        assertFalse(conditions.homePinch)
        assertFalse(conditions.homeLongPress)
        assertFalse(conditions.homeAtmosphere)
        assertFalse(conditions.dockGesture)

        shell.closeWidgetPicker()
        assertNull(shell.widgetPickerApp)
        shell.chooseCity()
        assertFalse(conditions.homeLongPress)
        shell.closeCityPicker()
        assertTrue(conditions.homeLongPress)
    }

    @Test
    fun panelsAndScreensLimitHomeGestures() {
        val shell = ShellState()
        for (blocked in listOf(surface(drawerVisible = true), surface(smartVisible = true), surface(studioVisible = true))) {
            val conditions = shell.conditions(blocked)
            assertFalse(conditions.homeLongPress)
            assertFalse(conditions.dockGesture)
        }
        val elsewhere = shell.conditions(surface(onHome = false))
        assertFalse(elsewhere.homePinch)
        assertTrue("Long-press is decided by the visible panels, not the selected screen", elsewhere.homeLongPress)
        assertFalse(shell.conditions(surface(focused = false)).homeLongPress)
        assertFalse(shell.conditions(surface(entertainmentCoversHome = true)).homeAtmosphere)
        assertFalse(shell.conditions(surface(autoHideDock = false)).dockGesture)
    }

    @Test
    fun controlCenterBlocksOnlyTheDockAndHomeButtonClosesIt() {
        val shell = ShellState()
        val conditions = shell.conditions(surface())
        shell.openControlCenter()
        assertFalse(conditions.dockGesture)
        assertTrue(conditions.homePinch)
        shell.returnHome()
        assertFalse(shell.controlCenterOpen)
        assertTrue(conditions.dockGesture)
    }

    @Test
    fun navigationSeesHomeUnlessTheCityPickerCoversIt() {
        val shell = ShellState()
        assertTrue(shell.homeVisible(resumed = true, focused = true, homeOrEntertainment = true))
        assertFalse(shell.homeVisible(resumed = true, focused = false, homeOrEntertainment = true))
        shell.chooseCity()
        assertFalse(shell.homeVisible(resumed = true, focused = true, homeOrEntertainment = true))
        shell.pickWidget()
        shell.closeCityPicker()
        assertTrue("The widget picker does not hide Home from navigation", shell.homeVisible(true, true, true))
    }

    @Test
    fun cityPickerAndControlCenterSurviveSavingButNotTheRest() {
        val shell = ShellState()
        shell.chooseCity()
        shell.openControlCenter()
        shell.pickWidget()
        shell.requestWeatherDetails()
        val saved = with(ShellState.Saver) { SaverScope { true }.save(shell) }!!
        val restored = ShellState.Saver.restore(saved)!!
        assertTrue(restored.cityPicker)
        assertTrue(restored.controlCenterOpen)
        assertFalse(restored.widgetPicker)
        assertFalse(restored.weatherDetailsRequested)
    }

    @Test
    fun weatherDetailsRequestIsClearedOnceOpened() {
        val shell = ShellState()
        shell.requestWeatherDetails()
        assertTrue(shell.weatherDetailsRequested)
        shell.weatherDetailsOpened()
        assertFalse(shell.weatherDetailsRequested)
    }
}
