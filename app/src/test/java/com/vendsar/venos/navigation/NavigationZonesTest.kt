package com.vendsar.venos.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationZonesTest {
    @Test
    fun landscapeCoversPhysicalEdgesAndKeepsRightBottomThirdFree() {
        val (left, right, recents, home) = navigationZones(2772, 1280, 0, 0, 0, true, false, 2.6f)
        assertEquals(0, left.left)
        assertEquals(2772, right.left + right.width)
        assertEquals(0, left.top)
        assertEquals(home.top, left.height)
        assertEquals(47, home.height)
        assertEquals(home.height, recents.height)
        assertEquals(1280, home.top + home.height)
        assertEquals(924, home.left)
        assertEquals(1848, home.left + home.width)
        assertTrue(recents.recents)
        assertTrue(left.triggerDistance < home.triggerDistance)
    }

    @Test
    fun nativeNavigationInsetsStayOutsideCustomZones() {
        val zones = navigationZones(2400, 1080, 0, 84, 40, false, false, 3f)
        val (_, right, _, home) = zones
        assertEquals(2316, right.left + right.width)
        assertEquals(54, home.height)
        assertEquals(1040, home.top + home.height)
    }

    @Test
    fun homeOnlyKeepsBottomZonesAndPortraitKeepsOriginalThreshold() {
        val zones = navigationZones(1080, 2400, 0, 0, 0, true, true, 3f)
        assertEquals(2, zones.size)
        assertTrue(zones.all { it.direction == 0 && it.height == 60 && it.triggerDistance == 144 })
    }

    @Test
    fun portraitWithNativeButtonsKeepsTheSystemInsetFree() {
        val (_, _, recents, home) = navigationZones(1080, 2400, 0, 0, 120, false, false, 3f)
        assertEquals(48, home.height)
        assertEquals(home.top, recents.top)
        assertEquals(2280, home.top + home.height)
    }

}
