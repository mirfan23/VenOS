package com.vendsar.venos.drawer

import android.content.pm.ApplicationInfo

internal enum class DrawerGroup(val label: String) {
    Google("Google"), Xiaomi("Xiaomi"), Photography("Photography"), Food("Food"),
    Shopping("Shopping"), Communication("Communication"), Media("Media"),
    Transportation("Transportation"), Travel("Travel"), Finance("Finance"), Games("Games"), Productivity("Produktivitas"),
}

private val shoppingPackages = setOf(
    "com.shopee.id", "com.indogrosir.sd1.myindogrosirGetx",
    "com.indomaret.klikindomaret", "mypoin.indomaret.android", "com.alfamart.alfagift",
    "com.astro.shop", "id.co.superindo.mysuperindo", "com.uniqlo.id.catalogue", "id.tix.android",
    "com.tokopedia.tkpd",
)
private val communicationPackages = setOf(
    "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "org.telegram.messenger.web",
    "com.discord", "com.mihoyo.hoyolab", "com.instagram.android", "com.instagram.lite",
)
private val mediaPackages = setOf(
    "com.netflix.mediaclient", "com.vidio.android", "org.videolan.vlc",
    "co.benx.weverse", "com.oceanwing.soundcore", "com.spotify.music",
)
private val foodPackages = setOf("com.phonegap.dominos", "com.pizzahut.phd", "coffee.fore2.fore")
private val transportationPackages = setOf(
    "com.gojek.app", "com.grabtaxi.passenger", "com.simadamri.damriapps",
    "com.kai.kaiticketing", "com.mrt.jakarta",
)

internal fun drawerGroup(packageName: String, category: Int): DrawerGroup? {
    val segments = packageName.split('.')
    return when {
        packageName in foodPackages -> DrawerGroup.Food
        packageName in transportationPackages -> DrawerGroup.Transportation
        packageName == "com.airbnb.android" -> DrawerGroup.Travel
        packageName in shoppingPackages -> DrawerGroup.Shopping
        packageName in communicationPackages -> DrawerGroup.Communication
        packageName in mediaPackages -> DrawerGroup.Media
        packageName.startsWith("com.google.") || packageName == "com.android.chrome" -> DrawerGroup.Google
        packageName.startsWith("com.xiaomi.") || packageName.startsWith("com.miui.") ||
            packageName.startsWith("com.mi.") -> DrawerGroup.Xiaomi
        segments.any { it in setOf("camera", "photo", "photos", "photography", "snapseed", "lightroom") } ||
            category == ApplicationInfo.CATEGORY_IMAGE -> DrawerGroup.Photography
        segments.any { it in setOf("food", "grabfood", "gofood", "pizza", "mcdonalds", "kfc", "foody", "restaurant") } -> DrawerGroup.Food
        segments.any { it in setOf("bluebird", "jaklingko", "transjakarta", "ferizy", "damri", "indrive") } -> DrawerGroup.Transportation
        segments.any { it in setOf("travel", "traveloka", "tiket", "booking", "agoda", "airasia", "citilink") } -> DrawerGroup.Travel
        matchesDrawerCategory(DrawerFilter.Finance, packageName, category) -> DrawerGroup.Finance
        category == ApplicationInfo.CATEGORY_SOCIAL -> DrawerGroup.Communication
        category == ApplicationInfo.CATEGORY_AUDIO || category == ApplicationInfo.CATEGORY_VIDEO -> DrawerGroup.Media
        category == ApplicationInfo.CATEGORY_GAME -> DrawerGroup.Games
        category == ApplicationInfo.CATEGORY_PRODUCTIVITY -> DrawerGroup.Productivity
        else -> null
    }
}
