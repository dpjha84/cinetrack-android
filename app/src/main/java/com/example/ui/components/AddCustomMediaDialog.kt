package com.example.ui.components

import com.example.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.heightIn
import com.example.ui.theme.WpShapes
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.MediaType
import com.example.data.model.WatchStatus
import com.example.ui.theme.WatchPilotColors

@Composable
fun AddCustomMediaDialog(
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        mediaType: MediaType,
        releaseYear: Int,
        genres: String,
        runtimeMinutes: Int,
        totalSeasons: Int,
        totalEpisodes: Int,
        overview: String,
        director: String,
        cast: String,
        status: WatchStatus,
        initialRating: Float,
        posterUrl: String,
        language: String,
        originCountry: String
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var mediaType by remember { mutableStateOf(MediaType.MOVIE) }
    var releaseYear by remember { mutableStateOf(java.util.Calendar.getInstance().get(java.util.Calendar.YEAR).toString()) }
    var genres by remember { mutableStateOf("Sci-Fi, Drama") }
    var language by remember { mutableStateOf("en") }
    var originCountry by remember { mutableStateOf("US") }
    var runtimeMinutes by remember { mutableStateOf("120") }
    var totalSeasons by remember { mutableStateOf("1") }
    var totalEpisodes by remember { mutableStateOf("10") }
    var overview by remember { mutableStateOf("") }
    var director by remember { mutableStateOf("") }
    var cast by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(WatchStatus.PLAN_TO_WATCH) }
    var initialRating by remember { mutableFloatStateOf(8.0f) }
    var posterUrl by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
                .testTag("add_custom_media_dialog"),
            shape = WpShapes.large,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.ui_add_custom_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Media Type Selector
                val customMediaColors = WatchPilotColors.current
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MediaType.entries.forEach { type ->
                        val isSelected = mediaType == type
                        FilterChip(
                            selected = isSelected,
                            onClick = { mediaType = type },
                            label = {
                                Text(
                                    type.label,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = customMediaColors.neutralChipContainer,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedContainerColor = customMediaColors.goldSolidBg,
                                selectedLabelColor = customMediaColors.onGoldSolid
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = customMediaColors.neutralChipBorder,
                                selectedBorderColor = customMediaColors.goldChipBorder
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.ui_title)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_title")
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = releaseYear,
                        onValueChange = { releaseYear = it },
                        label = { Text(stringResource(R.string.ui_year)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )

                    if (mediaType == MediaType.MOVIE) {
                        OutlinedTextField(
                            value = runtimeMinutes,
                            onValueChange = { runtimeMinutes = it },
                            label = { Text(stringResource(R.string.ui_runtime_min)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        OutlinedTextField(
                            value = totalEpisodes,
                            onValueChange = { totalEpisodes = it },
                            label = { Text(stringResource(R.string.ui_episodes)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (mediaType == MediaType.TV_SHOW) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = totalSeasons,
                        onValueChange = { totalSeasons = it },
                        label = { Text(stringResource(R.string.ui_seasons)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = genres,
                    onValueChange = { genres = it },
                    label = { Text(stringResource(R.string.ui_genres_comma_separated)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = director,
                    onValueChange = { director = it },
                    label = { Text(if (mediaType == MediaType.MOVIE) "Director" else "Creator") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = cast,
                    onValueChange = { cast = it },
                    label = { Text(stringResource(R.string.ui_cast_comma_separated)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = posterUrl,
                    onValueChange = { posterUrl = it },
                    label = { Text(stringResource(R.string.ui_poster_image_url_optional)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = language,
                        onValueChange = { language = it },
                        label = { Text(stringResource(R.string.ui_language_code_e_g_en_ja)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = originCountry,
                        onValueChange = { originCountry = it },
                        label = { Text(stringResource(R.string.ui_country_code_e_g_us_jp)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = overview,
                    onValueChange = { overview = it },
                    label = { Text(stringResource(R.string.ui_overview_synopsis)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.ui_initial_watch_status),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))

                val statusChipColors = WatchPilotColors.current
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(WatchStatus.PLAN_TO_WATCH, WatchStatus.WATCHING, WatchStatus.COMPLETED).forEach { st ->
                        val isSelected = status == st
                        FilterChip(
                            selected = isSelected,
                            onClick = { status = st },
                            label = {
                                Text(
                                    st.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = statusChipColors.neutralChipContainer,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedContainerColor = statusChipColors.cyanSolidBg,
                                selectedLabelColor = statusChipColors.onCyanSolid
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = statusChipColors.neutralChipBorder,
                                selectedBorderColor = statusChipColors.cyanChipBorder
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.ui_score_rating),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = String.format("%.1f / 10", initialRating),
                        style = MaterialTheme.typography.labelLarge,
                        color = statusChipColors.goldAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Slider(
                    value = initialRating,
                    onValueChange = { initialRating = it },
                    valueRange = 1f..10f,
                    steps = 17,
                    colors = SliderDefaults.colors(
                        thumbColor = statusChipColors.goldSolidBg,
                        activeTrackColor = statusChipColors.goldSolidBg
                    )
                )

                if (errorMessage.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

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
                            if (title.isBlank()) {
                                errorMessage = "Please enter a title"
                                return@Button
                            }
                            val year = releaseYear.toIntOrNull() ?: 0
                            val runMin = runtimeMinutes.toIntOrNull() ?: 100
                            val seasons = totalSeasons.toIntOrNull() ?: 1
                            val eps = totalEpisodes.toIntOrNull() ?: 10

                            onConfirm(
                                title.trim(),
                                mediaType,
                                year,
                                genres.trim(),
                                runMin,
                                seasons,
                                eps,
                                overview.trim(),
                                director.trim(),
                                cast.trim(),
                                status,
                                initialRating,
                                posterUrl.trim(),
                                language.trim().ifBlank { "en" },
                                originCountry.trim().ifBlank { "US" }
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WatchPilotColors.current.goldSolidBg,
                            contentColor = WatchPilotColors.current.onGoldSolid
                        ),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_save_custom_media"),
                        shape = WpShapes.medium
                    ) {
                        Text(stringResource(R.string.ui_save_title), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
