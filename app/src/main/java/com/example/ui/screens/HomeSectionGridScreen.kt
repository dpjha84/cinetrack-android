package com.example.ui.screens

import com.example.R
import androidx.compose.ui.res.stringResource
import com.example.ui.theme.WpShapes
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.MediaEntity
import com.example.data.model.HomeCatalogSection
import com.example.data.model.MediaType
import com.example.data.model.TmdbSearchResultItem
import com.example.ui.components.CompactMediaPosterCard
import com.example.ui.components.CompactPersonCircleCard
import com.example.ui.theme.WatchPilotColors
import com.example.ui.util.LocalAdaptiveLayoutInfo
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun HomeSectionGridScreen(
    section: HomeCatalogSection,
    regionName: String,
    items: List<MediaEntity>,
    totalAvailableCount: Int,
    selectedType: MediaType?,
    selectedGenre: String?,
    availableGenres: List<String>,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    onSelectType: (MediaType?) -> Unit,
    onSelectGenre: (String?) -> Unit,
    onLoadMore: () -> Unit,
    onMediaClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    people: List<TmdbSearchResultItem.Person> = emptyList(),
    onPersonClick: (TmdbSearchResultItem.Person) -> Unit = {},
    isFilterLocked: Boolean = false,
    isGenreFilterLocked: Boolean = false,
    trackedMediaById: Map<String, MediaEntity> = emptyMap()
) {
    BackHandler(onBack = onBack)

    val isPeopleSection = section == HomeCatalogSection.POPULAR_PEOPLE
    val adaptive = LocalAdaptiveLayoutInfo.current
    // Strictly 3 items per row on phones; adaptive 4-5 on tablets
    val columns = when {
        adaptive.isExpanded -> 5
        adaptive.isTabletOrWide -> 4
        else -> 3
    }

    val gridState = rememberLazyGridState()
    val displayedCount = if (isPeopleSection) people.size else items.size
    val latestIsLoadingMore by rememberUpdatedState(isLoadingMore)
    val latestHasMore by rememberUpdatedState(hasMore)
    val latestDisplayedCount by rememberUpdatedState(displayedCount)
    val latestOnLoadMore by rememberUpdatedState(onLoadMore)
    var lastAutoTriggerCount by remember(section, selectedType, selectedGenre) {
        mutableIntStateOf(-1)
    }

    // Smooth infinite scrolling trigger: does not tear down on isLoadingMore flips and avoids re-looping at same count
    LaunchedEffect(gridState, section, selectedType, selectedGenre, columns) {
        snapshotFlow {
            val layoutInfo = gridState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val totalItems = layoutInfo.totalItemsCount
            val countNow = latestDisplayedCount
            val nearBottom = totalItems > 0 && lastVisible >= (totalItems - (columns * 3)).coerceAtLeast(0)
            Triple(nearBottom, countNow, latestIsLoadingMore to latestHasMore)
        }
            .distinctUntilChanged()
            .collect { (nearBottom, countNow, flags) ->
                val (loading, moreAvailable) = flags
                if (countNow > lastAutoTriggerCount && nearBottom && !loading && moreAvailable) {
                    lastAutoTriggerCount = countNow
                    latestOnLoadMore()
                }
            }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_section_grid_screen_${section.name.lowercase()}")
    ) {
        // Top Header with Back Action
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("section_grid_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Home",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = section.formattedTitle(regionName, selectedType),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("section_grid_title")
                        )
                        val countUnit = when {
                            isPeopleSection -> "people"
                            selectedType == MediaType.MOVIE -> "movies"
                            selectedType == MediaType.TV_SHOW -> "shows"
                            else -> "titles"
                        }
                        val filterSuffix = if (!isFilterLocked && selectedType == null) " • All Media" else ""
                        val genreSuffix = if (!isPeopleSection && selectedGenre != null) " • $selectedGenre" else ""
                        Text(
                            text = "$displayedCount $countUnit$filterSuffix$genreSuffix",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Hide Media Type filter bar when Movie/TV Show was already filtered on Home
                val chipColors = WatchPilotColors.current
                if (!isFilterLocked) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedType == null,
                            onClick = { onSelectType(null) },
                            label = { Text(stringResource(R.string.ui_all_media), maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = chipColors.neutralChipContainer,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedContainerColor = chipColors.goldSolidBg,
                                selectedLabelColor = chipColors.onGoldSolid
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedType == null,
                                borderColor = chipColors.neutralChipBorder,
                                selectedBorderColor = chipColors.goldChipBorder
                            ),
                            modifier = Modifier.testTag("section_filter_all")
                        )
                        FilterChip(
                            selected = selectedType == MediaType.MOVIE,
                            onClick = { onSelectType(MediaType.MOVIE) },
                            label = { Text(stringResource(R.string.ui_movies), maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Movie,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = chipColors.neutralChipContainer,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = chipColors.goldSolidBg,
                                selectedLabelColor = chipColors.onGoldSolid,
                                selectedLeadingIconColor = chipColors.onGoldSolid
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedType == MediaType.MOVIE,
                                borderColor = chipColors.neutralChipBorder,
                                selectedBorderColor = chipColors.goldChipBorder
                            ),
                            modifier = Modifier.testTag("section_filter_movies")
                        )
                        FilterChip(
                            selected = selectedType == MediaType.TV_SHOW,
                            onClick = { onSelectType(MediaType.TV_SHOW) },
                            label = { Text(stringResource(R.string.ui_tv_shows), maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Tv,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = chipColors.neutralChipContainer,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = chipColors.cyanSolidBg,
                                selectedLabelColor = chipColors.onCyanSolid,
                                selectedLeadingIconColor = chipColors.onCyanSolid
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedType == MediaType.TV_SHOW,
                                borderColor = chipColors.neutralChipBorder,
                                selectedBorderColor = chipColors.cyanChipBorder
                            ),
                            modifier = Modifier.testTag("section_filter_tv")
                        )
                    }
                }

                // Show Genre filter chips whenever All Genres was active on Home (even if Movies/TV Shows is locked)
                if (!isPeopleSection && !isGenreFilterLocked) {
                    if (!isFilterLocked) {
                        Spacer(modifier = Modifier.height(4.dp))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedGenre == null,
                            onClick = { onSelectGenre(null) },
                            label = {
                                Text(
                                    stringResource(R.string.ui_all_genres),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (selectedGenre == null) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = chipColors.neutralChipContainer,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedContainerColor = chipColors.goldChipContainer,
                                selectedLabelColor = chipColors.goldAccent
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedGenre == null,
                                borderColor = chipColors.neutralChipBorder,
                                selectedBorderColor = chipColors.goldChipBorder
                            ),
                            modifier = Modifier.testTag("section_genre_all")
                        )

                        availableGenres.forEach { genre ->
                            val isGenreSelected = selectedGenre == genre
                            FilterChip(
                                selected = isGenreSelected,
                                onClick = {
                                    onSelectGenre(if (isGenreSelected) null else genre)
                                },
                                label = {
                                    Text(
                                        genre,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isGenreSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = chipColors.neutralChipContainer,
                                    labelColor = MaterialTheme.colorScheme.onSurface,
                                    selectedContainerColor = chipColors.goldChipContainer,
                                    selectedLabelColor = chipColors.goldAccent
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isGenreSelected,
                                    borderColor = chipColors.neutralChipBorder,
                                    selectedBorderColor = chipColors.goldChipBorder
                                ),
                                modifier = Modifier.testTag("section_genre_${genre.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                }
            }
        }

        val isEmpty = if (isPeopleSection) people.isEmpty() else items.isEmpty()
        if (isEmpty && !isLoadingMore) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (isPeopleSection) "No matching people" else "No matching titles",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val canResetType = !isFilterLocked && selectedType != null
                    val canResetGenre = !isGenreFilterLocked && selectedGenre != null
                    Text(
                        text = if (!canResetType && !canResetGenre && (isFilterLocked || isGenreFilterLocked)) {
                            "Load more titles from catalog."
                        } else {
                            "Try another filter or reset."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (canResetType || canResetGenre) {
                            OutlinedButton(
                                onClick = {
                                    if (canResetType) onSelectType(null)
                                    if (canResetGenre) onSelectGenre(null)
                                },
                                shape = WpShapes.medium,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.ui_reset_filters), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (hasMore) {
                            TextButton(onClick = onLoadMore) {
                                Text(stringResource(R.string.ui_load_more), color = WatchPilotColors.current.goldAccent, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("section_grid_list_${section.name.lowercase()}")
            ) {
                if (isPeopleSection) {
                    items(
                        items = people,
                        key = { person -> "grid_popular_people_${person.id}" }
                    ) { person ->
                        CompactPersonCircleCard(
                            person = person,
                            onClick = { onPersonClick(person) },
                            modifier = Modifier.fillMaxWidth(),
                            testTagPrefix = "grid_popular_people_card"
                        )
                    }
                } else {
                    items(
                        items = items,
                        key = { media -> "grid_${section.name}_${media.id}" }
                    ) { media ->
                        val resolvedMedia = trackedMediaById[media.id] ?: media
                        CompactMediaPosterCard(
                            media = resolvedMedia,
                            onClick = { onMediaClick(resolvedMedia.id) },
                            modifier = Modifier.fillMaxWidth(),
                            testTagPrefix = "grid_${section.name.lowercase()}_card"
                        )
                    }
                }

                item(
                    key = "section_grid_footer",
                    span = { GridItemSpan(columns) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isLoadingMore -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.testTag("section_grid_loading_more")
                                ) {
                                    CircularProgressIndicator(
                                        color = WatchPilotColors.current.goldAccent,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.ui_loading_more),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            hasMore -> {
                                TextButton(
                                    onClick = onLoadMore,
                                    modifier = Modifier.testTag("section_grid_load_more")
                                ) {
                                    Text(
                                        text = stringResource(R.string.ui_load_more),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            displayedCount > 0 -> {
                                Text(
                                    text = stringResource(R.string.ui_all_loaded, (maxOf(displayedCount, totalAvailableCount)).toString()),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
