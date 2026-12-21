package com.vendsar.venos.weather

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.vendsar.venos.appearance.WeatherEffect
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Where places and forecasts come from. [ContextWeatherSource] uses device location and the network. */
internal interface WeatherSource {
    /** The device's place, or null while location is not available. [previous] lets a nearby place be reused. */
    suspend fun devicePlace(previous: WeatherPlace?): WeatherPlace?
    /** The current forecast for [place]. Throws when it cannot be read. */
    suspend fun forecast(place: WeatherPlace): CurrentWeather
}

/** The weather choices the user made, as saved. */
internal data class WeatherSettings(
    val place: WeatherPlace?,
    val automatic: Boolean,
    val atmospherePreview: WeatherEffect?,
)

internal interface WeatherStorage {
    fun snapshot(): WeatherSnapshot?
    fun saveSnapshot(snapshot: WeatherSnapshot)
    fun savePlace(place: WeatherPlace?)
    fun saveAutomatic(enabled: Boolean)
    fun saveAtmospherePreview(effect: WeatherEffect?)
}

internal interface WeatherClock {
    /** Time since boot, for refresh intervals. */
    fun elapsed(): Long
    /** Wall-clock time, for forecast slots and the "updated at" label. */
    fun now(): Long
}

internal object SystemWeatherClock : WeatherClock {
    override fun elapsed() = SystemClock.elapsedRealtime()
    override fun now() = System.currentTimeMillis()
}

/**
 * The weather shown on Home and in Smart Space, and the place it is for. [run] keeps it current while the
 * launcher is visible: it uses the device location when automatic weather is on and allowed, otherwise the
 * chosen city, refreshes every 15 minutes or when the BMKG forecast slot ends, and retries every minute while
 * the place or the forecast is unavailable. The last forecast is saved so the launcher can show it at once.
 */
@Stable
internal class WeatherController(
    private val source: WeatherSource,
    private val storage: WeatherStorage,
    initial: WeatherSettings,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val clock: WeatherClock = SystemWeatherClock,
    private val pause: suspend (Long) -> Unit = { delay(it) },
) {
    /** Whether the user wants the device location. It is used only while [locationAllowed]. */
    var automatic by mutableStateOf(initial.automatic)
        private set
    var locationAllowed by mutableStateOf(false)
    /** The city the user chose, used when automatic weather is off or the location is unavailable. */
    var place by mutableStateOf(initial.place)
        private set
    /** The place the shown weather is for. */
    var effectivePlace by mutableStateOf<WeatherPlace?>(null)
        private set
    var current by mutableStateOf<CurrentWeather?>(null)
        private set
    var updatedAt by mutableStateOf<Long?>(null)
        private set
    var refreshing by mutableStateOf(false)
        private set
    var unavailable by mutableStateOf(false)
        private set
    /** Changes whenever a refresh is requested, so callers can restart [run]. */
    var refreshRequests by mutableIntStateOf(0)
        private set
    /** An effect chosen in Studio to preview the Home sky, shown instead of the real weather. */
    var atmospherePreview by mutableStateOf(initial.atmospherePreview)
        private set

    private var lastFetch: Long? = null
    private var lastPlace: WeatherPlace? = null

    /** Fetches again on the next run, ignoring the refresh interval. */
    fun refresh() {
        lastFetch = null
        refreshRequests++
    }

    /** Turns on device-location weather once location permission is granted. */
    fun enableAutomatic() {
        locationAllowed = true
        automatic = true
        storage.saveAutomatic(true)
        refresh()
        selectAtmospherePreview(null)
    }

    fun disableAutomatic() {
        automatic = false
        storage.saveAutomatic(false)
    }

    /** Chooses a city, or clears it with null. This also turns off device-location weather. */
    fun selectPlace(place: WeatherPlace?) {
        disableAutomatic()
        if (this.place == place) return
        current = null
        unavailable = false
        lastFetch = null
        this.place = place
        storage.savePlace(place)
        if (atmospherePreview != null) selectAtmospherePreview(null)
    }

    fun selectAtmospherePreview(effect: WeatherEffect?) {
        atmospherePreview = effect
        storage.saveAtmospherePreview(effect)
    }

    /**
     * Keeps the weather current until cancelled. Returns at once when there is no place and automatic weather
     * is off. Restart it when [automatic], [locationAllowed], [place] or [refreshRequests] change.
     */
    suspend fun run() {
        var snapshot = storage.snapshot()
        while (true) {
            val allowAutomatic = automatic && locationAllowed
            val cachedPlace = snapshot?.place?.takeIf { allowAutomatic && it.automatic }
            val fallback = cachedPlace ?: place
            if (fallback != null && effectivePlace == null) {
                effectivePlace = fallback
                show(snapshot, fallback)
            }
            val automaticPlace = if (allowAutomatic) source.devicePlace(cachedPlace) else null
            val target = automaticPlace ?: fallback
            effectivePlace = target
            if (target == null) {
                current = null
                updatedAt = null
                unavailable = allowAutomatic
                if (!allowAutomatic) break
                pause(RetryMillis)
                continue
            }
            if (lastPlace != target) {
                lastPlace = target
                lastFetch = null
                show(snapshot, target)
            }
            val elapsed = lastFetch?.let { clock.elapsed() - it } ?: RefreshMillis
            val slotExpired = current?.bmkgForecast?.let { it.expiresAt.toEpochMilli() <= clock.now() } == true
            if (elapsed >= RefreshMillis || slotExpired) {
                refreshing = true
                val result = try {
                    withContext(io) { runCatching { source.forecast(target) } }
                } finally {
                    refreshing = false
                }
                unavailable = result.isFailure
                result.getOrNull()?.let { fresh ->
                    val resolvedPlace = fresh.bmkgCode?.let { target.copy(countryCode = "ID", bmkgCode = it) } ?: target
                    val updated = WeatherSnapshot(resolvedPlace, fresh, clock.now())
                    storage.saveSnapshot(updated)
                    snapshot = updated
                    current = fresh
                    updatedAt = updated.updatedAt
                    lastFetch = clock.elapsed()
                }
            }
            val retry = unavailable || (allowAutomatic && automaticPlace == null)
            val untilExpiry = current?.bmkgForecast?.expiresAt?.toEpochMilli()?.minus(clock.now())
            val untilRefresh = lastFetch?.let { RefreshMillis - (clock.elapsed() - it) } ?: RefreshMillis
            pause(if (retry) RetryMillis else minOf(untilRefresh, untilExpiry ?: RefreshMillis).coerceAtLeast(1_000))
        }
    }

    private fun show(snapshot: WeatherSnapshot?, place: WeatherPlace) {
        val saved = snapshot?.takeIf { it.matches(place) }
        current = saved?.current
        updatedAt = saved?.updatedAt
    }

    companion object {
        const val RefreshMillis = 15 * 60 * 1000L
        const val RetryMillis = 60_000L
    }
}

internal class ContextWeatherSource(private val context: Context) : WeatherSource {
    override suspend fun devicePlace(previous: WeatherPlace?) = context.deviceWeatherPlace(previous)

    override suspend fun forecast(place: WeatherPlace): CurrentWeather = try {
        context.forecastWeather(place)
    } catch (error: Exception) {
        Log.d("VenOSWeather", "Prakiraan gagal: " + error.javaClass.simpleName)
        throw error
    }
}

/** Reads and writes the keys [com.vendsar.venos.LauncherBackup] backs up. */
internal class PreferencesWeatherStorage(private val preferences: SharedPreferences) : WeatherStorage {
    fun load(): WeatherSettings {
        val place = WeatherPlace.decode(preferences.getString("weather_place", null))
        val savedEffect = preferences.getString("atmosphere_preview_effect", null)
        return WeatherSettings(
            place = place,
            automatic = preferences.getBoolean("weather_auto_location", place == null),
            atmospherePreview = PreviewWeatherEffects.firstOrNull { it.name == savedEffect }
                ?: WeatherEffect.Rain.takeIf { savedEffect == null && preferences.getBoolean("atmosphere_preview", false) },
        )
    }

    override fun snapshot() = preferences.readWeatherSnapshot()
    override fun saveSnapshot(snapshot: WeatherSnapshot) = preferences.saveWeatherSnapshot(snapshot)
    override fun savePlace(place: WeatherPlace?) = preferences.edit { putString("weather_place", place?.encode()) }
    override fun saveAutomatic(enabled: Boolean) = preferences.edit { putBoolean("weather_auto_location", enabled) }
    override fun saveAtmospherePreview(effect: WeatherEffect?) = preferences.edit {
        putString("atmosphere_preview_effect", effect?.name)
        remove("atmosphere_preview")
    }
}
