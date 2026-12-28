package com.vendsar.venos.home

import org.junit.Assert.*
import org.junit.Test

class HomeGridPlacementTest {
    private val folders = mapOf("folder" to HomeFolder("Bank", listOf("a", "b"), FolderSpan(2, 2)))

    @Test
    fun wideFolderReservesFourCells() {
        val placement = listOf("folder").gridPlacement(4, 4, folders)
        assertEquals(setOf(0), placement.anchors)
        assertEquals(listOf(0, 0, 0), listOf(1, 4, 5).map(placement::coveredAnchor))
        assertEquals(2, placement.firstFree())
    }

    @Test
    fun movingAppCannotOverwriteWideFolder() {
        val slots = listOf("folder", "_", "app")
        assertEquals(slots, slots.swapWithWideFolders(2, 1, 4, 4, folders))
        assertEquals(slots, slots.swapWithWideFolders(0, 3, 4, 4, folders))
    }

    @Test
    fun existingFolderMovesToFreeBlockAndPreservesNeighbor() {
        val slots = listOf("folder", "app")
        val migrated = slots.arrangeWideFolders(4, 4, folders)
        assertEquals("app", migrated[1])
        assertEquals(setOf(migrated.indexOf("folder")), migrated.gridPlacement(4, 4, folders).anchors)
        assertNotEquals(0, migrated.indexOf("folder"))
    }

    @Test
    fun crossPageDropNeedsFourFreeCells() {
        val first = HomePage("first", listOf("folder"))
        val checkerboard = List(16) { if ((it / 4 + it % 4) % 2 == 0) "app$it" else "_" }
        val pages = listOf(first, HomePage("second", checkerboard))
        assertEquals(pages, pages.moveAcrossPages(0, 1, HomeEditTarget.Grid(0), 4, 4, folders))
    }

    @Test
    fun landscapeLeavesOutRowsOnlyLiftedWidgetsCover() {
        val widgets = mapOf(
            "summary" to HomeWidget(HomeWidgetKind.Summary, FolderSpan(5, 2)),
            "controls" to HomeWidget(HomeWidgetKind.Controls, FolderSpan(3, 1)),
        )
        // Summary fills rows 0 and 1; Controls shares row 2 with an app, so that row stays.
        val slots = List(10) { if (it == 0) "summary" else "_" } + listOf("controls", "_", "_", "app")
        val placement = slots.gridPlacement(5, 6, emptyMap(), widgets)
        val hidden = placement.rowsCoveredOnlyBy(listOf(0, 10), 5, 6)
        assertEquals(setOf(0, 1), hidden)

        val rows = HomeGridRows(6, hidden)
        assertEquals(4, rows.visible)
        assertEquals(listOf(0, 0, 0, 1, 2, 3), (0 until 6).map(rows::top))
        assertEquals(listOf(2, 2, 3, 4, 5, 5), listOf(-1, 0, 1, 2, 3, 9).map(rows::rowAt))
        assertFalse(rows.fits(5, FolderSpan(1, 1), 5))
        assertTrue(rows.fits(10, FolderSpan(2, 2), 5))
    }

    @Test
    fun rowsAllDrawnWithoutLiftedWidgets() {
        val rows = HomeGridRows(4)
        assertEquals(4, rows.visible)
        assertEquals(listOf(0, 1, 2, 3), (0 until 4).map(rows::top))
        assertEquals(listOf(0, 3), listOf(0, 7).map(rows::rowAt))
    }
}
