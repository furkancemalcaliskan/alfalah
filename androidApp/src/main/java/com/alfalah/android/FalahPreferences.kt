package com.alfalah.android

import android.content.Context
import com.alfalah.core.PrayerAdjustments
import com.alfalah.core.PrayerCalendar
import com.alfalah.core.PrayerLocation
import com.alfalah.core.appLanguage
import com.alfalah.core.isTurkeyLocation
import com.alfalah.core.selectedPrayerMethod

internal val scheduledPrayers = listOf("fajr", "sunrise", "dhuhr", "asr", "maghrib", "isha")
internal val prayerReminderOffsets = listOf(-30, -15, -10, -5, 0, 5, 10, 15, 30)

internal enum class ReminderMode { Off, Notification, Sound }

internal data class PrayerReminder(val mode: ReminderMode, val offsetMinutes: Int = 0)

private fun defaultPrayerReminder(prayer: String): PrayerReminder =
    PrayerReminder(if (prayer == "sunrise") ReminderMode.Off else ReminderMode.Sound)

internal data class FalahPreferences(
    val language: String = "system",
    val theme: String = "system",
    val accent: String = "themeDefault",
    val dynamicColors: Boolean = false,
    val location: PrayerLocation? = null,
    val useDeviceLocation: Boolean = false,
    val country: String? = null,
    val cityId: String? = null,
    val districtId: String? = null,
    val district: String? = null,
    val method: String = "world",
    val turkeyMethodOverride: String? = null,
    val adjustments: PrayerAdjustments = PrayerAdjustments(),
    val prayerSoundUri: String? = null,
    val notifications: Boolean = true,
    val reminders: Map<String, PrayerReminder> = scheduledPrayers.associateWith(::defaultPrayerReminder),
    val notificationWidget: Boolean = true,
    val setupComplete: Boolean = false,
    val reliabilitySetupComplete: Boolean = false,
) {
    fun languageCode(systemLanguage: String): String = appLanguage(language, systemLanguage)

    fun reminder(prayer: String): PrayerReminder = reminders[prayer] ?: defaultPrayerReminder(prayer)

    val inTurkey: Boolean
        get() = location != null && isTurkeyLocation(country, location.zoneId)

    val calculationMethod: String
        get() = selectedPrayerMethod(inTurkey, method, turkeyMethodOverride)

    fun calendar(): PrayerCalendar? = location?.let { PrayerCalendar(it, calculationMethod, adjustments) }
}

internal class FalahStore(context: Context) {
    private val preferences = context.getSharedPreferences("al-falah", Context.MODE_PRIVATE)

    fun read(): FalahPreferences {
        val location = runCatching {
            val latitude = preferences.getString("latitude", null)?.toDoubleOrNull() ?: return@runCatching null
            val longitude = preferences.getString("longitude", null)?.toDoubleOrNull() ?: return@runCatching null
            val zoneId = preferences.getString("zone", null) ?: return@runCatching null
            PrayerLocation(preferences.getString("city", "").orEmpty(), latitude, longitude, zoneId)
        }.getOrNull()
        val legacyOffset = -preferences.getInt("leadMinutes", 0).coerceIn(0, 30)
        return FalahPreferences(
            language = preferences.getString("language", "system") ?: "system",
            theme = preferences.getString("theme", "system") ?: "system",
            accent = when (val saved = preferences.getString("accent", null)) {
                null -> "themeDefault"
                "themeGreen" -> "themeEmerald"
                else -> saved
            },
            dynamicColors = preferences.getBoolean("dynamicColors", false),
            location = location,
            useDeviceLocation = preferences.getBoolean("useDeviceLocation", location?.name == ""),
            country = preferences.getString("country", null),
            cityId = preferences.getString("cityId", null),
            districtId = preferences.getString("districtId", null),
            district = preferences.getString("district", null),
            method = preferences.getString("method", "world") ?: "world",
            turkeyMethodOverride = preferences.getString("turkeyMethodOverride", null),
            adjustments = scheduledPrayers.fold(PrayerAdjustments()) { adjustments, prayer ->
                adjustments.withMinutes(prayer, preferences.getInt("adjustment.$prayer", 0))
            },
            prayerSoundUri = preferences.getString("prayerSoundUri", null),
            notifications = preferences.getBoolean("notifications", true),
            reminders = scheduledPrayers.associateWith { key ->
                val default = defaultPrayerReminder(key)
                val mode = ReminderMode.entries.firstOrNull { it.name == preferences.getString("alert.$key.mode", null) }
                    ?: default.mode
                PrayerReminder(mode, preferences.getInt("alert.$key.offset", legacyOffset).coerceIn(-30, 30))
            },
            notificationWidget = preferences.getBoolean("notificationWidget", true),
            setupComplete = preferences.getBoolean("setupComplete", false),
            reliabilitySetupComplete = preferences.getBoolean("reliabilitySetupComplete", false),
        )
    }

    fun save(value: FalahPreferences) {
        val edit = preferences.edit()
            .putString("language", value.language)
            .putString("theme", value.theme)
            .putString("accent", value.accent)
            .putBoolean("dynamicColors", value.dynamicColors)
            .putString("city", value.location?.name)
            .putBoolean("useDeviceLocation", value.useDeviceLocation)
            .putString("country", value.country)
            .putString("cityId", value.cityId)
            .putString("districtId", value.districtId)
            .putString("district", value.district)
            .putString("latitude", value.location?.latitude?.toString())
            .putString("longitude", value.location?.longitude?.toString())
            .putString("zone", value.location?.zoneId)
            .putString("method", value.method)
            .putString("turkeyMethodOverride", value.turkeyMethodOverride)
            .putString("prayerSoundUri", value.prayerSoundUri)
            .putBoolean("notifications", value.notifications)
            .putBoolean("notificationWidget", value.notificationWidget)
            .putBoolean("setupComplete", value.setupComplete)
            .putBoolean("reliabilitySetupComplete", value.reliabilitySetupComplete)
        scheduledPrayers.forEach { key ->
            val reminder = value.reminder(key)
            edit.putString("alert.$key.mode", reminder.mode.name)
                .putInt("alert.$key.offset", reminder.offsetMinutes)
                .putInt("adjustment.$key", value.adjustments.minutesFor(key))
        }
        edit.apply()
    }
}
