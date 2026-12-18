package com.vendsar.venos.navigation

import kotlin.math.roundToInt

internal data class NavigationZone(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
    val direction: Int,
    val triggerDistance: Int,
    val recents: Boolean = false,
)

internal fun navigationZones(
    width: Int,
    height: Int,
    leftInset: Int,
    rightInset: Int,
    bottomInset: Int,
    gestureBar: Boolean,
    homeOnly: Boolean,
    density: Float,
    homeBack: Boolean = false,
): List<NavigationZone> {
    fun px(dp: Int) = (dp * density).roundToInt().coerceAtLeast(1)
    val landscape = width > height
    val usableWidth = width - leftInset - rightInset
    val bottom = height - bottomInset
    val bottomHeight = px(if (landscape) 18 else if (gestureBar) 20 else 16)
    val top = bottom - bottomHeight
    val third = usableWidth / 3
    val sideWidth = px(if (landscape) 24 else 18)
    if (third <= 0 || top <= 0 || sideWidth >= third) return emptyList()
    val sideTrigger = px(if (landscape) 36 else 48)
    val bottomTrigger = px(if (landscape) 40 else 48)

    return buildList {
        if (!homeOnly || homeBack) {
            add(NavigationZone(leftInset, 0, sideWidth, top, 1, sideTrigger))
            add(NavigationZone(width - rightInset - sideWidth, 0, sideWidth, top, -1, sideTrigger))
        }
        add(NavigationZone(leftInset, top, third, bottomHeight, 0, bottomTrigger, recents = true))
        add(NavigationZone(leftInset + third, top, third, bottomHeight, 0, bottomTrigger))
    }
}
