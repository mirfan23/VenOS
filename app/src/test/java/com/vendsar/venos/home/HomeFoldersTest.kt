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
    fun droppingOnACellLeftByARemovedAppTakesItInsteadOfMakingAFolder() {
        val installed = setOf("moving")
        val result = HomeArrangement(listOf("removed", "moving"), emptyMap())
            .drop("moving", 0, installed::contains) { error("no folder expected") }
        assertEquals(listOf("moving"), result.slots)
        assertEquals(emptyMap<String, HomeFolder>(), result.folders)
    }

    @Test
    fun onlyKeysThatDrawSomethingAreShownOnHome() {
        val folders = mapOf("folder:f" to HomeFolder("F", listOf("a", "b")))
        val isApp = { key: String -> key == "app" }
        assertEquals(true, shownOnHome("app", folders, isApp))
        assertEquals(true, shownOnHome("folder:f", folders, isApp))
        assertEquals(true, shownOnHome(HomeWidgetKeyPrefix + "clock", folders, isApp))
        assertEquals(false, shownOnHome("removed", folders, isApp))
        assertEquals(false, shownOnHome("folder:gone", folders, isApp))
        assertEquals(false, shownOnHome(EmptyHomeSlot, folders, isApp))
    }

    @Test
    fun droppingOnAnInstalledAppStillMakesAFolder() {
        val installed = setOf("one", "two")
        val result = HomeArrangement(listOf("one", "two"), emptyMap()).drop("two", 0, installed::contains) { "folder" }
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
