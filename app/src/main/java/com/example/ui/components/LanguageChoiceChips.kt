package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.LanguageOption
import com.example.data.model.RegionalDefaults
import com.example.ui.theme.WatchPilotColors
import com.example.util.LanguageSelection

/**
 * Pick up to [LanguageSelection.MAX_LANGUAGES] media languages as chips. Region-relevant languages
 * are shown; "More languages" opens the full searchable list. The first language picked is the main
 * one for titles. Used by onboarding.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LanguageChoiceChips(
    selected: List<String>,
    regionCode: String,
    onSelectionChange: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val locColors = WatchPilotColors.current
    var showPicker by remember { mutableStateOf(false) }
    val shown = remember(selected, regionCode) {
        (selected + LanguageSelection.suggestedFor(regionCode))
            .mapNotNull { RegionalDefaults.languageFor(it) }
            .filter { it.code != RegionalDefaults.allLanguagesOption.code }
            .distinctBy { it.code }
            .take(maxOf(8, selected.size))
    }
    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = locColors.neutralChipContainer,
        labelColor = MaterialTheme.colorScheme.onSurface,
        selectedContainerColor = locColors.goldSolidBg,
        selectedLabelColor = locColors.onGoldSolid
    )
    Column(modifier = modifier.fillMaxWidth()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = selected.isEmpty(),
                onClick = { onSelectionChange(emptyList()) },
                label = { Text("\uD83C\uDF10 All languages", style = MaterialTheme.typography.bodySmall, maxLines = 1) },
                colors = chipColors,
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true, selected = selected.isEmpty(),
                    borderColor = locColors.neutralChipBorder, selectedBorderColor = locColors.goldChipBorder
                )
            )
            shown.forEach { lang ->
                val isSelected = lang.code in selected
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        if (isSelected) onSelectionChange(selected - lang.code)
                        else if (selected.size < LanguageSelection.MAX_LANGUAGES) onSelectionChange(selected + lang.code)
                    },
                    label = {
                        Text(
                            text = "${lang.flag} ${languageChipLabel(lang)}".trim(),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = if (isSelected) {
                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null,
                    colors = chipColors,
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true, selected = isSelected,
                        borderColor = locColors.neutralChipBorder, selectedBorderColor = locColors.goldChipBorder
                    )
                )
            }
        }
        TextButton(onClick = { showPicker = true }, modifier = Modifier.testTag("language_more")) {
            Text(stringResource(R.string.language_more), style = MaterialTheme.typography.labelLarge)
        }
        languageTextNote(selected)?.let { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    if (showPicker) {
        LanguagePickerDialog(
            selected = selected,
            regionCode = regionCode,
            onSelectionChange = onSelectionChange,
            onDismiss = { showPicker = false }
        )
    }
}

/** "Deutsch (German)": the language's own name, plus its name in the phone's language when that differs. */
internal fun languageChipLabel(lang: LanguageOption): String {
    if (lang.code.equals("all", ignoreCase = true)) return lang.nativeName
    val device = java.util.Locale.getDefault()
    val inPhoneLanguage = java.util.Locale(lang.code).getDisplayLanguage(device)
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(device) else it.toString() }
    if (inPhoneLanguage.isBlank() || inPhoneLanguage.equals(lang.code, ignoreCase = true)) return lang.nativeName
    return if (inPhoneLanguage.equals(lang.nativeName, ignoreCase = true)) lang.nativeName
    else "${lang.nativeName} ($inPhoneLanguage)"
}
