package com.vendsar.venos.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutStoreTest {
    private class FakeStorage : HomeLayoutStorage {
        var pages: List<HomePage>? = null
        var folders: Map<String, HomeFolder>? = null
        var primary: String? = null
        var columns: Int? = null
        var dock: List<String>? = null
        var autoHideDock: Boolean? = null
        var pageSaves = 0

        override fun savePages(pages: List<HomePage>, folders: Map<String, HomeFolder>, primaryPageId: String) {
            this.pages = pages
            this.folders = folders
            primary = primaryPageId
            pageSaves++
        }

        override fun savePrimaryPage(id: String) { primary = id }
        override fun saveColumns(columns: Int) { this.columns = columns }
        override fun saveDock(keys: List<String>) { dock = keys }
        override fun saveAutoHideDock(enabled: Boolean) { autoHideDock = enabled }
    }

    private val storage = FakeStorage()

    private fun store(
        vararg pages: HomePage,
        folders: Map<String, HomeFolder> = emptyMap(),
        primary: String = pages.first().id,
        columns: Int = 4,
    ) = HomeLayoutStore(storage, HomeLayout(pages.toList(), folders, primary, columns, dock = null, autoHideDock = false))

    private fun full(count: Int, prefix: String = "app") = List(count) { "$prefix$it" }

    @Test
    fun opensOnThePrimaryPageAndFallsBackToTheFirstWhenItIsGone() {
        val layout = store(HomePage("first"), HomePage("primary"), primary = "primary")
        assertEquals(1, layout.pageIndex)
        assertEquals("primary", layout.primaryPageId)

        val fallback = store(HomePage("first"), HomePage("second"), primary = "deleted")
        assertEquals(0, fallback.pageIndex)
        assertEquals("first", fallback.primaryPageId)
    }

    @Test
    fun movesWideFolderThatNoLongerFitsWhenOpenedAndSavesOnlyThen() {
        val wide = mapOf("folder:wide" to HomeFolder("Wide", listOf("a", "b"), FolderSpan(2, 2)))
        // Index 3 is the last column of a 4-column grid, so a 2×2 folder cannot start there.
        val layout = store(HomePage("home", listOf("x", "y", "z", "folder:wide")), folders = wide)
        val moved = layout.pages.single().slots
        assertTrue(moved.indexOf("folder:wide") in moved.gridPlacement(4, wide).anchors)
        assertEquals(1, storage.pageSaves)

        val valid = FakeStorage()
        HomeLayoutStore(valid, HomeLayout(listOf(HomePage("home", moved)), wide, "home", 4, null, false))
        assertEquals(0, valid.pageSaves)
    }

    @Test
    fun toggleAddsToTheFirstFreeSlotOfTheCurrentPageThenRemovesFromAnywhere() {
        val layout = store(HomePage("first", listOf("a", EmptyHomeSlot, "b")), HomePage("second", listOf("c")))
        layout.pageIndex = 1
        layout.toggleApp("new")
        assertEquals(listOf("c", "new"), layout.pages[1].slots)
        assertEquals(layout.pages, storage.pages)

        layout.toggleApp("a")
        assertEquals(listOf(EmptyHomeSlot, EmptyHomeSlot, "b"), layout.pages[0].slots)
        assertFalse(layout.contains("a"))
    }

    @Test
    fun toggleDoesNothingWhenTheCurrentPageIsFull() {
        val layout = store(HomePage("home", full(16)))
        layout.toggleApp("extra")
        assertFalse(layout.contains("extra"))
        assertEquals(0, storage.pageSaves)
    }

    @Test
    fun droppingOnAnAppCreatesAFolderAndRemovesTheAppFromOtherPages() {
        val layout = store(HomePage("first", listOf("target")), HomePage("second", listOf("moving", "other")))
        assertTrue(layout.dropApp("moving", 0) { "folder:new" })
        assertEquals(listOf("folder:new"), layout.pages[0].slots)
        assertEquals(HomeFolder("Folder", listOf("target", "moving")), layout.folders["folder:new"])
        assertEquals(listOf(EmptyHomeSlot, "other"), layout.pages[1].slots)
        assertEquals(layout.folders, storage.folders)
    }

    @Test
    fun droppingWhereTheAppAlreadyIsChangesNothing() {
        val folders = mapOf("folder:f" to HomeFolder("F", listOf("a", "b")))
        val layout = store(HomePage("home", listOf("x", "folder:f")), folders = folders)
        assertFalse(layout.dropApp("x", 0) { error("no folder expected") })
        assertFalse(layout.dropApp("a", 1) { error("no folder expected") })
        assertEquals(0, storage.pageSaves)
    }

    @Test
    fun removingAnAppFromATwoAppFolderLeavesTheOtherAppInItsSlot() {
        val folders = mapOf("folder:f" to HomeFolder("F", listOf("a", "b")))
        val layout = store(HomePage("home", listOf("x", "folder:f")), folders = folders)
        layout.removeApps(listOf("a"))
        assertEquals(listOf("x", "b"), layout.pages.single().slots)
        assertTrue(layout.folders.isEmpty())
    }

    @Test
    fun missingAppsIncludeFolderContentsButNotFolderIdsOrEmptySlots() {
        val folders = mapOf("folder:f" to HomeFolder("F", listOf("installed", "gone-in-folder")))
        val layout = store(HomePage("home", listOf("gone", EmptyHomeSlot, "folder:f", "installed")), folders = folders)
        assertEquals(listOf("gone", "gone-in-folder"), layout.missingApps(setOf("installed")))
    }

    @Test
    fun changingColumnsIsRefusedWhenAWideFolderWouldLoseItsBlock() {
        val folders = mapOf("folder:wide" to HomeFolder("Wide", listOf("a", "b"), FolderSpan(2, 2)))
        val slots = listOf("folder:wide", EmptyHomeSlot, "p2", "p3", EmptyHomeSlot, EmptyHomeSlot) + full(10, "q")
        val layout = store(HomePage("home", slots), folders = folders)
        val saves = storage.pageSaves

        assertFalse(layout.changeColumns(3))
        assertEquals(4, layout.columns)
        assertEquals(slots, layout.pages.single().slots)
        assertNull(storage.columns)
        assertEquals(saves, storage.pageSaves)

        // Five columns leave no free 2×2 block either on this packed page.
        assertFalse(layout.changeColumns(5))

        val plain = FakeStorage()
        val roomy = HomeLayoutStore(plain, HomeLayout(listOf(HomePage("home", full(6))), emptyMap(), "home", 4, null, false))
        assertTrue(roomy.changeColumns(5))
        assertEquals(5, roomy.columns)
        assertEquals(5, plain.columns)
        assertEquals(1, plain.pageSaves)
    }

    @Test
    fun growingAFolderMovesItToAFree2x2BlockOrReportsThatThereIsNone() {
        val folder = HomeFolder("F", listOf("a", "b"))
        val roomy = store(HomePage("home", listOf("x", "y", "z", "folder:f")), folders = mapOf("folder:f" to folder))
        assertTrue(roomy.updateFolderLayout(0, 3, folder.copy(span = FolderSpan(2, 2))))
        val slots = roomy.pages.single().slots
        assertTrue(slots.indexOf("folder:f") in slots.gridPlacement(4, roomy.folders).anchors)
        assertEquals(FolderSpan(2, 2), roomy.folders.getValue("folder:f").span)

        val crowded = FakeStorage()
        val packed = full(15).toMutableList().apply { add(3, "folder:f") }
        val layout = HomeLayoutStore(crowded, HomeLayout(listOf(HomePage("home", packed)), mapOf("folder:f" to folder), "home", 4, null, false))
        assertFalse(layout.updateFolderLayout(0, 3, folder.copy(span = FolderSpan(2, 2))))
        assertEquals(FolderSpan.Single, layout.folders.getValue("folder:f").span)
        assertEquals(0, crowded.pageSaves)
    }

    @Test
    fun removingAPageKeepsTheActivePageAndDropsTheRemovedPagesFolders() {
        val folders = mapOf("folder:gone" to HomeFolder("Gone", listOf("a", "b")))
        val layout = store(HomePage("first"), HomePage("second", listOf("folder:gone")), HomePage("third"), folders = folders, primary = "second")
        layout.pageIndex = 2
        assertEquals(1, layout.removePage("second"))
        assertEquals(1, layout.pageIndex)
        assertEquals(listOf("first", "third"), layout.pages.map(HomePage::id))
        assertTrue(layout.folders.isEmpty())
        assertEquals("first", layout.primaryPageId)
        assertEquals("first", storage.primary)

        assertNull(layout.removePage("missing"))
    }

    @Test
    fun removingTheShownPageShowsThePageThatTookItsPlace() {
        val layout = store(HomePage("first"), HomePage("second"), HomePage("third"))
        layout.pageIndex = 1
        assertEquals(1, layout.removePage("second"))
        assertEquals("third", layout.pages[layout.pageIndex].id)
    }

    @Test
    fun movingThePageSwapsItWithItsNeighbourAndFollowsIt() {
        val layout = store(HomePage("first"), HomePage("second"))
        assertEquals(1, layout.moveCurrentPage(1))
        assertEquals(listOf("second", "first"), layout.pages.map(HomePage::id))
        assertEquals("first", layout.pages[layout.pageIndex].id)

        val saves = storage.pageSaves
        assertNull(layout.moveCurrentPage(1))
        assertEquals(saves, storage.pageSaves)
    }

    @Test
    fun addingPagesStopsAtTheLimit() {
        val layout = store(HomePage("home"))
        repeat(MaxHomePages - 1) { assertEquals(it + 1, layout.addPage("page$it")) }
        assertNull(layout.addPage("one-too-many"))
        assertEquals(MaxHomePages, layout.pages.size)
    }

    @Test
    fun primaryPageDockAndAutoHideArePersisted() {
        val layout = store(HomePage("first"), HomePage("second"))
        layout.setPrimaryPage("second")
        assertEquals("second", storage.primary)
        layout.setPrimaryPage("unknown")
        assertEquals("first", layout.primaryPageId)

        layout.saveDock(listOf("phone", "camera"))
        assertEquals(listOf("phone", "camera"), layout.dock)
        assertEquals(listOf("phone", "camera"), storage.dock)

        layout.changeAutoHideDock(true)
        assertTrue(layout.autoHideDock)
        assertEquals(true, storage.autoHideDock)
    }

    @Test
    fun renamingAndReorderingChangeOnlyTheFolderInThatSlot() {
        val folder = HomeFolder("Old", listOf("a", "b", "c"))
        val layout = store(HomePage("home", listOf("x", "folder:1")), folders = mapOf("folder:1" to folder))
        layout.renameFolder(0, 1, "New")
        assertEquals("New", layout.folders.getValue("folder:1").title)

        layout.reorderFolder(0, 1, listOf("c", "a", "b"))
        assertEquals(listOf("c", "a", "b"), layout.folders.getValue("folder:1").apps)

        val saves = storage.pageSaves
        layout.reorderFolder(0, 1, listOf("c", "a", "b"))
        layout.renameFolder(0, 0, "Not a folder")
        assertEquals(saves, storage.pageSaves)
    }

    @Test
    fun movingOutOfAFolderNeedsAFreeSlot() {
        val folder = HomeFolder("F", listOf("a", "b", "c"))
        val layout = store(HomePage("home", listOf("folder:1")), folders = mapOf("folder:1" to folder))
        assertTrue(layout.moveOutOfFolder(0, "c"))
        assertEquals(listOf("a", "b"), layout.folders.getValue("folder:1").apps)
        assertTrue("c" in layout.pages.single().slots)

        val crowded = store(HomePage("home", listOf("folder:1") + full(15)), folders = mapOf("folder:1" to folder))
        val saves = storage.pageSaves
        assertFalse(crowded.moveOutOfFolder(0, "a"))
        assertEquals(saves, storage.pageSaves)
    }

    @Test
    fun clearingASlotRemovesItsFolderAndSwappingKeepsBoth() {
        val folder = HomeFolder("F", listOf("a", "b"))
        val layout = store(HomePage("home", listOf("x", "folder:1", "y")), folders = mapOf("folder:1" to folder))
        layout.swapSlots(0, 0, 2)
        assertEquals(listOf("y", "folder:1", "x"), layout.pages.single().slots)

        layout.clearSlot(0, 1)
        assertEquals(listOf("y", EmptyHomeSlot, "x"), layout.pages.single().slots)
        assertFalse("folder:1" in layout.folders)
    }

    @Test
    fun movingToAnotherPageNeedsRoomThere() {
        val layout = store(HomePage("first", listOf("x")), HomePage("second", full(16)), HomePage("third"))
        assertFalse(layout.moveToPage(0, 1, HomeEditTarget.Grid(0)))
        assertTrue(layout.moveToPage(0, 2, HomeEditTarget.Grid(0)))
        assertEquals(listOf("x"), layout.pages[2].slots)

        val blocks = store(HomePage("first", blocks = listOf(HomeBlock.Summary, HomeBlock.Apps)), HomePage("second"))
        assertTrue(blocks.moveToPage(0, 1, HomeEditTarget.Block(HomeBlock.Summary)))
        assertEquals(listOf(HomeBlock.Summary, HomeBlock.Apps), blocks.pages[1].blocks)
        blocks.placeBlock(1, HomeBlock.Summary, HomeBlock.Apps)
        assertEquals(listOf(HomeBlock.Apps, HomeBlock.Summary), blocks.pages[1].blocks)
    }
}
