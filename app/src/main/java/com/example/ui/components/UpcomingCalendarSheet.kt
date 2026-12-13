package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.WatchPilotColors
import com.example.ui.theme.WpShapes
import com.example.util.UpcomingCalendarRules

/** 5.7: what airs or releases next for the titles in the library, grouped by day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpcomingCalendarSheet(
    loading: Boolean,
    today: String,
    days: List<UpcomingCalendarRules.Day>,
    onOpenTitle: (String) -> Unit,
    onFindShows: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp).testTag("sheet_upcoming_calendar"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.calendar_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                stringResource(R.string.calendar_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            when {
                loading && days.isEmpty() -> Box(Modifier.fillMaxWidth().heightIn(min = 160.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.testTag("calendar_loading"))
                }
                days.isEmpty() -> Column(
                    Modifier.fillMaxWidth().padding(vertical = 24.dp).testTag("calendar_empty"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        stringResource(R.string.calendar_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    Button(onClick = onFindShows, modifier = Modifier.testTag("calendar_find_shows")) {
                        Text(stringResource(R.string.calendar_find_shows))
                    }
                }
                else -> LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 560.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    days.forEach { day ->
                        item(key = "day_${day.date}") {
                            Text(
                                UpcomingCalendarRules.dayLabel(day.date, today),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (day.date == today) WatchPilotColors.current.greenAccent else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                            )
                        }
                        items(day.entries, key = { "${day.date}_${it.mediaId}_${it.episode}" }) { entry ->
                            CalendarRow(entry) { onOpenTitle(entry.mediaId) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarRow(entry: UpcomingCalendarRules.Entry, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(WpShapes.small).clickable(onClick = onClick).padding(vertical = 4.dp)
            .testTag("calendar_${entry.mediaId}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = entry.posterUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(width = 40.dp, height = 60.dp).clip(WpShapes.small)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                UpcomingCalendarRules.detailLabel(entry),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Home entry point: a one-line card ("3 episodes this week"). Always visible once the library has titles. */
@Composable
fun UpcomingCalendarHomeCard(countThisWeek: Int, loaded: Boolean, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = WatchPilotColors.current
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(WpShapes.medium)
            .clickable(onClick = onOpen)
            .padding(vertical = 10.dp)
            .testTag("home_calendar_card"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("📅", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.calendar_home_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            val subtitle = when {
                !loaded -> stringResource(R.string.calendar_home_loading)
                countThisWeek > 0 -> androidx.compose.ui.res.pluralStringResource(R.plurals.calendar_home_count, countThisWeek, countThisWeek)
                else -> stringResource(R.string.calendar_home_none)
            }
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (countThisWeek > 0) colors.greenAccent else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
