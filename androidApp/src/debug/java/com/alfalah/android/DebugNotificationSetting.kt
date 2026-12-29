package com.alfalah.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.alfalah.core.AppText

internal fun LazyListScope.debugNotificationSetting(activity: MainActivity, text: AppText) {
    item {
        var open by rememberSaveable { mutableStateOf(false) }
        var prayer by rememberSaveable { mutableStateOf(scheduledPrayers.first()) }
        var offset by rememberSaveable { mutableIntStateOf(activity.preferences.reminder(prayer).offsetMinutes) }
        var audible by rememberSaveable { mutableStateOf(activity.preferences.reminder(prayer).mode != ReminderMode.Notification) }

        FalahSettingsRow(text.get("notificationTest"), icon = R.drawable.ic_prayer_alert) { open = true }
        if (open) {
            AlertDialog(
                onDismissRequest = { open = false },
                title = { Text(text.get("notificationTest")) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(text.get("times"), style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            scheduledPrayers.forEach { key ->
                                FilterChip(
                                    selected = key == prayer,
                                    onClick = {
                                        prayer = key
                                        val reminder = activity.preferences.reminder(key)
                                        offset = reminder.offsetMinutes
                                        audible = reminder.mode != ReminderMode.Notification
                                    },
                                    label = { Text(text.get(key)) },
                                )
                            }
                        }
                        Text(text.get("notificationTiming"), style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            prayerReminderOffsets.forEach { minutes ->
                                FilterChip(
                                    selected = offset == minutes,
                                    onClick = { offset = minutes },
                                    label = { Text(text.reminderTime(minutes)) },
                                )
                            }
                        }
                        FalahSettingsSwitch(text.get("soundMode"), checked = audible) { audible = it }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        open = false
                        activity.sendTestNotification(PrayerNotificationTest(prayer, offset, audible))
                    }) { Text(text.get("notificationTest")) }
                },
                dismissButton = { TextButton(onClick = { open = false }) { Text(text.get("close")) } },
            )
        }
    }
}
