package com.alfalah.android

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.alfalah.core.PrayerLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.text.Normalizer
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min

internal data class PlaceCity(
    val id: String, val country: String, val name: String, val region: String, val location: PrayerLocation,
)

internal data class PlaceDistrict(
    val id: String, val cityId: String, val name: String, val latitude: Double, val longitude: Double,
)

internal data class LocatedPrayerPlace(
    val location: PrayerLocation,
    val country: String? = null,
    val cityId: String? = null,
    val districtId: String? = null,
    val district: String? = null,
)

private val accents = Regex("\\p{M}+")
internal fun String.placeSearchKey(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).lowercase(Locale.ROOT)
        .replace(accents, "").replace('ı', 'i').trim()

internal class LocationDirectory(context: Context) {
    private val appContext = context.applicationContext
    private val records by lazy {
        GZIPInputStream(appContext.assets.open("prayer-locations.dat")).bufferedReader().useLines { lines ->
            val cities = ArrayList<PlaceCity>()
            val districts = ArrayList<PlaceDistrict>()
            lines.forEach { line ->
                val row = line.split('\t')
                when (row[0]) {
                    "C" -> runCatching {
                        PlaceCity(
                            row[1], row[2], row[3], row[4],
                            PrayerLocation(row[3], row[5].toDouble(), row[6].toDouble(), row[7]),
                        )
                    }.getOrNull()?.let(cities::add)
                    "D" -> districts += PlaceDistrict(row[1], row[2], row[3], row[5].toDouble(), row[6].toDouble())
                }
            }
            Catalog(cities, districts)
        }
    }

    internal class Catalog(cities: List<PlaceCity>, districts: List<PlaceDistrict>) {
        val citiesByCountry = cities.groupBy { it.country }
        val districtsByCity = districts.groupBy { it.cityId }
        val citiesById = cities.associateBy { it.id }
        val districtsById = districts.associateBy { it.id }
    }

    suspend fun catalog(): Catalog = withContext(Dispatchers.IO) { records }

    suspend fun resolve(latitude: Double, longitude: Double, fallbackZone: String, language: String): LocatedPrayerPlace {
        val data = catalog()
        val address = withTimeoutOrNull(4_000L) { reverse(latitude, longitude, language) }
        return withContext(Dispatchers.Default) {
            match(data, address, latitude, longitude, fallbackZone)
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun reverse(latitude: Double, longitude: Double, language: String): Address? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(appContext, Locale.forLanguageTag(language))
        return try {
            if (Build.VERSION.SDK_INT >= 33) {
                suspendCancellableCoroutine { continuation ->
                    geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            if (continuation.isActive) continuation.resume(addresses.firstOrNull())
                        }

                        override fun onError(errorMessage: String?) {
                            if (continuation.isActive) continuation.resume(null)
                        }
                    })
                }
            } else {
                runInterruptible(Dispatchers.IO) { geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull() }
            }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun match(
        data: Catalog, address: Address?, latitude: Double, longitude: Double, fallbackZone: String,
    ): LocatedPrayerPlace {
        val country = address?.countryCode?.uppercase(Locale.ROOT)
            ?.takeIf { it.length == 2 && it.all { char -> char in 'A'..'Z' } }
        val localCities = country?.let { data.citiesByCountry[it] }
        fun distance(lat: Double, lon: Double): Double {
            val deltaLongitude = abs(lon - longitude).let { min(it, 360 - it) }
            val east = deltaLongitude * cos((lat + latitude) * Math.PI / 360)
            val north = lat - latitude
            return east * east + north * north
        }

        val nearestDistrict = if (country == null || country == "TR") {
            data.districtsById.values.minByOrNull { distance(it.latitude, it.longitude) }
                ?.takeIf { distance(it.latitude, it.longitude) < 0.35 * 0.35 }
        } else null
        val nearCity = (localCities ?: data.citiesById.values).minByOrNull {
            distance(it.location.latitude, it.location.longitude)
        }
        val resolvedCountry = country ?: when {
            nearestDistrict != null && (
                nearCity == null || nearCity.country == "TR" ||
                    distance(nearestDistrict.latitude, nearestDistrict.longitude) <
                    distance(nearCity.location.latitude, nearCity.location.longitude)
                ) -> "TR"
            nearCity != null && distance(nearCity.location.latitude, nearCity.location.longitude) < 0.65 * 0.65 -> nearCity.country
            else -> null
        }

        if (resolvedCountry == "TR") {
            val provinceKey = address?.adminArea?.placeSearchKey()?.removeSuffix(" province")?.removeSuffix(" ili")
            val province = data.citiesByCountry["TR"].orEmpty().firstOrNull { it.name.placeSearchKey() == provinceKey }
                ?: nearestDistrict?.let { data.citiesById[it.cityId] }
                ?: nearCity?.takeIf { it.country == "TR" }
            val districts = province?.let { data.districtsByCity[it.id] }.orEmpty()
            val districtNames = listOfNotNull(address?.subAdminArea, address?.locality)
                .map { it.placeSearchKey().removeSuffix(" ilcesi").removeSuffix(" district") }
            val district = districts.firstOrNull { it.name.placeSearchKey() in districtNames }
                ?: nearestDistrict?.takeIf { it.cityId == province?.id }
            return LocatedPrayerPlace(
                PrayerLocation(province?.name ?: address?.adminArea ?: "coordinates", latitude, longitude, "Europe/Istanbul"),
                resolvedCountry, province?.id, district?.id, district?.name,
            )
        }
        val cityName = address?.locality ?: address?.subAdminArea
        val city = localCities?.filter { it.name.placeSearchKey() == cityName?.placeSearchKey() }
            ?.minByOrNull { distance(it.location.latitude, it.location.longitude) }
            ?: nearCity?.takeIf { it.country == resolvedCountry }
        return LocatedPrayerPlace(
            PrayerLocation(cityName ?: city?.name ?: "coordinates", latitude, longitude, city?.location?.zoneId ?: fallbackZone),
            resolvedCountry, city?.id, district = address?.subLocality?.takeUnless { it == cityName },
        )
    }
}
