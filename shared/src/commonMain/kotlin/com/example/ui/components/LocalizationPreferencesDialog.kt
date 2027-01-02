package com.example.ui.components

import com.example.ui.util.arrowsLeaveField
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Add
import com.example.ui.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import com.example.ui.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.util.showsBackArrows
import androidx.compose.ui.unit.sp
import com.example.res.*
import com.example.data.local.UserPreferencesEntity
import com.example.data.model.RegionOption
import com.example.data.model.RegionalDefaults
import com.example.ui.theme.WatchPilotColors
import com.example.ui.theme.WpShapes
import com.example.util.LanguageSelection
import com.example.util.RegionLanguageDefaults

/**
 * Region & language settings as a full-screen page. Choosing a country opens a searchable
 * full-screen list instead of a short scrolling box; so does adding a language. Only TMDB-supported
 * countries and languages are offered. Used from Profile and from onboarding.
 */
@Composable
fun LocalizationPreferencesDialog(
    currentPreferences: UserPreferencesEntity,
    effectiveRegionCode: String,
    onDismiss: () -> Unit,
    onSave: (regionCode: String, autoDetect: Boolean, languageCode: String, filterOnly: Boolean, tmdbKey: String) -> Unit
) {
    val detected = remember { RegionalDefaults.detectDeviceRegion() }
    var autoDetect by remember { mutableStateOf(currentPreferences.autoDetect) }
    // Never "AUTO": turning auto-detect off starts from the phone's country, so Apply always saves a real one.
    var selectedRegion by remember {
        mutableStateOf(
            currentPreferences.regionCode
                .takeUnless { currentPreferences.autoDetect || it.isBlank() || it.equals("AUTO", ignoreCase = true) }
                ?: detected.code.takeIf { RegionalDefaults.isSupportedRegion(it) }
                ?: RegionalDefaults.supportedRegions.first().code
        )
    }
    val selectedLanguages = remember {
        mutableStateListOf<String>().apply { addAll(LanguageSelection.parse(currentPreferences.languageCode)) }
    }
    var filterOnlyLanguage by remember { mutableStateOf(currentPreferences.filterCatalogByLanguage) }
    var pickingCountry by remember { mutableStateOf(false) }
    var pickingLanguages by remember { mutableStateOf(false) }
    val languageRegionCode = if (autoDetect) effectiveRegionCode else selectedRegion
    val onLanguagesChange: (List<String>) -> Unit = { new ->
        // The first language picked turns the filter on; clearing the list turns it off.
        if (selectedLanguages.isEmpty() && new.isNotEmpty()) filterOnlyLanguage = true
        if (new.isEmpty()) filterOnlyLanguage = false
        selectedLanguages.clear()
        selectedLanguages.addAll(new)
    }
    // A new country brings its usual languages straight away; the user can still edit them.
    val applyCountryLanguages: (String) -> Unit = { code ->
        val defaults = RegionLanguageDefaults.defaultsFor(code, com.example.platform.deviceLanguage())
        if (defaults.isNotEmpty()) onLanguagesChange(defaults)
    }

    FullScreenDialog(
        onDismissRequest = {
            when {
                pickingCountry -> pickingCountry = false
                pickingLanguages -> pickingLanguages = false
                else -> onDismiss()
            }
        },
        testTag = "localization_dialog"
    ) {
        run {
            if (pickingLanguages) {
                LanguagePickerPage(
                    selected = selectedLanguages.toList(),
                    regionCode = languageRegionCode,
                    onSelectionChange = onLanguagesChange,
                    onDone = { pickingLanguages = false }
                )
            } else if (pickingCountry) {
                CountryPickerPage(
                    selectedCode = selectedRegion,
                    detected = detected,
                    onBack = { pickingCountry = false },
                    onPick = { code ->
                        if (!code.equals(languageRegionCode, ignoreCase = true)) applyCountryLanguages(code)
                        selectedRegion = code
                        pickingCountry = false
                    }
                )
            } else {
                RegionLanguagePage(
                    detected = detected,
                    autoDetect = autoDetect,
                    onAutoDetectChange = { on ->
                        val newRegion = if (on) effectiveRegionCode else selectedRegion
                        if (!newRegion.equals(languageRegionCode, ignoreCase = true)) applyCountryLanguages(newRegion)
                        autoDetect = on
                    },
                    selectedRegion = regionFor(selectedRegion, detected),
                    onChangeCountry = { pickingCountry = true },
                    selectedLanguages = selectedLanguages.toList(),
                    onAddLanguage = { pickingLanguages = true },
                    onLanguagesChange = onLanguagesChange,
                    filterOnlyLanguage = filterOnlyLanguage,
                    onFilterOnlyChange = { filterOnlyLanguage = it },
                    onDismiss = onDismiss,
                    onApply = {
                        val finalRegion = if (autoDetect) "AUTO" else selectedRegion
                        onSave(
                            finalRegion,
                            autoDetect,
                            LanguageSelection.join(selectedLanguages.toList()),
                            filterOnlyLanguage,
                            currentPreferences.customTmdbApiKey
                        )
                    }
                )
            }
        }
    }
}

private fun regionFor(code: String, detected: RegionOption): RegionOption =
    RegionalDefaults.regionFor(code)
        ?: detected.takeIf { it.code.equals(code, ignoreCase = true) }
        ?: RegionOption(code.uppercase(), code.uppercase(), RegionalDefaults.flagFor(code))

@Composable
private fun RegionLanguagePage(
    detected: RegionOption,
    autoDetect: Boolean,
    onAutoDetectChange: (Boolean) -> Unit,
    selectedRegion: RegionOption,
    onChangeCountry: () -> Unit,
    selectedLanguages: List<String>,
    onAddLanguage: () -> Unit,
    onLanguagesChange: (List<String>) -> Unit,
    filterOnlyLanguage: Boolean,
    onFilterOnlyChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onApply: () -> Unit
) {
    val colors = WatchPilotColors.current
    val noLanguageChosen = selectedLanguages.isEmpty()
    val phoneCountry = remember { RegionalDefaults.deviceCountryName() }
    Column(modifier = Modifier.fillMaxSize()) {
        PageTopBar(
            title = stringResource(Res.string.ui_region_language),
            navIcon = Icons.Default.Close,
            navDescription = stringResource(Res.string.ui_close),
            onNav = onDismiss
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = stringResource(Res.string.region_page_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SectionHeader(
                title = stringResource(Res.string.region_section_country),
                hint = stringResource(Res.string.region_section_country_hint)
            )
            SettingsCard {
                SwitchRow(
                    title = stringResource(Res.string.region_use_phone_country),
                    subtitle = if (detected.code == RegionalDefaults.globalRegion.code && phoneCountry.isNotBlank()) {
                        stringResource(Res.string.region_phone_country_unsupported, phoneCountry)
                    } else {
                        "${detected.flag}  ${detected.name}"
                    },
                    checked = autoDetect,
                    onCheckedChange = onAutoDetectChange,
                    testTag = "localization_auto_detect"
                )
                if (!autoDetect) {
                    HorizontalDivider(color = colors.neutralChipBorder)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .clickable(onClickLabel = stringResource(Res.string.region_change_country), onClick = onChangeCountry)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("localization_country_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = selectedRegion.flag, fontSize = 24.sp)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(Res.string.region_country_row),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = selectedRegion.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            SectionHeader(
                title = stringResource(Res.string.region_section_languages),
                hint = stringResource(Res.string.region_section_languages_hint, LanguageSelection.MAX_LANGUAGES)
            )
            SettingsCard {
                if (noLanguageChosen) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("localization_all_languages"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = RegionalDefaults.allLanguagesOption.flag, fontSize = 24.sp)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(Res.string.region_languages_all_title),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(Res.string.region_languages_all_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    selectedLanguages.forEachIndexed { index, code ->
                        if (index > 0) HorizontalDivider(color = colors.neutralChipBorder, modifier = Modifier.padding(start = 16.dp))
                        SelectedLanguageRow(
                            code = code,
                            isMain = index == 0,
                            onMakeMain = { onLanguagesChange(listOf(code) + (selectedLanguages - code)) },
                            onRemove = { onLanguagesChange(selectedLanguages - code) }
                        )
                    }
                }
                HorizontalDivider(color = colors.neutralChipBorder)
                val canAdd = selectedLanguages.size < LanguageSelection.MAX_LANGUAGES
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(onClick = onAddLanguage)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("localization_add_language"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (canAdd) Icons.Default.Add else Icons.Default.Edit,
                        contentDescription = null,
                        tint = colors.goldAccent
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(if (canAdd) Res.string.region_language_add else Res.string.region_language_change),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.goldAccent
                        )
                        if (!canAdd) {
                            Text(
                                text = stringResource(Res.string.region_language_max, LanguageSelection.MAX_LANGUAGES),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                languageTextNote(selectedLanguages)?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                    )
                }
                HorizontalDivider(color = colors.neutralChipBorder)
                SwitchRow(
                    title = stringResource(Res.string.region_strict_title),
                    subtitle = stringResource(
                        when {
                            noLanguageChosen -> Res.string.region_strict_disabled
                            filterOnlyLanguage -> Res.string.region_strict_on
                            else -> Res.string.region_strict_off
                        }
                    ),
                    checked = filterOnlyLanguage && !noLanguageChosen,
                    enabled = !noLanguageChosen,
                    onCheckedChange = onFilterOnlyChange,
                    testTag = "localization_strict_filter"
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }

        Surface(tonalElevation = 3.dp, shadowElevation = 6.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = WpShapes.medium
                ) {
                    Text(stringResource(Res.string.ui_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onApply,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.goldSolidBg,
                        contentColor = colors.onGoldSolid
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_save_localization"),
                    shape = WpShapes.medium
                ) {
                    Text(stringResource(Res.string.ui_apply), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun CountryPickerPage(
    selectedCode: String,
    detected: RegionOption,
    onBack: () -> Unit,
    onPick: (String) -> Unit
) {
    val colors = WatchPilotColors.current
    var query by remember { mutableStateOf("") }
    val results = remember(query) { RegionalDefaults.searchRegions(query) }
    val selected = remember(selectedCode) { regionFor(selectedCode, detected) }
    val suggested = remember(selected, detected) {
        listOf(selected, detected)
            .filter { RegionalDefaults.isSupportedRegion(it.code) }
            .distinctBy { it.code.uppercase() }
    }
    val currentLabel = stringResource(Res.string.region_picker_current)
    val detectedLabel = stringResource(Res.string.region_picker_detected)

    Column(modifier = Modifier.fillMaxSize()) {
        PageTopBar(
            title = stringResource(Res.string.region_picker_title),
            navIcon = Icons.AutoMirrored.Filled.ArrowBack,
            navDescription = stringResource(Res.string.region_back),
            onNav = onBack
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text(stringResource(Res.string.region_picker_search)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.region_picker_clear_search))
                    }
                }
            } else null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            shape = WpShapes.medium,
            modifier = Modifier.arrowsLeaveField()
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("localization_country_search")
        )
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("localization_country_list")
        ) {
            if (query.isBlank()) {
                item(key = "header_suggested") { ListHeader(stringResource(Res.string.region_picker_suggested)) }
                items(suggested, key = { "suggested_${it.code}" }) { region ->
                    CountryRow(
                        region = region,
                        selected = region.code.equals(selectedCode, ignoreCase = true),
                        label = when {
                            region.code.equals(selectedCode, ignoreCase = true) -> currentLabel
                            region.code.equals(detected.code, ignoreCase = true) -> detectedLabel
                            else -> null
                        },
                        onClick = { onPick(region.code) }
                    )
                }
                item(key = "divider_all") { HorizontalDivider(color = colors.neutralChipBorder, modifier = Modifier.padding(top = 8.dp)) }
                item(key = "header_all") { ListHeader(stringResource(Res.string.region_picker_all)) }
            }
            if (results.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(Res.string.region_picker_empty, query.trim()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
            items(results, key = { "all_${it.code}" }) { region ->
                CountryRow(
                    region = region,
                    selected = region.code.equals(selectedCode, ignoreCase = true),
                    label = null,
                    onClick = { onPick(region.code) }
                )
            }
        }
    }
}

@Composable
private fun SelectedLanguageRow(code: String, isMain: Boolean, onMakeMain: () -> Unit, onRemove: () -> Unit) {
    val colors = WatchPilotColors.current
    val lang = RegionalDefaults.languageFor(code)
    val nativeName = lang?.nativeName ?: code.uppercase()
    val englishName = lang?.name?.takeUnless { it.equals(nativeName, ignoreCase = true) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
            .testTag("localization_language_$code"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = nativeName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = listOfNotNull(englishName, if (isMain) stringResource(Res.string.region_language_main) else null)
                .joinToString(" · ")
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isMain) colors.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (isMain) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = null,
                tint = colors.goldAccent,
                modifier = Modifier.padding(12.dp).size(24.dp)
            )
        } else {
            IconButton(onClick = onMakeMain, modifier = Modifier.testTag("localization_make_main_$code")) {
                Icon(
                    imageVector = Icons.Outlined.StarOutline,
                    contentDescription = stringResource(Res.string.region_language_make_main, nativeName),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = onRemove, modifier = Modifier.testTag("localization_remove_$code")) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(Res.string.region_language_remove, nativeName),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CountryRow(region: RegionOption, selected: Boolean, label: String?, onClick: () -> Unit) {
    val colors = WatchPilotColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("country_${region.code}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = region.flag, fontSize = 24.sp)
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = region.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = colors.goldAccent,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun PageTopBar(title: String, navIcon: ImageVector, navDescription: String, onNav: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val showNav = showsBackArrows || navIcon != Icons.AutoMirrored.Filled.ArrowBack
        if (showNav) IconButton(onClick = onNav) {
            Icon(imageVector = navIcon, contentDescription = navDescription)
        }
        Spacer(modifier = Modifier.width(if (showNav) 4.dp else 12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SectionHeader(title: String, hint: String) {
    Column(modifier = Modifier.padding(top = 24.dp, bottom = 8.dp, start = 4.dp, end = 4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ListHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = WatchPilotColors.current.goldAccent,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        shape = WpShapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, WatchPilotColors.current.neutralChipBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column { content() }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    enabled: Boolean = true
) {
    val colors = WatchPilotColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onGoldSolid,
                checkedTrackColor = colors.goldSolidBg
            )
        )
    }
}
