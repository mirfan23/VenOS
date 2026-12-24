package com.vendsar.venos.search

import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

internal interface AppLaunchStorage {
    fun load(): Map<String, FloatArray>
    fun save(launches: Map<String, FloatArray>)
}

/** Kept in its own file, which the launcher backup and Android backup both leave out. */
internal class PreferencesAppLaunchStorage(private val preferences: SharedPreferences) : AppLaunchStorage {
    override fun load(): Map<String, FloatArray> = runCatching {
        val json = JSONObject(preferences.getString(Key, "{}") ?: "{}")
        json.keys().asSequence().mapNotNull { key ->
            val array = json.getJSONArray(key)
            if (array.length() != HoursPerDay) null
            else key to FloatArray(HoursPerDay) { array.getDouble(it).toFloat() }
        }.toMap()
    }.getOrDefault(emptyMap())

    override fun save(launches: Map<String, FloatArray>) {
        val json = JSONObject()
        launches.forEach { (key, hours) ->
            json.put(key, JSONArray().apply { hours.forEach { put(Math.round(it * 1000) / 1000.0) } })
        }
        preferences.edit { putString(Key, json.toString()) }
    }

    private companion object {
        const val Key = "launches"
    }
}

private const val HoursPerDay = 24

/**
 * When each app was opened from VenOS, by hour of the day, so the search can suggest the apps usually opened
 * around now. Only VenOS's own launches count. Older launches fade a little with every new one, so habits that
 * change are followed, and only the [MaxApps] most used apps are kept.
 */
internal class AppLaunchHistory(private val storage: AppLaunchStorage) {
    private val launches: MutableMap<String, FloatArray> = storage.load().toMutableMap()

    fun record(key: String, hour: Int) {
        if (hour !in 0 until HoursPerDay) return
        launches.values.forEach { hours -> hours.indices.forEach { hours[it] *= Fade } }
        launches.getOrPut(key) { FloatArray(HoursPerDay) }[hour] += 1f
        if (launches.size > MaxApps) {
            launches.entries.sortedBy { it.value.sum() }.take(launches.size - MaxApps).forEach { launches.remove(it.key) }
        }
        storage.save(launches)
    }

    /** Up to [count] of [available] app keys, most likely at [hour] first. Apps never opened from VenOS are left out. */
    fun suggestions(hour: Int, available: Set<String>, count: Int): List<String> = launches
        .filterKeys { it in available }
        .map { (key, hours) -> key to score(hours, hour) }
        .filter { it.second >= MinScore }
        .sortedByDescending { it.second }
        .take(count)
        .map { it.first }

    fun forget(key: String) {
        if (launches.remove(key) != null) storage.save(launches)
    }

    private fun score(hours: FloatArray, hour: Int): Float {
        val before = hours[(hour + HoursPerDay - 1) % HoursPerDay]
        val after = hours[(hour + 1) % HoursPerDay]
        return hours[hour] + (before + after) * .5f + hours.sum() * .05f
    }

    companion object {
        const val MaxApps = 120
        private const val Fade = .995f
        private const val MinScore = .1f
    }
}
