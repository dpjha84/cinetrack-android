package com.example.ui.components

import com.example.ui.util.arrowsLeaveField
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.util.showsBackArrows
import com.example.res.*
import com.example.data.model.LanguageOption
import com.example.data.model.RegionalDefaults
import com.example.ui.theme.WatchPilotColors
import com.example.ui.theme.WpShapes
import com.example.util.LanguageSelection

/**
 * Full-screen, searchable list of every TMDB language. Pick up to [LanguageSelection.MAX_LANGUAGES];
 * they keep the order picked and the first is the main language. Changes apply as they are made.
 */
@Composable
fun LanguagePickerPage(
    selected: List<String>,
    regionCode: String,
    onSelectionChange: (List<String>) -> Unit,
    onDone: () -> Unit
) {
    val colors = WatchPilotColors.current
    var query by remember { mutableStateOf("") }
    val results = remember(query) { RegionalDefaults.searchLanguages(query) }
    // Built once from the selection on open, so rows don't jump while ticking boxes.
    val suggested = remember(regionCode) {
        (selected + LanguageSelection.suggestedFor(regionCode))
            .mapNotNull { RegionalDefaults.languageFor(it) }
            .filter { it.code != RegionalDefaults.allLanguagesOption.code }
            .distinctBy { it.code }
            .take(maxOf(8, selected.size))
    }
    val regionName = RegionalDefaults.regionFor(regionCode)
        ?.takeIf { RegionalDefaults.isSupportedRegion(it.code) }?.name
    val atMax = selected.size >= LanguageSelection.MAX_LANGUAGES
    val toggle: (LanguageOption) -> Unit = { lang ->
        if (lang.code in selected) onSelectionChange(selected - lang.code)
        else if (!atMax) onSelectionChange(selected + lang.code)
    }

    Column(modifier = Modifier.fillMaxSize().testTag("language_picker")) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(start = 4.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showsBackArrows) IconButton(onClick = onDone) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.region_back))
            }
            Spacer(modifier = Modifier.width(if (showsBackArrows) 4.dp else 12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.language_picker_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (selected.isEmpty()) stringResource(Res.string.region_languages_all_title)
                    else stringResource(Res.string.language_picker_count, selected.size, LanguageSelection.MAX_LANGUAGES),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("language_picker_count")
                )
            }
            TextButton(onClick = onDone, modifier = Modifier.testTag("language_picker_done")) {
                Text(stringResource(Res.string.ui_done), fontWeight = FontWeight.SemiBold, color = colors.goldAccent)
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text(stringResource(Res.string.language_picker_search)) },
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
                .testTag("language_picker_search")
        )
        if (atMax) {
            Text(
                text = stringResource(Res.string.region_language_max, LanguageSelection.MAX_LANGUAGES),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("language_picker_list")
        ) {
            if (query.isBlank()) {
                item(key = "header_suggested") {
                    PickerListHeader(
                        if (regionName != null) stringResource(Res.string.language_picker_suggested_for, regionName)
                        else stringResource(Res.string.region_picker_suggested)
                    )
                }
                items(suggested, key = { "suggested_${it.code}" }) { lang ->
                    LanguagePickerRow(lang, selected, atMax, onClick = { toggle(lang) })
                }
                item(key = "divider_all") { HorizontalDivider(color = colors.neutralChipBorder, modifier = Modifier.padding(top = 8.dp)) }
                item(key = "header_all") { PickerListHeader(stringResource(Res.string.language_picker_all)) }
            }
            if (results.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(Res.string.language_picker_empty, query.trim()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
            items(results, key = { "all_${it.code}" }) { lang ->
                LanguagePickerRow(lang, selected, atMax, onClick = { toggle(lang) })
            }
        }
    }
}

@Composable
private fun LanguagePickerRow(lang: LanguageOption, selected: List<String>, atMax: Boolean, onClick: () -> Unit) {
    val colors = WatchPilotColors.current
    val isSelected = lang.code in selected
    val isMain = selected.firstOrNull() == lang.code
    val enabled = isSelected || !atMax
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = isSelected, enabled = enabled, role = Role.Checkbox, onValueChange = { onClick() })
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .testTag("language_${lang.code}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = lang.nativeName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = listOfNotNull(
                lang.name.takeUnless { it.equals(lang.nativeName, ignoreCase = true) },
                if (isMain) stringResource(Res.string.region_language_main) else null
            ).joinToString(" · ")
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
        Checkbox(
            checked = isSelected,
            onCheckedChange = null,
            enabled = enabled,
            colors = CheckboxDefaults.colors(checkedColor = colors.goldSolidBg, checkmarkColor = colors.onGoldSolid)
        )
    }
}

@Composable
private fun PickerListHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = WatchPilotColors.current.goldAccent,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
    )
}

/** "I watch in": the likeliest languages as buttons, and the full picker behind "More languages". */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun LanguageQuickRow(
    selected: List<String>,
    regionCode: String,
    onSelectionChange: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val moreLanguages = stringResource(Res.string.language_more)
    // Built once, so buttons don't change places while tapping; ones added in the picker join the end.
    val first = rememberSaveable(regionCode) { ArrayList(LanguageSelection.quickChoices(selected, regionCode)) }
    val shown = (first + selected).distinct().mapNotNull { RegionalDefaults.languageFor(it) }
    val atMax = selected.size >= LanguageSelection.MAX_LANGUAGES
    Column(modifier = modifier.testTag("language_quick_row")) {
        Text(
            text = stringResource(if (selected.isEmpty()) Res.string.language_quick_all else Res.string.language_quick_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
        ) {
            shown.forEach { lang ->
                val on = lang.code in selected
                WpFilterChip(
                    selected = on,
                    onClick = {
                        if (on) onSelectionChange(selected - lang.code)
                        else if (!atMax) onSelectionChange(selected + lang.code)
                    },
                    label = lang.name,
                    modifier = Modifier.testTag("language_quick_${lang.code}")
                )
            }
            WpFilterChip(
                selected = false,
                onClick = { picking = true },
                label = stringResource(Res.string.language_quick_more),
                modifier = Modifier.testTag("language_quick_more").semantics { contentDescription = moreLanguages }
            )
        }
        if (atMax) Text(
            text = stringResource(Res.string.region_language_max, LanguageSelection.MAX_LANGUAGES),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    if (picking) LanguagePickerDialog(
        selected = selected,
        regionCode = regionCode,
        onSelectionChange = onSelectionChange,
        onDismiss = { picking = false }
    )
}

/** The picker on its own screen, for places outside Region & language settings (onboarding). */
@Composable
fun LanguagePickerDialog(
    selected: List<String>,
    regionCode: String,
    onSelectionChange: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    // Local copy so quick taps never read a stale selection while the caller saves.
    val local = remember { mutableStateListOf<String>().apply { addAll(selected) } }
    FullScreenDialog(onDismissRequest = onDismiss) {
        run {
            LanguagePickerPage(
                selected = local.toList(),
                regionCode = regionCode,
                onSelectionChange = { new ->
                    local.clear()
                    local.addAll(new)
                    onSelectionChange(new)
                },
                onDone = onDismiss
            )
        }
    }
}

/**
 * What the main language does to titles and descriptions, or null when there's nothing to say.
 * Indian languages and ones TMDB has no translations for keep English text (TmdbTextLanguage).
 */
@Composable
fun languageTextNote(selected: List<String>): String? {
    val first = selected.firstOrNull() ?: return null
    val textStaysEnglish = !first.startsWith("en", ignoreCase = true) &&
        com.example.data.remote.tmdb.TmdbTextLanguage.forRequest(first) == "en"
    return when {
        textStaysEnglish -> stringResource(Res.string.language_text_english)
        selected.size > 1 -> stringResource(
            Res.string.language_text_main,
            RegionalDefaults.languageFor(first)?.name ?: first.uppercase()
        )
        else -> null
    }
}
