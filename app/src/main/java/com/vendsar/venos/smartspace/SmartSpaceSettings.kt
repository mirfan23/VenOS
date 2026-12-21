package com.vendsar.venos.smartspace

import android.content.SharedPreferences
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

internal interface SmartSpaceStorage {
    fun saveOpacity(opacity: Float)
    fun saveOrder(order: List<SmartSection>)
}

/** Smart Space transparency and card order, shared by Smart Space and Studio. */
@Stable
internal class SmartSpaceSettings(private val storage: SmartSpaceStorage, opacity: Float, order: List<SmartSection>) {
    var opacity by mutableFloatStateOf(opacity.coerceIn(MinOpacity, MaxOpacity))
        private set
    var order by mutableStateOf(order)
        private set

    /** Shows [value] while a slider moves. [saveOpacity] stores it when the slider is released. */
    fun previewOpacity(value: Float) {
        opacity = value.coerceIn(MinOpacity, MaxOpacity)
    }

    fun saveOpacity() = storage.saveOpacity(opacity)

    fun changeOrder(order: List<SmartSection>) {
        this.order = order
        storage.saveOrder(order)
    }

    companion object {
        const val MinOpacity = .35f
        const val MaxOpacity = .95f
        const val DefaultOpacity = .65f
    }
}

/** Reads and writes the keys [com.vendsar.venos.LauncherBackup] backs up. */
internal class PreferencesSmartSpaceStorage(private val preferences: SharedPreferences) : SmartSpaceStorage {
    fun load() = SmartSpaceSettings(
        this,
        opacity = preferences.getFloat("smart_opacity", SmartSpaceSettings.DefaultOpacity),
        order = readSmartOrder(preferences.getString("smart_order", null)),
    )

    override fun saveOpacity(opacity: Float) = preferences.edit { putFloat("smart_opacity", opacity) }
    override fun saveOrder(order: List<SmartSection>) =
        preferences.edit { putString("smart_order", order.joinToString("|") { it.name }) }
}
