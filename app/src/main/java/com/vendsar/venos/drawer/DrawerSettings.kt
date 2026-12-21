package com.vendsar.venos.drawer

import android.content.SharedPreferences
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** The app drawer choices the user made, as saved. */
internal data class DrawerPreferences(
    val folders: DrawerFolders,
    val groupAllApps: Boolean,
    val opacity: Float,
    val shortUpCloses: Boolean,
)

internal interface DrawerSettingsStorage {
    fun saveFolders(folders: DrawerFolders)
    fun saveGroupAllApps(grouped: Boolean)
    fun saveOpacity(opacity: Float)
    fun saveShortUpCloses(enabled: Boolean)
}

/** The app drawer's folders, grouping, transparency and close gesture, shared by the drawer and Studio. */
@Stable
internal class DrawerSettings(private val storage: DrawerSettingsStorage, initial: DrawerPreferences) {
    var folders by mutableStateOf(initial.folders)
        private set
    var groupAllApps by mutableStateOf(initial.groupAllApps)
        private set
    var opacity by mutableFloatStateOf(initial.opacity.coerceIn(MinOpacity, MaxOpacity))
        private set
    /** Whether a short upward swipe on the drawer closes it. */
    var shortUpCloses by mutableStateOf(initial.shortUpCloses)
        private set

    fun updateFolders(folders: DrawerFolders) {
        this.folders = folders
        storage.saveFolders(folders)
    }

    fun changeGroupAllApps(grouped: Boolean) {
        groupAllApps = grouped
        storage.saveGroupAllApps(grouped)
    }

    /** Shows [value] while a slider moves. [saveOpacity] stores it when the slider is released. */
    fun previewOpacity(value: Float) {
        opacity = value.coerceIn(MinOpacity, MaxOpacity)
    }

    fun saveOpacity() = storage.saveOpacity(opacity)

    fun changeShortUpCloses(enabled: Boolean) {
        shortUpCloses = enabled
        storage.saveShortUpCloses(enabled)
    }

    companion object {
        const val MinOpacity = .35f
        const val MaxOpacity = .95f
        const val DefaultOpacity = .65f
    }
}

/** Reads and writes the keys [com.vendsar.venos.LauncherBackup] backs up. */
internal class PreferencesDrawerSettingsStorage(private val preferences: SharedPreferences) : DrawerSettingsStorage {
    fun load() = DrawerPreferences(
        folders = DrawerFolders.read(preferences.getString("drawer_folders", null)),
        groupAllApps = preferences.getBoolean("drawer_group_all", false),
        opacity = preferences.getFloat("drawer_opacity", DrawerSettings.DefaultOpacity),
        shortUpCloses = preferences.getBoolean("drawer_short_up", false),
    )

    override fun saveFolders(folders: DrawerFolders) = preferences.edit { putString("drawer_folders", folders.encode()) }
    override fun saveGroupAllApps(grouped: Boolean) = preferences.edit { putBoolean("drawer_group_all", grouped) }
    override fun saveOpacity(opacity: Float) = preferences.edit { putFloat("drawer_opacity", opacity) }
    override fun saveShortUpCloses(enabled: Boolean) = preferences.edit { putBoolean("drawer_short_up", enabled) }
}
