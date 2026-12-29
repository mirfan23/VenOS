package com.vendsar.venos.controls

import androidx.test.platform.app.InstrumentationRegistry
import android.content.ComponentName
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import com.vendsar.venos.drawer.DrawerFolderEditor
import com.vendsar.venos.drawer.DrawerFolders
import com.vendsar.venos.home.EditHomeFolder
import com.vendsar.venos.home.HomeEditBoard
import com.vendsar.venos.home.HomeEditTarget
import com.vendsar.venos.home.FolderSpan
import com.vendsar.venos.home.HomeFolder
import com.vendsar.venos.home.HomeFolderTile
import com.vendsar.venos.home.HomePage
import com.vendsar.venos.home.homeEditTarget
import com.vendsar.venos.home.homeHoldDrag
import com.vendsar.venos.home.primaryPageId
import com.vendsar.venos.home.removePage
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.launcher.LauncherIcons
import com.vendsar.venos.studio.StudioHomePages

class PresentationControlsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun studioPlusAddsPageAndMinusRequiresConfirmation() {
        compose.setContent {
            var pages by remember { mutableStateOf(listOf(HomePage("first"))) }
            StudioHomePages(
                pages = pages, selected = 0, columns = 4, rows = 6, board = null, choose = {},
                add = { pages = pages + HomePage("second") },
                reorder = {}, remove = { pages = pages.removePage(it) },
            )
        }
        compose.onNodeWithContentDescription("Tambah halaman").performClick()
        compose.onNodeWithContentDescription("Hapus halaman 2").performClick()
        compose.onNodeWithText("Hapus halaman 2?").assertExists()
        compose.onNodeWithText("Hapus").performClick()
        compose.onNodeWithContentDescription("Hapus halaman 2").assertDoesNotExist()
    }

    @Test
    fun studioMarksTheSelectedPrimaryPage() {
        compose.setContent {
            val pages = remember { listOf(HomePage("first"), HomePage("second")) }
            var selected by remember { mutableStateOf(0) }
            var primary by remember { mutableStateOf("first") }
            StudioHomePages(
                pages = pages, selected = selected, columns = 4, rows = 6, board = null, choose = { selected = it },
                add = {}, reorder = {}, remove = {}, primaryPageId = primary, makePrimary = { primary = it },
            )
        }
        val primaryButton = compose.onNodeWithText("Jadikan Home utama")
        compose.onNodeWithText("Halaman 2").performClick()
        primaryButton.performClick()
        primaryButton.assertIsNotEnabled()
        compose.onNodeWithText("Halaman 1").performClick()
        primaryButton.assertIsEnabled()
    }

    @Test
    fun largeIconLaunchesAppAndMiniIconsOpenFolder() {
        var result = ""
        compose.setContent {
            val context = LocalContext.current
            val icons = remember { LauncherIcons(context.packageManager) }
            val apps = (1..5).map {
                LauncherApp("Contoh $it", ComponentName(context.packageName, "Example$it"), "")
            }
            HomeFolderTile(
                HomeFolder("Contoh folder", apps.map(LauncherApp::key), FolderSpan(2, 2)),
                apps, icons, area = DpSize(170.dp, 190.dp), launch = { result = it.label }, open = { result = "folder" },
            )
        }
        compose.onNodeWithContentDescription("Contoh 2").performClick()
        assertEquals("Contoh 2", result)
        compose.onNodeWithContentDescription("Buka folder Contoh folder").performClick()
        assertEquals("folder", result)
    }

    @Test
    fun holdingFolderAppOpensEditorOnReleaseOrMovesTheFolder() {
        val source = HomeEditTarget.Grid(0)
        val destination = HomeEditTarget.Grid(1)
        val board = HomeEditBoard()
        var action = ""
        compose.setContent {
            val context = LocalContext.current
            val app = LauncherApp("Contoh", ComponentName(context.packageName, "Example"), "")
            Box(Modifier.size(250.dp, 100.dp)) {
                HomeFolderTile(
                    HomeFolder("Folder", listOf(app.key), FolderSpan(2, 2)), listOf(app),
                    LauncherIcons(context.packageManager), area = DpSize(170.dp, 190.dp), launch = { action = "launch" },
                    modifier = Modifier.homeHoldDrag(board, source, "Folder", { from, to ->
                        action = if (from == source && to == destination) "moved" else "wrong destination"
                    }, onHold = { action = "edit" }),
                    open = { action = "open" },
                )
                Box(Modifier.offset(x = 150.dp).size(78.dp)
                    .homeEditTarget(board, destination).testTag("folder-destination"))
            }
        }
        val root = compose.onRoot()
        val nestedApp = compose.onNodeWithContentDescription("Contoh").fetchSemanticsNode().boundsInRoot.center
        val drop = compose.onNodeWithTag("folder-destination").fetchSemanticsNode().boundsInRoot.center
        root.performTouchInput { down(nestedApp) }
        try {
            compose.mainClock.advanceTimeBy(750)
            compose.runOnIdle { assertEquals("", action) }
        } finally {
            root.performTouchInput { up() }
        }
        compose.runOnIdle { assertEquals("edit", action) }
        root.performTouchInput { down(nestedApp) }
        try {
            compose.mainClock.advanceTimeBy(750)
            root.performTouchInput { moveTo(drop, 160) }
        } finally {
            root.performTouchInput { up() }
        }
        compose.runOnIdle { assertEquals("moved", action) }
    }

    @Test
    fun homeFolderEditorSavesNewTitleAndKeepsSize() {
        var saved: HomeFolder? = null
        compose.setContent {
            val context = LocalContext.current
            EditHomeFolder(HomeFolder("Awal", emptyList(), FolderSpan(3, 1)), emptyList(), LauncherIcons(context.packageManager),
                close = {}, save = { saved = it })
        }
        compose.onNodeWithText("Nama folder").performTextReplacement("Pekerjaan")
        assertEquals(null, saved)
        compose.onNodeWithText("Simpan").performClick()
        assertEquals("Pekerjaan", saved?.title)
        assertEquals(FolderSpan(3, 1), saved?.span)
    }

    @Test
    fun drawerEditorCreatesFolderAndOverridesAppAssignment() {
        var result = DrawerFolders()
        lateinit var app: LauncherApp
        compose.setContent {
            val context = LocalContext.current
            app = LauncherApp("Contoh aplikasi", ComponentName(context.packageName, "Example"), "")
            var folders by remember { mutableStateOf(DrawerFolders()) }
            DrawerFolderEditor(folders, listOf(app), null, LauncherIcons(context.packageManager), save = { folders = it; result = it }, close = {})
        }
        compose.onNodeWithText("Folder baru").performClick()
        compose.onNodeWithText("Nama folder").performTextInput("Pilihan")
        compose.onNodeWithText("Buat").performClick()
        compose.onNodeWithText("Pindahkan aplikasi").performClick()
        compose.onNodeWithText("Contoh aplikasi").performClick()
        val options = compose.onAllNodesWithText("Pilihan")
        options[options.fetchSemanticsNodes().lastIndex].performClick()
        assertEquals("Pilihan", result.groupOf(app)?.let(result.names(InstrumentationRegistry.getInstrumentation().targetContext)::get))
    }

}
