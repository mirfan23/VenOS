package com.vendsar.venos

import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.vendsar.venos.appearance.LauncherPalette
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.media.mediaAccessAllowed
import com.vendsar.venos.weather.WeatherCityDialog
import com.vendsar.venos.weather.WeatherPlace
import com.vendsar.venos.weather.deviceWeatherPlace
import com.vendsar.venos.weather.hasCoarseLocation
import com.vendsar.venos.weather.hasFineLocation
import com.vendsar.venos.weather.weatherLocationPermissions

class WidgetSettingsActivity : ComponentActivity() {
    private var chooseCity by mutableStateOf(false)
    private var place by mutableStateOf<WeatherPlace?>(null)
    private var mediaAllowed by mutableStateOf(false)
    private var locationLookup: Job? = null
    private val locationPermission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (hasCoarseLocation() || hasFineLocation()) useCurrentLocation()
        else Toast.makeText(this, "Izin lokasi belum diberikan. Kota manual tetap tersedia.", Toast.LENGTH_SHORT).show()
    }

    private fun requestCurrentLocation() {
        if (hasFineLocation()) useCurrentLocation()
        else locationPermission.launch(weatherLocationPermissions())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        place = widgetWeatherPlace()
        setContent {
            CompositionLocalProvider(LocalLauncherPalette provides LauncherPalette.Default) {
                MaterialTheme(colorScheme = darkColorScheme(primary = LauncherPalette.Default.accent)) {
                    Surface(Modifier.fillMaxSize()) {
                        Column(
                            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            // A visible way out: the page also opens from a HyperOS widget, where Back gestures can miss it.
                            TextButton(onClick = ::finish) { Text("‹ Kembali") }
                            Text("VenOS", style = MaterialTheme.typography.headlineLarge)
                            Text("Cuaca, media, dan perangkat di Home HyperOS.")
                            if (getSystemService(AppWidgetManager::class.java).isRequestPinAppWidgetSupported) {
                                Button(onClick = { VenOSWidget.requestPin(this@WidgetSettingsActivity) }) { Text("Tambahkan widget") }
                            }
                            Text("Kamu juga bisa menambahkan VenOS lewat menu Widget di Home HyperOS.")
                            Text("Cuaca · ${place?.label ?: "Lokasi belum dipilih"}", style = MaterialTheme.typography.titleMedium)
                            OutlinedButton(onClick = ::requestCurrentLocation) { Text("Gunakan lokasi saat ini") }
                            OutlinedButton(onClick = { chooseCity = true }) { Text("Pilih kota") }
                            Text("Media", style = MaterialTheme.typography.titleMedium)
                            OutlinedButton(onClick = ::openMediaAccess) {
                                Text(if (mediaAllowed) "Kelola akses media" else "Izinkan judul lagu dan kontrol media")
                            }
                        }
                    }
                    if (chooseCity) WeatherCityDialog(
                        close = { chooseCity = false },
                        useLocation = {
                            chooseCity = false
                            requestCurrentLocation()
                        },
                    ) { city ->
                        chooseCity = false
                        locationLookup?.cancel()
                        savePlace(city)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        mediaAllowed = mediaAccessAllowed()
        VenOSWidget.update(this)
    }

    private fun useCurrentLocation() {
        locationLookup?.cancel()
        locationLookup = lifecycleScope.launch {
            val location = deviceWeatherPlace(place)
            if (location != null) savePlace(location)
            else Toast.makeText(this@WidgetSettingsActivity, "Lokasi belum tersedia. Coba lagi atau pilih kota.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun savePlace(location: WeatherPlace) {
        place = location
        widgetPreferences().edit().putString("weather_place", location.encode()).remove("weather_summary").remove("weather_code").apply()
        VenOSWidget.update(this)
        WidgetWeatherRefresh.schedule(this)
    }

    private fun openMediaAccess() {
        try {
            val settings = if (Build.VERSION.SDK_INT >= 30) Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS
                else Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
            val intent = Intent(settings)
            if (Build.VERSION.SDK_INT >= 30) intent.putExtra(
                Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                android.content.ComponentName(this, MediaAccessService::class.java).flattenToString(),
            )
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
    }
}
