package com.vendsar.venos.weather

import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId

internal data class WeatherSnapshot(
    val place: WeatherPlace,
    val current: CurrentWeather,
    val updatedAt: Long,
) {
    fun matches(requested: WeatherPlace): Boolean = place == requested ||
        (requested.bmkgCode == null && place.bmkgCode != null &&
            place.copy(bmkgCode = null, countryCode = requested.countryCode) == requested)
}

internal fun SharedPreferences.readWeatherSnapshot(): WeatherSnapshot? =
    getString("weather_snapshot", null)?.let { raw ->
        runCatching {
            val data = JSONObject(raw)
            val place = WeatherPlace.decode(data.getString("place")) ?: return null
            val forecast = data.optJSONObject("bmkgForecast")?.let { metadata ->
                runCatching {
                    BmkgForecast(Instant.parse(metadata.getString("slot")),
                        metadata.optString("issuedAt").takeIf(String::isNotBlank)?.let(Instant::parse),
                        ZoneId.of(metadata.getString("zone")), metadata.getString("location"))
                }.getOrNull()
            }
            WeatherSnapshot(place, CurrentWeather(data.getDouble("temperature"), data.getInt("code"),
                data.getBoolean("daylight"), data.optString("source", "Open-Meteo"),
                data.optString("description").takeIf(String::isNotBlank),
                data.optString("descriptionEn").takeIf(String::isNotBlank), bmkgForecast = forecast),
                data.getLong("updatedAt"))
        }.getOrNull()
    }

internal fun SharedPreferences.saveWeatherSnapshot(snapshot: WeatherSnapshot) {
    edit {
        putString("weather_snapshot", JSONObject()
            .put("place", snapshot.place.encode())
            .put("temperature", snapshot.current.temperature)
            .put("code", snapshot.current.code)
            .put("daylight", snapshot.current.daylight)
            .put("source", snapshot.current.source)
            .put("description", snapshot.current.reportedDescription)
            .put("descriptionEn", snapshot.current.reportedDescriptionEn)
            .put("bmkgForecast", snapshot.current.bmkgForecast?.let {
                JSONObject().put("slot", it.slot.toString()).put("issuedAt", it.issuedAt?.toString())
                    .put("zone", it.zone.id).put("location", it.location)
            })
            .put("updatedAt", snapshot.updatedAt)
            .toString())
    }
}
