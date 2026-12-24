package com.vendsar.venos.weather

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import com.vendsar.venos.R
import java.net.URL
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject
import com.vendsar.venos.appearance.WeatherEffect

internal data class WeatherPlace(
    val name: String,
    val region: String,
    val latitude: Double,
    val longitude: Double,
    val automatic: Boolean = false,
    val countryCode: String? = null,
    val bmkgCode: String? = null,
) {
    val label get() = listOf(name, region).filter(String::isNotBlank).distinct().joinToString(", ")

    fun encode(): String = JSONObject()
        .put("name", name).put("region", region)
        .put("latitude", latitude).put("longitude", longitude).put("automatic", automatic).put("countryCode", countryCode).put("bmkgCode", bmkgCode).toString()

    companion object {
        fun decode(raw: String?): WeatherPlace? = raw?.let {
            runCatching {
                val data = JSONObject(it)
                WeatherPlace(
                    data.getString("name"), data.getString("region"),
                    data.getDouble("latitude"), data.getDouble("longitude"),
                    data.optBoolean("automatic", data.optString("name") in setOf("Lokasi saat ini", "Current location")),
                    data.optString("countryCode").takeIf(String::isNotBlank),
                    data.optString("bmkgCode").takeIf(String::isNotBlank),
                )
            }.getOrNull()
        }
    }
}

internal const val BmkgSlotSeconds = 3 * 60 * 60L

internal data class BmkgForecast(
    val slot: Instant,
    val issuedAt: Instant?,
    val zone: ZoneId,
    val location: String,
) {
    val expiresAt: Instant get() = slot.plusSeconds(BmkgSlotSeconds)
    fun isUpcoming(now: Instant) = now.isBefore(slot)
    fun isExpired(now: Instant) = !now.isBefore(expiresAt)

    /** [time] in the forecast's own zone, such as "07 Des, 14.00 WIB"; callers pass the app language's [pattern]. */
    fun formatTime(
        time: Instant,
        pattern: String = "dd MMM, HH.mm",
        locale: java.util.Locale = java.util.Locale.forLanguageTag("id-ID"),
    ): String {
        val local = time.atZone(zone)
        val suffix = when (local.offset.totalSeconds) {
            25_200 -> "WIB"
            28_800 -> "WITA"
            32_400 -> "WIT"
            else -> local.offset.id
        }
        return local.format(DateTimeFormatter.ofPattern(pattern, locale)) +
            " " + suffix
    }
}

internal data class CurrentWeather(
    val temperature: Double,
    val code: Int,
    val daylight: Boolean,
    val source: String = "Open-Meteo",
    /** BMKG's own wording, in Indonesian and, when BMKG sends it, English. */
    val reportedDescription: String? = null,
    val reportedDescriptionEn: String? = null,
    val bmkgCode: String? = null,
    val bmkgForecast: BmkgForecast? = null,
) {
    val effect: WeatherEffect get() = when (code) {
        0, 1 -> WeatherEffect.Clear
        2, 3, 45, 48 -> WeatherEffect.Cloudy
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> WeatherEffect.Rain
        95, 96, 99 -> WeatherEffect.Storm
        71, 73, 75, 77, 85, 86 -> WeatherEffect.Snow
        else -> WeatherEffect.None
    }

    /** The condition in VenOS's own words, used when the source gave none in the app language. */
    @get:StringRes
    val descriptionRes: Int get() = when (effect) {
        WeatherEffect.Clear -> if (daylight) R.string.weather_clear else R.string.weather_clear_night
        WeatherEffect.Cloudy -> if (code in 45..48) R.string.weather_fog else R.string.weather_cloudy
        WeatherEffect.Rain -> R.string.weather_rain
        WeatherEffect.Storm -> R.string.weather_storm
        WeatherEffect.Snow -> R.string.weather_snow
        WeatherEffect.None -> R.string.weather_unknown
    }

    /** BMKG's wording in the app language, or null when it has none in that language. */
    fun reportedDescription(english: Boolean): String? = if (english) reportedDescriptionEn else reportedDescription

    fun description(context: Context): String =
        reportedDescription(context.weatherInEnglish()) ?: context.getString(descriptionRes)
}

internal object OpenMeteo {
    fun places(query: String): List<WeatherPlace> {
        val url = Uri.parse("https://geocoding-api.open-meteo.com/v1/search").buildUpon()
            .appendQueryParameter("name", query).appendQueryParameter("count", "7")
            .appendQueryParameter("language", "id").build()
        val results = readWeatherJson(url).optJSONArray("results") ?: return emptyList()
        return (0 until results.length()).map { index ->
            val data = results.getJSONObject(index)
            val region = listOf(data.optString("admin1"), data.optString("country"))
                .filter(String::isNotBlank).distinct().joinToString(", ")
            WeatherPlace(data.getString("name"), region, data.getDouble("latitude"), data.getDouble("longitude"))
        }
    }

    fun current(place: WeatherPlace): CurrentWeather {
        val url = Uri.parse("https://api.open-meteo.com/v1/forecast").buildUpon()
            .appendQueryParameter("latitude", place.latitude.toString())
            .appendQueryParameter("longitude", place.longitude.toString())
            .appendQueryParameter("current", "temperature_2m,weather_code,is_day").build()
        val current = readWeatherJson(url).getJSONObject("current")
        return CurrentWeather(
            current.getDouble("temperature_2m"), current.getInt("weather_code"), current.getInt("is_day") == 1,
        )
    }
}

internal fun readWeatherJson(uri: Uri): JSONObject {
    val connection = URL(uri.toString()).openConnection() as HttpsURLConnection
    try {
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        connection.setRequestProperty("Accept", "application/json")
        return connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
    } finally {
        connection.disconnect()
    }
}

/** Whether the app language is English, which picks BMKG's English wording. */
internal fun Context.weatherInEnglish() = getString(R.string.weather_bmkg_language) == "en"

/** [BmkgForecast.formatTime] in the app language. */
internal fun BmkgForecast.formatTimeIn(time: Instant, context: Context): String =
    formatTime(time, context.getString(R.string.weather_time_pattern), context.resources.configuration.locales[0])
