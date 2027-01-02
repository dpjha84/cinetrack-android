package com.example.ui.components

import com.example.ui.util.contentWidth
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import coil3.compose.AsyncImage
import com.example.R
import com.example.ui.theme.WatchPilotColors
import com.example.ui.theme.WpShapes
import com.example.ui.util.LocalAdaptiveLayoutInfo
import com.example.util.UpcomingCalendarRules

/** 5.7: what airs or releases next for the titles in the library, grouped by day. Titles open on top, so Back returns here. */
@Composable
fun UpcomingCalendarScreen(
    loading: Boolean,
    today: String,
    days: List<UpcomingCalendarRules.Day>,
    listState: LazyListState,
    onOpenTitle: (String) -> Unit,
    onFindShows: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val columns = LocalAdaptiveLayoutInfo.current.cardGridColumns
    Column(Modifier.fillMaxSize().testTag("screen_upcoming_calendar"), horizontalAlignment = Alignment.CenterHorizontally) {
        SubScreenHeader(stringResource(R.string.calendar_title), stringResource(R.string.calendar_subtitle), onBack, Modifier.contentWidth(1296.dp))
        Column(Modifier.contentWidth(1280.dp).weight(1f).padding(horizontal = 16.dp)) {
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
                    Button(colors = wpButtonColors(), onClick = onFindShows, modifier = Modifier.testTag("calendar_find_shows")) {
                        Text(stringResource(R.string.calendar_find_shows))
                    }
                }
                else -> LazyColumn(
                    Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(bottom = 24.dp),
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
                        items(day.entries.chunked(columns), key = { row -> row.first().let { "${day.date}_${it.mediaId}_${it.episode}" } }) { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                                row.forEach { entry -> CalendarRow(entry, Modifier.weight(1f)) { onOpenTitle(entry.mediaId) } }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarRow(entry: UpcomingCalendarRules.Entry, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.clip(WpShapes.small).clickable(onClick = onClick).padding(vertical = 4.dp)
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

/** Home entry point: a one-line card ("3 episodes this week"), same look as Tonight. Always visible once the library has titles. */
@Composable
fun UpcomingCalendarHomeCard(countThisWeek: Int, loaded: Boolean, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = WatchPilotColors.current
    val subtitle = when {
        !loaded -> stringResource(R.string.calendar_home_loading)
        countThisWeek > 0 -> androidx.compose.ui.res.pluralStringResource(R.plurals.calendar_home_count, countThisWeek, countThisWeek)
        else -> stringResource(R.string.calendar_home_none)
    }
    HomeEntryCard(
        icon = Icons.Filled.CalendarMonth,
        accent = colors.greenAccent,
        container = colors.greenChipContainer,
        border = colors.greenChipBorder,
        title = stringResource(R.string.calendar_home_title),
        subtitle = subtitle,
        subtitleColor = if (countThisWeek > 0) colors.greenAccent else MaterialTheme.colorScheme.onSurfaceVariant,
        action = stringResource(R.string.calendar_home_open),
        onClick = onOpen,
        modifier = modifier.testTag("home_calendar_card")
    )
}
