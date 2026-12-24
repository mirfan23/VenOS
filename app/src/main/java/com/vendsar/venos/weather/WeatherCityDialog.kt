package com.vendsar.venos.weather

import com.vendsar.venos.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun WeatherCityDialog(close: () -> Unit, useLocation: () -> Unit, choose: (WeatherPlace) -> Unit) {
    val context = LocalContext.current
    var villages by remember { mutableStateOf(emptyList<BmkgWeather.Village>()) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<WeatherPlace>()) }
    var status by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.weather_city_title)) },
        text = {
            Column {
                TextButton(onClick = useLocation) { Text(stringResource(R.string.weather_city_use_device)) }
                Text(stringResource(R.string.weather_city_hint))
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, label = { Text(stringResource(R.string.weather_city_field)) },
                    enabled = !loading, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                TextButton(enabled = query.trim().length >= 2 && !loading, onClick = {
                    val search = query.trim()
                    loading = true
                    status = context.getString(R.string.weather_city_searching)
                    results = emptyList()
                    villages = emptyList()
                    scope.launch {
                        villages = runCatching { BmkgWeather.search(context, search) }.getOrDefault(emptyList())
                        if (villages.isNotEmpty()) {
                            status = ""
                        } else {
                            val response = withContext(Dispatchers.IO) { runCatching { OpenMeteo.places(search) } }
                            response.onSuccess {
                                results = it
                                status = if (it.isEmpty()) context.getString(R.string.weather_city_not_found) else ""
                            }.onFailure { status = context.getString(R.string.weather_city_failed) }
                        }
                        loading = false
                    }
                }) { Text(stringResource(R.string.weather_city_search)) }
                if (status.isNotEmpty()) Text(status)
                Column(Modifier.heightIn(max = 228.dp).verticalScroll(rememberScrollState())) {
                    villages.forEach { village ->
                        TextButton(enabled = !loading, onClick = {
                            loading = true
                            status = context.getString(R.string.weather_city_loading_bmkg)
                            scope.launch {
                                val place = withContext(Dispatchers.IO) { runCatching { BmkgWeather.place(village.code) } }
                                loading = false
                                place.onSuccess(choose).onFailure { status = context.getString(R.string.weather_city_bmkg_failed) }
                            }
                        }) { Text(village.label + " · BMKG") }
                    }
                    results.forEach { place ->
                        TextButton(onClick = { choose(place) }) { Text(place.label) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text(stringResource(R.string.weather_city_close)) } },
    )
}
