package com.vendsar.venos.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeFoldersTest {
    @Test
    fun droppingOnAppCreatesFolderAndClearsSourceSlot() {
        val result = HomeArrangement(listOf("one", "two"), emptyMap()).drop("two", 0) { "folder" }
        assertEquals(listOf("folder"), result.slots)
        assertEquals(listOf("one", "two"), result.folders.getValue("folder").apps)
    }

    @Test
    fun droppingOnFolderAddsAppOnce() {
        val arrangement = HomeArrangement(listOf("folder"), mapOf("folder" to HomeFolder("Work", listOf("one", "two"))))
        val result = arrangement.drop("three", 0) { error("Existing folder should be reused") }
        assertEquals(listOf("one", "two", "three"), result.folders.getValue("folder").apps)
        assertEquals(result, result.drop("three", 0) { error("App is already in the folder") })
    }

    @Test
    fun movingAppOutOfTwoAppFolderReplacesFolderWithLastApp() {
        val arrangement = HomeArrangement(listOf("folder"), mapOf("folder" to HomeFolder("Work", listOf("one", "two"))))
        assertEquals(HomeArrangement(listOf("two", "one"), emptyMap()), arrangement.moveOut("one"))
    }

    @Test
    fun reorderingVisibleAppsKeepsMissingAppsInTheirSlots() {
        val folder = HomeFolder("Work", listOf("one", "hidden", "two", "three"))
        assertEquals(listOf("three", "hidden", "one", "two"), folder.reordered(listOf("three", "one", "two")).apps)
        assertEquals(folder, folder.reordered(listOf("one", "one")))
        assertEquals(folder, folder.reordered(listOf("unknown")))
    }
}
