package com.vendsar.venos.studio

import android.content.SharedPreferences
import com.vendsar.venos.home.HomeBlock
import com.vendsar.venos.home.MaxHomePages
import com.vendsar.venos.home.MaxHomeSlots
import com.vendsar.venos.home.MaxHomeRows
import com.vendsar.venos.home.MinHomeRows
import com.vendsar.venos.home.parseHomeWidgets
import com.vendsar.venos.home.SwipeDirection
import com.vendsar.venos.home.parseHomeFolders
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream

internal object LauncherBackup {
    private const val Format = "venos-configuration"
    private const val Version = 1
    private const val MaxBytes = 2 * 1024 * 1024

    // Only portable launcher configuration is included. Widget bindings, permissions and session state belong to the device:
    // an Android widget in home_widgets that is not bound here is dropped from Home when VenOS starts.
    // home_summary and home_quick_controls are kept so older files still import; a layout without home_widgets
    // moves those widgets into the grid as it loads.
    private val keys = mapOf(
        "home_pages" to "", "home_folders" to "", "home_widgets" to "", "primary_home_page" to "",
        "favorites" to "", "home_grid_columns" to 4, "home_grid_rows" to 7, "auto_hide_dock" to false,
        "home_summary" to true, "home_quick_controls" to true, "home_compact_clock" to false, "home_search_pill" to true,
        "drawer_folders" to "", "drawer_group_all" to false, "drawer_short_up" to false,
        "drawer_opacity" to .65f, "smart_opacity" to .65f, "smart_order" to "",
        "adaptive_mode" to "", "glass_style" to "", "adaptive_custom" to 0, "fullscreen_home" to true,
        "entertainment_apps" to "", "entertainment_stats_extra_apps" to emptySet<String>(),
        "weather_place" to "", "weather_auto_location" to false,
    ) + SwipeDirection.entries.associate { "swipe_${it.name}" to "" }

    fun encode(values: Map<String, *>): String {
        val settings = JSONObject()
        for ((key, value) in values) {
            if (key in keys && value != null) {
                settings.put(key, if (value is Set<*>) JSONArray(value.toList()) else value)
            }
        }
        validate(settings)
        return JSONObject().put("format", Format).put("version", Version).put("settings", settings).toString(2)
    }

    fun read(input: InputStream): Map<String, Any> {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(bytes.size() + count <= MaxBytes)
            bytes.write(buffer, 0, count)
        }
        val root = JSONObject(bytes.toString(Charsets.UTF_8.name()))
        require(root.getString("format") == Format && root.getInt("version") == Version)
        return validate(root.getJSONObject("settings"))
    }

    private fun validate(settings: JSONObject): Map<String, Any> {
        val values = buildMap {
            for (key in settings.keys()) {
                val value = settings.get(key)
                val typed: Any = when (LauncherBackup.keys[key]) {
                    is String -> value as? String ?: error("Invalid $key")
                    is Boolean -> value as? Boolean ?: error("Invalid $key")
                    is Int -> (value as? Number)?.let { number ->
                        number.toInt().takeIf { it.toDouble() == number.toDouble() }
                    } ?: error("Invalid $key")
                    is Float -> (value as? Number)?.toFloat()?.takeIf { it.isFinite() && it in 0.35f..0.95f }
                        ?: error("Invalid $key")
                    is Set<*> -> (value as? JSONArray)?.let { array ->
                        (0 until array.length()).map { array.get(it) as? String ?: error("Invalid $key") }.toSet()
                    } ?: error("Invalid $key")
                    else -> error("Unknown setting $key")
                }
                put(key, typed)
            }
        }
        val pages = JSONArray(values.getValue("home_pages") as String)
        require(pages.length() in 1..MaxHomePages)
        val pageIds = (0 until pages.length()).map { index ->
            val page = pages.getJSONObject(index)
            val slots = page.getJSONArray("slots")
            val blocks = page.getJSONArray("blocks")
            require(slots.length() <= MaxHomeSlots && (0 until slots.length()).all { slots.get(it) is String })
            require((0 until blocks.length()).all { block -> HomeBlock.entries.any { it.name == blocks.get(block) } })
            page.getString("id").also { require(it.isNotBlank()) }
        }
        require(pageIds.distinct().size == pageIds.size && pageIds.any { it == values["primary_home_page"] })
        val folders = values.getValue("home_folders") as String
        require(JSONObject(folders).length() == parseHomeFolders(folders).size)
        values["drawer_folders"]?.let { JSONObject(it as String) }
        values["home_grid_columns"]?.let { require((it as Int) in 3..5) }
        values["home_grid_rows"]?.let { require((it as Int) in MinHomeRows..MaxHomeRows) }
        values["home_widgets"]?.let { widgets ->
            require(JSONObject(widgets as String).length() == parseHomeWidgets(widgets).size)
        }
        return values
    }

    fun restore(preferences: SharedPreferences, values: Map<String, Any>): Boolean {
        val previous = preferences.all.filterKeys { it in keys }
        if (write(preferences, values)) return true
        write(preferences, previous)
        return false
    }

    private fun write(preferences: SharedPreferences, values: Map<String, *>): Boolean {
        val editor = preferences.edit()
        keys.keys.forEach(editor::remove)
        // Legacy layouts have been normalized into home_pages in the exported configuration.
        for ((key, value) in values) {
            if (key !in keys) continue
            when (value) {
                is String -> editor.putString(key, value)
                is Boolean -> editor.putBoolean(key, value)
                is Int -> editor.putInt(key, value)
                is Float -> editor.putFloat(key, value)
                is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
            }
        }
        return editor.commit()
    }
}
