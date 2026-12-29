package com.alfalah.android

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.alfalah.core.AppText

@Composable
internal fun FalahPermissionSetup(activity: MainActivity, text: AppText) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = colors.surfaceContainer) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth().background(colors.background),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text.get("fixCommonIssues"), Modifier.semantics { heading() },
                            style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center,
                        )
                        Text(
                            text.get("setupReliability"), style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                item {
                    PermissionCard(
                        text.get("notifications"), text.get("notificationPermission"), activity.notificationsAllowed,
                        text, activity::grantSetupNotifications,
                    )
                }
                if (activity.supportsExactAlarmSettings) {
                    item {
                        PermissionCard(
                            text.get("exactAlarms"), text.get("exactAlarmNote"), activity.exactAlarmsAllowed,
                            text, activity::openExactAlarmSettings,
                        )
                    }
                }
                item {
                    PermissionCard(
                        text.get("batteryOptimization"), text.get("batteryOptimizationHelp"),
                        activity.batteryUnrestricted, text, activity::openBatterySettings,
                    )
                }
                item { NotificationWidgetSetting(activity, text) }
            }
            Surface(color = colors.surfaceContainer, shadowElevation = 8.dp) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Button(
                        onClick = { activity.updatePreferences(activity.preferences.copy(reliabilitySetupComplete = true)) },
                        enabled = activity.notificationsAllowed && activity.exactAlarmsAllowed,
                        shape = CircleShape, contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                    ) {
                        Text(text.get(if (activity.preferences.setupComplete) "setupStart" else "setupNext"))
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    description: String,
    granted: Boolean,
    text: AppText,
    request: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        shadowElevation = 2.dp,
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodyMedium)
            if (granted) {
                Text(
                    text.get("accessGranted"),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                )
            } else {
                Button(onClick = request, modifier = Modifier.align(Alignment.End)) {
                    Text(text.get("allowAccess"))
                }
            }
        }
    }
}
