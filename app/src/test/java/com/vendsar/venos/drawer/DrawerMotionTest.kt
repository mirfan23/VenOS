package com.vendsar.venos.drawer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerMotionTest {
    @Test
    fun upwardFlingOpensFromEitherPosition() {
        assertTrue(drawerShouldOpen(.2f, -1500f))
        assertTrue(drawerShouldOpen(.5f, -1500f))
    }

    @Test
    fun downwardFlingClosesFromEitherPosition() {
        assertFalse(drawerShouldOpen(.2f, 1500f))
        assertFalse(drawerShouldOpen(.5f, 1500f))
        assertFalse(drawerShouldOpen(.95f, 1500f))
    }

    @Test
    fun slowReleaseUsesPosition() {
        assertFalse(drawerShouldOpen(.2f, -500f))
        assertTrue(drawerShouldOpen(.5f, 500f))
        assertFalse(drawerShouldOpen(.35f, 1200f))
        assertTrue(drawerShouldOpen(.36f, -1200f))
    }
}

class DrawerMotionSideTest {
    // Settling only animates when the position changes; these cases stay put, so no frame clock is needed.
    private val motion = DrawerMotion(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined))

    @Test
    fun verticalDragMovesTheDrawerFromTheBottom() {
        motion.dragVertically(.4f)
        org.junit.Assert.assertEquals(0, motion.side)
        org.junit.Assert.assertEquals(.4f, motion.position, 0f)
        assertTrue(motion.dragging)
        val offset = motion.contentOffset(1000f, 2000f, previewPosition = 0f)
        org.junit.Assert.assertEquals(0f, offset.x, 0f)
        org.junit.Assert.assertEquals(1200f, offset.y, .01f)
        org.junit.Assert.assertEquals(HomeExposure(0f, 1f, .6f), motion.homeExposure(smartPosition = 0f, previewPosition = 0f))
    }

    @Test
    fun edgeSwipeClosesTowardItsSide() {
        motion.dragFromEdge(-.25f)
        org.junit.Assert.assertEquals(-1, motion.side)
        org.junit.Assert.assertEquals(.75f, motion.position, 0f)
        org.junit.Assert.assertEquals(-250f, motion.contentOffset(1000f, 2000f, 0f).x, .01f)
        org.junit.Assert.assertEquals(HomeExposure(.75f, 1f, 1f), motion.homeExposure(0f, 0f))

        motion.dragFromEdge(.25f)
        org.junit.Assert.assertEquals(1, motion.side)
        org.junit.Assert.assertEquals(250f, motion.contentOffset(1000f, 2000f, 0f).x, .01f)
        org.junit.Assert.assertEquals(HomeExposure(0f, .25f, 1f), motion.homeExposure(0f, 0f))
    }

    @Test
    fun endingAGestureOnlySettlesItsOwnDirection() {
        motion.dragFromEdge(0f)
        motion.endVertical(open = true)
        assertTrue(motion.dragging)
        motion.endEdge(open = true)
        assertFalse(motion.dragging)
        org.junit.Assert.assertEquals(1f, motion.position, 0f)
    }

    @Test
    fun sideResetsWhenHiddenOrRestingOpen() {
        motion.dragFromEdge(0f)
        motion.endEdge(open = true)
        motion.resetSide(visible = true, open = false)
        org.junit.Assert.assertEquals(1, motion.side)
        motion.resetSide(visible = true, open = true)
        org.junit.Assert.assertEquals(0, motion.side)

        motion.dragFromEdge(-.0f)
        motion.resetSide(visible = true, open = true)
        org.junit.Assert.assertEquals(1, motion.side)
        motion.resetSide(visible = false, open = false)
        org.junit.Assert.assertEquals(0, motion.side)
    }

    @Test
    fun studioPreviewAndSmartSpaceLimitTheExposedHome() {
        org.junit.Assert.assertEquals(0f, motion.contentOffset(1000f, 2000f, previewPosition = 1f).y, 0f)
        val exposed = motion.homeExposure(smartPosition = .3f, previewPosition = .5f)
        org.junit.Assert.assertEquals(HomeExposure(.3f, 1f, .5f), exposed)
        assertTrue(exposed.visible)
        assertFalse(motion.homeExposure(smartPosition = 1f, previewPosition = 0f).visible)
    }
}
