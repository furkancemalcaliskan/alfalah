package com.alfalah.android

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alfalah.core.AppText
import com.alfalah.core.PrayerCalendar
import com.alfalah.core.PrayerDay
import com.alfalah.core.PrayerLocation
import com.alfalah.core.PrayerTime
import com.alfalah.core.movePrayerDate
import com.alfalah.core.prayerCountdown

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PrayerScreen(
    calendar: PrayerCalendar?,
    now: Long,
    text: AppText,
    monthly: Boolean,
    date: String?,
    openDay: (String) -> Unit,
    openCalculation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (calendar == null || date == null) {
        Text(
            text.get("locationHelp"),
            modifier.padding(24.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
        )
        return
    }

    val today = calendar.today(now)
    val day = remember(calendar, date, monthly) { if (monthly) null else calendar.day(date) }
    val month = remember(calendar, date, monthly) { if (monthly) calendar.month(date) else emptyList() }
    val warningDate = remember(calendar, today) { calendar.firstUnavailableDate(today, days = 30) }
    val timeline = remember(calendar, today) { calendar.neighboringTimes(today) }
    val next = timeline.firstOrNull { it.epochMillis > now && it.key != "sunrise" }
    val current = timeline.lastOrNull { it.epochMillis <= now }?.key

    val listState = rememberLazyListState()
    val monthKey = if (monthly) date.take(7) else null
    LaunchedEffect(monthKey) {
        if (monthKey != null) listState.scrollToItem(0)
    }
    LazyColumn(modifier, state = listState, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (monthly) stickyHeader { MonthlyRow(null, today, text) }
        if (warningDate != null) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Column(Modifier.padding(start = 16.dp, top = 12.dp, end = 8.dp)) {
                        Text(text.unavailablePrayerDate(prayerDateLabel(warningDate, text)), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = openCalculation, modifier = Modifier.align(Alignment.End)) {
                            Text(text.get("calculation"), color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }
            }
        }
        if (day != null) {
            item {
                NextPrayerCard(
                    day.date, next.takeIf { day.date == today }, now, text,
                    Modifier.padding(horizontal = 16.dp).padding(top = 12.dp),
                )
            }
            item {
                DailyTimes(day, current.takeIf { day.date == today }, text, Modifier.padding(horizontal = 16.dp))
            }
            if (day.date != today) {
                item {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                        FilledTonalButton(onClick = {
                            listState.requestScrollToItem(0)
                            openDay(today)
                        }) {
                            Text(text.get("returnToday"))
                        }
                    }
                }
            }
        } else {
            items(month, key = { it.date }) { entry ->
                MonthlyRow(entry, today, text, current = current) { openDay(entry.date) }
            }
        }
        item { Box(Modifier.padding(bottom = 12.dp)) }
    }
}

@Composable
internal fun PrayerDateControls(
    date: String,
    today: String,
    monthly: Boolean,
    text: AppText,
    select: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = remember(date, monthly, text.language) {
        prayerDateLabel(date, text, monthly = monthly)
    }
    val todaySelected = if (monthly) date.take(7) == today.take(7) else date == today
    val selectedYear = date.substring(0, 4).toInt()
    val todayYear = today.substring(0, 4).toInt()
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = { select(movePrayerDate(date, -1, monthly)) },
            enabled = selectedYear > todayYear - 5,
        ) { Icon(painterResource(R.drawable.ic_chevron_left), text.get("previous")) }
        if (todaySelected) {
            Text(label, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        } else {
            TextButton(
                onClick = { select(today) },
                modifier = Modifier.weight(1f).semantics { contentDescription = label + " · " + text.get("today") },
            ) { Text(label, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium) }
        }
        IconButton(
            onClick = { select(movePrayerDate(date, 1, monthly)) },
            enabled = selectedYear < todayYear + 5,
        ) { Icon(painterResource(R.drawable.ic_chevron_right), text.get("next")) }
    }
}

@Composable
private fun NextPrayerCard(date: String, time: PrayerTime?, now: Long, text: AppText, modifier: Modifier) {
    val hijriDate = remember(date, text.language) { prayerDateLabel(date, text, hijri = true) }
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier.fillMaxWidth().heightIn(min = if (time == null) 64.dp else 208.dp),
        shape = RoundedCornerShape(24.dp),
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
    ) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (time != null) {
                Text(text.get("timeRemaining"), style = MaterialTheme.typography.labelMedium)
                BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val fontScale = LocalDensity.current.fontScale
                    val timerSize = (maxWidth.value / (4.7f * fontScale)).coerceIn(24f, 56f).sp
                    Text(
                        prayerCountdown(time.epochMillis - now),
                        style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                        fontSize = timerSize,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                    )
                }
                Text(text.get(time.key) + " · " + time.time, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            }
            Text(hijriDate, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun DailyTimes(day: PrayerDay, current: String?, text: AppText, modifier: Modifier) {
    if (day.times.isEmpty()) {
        Text(text.get("unavailable"), modifier.padding(vertical = 16.dp))
        return
    }
    val colors = MaterialTheme.colorScheme
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = colors.surface)) {
        day.times.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant)
            val highlight = item.key == current
            Surface(
                modifier = Modifier.semantics { selected = highlight },
                color = if (highlight) colors.secondaryContainer else colors.surface,
                contentColor = if (highlight) colors.onSecondaryContainer else colors.onSurface,
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 15.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val currentLabelStyle = MaterialTheme.typography.labelSmall.toSpanStyle()
                    Text(
                        buildAnnotatedString {
                            append(text.get(item.key))
                            if (highlight) {
                                append("  ")
                                withStyle(currentLabelStyle) { append(text.get("currentPrayer")) }
                            }
                        },
                        Modifier.weight(1f),
                        fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
                    )
                    Text(item.time, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun MonthlyRow(
    day: PrayerDay?,
    today: String,
    text: AppText,
    current: String? = null,
    openDay: (() -> Unit)? = null,
) {
    val highlighted = day?.date == today
    val colors = MaterialTheme.colorScheme
    val color = when {
        highlighted -> colors.secondaryContainer
        day == null -> colors.surfaceContainerHigh
        else -> colors.surface
    }
    val activeColumn = if (highlighted) scheduledPrayers.indexOf(current) + 1 else 0
    val content: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            val labels = listOf(day?.date?.substringAfterLast('-') ?: text.get("date")) + scheduledPrayers.map { key ->
                if (day == null) text.get(key) else day.times.firstOrNull { it.key == key }?.time ?: "—"
            }
            labels.forEachIndexed { index, value ->
                val active = index > 0 && index == activeColumn && value != "—"
                Text(
                    value,
                    Modifier.weight(1f).clip(RoundedCornerShape(6.dp))
                        .background(if (active) colors.primary else Color.Transparent)
                        .padding(vertical = 3.dp)
                        .semantics { if (active) selected = true },
                    textAlign = TextAlign.Center,
                    fontWeight = if (highlighted || day == null) FontWeight.SemiBold else FontWeight.Normal,
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        active -> colors.onPrimary
                        highlighted -> colors.onSecondaryContainer
                        else -> colors.onSurface
                    },
                )
            }
        }
    }
    if (openDay == null) Surface(color = color, content = content)
    else Surface(onClick = openDay, color = color, content = content)
}

@Composable
internal fun PrayerLocationButton(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(painterResource(R.drawable.ic_location), null, Modifier.size(18.dp))
            Text(label, textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun LocationRequired(text: AppText, onClick: () -> Unit, modifier: Modifier) {
    Box(modifier.padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text.get("locationHelp"), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
            PrayerLocationButton(text.get("chooseLocation"), onClick)
        }
    }
}

internal fun locationLabel(location: PrayerLocation, text: AppText): String =
    when (location.name) {
        "" -> text.get("deviceLocation")
        "coordinates" -> text.get("deviceLocation")
        else -> location.name
    }
