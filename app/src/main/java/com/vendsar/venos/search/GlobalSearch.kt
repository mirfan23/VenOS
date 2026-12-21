package com.vendsar.venos.search

import android.content.SharedPreferences
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.vendsar.venos.R
import java.text.Normalizer
import java.util.Locale
import org.json.JSONArray

/** Lowercase text without accents, so "Kalender" and "kalendér" compare equal. */
internal fun searchKey(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(Diacritics, "").lowercase(Locale.ROOT).trim()

private val Diacritics = Regex("\\p{Mn}+")
private val WordBreaks = charArrayOf(' ', '-', '_', '.', '&', '(', ')', '/')

/**
 * How closely [label] or one of its [keywords] matches [query]. Lower is closer: the whole label, its start,
 * the start of one of its words, anywhere in it, then a keyword. Null when nothing matches.
 */
internal fun matchRank(query: String, label: String, keywords: List<String> = emptyList()): Int? {
    val wanted = searchKey(query)
    if (wanted.isEmpty()) return null
    val name = searchKey(label)
    return when {
        name == wanted -> 0
        name.startsWith(wanted) -> 1
        name.split(*WordBreaks).any { it.startsWith(wanted) } -> 2
        name.contains(wanted) -> 3
        keywords.any { searchKey(it).startsWith(wanted) } -> 4
        keywords.any { searchKey(it).contains(wanted) } -> 5
        else -> null
    }
}

/** The items matching [query], closest first, then shorter labels, then alphabetical. */
internal fun <T> rankMatches(
    query: String,
    items: List<T>,
    label: (T) -> String,
    keywords: (T) -> List<String> = { emptyList() },
): List<T> = items.mapNotNull { item -> matchRank(query, label(item), keywords(item))?.let { it to item } }
    .sortedWith(compareBy({ it.first }, { label(it.second).length }, { searchKey(label(it.second)) }))
    .map { it.second }

private val CommonPackageWords = setOf("android", "google", "apps", "mobile", "client", "launcher")

/** Package name words long enough to search by, such as "whatsapp" in "com.whatsapp". */
internal fun packageKeywords(packageName: String): List<String> =
    packageName.split('.').filter { it.length > 3 && it !in CommonPackageWords }

/** A system settings page the search can open. Labels are shown in the app language; keywords cover both. */
internal data class SettingsShortcut(val action: String, @param:StringRes val label: Int, val keywords: List<String>)

internal val SettingsShortcuts = listOf(
    SettingsShortcut(Settings.ACTION_WIFI_SETTINGS, R.string.search_setting_wifi, listOf("wifi", "wlan", "internet", "jaringan", "network")),
    SettingsShortcut(Settings.ACTION_BLUETOOTH_SETTINGS, R.string.search_setting_bluetooth, listOf("bluetooth", "earbuds", "headset", "perangkat")),
    SettingsShortcut(Settings.ACTION_WIRELESS_SETTINGS, R.string.search_setting_connections, listOf("hotspot", "tethering", "seluler", "mobile", "data", "sim", "koneksi", "connection")),
    SettingsShortcut(Settings.ACTION_AIRPLANE_MODE_SETTINGS, R.string.search_setting_airplane, listOf("airplane", "pesawat", "flight")),
    SettingsShortcut(Settings.ACTION_NFC_SETTINGS, R.string.search_setting_nfc, listOf("nfc", "tap", "pembayaran", "payment")),
    SettingsShortcut(Settings.ACTION_DISPLAY_SETTINGS, R.string.search_setting_display, listOf("display", "tampilan", "layar", "screen", "kecerahan", "brightness", "dark", "gelap", "font")),
    SettingsShortcut(Settings.ACTION_SOUND_SETTINGS, R.string.search_setting_sound, listOf("sound", "suara", "volume", "nada", "ringtone", "getar", "vibration")),
    SettingsShortcut(Intent_ACTION_POWER_USAGE_SUMMARY, R.string.search_setting_battery, listOf("battery", "baterai", "daya", "power", "charging", "mengisi")),
    SettingsShortcut(Settings.ACTION_INTERNAL_STORAGE_SETTINGS, R.string.search_setting_storage, listOf("storage", "penyimpanan", "memori", "memory", "ruang", "space")),
    SettingsShortcut(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS, R.string.search_setting_apps, listOf("apps", "aplikasi", "application", "uninstall", "copot")),
    SettingsShortcut(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, R.string.search_setting_default_apps, listOf("default", "bawaan", "launcher", "browser")),
    SettingsShortcut(Settings_ACTION_NOTIFICATION_SETTINGS, R.string.search_setting_notifications, listOf("notification", "notifikasi", "pemberitahuan")),
    SettingsShortcut(Settings.ACTION_LOCATION_SOURCE_SETTINGS, R.string.search_setting_location, listOf("location", "lokasi", "gps")),
    SettingsShortcut(Settings.ACTION_SECURITY_SETTINGS, R.string.search_setting_security, listOf("security", "keamanan", "password", "sandi", "fingerprint", "sidik", "lock", "kunci")),
    SettingsShortcut(Settings.ACTION_PRIVACY_SETTINGS, R.string.search_setting_privacy, listOf("privacy", "privasi", "permission", "izin")),
    SettingsShortcut(Settings.ACTION_ACCESSIBILITY_SETTINGS, R.string.search_setting_accessibility, listOf("accessibility", "aksesibilitas")),
    SettingsShortcut(Settings.ACTION_DATE_SETTINGS, R.string.search_setting_date, listOf("date", "time", "tanggal", "waktu", "jam", "clock")),
    SettingsShortcut(Settings.ACTION_LOCALE_SETTINGS, R.string.search_setting_language, listOf("language", "bahasa", "keyboard", "papan ketik")),
    SettingsShortcut(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, R.string.search_setting_developer, listOf("developer", "pengembang", "usb debugging", "adb")),
    SettingsShortcut(Settings.ACTION_DEVICE_INFO_SETTINGS, R.string.search_setting_about, listOf("about", "tentang", "ponsel", "phone", "version", "versi", "hyperos")),
    SettingsShortcut(Settings.ACTION_SETTINGS, R.string.search_setting_all, listOf("settings", "pengaturan", "setelan")),
)

/** Not public in the SDK, but resolved by Android and HyperOS settings. */
private const val Intent_ACTION_POWER_USAGE_SUMMARY = "android.intent.action.POWER_USAGE_SUMMARY"
private const val Settings_ACTION_NOTIFICATION_SETTINGS = "android.settings.NOTIFICATION_SETTINGS"

/** A MediaStore LIKE pattern for [query], with its own wildcard characters escaped by a backslash. */
internal fun likePattern(query: String): String =
    "%" + query.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"

/** What an Enter press opens: the first app, then the first settings page, then the first file, else the web. */
internal enum class TopResult { App, Setting, File, Web }

internal fun topResult(apps: Int, settings: Int, files: Int): TopResult = when {
    apps > 0 -> TopResult.App
    settings > 0 -> TopResult.Setting
    files > 0 -> TopResult.File
    else -> TopResult.Web
}

internal interface GlobalSearchStorage {
    fun loadHistory(): List<String>
    fun saveHistory(entries: List<String>)
    fun loadFlag(key: String): Boolean
    fun saveFlag(key: String, value: Boolean)
}

internal class PreferencesGlobalSearchStorage(private val preferences: SharedPreferences) : GlobalSearchStorage {
    override fun loadHistory(): List<String> = runCatching {
        val array = JSONArray(preferences.getString(HistoryKey, "[]"))
        List(array.length()) { array.getString(it) }
    }.getOrDefault(emptyList())

    override fun saveHistory(entries: List<String>) {
        preferences.edit { putString(HistoryKey, JSONArray(entries).toString()) }
    }

    override fun loadFlag(key: String) = preferences.getBoolean(key, false)

    override fun saveFlag(key: String, value: Boolean) {
        preferences.edit { putBoolean(key, value) }
    }

    private companion object {
        const val HistoryKey = "history"
    }
}

/**
 * What the global search remembers: recent searches, newest first, and whether the file permission card was
 * hidden or already asked. All of it stays on the phone and is left out of the launcher backup.
 */
@Stable
internal class GlobalSearchMemory(private val storage: GlobalSearchStorage) {
    var history by mutableStateOf(storage.loadHistory().take(MaxEntries))
        private set
    var filesPromptHidden by mutableStateOf(storage.loadFlag(FilesPromptHidden))
        private set
    var filesRequested by mutableStateOf(storage.loadFlag(FilesRequested))
        private set

    fun record(query: String) {
        val text = query.trim().take(MaxLength)
        if (text.isEmpty()) return
        history = (listOf(text) + history.filterNot { it.equals(text, ignoreCase = true) }).take(MaxEntries)
        storage.saveHistory(history)
    }

    fun clearHistory() {
        history = emptyList()
        storage.saveHistory(history)
    }

    fun hideFilesPrompt() {
        filesPromptHidden = true
        storage.saveFlag(FilesPromptHidden, true)
    }

    fun markFilesRequested() {
        filesRequested = true
        storage.saveFlag(FilesRequested, true)
    }

    companion object {
        const val MaxEntries = 10
        const val MaxLength = 80
        private const val FilesPromptHidden = "files_prompt_hidden"
        private const val FilesRequested = "files_requested"
    }
}
