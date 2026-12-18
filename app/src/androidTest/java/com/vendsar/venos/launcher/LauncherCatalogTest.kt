package com.vendsar.venos.launcher

import android.util.Log
import android.content.pm.LauncherApps
import org.junit.Assume.assumeTrue
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherCatalogTest {
    @Test
    fun profileEntriesHaveUniqueKeysAndPrimaryKeysStayCompatible() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val apps = context.loadLauncherApps()
        assertTrue(apps.isNotEmpty())
        assertEquals(apps.size, apps.distinctBy(LauncherApp::key).size)
        assertTrue(apps.filter { it.profileSerial == null }.all { it.key == it.component.flattenToString() })
        val whatsapp = apps.filter { it.component.packageName == "com.whatsapp" }
        Log.i("VenOSCatalogTest", "WhatsApp entries=${whatsapp.size}, secondary=${whatsapp.count { it.profileSerial != null }}")
    }

    @Test
    fun opensRequestedWhatsAppProfileOnDevice() {
        val arguments = InstrumentationRegistry.getArguments()
        val requested = arguments.getString("whatsAppProfile")
        assumeTrue(requested in listOf("primary", "secondary"))
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = context.loadLauncherApps().first {
            it.component.packageName == "com.whatsapp" && (it.profileSerial != null) == (requested == "secondary")
        }
        context.getSystemService(LauncherApps::class.java)
            .startMainActivity(app.component, requireNotNull(app.user), null, null)
    }

    @Test
    fun inspectsWhatsAppShortcutsByProfile() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("inspectWhatsAppShortcuts") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val launcher = context.getSystemService(LauncherApps::class.java)
        assertTrue("Shortcut host access required", launcher.hasShortcutHostPermission())
        val query = LauncherApps.ShortcutQuery().setPackage("com.whatsapp").setQueryFlags(
            LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
        )
        val apps = context.loadLauncherApps().filter { it.component.packageName == "com.whatsapp" }
        for (user in apps.mapNotNull { it.user }.distinct()) {
            val result = runCatching { launcher.getShortcuts(query, user).orEmpty() }
            result.onSuccess { shortcuts ->
                Log.i("VenOSShortcutProbe", "$user total=${shortcuts.size} manifest=${shortcuts.count { it.isDeclaredInManifest }} " +
                    "dynamic=${shortcuts.count { it.isDynamic }} pinned=${shortcuts.count { it.isPinned }}")
                val homeLabels = setOf("whatsapp", "buka whatsapp", "open whatsapp", "home", "chat list", "daftar chat", "chats")
                val possibleHome = shortcuts.count { it.shortLabel?.toString()?.trim()?.lowercase() in homeLabels }
                Log.i("VenOSShortcutProbe", "$user possibleHomeLabels=$possibleHome")
            }.onFailure { Log.i("VenOSShortcutProbe", "$user queryError=${it.javaClass.simpleName}") }
        }
    }
}
