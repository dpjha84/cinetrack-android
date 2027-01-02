package com.example.ui.components

import kotlin.math.roundToInt
import com.example.ui.util.arrowsLeaveField
import com.example.ui.util.LocalAdaptiveLayoutInfo
import com.example.ui.util.focusRing
import com.example.res.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.heightIn
import com.example.ui.theme.WpShapes
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import com.example.ui.icons.outlined.StarOutline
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.WatchPilotColors

@Composable
fun RatingReviewDialog(
    mediaTitle: String,
    currentRating: Float,
    currentReview: String,
    onDismiss: () -> Unit,
    onSave: (rating: Float, review: String) -> Unit
) {
    // Normalize to 1-5 star scale
    val initialRating = when {
        currentRating > 5.0f -> (currentRating / 2.0f).coerceIn(0.5f, 5.0f)
        currentRating > 0f -> currentRating.coerceIn(0.5f, 5.0f)
        else -> 4.0f
    }
    var rating by remember { mutableFloatStateOf(initialRating) }
    var review by remember { mutableStateOf(currentReview) }

    val ratingLabel = when {
        rating >= 4.8f -> "Masterpiece"
        rating >= 4.0f -> "Great"
        rating >= 3.0f -> "Good"
        rating >= 2.0f -> "Fair"
        else -> "Poor"
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = WpShapes.large,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = Modifier
                .focusRing()
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("rating_review_dialog")
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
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
                            text = "Rate out of 10",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(Res.string.ui_save_your_personal_score_in_local),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = mediaTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(16.dp))

                val ratingColors = WatchPilotColors.current

                // 5 Interactive Large Stars
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 1..10) {
                        val isFilled = rating * 2f >= i.toFloat() - 0.25f
                        Icon(
                            imageVector = if (isFilled) Icons.Default.Star else Icons.Outlined.StarOutline,
                            contentDescription = "Rate $i out of 10",
                            tint = if (isFilled) ratingColors.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier
                                .size(28.dp)
                                .clickable { rating = i / 2f }
                                .padding(4.dp)
                                .testTag("star_$i")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Score Display & Quality Tag
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${(rating * 2f).toInt()} / 10",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = ratingColors.goldAccent,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Surface(
                        shape = WpShapes.small,
                        color = ratingColors.goldChipContainer,
                        border = BorderStroke(1.dp, ratingColors.goldChipBorder)
                    ) {
                        Text(
                            text = ratingLabel,
                            color = ratingColors.goldAccent,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Slider with 0.5 steps (1.0 to 5.0)
                Slider(
                    value = rating,
                    onValueChange = { rating = (it * 2f).roundToInt() / 2f },
                    valueRange = 0.5f..5f,
                    steps = 8, // one point per step on the 10-point scale
                    colors = SliderDefaults.colors(
                        thumbColor = ratingColors.goldSolidBg,
                        activeTrackColor = ratingColors.goldSolidBg
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick preset pills, 1 to 10 (stored on the 0.5 to 5 scale)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (1..10).forEach { points ->
                        val star = points / 2f
                        val isStarSelected = rating == star
                        FilterChip(
                            selected = isStarSelected,
                            onClick = { rating = star },
                            label = {
                                Text(
                                    "$points ★",
                                    fontWeight = if (isStarSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = ratingColors.neutralChipContainer,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedContainerColor = ratingColors.goldSolidBg,
                                selectedLabelColor = ratingColors.onGoldSolid
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isStarSelected,
                                borderColor = ratingColors.neutralChipBorder,
                                selectedBorderColor = ratingColors.goldChipBorder
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = review,
                    onValueChange = { review = it },
                    label = { Text(stringResource(Res.string.ui_personal_review_notes_optional)) },
                    placeholder = { Text(stringResource(Res.string.ui_what_did_you_think_of_the)) },
                    // Up and down move the cursor between lines, except with a remote, which needs them to get out.
                    modifier = (if (LocalAdaptiveLayoutInfo.current.isTelevision) Modifier.arrowsLeaveField() else Modifier)
                        .fillMaxWidth()
                        .height(110.dp)
                        .testTag("input_review"),
                    maxLines = 4
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(Res.string.ui_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(rating, review.trim()) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ratingColors.goldSolidBg,
                            contentColor = ratingColors.onGoldSolid
                        ),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_save_rating"),
                        shape = WpShapes.medium
                    ) {
                        Text(stringResource(Res.string.ui_save_rating), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
