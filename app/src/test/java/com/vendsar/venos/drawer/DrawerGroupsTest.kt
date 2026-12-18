package com.vendsar.venos.drawer

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class DrawerGroupsTest {
    @Test
    fun installedAppsMatchRequestedFolders() {
        val expected = mapOf(
            DrawerGroup.Food to listOf("com.phonegap.dominos", "com.pizzahut.phd", "coffee.fore2.fore"),
            DrawerGroup.Transportation to listOf(
                "com.gojek.app", "com.grabtaxi.passenger", "com.simadamri.damriapps",
                "com.kai.kaiticketing", "com.mrt.jakarta",
            ),
            DrawerGroup.Travel to listOf("com.airbnb.android", "id.co.m.citilink.tras"),
            DrawerGroup.Shopping to listOf(
                "com.shopee.id", "com.indogrosir.sd1.myindogrosirGetx",
                "com.indomaret.klikindomaret", "com.alfamart.alfagift", "com.astro.shop",
                "id.co.superindo.mysuperindo", "com.uniqlo.id.catalogue", "id.tix.android",
            ),
            DrawerGroup.Communication to listOf(
                "com.whatsapp", "org.telegram.messenger", "com.discord", "com.mihoyo.hoyolab", "com.instagram.android",
            ),
            DrawerGroup.Media to listOf(
                "com.netflix.mediaclient", "com.vidio.android", "org.videolan.vlc", "co.benx.weverse", "com.oceanwing.soundcore",
            ),
        )
        expected.forEach { (group, packages) ->
            packages.forEach { assertEquals(it, group, drawerGroup(it, ApplicationInfo.CATEGORY_UNDEFINED)) }
        }
    }

    @Test
    fun storeAndWalletAreSeparate() {
        assertEquals(DrawerGroup.Shopping, drawerGroup("com.shopee.id", ApplicationInfo.CATEGORY_UNDEFINED))
        assertEquals(DrawerGroup.Finance, drawerGroup("com.shopeepay.id", ApplicationInfo.CATEGORY_UNDEFINED))
        assertEquals(DrawerGroup.Finance, drawerGroup("com.gojek.gopay", ApplicationInfo.CATEGORY_UNDEFINED))
    }
}
