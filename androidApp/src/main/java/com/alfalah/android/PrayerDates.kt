package com.alfalah.android

import android.icu.text.DateTimePatternGenerator
import android.icu.text.SimpleDateFormat
import android.icu.util.TimeZone
import android.icu.util.ULocale
import com.alfalah.core.AppText
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date

internal fun prayerDateLabel(
    date: String,
    text: AppText,
    monthly: Boolean = false,
    hijri: Boolean = false,
): String {
    val gregorian = ULocale.Builder().setLanguageTag(text.language)
        .setUnicodeLocaleKeyword("ca", "gregory")
        .build()
    val calendarLocale = if (hijri) {
        ULocale.Builder().setLocale(gregorian).setUnicodeLocaleKeyword("ca", "islamic-umalqura").build()
    } else {
        gregorian
    }
    val fields = if (monthly) "yMMMM" else "yMMMMd"
    val pattern = DateTimePatternGenerator.getInstance(gregorian).getBestPattern(fields)
    val formatter = SimpleDateFormat(pattern, calendarLocale).apply { timeZone = TimeZone.getTimeZone("UTC") }
    val instant = Date.from(LocalDate.parse(date).atStartOfDay().toInstant(ZoneOffset.UTC))
    val dateLabel = formatter.format(instant)
    if (monthly) return dateLabel
    if (hijri) return text.get("hijriDate") + " " + dateLabel

    formatter.applyPattern("EEEE")
    val weekday = formatter.format(instant)
    val separator = if (gregorian.language == "ar") "، " else ", "
    return dateLabel + separator + weekday
}
