package com.vendsar.venos.drawer

import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.click
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import com.vendsar.venos.launcher.AppBadgeKey
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.launcher.LauncherIcons
import com.vendsar.venos.launcher.LocalNotificationBadges

class DrawerFlingTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun useTheLaunchersKeyboardWindowMode() {
        compose.activityRule.scenario.onActivity { activity ->
            activity.enableEdgeToEdge()
            activity.window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
    }

    @Test
    fun shortFastFlickOnAppGridClosesDrawer() {
        showDrawer()
        compose.onNodeWithTag("drawer-grid").performTouchInput {
            swipeDown(startY = top + height * .23f, endY = top + height * .32f, durationMillis = 65)
        }
        compose.onNodeWithText("Home").assertExists()
        compose.onNodeWithText("Semua aplikasi").assertDoesNotExist()
    }

    @Test
    fun sameShortSlowPullLeavesDrawerOpen() {
        showDrawer()
        compose.onNodeWithTag("drawer-grid").performTouchInput {
            swipeDown(startY = top + height * .23f, endY = top + height * .32f, durationMillis = 650)
        }
        compose.onNodeWithText("Semua aplikasi").assertExists()
    }

    @Test
    fun fastPullWhileScrolledLetsGridScrollTowardTop() {
        showDrawer()
        compose.onNodeWithTag("drawer-grid").performScrollToIndex(24).performTouchInput {
            swipeDown(startY = top + height * .23f, endY = top + height * .32f, durationMillis = 65)
        }
        compose.onNodeWithText("Semua aplikasi").assertExists()
    }

    @Test
    fun nextFlickClosesAfterGridReturnsToTop() {
        showDrawer()
        val grid = compose.onNodeWithTag("drawer-grid")
        grid.performScrollToIndex(24)
        grid.performScrollToIndex(0)
        grid.performTouchInput {
            swipeDown(startY = top + height * .23f, endY = top + height * .32f, durationMillis = 65)
        }
        compose.onNodeWithText("Home").assertExists()
    }

    @Test
    fun shortGridCanStillDismissWithFlick() {
        showDrawer(appCount = 2)
        compose.onNodeWithTag("drawer-grid").performTouchInput {
            swipeDown(startY = top + height * .23f, endY = top + height * .32f, durationMillis = 65)
        }
        compose.onNodeWithText("Home").assertExists()
    }

    @Test
    fun tappingSearchOpensTheKeyboardAndResetsTheResultsPosition() {
        lateinit var view: View
        showDrawer(onView = { view = it })
        val grid = compose.onNodeWithTag("drawer-grid")
        val search = compose.onNodeWithTag("drawer-search")
        assertTrue(grid.fetchSemanticsNode().boundsInRoot.bottom <= search.fetchSemanticsNode().boundsInRoot.top)
        grid.performScrollToIndex(36)
        val started = SystemClock.elapsedRealtime()
        search.performTouchInput { click() }
        compose.waitUntil(timeoutMillis = 5_000) {
            ViewCompat.getRootWindowInsets(view)?.isVisible(WindowInsetsCompat.Type.ime()) == true
        }
        Log.i("VenOSDrawerTest", "Tap to visible IME (test synchronization included): ${SystemClock.elapsedRealtime() - started} ms")
        search.performTextInput("Aplikasi 42")
        // The results settle while the keyboard is still opening.
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onNode(hasText("Aplikasi 42") and hasAnyAncestor(hasTestTag("drawer-grid"))).isDisplayed()
        }
        search.performTextReplacement("")
        compose.waitUntil(timeoutMillis = 5_000) { compose.onNodeWithText("Aplikasi 1").isDisplayed() }
    }

    @Test
    fun horizontalSwipesChangeFilterInBothDirections() {
        showDrawer()
        val pages = compose.onNodeWithTag("drawer-filters")
        compose.onNodeWithText("Semua").assertIsSelected()
        pages.performTouchInput { swipeLeft() }
        compose.onNodeWithText("Favorit").assertIsSelected()
        pages.performTouchInput { swipeRight() }
        compose.onNodeWithText("Semua").assertIsSelected()
        compose.onNodeWithTag("drawer-grid").assertExists()
    }

    @Test
    fun groupsOnlyAllAppsAndOpensTheGroup() {
        showDrawer(appCount = 4, includeGoogle = true)
        compose.onNodeWithContentDescription("Pengaturan laci aplikasi").performClick()
        compose.onNodeWithText("Kelompokkan").performClick()
        compose.onNodeWithText("Selesai").performClick()
        compose.onNodeWithText("Google").assertExists()
        compose.onNodeWithText("Aplikasi 1").assertDoesNotExist()
        compose.onNodeWithText("Google").performClick()
        compose.onNodeWithText("Aplikasi 1").assertExists()
        compose.onNodeWithText("Favorit").performClick()
        compose.onNodeWithText("Belum ada aplikasi dalam kategori ini.").assertExists()
        compose.onNodeWithText("Kelompokkan").assertDoesNotExist()
    }

    @Test
    fun iconShowsNotificationCount() {
        showDrawer(appCount = 1, showBadge = true)
        compose.onNodeWithContentDescription("3 notifikasi").assertExists()
    }

    private fun showDrawer(
        appCount: Int = 60,
        includeGoogle: Boolean = false,
        showBadge: Boolean = false,
        onView: (View) -> Unit = {},
    ) {
        compose.setContent {
            val context = LocalContext.current
            val view = LocalView.current
            SideEffect { onView(view) }
            var open by remember { mutableStateOf(true) }
            var grouped by remember { mutableStateOf(false) }
            val apps = remember(context, appCount) {
                sampleApps(context, appCount).mapIndexed { index, app ->
                    if (includeGoogle && index < 2) app.copy(component = ComponentName("com.google.android.test$index", "Main"))
                    else app
                }
            }
            val badges = if (showBadge) mapOf(AppBadgeKey(context.packageName, android.os.Process.myUserHandle()) to 3)
                else emptyMap()
            MaterialTheme(colorScheme = darkColorScheme()) {
                CompositionLocalProvider(LocalNotificationBadges provides badges) {
                if (open) AppDrawer(
                    apps = apps,
                    appsLoaded = true,
                    groupAllApps = grouped,
                    setGroupAllApps = { grouped = it },
                    dock = emptyList(),
                    icons = remember(context) { LauncherIcons(context.packageManager) },
                    close = { open = false },
                    onCloseProgress = {},
                    onRelease = { position, velocity -> open = drawerShouldOpen(position, velocity) },
                    onEdgeCloseProgress = {},
                    opacity = 1f,
                    shortUpCloses = false,
                    launch = {},
                    toggleFavorite = {},
                    grid = emptyList(),
                    gridFull = false,
                    toggleGrid = {},
                    dragging = false,
                    updateDrag = {},
                    finishDrag = {},
                ) else Text("Home")
                }
            }
        }
    }

    private fun sampleApps(context: Context, count: Int) = (1..count).map { index ->
        LauncherApp(
            label = "Aplikasi $index",
            component = ComponentName(context.packageName, "LauncherApp$index"),
            sourcePath = context.applicationInfo.sourceDir,
        )
    }
}
