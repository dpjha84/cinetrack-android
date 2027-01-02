package com.example.ui.screens

import com.example.ui.util.startFocus
import com.example.ui.util.focusRing
import com.example.ui.util.WideContentMax
import com.example.ui.util.contentWidth
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.heightIn
import com.example.ui.components.wpButtonColors
import com.example.ui.components.wpCardColors
import com.example.ui.theme.WpShapes
import com.example.ui.components.formatRating
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.res.painterResource
import coil3.request.crossfade
import coil3.request.ImageRequest
import com.example.R
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.data.local.MediaEntity
import com.example.data.model.EpisodeItem
import com.example.data.model.SeasonItem
import com.example.data.model.TvWatchStatus
import com.example.data.repository.SeasonProgressRules
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.WatchPilotColors
import com.example.ui.util.LocalAdaptiveLayoutInfo
import com.example.ui.viewmodel.MediaViewModel
import com.example.util.WatchProviderLauncher

@Composable
fun SeasonDetailScreen(
    media: MediaEntity,
    season: SeasonItem,
    viewModel: MediaViewModel,
    effectiveRegionCode: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val episodes by viewModel.currentSeasonEpisodes.collectAsStateWithLifecycle()
    val isLoadingEpisodes by viewModel.isLoadingEpisodes.collectAsStateWithLifecycle()
    val selectedEpisodeDetail by viewModel.selectedEpisodeDetail.collectAsStateWithLifecycle()
    val activeWatchProviders by viewModel.activeWatchProviders.collectAsStateWithLifecycle()
    val userPrefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val showStreamingProviders = userPrefs.showStreamingProviders
    var markUpTo by remember { mutableStateOf<EpisodeItem?>(null) }

    val providersInfo = activeWatchProviders ?: remember(media, effectiveRegionCode) {
        media.getWatchProvidersInfo(effectiveRegionCode)
    }
    val streamAndFree = if (showStreamingProviders) {
        (providersInfo.stream + providersInfo.free).distinctBy { it.name }
    } else {
        emptyList()
    }

    val adaptive = LocalAdaptiveLayoutInfo.current
    val gridColumns = adaptive.cardGridColumns
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val headerUnderStatusBar by remember(adaptive.isTabletOrWide) {
        derivedStateOf {
            if (adaptive.isTabletOrWide) gridState.firstVisibleItemIndex == 0 else listState.firstVisibleItemIndex == 0
        }
    }
    com.example.ui.components.StatusBarIconsOverImage(overImage = headerUnderStatusBar)

    if (adaptive.isTabletOrWide) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(gridColumns),
            modifier = modifier
                .fillMaxSize()
                .testTag("season_detail_screen"),
            contentPadding = adaptive.gridSidePadding(24.dp).let { PaddingValues(start = it, end = it, bottom = 60.dp) },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(span = { GridItemSpan(gridColumns) }) {
                SeasonHeroHeaderBox(
                    media = media,
                    season = season,
                    isTablet = true,
                    onBack = onBack
                )
            }

            item(span = { GridItemSpan(gridColumns) }) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    SeasonWatchStatusCard(
                        media = media,
                        season = season,
                        streamAndFree = streamAndFree,
                        providersInfo = providersInfo,
                        viewModel = viewModel,
                        modifier = Modifier
                            .fillMaxWidth()
                    )
                }
            }

            if (season.overview.isNotBlank()) {
                item(span = { GridItemSpan(gridColumns) }) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.ui_season_synopsis),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = season.overview,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 22.sp
                            )
                        }
                    }
                }
            }

            item(span = { GridItemSpan(gridColumns) }) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.ui_episodes_3, (episodes.size).toString()),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )

                        if (isLoadingEpisodes) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = WatchPilotColors.current.goldAccent,
                                strokeWidth = 2.dp
                            )
                        }
                    }
                }
            }

            if (episodes.isEmpty() && !isLoadingEpisodes) {
                item(span = { GridItemSpan(gridColumns) }) {
                    EpisodesNotLoaded(
                        onRetry = { viewModel.loadEpisodesForSeason(media, season.seasonNumber) }.takeIf { media.id.startsWith("tmdb_") }
                    )
                }
            }
            if (episodes.size > 1) {
                item(span = { GridItemSpan(gridColumns) }) { MarkUpToHint() }
            }
            gridItems(episodes, key = { it.id }) { episode ->
                EpisodeCard(
                    episode = episode,
                    media = media,
                    streamProviders = streamAndFree,
                    showStreamOverlay = showStreamingProviders,
                    onStatusChange = { newStatus ->
                        viewModel.setEpisodeWatchStatus(
                            media = media,
                            seasonNumber = episode.seasonNumber,
                            episodeNumber = episode.episodeNumber,
                            status = newStatus
                        )
                    },
                    onClick = { viewModel.openEpisodeDetail(episode) },
                    onLongClick = { markUpTo = episode },
                    onPlayClick = { provider ->
                        WatchProviderLauncher.launchProvider(
                            context = context,
                            providerName = provider?.name.orEmpty(),
                            mediaId = media.id,
                            title = media.title,
                            releaseYear = media.releaseYear,
                            webLink = provider?.webLink ?: providersInfo.justWatchLink,
                            regionCode = providersInfo.regionCode.ifBlank { effectiveRegionCode },
                            seasonNumber = episode.seasonNumber,
                            episodeNumber = episode.episodeNumber
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = modifier
                .fillMaxSize()
                .testTag("season_detail_screen"),
            contentPadding = PaddingValues(bottom = 60.dp)
        ) {
            // Hero Header Box
            item {
                SeasonHeroHeaderBox(
                    media = media,
                    season = season,
                    isTablet = false,
                    onBack = onBack
                )
            }

            // Season Interactive Watch Status Card
            item {
                SeasonWatchStatusCard(
                    media = media,
                    season = season,
                    streamAndFree = streamAndFree,
                    providersInfo = providersInfo,
                    viewModel = viewModel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            // Season Overview
            if (season.overview.isNotBlank()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text(
                            text = stringResource(R.string.ui_season_synopsis),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = season.overview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 22.sp
                        )
                    }
                }
            }

            // Episodes Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.ui_episodes_3, (episodes.size).toString()),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )

                    if (isLoadingEpisodes) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = WatchPilotColors.current.goldAccent,
                            strokeWidth = 2.dp
                        )
                    }
                }
            }

            // Episodes List
            if (episodes.isEmpty() && !isLoadingEpisodes) {
                item {
                    EpisodesNotLoaded(
                        onRetry = { viewModel.loadEpisodesForSeason(media, season.seasonNumber) }.takeIf { media.id.startsWith("tmdb_") },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
            if (episodes.size > 1) {
                item { MarkUpToHint(Modifier.padding(horizontal = 16.dp)) }
            }
            items(episodes, key = { it.id }) { episode ->
                EpisodeCard(
                    episode = episode,
                    media = media,
                    streamProviders = streamAndFree,
                    showStreamOverlay = showStreamingProviders,
                    onStatusChange = { newStatus ->
                        viewModel.setEpisodeWatchStatus(
                            media = media,
                            seasonNumber = episode.seasonNumber,
                            episodeNumber = episode.episodeNumber,
                            status = newStatus
                        )
                    },
                    onClick = {
                        viewModel.openEpisodeDetail(episode)
                    },
                    onLongClick = { markUpTo = episode },
                    onPlayClick = { provider ->
                        WatchProviderLauncher.launchProvider(
                            context = context,
                            providerName = provider?.name.orEmpty(),
                            mediaId = media.id,
                            title = media.title,
                            releaseYear = media.releaseYear,
                            webLink = provider?.webLink ?: providersInfo.justWatchLink,
                            regionCode = providersInfo.regionCode.ifBlank { effectiveRegionCode },
                            seasonNumber = episode.seasonNumber,
                            episodeNumber = episode.episodeNumber
                        )
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }

    markUpTo?.let { episode ->
        AlertDialog(
            onDismissRequest = { markUpTo = null },
            modifier = Modifier.focusRing(),
            title = { Text(stringResource(R.string.mark_up_to_title)) },
            text = {
                Text(stringResource(R.string.mark_up_to_message, episode.seasonNumber, episode.episodeNumber))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        markUpTo = null
                        viewModel.markEpisodesWatchedUpTo(media, episode.seasonNumber, episode.episodeNumber)
                    },
                    modifier = Modifier.testTag("mark_up_to_confirm")
                ) { Text(stringResource(R.string.mark_up_to_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { markUpTo = null }) { Text(stringResource(android.R.string.cancel)) }
            }
        )
    }

    // Episode Detail Dialog / BottomSheet
    selectedEpisodeDetail?.let { episode ->
        EpisodeDetailDialog(
            episode = episode,
            media = media,
            streamProviders = streamAndFree,
            onDismiss = { viewModel.closeEpisodeDetail() },
            onStatusChange = { newStatus ->
                viewModel.setEpisodeWatchStatus(
                    media = media,
                    seasonNumber = episode.seasonNumber,
                    episodeNumber = episode.episodeNumber,
                    status = newStatus
                )
            },
            onPlayClick = { provider ->
                WatchProviderLauncher.launchProvider(
                    context = context,
                    providerName = provider?.name.orEmpty(),
                    mediaId = media.id,
                    title = media.title,
                    releaseYear = media.releaseYear,
                    webLink = provider?.webLink ?: providersInfo.justWatchLink,
                    regionCode = providersInfo.regionCode.ifBlank { effectiveRegionCode },
                    seasonNumber = episode.seasonNumber,
                    episodeNumber = episode.episodeNumber
                )
            }
        )
    }
}

@Composable
private fun SeasonHeroHeaderBox(
    media: MediaEntity,
    season: SeasonItem,
    isTablet: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(LocalAdaptiveLayoutInfo.current.bannerHeight(wide = 320.dp, narrow = 280.dp))
            .clip(if (isTablet) RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp) else RoundedCornerShape(0.dp))
    ) {
                Image(
                    painter = painterResource(id = R.drawable.banner_cinema),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                // Backdrop / Poster
                val headerImageUrl = season.backdropUrl.ifBlank { season.posterUrl.ifBlank { media.backdropUrl } }
                if (headerImageUrl.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(headerImageUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = season.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                // Dark gradient scrim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.6f),
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.background
                                )
                            )
                        )
                )

                // Top Bar with Back Button
                Row(
                    modifier = Modifier
                        .contentWidth(WideContentMax)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                            .testTag("season_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Series",
                            tint = Color.White
                        )
                    }

                    // Season Pill
                    Surface(
                        shape = WpShapes.medium,
                        color = Color.Black.copy(alpha = 0.65f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LiveTv,
                                contentDescription = null,
                                tint = CinemaGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.ui_season, (season.seasonNumber).toString()),
                                color = CinemaGold,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                // Season Title & Series Floating Content
                Row(
                    modifier = Modifier
                        .align(if (isTablet) Alignment.BottomCenter else Alignment.BottomStart)
                        .contentWidth(WideContentMax)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Season Poster
                    Box(
                        modifier = Modifier
                            .width(if (isTablet) 114.dp else 90.dp)
                            .aspectRatio(2f / 3f)
                            .clip(WpShapes.small)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tv,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                            modifier = Modifier.size(32.dp)
                        )
                        val posterSource = season.posterUrl.ifBlank { media.posterUrl }
                        if (posterSource.isNotBlank()) {
                            AsyncImage(
                                model = posterSource,
                                contentDescription = season.name,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.Center
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    val headerColors = WatchPilotColors.current
                    Column {
                        Text(
                            text = media.title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = headerColors.cyanAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = season.name,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val seasonInfo = when {
                                season.releaseYear > 0 && season.episodeCount > 0 ->
                                    stringResource(R.string.ui_episodes_2, season.releaseYear.toString(), season.episodeCount.toString())
                                season.episodeCount > 0 -> stringResource(R.string.ui_episodes_only, season.episodeCount.toString())
                                season.releaseYear > 0 -> season.releaseYear.toString()
                                else -> ""
                            }
                            if (seasonInfo.isNotEmpty()) {
                                Text(
                                    text = seasonInfo,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (season.rating > 0f) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        tint = headerColors.goldAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = formatRating(season.rating),
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = headerColors.goldAccent
                                    )
                                }
                            }
                        }
                    }
                }
            }
}

@Composable
private fun SeasonWatchStatusCard(
    media: MediaEntity,
    season: SeasonItem,
    streamAndFree: List<com.example.data.model.WatchProviderItem>,
    providersInfo: com.example.data.model.WatchProvidersInfo,
    viewModel: MediaViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Card(
        shape = WpShapes.medium,
        colors = wpCardColors(),
        modifier = modifier
            .testTag("season_status_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                        text = stringResource(R.string.ui_season_status),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when (season.watchStatus) {
                            TvWatchStatus.WATCHED -> "Watched"
                            TvWatchStatus.WATCHING -> "Watching"
                            TvWatchStatus.PLAN_TO_WATCH -> "Plan to watch"
                            TvWatchStatus.UNWATCHED -> "Not watched"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Status Badge
                val seasonColors = WatchPilotColors.current
                Surface(
                    shape = WpShapes.small,
                    color = when (season.watchStatus) {
                        TvWatchStatus.WATCHED -> seasonColors.greenChipContainer
                        TvWatchStatus.WATCHING -> seasonColors.cyanChipContainer
                        TvWatchStatus.PLAN_TO_WATCH -> seasonColors.goldChipContainer
                        TvWatchStatus.UNWATCHED -> seasonColors.neutralChipContainer
                    },
                    border = BorderStroke(
                        1.dp,
                        when (season.watchStatus) {
                            TvWatchStatus.WATCHED -> seasonColors.greenChipBorder
                            TvWatchStatus.WATCHING -> seasonColors.cyanChipBorder
                            TvWatchStatus.PLAN_TO_WATCH -> seasonColors.goldChipBorder
                            TvWatchStatus.UNWATCHED -> seasonColors.neutralChipBorder
                        }
                    )
                ) {
                    Text(
                        text = season.watchStatus.chipLabel.uppercase(),
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        softWrap = false,
                        color = when (season.watchStatus) {
                            TvWatchStatus.WATCHED -> seasonColors.greenAccent
                            TvWatchStatus.WATCHING -> seasonColors.cyanAccent
                            TvWatchStatus.PLAN_TO_WATCH -> seasonColors.goldAccent
                            TvWatchStatus.UNWATCHED -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Segmented Status Selectors
            val chipColors = WatchPilotColors.current
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    TvWatchStatus.WATCHED to Icons.Default.Check,
                    TvWatchStatus.WATCHING to Icons.Default.Visibility,
                    TvWatchStatus.PLAN_TO_WATCH to Icons.Default.Bookmark,
                    TvWatchStatus.UNWATCHED to Icons.Default.Close
                ).forEach { (status, icon) ->
                    val isSelected = season.watchStatus == status
                    val selectedFg = when (status) {
                        TvWatchStatus.WATCHED -> chipColors.onGreenSolid
                        TvWatchStatus.WATCHING -> chipColors.onCyanSolid
                        TvWatchStatus.PLAN_TO_WATCH -> chipColors.onGoldSolid
                        TvWatchStatus.UNWATCHED -> MaterialTheme.colorScheme.onSurface
                    }
                    val selectedBorder = when (status) {
                        TvWatchStatus.WATCHED -> chipColors.greenChipBorder
                        TvWatchStatus.WATCHING -> chipColors.cyanChipBorder
                        TvWatchStatus.PLAN_TO_WATCH -> chipColors.goldChipBorder
                        TvWatchStatus.UNWATCHED -> chipColors.neutralChipBorder
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.setSeasonWatchStatus(media, season.seasonNumber, status) },
                        label = {
                            Text(
                                text = status.chipLabel,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = chipColors.neutralChipContainer,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = when (status) {
                                TvWatchStatus.WATCHED -> chipColors.greenSolidBg
                                TvWatchStatus.WATCHING -> chipColors.cyanSolidBg
                                TvWatchStatus.PLAN_TO_WATCH -> chipColors.goldSolidBg
                                TvWatchStatus.UNWATCHED -> MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            selectedLabelColor = selectedFg,
                            selectedLeadingIconColor = selectedFg
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = chipColors.neutralChipBorder,
                            selectedBorderColor = selectedBorder
                        ),
                        modifier = Modifier.testTag("chip_season_status_${status.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Watched progress bar for this season
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.ui_season_progress),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                Text(
                    text = stringResource(R.string.ui_of_episodes, (season.watchedEpisodesCount).toString(), (season.episodeCount).toString(), ((season.progressFraction * 100).toInt()).toString()),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = chipColors.cyanAccent,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { season.progressFraction },
                drawStopIndicator = {},
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = chipColors.goldSolidBg,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Quick Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Mark All Watched Button
                OutlinedButton(
                    onClick = {
                        viewModel.setSeasonWatchStatus(media, season.seasonNumber, TvWatchStatus.WATCHED)
                    },
                    shape = WpShapes.medium,
                    border = BorderStroke(1.dp, chipColors.neutralChipBorder),
                    modifier = Modifier.heightIn(min = 48.dp)
                        .weight(1f)
                        .testTag("btn_mark_all_season_watched")
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.ui_mark_all_watched),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Play S{x}:E1 Direct Streaming Button — only once the season has started airing.
                val seasonAired = remember(season.airDate) { SeasonProgressRules.hasAired(season.airDate, todayIsoDate()) }
                if (streamAndFree.isNotEmpty() && seasonAired) {
                    val provider = streamAndFree.first()
                    Button(
                        onClick = {
                            WatchProviderLauncher.launchProvider(
                                context = context,
                                providerName = provider.name,
                                mediaId = media.id,
                                title = media.title,
                                releaseYear = media.releaseYear,
                                webLink = provider.webLink ?: providersInfo.justWatchLink,
                                regionCode = providersInfo.regionCode,
                                seasonNumber = season.seasonNumber,
                                episodeNumber = 1
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WatchPilotColors.current.goldSolidBg,
                            contentColor = WatchPilotColors.current.onGoldSolid
                        ),
                        shape = WpShapes.medium,
                        modifier = Modifier.startFocus().heightIn(min = 48.dp)
                            .weight(1.1f)
                            .testTag("btn_play_s1_direct")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.ui_play_s_e1, (season.seasonNumber).toString()),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/** Shown in place of seasons or episodes that couldn't be loaded. [onRetry] is null when asking again can't help. */
@Composable
internal fun EpisodesNotLoaded(onRetry: (() -> Unit)?, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.ui_episodes_not_available),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (onRetry != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Button(colors = wpButtonColors(), onClick = onRetry, modifier = Modifier.testTag("button_retry_episodes")) {
                Text(stringResource(R.string.ui_try_again))
            }
        }
    }
}

@Composable
private fun MarkUpToHint(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.mark_up_to_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(bottom = 4.dp)
    )
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun EpisodeCard(
    episode: EpisodeItem,
    media: MediaEntity,
    streamProviders: List<com.example.data.model.WatchProviderItem>,
    showStreamOverlay: Boolean = true,
    onStatusChange: (TvWatchStatus) -> Unit,
    onClick: () -> Unit,
    onPlayClick: (com.example.data.model.WatchProviderItem?) -> Unit,
    modifier: Modifier = Modifier,
    /** Long-press: mark everything up to this episode watched. */
    onLongClick: (() -> Unit)? = null
) {
    val aired = remember(episode.airDate) { SeasonProgressRules.hasAired(episode.airDate, todayIsoDate()) }
    Card(
        shape = WpShapes.medium,
        colors = wpCardColors(alpha = if (episode.watchStatus == TvWatchStatus.WATCHED) 0.75f else 1f),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick?.takeIf { aired },
                onLongClickLabel = if (onLongClick != null && aired) stringResource(R.string.mark_up_to_confirm) else null
            )
            .testTag("episode_card_${episode.seasonNumber}_${episode.episodeNumber}")
    ) {
        Column {
            // Still Image Thumbnail with Duration and Play Button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
            ) {
                AsyncImage(
                    model = episode.stillUrl.ifBlank { media.backdropUrl },
                    contentDescription = episode.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                // Dark gradient
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.3f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.75f)
                                )
                            )
                        )
                )

                // Episode Number Badge
                Surface(
                    shape = WpShapes.small,
                    color = Color.Black.copy(alpha = 0.75f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.ui_episode, (episode.episodeNumber).toString()),
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodySmall,
                        color = CinemaGold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                // Runtime Badge
                if (episode.runtimeMinutes > 0) {
                    Surface(
                        shape = WpShapes.small,
                        color = Color.Black.copy(alpha = 0.75f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.ui_min, (episode.runtimeMinutes).toString()),
                            fontWeight = FontWeight.Medium,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Consolidated Play / Stream Button Overlay. An episode that is not out yet has
                // nothing to play, so it says when it comes out instead.
                if (!aired) {
                    Surface(
                        shape = WpShapes.small,
                        color = Color.Black.copy(alpha = 0.8f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .testTag("badge_not_out_ep_${episode.episodeNumber}")
                    ) {
                        Text(
                            text = stringResource(R.string.ui_episode_out_on, friendlyAirDate(episode.airDate)),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = CinemaGold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                } else if (showStreamOverlay) {
                    Surface(
                        shape = CircleShape,
                        color = CinemaGold.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(46.dp)
                            .clickable { onPlayClick(streamProviders.firstOrNull()) }
                            .testTag("btn_stream_ep_${episode.episodeNumber}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Play or Stream Episode",
                                tint = Color.Black,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                // Title and Air Date at bottom of thumbnail
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                ) {
                    Text(
                        text = episode.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (episode.airDate.isNotBlank()) {
                        Text(
                            text = episode.airDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            // Episode Body
            Column(modifier = Modifier.padding(12.dp)) {
                if (episode.overview.isNotBlank()) {
                    Text(
                        text = episode.overview,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Interactive Watch Status Buttons
                val epCardColors = WatchPilotColors.current
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    listOf(
                        TvWatchStatus.WATCHED to "Watched",
                        TvWatchStatus.WATCHING to "Watching",
                        TvWatchStatus.PLAN_TO_WATCH to "Plan to watch"
                    ).filter { (status, _) -> episodeStatusOffered(status, aired, episode.watchStatus) }
                        .forEach { (status, label) ->
                        val isSelected = episode.watchStatus == status
                        val selectedBg = when (status) {
                            TvWatchStatus.WATCHED -> epCardColors.greenSolidBg
                            TvWatchStatus.WATCHING -> epCardColors.cyanSolidBg
                            TvWatchStatus.PLAN_TO_WATCH -> epCardColors.goldSolidBg
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                        val selectedFg = when (status) {
                            TvWatchStatus.WATCHED -> epCardColors.onGreenSolid
                            TvWatchStatus.WATCHING -> epCardColors.onCyanSolid
                            TvWatchStatus.PLAN_TO_WATCH -> epCardColors.onGoldSolid
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        val selectedBorder = when (status) {
                            TvWatchStatus.WATCHED -> epCardColors.greenChipBorder
                            TvWatchStatus.WATCHING -> epCardColors.cyanChipBorder
                            TvWatchStatus.PLAN_TO_WATCH -> epCardColors.goldChipBorder
                            else -> epCardColors.neutralChipBorder
                        }
                        Surface(
                            shape = WpShapes.small,
                            color = if (isSelected) selectedBg else epCardColors.neutralChipContainer,
                            border = BorderStroke(1.dp, if (isSelected) selectedBorder else epCardColors.neutralChipBorder),
                            modifier = Modifier
                                .clickable {
                                    val next = if (isSelected) TvWatchStatus.UNWATCHED else status
                                    onStatusChange(next)
                                }
                                .testTag("btn_ep_${episode.episodeNumber}_${status.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = when (status) {
                                        TvWatchStatus.WATCHED -> Icons.Default.Check
                                        TvWatchStatus.WATCHING -> Icons.Default.Visibility
                                        TvWatchStatus.PLAN_TO_WATCH -> Icons.Default.Bookmark
                                        else -> Icons.Default.Close
                                    },
                                    contentDescription = null,
                                    tint = if (isSelected) selectedFg else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) selectedFg else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EpisodeDetailDialog(
    episode: EpisodeItem,
    media: MediaEntity,
    streamProviders: List<com.example.data.model.WatchProviderItem>,
    onDismiss: () -> Unit,
    onStatusChange: (TvWatchStatus) -> Unit,
    onPlayClick: (com.example.data.model.WatchProviderItem?) -> Unit
) {
    val aired = remember(episode.airDate) { SeasonProgressRules.hasAired(episode.airDate, todayIsoDate()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.focusRing(),
        title = null,
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Still Image
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(WpShapes.medium)
                        .background(Color.Black)
                ) {
                    AsyncImage(
                        model = episode.stillUrl.ifBlank { media.backdropUrl },
                        contentDescription = episode.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )

                    Surface(
                        shape = WpShapes.small,
                        color = Color.Black.copy(alpha = 0.75f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.ui_s_e_2, (episode.seasonNumber).toString(), (episode.episodeNumber).toString()),
                            color = CinemaGold,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = episode.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Only what is known: an episode seen offline may have just its number.
                    val facts = listOfNotNull(
                        if (episode.runtimeMinutes > 0) stringResource(R.string.ui_min, episode.runtimeMinutes.toString()) else null,
                        episode.airDate.ifBlank { null }
                    )
                    if (facts.isNotEmpty()) {
                        Text(
                            text = facts.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (episode.rating > 0f) {
                        val ratingColors = WatchPilotColors.current
                        if (facts.isNotEmpty()) Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Star, null, tint = ratingColors.goldAccent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = formatRating(episode.rating),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ratingColors.goldAccent
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.ui_episode_synopsis),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = episode.overview.ifBlank { "No detailed synopsis available for this episode." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp
                )

                if (episode.director.isNotBlank() || episode.writer.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.ui_credits),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    if (episode.director.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.ui_director, (episode.director).toString()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (episode.writer.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.ui_writer, (episode.writer).toString()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(R.string.ui_watch_status),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))

                val epChipColors = WatchPilotColors.current
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        TvWatchStatus.WATCHED to "Watched",
                        TvWatchStatus.WATCHING to "Watching",
                        TvWatchStatus.PLAN_TO_WATCH to "Plan to watch"
                    ).filter { (status, _) -> episodeStatusOffered(status, aired, episode.watchStatus) }
                        .forEach { (status, label) ->
                        val isSelected = episode.watchStatus == status
                        val selectedFg = when (status) {
                            TvWatchStatus.WATCHED -> epChipColors.onGreenSolid
                            TvWatchStatus.WATCHING -> epChipColors.onCyanSolid
                            TvWatchStatus.PLAN_TO_WATCH -> epChipColors.onGoldSolid
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        val selectedBorder = when (status) {
                            TvWatchStatus.WATCHED -> epChipColors.greenChipBorder
                            TvWatchStatus.WATCHING -> epChipColors.cyanChipBorder
                            TvWatchStatus.PLAN_TO_WATCH -> epChipColors.goldChipBorder
                            else -> epChipColors.neutralChipBorder
                        }
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                val next = if (isSelected) TvWatchStatus.UNWATCHED else status
                                onStatusChange(next)
                            },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = epChipColors.neutralChipContainer,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedContainerColor = when (status) {
                                    TvWatchStatus.WATCHED -> epChipColors.greenSolidBg
                                    TvWatchStatus.WATCHING -> epChipColors.cyanSolidBg
                                    TvWatchStatus.PLAN_TO_WATCH -> epChipColors.goldSolidBg
                                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                selectedLabelColor = selectedFg
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = epChipColors.neutralChipBorder,
                                selectedBorderColor = selectedBorder
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (!aired) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.ui_episode_not_out_yet),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.ui_episode_not_out_yet_detail, friendlyAirDate(episode.airDate)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (streamProviders.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.ui_stream_this_episode),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        streamProviders.forEach { provider ->
                            FilledTonalButton(
                                onClick = { onPlayClick(provider) },
                                shape = WpShapes.medium,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = epChipColors.neutralChipContainer,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                border = BorderStroke(1.dp, epChipColors.neutralChipBorder),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(provider.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val doneColors = WatchPilotColors.current
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = doneColors.goldSolidBg, contentColor = doneColors.onGoldSolid),
                shape = WpShapes.medium,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.ui_done), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    )
}

/** Today as yyyy-MM-dd, the format TMDB air dates use. */
private fun todayIsoDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

/** "2026-12-16" -> "Wed, 16 Dec" in the phone's language; anything else is shown as it is. */
private fun friendlyAirDate(isoDate: String): String = runCatching {
    val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(isoDate)
    parsed?.let { SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(it) }
}.getOrNull() ?: isoDate

/**
 * An episode that is not out yet can only be planned. A status it already has stays visible so
 * it can still be cleared.
 */
private fun episodeStatusOffered(status: TvWatchStatus, aired: Boolean, current: TvWatchStatus): Boolean =
    aired || status == TvWatchStatus.PLAN_TO_WATCH || status == current
