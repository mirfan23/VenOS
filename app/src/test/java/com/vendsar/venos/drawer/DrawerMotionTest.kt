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
