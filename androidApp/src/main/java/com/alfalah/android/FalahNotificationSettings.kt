package com.alfalah.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.alfalah.core.AppText

@Composable
internal fun FalahNotificationSettings(activity: MainActivity, text: AppText, modifier: Modifier) {
    var editingPrayer by rememberSaveable { mutableStateOf<String?>(null) }
    val preferences = activity.preferences
    LazyColumn(
        modifier,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.small,
                shadowElevation = 2.dp,
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(text.get("prayerAlerts"), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Switch(
                        checked = preferences.notifications && activity.notificationsAllowed,
                        onCheckedChange = activity::setNotifications,
                    )
                }
            }
        }
        if (preferences.notifications && !activity.notificationsAllowed) {
            item {
                FalahSettingsRow(text.get("systemSettings"), text.get("notificationPermission"), onClick = activity::openSystemSettings)
            }
        }
        if (preferences.notifications && !activity.exactAlarmsAllowed && activity.supportsExactAlarmSettings) {
            item { FalahSettingsRow(text.get("exactAlarms"), text.get("exactAlarmNote"), onClick = activity::openExactAlarmSettings) }
        }
        if (preferences.notifications && activity.notificationsAllowed) {
            item { DefaultPrayerSound(activity, text) }
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.small,
                    shadowElevation = 2.dp,
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 5.dp)) {
                        scheduledPrayers.forEachIndexed { index, prayer ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            val reminder = preferences.reminder(prayer)
                            val title = text.get(prayer)
                            val notification = reminder.mode != ReminderMode.Off
                            val sound = reminder.mode == ReminderMode.Sound
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.titleSmall)
                                    if (reminder.offsetMinutes != 0) {
                                        Text(
                                            text.reminderTime(reminder.offsetMinutes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                FilterChip(
                                    selected = notification,
                                    onClick = {
                                        val mode = if (notification) ReminderMode.Off else ReminderMode.Notification
                                        activity.saveReminder(prayer, reminder.copy(mode = mode))
                                    },
                                    label = { Text(text.get("notificationMode")) },
                                )
                                FilterChip(
                                    selected = sound,
                                    onClick = {
                                        val mode = if (sound) ReminderMode.Notification else ReminderMode.Sound
                                        activity.saveReminder(prayer, reminder.copy(mode = mode))
                                    },
                                    label = { Text(text.get("soundMode")) },
                                )
                                IconButton(onClick = { editingPrayer = prayer }) {
                                    Icon(painterResource(R.drawable.dr_icon_settings), "$title · ${text.get("settings")}")
                                }
                            }
                        }
                    }
                }
            }
        }
        debugNotificationSetting(activity, text)
    }

    editingPrayer?.let { prayer ->
        val reminder = preferences.reminder(prayer)
        val colors = MaterialTheme.colorScheme
        AlertDialog(
            onDismissRequest = { editingPrayer = null },
            containerColor = colors.surfaceContainerHigh,
            title = { Text(text.get(prayer)) },
            text = {
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(prayerReminderOffsets) { minutes ->
                        val selected = reminder.offsetMinutes == minutes
                        ChoiceRow(
                            text.reminderTime(minutes),
                            selected = selected,
                            containerColor = if (selected) colors.secondaryContainer else Color.Transparent,
                            contentColor = if (selected) colors.onSecondaryContainer else colors.onSurface,
                        ) {
                            activity.saveReminder(prayer, reminder.copy(offsetMinutes = minutes))
                            editingPrayer = null
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { editingPrayer = null }) { Text(text.get("close")) } },
        )
    }
}

private fun MainActivity.saveReminder(prayer: String, reminder: PrayerReminder) {
    updatePreferences(preferences.copy(reminders = preferences.reminders + (prayer to reminder)))
}
