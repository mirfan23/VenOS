package com.vendsar.venos.navigation

import android.view.accessibility.AccessibilityEvent
import org.junit.Assert.assertEquals
import org.junit.Test
import com.vendsar.venos.NavigationService
import com.vendsar.venos.SystemUiFocus
import com.vendsar.venos.WindowEvent

class NavigationForegroundTest {
    private val systemUi = NavigationService.SystemUi
    private val frame = "android.widget.FrameLayout"
    private fun classify(source: String, className: String?, changes: Int) =
        NavigationService.classifyWindowEvent(source, className, changes)

    @Test
    fun shadeAndControlCenterEventsCoverTheApp() {
        assertEquals(WindowEvent.SystemUiPanel, classify(systemUi, frame, AccessibilityEvent.CONTENT_CHANGE_TYPE_UNDEFINED))
        assertEquals(WindowEvent.SystemUiPanel, classify(systemUi, frame, AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_APPEARED))
        assertEquals(WindowEvent.SystemUiPanel, classify(systemUi, null, AccessibilityEvent.CONTENT_CHANGE_TYPE_UNDEFINED))
    }

    @Test
    fun shadeCollapseReleasesTheApp() {
        assertEquals(
            WindowEvent.SystemUiPanelClosed,
            classify(systemUi, frame, AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_DISAPPEARED),
        )
        assertEquals(
            WindowEvent.SystemUiPanel,
            classify(
                systemUi, frame,
                AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_APPEARED or AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_DISAPPEARED,
            ),
        )
    }

    @Test
    fun appSwitchTransitionEventIsIgnored() {
        assertEquals(
            WindowEvent.SystemUiPassive,
            classify(systemUi, "android.view.View", AccessibilityEvent.CONTENT_CHANGE_TYPE_UNDEFINED),
        )
    }

    @Test
    fun otherPackagesAreApps() {
        assertEquals(WindowEvent.App, classify("com.example.app", "android.view.View", AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_DISAPPEARED))
    }
}

class SystemUiFocusTest {
    private val event = 10_000L
    private val checked = event + NavigationService.SystemUiFocusGraceMs

    @Test
    fun focusChangeShortlyBeforePanelEventMeansPanelTookFocus() {
        assertEquals(SystemUiFocus.Taken, NavigationService.systemUiFocus(event, checked, event - 30, event - 30))
    }

    @Test
    fun lateFocusChangeWithinGraceStillCountsAsPanel() {
        assertEquals(SystemUiFocus.Taken, NavigationService.systemUiFocus(event, checked, event + 200, event + 200))
    }

    @Test
    fun windowActivityWithoutFocusMeansSystemUiDidNotTakeFocus() {
        assertEquals(SystemUiFocus.NotTaken, NavigationService.systemUiFocus(event, checked, event - 5_000, event + 5))
    }

    @Test
    fun staleFocusChangeIsIgnored() {
        assertEquals(
            SystemUiFocus.NotTaken,
            NavigationService.systemUiFocus(event, checked, event - NavigationService.SystemUiFocusLeadMs - 1, event),
        )
    }

    @Test
    fun noWindowSignalKeepsZonesHidden() {
        assertEquals(SystemUiFocus.Unknown, NavigationService.systemUiFocus(event, checked, null, null))
        assertEquals(SystemUiFocus.Unknown, NavigationService.systemUiFocus(event, checked, event - 9_000, event - 9_000))
    }
}
