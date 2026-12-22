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
}
