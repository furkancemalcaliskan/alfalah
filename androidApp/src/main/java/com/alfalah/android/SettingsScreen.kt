package com.alfalah.android

import android.content.ClipData
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.alfalah.core.AppText
import com.alfalah.core.PrayerAdjustments
import kotlinx.coroutines.launch

private const val repositoryUrl = "https://github.com/furkancemalcaliskan/alfalah"
private const val privacyUrl = "$repositoryUrl/blob/main/PRIVACY.md"

private val methods = listOf("turkey", "world", "egypt", "makkah", "karachi", "northAmerica")

@Composable
internal fun SettingsScreen(
    activity: MainActivity,
    text: AppText,
    open: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = activity.preferences
    LazyColumn(
        modifier,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { FalahSectionLabel(text.get("appSettings")) }
        item {
            val language = languageOptions[settings.language].orEmpty().ifEmpty { text.get("system") }
            FalahSettingsRow(text.get("language"), language, R.drawable.dr_icon_language) { open("language") }
        }
        item { FalahSettingsRow(text.get("theme"), text.get(settings.theme), R.drawable.dr_icon_theme) { open("theme") } }
        item { FalahSectionLabel(text.get("prayerSettings")) }
        item {
            val notificationsOn = settings.notifications && activity.notificationsAllowed
            FalahSettingsRow(
                text.get("notifications"),
                text.get(if (notificationsOn) "notificationsOn" else "notificationsOff"),
                R.drawable.ic_prayer_alert,
            ) { open("notifications") }
        }
        item {
            FalahSettingsRow(text.get("location"), settings.location?.let { locationLabel(it, text) }, R.drawable.ic_kaaba) {
                open("location")
            }
        }
        item {
            FalahSettingsRow(text.get("calculation"), text.get(settings.calculationMethod), R.drawable.ic_mosque) { open("calculation") }
        }
        item { NotificationWidgetSetting(activity, text) }
        item { FalahSectionLabel("Al-Falah") }
        item { FalahSettingsRow(text.get("about"), icon = R.drawable.dr_icon_info) { open("about") } }
    }
}

@Composable
internal fun NotificationWidgetSetting(activity: MainActivity, text: AppText) {
    FalahSettingsSwitch(
        title = text.get("notificationWidget"),
        checked = activity.preferences.notificationWidget,
    ) { enabled ->
        activity.updatePreferences(activity.preferences.copy(notificationWidget = enabled))
    }
}

@Composable
internal fun SettingsDetail(
    page: String,
    activity: MainActivity,
    text: AppText,
    close: () -> Unit,
    open: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (page) {
        "language" -> {
            FalahLanguageSettings(activity, text)
            return
        }
        "theme" -> {
            FalahAppearanceSettings(activity, text)
            return
        }
        "location" -> {
            LocationPanel(activity, text, modifier, close)
            return
        }
        "notifications" -> {
            FalahNotificationSettings(activity, text, modifier)
            return
        }
    }
    val preferences = activity.preferences
    val update = activity::updatePreferences
    LazyColumn(
        modifier,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (page) {
            "calculation" -> {
                item { FalahSectionLabel(text.get("method")) }
                items(methods) { key ->
                    ChoiceRow(text.get(key), selected = preferences.calculationMethod == key) {
                        val current = activity.preferences
                        update(if (current.inTurkey) current.copy(turkeyMethodOverride = key) else current.copy(method = key))
                    }
                }
                item { Text(text.get("calculationNote"), Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall) }
                item {
                    val count = preferences.adjustments.count
                    FalahSettingsRow(
                        text.get("manualAdjustments"),
                        subtitle = if (count > 0) text.adjustmentSummary(count) else null,
                    ) { open("manualAdjustments") }
                }
            }
            "manualAdjustments" -> {
                item { Text(text.get("manualAdjustmentsHelp"), Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium) }
                items(scheduledPrayers) { prayer ->
                    val adjustments = preferences.adjustments
                    PrayerAdjustmentRow(text, prayer, adjustments.minutesFor(prayer), adjustments.limitMinutes) { delta ->
                        val current = activity.preferences
                        val offset = current.adjustments.minutesFor(prayer)
                        update(current.copy(adjustments = current.adjustments.withMinutes(prayer, offset + delta)))
                    }
                }
                item {
                    TextButton(
                        onClick = { update(activity.preferences.copy(adjustments = PrayerAdjustments())) },
                        enabled = preferences.adjustments.count > 0,
                    ) { Text(text.get("resetAdjustments")) }
                }
            }
            "about" -> {
                item {
                    val clipboard = LocalClipboard.current
                    val context = LocalContext.current
                    val scope = rememberCoroutineScope()
                    val version = BuildConfig.VERSION_NAME
                    val label = text.get("appVersion")
                    FalahSettingsRow(label, version, R.drawable.alfalah_brand, trailingIcon = R.drawable.icon_copy) {
                        scope.launch {
                            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, version)))
                            if (Build.VERSION.SDK_INT < 33) {
                                Toast.makeText(context, text.get("versionCopied"), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
                item {
                    val links = LocalUriHandler.current
                    FalahSettingsRow(text.get("sourceCode"), icon = R.drawable.ic_github_2) { links.openUri(repositoryUrl) }
                }
                item {
                    val links = LocalUriHandler.current
                    FalahSettingsRow(text.get("privacyPolicy"), icon = R.drawable.ic_lock_keyhole_closed) { links.openUri(privacyUrl) }
                }
            }
        }
    }
}

@Composable
private fun PrayerAdjustmentRow(text: AppText, prayer: String, minutes: Int, limit: Int, change: (Int) -> Unit) {
    val title = text.get(prayer)
    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.small) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            IconButton(
                onClick = { change(-1) },
                enabled = minutes > -limit,
                modifier = Modifier.semantics { contentDescription = "$title · ${text.get("decreaseAdjustment")}" },
            ) { Text("−", style = MaterialTheme.typography.titleLarge) }
            Text(text.adjustmentMinutes(minutes), Modifier.widthIn(min = 68.dp), textAlign = TextAlign.Center)
            IconButton(
                onClick = { change(1) },
                enabled = minutes < limit,
                modifier = Modifier.semantics { contentDescription = "$title · ${text.get("increaseAdjustment")}" },
            ) { Text("+", style = MaterialTheme.typography.titleLarge) }
        }
    }
}

@Composable
internal fun PermissionDialog(prompt: PermissionPrompt, activity: MainActivity, text: AppText) {
    AlertDialog(
        onDismissRequest = { activity.permissionPrompt = null },
        title = { Text(text.get(if (prompt.location) "location" else "notifications")) },
        text = { Text(text.get(if (prompt.location) "locationPermission" else "notificationPermission")) },
        confirmButton = {
            TextButton(onClick = { activity.continuePermission(prompt) }) {
                Text(text.get(if (prompt.openSettings) "systemSettings" else "continue"))
            }
        },
        dismissButton = {
            TextButton(onClick = { activity.permissionPrompt = null }) { Text(text.get("close")) }
        },
    )
}

@Composable
internal fun ChoiceRow(
    title: String,
    selected: Boolean,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    choose: () -> Unit,
) {
    Surface(color = containerColor, contentColor = contentColor) {
        Row(
            Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = choose)
                .padding(horizontal = 8.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(end = 12.dp))
            Text(title)
        }
    }
}
