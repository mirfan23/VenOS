package com.vendsar.venos.studio

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import com.vendsar.venos.home.HomeBlock
import com.vendsar.venos.home.FolderSpan
import com.vendsar.venos.home.HomeFolder
import com.vendsar.venos.home.HomePage
import com.vendsar.venos.home.encodeHomeFolders
import com.vendsar.venos.home.encodeHomePages
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherBackupDeviceTest {
    private val fixture = mapOf(
        "home_pages" to listOf(
            HomePage("first", listOf("folder:1"), listOf(HomeBlock.Summary, HomeBlock.Apps)),
            HomePage("second", listOf("example.app/.Main")),
        ).encodeHomePages(),
        "home_folders" to mapOf("folder:1" to HomeFolder("Games", listOf("example.one/.Main", "example.two/.Main"), FolderSpan(2, 2))).encodeHomeFolders(),
        "primary_home_page" to "second",
        "auto_hide_dock" to true,
        "home_grid_columns" to 5,
        "drawer_opacity" to .7f,
        "entertainment_stats_extra_apps" to setOf("example.app"),
        "adaptive_custom" to 0x123456,
    )

    @Test
    fun roundTripRestoresConfigurationAndKeepsDeviceSettings() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = context.getSharedPreferences("backup-test", Context.MODE_PRIVATE)
        try {
            prefs.edit().clear().putString("home_pages", "old").putBoolean("home_summary", false)
                .putInt("entertainment_widget", 42).putString("entertainment_last_game", "keep").commit()
            val encoded = LauncherBackup.encode(fixture + mapOf("entertainment_widget" to 99))
            assertFalse(encoded.contains("entertainment_widget"))
            val parsed = LauncherBackup.read(encoded.byteInputStream())
            assertEquals(fixture, parsed)
            assertTrue(LauncherBackup.restore(prefs, parsed))
            fixture.forEach { (key, value) -> assertEquals(value, prefs.all[key]) }
            assertFalse(prefs.contains("home_summary"))
            assertEquals(42, prefs.getInt("entertainment_widget", -1))
            assertEquals("keep", prefs.getString("entertainment_last_game", null))
        } finally {
            context.deleteSharedPreferences("backup-test")
        }
    }

    @Test
    fun rejectsMalformedUnsupportedAndInvalidLayoutBackups() {
        val encoded = LauncherBackup.encode(fixture)
        val wrongVersion = JSONObject(encoded).put("version", 2)
        val unknownSetting = JSONObject(encoded).apply { getJSONObject("settings").put("entertainment_widget", 99) }
        val invalidPrimary = JSONObject(encoded).apply { getJSONObject("settings").put("primary_home_page", "missing") }
        val invalidGrid = JSONObject(encoded).apply { getJSONObject("settings").put("home_grid_columns", 12) }
        for (value in listOf("invalid", wrongVersion.toString(), unknownSetting.toString(), invalidPrimary.toString(), invalidGrid.toString())) {
            assertTrue(runCatching { LauncherBackup.read(value.byteInputStream()) }.isFailure)
        }
    }
}
