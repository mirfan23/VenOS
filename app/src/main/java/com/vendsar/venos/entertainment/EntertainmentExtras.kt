package com.vendsar.venos.entertainment

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import android.service.quicksettings.TileService
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.edit
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.vendsar.venos.EntertainmentTileService
import com.vendsar.venos.R

internal enum class EntertainmentProfile(val label: Int, val description: Int) {
    Original(R.string.ent_profile_original, R.string.ent_profile_original_hint),
    FollowVenOS(R.string.ent_profile_follow_venos, R.string.ent_profile_follow_venos_hint),
    Night(R.string.ent_profile_night, R.string.ent_profile_night_hint),
    Relaxed(R.string.ent_profile_relaxed, R.string.ent_profile_relaxed_hint),
    Custom(R.string.ent_profile_custom, R.string.ent_profile_custom_hint),
}

internal val DefaultEntertainmentCustomColor = Color(0xFF4ACBEE)

internal class EntertainmentExtras(private val activity: Activity) {
    private val preferences = activity.entertainmentPreferences()

    var profile by mutableStateOf(
        EntertainmentProfile.entries.firstOrNull { it.name == preferences.getString("profile", null) }
            ?: EntertainmentProfile.Original,
    )
        private set

    var customColor by mutableStateOf(
        Color(preferences.getInt("profile_custom_color", DefaultEntertainmentCustomColor.toArgb())),
    )
        private set

    val active: Boolean get() = preferences.getBoolean("active", false)

    fun selectProfile(value: EntertainmentProfile) {
        profile = value
        preferences.edit { putString("profile", value.name) }
    }

    fun selectCustomColor(color: Color) {
        customColor = color
        profile = EntertainmentProfile.Custom
        preferences.edit {
            putInt("profile_custom_color", color.toArgb())
            putString("profile", EntertainmentProfile.Custom.name)
        }
    }

    fun isTileToggle(intent: Intent): Boolean =
        intent.action == ToggleEntertainmentAction &&
            preferences.getString("tile_token", null)?.let { it == intent.getStringExtra("tile_token") } == true

    fun setActive(active: Boolean) {
        if (active != this.active) {
            preferences.edit { putBoolean("active", active) }
            TileService.requestListeningState(activity, ComponentName(activity, EntertainmentTileService::class.java))
        }
    }

    // Older builds could leave a device override active when upgraded inside Entertainment.
    fun restoreLegacyDeviceSettings() {
        val resolver = activity.contentResolver
        if (preferences.contains("applied_volume")) {
            runCatching {
                activity.getSystemService(AudioManager::class.java)?.let { manager ->
                    if (manager.getStreamVolume(AudioManager.STREAM_MUSIC) == preferences.getInt("applied_volume", -1)) {
                        manager.setStreamVolume(AudioManager.STREAM_MUSIC, preferences.getInt("old_volume", 0), 0)
                    }
                }
            }
            preferences.edit { remove("applied_volume"); remove("applied_volume_profile"); remove("old_volume") }
        }
        if (preferences.contains("applied_brightness") && Settings.System.canWrite(activity)) {
            val restored = runCatching {
                val current = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, -1)
                val mode = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, -1)
                if (current != preferences.getInt("applied_brightness", -2) ||
                    mode != Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL) true
                else Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, preferences.getInt("old_brightness", 128)) &&
                    Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, preferences.getInt("old_brightness_mode", 0))
            }.getOrDefault(false)
            if (restored) preferences.edit {
                remove("applied_brightness")
                remove("applied_brightness_profile")
                remove("old_brightness")
                remove("old_brightness_mode")
            }
        }
        if (preferences.contains("profile_adjust_device")) preferences.edit { remove("profile_adjust_device") }
    }
}

internal const val ToggleEntertainmentAction = "com.vendsar.venos.action.TOGGLE_ENTERTAINMENT"
internal fun Context.entertainmentPreferences() = getSharedPreferences("entertainment_extras", Context.MODE_PRIVATE)
