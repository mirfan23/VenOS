package com.vendsar.venos.launcher

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.edit

/** Developer options as VenOS turns them off around apps that refuse to run while they are on. */
internal interface DeveloperMode {
    /**
     * Turns developer options off and keeps USB and wireless debugging as they were. Returns false when it could
     * not. Options that were already off are left alone and count as success.
     */
    fun hide(): Boolean
    /** VenOS turned developer options off and has not turned them back on. */
    fun isHidden(): Boolean
    /** Turns developer options back on. Returns false when it could not. */
    fun restore(): Boolean
    fun hideFailed()
    fun restoreFailed()
}

/**
 * Writes developer options through [Settings.Global], which needs WRITE_SECURE_SETTINGS. The hidden flag is kept in
 * preferences before the setting changes, so developer options come back on Home even after VenOS was killed while
 * the app was open.
 */
internal class SettingsDeveloperMode(
    context: Context,
    private val notifyHideFailed: () -> Unit,
    private val notifyRestoreFailed: () -> Unit,
) : DeveloperMode {
    private val context = context.applicationContext
    private val resolver = this.context.contentResolver
    private val prefs = this.context.getSharedPreferences("developer_mode", Context.MODE_PRIVATE)

    override fun hide(): Boolean {
        if (!canWrite()) return false
        if (global(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED) != 1) return true
        val debugging = DebugSettings.associateWith(::global)
        prefs.edit(commit = true) { putBoolean(HiddenKey, true) }
        return runCatching {
            check(Settings.Global.putInt(resolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0))
            // Some builds turn debugging off together with developer options.
            debugging.forEach { (key, value) ->
                if (value == 1 && global(key) != 1) check(Settings.Global.putInt(resolver, key, 1))
            }
        }.onFailure { Log.w(Tag, "Could not turn developer options off", it) }.isSuccess
    }

    override fun isHidden() = prefs.getBoolean(HiddenKey, false)

    override fun restore(): Boolean {
        if (!canWrite()) return false
        return runCatching {
            check(Settings.Global.putInt(resolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 1))
            prefs.edit(commit = true) { remove(HiddenKey) }
        }.onFailure { Log.w(Tag, "Could not turn developer options on", it) }.isSuccess
    }

    override fun hideFailed() = notifyHideFailed()

    override fun restoreFailed() = notifyRestoreFailed()

    private fun canWrite() =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    private fun global(key: String) = Settings.Global.getInt(resolver, key, 0)

    private companion object {
        const val Tag = "VenOSDevMode"
        const val HiddenKey = "hidden_for_app"
        // adb_wifi_enabled has no public constant.
        val DebugSettings = listOf(Settings.Global.ADB_ENABLED, "adb_wifi_enabled")
    }
}
