package com.vendsar.venos.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderResizeTest {
    private val folder = HomeFolder("F", listOf("a", "b"))
    private val folders = mapOf("f" to folder)
    private fun row(vararg keys: String) = keys.toList()

    @Test
    fun spanCellsStayInsideTheGrid() {
        assertEquals(setOf(0, 1, 2, 4, 5, 6), spanCells(0, FolderSpan(3, 2), columns = 4, capacity = 16))
        assertTrue(spanCells(2, FolderSpan(3, 1), columns = 4, capacity = 16).isEmpty())
        assertTrue(spanCells(12, FolderSpan(1, 2), columns = 4, capacity = 16).isEmpty())
        assertEquals(FolderSpan(3, 3), maxSpan(5, columns = 4, capacity = 16))
    }

    @Test
    fun anyWidthAndHeightReservesItsCells() {
        val placement = listOf("f").gridPlacement(4, 4, mapOf("f" to folder.copy(span = FolderSpan(3, 1))))
        assertEquals(setOf(0), placement.anchors)
        assertEquals(FolderSpan(3, 1), placement.spanAt(0))
        assertEquals(listOf(0, 0), listOf(1, 2).map(placement::coveredAnchor))
        assertEquals(3, placement.firstFree())
        assertEquals(4, placement.firstFree(FolderSpan(4, 1)))
    }

    @Test
    fun growingPushesNeighboursToTheNearestFreeCells() {
        val slots = row("f", "x", "y", "_", "z")
        val resized = slots.resizeFolder(0, FolderSpan(2, 2), 4, 4, folders)!!
        assertEquals(FolderSpan(2, 2), resized.folders.getValue("f").span)
        val placement = resized.slots.gridPlacement(4, 4, resized.folders)
        assertEquals(setOf(0, 1, 4, 5), placement.cellsOf(0))
        // y keeps its place; x and z move to the nearest free cells.
        assertEquals("y", resized.slots[2])
        assertEquals(setOf("x", "y", "z"), resized.slots.filter { it in setOf("x", "y", "z") }.toSet())
        listOf("x", "z").forEach { assertTrue(resized.slots.indexOf(it) !in placement.cellsOf(0)) }
    }

    @Test
    fun shrinkingLeavesFreedCellsEmpty() {
        val big = mapOf("f" to folder.copy(span = FolderSpan(2, 2)))
        val resized = row("f", "_", "y").resizeFolder(0, FolderSpan(1, 2), 4, 4, big)!!
        assertEquals(row("f", "_", "y"), resized.slots)
        assertEquals(setOf(0, 4), resized.slots.gridPlacement(4, 4, resized.folders).cellsOf(0))
    }

    @Test
    fun largerFoldersMoveWholeAndFirst() {
        val other = HomeFolder("G", listOf("c", "d"), FolderSpan(2, 1))
        val all = folders + ("g" to other)
        val slots = row("f", "g", "_", "_", "a")
        val resized = slots.resizeFolder(0, FolderSpan(2, 2), 4, 4, all)!!
        val placement = resized.slots.gridPlacement(4, 4, resized.folders)
        assertEquals(setOf(0, 1, 4, 5), placement.cellsOf(0))
        val g = resized.slots.indexOf("g")
        assertTrue(g in placement.anchors)
        assertEquals(FolderSpan(2, 1), placement.spanAt(g))
        assertTrue(resized.slots.indexOf("a") !in placement.cellsOf(0))
    }

    @Test
    fun refusesWhenTheGridHasNoRoomOrTheSizeLeavesIt() {
        val full = listOf("f") + List(15) { "app$it" }
        assertNull(full.resizeFolder(0, FolderSpan(2, 1), 4, 4, folders))
        assertNull(row("_", "_", "_", "f").resizeFolder(3, FolderSpan(2, 1), 4, 4, folders))
        assertNull(row("f").resizeFolder(0, FolderSpan(1, 5), 4, 4, folders))
    }

    @Test
    fun theWholeGridIsAllowedWhenEmpty() {
        val resized = row("f").resizeFolder(0, FolderSpan(4, 4), 4, 4, folders)!!
        assertEquals(16, resized.slots.gridPlacement(4, 4, resized.folders).cellsOf(0).size)
    }

    @Test
    fun storeResizesAndSavesOnlyWhenItFits() {
        val storage = ResizeStorage()
        val store = HomeLayoutStore(storage, HomeLayout(listOf(HomePage("home", row("f", "x"))), folders, "home", 4, 4, emptyMap(), null, false))
        assertTrue(store.resizeFolder(0, 0, FolderSpan(2, 1)))
        assertEquals(FolderSpan(2, 1), store.folders.getValue("f").span)
        assertEquals("f", store.pages.single().slots[0])
        assertTrue("x" in store.pages.single().slots)
        val saves = storage.pageSaves
        assertTrue(!store.resizeFolder(0, 0, FolderSpan(5, 1)))
        assertEquals(saves, storage.pageSaves)
    }

    @Test
    fun ungroupingPutsAppsInTheFolderCellThenNearest() {
        val three = mapOf("f" to HomeFolder("F", listOf("a", "b", "c"), FolderSpan(2, 2)), "g" to HomeFolder("G", listOf("d", "e")))
        val ungrouped = row("x", "f", "_", "y", "_", "_", "_", "g").ungroupFolder(1, 4, 4, three)!!
        assertEquals(mapOf("g" to three.getValue("g")), ungrouped.folders)
        assertEquals("a", ungrouped.slots[1])
        // The folder's other cells were nearest.
        assertEquals(setOf("b", "c"), setOf(ungrouped.slots[2], ungrouped.slots[5]))
        assertEquals(listOf("x", "y", "g"), listOf(0, 3, 7).map(ungrouped.slots::get))
    }

    @Test
    fun ungroupingRefusesWhenTheAppsDoNotFit() {
        val full = List(16) { "app$it" }.toMutableList().apply { this[0] = "f" }
        val many = mapOf("f" to HomeFolder("F", listOf("a", "b", "c")))
        assertNull(full.ungroupFolder(0, 4, 4, many))
        assertNull(full.ungroupFolder(1, 4, 4, many))
    }
}

private class ResizeStorage : HomeLayoutStorage {
    var pageSaves = 0
    override fun savePages(pages: List<HomePage>, folders: Map<String, HomeFolder>, widgets: Map<String, HomeWidget>, primaryPageId: String) { pageSaves++ }
    override fun savePrimaryPage(id: String) = Unit
    override fun saveColumns(columns: Int) = Unit
    override fun saveRows(rows: Int) = Unit
    override fun saveDock(keys: List<String>) = Unit
    override fun saveAutoHideDock(enabled: Boolean) = Unit

}
