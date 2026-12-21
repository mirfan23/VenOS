package com.vendsar.venos.weather

import com.vendsar.venos.appearance.WeatherEffect
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherControllerTest {
    private class Stop : RuntimeException()

    private class FakeSource : WeatherSource {
        var device: WeatherPlace? = null
        val devicePrevious = mutableListOf<WeatherPlace?>()
        val forecasts = ArrayDeque<Result<CurrentWeather>>()
        val requested = mutableListOf<WeatherPlace>()
        var onForecast: () -> Unit = {}

        override suspend fun devicePlace(previous: WeatherPlace?): WeatherPlace? {
            devicePrevious += previous
            return device
        }

        override suspend fun forecast(place: WeatherPlace): CurrentWeather {
            requested += place
            onForecast()
            return forecasts.removeFirst().getOrThrow()
        }
    }

    private class FakeStorage(var snapshot: WeatherSnapshot? = null) : WeatherStorage {
        var place: WeatherPlace? = null
        var automatic: Boolean? = null
        var preview: WeatherEffect? = null
        var previewSaves = 0

        override fun snapshot() = snapshot
        override fun saveSnapshot(snapshot: WeatherSnapshot) { this.snapshot = snapshot }
        override fun savePlace(place: WeatherPlace?) { this.place = place }
        override fun saveAutomatic(enabled: Boolean) { automatic = enabled }
        override fun saveAtmospherePreview(effect: WeatherEffect?) { preview = effect; previewSaves++ }
    }

    private class FakeClock(var elapsed: Long = 1_000_000L, var now: Long = 1_700_000_000_000L) : WeatherClock {
        override fun elapsed() = elapsed
        override fun now() = now
    }

    private val jakarta = WeatherPlace("Jakarta", "DKI Jakarta", -6.2, 106.8)
    private val bandung = WeatherPlace("Bandung", "Jawa Barat", -6.9, 107.6)
    private val here = WeatherPlace("Depok", "Jawa Barat", -6.4, 106.8, automatic = true)
    private val sunny = CurrentWeather(31.0, 0, daylight = true)
    private val rainy = CurrentWeather(24.0, 61, daylight = true)

    private val source = FakeSource()
    private val clock = FakeClock()
    private val pauses = mutableListOf<Long>()
    private var runStart = 0

    private fun controller(
        storage: FakeStorage,
        settings: WeatherSettings = WeatherSettings(place = jakarta, automatic = false, atmospherePreview = null),
        stopAfter: Int = 1,
    ) = WeatherController(source, storage, settings, Dispatchers.Unconfined, clock, pause = {
        pauses += it
        if (pauses.size - runStart >= stopAfter) throw Stop()
    })

    /** Runs until the loop has paused `stopAfter` times in this run. */
    private fun WeatherController.runUntilPaused() = runBlocking {
        runStart = pauses.size
        try { run() } catch (_: Stop) { }
    }

    @Test
    fun withoutPlaceAndAutomaticOffRunEndsWithoutFetching() {
        val weather = controller(FakeStorage(), WeatherSettings(place = null, automatic = false, atmospherePreview = null))
        weather.runUntilPaused()
        assertNull(weather.current)
        assertNull(weather.effectivePlace)
        assertFalse(weather.unavailable)
        assertTrue(source.requested.isEmpty())
        assertTrue(pauses.isEmpty())
    }

    @Test
    fun chosenCityIsFetchedSavedAndRefreshedAfterInterval() {
        val storage = FakeStorage()
        source.forecasts += Result.success(sunny)
        val weather = controller(storage)
        weather.runUntilPaused()
        assertEquals(listOf(jakarta), source.requested)
        assertEquals(sunny, weather.current)
        assertEquals(jakarta, weather.effectivePlace)
        assertEquals(clock.now, weather.updatedAt)
        assertEquals(WeatherSnapshot(jakarta, sunny, clock.now), storage.snapshot)
        assertFalse(weather.unavailable)
        assertFalse(weather.refreshing)
        assertEquals(listOf(WeatherController.RefreshMillis), pauses)
    }

    @Test
    fun savedForecastShowsWhileRefreshing() {
        val saved = WeatherSnapshot(jakarta, rainy, 42L)
        source.forecasts += Result.success(sunny)
        val weather = controller(FakeStorage(saved))
        var seen: Triple<CurrentWeather?, Long?, Boolean>? = null
        source.onForecast = { seen = Triple(weather.current, weather.updatedAt, weather.refreshing) }
        weather.runUntilPaused()
        assertEquals(Triple(rainy, 42L, true), seen)
        assertEquals(sunny, weather.current)
    }

    @Test
    fun failedForecastKeepsSavedWeatherAndRetriesInAMinute() {
        val saved = WeatherSnapshot(jakarta, rainy, 42L)
        val storage = FakeStorage(saved)
        source.forecasts += Result.failure(IllegalStateException())
        val weather = controller(storage)
        weather.runUntilPaused()
        assertTrue(weather.unavailable)
        assertEquals(rainy, weather.current)
        assertEquals(saved, storage.snapshot)
        assertEquals(listOf(WeatherController.RetryMillis), pauses)
    }

    @Test
    fun restartWithinIntervalSkipsFetchUntilRefreshRequested() {
        source.forecasts += Result.success(sunny)
        val weather = controller(FakeStorage())
        weather.runUntilPaused()
        clock.elapsed += 60_000
        pauses.clear()
        weather.runUntilPaused()
        assertEquals(1, source.requested.size)
        assertEquals(listOf(WeatherController.RefreshMillis - 60_000), pauses)

        val before = weather.refreshRequests
        weather.refresh()
        assertEquals(before + 1, weather.refreshRequests)
        source.forecasts += Result.success(rainy)
        weather.runUntilPaused()
        assertEquals(2, source.requested.size)
        assertEquals(rainy, weather.current)
    }

    @Test
    fun automaticWeatherUsesDevicePlaceOnlyWhenLocationAllowed() {
        source.device = here
        source.forecasts += Result.success(sunny)
        val settings = WeatherSettings(place = jakarta, automatic = true, atmospherePreview = null)
        val denied = controller(FakeStorage(), settings)
        denied.runUntilPaused()
        assertTrue(source.devicePrevious.isEmpty())
        assertEquals(jakarta, denied.effectivePlace)

        source.forecasts += Result.success(rainy)
        val allowed = controller(FakeStorage(), settings, stopAfter = 2).apply { locationAllowed = true }
        allowed.runUntilPaused()
        assertEquals(here, allowed.effectivePlace)
        assertEquals(here, source.requested.last())
    }

    @Test
    fun automaticPlaceStartsFromSavedDevicePlace() {
        val saved = WeatherSnapshot(here, rainy, 42L)
        source.device = null
        val weather = controller(
            FakeStorage(saved),
            WeatherSettings(place = jakarta, automatic = true, atmospherePreview = null),
        ).apply { locationAllowed = true }
        source.forecasts += Result.success(sunny)
        weather.runUntilPaused()
        assertEquals(listOf<WeatherPlace?>(here), source.devicePrevious)
        assertEquals(here, weather.effectivePlace)
        assertEquals(listOf(here), source.requested)
        // The device place was not found this time, so the next attempt comes sooner.
        assertEquals(listOf(WeatherController.RetryMillis), pauses)
    }

    @Test
    fun missingDevicePlaceWithoutCityIsUnavailableAndRetries() {
        val weather = controller(FakeStorage(), WeatherSettings(place = null, automatic = true, atmospherePreview = null))
            .apply { locationAllowed = true }
        weather.runUntilPaused()
        assertNull(weather.effectivePlace)
        assertTrue(weather.unavailable)
        assertEquals(listOf(WeatherController.RetryMillis), pauses)
    }

    @Test
    fun bmkgForecastWaitsUntilItsSlotEndsAndResolvesPlace() {
        // The slot ends in 10 minutes, before the 15-minute refresh.
        val slot = Instant.ofEpochMilli(clock.now).minusSeconds(BmkgSlotSeconds - 10 * 60)
        val forecast = BmkgForecast(slot, null, ZoneId.of("Asia/Jakarta"), "Gambir")
        val bmkg = sunny.copy(source = "BMKG", bmkgCode = "31.71.01.1001", bmkgForecast = forecast)
        source.forecasts += Result.success(bmkg)
        val storage = FakeStorage()
        val weather = controller(storage)
        weather.runUntilPaused()
        assertEquals(listOf(10 * 60 * 1000L), pauses)
        assertEquals(jakarta.copy(countryCode = "ID", bmkgCode = "31.71.01.1001"), storage.snapshot?.place)

        // An ended slot is fetched again even inside the refresh interval.
        clock.now += 10 * 60 * 1000L
        clock.elapsed += 60_000
        source.forecasts += Result.success(sunny)
        weather.runUntilPaused()
        assertEquals(2, source.requested.size)
    }

    @Test
    fun choosingCityTurnsOffAutomaticAndClearsPreview() {
        val storage = FakeStorage()
        val weather = controller(storage, WeatherSettings(place = jakarta, automatic = true, atmospherePreview = WeatherEffect.Storm))
        weather.selectPlace(bandung)
        assertFalse(weather.automatic)
        assertEquals(false, storage.automatic)
        assertEquals(bandung, weather.place)
        assertEquals(bandung, storage.place)
        assertNull(weather.current)
        assertNull(weather.atmospherePreview)
        assertNull(storage.preview)
        assertEquals(1, storage.previewSaves)
    }

    @Test
    fun choosingSameCityOnlyTurnsOffAutomatic() {
        val storage = FakeStorage()
        val weather = controller(storage, WeatherSettings(place = jakarta, automatic = true, atmospherePreview = WeatherEffect.Rain))
        weather.selectPlace(jakarta)
        assertFalse(weather.automatic)
        assertNull(storage.place)
        assertEquals(WeatherEffect.Rain, weather.atmospherePreview)
    }

    @Test
    fun enablingAutomaticRefreshesAndClearsPreview() {
        val storage = FakeStorage()
        val weather = controller(storage, WeatherSettings(place = jakarta, automatic = false, atmospherePreview = WeatherEffect.Cloudy))
        weather.enableAutomatic()
        assertTrue(weather.automatic)
        assertTrue(weather.locationAllowed)
        assertEquals(true, storage.automatic)
        assertEquals(1, weather.refreshRequests)
        assertNull(weather.atmospherePreview)
    }
}
