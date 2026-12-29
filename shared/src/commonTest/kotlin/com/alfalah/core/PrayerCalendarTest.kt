package com.alfalah.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PrayerCalendarTest {
    private val istanbul = prayerCities().first()
    private val calendar = PrayerCalendar(istanbul, "turkey")

    @Test
    fun calculatesSixOrderedTimesAndTheQiblaForIstanbul() {
        val day = calendar.day("2026-12-29")
        assertEquals(listOf("fajr", "sunrise", "dhuhr", "asr", "maghrib", "isha"), day.times.map { it.key })
        assertTrue(day.times.zipWithNext().all { (a, b) -> a.epochMillis < b.epochMillis })
        assertTrue(calendar.qibla() in 151.0..153.0)
    }

    @Test
    fun appliesEachManualOffsetToTheCalendarAndUpcomingAlarms() {
        val offsets = PrayerAdjustments().withMinutes("fajr", -5).withMinutes("sunrise", 3)
        val adjusted = PrayerCalendar(istanbul, "turkey", offsets)
        val date = "2026-12-29"
        val expected = calendar.day(date).times.map {
            it.epochMillis + offsets.minutesFor(it.key) * 60_000L
        }
        val actual = adjusted.day(date).times
        assertEquals(expected, actual.map { it.epochMillis })
        assertEquals(expected.first(), adjusted.upcoming(expected.first() - 1, days = 1).first().epochMillis)
        assertEquals(expected, adjusted.month(date).first { it.date == date }.times.map { it.epochMillis })
        assertEquals(2, offsets.count)
        assertEquals(1, offsets.withMinutes("fajr", 0).count)
        assertEquals(offsets.limitMinutes, offsets.withMinutes("isha", 100).minutesFor("isha"))
    }

    @Test
    fun monthlyCalendarIncludesEveryLeapDay() {
        val month = calendar.month("2028-02-01")
        assertEquals(29, month.size)
        assertEquals("2028-02-29", month.last().date)
        assertEquals("2028-02-29", movePrayerDate("2028-01-31", 1, true))
    }

    @Test
    fun prayerAlertsUseTheSelectedLocationZoneAndExcludeSunrise() {
        val fajr = calendar.day("2026-12-29").times.first().epochMillis
        val upcoming = calendar.upcoming(fajr - 1, 1)
        assertEquals(5, upcoming.size)
        assertEquals(fajr, upcoming.first().epochMillis)
        assertTrue(upcoming.none { it.key == "sunrise" })
        assertEquals("2026-12-29", calendar.today(fajr))
    }

    @Test
    fun rejectsInvalidCoordinatesAndUnknownZones() {
        assertFailsWith<IllegalArgumentException> { PrayerLocation("Invalid", 100.0, 28.0, "Europe/Istanbul") }
        assertFailsWith<IllegalArgumentException> { PrayerLocation("Invalid", 41.0, 28.0, "Not/AZone") }
    }

    @Test
    fun returnsAnUnavailableDayWhenTheSunNeverSets() {
        val tromsø = PrayerLocation("Tromsø", 69.6492, 18.9553, "Europe/Oslo")
        val polar = PrayerCalendar(tromsø, "world")
        assertTrue(polar.day("2026-06-21").times.isEmpty())
    }

    @Test
    fun findsTheFirstUnavailableDayAheadWithoutWarningForOrdinaryCalendars() {
        val polar = PrayerCalendar(PrayerLocation("Tromsø", 69.6492, 18.9553, "Europe/Oslo"), "world")
        val start = "2026-05-01"
        val unavailable = polar.firstUnavailableDate(start, 60) ?: error("Expected a day without sunset")
        assertTrue(unavailable > start)
        assertTrue(polar.day(unavailable).times.isEmpty())
        assertTrue(polar.day(movePrayerDate(unavailable, -1, false)).times.isNotEmpty())
        assertEquals("2026-06-21", polar.firstUnavailableDate("2026-06-21", 1))
        assertEquals(null, calendar.firstUnavailableDate(start, 30))
    }

    @Test
    fun sunriseCanBeScheduledWithoutBecomingTheNextPrayer() {
        val sunrise = calendar.day("2026-12-29").times.first { it.key == "sunrise" }
        val beforeSunrise = sunrise.epochMillis - 1
        assertEquals("dhuhr", calendar.upcoming(beforeSunrise, 1).first().key)
        assertEquals("sunrise", calendar.upcomingTimes(beforeSunrise, 1, includeSunrise = true).first().key)
    }

    @Test
    fun turkeyDefaultsToDiyanetAndKeepsAnExplicitOverride() {
        assertTrue(isTurkeyLocation("TR", "UTC"))
        assertTrue(isTurkeyLocation(null, "Europe/Istanbul"))
        assertEquals("turkey", selectedPrayerMethod(true, "world", null))
        assertEquals("egypt", selectedPrayerMethod(true, "world", "egypt"))
        assertEquals("world", selectedPrayerMethod(false, "world", "egypt"))
        val date = "2026-12-29"
        assertNotEquals(
            calendar.day(date).times.map { it.epochMillis },
            PrayerCalendar(istanbul, "egypt").day(date).times.map { it.epochMillis },
        )
    }

    @Test
    fun neighboringTimesIncludeThePreviousIshaAndCurrentSunrise() {
        val date = "2026-12-29"
        val timeline = calendar.neighboringTimes(date)
        val times = calendar.day(date).times
        val fajr = times.first { it.key == "fajr" }
        val sunrise = times.first { it.key == "sunrise" }
        assertEquals("isha", timeline.last { it.epochMillis < fajr.epochMillis }.key)
        assertEquals("sunrise", timeline.last { it.epochMillis <= sunrise.epochMillis }.key)
    }

    @Test
    fun countdownShowsSecondsAndKeepsTheLastPartialSecondVisible() {
        assertEquals("03:11:55", prayerCountdown(11_515_000))
        assertEquals("00:01:00", prayerCountdown(59_001))
        assertEquals("00:00:01", prayerCountdown(1))
        assertEquals("00:00:00", prayerCountdown(-1))
    }

    @Test
    fun compassCrossesNorthViaTheShortestAngle() {
        assertEquals(2.0, headingDifference(1.0, 359.0))
        assertEquals(-2.0, headingDifference(359.0, 1.0))
    }
}
