package com.alfalah.android

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import com.alfalah.core.AppText
import com.alfalah.core.PrayerTime
import java.security.MessageDigest
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val ALERT = "com.alfalah.android.PRAYER_ALERT"
internal const val PRAYER_SOUND_CHANNEL = "prayer-reminders"
private const val QUIET_CHANNEL = "prayer-notifications"
internal val prayerNotificationAudio = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build()

internal fun canPostPrayerNotifications(context: Context): Boolean =
    (Build.VERSION.SDK_INT < 33 ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
        context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

internal fun refreshPrayerServices(context: Context) {
    val settings = FalahStore(context).read()
    scheduleAlerts(context, settings)
    refreshPrayerDisplays(context, settings)
}

private fun pendingAlarm(
    context: Context,
    action: String,
    intent: Intent = Intent(action),
    requestCode: Int = 0,
): PendingIntent =
    PendingIntent.getBroadcast(
        context, requestCode, intent.setClass(context, PrayerAlarmReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

private data class PlannedPrayerAlert(val prayer: PrayerTime, val offsetMinutes: Int) {
    val triggerAt: Long get() = prayer.epochMillis + offsetMinutes * 60_000L
}

private fun FalahPreferences.nextPrayerAlerts(now: Long): Map<String, PlannedPrayerAlert> {
    if (!notifications) return emptyMap()
    val times = calendar()?.upcomingTimes(
        now - prayerReminderOffsets.max() * 60_000L, days = 5, includeSunrise = true,
    ) ?: return emptyMap()

    return scheduledPrayers.mapNotNull { prayer ->
        val reminder = reminder(prayer)
        if (reminder.mode == ReminderMode.Off) return@mapNotNull null
        val offset = reminder.offsetMinutes * 60_000L
        val time = times.firstOrNull { it.key == prayer && it.epochMillis + offset > now }
        time?.let { prayer to PlannedPrayerAlert(it, reminder.offsetMinutes) }
    }.toMap()
}

private fun scheduleAlerts(context: Context, settings: FalahPreferences, deliveredPrayer: String? = null) {
    val alarms = context.getSystemService(AlarmManager::class.java)
    val now = System.currentTimeMillis()
    val alerts = if (canPostPrayerNotifications(context)) settings.nextPrayerAlerts(now) else emptyMap()
    if (deliveredPrayer == null) {
        // Versions with one global reminder used request code zero.
        alarms.cancel(pendingAlarm(context, ALERT))
    }
    val prayers = if (deliveredPrayer == null) scheduledPrayers else listOf(deliveredPrayer)
    for (prayer in prayers) {
        val requestCode = prayer.hashCode()
        val next = alerts[prayer]
        if (next == null) {
            alarms.cancel(pendingAlarm(context, ALERT, requestCode = requestCode))
            continue
        }
        val trigger = next.triggerAt
        val intent = Intent(ALERT).putExtra("prayer", prayer).putExtra("time", next.prayer.time)
            .putExtra("prayerAt", next.prayer.epochMillis).putExtra("triggerAt", trigger)
        val operation = pendingAlarm(context, ALERT, intent, requestCode)
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, operation)
                continue
            } catch (_: SecurityException) {
                // Access can be revoked between checking and scheduling the alarm.
            }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, operation)
    }
}

class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val settings = FalahStore(context).read()
        when (intent.action) {
            ALERT -> {
                val key = intent.getStringExtra("prayer")?.takeIf { it in scheduledPrayers } ?: return
                val pending = goAsync()
                CoroutineScope(Dispatchers.Main.immediate).launch {
                    try {
                        val unavailableSound = if (settings.reminder(key).mode == ReminderMode.Sound) {
                            unavailableLegacyPrayerSound(context, settings.prayerSoundUri)
                        } else null
                        val current = FalahStore(context).read()
                        scheduleAlerts(context, current, deliveredPrayer = key)
                        showAlert(context, intent, current, key, unavailableSound)
                        refreshPrayerDisplays(context, current)
                    } finally {
                        pending.finish()
                    }
                }
                return
            }
            PRAYER_DISPLAY_REFRESH -> Unit
            else -> scheduleAlerts(context, settings)
        }
        refreshPrayerDisplays(context, settings)
    }
}

private fun showAlert(
    context: Context, intent: Intent, settings: FalahPreferences, key: String, unavailableSound: String?,
) {
    val now = System.currentTimeMillis()
    val at = intent.getLongExtra("prayerAt", 0)
    val trigger = intent.getLongExtra("triggerAt", 0)
    val reminder = settings.reminder(key)
    if (!settings.notifications || reminder.mode == ReminderMode.Off || !canPostPrayerNotifications(context)) return
    if (now < trigger || now > trigger + 15 * 60_000L || trigger != at + reminder.offsetMinutes * 60_000L) return
    val stillScheduled = settings.calendar()?.upcomingTimes(at - 1, days = 2, includeSunrise = true)
        ?.any { it.key == key && it.epochMillis == at } == true
    if (!stillScheduled) return

    val text = currentText(context, settings)
    val offsetAtDelivery = if (reminder.offsetMinutes == 0) 0 else Math.floorDiv(now - at, 60_000L).toInt()
    postPrayerNotification(
        context, text, reminder.mode == ReminderMode.Sound, settings.prayerSoundUri,
        key.hashCode(), text.get(key), text.prayerNotificationBody(intent.getStringExtra("time"), offsetAtDelivery),
        unavailableSound,
    )
}

internal data class PrayerNotificationTest(val prayer: String, val offsetMinutes: Int, val audible: Boolean)

internal suspend fun postDebugPrayerNotification(context: Context, settings: FalahPreferences, test: PrayerNotificationTest) {
    if (!BuildConfig.DEBUG) return
    val text = currentText(context, settings)
    val now = System.currentTimeMillis()
    val time = settings.calendar()?.let { calendar ->
        calendar.day(calendar.today(now)).times.firstOrNull { it.key == test.prayer }?.time
    } ?: LocalTime.now().minusMinutes(test.offsetMinutes.toLong()).format(DateTimeFormatter.ofPattern("HH:mm"))

    postPrayerNotification(
        context, text, test.audible, settings.prayerSoundUri, Int.MAX_VALUE,
        text.get(test.prayer), text.prayerNotificationBody(time, test.offsetMinutes),
        if (test.audible) unavailableLegacyPrayerSound(context, settings.prayerSoundUri) else null,
    )
}

internal fun ensurePrayerChannels(
    context: Context, text: AppText, prayerSoundUri: String?, unavailableSound: String? = null,
): String {
    val manager = context.getSystemService(NotificationManager::class.java)
    if (manager.getNotificationChannel("fajr-reminders") != null) {
        manager.deleteNotificationChannel("fajr-reminders")
    }
    val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    manager.createNotificationChannels(
        listOf(
            NotificationChannel(PRAYER_SOUND_CHANNEL, text.get("defaultSound"), NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(sound, prayerNotificationAudio)
            },
            NotificationChannel(QUIET_CHANNEL, text.get("silentAlerts"), NotificationManager.IMPORTANCE_LOW).apply {
                setSound(null, null)
            },
        ),
    )
    if (prayerSoundUri == null) return PRAYER_SOUND_CHANNEL

    // Android locks a channel's sound after creation, so each selection uses a stable channel ID.
    val digest = MessageDigest.getInstance("SHA-256").digest(prayerSoundUri.toByteArray(Charsets.UTF_8))
    val channelId = digest.take(12).joinToString(prefix = "prayer-sound-", separator = "") {
        (it.toInt() and 0xff).toString(16).padStart(2, '0')
    }
    val selected = Uri.parse(prayerSoundUri)
    val missing = prayerSoundUri == unavailableSound || isMissingImportedPrayerSound(context, selected)
    val existing = manager.getNotificationChannel(channelId)
    if (existing != null) {
        // A silent, blocked, or user-customized channel remains under the user's control.
        if (existing.importance < NotificationManager.IMPORTANCE_DEFAULT || existing.sound != selected) return channelId
        return if (missing) PRAYER_SOUND_CHANNEL else channelId
    }
    if (missing) return PRAYER_SOUND_CHANNEL

    val importance = manager.getNotificationChannel(PRAYER_SOUND_CHANNEL)?.importance ?: NotificationManager.IMPORTANCE_HIGH
    val custom = NotificationChannel(channelId, text.get("defaultSound"), importance).apply {
        setSound(selected, prayerNotificationAudio)
    }
    return try {
        manager.createNotificationChannel(custom)
        // Android may replace a sound URI that it cannot share without throwing.
        if (manager.getNotificationChannel(channelId)?.sound == selected) channelId else PRAYER_SOUND_CHANNEL
    } catch (_: SecurityException) {
        PRAYER_SOUND_CHANNEL
    } catch (_: IllegalArgumentException) {
        PRAYER_SOUND_CHANNEL
    }
}

@SuppressLint("MissingPermission")
private fun postPrayerNotification(
    context: Context, text: AppText, audible: Boolean, sound: String?, id: Int, title: String, body: String?,
    unavailableSound: String?,
) {
    if (!canPostPrayerNotifications(context)) return
    val soundChannel = ensurePrayerChannels(context, text, sound.takeIf { audible }, unavailableSound)
    val channel = if (audible) soundChannel else QUIET_CHANNEL
    val manager = context.getSystemService(NotificationManager::class.java)
    val notification = Notification.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_prayer_alert)
        .setContentTitle(title)
        .setContentText(body)
        .setContentIntent(openApp(context))
        .setAutoCancel(true)
        .setCategory(Notification.CATEGORY_REMINDER)
        .build()
    try {
        manager.notify(id, notification)
    } catch (_: SecurityException) {
        // Notification permission can be revoked while preparing the alert.
    }
}

internal fun currentText(context: Context, settings: FalahPreferences): AppText =
    AppText(settings.languageCode(context.resources.configuration.locales[0].language))

internal fun openApp(context: Context): PendingIntent =
    PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
