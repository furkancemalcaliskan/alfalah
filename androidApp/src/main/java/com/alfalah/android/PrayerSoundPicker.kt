package com.alfalah.android

import android.content.Context
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.alfalah.core.AppText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class SoundChoice(val uri: String?, val title: String)

@Composable
internal fun DefaultPrayerSound(activity: MainActivity, text: AppText) {
    var open by rememberSaveable { mutableStateOf(false) }
    val selectedUri = activity.preferences.prayerSoundUri
    val label by produceState(initialValue = text.get("soundSystemDefault"), selectedUri, text.language) {
        value = withContext(Dispatchers.IO) {
            selectedUri?.let { soundTitle(activity, Uri.parse(it)) } ?: text.get("soundSystemDefault")
        }
    }
    FalahSettingsRow(text.get("defaultSound"), label) { open = true }
    if (open) PrayerSoundSheet(activity, text, selectedUri, label) { open = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PrayerSoundSheet(
    activity: MainActivity,
    text: AppText,
    selectedUri: String?,
    selectedLabel: String,
    close: () -> Unit,
) {
    val deviceSounds by produceState<List<SoundChoice>?>(null, activity) {
        value = withContext(Dispatchers.IO) { deviceNotificationSounds(activity) }
    }
    var playing by remember { mutableStateOf<String?>(null) }
    var ringtone by remember { mutableStateOf<Ringtone?>(null) }
    var error by rememberSaveable { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun stopPreview() {
        ringtone?.stop()
        ringtone = null
        playing = null
    }

    fun choose(uri: String?) {
        stopPreview()
        val preferences = activity.preferences
        if (uri != null && ensurePrayerChannels(activity, text, uri) == PRAYER_SOUND_CHANNEL) {
            removeUnusedPrayerSounds(activity, preferences.prayerSoundUri)
            error = true
            return
        }
        activity.updatePreferences(preferences.copy(prayerSoundUri = uri))
        removeUnusedPrayerSounds(activity, uri)
        close()
    }

    val openDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importing = true
            error = false
            scope.launch {
                try {
                    val imported = withContext(Dispatchers.IO) {
                        importPrayerSound(activity, uri, soundTitle(activity, uri))
                    }
                    if (imported == null) error = true else choose(imported.toString())
                } finally {
                    importing = false
                }
            }
        }
    }

    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) stopPreview() }
        activity.lifecycle.addObserver(observer)
        onDispose {
            activity.lifecycle.removeObserver(observer)
            stopPreview()
        }
    }
    LaunchedEffect(ringtone) {
        val sound = ringtone ?: return@LaunchedEffect
        delay(350)
        while (sound.isPlaying) delay(250)
        if (ringtone === sound) stopPreview()
    }

    val choices = deviceSounds.orEmpty()
    val defaults = listOf(SoundChoice(null, text.get("soundSystemDefault")))
    val chosenFile = selectedUri?.takeUnless { uri -> choices.any { it.uri == uri } }
        ?.let { SoundChoice(it, selectedLabel) }
    ModalBottomSheet(
        onDismissRequest = close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Text(text.get("defaultSound"), Modifier.padding(horizontal = 20.dp, vertical = 8.dp), style = MaterialTheme.typography.titleLarge)
        LazyColumn(
            Modifier.fillMaxWidth().heightIn(max = 480.dp).selectableGroup(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            item {
                TextButton(onClick = {
                    stopPreview()
                    openDocument.launch(arrayOf("audio/*"))
                }, enabled = !importing) { Text(text.get("soundChooseFile")) }
                if (importing) CircularProgressIndicator(Modifier.padding(start = 16.dp))
                if (error) {
                    Text(text.get("soundUnavailable"), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
            items(defaults + listOfNotNull(chosenFile) + choices, key = { it.uri ?: "notification-system" }) { choice ->
                val selected = choice.uri == selectedUri
                val previewUri = choice.uri ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION).toString()
                Row(
                    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        Modifier.weight(1f).selectable(selected, enabled = !importing, role = Role.RadioButton) { choose(choice.uri) }
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected, onClick = null)
                        Text(choice.title, style = MaterialTheme.typography.bodyMedium)
                    }
                    IconButton(onClick = {
                        val wasPlaying = playing == previewUri
                        stopPreview()
                        if (!wasPlaying) {
                            val candidate = runCatching { RingtoneManager.getRingtone(activity, Uri.parse(previewUri)) }.getOrNull()
                            try {
                                candidate?.audioAttributes = prayerNotificationAudio
                                candidate?.play()
                                error = candidate == null
                                ringtone = candidate
                                playing = previewUri.takeIf { candidate != null }
                            } catch (_: SecurityException) {
                                error = true
                            } catch (_: IllegalStateException) {
                                error = true
                            }
                        }
                    }, enabled = !importing) {
                        val isPlaying = playing == previewUri
                        Icon(
                            painterResource(if (isPlaying) R.drawable.ic_sound_stop else R.drawable.ic_sound),
                            contentDescription = text.get(if (isPlaying) "stopSoundPreview" else "playSoundPreview"),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

private fun deviceNotificationSounds(context: Context): List<SoundChoice> = runCatching {
    val manager = RingtoneManager(context).apply { setType(RingtoneManager.TYPE_NOTIFICATION or RingtoneManager.TYPE_ALARM) }
    manager.cursor.use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                val uri = manager.getRingtoneUri(cursor.position)?.toString() ?: continue
                val title = cursor.getString(RingtoneManager.TITLE_COLUMN_INDEX) ?: continue
                add(SoundChoice(uri, title))
            }
        }.distinctBy { it.uri }
    }
}.getOrDefault(emptyList())

private fun soundTitle(context: Context, uri: Uri): String? {
    val displayName = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
    return displayName ?: runCatching { RingtoneManager.getRingtone(context, uri)?.getTitle(context) }.getOrNull()
}
