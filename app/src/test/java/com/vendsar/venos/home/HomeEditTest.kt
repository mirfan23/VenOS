package com.vendsar.venos.home

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.vendsar.venos.drawer.DrawerFilter
import com.vendsar.venos.drawer.matchesDrawerCategory

class HomeEditTest {
    @Test
    fun widgetPlacementCanCrossTheAppGridAndPersistsMissingBlockDefaults() {
        val starting = homeBlocks("Summary|Controls|Apps", androidFirst = false)
        assertEquals(listOf(HomeBlock.Summary, HomeBlock.Controls, HomeBlock.Apps, HomeBlock.Android), starting)
        assertEquals(listOf(HomeBlock.Summary, HomeBlock.Apps, HomeBlock.Controls, HomeBlock.Android),
            starting.placeBlock(HomeBlock.Controls, HomeBlock.Apps))
    }

    @Test
    fun oldAndroidFirstPreferenceStillMigrates() {
        assertEquals(HomeBlock.Android, homeBlocks(null, androidFirst = true).first())
    }

    @Test
    fun swapsOccupiedAndEmptyGridSlotsWithoutChangingFolderContents() {
        val slots = listOf("folder:1", EmptyHomeSlot, "example")
        assertEquals(listOf("example", EmptyHomeSlot, "folder:1"), slots.swapHomeSlots(0, 2))
        assertEquals(listOf(EmptyHomeSlot, "folder:1", "example"), slots.swapHomeSlots(0, 1))
    }

    @Test
    fun workRulesMatchTheThreeRequestedPackagesWithoutMatchingLookalikes() {
        fun work(value: String) = matchesDrawerCategory(DrawerFilter.Work, value, ApplicationInfo.CATEGORY_UNDEFINED)
        assertTrue(work("com.example.auto_finance"))
        assertTrue(work("com.kiselindonesia.bayaraja"))
        assertTrue(work("com.rakit.klik"))
        assertFalse(work("com.rakitpalsu.klik"))
        assertFalse(work("com.example.auto_finance_copy"))
    }

    @Test
    fun financeUsesKnownPackagesAndGamesUsesAndroidCategory() {
        assertTrue(matchesDrawerCategory(DrawerFilter.Finance, "com.shopeepay.id", ApplicationInfo.CATEGORY_UNDEFINED))
        assertFalse(matchesDrawerCategory(DrawerFilter.Finance, "com.example.gallery", ApplicationInfo.CATEGORY_UNDEFINED))
        assertTrue(matchesDrawerCategory(DrawerFilter.Games, "com.example.game", ApplicationInfo.CATEGORY_GAME))
    }
}
