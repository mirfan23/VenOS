package com.vendsar.venos.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HomePagesTest {
    @Test
    fun primaryPageFollowsItsIdAfterReorderingAndFallsBackWhenRemoved() {
        val first = HomePage("first")
        val primary = HomePage("primary")
        val reordered = listOf(primary, first, HomePage("last"))
        assertEquals("first", listOf(first, primary).primaryPageId(null))
        assertEquals("primary", reordered.primaryPageId("primary"))
        assertEquals("first", reordered.removePage("primary").primaryPageId("primary"))
    }

    @Test
    fun movesFolderToFirstFreeSlotAndPreservesItsKey() {
        val page = HomePage("first", listOf("app", "folder:bank"))
        val next = HomePage("second", listOf("another"))
        val result = listOf(page, next).moveAcrossPages(0, 1, HomeEditTarget.Grid(1), 4)
        assertEquals(listOf("app"), result[0].slots)
        assertEquals(listOf("another", "folder:bank"), result[1].slots)
    }

    @Test
    fun movesAppAcrossPagesWithoutShiftingOtherIcons() {
        val first = HomePage("first", listOf("before", "moving", "after"))
        val second = HomePage("second", listOf("other", EmptyHomeSlot, "last"))
        val result = listOf(first, second).moveAcrossPages(0, 1, HomeEditTarget.Grid(1), 4)
        assertEquals(listOf("before", EmptyHomeSlot, "after"), result[0].slots)
        assertEquals(listOf("other", "moving", "last"), result[1].slots)
    }

    @Test
    fun movingWidgetMountsItOnOnePageOnly() {
        val page = HomePage("first", blocks = HomeBlock.entries)
        val next = HomePage("second")
        val result = listOf(page, next).moveAcrossPages(0, 1, HomeEditTarget.Block(HomeBlock.Android), 4)
        assertEquals(page.blocks - HomeBlock.Android, result[0].blocks)
        assertEquals(listOf(HomeBlock.Android, HomeBlock.Apps), result[1].blocks)
    }

    @Test
    fun fullDestinationPreservesBothPages() {
        val pages = listOf(HomePage("first", listOf("app")), HomePage("second", List(16) { "app$it" }))
        assertEquals(pages, pages.moveAcrossPages(0, 1, HomeEditTarget.Grid(0), 4))
    }

    @Test
    fun removingPagePreservesWidgetsOnNearestRemainingPage() {
        val first = HomePage("first", listOf("app"), listOf(HomeBlock.Controls, HomeBlock.Apps))
        val second = HomePage("second", listOf("folder:games"), listOf(HomeBlock.Android, HomeBlock.Apps))
        val third = HomePage("third")
        val pages = listOf(first, second, third)

        assertEquals(listOf(first, third.copy(blocks = listOf(HomeBlock.Apps, HomeBlock.Android))), pages.removePage("second"))
    }

    @Test
    fun cannotRemoveOnlyHomePage() {
        val pages = listOf(HomePage("first"))
        assertEquals(pages, pages.removePage("first"))
    }

}
