package com.alfalah.core

import com.batoulapps.adhan2.CalculationMethod
import com.batoulapps.adhan2.Coordinates
import com.batoulapps.adhan2.Madhab
import com.batoulapps.adhan2.PrayerTimes
import com.batoulapps.adhan2.Qibla
import com.batoulapps.adhan2.data.DateComponents
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

data class PrayerLocation(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val zoneId: String,
) {
    init {
        require(latitude.isFinite() && latitude in -90.0..90.0)
        require(longitude.isFinite() && longitude in -180.0..180.0)
        TimeZone.of(zoneId)
    }
}

fun isTurkeyLocation(country: String?, zoneId: String?): Boolean =
    if (country != null) country == "TR" else zoneId == "Europe/Istanbul" || zoneId == "Asia/Istanbul" || zoneId == "Turkey"

fun selectedPrayerMethod(inTurkey: Boolean, savedMethod: String, turkeyMethodOverride: String?): String =
    if (inTurkey) turkeyMethodOverride ?: "turkey" else savedMethod

fun prayerCities(): List<PrayerLocation> = listOf(
    PrayerLocation("İstanbul", 41.0082, 28.9784, "Europe/Istanbul"),
    PrayerLocation("Ankara", 39.9334, 32.8597, "Europe/Istanbul"),
    PrayerLocation("İzmir", 38.4237, 27.1428, "Europe/Istanbul"),
    PrayerLocation("Makkah", 21.3891, 39.8579, "Asia/Riyadh"),
    PrayerLocation("Madinah", 24.5247, 39.5692, "Asia/Riyadh"),
    PrayerLocation("Cairo", 30.0444, 31.2357, "Africa/Cairo"),
    PrayerLocation("London", 51.5072, -0.1276, "Europe/London"),
    PrayerLocation("Paris", 48.8566, 2.3522, "Europe/Paris"),
    PrayerLocation("Berlin", 52.5200, 13.4050, "Europe/Berlin"),
    PrayerLocation("New York", 40.7128, -74.0060, "America/New_York"),
    PrayerLocation("Toronto", 43.6532, -79.3832, "America/Toronto"),
    PrayerLocation("Karachi", 24.8607, 67.0011, "Asia/Karachi"),
    PrayerLocation("Dhaka", 23.8103, 90.4125, "Asia/Dhaka"),
    PrayerLocation("Jakarta", -6.2088, 106.8456, "Asia/Jakarta"),
)

class PrayerTime(val key: String, val epochMillis: Long, val time: String)

class PrayerDay(val date: String, val times: List<PrayerTime>)

class PrayerCalendar(
    val location: PrayerLocation,
    method: String,
    private val adjustments: PrayerAdjustments = PrayerAdjustments(),
) {
    private val zone = TimeZone.of(location.zoneId)
    private val coordinates = Coordinates(location.latitude, location.longitude)
    private val parameters = when (method) {
        "turkey" -> CalculationMethod.TURKEY
        "makkah" -> CalculationMethod.UMM_AL_QURA
        "egypt" -> CalculationMethod.EGYPTIAN
        "karachi" -> CalculationMethod.KARACHI
        "northAmerica" -> CalculationMethod.NORTH_AMERICA
        else -> CalculationMethod.MUSLIM_WORLD_LEAGUE
    }.parameters.copy(madhab = Madhab.SHAFI)

    fun today(epochMillis: Long): String =
        Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(zone).date.toString()

    fun day(date: String): PrayerDay = calculate(LocalDate.parse(date))

    fun month(date: String): List<PrayerDay> {
        val selected = LocalDate.parse(date)
        val first = LocalDate(selected.year, selected.month, 1)
        val next = first.plus(1, DateTimeUnit.MONTH)
        return (0 until next.toEpochDays() - first.toEpochDays()).map { offset ->
            calculate(first.plus(offset, DateTimeUnit.DAY))
        }
    }

    fun upcoming(epochMillis: Long, days: Int): List<PrayerTime> =
        upcomingTimes(epochMillis, days, includeSunrise = false)

    fun upcomingTimes(epochMillis: Long, days: Int, includeSunrise: Boolean): List<PrayerTime> {
        val current = LocalDate.parse(today(epochMillis))
        // A late Isha can fall after midnight on the following civil date.
        return (-1 until days).flatMap { offset -> calculate(current.plus(offset, DateTimeUnit.DAY)).times }
            .filter { it.epochMillis > epochMillis && (includeSunrise || it.key != "sunrise") }
            .sortedBy { it.epochMillis }
    }

    fun neighboringTimes(date: String): List<PrayerTime> {
        val current = LocalDate.parse(date)
        return (-1..2).flatMap { calculate(current.plus(it, DateTimeUnit.DAY)).times }
            .sortedBy { it.epochMillis }
    }

    fun firstUnavailableDate(startDate: String, days: Int): String? {
        val start = LocalDate.parse(startDate)
        return (0 until days).asSequence()
            .map { start.plus(it, DateTimeUnit.DAY) }
            .firstOrNull { calculate(it).times.isEmpty() }
            ?.toString()
    }

    fun qibla(): Double = Qibla(coordinates).direction

    private fun calculate(date: LocalDate): PrayerDay {
        val times = try {
            val prayers = PrayerTimes(coordinates, DateComponents(date.year, date.month.ordinal + 1, date.day), parameters)
            listOf(
                "fajr" to prayers.fajr,
                "sunrise" to prayers.sunrise,
                "dhuhr" to prayers.dhuhr,
                "asr" to prayers.asr,
                "maghrib" to prayers.maghrib,
                "isha" to prayers.isha,
            ).map { (key, instant) ->
                val adjusted = instant + adjustments.minutesFor(key).minutes
                val time = adjusted.toLocalDateTime(zone).time
                PrayerTime(key, adjusted.toEpochMilliseconds(), "${time.hour.twoDigits()}:${time.minute.twoDigits()}")
            }
        } catch (_: IllegalArgumentException) {
            emptyList()
        } catch (_: IllegalStateException) {
            emptyList()
        }
        return PrayerDay(date.toString(), times)
    }
}

fun prayerCountdown(remainingMillis: Long): String {
    val milliseconds = remainingMillis.coerceAtLeast(0)
    val seconds = milliseconds / 1_000 + if (milliseconds % 1_000 == 0L) 0 else 1
    return listOf(seconds / 3_600, seconds / 60 % 60, seconds % 60)
        .joinToString(":") { it.toString().padStart(2, '0') }
}

fun movePrayerDate(date: String, delta: Int, monthly: Boolean): String =
    LocalDate.parse(date).plus(delta, if (monthly) DateTimeUnit.MONTH else DateTimeUnit.DAY).toString()

fun headingDifference(bearing: Double, heading: Double): Double =
    ((bearing - heading + 540.0) % 360.0) - 180.0

private fun Int.twoDigits(): String = toString().padStart(2, '0')
