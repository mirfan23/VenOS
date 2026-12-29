package com.vendsar.venos.studio

import android.content.Context
import android.content.Intent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.click
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import com.vendsar.venos.MainActivity
import com.vendsar.venos.home.HomePage
import com.vendsar.venos.home.encodeHomePages

class StudioPreviewTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun homePreviewReturnsToTheLayoutEditor() {
        openStudio()
        compose.onNodeWithText("Tata letak Home").performClick()
        compose.onNodeWithText("Pratinjau Home").performClick()
        compose.onNodeWithText("Kembali ke Studio").assertExists()
        compose.onNodeWithText("Jam ringkas").assertDoesNotExist()
        compose.onNodeWithText("Kembali ke Studio").performClick()
        compose.onNodeWithText("Jam ringkas").assertExists()
    }

    @Test
    fun drawerAndSmartSpacePreviewsReturnToPanelControls() {
        openStudio()
        compose.onNodeWithText("Tampilan panel").performClick()
        compose.onNodeWithText("Pratinjau laci").performClick()
        compose.onNodeWithText("Pratinjau Laci aplikasi").assertExists()
        compose.onNodeWithText("Kembali ke Studio").performClick()
        compose.onNodeWithText("Pratinjau Smart Space").performClick()
        compose.onNodeWithText("Kembali ke Studio").assertExists()
        compose.onNodeWithText("Kembali ke Studio").performClick()
        compose.onNodeWithText("Transparansi panel").assertExists()
    }

    @Test
    fun editingHomeShrinksThePreviewAndReordersWidgets() {
        val home = compose.onNodeWithTag("venos-home")
        val full = home.fetchSemanticsNode().boundsInRoot.height
        openHomeEditor()
        val reduced = home.fetchSemanticsNode().boundsInRoot.height
        assertTrue(reduced < full * .9f)
        val controls = compose.onNodeWithTag("home-widget-Controls")
        val summary = compose.onNodeWithTag("home-widget-Summary")
        val start = controls.fetchSemanticsNode().boundsInRoot.center
        val end = summary.fetchSemanticsNode().boundsInRoot.center
        compose.onRoot().performTouchInput {
            down(start)
            moveTo(start + (end - start) * .35f, 100)
            moveTo(end, 170)
            up()
        }
        val controlsNow = controls.fetchSemanticsNode().boundsInRoot.center.y
        val summaryNow = summary.fetchSemanticsNode().boundsInRoot.center.y
        assertTrue((start.y - end.y) * (controlsNow - summaryNow) < 0f)
    }

    @Test
    fun homeExpandsGraduallyWhenStudioCloses() {
        val home = compose.onNodeWithTag("venos-home", useUnmergedTree = true)
        val full = home.fetchSemanticsNode().boundsInRoot.height
        // Home's own long-press action opens the editor wherever the user's icons and folders sit; a press at a
        // fixed point could land on a folder and open its menu instead.
        home.performSemanticsAction(SemanticsActions.OnLongClick)
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("Studio").fetchSemanticsNodes().isNotEmpty()
        }
        val compact = home.fetchSemanticsNode().boundsInRoot.height

        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithText("Selesai").performClick()
            compose.mainClock.advanceTimeBy(110)
            val inMotion = home.fetchSemanticsNode().boundsInRoot.height
            assertTrue(inMotion > compact && inMotion < full)
            compose.mainClock.advanceTimeBy(300)
            assertTrue(home.fetchSemanticsNode().boundsInRoot.height >= full - 1f)
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun tappingWallpaperOutsideHomeClosesTheEditor() {
        openHomeEditor()
        val preview = compose.onNodeWithTag("venos-home", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        compose.onRoot().performTouchInput { click(preview.center) }
        compose.onNodeWithText("Studio").assertExists()

        compose.onRoot().performTouchInput { click(Offset(preview.left / 2f, preview.center.y)) }
        compose.onNodeWithText("Studio").assertDoesNotExist()
    }

    @Test
    fun changesPageWithSwipeWhileDockStaysStill() {
        if (compose.onAllNodesWithContentDescription("Halaman 1 dari", substring = true).fetchSemanticsNodes().isEmpty()) {
            compose.onNodeWithTag("venos-home").performSemanticsAction(SemanticsActions.OnLongClick)
            compose.onNodeWithText("Halaman").performClick()
            compose.onNodeWithContentDescription("Tambah halaman").performClick()
            compose.onNodeWithText("Halaman 1").performClick()
            compose.onNodeWithText("Selesai").performClick()
        }
        compose.onNodeWithContentDescription("Halaman 1 dari", substring = true).assertExists()
        val dock = compose.onNodeWithTag("home-dock")
        val dockBefore = dock.fetchSemanticsNode().boundsInRoot
        val home = compose.onNodeWithTag("venos-home")
        home.performTouchInput {
            down(Offset(width * .82f, height * .74f))
            moveTo(Offset(width * .32f, height * .74f), 120)
        }
        try {
            org.junit.Assert.assertEquals(dockBefore, dock.fetchSemanticsNode().boundsInRoot)
        } finally {
            compose.onRoot().performTouchInput { up() }
        }
        compose.onNodeWithContentDescription("Halaman 2 dari", substring = true).assertExists()
        org.junit.Assert.assertEquals(dockBefore, dock.fetchSemanticsNode().boundsInRoot)
    }

    @Test
    fun homeIntentReturnsToTheSelectedPrimaryPage() {
        val preferences = compose.activity.getSharedPreferences("launcher", Context.MODE_PRIVATE)
        val savedPages = preferences.getString("home_pages", null)
        val savedPrimary = preferences.getString("primary_home_page", null)
        val pages = listOf(HomePage("first"), HomePage("primary"))
        try {
            preferences.edit().putString("home_pages", pages.encodeHomePages())
                .putString("primary_home_page", "primary").commit()
            compose.activityRule.scenario.recreate()
            val activity = compose.activity
            fun sendHomeIntent() = compose.runOnUiThread {
                val launchIntent = activity.intent
                try {
                    InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(
                        activity, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                    )
                } finally {
                    activity.intent = launchIntent
                }
            }
            fun waitForPage(index: Int) = compose.waitUntil(5_000) {
                compose.onAllNodesWithContentDescription("Halaman $index dari 2").fetchSemanticsNodes().isNotEmpty()
            }
            sendHomeIntent()
            waitForPage(2)
            compose.onNodeWithTag("venos-home").performTouchInput {
                down(Offset(width * .30f, height * .74f))
                moveTo(Offset(width * .76f, height * .74f), 140)
                up()
            }
            waitForPage(1)

            sendHomeIntent()
            waitForPage(2)
        } finally {
            preferences.edit().putString("home_pages", savedPages).putString("primary_home_page", savedPrimary).commit()
        }
    }

    @Test
    fun autoHiddenDockSettlesAfterSwipeAndCancelsAnInterruptedReveal() {
        val preferences = compose.activity.getSharedPreferences("launcher", Context.MODE_PRIVATE)
        val original = preferences.getBoolean("auto_hide_dock", false)
        val existed = preferences.contains("auto_hide_dock")
        try {
            preferences.edit().putBoolean("auto_hide_dock", true).commit()
            compose.activityRule.scenario.recreate()
            val dock = compose.onNodeWithTag("home-dock")
            val handle = compose.onNodeWithContentDescription("Tampilkan Dock")
            val root = compose.onRoot()
            dock.assertDoesNotExist()
            val start = handle.fetchSemanticsNode().boundsInRoot.center
            root.performTouchInput {
                down(start)
                moveTo(start - Offset(0f, width * .15f), 120)
                cancel()
            }
            dock.assertDoesNotExist()
            root.performTouchInput {
                down(start)
                moveTo(start - Offset(0f, width * .15f), 120)
                up()
            }
            val dockCenter = dock.fetchSemanticsNode().boundsInRoot.center
            root.performTouchInput {
                down(dockCenter)
                moveTo(dockCenter + Offset(0f, width * .15f), 120)
                up()
            }
            dock.assertDoesNotExist()

            handle.performClick()
            dock.assertExists()
            val activity = compose.activity
            compose.runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
            dock.assertDoesNotExist()
        } finally {
            val edit = preferences.edit()
            if (existed) edit.putBoolean("auto_hide_dock", original) else edit.remove("auto_hide_dock")
            edit.commit()
        }
    }

    @Test
    fun holdingWidgetWithoutMovingShowsItsMenu() {
        val bounds = compose.onNodeWithTag("home-widget-Controls").fetchSemanticsNode().boundsInRoot
        compose.onRoot().performTouchInput { down(bounds.center) }
        compose.mainClock.advanceTimeBy(750)
        compose.onRoot().performTouchInput { up() }

        compose.onNodeWithText("Lepas widget").assertExists()
        compose.onNodeWithText("Info aplikasi").assertDoesNotExist()
    }

    @Test
    fun holdingWidgetDirectlyReordersHomeWithoutStudio() {
        val summary = compose.onNodeWithTag("home-widget-Summary")
        val controls = compose.onNodeWithTag("home-widget-Controls")
        val from = summary.fetchSemanticsNode().boundsInRoot.center
        val to = controls.fetchSemanticsNode().boundsInRoot.center
        val start = from.copy(x = summary.fetchSemanticsNode().boundsInRoot.left + 12f)
        compose.onRoot().performTouchInput { down(start) }
        try {
            compose.mainClock.advanceTimeBy(750)
            compose.onRoot().performTouchInput { moveTo(to, 160) }
        } finally {
            compose.onRoot().performTouchInput { up() }
        }
        val summaryNow = summary.fetchSemanticsNode().boundsInRoot.center.y
        val controlsNow = controls.fetchSemanticsNode().boundsInRoot.center.y
        assertTrue((from.y - to.y) * (summaryNow - controlsNow) < 0f)
        compose.onNodeWithText("VenOS Studio").assertDoesNotExist()
    }

    @Test
    fun holdingWidgetAtEdgePreviewsAndMovesToNeighborPage() {
        val preferences = compose.activity.getSharedPreferences("launcher", android.content.Context.MODE_PRIVATE)
        val savedPages = preferences.getString("home_pages", null)
        val savedFolders = preferences.getString("home_folders", null)
        try {
            if (compose.onAllNodesWithContentDescription("Halaman 1 dari", substring = true).fetchSemanticsNodes().isEmpty()) {
                compose.onNodeWithTag("venos-home").performSemanticsAction(SemanticsActions.OnLongClick)
                compose.onNodeWithText("Halaman").performClick()
                compose.onNodeWithContentDescription("Tambah halaman").performClick()
                compose.onNodeWithText("Halaman 1").performClick()
                compose.onNodeWithText("Selesai").performClick()
            }

            fun dragWidgetToEdge(right: Boolean, commit: Boolean = true) {
                val root = compose.onRoot()
                val bounds = compose.onNodeWithTag("home-widget-Controls").fetchSemanticsNode().boundsInRoot
                root.performTouchInput { down(bounds.center) }
                var previewed = false
                try {
                    compose.mainClock.advanceTimeBy(720)
                    root.performTouchInput { moveTo(Offset(if (right) width - 12f else 12f, bounds.center.y), 160) }
                    compose.mainClock.advanceTimeBy(900)
                    compose.onNodeWithTag("home-widget-drop-preview").assertExists()
                    previewed = true
                } finally {
                    root.performTouchInput { if (previewed && commit) up() else cancel() }
                }
            }

            dragWidgetToEdge(right = true, commit = false)
            compose.onNodeWithContentDescription("Halaman 1 dari", substring = true).assertExists()
            compose.onNodeWithTag("home-widget-Controls").assertExists()
            dragWidgetToEdge(right = true)
            compose.onNodeWithContentDescription("Halaman 2 dari", substring = true).assertExists()
            compose.onNodeWithTag("home-widget-Controls").assertExists()
            dragWidgetToEdge(right = false)
            compose.onNodeWithContentDescription("Halaman 1 dari", substring = true).assertExists()
            compose.onNodeWithTag("home-widget-Controls").assertExists()
        } finally {
            preferences.edit().putString("home_pages", savedPages).putString("home_folders", savedFolders).commit()
        }
    }

    @Test
    fun pinchingOpensTheCompactEditorAndBackClosesIt() {
        val home = compose.onNodeWithTag("venos-home")
        home.performTouchInput {
            val y = height * .79f
            down(0, Offset(width * .25f, y))
            down(1, Offset(width * .75f, y))
            moveTo(0, Offset(width * .39f, y), 120)
            moveTo(1, Offset(width * .61f, y), 120)
            up(1)
            up(0)
        }
        compose.onNodeWithText("Studio").assertExists()
        compose.onNodeWithText("VenOS Studio").assertDoesNotExist()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Studio").assertDoesNotExist()
    }

    @Test
    fun cancelledPinchReturnsToHome() {
        compose.onNodeWithTag("venos-home").performTouchInput {
            val y = height * .79f
            down(0, Offset(width * .25f, y))
            down(1, Offset(width * .75f, y))
            moveTo(0, Offset(width * .39f, y), 120)
            moveTo(1, Offset(width * .61f, y), 120)
            cancel()
        }
        compose.onNodeWithText("Studio").assertDoesNotExist()
    }

    @Test
    fun draggingSummaryToRemoveOnlyHidesTheHomeWidget() {
        val preferences = compose.activity.getSharedPreferences("launcher", android.content.Context.MODE_PRIVATE)
        val saved = preferences.getBoolean("home_summary", true)
        val existed = preferences.contains("home_summary")
        try {
            openHomeEditor()
            val summary = compose.onNodeWithTag("home-widget-Summary").fetchSemanticsNode().boundsInRoot
            val root = compose.onRoot()
            root.performTouchInput {
                down(summary.center)
                moveTo(summary.center + Offset(0f, -65f), 90)
            }
            val remove = compose.onNodeWithContentDescription("Lepas dari Home").fetchSemanticsNode().boundsInRoot.center
            root.performTouchInput {
                moveTo(remove, 180)
                up()
            }
            compose.onNodeWithTag("home-widget-Summary").assertDoesNotExist()
        } finally {
            val edit = preferences.edit()
            if (existed) edit.putBoolean("home_summary", saved) else edit.remove("home_summary")
            edit.commit()
        }
    }

    private fun openHomeEditor() {
        compose.onNodeWithTag("venos-home").performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithText("Studio").assertExists()
    }

    private fun openStudio() {
        openHomeEditor()
        compose.onNodeWithText("Studio").performClick()
        compose.onNodeWithText("VenOS Studio").assertExists()
    }
}
