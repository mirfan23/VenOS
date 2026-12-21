package com.vendsar.venos.home

import org.junit.Assert.assertEquals
import org.junit.Test

class FooterIndicatorTest {
    @Test
    fun searchPillShowsWhileHomeIsStill() {
        assertEquals(FooterIndicator.Search, footerIndicator(searchPill = true, pageCount = 3, pagesMoving = false, editing = false))
    }

    @Test
    fun movingPagesTurnThePillIntoDots() {
        assertEquals(FooterIndicator.Dots, footerIndicator(searchPill = true, pageCount = 3, pagesMoving = true, editing = false))
    }

    @Test
    fun aSinglePageKeepsThePillBecauseThereIsNothingToShow() {
        assertEquals(FooterIndicator.Search, footerIndicator(searchPill = true, pageCount = 1, pagesMoving = true, editing = false))
    }

    @Test
    fun editingShowsDotsForDropTargets() {
        assertEquals(FooterIndicator.Dots, footerIndicator(searchPill = true, pageCount = 2, pagesMoving = false, editing = true))
        assertEquals(FooterIndicator.None, footerIndicator(searchPill = true, pageCount = 1, pagesMoving = false, editing = true))
    }

    @Test
    fun withoutThePillHomeKeepsTheOldDots() {
        assertEquals(FooterIndicator.Dots, footerIndicator(searchPill = false, pageCount = 2, pagesMoving = false, editing = false))
        assertEquals(FooterIndicator.None, footerIndicator(searchPill = false, pageCount = 1, pagesMoving = false, editing = false))
    }
}
