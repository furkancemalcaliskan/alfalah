package com.alfalah.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.alfalah.core.AppText
import java.util.Locale

@Composable
internal fun LocationPanel(
    activity: MainActivity,
    text: AppText,
    modifier: Modifier = Modifier,
    onLocationChosen: () -> Unit = {},
) {
    val preferences = activity.preferences
    val existing = preferences.location
    val locale = remember(text.language) { Locale.forLanguageTag(text.language) }
    val catalog by produceState<LocationDirectory.Catalog?>(null, activity) {
        value = activity.locationDirectory.catalog()
    }
    fun regionName(code: String): String = Locale.Builder().setRegion(code).build().getDisplayCountry(locale)
    var country by rememberSaveable { mutableStateOf(preferences.country) }
    var cityId by rememberSaveable { mutableStateOf(preferences.cityId) }
    var districtId by rememberSaveable { mutableStateOf(preferences.districtId) }
    var selection by rememberSaveable { mutableStateOf<String?>(null) }
    val city = cityId?.let { catalog?.citiesById?.get(it) }
    val districts = cityId?.let { catalog?.districtsByCity?.get(it) }.orEmpty()
    val district = districts.firstOrNull { it.id == districtId }
    val auto = preferences.useDeviceLocation

    val showSavedLocation = auto || (country == preferences.country && cityId == preferences.cityId)
    val cityName = (city?.name.takeUnless { auto }
        ?: existing?.name?.takeIf { showSavedLocation })
        ?.takeUnless { it.isBlank() || it == "coordinates" }
    val districtName = when {
        auto -> preferences.district
        districtId == null -> null
        else -> district?.name ?: preferences.district.takeIf { showSavedLocation && districtId == preferences.districtId }
    }
    val place = listOfNotNull(cityName, districtName).distinct().joinToString(" / ")
    val countryLabel = (if (auto) preferences.country else country)?.let(::regionName)

    Column(modifier.fillMaxSize().imePadding()) {
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                val colors = MaterialTheme.colorScheme
                Surface(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 128.dp),
                    color = colors.secondaryContainer,
                    contentColor = colors.onSecondaryContainer,
                    shape = MaterialTheme.shapes.large,
                ) {
                    Column(
                        Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            place.ifEmpty { text.get(if (activity.gettingLocation) "locating" else "chooseLocation") },
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                        )
                        if (countryLabel != null) {
                            Text(countryLabel, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            item {
                FalahSectionLabel(text.get("location"))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(text.get("currentLocation"), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        Switch(auto, onCheckedChange = { enabled ->
                            if (!enabled) {
                                country = preferences.country
                                cityId = preferences.cityId
                                districtId = preferences.districtId
                            }
                            activity.setUseDeviceLocation(enabled)
                        })
                    }
                }
            }
            if (auto) {
                item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (activity.gettingLocation) {
                            Text(text.get("locating"), style = MaterialTheme.typography.bodySmall)
                        }
                        activity.locationMessage?.let {
                            Text(text.get(it), color = MaterialTheme.colorScheme.error)
                        }
                        if (!activity.gettingLocation && (existing == null || activity.locationMessage != null)) {
                            TextButton(onClick = activity::requestLocation) { Text(text.get("retryLocation")) }
                        }
                    }
                }
            } else {
                item {
                    FalahSettingsRow(text.get("country"), country?.let(::regionName), enabled = catalog != null) {
                        selection = "country"
                    }
                }
                item {
                    FalahSettingsRow(text.get("city"), city?.name, enabled = country != null && catalog != null) {
                        selection = "city"
                    }
                }
                if (country == "TR" || districts.isNotEmpty()) {
                    item {
                        FalahSettingsRow(
                            text.get("district"),
                            city?.let { districtName ?: text.get("noDistrict") },
                            enabled = districts.isNotEmpty(),
                        ) {
                            selection = "district"
                        }
                    }
                }
            }
        }
        if (!auto) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Button(
                    onClick = {
                        val selected = city ?: return@Button
                        val location = if (district == null) selected.location else {
                            selected.location.copy(latitude = district.latitude, longitude = district.longitude)
                        }
                        activity.saveLocation(LocatedPrayerPlace(location, selected.country, selected.id, district?.id, district?.name))
                        onLocationChosen()
                    },
                    enabled = city != null,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                ) { Text(text.get("save")) }
            }
        }
    }

    when (selection) {
        "country" -> LocationSelector(
            title = text.get("country"),
            text = text,
            choices = catalog?.citiesByCountry.orEmpty().keys.map { PlaceOption(it, regionName(it)) }
                .sortedBy { it.name.placeSearchKey() },
            selected = country,
            dismiss = { selection = null },
        ) { choice ->
            if (choice != country) {
                country = choice
                cityId = null
                districtId = null
            }
            selection = null
        }
        "city" -> {
            val available = country?.let { catalog?.citiesByCountry?.get(it) }.orEmpty()
            val duplicateNames = available.groupingBy { it.name }.eachCount()
            LocationSelector(
                title = text.get("city"),
                text = text,
                choices = available.map { entry ->
                    PlaceOption(entry.id, entry.name, entry.region.takeIf { duplicateNames.getValue(entry.name) > 1 })
                }.sortedBy { it.name.placeSearchKey() },
                selected = cityId,
                dismiss = { selection = null },
            ) { choice ->
                catalog?.citiesById?.get(choice)?.let { picked ->
                    cityId = picked.id
                    districtId = null
                }
                selection = null
            }
        }
        "district" -> LocationSelector(
            title = text.get("district"),
            text = text,
            choices = districts.map { PlaceOption(it.id, it.name) }.sortedBy { it.name.placeSearchKey() },
            selected = districtId,
            dismiss = { selection = null },
            clearChoice = {
                districtId = null
                selection = null
            },
        ) { choice ->
            districtId = choice
            selection = null
        }
    }
}

private data class PlaceOption(val id: String, val name: String, val region: String? = null) {
    val title: String = if (region.isNullOrBlank()) name else "$name · $region"
    val search: String = (title + " " + id).placeSearchKey()
}

@Composable
private fun LocationSelector(
    title: String,
    text: AppText,
    choices: List<PlaceOption>,
    selected: String?,
    dismiss: () -> Unit,
    clearChoice: (() -> Unit)? = null,
    choose: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filter = query.placeSearchKey()
    val results = remember(choices, filter) { choices.filter { filter in it.search } }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FalahSearch(query, { query = it }, title, text.get("clearSearch"))
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    if (clearChoice != null) {
                        item {
                            ChoiceRow(text.get("noDistrict"), selected = selected == null, choose = clearChoice)
                        }
                    }
                    items(results, key = { it.id }) { option ->
                        ChoiceRow(option.title, selected = option.id == selected) { choose(option.id) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { Text(text.get("close")) } },
    )
}
