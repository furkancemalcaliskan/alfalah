package com.alfalah.android

import androidx.compose.foundation.background
import android.os.Build
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.alfalah.core.AppText
import java.util.Locale

internal val languageOptions = linkedMapOf("system" to "", "tr" to "Türkçe", "en" to "English", "ar" to "العربية")

@Composable
internal fun FalahLanguageSettings(activity: MainActivity, text: AppText) {
    var query by rememberSaveable { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme
    val locale = Locale.forLanguageTag(text.language)
    val matching = languageOptions.map { (code, native) ->
        val label = if (code == "system") text.get("system") else {
            Locale.forLanguageTag(code).getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }
        }
        Triple(code, label, native)
    }.filter { (code, title, native) ->
        val value = query.trim()
        code.contains(value, ignoreCase = true) || title.contains(value, ignoreCase = true) ||
            native.contains(value, ignoreCase = true)
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        FalahSearch(
            query, { query = it }, text.get("languageSearch"), text.get("clearSearch"),
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LazyColumn(
            Modifier.weight(1f).selectableGroup(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(matching, key = { it.first }) { (code, title, native) ->
                val selected = activity.preferences.language == code
                val color = if (selected) colors.primary else colors.onSurface
                Row(
                    Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) {
                        activity.updatePreferences(activity.preferences.copy(language = code))
                    }.padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected, onClick = null, modifier = Modifier.size(20.dp),
                        colors = RadioButtonDefaults.colors(
                            selectedColor = colors.primary,
                            unselectedColor = colors.onSurfaceVariant.copy(alpha = 0.4f),
                        ),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(title, style = MaterialTheme.typography.labelLarge, color = color)
                        if (native.isNotEmpty() && native != title) {
                            Text(native, style = MaterialTheme.typography.bodyMedium, color = color.copy(alpha = 0.7f))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FalahAppearanceSettings(activity: MainActivity, text: AppText) {
    var choosingMode by rememberSaveable { mutableStateOf(false) }
    val preferences = activity.preferences
    val theme = preferences.theme
    val dark = useDarkAppearance(theme, isSystemInDarkTheme())
    val supportsDynamic = Build.VERSION.SDK_INT >= 31
    LazyColumn(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 16.dp),
    ) {
        item { FalahSettingsRow(text.get("themeMode"), text.get(theme)) { choosingMode = true } }
        if (supportsDynamic) {
            item {
                FalahSettingsSwitch(
                    title = text.get("themeDynamic"),
                    subtitle = text.get("themeDynamicHelp"),
                    checked = preferences.dynamicColors,
                ) { enabled ->
                    activity.updatePreferences(activity.preferences.copy(dynamicColors = enabled))
                }
            }
        }
        if (!supportsDynamic || !preferences.dynamicColors) {
            item { FalahSectionLabel(text.get("themeColors")) }
            item {
                LazyRow(
                    state = rememberLazyListState(appPaletteKeys.indexOf(preferences.accent).coerceAtLeast(0)),
                    modifier = Modifier.selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(appPaletteKeys, key = { it }) { accent ->
                        val colors = appPalette(accent, dark)
                        val selected = accent == preferences.accent
                        val shape = MaterialTheme.shapes.medium
                        Box(
                            Modifier.width(132.dp).height(100.dp).clip(shape)
                                .selectable(selected, role = Role.RadioButton) {
                                    activity.updatePreferences(activity.preferences.copy(accent = accent))
                                }.border(2.dp, colors.primary.copy(alpha = if (selected) 1f else 0.2f), shape)
                                .background(
                                    if (selected) colors.primary.copy(alpha = 0.2f).compositeOver(colors.surface)
                                    else colors.surface,
                                ).padding(15.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text.get(accent), color = if (selected) colors.onSurface else colors.primary,
                                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
    if (choosingMode) {
        val colors = MaterialTheme.colorScheme
        ModalBottomSheet(
            onDismissRequest = { choosingMode = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surface, contentColor = colors.onSurface,
        ) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.dr_icon_theme), null)
                    Text(text.get("theme"), style = MaterialTheme.typography.titleMedium)
                }
                Column(Modifier.padding(12.dp).selectableGroup()) {
                    listOf("system", "dark", "light").forEach { mode ->
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                                .selectable(theme == mode, role = Role.RadioButton) {
                                    activity.updatePreferences(activity.preferences.copy(theme = mode))
                                    choosingMode = false
                                }.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(text.get(mode), style = MaterialTheme.typography.titleSmall)
                                val description = when (mode) {
                                    "system" -> "themeSystemDescription"
                                    "dark" -> "themeDarkDescription"
                                    else -> null
                                }
                                description?.let {
                                    Text(text.get(it), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                                }
                            }
                            RadioButton(theme == mode, onClick = null, modifier = Modifier.padding(start = 16.dp).size(24.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun FalahSectionLabel(title: String) {
    Text(
        title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 10.dp),
    )
}

@Composable
internal fun FalahSettingsSwitch(
    title: String,
    checked: Boolean,
    subtitle: String? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val textStyle = LineHeightStyle.Default.copy(
        mode = LineHeightStyle.Mode.Tight,
        alignment = LineHeightStyle.Alignment.Center,
    )
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
            .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge.copy(lineHeightStyle = textStyle), color = colors.onSurface)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelMedium.copy(lineHeightStyle = textStyle),
                    fontWeight = FontWeight.Normal,
                    color = colors.onSurface.copy(alpha = 0.75f),
                )
            }
        }
        Switch(checked, onCheckedChange = null, modifier = Modifier.padding(start = 16.dp))
    }
}

@Composable
internal fun FalahSettingsRow(
    title: String,
    subtitle: String? = null,
    icon: Int? = null,
    enabled: Boolean = true,
    trailingIcon: Int = R.drawable.dr_icon_chevron_right,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(), color = colors.surface, shape = MaterialTheme.shapes.small,
        shadowElevation = 2.dp, onClick = onClick, enabled = enabled,
    ) {
        Row(
            Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            icon?.let { Icon(painterResource(it), null, Modifier.size(24.dp)) }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                subtitle?.let {
                    Text(
                        it, modifier = Modifier.padding(top = 3.dp), style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Normal, color = colors.onSurface.copy(alpha = 0.75f),
                    )
                }
            }
            Icon(painterResource(trailingIcon), null, Modifier.padding(start = 15.dp))
        }
    }
}

@Composable
internal fun FalahSearch(
    query: String,
    onQuery: (String) -> Unit,
    placeholder: String,
    clearLabel: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)
    BasicTextField(
        value = query, onValueChange = onQuery, modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        singleLine = true, interactionSource = interaction, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        decorationBox = { input ->
            Row(
                Modifier.fillMaxWidth().clip(shape)
                    .border(1.dp, if (focused) colors.primary else colors.outlineVariant, shape)
                    .background(if (focused) colors.background else colors.surfaceContainerLow)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    painterResource(R.drawable.dr_icon_search), null, Modifier.size(20.dp),
                    tint = colors.onSurface.copy(alpha = 0.5f),
                )
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            placeholder, style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    input()
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQuery("") }, modifier = Modifier.size(24.dp)) {
                        Icon(painterResource(R.drawable.ic_x), clearLabel, Modifier.size(20.dp))
                    }
                }
            }
        },
    )
}
