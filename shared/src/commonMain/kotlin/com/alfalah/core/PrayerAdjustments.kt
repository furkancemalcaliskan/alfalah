package com.alfalah.core

private val adjustablePrayers = setOf("fajr", "sunrise", "dhuhr", "asr", "maghrib", "isha")

@ConsistentCopyVisibility
data class PrayerAdjustments private constructor(private val offsets: Map<String, Int>) {
    constructor() : this(emptyMap())

    val limitMinutes: Int get() = 60
    val count: Int get() = offsets.size

    fun minutesFor(prayer: String): Int = offsets[prayer] ?: 0

    fun withMinutes(prayer: String, minutes: Int): PrayerAdjustments {
        require(prayer in adjustablePrayers)
        val offset = minutes.coerceIn(-limitMinutes, limitMinutes)
        return PrayerAdjustments(if (offset == 0) offsets - prayer else offsets + (prayer to offset))
    }
}
