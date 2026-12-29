package com.alfalah.android

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Color
import android.os.Build
import android.os.SystemClock
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb
import com.alfalah.core.AppText
import com.alfalah.core.PrayerCalendar
import com.alfalah.core.PrayerTime
import java.time.LocalDate
import java.time.ZoneId

internal const val PRAYER_DISPLAY_REFRESH = "com.alfalah.android.REFRESH_WIDGET"
private const val TIMETABLE_CHANNEL = "prayer-timetable"
private const val TIMETABLE_NOTIFICATION = 36001
private const val HOUR_MILLIS = 3_600_000L

open class PrayerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refreshPrayerDisplays(context, FalahStore(context).read())
    }

    override fun onDisabled(context: Context) {
        refreshPrayerDisplays(context, FalahStore(context).read())
    }
}

class PrayerCountdownWidget : PrayerWidget()

private data class PrayerDisplay(
    val date: String,
    val refreshAt: Long,
    val times: Map<String, String>,
    val current: String?,
    val next: PrayerTime?,
)

private fun PrayerCalendar.display(now: Long): PrayerDisplay {
    val date = today(now)
    val midnight = LocalDate.parse(date).plusDays(1).atStartOfDay(ZoneId.of(location.zoneId)).toInstant().toEpochMilli()
    val timeline = neighboringTimes(date)
    val nextBoundary = timeline.firstOrNull { it.epochMillis > now }?.epochMillis ?: midnight
    return PrayerDisplay(
        date = date,
        refreshAt = minOf(nextBoundary, midnight),
        times = day(date).times.associate { it.key to it.time },
        current = timeline.lastOrNull { it.epochMillis <= now }?.key,
        next = timeline.firstOrNull { it.epochMillis > now && it.key != "sunrise" },
    )
}

private data class TimetableCell(val key: String, val root: Int, val label: Int, val value: Int)

private enum class TimetableSize(val dateHeight: Float, val prayerHeight: Float, val footerHeight: Float, val labelSize: Float) {
    Compact(13f, 12f, 12f, 11f),
    Medium(15f, 14f, 15f, 13f),
    Large(20f, 18f, 20f, 15f);

    val minimumHeight: Float get() = dateHeight + 2 * prayerHeight + footerHeight + 2f
}

private val cells = listOf(
    TimetableCell("fajr", R.id.timetable_fajr_cell, R.id.timetable_fajr_label, R.id.timetable_fajr_value),
    TimetableCell("sunrise", R.id.timetable_sunrise_cell, R.id.timetable_sunrise_label, R.id.timetable_sunrise_value),
    TimetableCell("dhuhr", R.id.timetable_dhuhr_cell, R.id.timetable_dhuhr_label, R.id.timetable_dhuhr_value),
    TimetableCell("asr", R.id.timetable_asr_cell, R.id.timetable_asr_label, R.id.timetable_asr_value),
    TimetableCell("maghrib", R.id.timetable_maghrib_cell, R.id.timetable_maghrib_label, R.id.timetable_maghrib_value),
    TimetableCell("isha", R.id.timetable_isha_cell, R.id.timetable_isha_label, R.id.timetable_isha_value),
)

internal fun refreshPrayerDisplays(context: Context, settings: FalahPreferences) {
    val appWidgets = AppWidgetManager.getInstance(context)
    val ids = appWidgets.getAppWidgetIds(ComponentName(context, PrayerWidget::class.java))
    val countdownIds = appWidgets.getAppWidgetIds(ComponentName(context, PrayerCountdownWidget::class.java))
    val manager = context.getSystemService(NotificationManager::class.java)
    val showNotification = settings.notificationWidget && canPostPrayerNotifications(context)
    val now = System.currentTimeMillis()
    val display = if (ids.isNotEmpty() || countdownIds.isNotEmpty() || showNotification) {
        settings.calendar()?.display(now)
    } else {
        null
    }
    val text = currentText(context, settings)
    val labels = WidgetLabels(context, text.language)
    val colors = falahColorScheme(context, settings)

    if (ids.isNotEmpty()) {
        appWidgets.updateAppWidget(ids, homeTimetable(context, display, text, now, labels, colors))
    }
    if (countdownIds.isNotEmpty()) {
        val remote = RemoteViews(context.packageName, R.layout.prayer_countdown_widget)
        remote.bindCountdownWidget(display, text, now, colors, labels)
        remote.setOnClickPendingIntent(R.id.widget_root, openApp(context))
        appWidgets.updateAppWidget(countdownIds, remote)
    }
    if (showNotification && display != null) {
        val systemNightMode = Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val systemColors = falahColorScheme(context, settings.copy(theme = "system"), systemNightMode == Configuration.UI_MODE_NIGHT_YES)
        postTimetable(context, manager, display, text, now, labels, systemColors.onSurface.toArgb(), systemColors.primary.toArgb())
    } else {
        manager.cancel(TIMETABLE_NOTIFICATION)
    }

    val alarms = context.getSystemService(AlarmManager::class.java)
    val operation = PendingIntent.getBroadcast(
        context,
        0,
        Intent(PRAYER_DISPLAY_REFRESH).setClass(context, PrayerAlarmReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE,
    )
    if (display == null) {
        alarms.cancel(operation)
    } else {
        val formatChange = if (countdownIds.isNotEmpty()) {
            display.next?.let { countdownFormatChange(it.epochMillis, now) }
        } else null
        val refreshAt = minOf(display.refreshAt, formatChange ?: Long.MAX_VALUE) + 250L
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC, refreshAt, operation)
                return
            } catch (_: SecurityException) {
                // Exact-alarm access can be revoked while refreshing the displays.
            }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC, refreshAt, operation)
    }
}

private fun homeTimetable(
    context: Context,
    display: PrayerDisplay?,
    text: AppText,
    now: Long,
    labels: WidgetLabels,
    colors: ColorScheme,
): RemoteViews {
    fun render(size: TimetableSize): RemoteViews {
        val remote = RemoteViews(context.packageName, R.layout.prayer_widget)
        val ink = colors.onSurface.toArgb()
        remote.setInt(R.id.widget_background, "setColorFilter", colors.surfaceContainer.toArgb())
        remote.setTextColor(R.id.timetable_countdown, ink)
        remote.setViewVisibility(R.id.widget_timetable, if (display == null) View.GONE else View.VISIBLE)
        remote.setViewVisibility(R.id.timetable_status, if (display == null) View.VISIBLE else View.GONE)
        if (display == null) {
            labels.bind(remote, R.id.timetable_status, text.get("chooseLocation"), ink, sizeSp = 14f)
        } else {
            remote.bindTimetable(display, text, now, labels, ink, colors.primary.toArgb(), size)
            if (Build.VERSION.SDK_INT >= 31 && size != TimetableSize.Compact) remote.resizeTimetable(size)
        }
        remote.setOnClickPendingIntent(R.id.widget_root, openApp(context))
        return remote
    }

    return if (Build.VERSION.SDK_INT >= 31 && display != null) {
        RemoteViews(TimetableSize.entries.associate { size -> SizeF(1f, size.minimumHeight) to render(size) })
    } else {
        render(TimetableSize.Compact)
    }
}

@SuppressLint("MissingPermission")
private fun postTimetable(
    context: Context,
    manager: NotificationManager,
    display: PrayerDisplay,
    text: AppText,
    now: Long,
    labels: WidgetLabels,
    ink: Int,
    activeInk: Int,
) {
    manager.createNotificationChannel(
        NotificationChannel(TIMETABLE_CHANNEL, text.get("notificationWidget"), NotificationManager.IMPORTANCE_LOW).apply {
            setSound(null, null)
            setShowBadge(false)
        },
    )
    val expanded = RemoteViews(context.packageName, R.layout.prayer_timetable)
    val size = if (Build.VERSION.SDK_INT >= 31) TimetableSize.Large else TimetableSize.Compact
    expanded.bindTimetable(display, text, now, labels, ink, activeInk, size)
    val collapsed = RemoteViews(context.packageName, R.layout.prayer_timetable_times)
    collapsed.bindPrayerTimes(display, text, labels, ink, activeInk, size.labelSize)
    if (Build.VERSION.SDK_INT >= 31) {
        expanded.resizeTimetable(size)
        collapsed.resizePrayerCells(size.prayerHeight)
    }
    val notification = Notification.Builder(context, TIMETABLE_CHANNEL)
        .setSmallIcon(R.drawable.alfalah_brand)
        .setContentTitle(text.get("times"))
        .setContentIntent(openApp(context))
        .setStyle(Notification.DecoratedCustomViewStyle())
        .setCustomContentView(collapsed)
        .setCustomBigContentView(expanded)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setShowWhen(false)
        .setLocalOnly(true)
        .build()
    try {
        manager.notify(TIMETABLE_NOTIFICATION, notification)
    } catch (_: SecurityException) {
        // Notification access can be revoked while the card is being updated.
    }
}

private fun RemoteViews.bindTimetable(
    display: PrayerDisplay,
    text: AppText,
    now: Long,
    labels: WidgetLabels,
    ink: Int,
    activeInk: Int,
    size: TimetableSize,
) {
    val dateSize = size.labelSize
    labels.bind(this, R.id.timetable_hijri, prayerDateLabel(display.date, text, hijri = true), ink, dateSize, maxWidthDp = 156)
    labels.bind(this, R.id.timetable_gregorian, prayerDateLabel(display.date, text), ink, dateSize, maxWidthDp = 156)
    bindPrayerTimes(display, text, labels, ink, activeInk, size.labelSize)

    val next = display.next
    val nextLabel = text.get(next?.key ?: "unavailable")
    labels.bind(this, R.id.timetable_next, nextLabel, ink, size.labelSize, WidgetFont.Medium)
    setViewVisibility(R.id.timetable_countdown, if (next == null) View.GONE else View.VISIBLE)
    val remaining = (next?.epochMillis?.minus(now) ?: 0L).coerceAtLeast(0L)
    setChronometer(R.id.timetable_countdown, SystemClock.elapsedRealtime() + remaining, null, next != null)
    setChronometerCountDown(R.id.timetable_countdown, true)
}

private fun RemoteViews.bindPrayerTimes(
    display: PrayerDisplay,
    text: AppText,
    labels: WidgetLabels,
    ink: Int,
    activeInk: Int,
    size: Float,
) {
    cells.forEach { cell ->
        val active = cell.key == display.current
        val label = text.get(cell.key)
        val time = display.times[cell.key] ?: "—"
        val color = if (active) activeInk else ink
        setInt(cell.root, "setBackgroundColor", Color.TRANSPARENT)
        labels.bind(
            this, cell.label, label, color, size, if (active) WidgetFont.Bold else WidgetFont.Regular,
            maxWidthDp = 56, description = if (active) "$label · ${text.get("currentPrayer")}" else label,
        )
        labels.bind(this, cell.value, time, color, size, if (active) WidgetFont.Bold else WidgetFont.Medium, maxWidthDp = 56)
    }
}

@RequiresApi(31)
private fun RemoteViews.resizePrayerCells(height: Float) {
    cells.forEach {
        setViewLayoutHeight(it.label, height, TypedValue.COMPLEX_UNIT_DIP)
        setViewLayoutHeight(it.value, height, TypedValue.COMPLEX_UNIT_DIP)
    }
}

@RequiresApi(31)
private fun RemoteViews.resizeTimetable(size: TimetableSize) {
    resizePrayerCells(size.prayerHeight)
    listOf(R.id.timetable_hijri, R.id.timetable_gregorian).forEach {
        setViewLayoutHeight(it, size.dateHeight, TypedValue.COMPLEX_UNIT_DIP)
    }
    listOf(R.id.timetable_next, R.id.timetable_countdown).forEach {
        setViewLayoutHeight(it, size.footerHeight, TypedValue.COMPLEX_UNIT_DIP)
    }
    setTextViewTextSize(R.id.timetable_countdown, TypedValue.COMPLEX_UNIT_SP, size.labelSize)
}

private fun RemoteViews.bindCountdownWidget(
    display: PrayerDisplay?, text: AppText, now: Long, colors: ColorScheme, labels: WidgetLabels,
) {
    setInt(R.id.widget_background, "setColorFilter", colors.primaryContainer.toArgb())
    val ink = colors.onPrimaryContainer.toArgb()
    setTextColor(R.id.countdown_widget_clock, ink)

    val next = display?.next
    val timerVisibility = if (next == null) View.GONE else View.VISIBLE
    setViewVisibility(R.id.countdown_widget_clock, timerVisibility)
    setViewVisibility(R.id.countdown_widget_prayer, timerVisibility)
    setViewVisibility(R.id.countdown_widget_label, if (display == null || next != null) View.VISIBLE else View.GONE)
    setViewVisibility(R.id.countdown_widget_date, if (display != null) View.VISIBLE else View.GONE)
    if (display == null || next != null) {
        val label = text.get(if (display == null) "chooseLocation" else "timeRemaining")
        labels.bind(this, R.id.countdown_widget_label, label, ink, 14f, WidgetFont.Medium)
    }
    if (display != null) {
        labels.bind(this, R.id.countdown_widget_date, prayerDateLabel(display.date, text, hijri = true), ink, 12f, WidgetFont.Medium)
    }

    if (next == null) {
        setChronometer(R.id.countdown_widget_clock, SystemClock.elapsedRealtime(), null, false)
        return
    }

    val remaining = (next.epochMillis - now).coerceAtLeast(0L)
    val format = when {
        remaining < HOUR_MILLIS -> "00:%s"
        remaining < 10 * HOUR_MILLIS -> "0%s"
        else -> null
    }
    labels.bind(this, R.id.countdown_widget_prayer, text.get(next.key) + " · " + next.time, ink, 17f, WidgetFont.Bold)
    setChronometer(R.id.countdown_widget_clock, SystemClock.elapsedRealtime() + remaining, format, true)
    setChronometerCountDown(R.id.countdown_widget_clock, true)
}

private fun countdownFormatChange(prayerAt: Long, now: Long): Long? {
    val remaining = prayerAt - now
    return when {
        remaining >= 10 * HOUR_MILLIS -> prayerAt - 10 * HOUR_MILLIS
        remaining >= HOUR_MILLIS -> prayerAt - HOUR_MILLIS
        else -> null
    }
}
