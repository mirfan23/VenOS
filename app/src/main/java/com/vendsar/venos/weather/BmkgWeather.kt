package com.vendsar.venos.weather

import android.content.Context
import android.location.Address
import android.net.Uri
import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal object BmkgWeather {
    private var index: AreaIndex? = null
    private val separators = Regex("[^a-z0-9]+")
    private val administrativePrefix = Regex("^(provinsi|kota adm|kota administrasi|kabupaten|kota|kab|kecamatan|kec|kelurahan|kel|desa) ")

    suspend fun resolve(context: Context, address: Address, latitude: Double, longitude: Double): String? {
        if (!address.countryCode.equals("ID", ignoreCase = true)) return null
        return withContext(Dispatchers.IO) {
            val areas = areaIndex(context) ?: return@withContext null
            val names = listOfNotNull(address.subLocality, address.locality, address.subAdminArea)
                .map(::normalize).filter(String::isNotEmpty).toSet()
            val province = normalize(address.adminArea.orEmpty())
            val city = normalize(address.subAdminArea.orEmpty())
            val district = normalize(address.locality.orEmpty())
            val matches = names.flatMap { areas.villages[it].orEmpty() }.mapNotNull { code ->
                val parts = code.split('.')
                val region = areas.names[parts[0]]
                val parentCity = areas.names[parts.take(2).joinToString(".")]
                val parentDistrict = areas.names[parts.take(3).joinToString(".")]
                if (province.isNotEmpty() && region != province) return@mapNotNull null
                val cityMatch = city.isNotEmpty() && city == parentCity
                val districtMatch = district.isNotEmpty() && district == parentDistrict
                if (!cityMatch && !districtMatch) return@mapNotNull null
                code to (if (cityMatch) 2 else 0) + (if (districtMatch) 1 else 0)
            }
            val best = matches.maxOfOrNull { it.second }
            matches.filter { it.second == best }.singleOrNull()?.first
                ?: nearbyVillage(areas, names, province, city, latitude, longitude)
        }
    }

    private suspend fun nearbyVillage(
        areas: AreaIndex,
        addressNames: Set<String>,
        province: String,
        city: String,
        latitude: Double,
        longitude: Double,
    ): String? {
        if (province.isEmpty()) return null
        val district = areas.names.asSequence().filter { (code, name) ->
            code.count { it == '.' } == 2 && name in addressNames &&
                areas.names[code.substringBefore('.')] == province &&
                (city.isEmpty() || areas.names[code.substringBeforeLast('.')] == city)
        }.map { it.key }.singleOrNull() ?: return null
        val candidates = areas.villagesByDistrict[district].orEmpty()
        if (candidates.size !in 1..8) return null
        return coroutineScope {
            candidates.map { code ->
                async(Dispatchers.IO) {
                    runCatching { place(code) }.getOrNull()?.let { village ->
                        val distance = FloatArray(1)
                        android.location.Location.distanceBetween(
                            latitude, longitude, village.latitude, village.longitude, distance,
                        )
                        code to distance[0]
                    }
                }
            }.awaitAll().filterNotNull().filter { it.second < 12_000f }.minByOrNull { it.second }?.first
        }
    }

    data class Village(val code: String, val label: String)

    suspend fun search(context: Context, query: String): List<Village> = withContext(Dispatchers.IO) {
        val areas = areaIndex(context) ?: return@withContext emptyList()
        val term = normalize(query)
        if (term.length < 2) return@withContext emptyList()
        val names = areas.villages.keys.asSequence()
        (listOf(term).asSequence() + names.filter { it != term && it.startsWith(term) })
            .flatMap { areas.villages[it].orEmpty().asSequence() }
            .take(7).map { code ->
                val label = listOf(areas.displayNames[code], areas.displayNames[code.substringBeforeLast('.')],
                    areas.displayNames[code.substringBeforeLast('.').substringBeforeLast('.')])
                    .filterNotNull().distinct().joinToString(", ")
                Village(code, label)
            }.toList()
    }

    fun place(code: String): WeatherPlace {
        val location = request(code).getJSONObject("lokasi")
        return WeatherPlace(
            location.getString("desa"), location.getString("kotkab"), location.getDouble("lat"),
            location.getDouble("lon"), countryCode = "ID", bmkgCode = code,
        )
    }

    private fun request(code: String) = readWeatherJson(
        Uri.parse("https://api.bmkg.go.id/publik/prakiraan-cuaca").buildUpon()
            .appendQueryParameter("adm4", code).build(),
    )

    fun current(code: String, now: Instant = Instant.now()): CurrentWeather {
        val response = request(code)
        val data = response.getJSONArray("data").getJSONObject(0)
        val groups = data.getJSONArray("cuaca")
        val slots = buildList {
            for (day in 0 until groups.length()) {
                val forecasts = groups.getJSONArray(day)
                for (slot in 0 until forecasts.length()) {
                    val forecast = forecasts.getJSONObject(slot)
                    val moment = runCatching { Instant.parse(forecast.getString("datetime")) }.getOrNull()
                    if (moment != null) add(moment to forecast)
                }
            }
        }
        val current = slots.filter { (moment, _) ->
            !moment.isAfter(now) && moment.isAfter(now.minusSeconds(BmkgSlotSeconds))
        }.maxByOrNull { it.first } ?: slots.filter { (moment, _) ->
            moment.isAfter(now) && !moment.isAfter(now.plusSeconds(BmkgSlotSeconds))
        }.minByOrNull { it.first } ?: error("Prakiraan BMKG belum tersedia")
        val location = response.getJSONObject("lokasi")
        val zone = ZoneId.of(location.getString("timezone"))
        val hour = current.first.atZone(zone).hour
        val forecast = current.second
        val description = forecast.getString("weather_desc")
        val descriptionEn = forecast.optString("weather_desc_en").takeIf(String::isNotBlank)
        val condition = description.lowercase(Locale.ROOT)
        val iconCode = when {
            "petir" in condition -> 95
            "hujan" in condition -> 61
            "kabut" in condition || "asap" in condition || "udara kabur" in condition -> 45
            "berawan" in condition -> 2
            "cerah" in condition -> 0
            else -> -1
        }
        val issuedAt = forecast.optString("analysis_date").takeIf(String::isNotBlank)?.let { timestamp ->
            runCatching { Instant.parse(if (timestamp.endsWith("Z")) timestamp else "${timestamp}Z") }.getOrNull()
        }
        val bmkgForecast = BmkgForecast(current.first, issuedAt, zone, location.optString("desa"))
        return CurrentWeather(forecast.getDouble("t"), iconCode, hour in 6..17,
            source = "BMKG", reportedDescription = description, reportedDescriptionEn = descriptionEn, bmkgCode = code, bmkgForecast = bmkgForecast)
    }

    private data class AreaIndex(
        val names: Map<String, String>,
        val villages: Map<String, List<String>>,
        val displayNames: Map<String, String>,
        val villagesByDistrict: Map<String, List<String>>,
    )

    private fun areaIndex(context: Context): AreaIndex? = synchronized(this) {
        index ?: try {
            loadAreas(context).also { index = it }
        } catch (error: IOException) {
            android.util.Log.w("VenOSWeather", "Indeks wilayah BMKG tidak dapat dibaca", error)
            null
        }
    }

    private fun loadAreas(context: Context): AreaIndex {
        val names = mutableMapOf<String, String>()
        val villages = mutableMapOf<String, MutableList<String>>()
        val displayNames = mutableMapOf<String, String>()
        context.assets.open("wilayah-id.tsv").bufferedReader().useLines { lines ->
            lines.forEach { line ->
                val code = line.substringBefore('\t')
                val original = line.substringAfter('\t')
                val name = normalize(original)
                displayNames[code] = original
                if (code.count { it == '.' } == 3) villages.getOrPut(name, ::mutableListOf).add(code)
                else names[code] = name
            }
        }
        return AreaIndex(names, villages, displayNames,
            villages.values.flatten().groupBy { it.substringBeforeLast('.') })
    }

    private fun normalize(value: String): String {
        val name = Normalizer.normalize(value, Normalizer.Form.NFKD).lowercase(Locale.ROOT)
            .replace(separators, " ").trim()
            .replace(administrativePrefix, "")
        return when (name) {
            "jakarta", "daerah khusus jakarta", "daerah khusus ibukota jakarta", "jakarta raya" -> "dki jakarta"
            "west java" -> "jawa barat"
            "central java" -> "jawa tengah"
            "east java" -> "jawa timur"
            "daerah istimewa yogyakarta", "yogyakarta special region" -> "di yogyakarta"
            else -> name
        }
    }
}

internal suspend fun Context.forecastWeather(place: WeatherPlace): CurrentWeather {
    val canUseBmkg = place.countryCode == "ID" || (place.countryCode == null &&
        place.latitude in -11.5..6.5 && place.longitude in 94.5..141.5)
    val areaCode = place.bmkgCode ?: if (canUseBmkg) {
        val namedArea = Address(Locale.ROOT).apply {
            countryCode = "ID"
            locality = place.name
            adminArea = place.region
        }
        val address = withTimeoutOrNull(4_000) { areaAddress(place.latitude, place.longitude) }
        address?.let { BmkgWeather.resolve(this, it, place.latitude, place.longitude) }
            ?: BmkgWeather.resolve(this, namedArea, place.latitude, place.longitude)
    } else null
    return withContext(Dispatchers.IO) {
        val forecast = areaCode?.let {
            runCatching { BmkgWeather.current(it) }
                .onFailure { error -> android.util.Log.d("VenOSWeather", "BMKG gagal: " + error.javaClass.simpleName) }
                .getOrNull()
        }
        forecast ?: OpenMeteo.current(place)
    }
}
