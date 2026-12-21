package com.vendsar.venos.studio

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioNavigationTest {
    private fun first(): StudioSection = StudioSection.entries.first()

    @Test
    fun backStepsOutOfPreviewThenHomePanelsBeforeClosing() {
        val studio = StudioNavigation()
        studio.prepareOpen(fromSmart = false, overHome = true)
        studio.toggleHomePages()
        studio.expandHomeSettings()
        studio.showPreview(StudioPreviewTarget.Drawer)

        assertTrue(studio.back())
        assertNull(studio.preview)
        assertTrue(studio.back())
        assertFalse(studio.homeSettingsExpanded)
        assertTrue(studio.back())
        assertFalse(studio.homePagesExpanded)
        assertFalse(studio.back())
    }

    @Test
    fun homePanelsDoNotCatchBackInFullStudio() {
        val studio = StudioNavigation()
        studio.prepareOpen(fromSmart = true, overHome = false)
        studio.toggleHomePages()
        assertFalse(studio.back())
        assertTrue(studio.fromSmart)
    }

    @Test
    fun openingResetsSectionPreviewAndPanels() {
        val studio = StudioNavigation(first(), StudioPreviewTarget.Smart)
        studio.toggleHomePages()
        studio.prepareOpen(fromSmart = false, overHome = true)
        assertNull(studio.section)
        assertNull(studio.preview)
        assertFalse(studio.homePagesExpanded)
        assertTrue(studio.overHome)
    }

    @Test
    fun pinchMovesStudioOverHomeOnceAndEndsWithTheGesture() {
        val studio = StudioNavigation()
        studio.prepareOpen(fromSmart = true, overHome = false)
        studio.expandHomeSettings()
        studio.followPinch(.2f)
        assertTrue(studio.overHome)
        assertFalse(studio.homeSettingsExpanded)
        assertEquals(.2f, studio.drag)

        studio.expandHomeSettings()
        studio.followPinch(.5f)
        assertTrue("A pinch in progress does not reset the panels again", studio.homeSettingsExpanded)
        studio.followPinch(null)
        assertNull(studio.drag)
    }

    @Test
    fun edgeSwipeMovesStudioAgainstTheFinger() {
        val studio = StudioNavigation()
        studio.followEdge(.25f)
        assertEquals(.75f, studio.drag)
        studio.followEdge(2f)
        assertEquals(0f, studio.drag)
        studio.followEdge(0f)
        assertNull(studio.drag)
    }

    @Test
    fun sectionAndPreviewSurviveSavingOnly() {
        val studio = StudioNavigation()
        studio.prepareOpen(fromSmart = true, overHome = true)
        studio.selectSection(first())
        studio.showPreview(StudioPreviewTarget.Smart)
        studio.toggleHomePages()

        val saved = with(StudioNavigation.Saver) { SaverScope { true }.save(studio) }!!
        val restored = StudioNavigation.Saver.restore(saved)!!
        assertEquals(first(), restored.section)
        assertEquals(StudioPreviewTarget.Smart, restored.preview)
        assertFalse(restored.homePagesExpanded)
        assertFalse(restored.fromSmart)
    }
}
