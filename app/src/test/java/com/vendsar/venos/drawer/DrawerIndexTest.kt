package com.vendsar.venos.drawer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DrawerIndexTest {
    @Test
    fun alphabetNormalizesAccentsAndGroupsOtherCharacters() {
        assertEquals('E', drawerInitial(" Écran"))
        assertEquals('A', drawerInitial("access"))
        assertEquals('#', drawerInitial("123 Media"))
    }

    @Test
    fun nonexistentLettersGoToTheNextAvailableSectionOrTheLastLetter() {
        val starts = mapOf('B' to 0, 'P' to 10, '#' to 20)
        assertEquals(0, closestDrawerIndex('B', starts))
        assertEquals(10, closestDrawerIndex('G', starts))
        assertEquals(10, closestDrawerIndex('Z', starts))
        assertEquals(20, closestDrawerIndex('#', starts))
        assertNull(closestDrawerIndex('A', emptyMap()))
    }
}
