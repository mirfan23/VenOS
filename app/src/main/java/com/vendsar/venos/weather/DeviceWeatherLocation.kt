package com.vendsar.venos.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.vendsar.venos.R
import kotlin.coroutines.resume
import kotlin.math.round
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal fun weatherLocationPermissions() = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

internal fun Context.hasCoarseLocation() =
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

internal fun Context.hasFineLocation() =
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

private const val FreshLocationMillis = 120_000L
private const val CachedLocationMillis = 300_000L
private const val UsefulPreciseAccuracyMeters = 100f

private fun Collection<Location>.bestWeatherLocation(now: Long, maxAgeMillis: Long): Location? =
    asSequence()
        .filter { now - it.elapsedRealtimeNanos / 1_000_000 in 0..maxAgeMillis }
        .minWithOrNull(compareBy<Location> { if (it.hasAccuracy()) it.accuracy else Float.POSITIVE_INFINITY }
            .thenByDescending { it.elapsedRealtimeNanos })

@SuppressLint("MissingPermission")
private suspend fun LocationManager.currentWeatherLocation(context: Context, provider: String): Location? =
    withTimeoutOrNull(4500L) {
        suspendCancellableCoroutine { continuation ->
            val cancellation = androidx.core.os.CancellationSignal()
            continuation.invokeOnCancellation { cancellation.cancel() }
            try {
                LocationManagerCompat.getCurrentLocation(this@currentWeatherLocation, provider, cancellation, context.mainExecutor) {
                    continuation.resume(it)
                }
            } catch (_: IllegalArgumentException) {
                continuation.resume(null)
            } catch (_: SecurityException) {
                continuation.resume(null)
            }
        }
    }

@SuppressLint("MissingPermission")
internal suspend fun Context.deviceWeatherPlace(previous: WeatherPlace? = null): WeatherPlace? {
    val precise = hasFineLocation()
    if (!precise && !hasCoarseLocation()) return null
    val manager = getSystemService(LocationManager::class.java)
    if (!manager.isLocationEnabled) return null
    val providers = manager.getProviders(true).filter { provider ->
        provider == "fused" || provider == LocationManager.NETWORK_PROVIDER ||
            (precise && provider == LocationManager.GPS_PROVIDER)
    }
    val cached = providers.mapNotNull { provider ->
        runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
    }
    val fresh = cached.bestWeatherLocation(SystemClock.elapsedRealtime(), FreshLocationMillis)
    val location = if (fresh != null && (!precise || fresh.hasAccuracy() && fresh.accuracy <= UsefulPreciseAccuracyMeters)) {
        fresh
    } else {
        val current = coroutineScope {
            providers.map { provider -> async { manager.currentWeatherLocation(this@deviceWeatherPlace, provider) } }
                .awaitAll().filterNotNull()
        }
        val now = SystemClock.elapsedRealtime()
        (current + cached).bestWeatherLocation(now, FreshLocationMillis)
            ?: cached.bestWeatherLocation(now, CachedLocationMillis)
    } ?: return null

    // Keep the saved forecast coordinates coarse while resolving the area from the original fix.
    val latitude = round(location.latitude * 100) / 100
    val longitude = round(location.longitude * 100) / 100
    val sameArea = previous?.takeIf { it.automatic && it.latitude == latitude && it.longitude == longitude }
    val address = withTimeoutOrNull(3_000) { areaAddress(location.latitude, location.longitude) }
    if (address == null && sameArea?.countryCode != null) return sameArea
    val locality = listOf(address?.locality, address?.subAdminArea, address?.adminArea)
        .firstOrNull { !it.isNullOrBlank() }
    val region = address?.adminArea.orEmpty().takeUnless { it == locality }.orEmpty()
    val code = address?.let { BmkgWeather.resolve(this, it, location.latitude, location.longitude) }
    return WeatherPlace(locality ?: getString(R.string.weather_current_location), region, latitude, longitude,
        automatic = true, countryCode = address?.countryCode, bmkgCode = code)
}

@Suppress("DEPRECATION")
internal suspend fun Context.areaAddress(latitude: Double, longitude: Double): Address? {
    if (!Geocoder.isPresent()) return null
    val geocoder = Geocoder(this)
    return if (Build.VERSION.SDK_INT >= 33) {
        suspendCancellableCoroutine { continuation ->
            val callback = object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) {
                    continuation.resume(addresses.firstOrNull())
                }

                override fun onError(errorMessage: String?) {
                    continuation.resume(null)
                }
            }
            runCatching { geocoder.getFromLocation(latitude, longitude, 1, callback) }
                .onFailure { continuation.resume(null) }
        }
    } else withContext(Dispatchers.IO) {
        runCatching { geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull() }.getOrNull()
    }
}
