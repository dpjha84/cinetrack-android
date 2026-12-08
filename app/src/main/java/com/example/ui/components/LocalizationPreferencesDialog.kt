package com.example.ui.components

import com.example.util.LanguageSelection
import androidx.compose.material.icons.filled.Check
import com.example.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.heightIn
import com.example.ui.theme.WpShapes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.local.UserPreferencesEntity
import com.example.data.model.RegionalDefaults
import com.example.ui.theme.WatchPilotColors

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun LocalizationPreferencesDialog(
    currentPreferences: UserPreferencesEntity,
    effectiveRegionCode: String,
    activeApiKey: String = "",
    onDismiss: () -> Unit,
    onSave: (regionCode: String, autoDetect: Boolean, languageCode: String, filterOnly: Boolean, tmdbKey: String) -> Unit
) {
    var autoDetect by remember { mutableStateOf(currentPreferences.autoDetect) }
    var selectedRegion by remember { mutableStateOf(if (currentPreferences.autoDetect) "AUTO" else currentPreferences.regionCode) }
    val selectedLanguages = remember {
        androidx.compose.runtime.mutableStateListOf<String>().apply { addAll(LanguageSelection.parse(currentPreferences.languageCode)) }
    }
    val noLanguageChosen = selectedLanguages.isEmpty()
    var filterOnlyLanguage by remember { mutableStateOf(currentPreferences.filterCatalogByLanguage) }

    val detected = remember { RegionalDefaults.detectDeviceRegion() }
    val locColors = WatchPilotColors.current

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = WpShapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .testTag("localization_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            tint = WatchPilotColors.current.goldAccent,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.ui_region_language),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Text(
                    text = stringResource(R.string.ui_set_catalog_language_region),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                Spacer(modifier = Modifier.height(12.dp))

                // Section 1: Region / Country
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.ui_auto_detect_region),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.ui_detected, (detected.flag).toString(), (detected.name).toString()),
                            style = MaterialTheme.typography.bodySmall,
                            color = WatchPilotColors.current.cyanAccent
                        )
                    }
                    Switch(
                        checked = autoDetect,
                        onCheckedChange = {
                            autoDetect = it
                            if (it) {
                                selectedRegion = "AUTO"
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = locColors.onGoldSolid,
                            checkedTrackColor = locColors.goldSolidBg
                        )
                    )
                }

                if (!autoDetect) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.ui_select_country_region),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        // The user's current country is listed first, so it is never the half-hidden
                        // row at the bottom of this short scrolling list. The order is fixed when the
                        // dialog opens, so rows do not jump while the user taps.
                        val orderedRegions = remember {
                            val current = currentPreferences.regionCode
                            RegionalDefaults.supportedRegions.sortedBy { if (it.code.equals(current, ignoreCase = true)) 0 else 1 }
                        }
                        orderedRegions.forEach { region ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedRegion = region.code }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedRegion.equals(region.code, ignoreCase = true),
                                    onClick = { selectedRegion = region.code },
                                    colors = RadioButtonDefaults.colors(selectedColor = locColors.goldAccent)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${region.flag}  ${region.name}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                Spacer(modifier = Modifier.height(12.dp))

                // Section 2: Media Language
                Text(
                    text = stringResource(R.string.ui_media_language),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Pick the languages you watch in. Up to ${LanguageSelection.MAX_LANGUAGES}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                LanguageChoiceChips(
                    selected = selectedLanguages.toList(),
                    regionCode = effectiveRegionCode,
                    onSelectionChange = { new ->
                        // The first language picked turns the filter on; clearing the list turns it off.
                        if (selectedLanguages.isEmpty() && new.isNotEmpty()) filterOnlyLanguage = true
                        if (new.isEmpty()) filterOnlyLanguage = false
                        selectedLanguages.clear()
                        selectedLanguages.addAll(new)
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Filter strict toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.ui_strict_language_filter),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (filterOnlyLanguage) "Active" else "Boosts preferred language",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = filterOnlyLanguage,
                        onCheckedChange = { filterOnlyLanguage = it },
                        enabled = !noLanguageChosen,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = locColors.onCyanSolid,
                            checkedTrackColor = locColors.cyanSolidBg
                        )
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.ui_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val finalRegion = if (autoDetect) "AUTO" else selectedRegion
                            onSave(finalRegion, autoDetect, LanguageSelection.join(selectedLanguages.toList()), filterOnlyLanguage, currentPreferences.customTmdbApiKey)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WatchPilotColors.current.goldSolidBg,
                            contentColor = WatchPilotColors.current.onGoldSolid
                        ),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_save_localization"),
                        shape = WpShapes.medium
                    ) {
                        Text(stringResource(R.string.ui_apply), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

