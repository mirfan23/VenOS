package com.vendsar.venos.drawer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerSettingsTest {
    private class FakeStorage : DrawerSettingsStorage {
        var folders: DrawerFolders? = null
        var grouped: Boolean? = null
        var opacity: Float? = null
        var shortUp: Boolean? = null
        override fun saveFolders(folders: DrawerFolders) { this.folders = folders }
        override fun saveGroupAllApps(grouped: Boolean) { this.grouped = grouped }
        override fun saveOpacity(opacity: Float) { this.opacity = opacity }
        override fun saveShortUpCloses(enabled: Boolean) { shortUp = enabled }
    }

    private val storage = FakeStorage()
    private fun settings(opacity: Float = .65f) =
        DrawerSettings(storage, DrawerPreferences(DrawerFolders(), groupAllApps = false, opacity = opacity, shortUpCloses = false))

    @Test
    fun savedOpacityOutsideTheSliderIsClamped() {
        assertEquals(DrawerSettings.MinOpacity, settings(.1f).opacity, 0f)
        assertEquals(DrawerSettings.MaxOpacity, settings(1f).opacity, 0f)
    }

    @Test
    fun opacityIsSavedOnlyWhenTheSliderIsReleased() {
        val settings = settings()
        settings.previewOpacity(.8f)
        assertEquals(.8f, settings.opacity, 0f)
        assertNull(storage.opacity)
        settings.saveOpacity()
        assertEquals(.8f, storage.opacity)
    }

    @Test
    fun choicesAreShownAndSaved() {
        val settings = settings()
        val folders = DrawerFolders(titles = mapOf("custom:1" to "Kerja"), assignments = mapOf("a/b" to "custom:1"))
        settings.updateFolders(folders)
        settings.changeGroupAllApps(true)
        settings.changeShortUpCloses(true)
        assertEquals(folders, settings.folders)
        assertEquals(folders, storage.folders)
        assertTrue(settings.groupAllApps)
        assertEquals(true, storage.grouped)
        assertTrue(settings.shortUpCloses)
        assertEquals(true, storage.shortUp)
        settings.changeShortUpCloses(false)
        assertFalse(settings.shortUpCloses)
    }
}
