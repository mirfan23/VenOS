package com.vendsar.venos.weather

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.vendsar.venos.R
import com.vendsar.venos.appearance.WeatherEffect

class CurrentWeatherTest {
    @Test
    fun precipitationCodesSelectTheirOwnEffects() {
        mapOf(56 to WeatherEffect.Rain, 63 to WeatherEffect.Rain, 82 to WeatherEffect.Rain,
            95 to WeatherEffect.Storm, 77 to WeatherEffect.Snow).forEach { (code, expected) ->
            assertEquals(expected, CurrentWeather(24.0, code, true).effect)
        }
    }

    @Test
    fun nonPrecipitationCodesNeverRenderRain() {
        assertEquals(R.string.weather_clear_night, CurrentWeather(23.0, 0, false).descriptionRes)
        assertEquals(WeatherEffect.Cloudy, CurrentWeather(27.0, 45, true).effect)
        assertEquals(WeatherEffect.None, CurrentWeather(27.0, -1, true).effect)
    }

    @Test
    fun cilandakForecastChangesStatusAtItsSlotBoundaries() {
        val slot = Instant.parse("2026-12-07T07:00:00Z")
        val forecast = BmkgForecast(slot, Instant.parse("2026-12-07T00:00:00Z"),
            ZoneId.of("Asia/Jakarta"), "Cilandak Barat")

        assertTrue(forecast.isUpcoming(Instant.parse("2026-12-07T06:29:00Z")))
        assertTrue(forecast.isUpcoming(slot.minusMillis(1)))
        assertFalse(forecast.isUpcoming(slot))
        assertFalse(forecast.isExpired(Instant.parse("2026-12-07T09:59:59.999Z")))
        assertTrue(forecast.isExpired(Instant.parse("2026-12-07T10:00:00Z")))
        assertEquals("07 Des, 14.00 WIB", forecast.formatTime(slot))
    }

    @Test
    fun snapshotMatchesTheSameLocationBeforeItsCodeIsResolved() {
        val place = WeatherPlace("Cilandak", "DKI Jakarta", -6.29, 106.80, automatic = true)
        val resolved = place.copy(countryCode = "ID", bmkgCode = "31.74.06.1001")
        val snapshot = WeatherSnapshot(resolved, CurrentWeather(28.0, 95, true), 0)

        assertTrue(snapshot.matches(place))
        assertTrue(snapshot.matches(resolved))
        assertFalse(snapshot.matches(resolved.copy(bmkgCode = "31.74.06.1002")))
        assertFalse(snapshot.matches(place.copy(latitude = -6.30)))
    }
}
