package com.example.ui.screens

import com.example.ui.components.TitleExtrasSections

import com.example.ui.components.icon
import androidx.compose.ui.res.stringResource
import com.example.ui.theme.WpShapes
import com.example.ui.components.formatRating
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.res.painterResource
import coil.request.ImageRequest
import com.example.R
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.zIndex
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.MediaEntity
import com.example.data.model.MediaType
import com.example.data.model.WatchProviderItem
import com.example.data.model.WatchProviderType
import com.example.data.model.WatchProvidersInfo
import com.example.data.model.WatchStatus
import com.example.ui.components.RatingReviewDialog
import com.example.ui.components.WatchStatusPill
import com.example.ui.components.WatchlistSelectDialog
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.WatchPilotColors
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.example.data.model.CastMemberItem
import com.example.data.model.MonetizationState
import com.example.data.model.RegionalDefaults
import com.example.data.model.SeasonItem
import com.example.data.model.TitleAiBriefUiState
import com.example.data.model.TvWatchStatus
import com.example.ui.components.RewardedTrialPassBanner
import com.example.ui.util.LocalAdaptiveLayoutInfo
import com.example.ui.viewmodel.MediaViewModel
import com.example.util.FeatureFlags
import com.example.util.EpisodeAlerts
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.widget.Toast
import android.os.Build
import android.content.pm.PackageManager
import android.Manifest
import com.example.util.WatchProviderLauncher

@Composable
fun MediaDetailScreen(
    media: MediaEntity,
    viewModel: MediaViewModel,
    availableCollections: List<String>,
    effectiveRegionCode: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val activeWatchProviders by viewModel.activeWatchProviders.collectAsStateWithLifecycle()
    val isLoadingWatchProviders by viewModel.isLoadingWatchProviders.collectAsStateWithLifecycle()
    val currentMediaCast by viewModel.currentMediaCast.collectAsStateWithLifecycle()
    val seasons by viewModel.currentTvSeasons.collectAsStateWithLifecycle()
    val isLoadingSeasons by viewModel.isLoadingSeasons.collectAsStateWithLifecycle()
    val userPrefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val showStreamingProviders = userPrefs.showStreamingProviders
    val monetizationState by viewModel.monetizationState.collectAsStateWithLifecycle()
    val titleAiBriefs by viewModel.titleAiBriefs.collectAsStateWithLifecycle()
    val aiBriefState = titleAiBriefs[media.id] ?: TitleAiBriefUiState.Idle

    val episodeAlertShows by viewModel.episodeAlertShows.collectAsStateWithLifecycle()
    val episodeAlertPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.toggleEpisodeAlert(media.id)
        } else {
            Toast.makeText(context, "Allow notifications to get episode alerts", Toast.LENGTH_LONG).show()
        }
    }
    var showRatingDialog by remember { mutableStateOf(false) }
    var showWatchlistDialog by remember { mutableStateOf(false) }
    var confirmMarkAllWatched by remember(media.id) { mutableStateOf(false) }
    // Marking a partly watched show complete overwrites episode history, so ask first.
    val requestStatus: (WatchStatus) -> Unit = { status ->
        val partlyWatched = media.getMediaTypeEnum() == MediaType.TV_SHOW &&
            media.watchedEpisodes in 1 until media.totalEpisodes
        if (status == WatchStatus.COMPLETED && partlyWatched) {
            confirmMarkAllWatched = true
        } else {
            viewModel.updateStatus(media.id, status)
        }
    }

    val isMovie = media.getMediaTypeEnum() == MediaType.MOVIE
    val maxSeasons = maxOf(1, media.totalSeasons, seasons.count { it.seasonNumber > 0 })
    val totalEpisodes = maxOf(1, media.totalEpisodes)

    val nextUpTarget = remember(media.id, media.watchedEpisodes, totalEpisodes, maxSeasons, seasons) {
        val regularSeasons = seasons.filter { it.seasonNumber > 0 }.ifEmpty { seasons }.sortedBy { it.seasonNumber }
        if (regularSeasons.isNotEmpty()) {
            val seasonsWatchedSum = regularSeasons.sumOf { it.watchedEpisodesCount }
            var pendingDelta = (media.watchedEpisodes - seasonsWatchedSum).coerceAtLeast(0)
            var resolved: Pair<Int, Int>? = null
            for (seasonItem in regularSeasons) {
                if (seasonItem.episodeCount <= 0) continue
                val effectiveSeasonWatched = (seasonItem.watchedEpisodesCount + pendingDelta)
                    .coerceAtMost(seasonItem.episodeCount)
                pendingDelta = (pendingDelta - (effectiveSeasonWatched - seasonItem.watchedEpisodesCount))
                    .coerceAtLeast(0)
                if (effectiveSeasonWatched < seasonItem.episodeCount) {
                    resolved = seasonItem.seasonNumber to (effectiveSeasonWatched + 1)
                    break
                }
            }
            resolved ?: (1 to 1)
        } else {
            val epsPerSeason = maxOf(1, (totalEpisodes + maxSeasons - 1) / maxSeasons)
            if (media.watchedEpisodes < totalEpisodes) {
                val s = ((media.watchedEpisodes / epsPerSeason) + 1).coerceIn(1, maxSeasons)
                val e = ((media.watchedEpisodes % epsPerSeason) + 1).coerceAtLeast(1)
                s to e
            } else {
                1 to 1
            }
        }
    }
    val nextUpSeason = nextUpTarget.first
    val nextUpEpisode = nextUpTarget.second

    // Interactive Season and Episode selection for TV series direct playback
    var hasCustomPlaybackTarget by remember(media.id) { mutableStateOf(false) }
    var selectedSeason by remember(media.id) { mutableIntStateOf(nextUpSeason) }
    var selectedEpisode by remember(media.id) { mutableIntStateOf(nextUpEpisode) }

    LaunchedEffect(media.id, nextUpSeason, nextUpEpisode) {
        if (!hasCustomPlaybackTarget) {
            selectedSeason = nextUpSeason
            selectedEpisode = nextUpEpisode
        }
    }

    val maxEpisodesInSelectedSeason = remember(seasons, selectedSeason) {
        seasons.find { it.seasonNumber == selectedSeason }?.episodeCount?.takeIf { it > 0 }
    }

    val adaptive = LocalAdaptiveLayoutInfo.current
    val tabletMaxWidth = if (adaptive.isExpanded) 1140.dp else 760.dp

    val providersInfo = activeWatchProviders ?: remember(media, effectiveRegionCode) {
        media.getWatchProvidersInfo(effectiveRegionCode)
    }
    val streamAndFree = (providersInfo.stream + providersInfo.free).distinctBy { it.name }
    val displayCast = remember(currentMediaCast, media.cast) {
        if (currentMediaCast.isNotEmpty()) {
            currentMediaCast
        } else {
            media.getCastList().map { CastMemberItem(name = it) }
        }
    }

    val detailScroll = rememberScrollState()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val statusInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val headerHeight = (if (adaptive.isTabletOrWide) 340.dp else 280.dp) + statusInset

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("media_detail_screen")
    ) {
        // The page draws behind the status bar for the full-bleed backdrop. Once the backdrop has
        // scrolled away, fade in a solid strip so the clock and icons never sit on top of content.
        val statusScrimAlpha by remember(density, headerHeight, statusInset) {
            derivedStateOf {
                with(density) {
                    val fade = 48.dp.toPx()
                    val start = (headerHeight - statusInset).toPx() - fade
                    ((detailScroll.value - start) / fade).coerceIn(0f, 1f)
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(statusInset)
                .zIndex(1f)
                .background(MaterialTheme.colorScheme.background.copy(alpha = statusScrimAlpha))
                .testTag("detail_status_scrim")
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(detailScroll)
                .padding(bottom = 60.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Backdrop Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(
                        (if (adaptive.isTabletOrWide) 340.dp else 280.dp) +
                            WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                    )
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.banner_cinema),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                val backdropSource = media.backdropUrl.ifBlank { media.posterUrl }
                if (backdropSource.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(backdropSource)
                            .crossfade(true)
                            .build(),
                        contentDescription = media.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.Center
                    )
                }

                // Scrim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.5f),
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.background
                                )
                            )
                        )
                )

                // Back and Favorite Buttons in Status Bar Area
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (adaptive.isTabletOrWide) Modifier.widthIn(max = tabletMaxWidth).align(Alignment.TopCenter) else Modifier)
                        .statusBarsPadding()
                        .padding(horizontal = if (adaptive.isTabletOrWide) 24.dp else 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                            .testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!isMovie && EpisodeAlerts.supports(media.id)) {
                            val alertOn = media.id in episodeAlertShows
                            IconButton(
                                onClick = {
                                    if (!alertOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        episodeAlertPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        viewModel.toggleEpisodeAlert(media.id)
                                    }
                                },
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                    .testTag("detail_episode_alert_button")
                            ) {
                                Icon(
                                    imageVector = if (alertOn) Icons.Default.NotificationsActive else Icons.Outlined.NotificationsNone,
                                    contentDescription = if (alertOn) "Turn off new episode alerts" else "Alert me about new episodes",
                                    tint = if (alertOn) WatchPilotColors.current.goldSolidBg else Color.White
                                )
                            }
                        }
                        IconButton(
                            onClick = { viewModel.toggleFavorite(media.id, media.isFavorite) },
                            modifier = Modifier
                                .size(40.dp)
                                .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                .testTag("detail_fav_button")
                        ) {
                            Icon(
                                imageVector = if (media.isFavorite) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (media.isFavorite) CinemaRed else Color.White
                            )
                        }
                    }
                }

                // Poster & Title Row Floating over bottom of backdrop
                Row(
                    modifier = Modifier
                        .align(if (adaptive.isTabletOrWide) Alignment.BottomCenter else Alignment.BottomStart)
                        .then(if (adaptive.isTabletOrWide) Modifier.fillMaxWidth().widthIn(max = tabletMaxWidth) else Modifier)
                        .padding(horizontal = if (adaptive.isTabletOrWide) 24.dp else 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .width(if (adaptive.isTabletOrWide) 134.dp else 105.dp)
                            .aspectRatio(2f / 3f)
                            .clip(WpShapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isMovie) Icons.Default.Movie else Icons.Default.Tv,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        val posterSource = media.posterUrl.ifBlank { media.backdropUrl }
                        if (posterSource.isNotBlank()) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(posterSource)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = media.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.Center
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column {
                        val heroColors = WatchPilotColors.current
                        Surface(
                            shape = WpShapes.small,
                            color = if (isMovie) heroColors.goldSolidBg else heroColors.cyanSolidBg
                        ) {
                            Text(
                                text = if (isMovie) "MOVIE" else "TV SERIES",
                                color = if (isMovie) heroColors.onGoldSolid else heroColors.onCyanSolid,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = media.title,
                            style = if (adaptive.isTabletOrWide) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        Text(
                            text = listOfNotNull(
                                media.releaseYear.takeIf { it > 0 }?.toString(),
                                if (media.getMediaTypeEnum() == MediaType.MOVIE) media.runtimeMinutes.takeIf { it > 0 }?.let { "$it min" }
                                else if (media.totalSeasons > 0 && media.totalEpisodes > 0) "${media.totalSeasons} Seasons, ${media.totalEpisodes} Eps" else null
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (adaptive.useTwoPaneLayout) {
                // Tablet Expanded Two-Pane Details Body
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = tabletMaxWidth)
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // Left Pane: Genres, Rating & Review, Collection, Synopsis, Creator, Cast
                    Column(modifier = Modifier.weight(1.06f)) {
                        MediaGenresAndOriginStrip(media = media, isTablet = true)
                        Spacer(modifier = Modifier.height(16.dp))
                        MediaSynopsisAndCastSection(
                            media = media,
                            displayCast = displayCast,
                            onCastClick = { viewModel.openCastMember(it) }
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        MediaRatingAndReviewCard(
                            media = media,
                            onEditRating = { if (viewModel.requireAccount("Sign in to save your ratings and reviews.")) showRatingDialog = true }
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        MediaCustomCollectionCard(
                            media = media,
                            onChangeClick = { if (viewModel.requireAccount("Sign in to save your lists.")) showWatchlistDialog = true }
                        )
                        if (FeatureFlags.ENABLE_AI_FEATURES) {
                            Spacer(modifier = Modifier.height(16.dp))
                            MediaAiCompanionCard(
                                isMovie = isMovie,
                                monetizationState = monetizationState,
                                briefState = aiBriefState,
                                onGenerate = { viewModel.generateTitleAiBrief(media) },
                                onOpenPaywall = {
                                    viewModel.openPaywall(
                                        "Unlock unlimited Spoiler-Free AI Recaps & Personal Watch-Fit briefs with WatchPilot Pro."
                                    )
                                },
                                onRewardEarned = { viewModel.grantRewardedTrialPass("media_detail_recap") }
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        TitleExtrasSections(media = media, viewModel = viewModel)
                    }

                    // Right Pane: Where to Watch, Watch Status, Episode Progress, Seasons
                    Column(modifier = Modifier.weight(0.94f)) {
                        if (showStreamingProviders) {
                            MediaWhereToWatchCard(
                                media = media,
                                isMovie = isMovie,
                                effectiveRegionCode = effectiveRegionCode,
                                providersInfo = providersInfo,
                                streamAndFree = streamAndFree,
                                isLoadingWatchProviders = isLoadingWatchProviders,
                                maxSeasons = maxSeasons,
                                selectedSeason = selectedSeason,
                                selectedEpisode = selectedEpisode,
                                maxEpisodesInSelectedSeason = maxEpisodesInSelectedSeason,
                                onSelectSeason = { newSeason ->
                                    hasCustomPlaybackTarget = true
                                    selectedSeason = newSeason
                                    selectedEpisode = 1
                                },
                                onSelectEpisode = { newEpisode ->
                                    hasCustomPlaybackTarget = true
                                    selectedEpisode = newEpisode
                                }
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        MediaWatchStatusSelectorSection(
                            media = media,
                            isTablet = true,
                            onUpdateStatus = requestStatus
                        )

                        if (media.getMediaTypeEnum() == MediaType.TV_SHOW && media.totalEpisodes > 0) {
                            Spacer(modifier = Modifier.height(16.dp))
                            MediaEpisodeProgressCard(
                                media = media,
                                maxSeasons = maxSeasons,
                                nextUpSeason = nextUpSeason,
                                nextUpEpisode = nextUpEpisode,
                                showStreamingProviders = showStreamingProviders,
                                streamAndFree = streamAndFree,
                                providersInfo = providersInfo,
                                selectedSeason = selectedSeason,
                                selectedEpisode = selectedEpisode,
                                onSetWatchedEpisodes = { count -> viewModel.setWatchedEpisodes(media.id, count) },
                                onIncrementEpisode = { viewModel.incrementEpisode(media.id) }
                            )
                        }

                        if (media.getMediaTypeEnum() == MediaType.TV_SHOW) {
                            Spacer(modifier = Modifier.height(16.dp))
                            MediaSeasonsSection(
                                media = media,
                                seasons = seasons,
                                isLoadingSeasons = isLoadingSeasons,
                                onSetSeasonStatus = { sNum, status ->
                                    viewModel.setSeasonWatchStatus(media, sNum, status)
                                },
                                onOpenSeasonDetail = { seasonItem ->
                                    viewModel.openSeasonDetail(media, seasonItem)
                                }
                            )
                        }
                    }
                }
            } else {
                // Phone (Compact) & Tablet Medium Single-Column Details Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (adaptive.isTabletOrWide) Modifier.widthIn(max = tabletMaxWidth) else Modifier)
                        .padding(horizontal = if (adaptive.isTabletOrWide) 24.dp else 16.dp, vertical = 12.dp)
                ) {
                    MediaGenresAndOriginStrip(media = media, isTablet = adaptive.isTabletOrWide)

                    Spacer(modifier = Modifier.height(12.dp))

                    if (showStreamingProviders) {
                        MediaWhereToWatchCard(
                            media = media,
                            isMovie = isMovie,
                            effectiveRegionCode = effectiveRegionCode,
                            providersInfo = providersInfo,
                            streamAndFree = streamAndFree,
                            isLoadingWatchProviders = isLoadingWatchProviders,
                            maxSeasons = maxSeasons,
                            selectedSeason = selectedSeason,
                            selectedEpisode = selectedEpisode,
                            maxEpisodesInSelectedSeason = maxEpisodesInSelectedSeason,
                            onSelectSeason = { newSeason ->
                                hasCustomPlaybackTarget = true
                                selectedSeason = newSeason
                                selectedEpisode = 1
                            },
                            onSelectEpisode = { newEpisode ->
                                hasCustomPlaybackTarget = true
                                selectedEpisode = newEpisode
                            }
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    MediaSynopsisAndCastSection(
                        media = media,
                        displayCast = displayCast,
                        onCastClick = { viewModel.openCastMember(it) }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    MediaWatchStatusSelectorSection(
                        media = media,
                        isTablet = adaptive.isTabletOrWide,
                        onUpdateStatus = requestStatus
                    )

                    if (media.getMediaTypeEnum() == MediaType.TV_SHOW && media.totalEpisodes > 0) {
                        Spacer(modifier = Modifier.height(16.dp))
                        MediaEpisodeProgressCard(
                            media = media,
                            maxSeasons = maxSeasons,
                            nextUpSeason = nextUpSeason,
                            nextUpEpisode = nextUpEpisode,
                            showStreamingProviders = showStreamingProviders,
                            streamAndFree = streamAndFree,
                            providersInfo = providersInfo,
                            selectedSeason = selectedSeason,
                            selectedEpisode = selectedEpisode,
                            onSetWatchedEpisodes = { count -> viewModel.setWatchedEpisodes(media.id, count) },
                            onIncrementEpisode = { viewModel.incrementEpisode(media.id) }
                        )
                    }

                    if (media.getMediaTypeEnum() == MediaType.TV_SHOW) {
                        Spacer(modifier = Modifier.height(16.dp))
                        MediaSeasonsSection(
                            media = media,
                            seasons = seasons,
                            isLoadingSeasons = isLoadingSeasons,
                            onSetSeasonStatus = { sNum, status ->
                                viewModel.setSeasonWatchStatus(media, sNum, status)
                            },
                            onOpenSeasonDetail = { seasonItem ->
                                viewModel.openSeasonDetail(media, seasonItem)
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    MediaRatingAndReviewCard(
                        media = media,
                        onEditRating = { if (viewModel.requireAccount("Sign in to save your ratings and reviews.")) showRatingDialog = true }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    MediaCustomCollectionCard(
                        media = media,
                        onChangeClick = { if (viewModel.requireAccount("Sign in to save your lists.")) showWatchlistDialog = true }
                    )

                    if (FeatureFlags.ENABLE_AI_FEATURES) {
                        Spacer(modifier = Modifier.height(16.dp))

                        MediaAiCompanionCard(
                            isMovie = isMovie,
                            monetizationState = monetizationState,
                            briefState = aiBriefState,
                            onGenerate = { viewModel.generateTitleAiBrief(media) },
                            onOpenPaywall = {
                                viewModel.openPaywall(
                                    "Unlock unlimited Spoiler-Free AI Recaps & Personal Watch-Fit briefs with WatchPilot Pro."
                                )
                            },
                            onRewardEarned = { viewModel.grantRewardedTrialPass("media_detail_recap") }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    TitleExtrasSections(media = media, viewModel = viewModel)
                }
            }
        }
    }

    // Dialogs
    if (confirmMarkAllWatched) {
        AlertDialog(
            onDismissRequest = { confirmMarkAllWatched = false },
            title = { Text(stringResource(R.string.ui_mark_all_episodes_watched)) },
            text = {
                Text(stringResource(R.string.ui_you_have_watched_of_this_marks, (media.watchedEpisodes).toString(), (media.totalEpisodes).toString()))
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmMarkAllWatched = false
                    viewModel.updateStatus(media.id, WatchStatus.COMPLETED)
                }) { Text(stringResource(R.string.ui_mark_all), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            },
            dismissButton = {
                TextButton(onClick = { confirmMarkAllWatched = false }) { Text(stringResource(R.string.ui_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        )
    }

    if (showRatingDialog) {
        RatingReviewDialog(
            mediaTitle = media.title,
            currentRating = media.userRating,
            currentReview = media.userReview,
            onDismiss = { showRatingDialog = false },
            onSave = { rating, review ->
                viewModel.updateRatingAndReview(media.id, rating, review)
                showRatingDialog = false
            }
        )
    }

    if (showWatchlistDialog) {
        WatchlistSelectDialog(
            currentWatchlist = media.customWatchlist,
            availableCollections = availableCollections,
            onDismiss = { showWatchlistDialog = false },
            onSelect = { selectedCol ->
                viewModel.setCustomWatchlist(media.id, selectedCol)
                showWatchlistDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MediaGenresAndOriginStrip(
    media: MediaEntity,
    isTablet: Boolean
) {
    val stripColors = WatchPilotColors.current
    if (isTablet) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = WpShapes.medium,
                color = stripColors.cyanChipContainer,
                border = BorderStroke(1.dp, stripColors.cyanChipBorder)
            ) {
                Text(
                    text = "${media.getOriginFlag()} ${media.originCountry} • ${media.getLanguageFlagAndName()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = stripColors.cyanAccent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            media.getGenreList().forEach { genre ->
                Surface(
                    shape = WpShapes.medium,
                    color = stripColors.neutralChipContainer,
                    border = BorderStroke(1.dp, stripColors.neutralChipBorder)
                ) {
                    Text(
                        text = genre,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Origin and Language Badges
            Surface(
                shape = WpShapes.medium,
                color = stripColors.cyanChipContainer,
                border = BorderStroke(1.dp, stripColors.cyanChipBorder)
            ) {
                Text(
                    text = "${media.getOriginFlag()} ${media.originCountry} • ${media.getLanguageFlagAndName()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = stripColors.cyanAccent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            media.getGenreList().forEach { genre ->
                Surface(
                    shape = WpShapes.medium,
                    color = stripColors.neutralChipContainer,
                    border = BorderStroke(1.dp, stripColors.neutralChipBorder)
                ) {
                    Text(
                        text = genre,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaWhereToWatchCard(
    media: MediaEntity,
    isMovie: Boolean,
    effectiveRegionCode: String,
    providersInfo: WatchProvidersInfo,
    streamAndFree: List<WatchProviderItem>,
    isLoadingWatchProviders: Boolean,
    maxSeasons: Int,
    selectedSeason: Int,
    selectedEpisode: Int,
    maxEpisodesInSelectedSeason: Int?,
    onSelectSeason: (Int) -> Unit,
    onSelectEpisode: (Int) -> Unit
) {
    val context = LocalContext.current
    val whereColors = WatchPilotColors.current
    Card(
        shape = WpShapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_where_to_watch")
    ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LiveTv,
                                    contentDescription = null,
                                    tint = whereColors.goldAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.ui_where_to_watch),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Region badge
                            Surface(
                                shape = WpShapes.medium,
                                color = whereColors.goldChipContainer,
                                border = BorderStroke(1.dp, whereColors.goldChipBorder)
                            ) {
                                Text(
                                    text = "${RegionalDefaults.supportedRegions.find { it.code.equals(effectiveRegionCode, ignoreCase = true) }?.flag ?: "🌐"} ${RegionalDefaults.getRegionLabel(effectiveRegionCode)}",
                                    color = whereColors.goldAccent,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // TV Series Season & Episode Selector for direct playback deep linking
                        if (!isMovie) {
                            Surface(
                                shape = WpShapes.medium,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, whereColors.cyanChipBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp)
                                    .testTag("tv_episode_direct_selector")
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                             Text(
                                                 text = stringResource(R.string.ui_target_episode),
                                                 style = MaterialTheme.typography.labelLarge,
                                                 fontWeight = FontWeight.SemiBold,
                                                 color = MaterialTheme.colorScheme.onSurface
                                             )
                                             Text(
                                                 text = stringResource(R.string.ui_opens_in_selected_streaming_app),
                                                 style = MaterialTheme.typography.bodySmall,
                                                 color = MaterialTheme.colorScheme.onSurfaceVariant
                                             )
                                        }
                                        Surface(
                                            shape = WpShapes.small,
                                            color = whereColors.cyanChipContainer,
                                            border = BorderStroke(1.dp, whereColors.cyanChipBorder)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.ui_s_e, selectedSeason.toString(), selectedEpisode.toString()),
                                                color = whereColors.cyanAccent,
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CompactStepperControl(
                                            label = "Season",
                                            limitHint = if (maxSeasons > 1) "of $maxSeasons" else null,
                                            value = selectedSeason,
                                            canDecrement = selectedSeason > 1,
                                            canIncrement = selectedSeason < maxSeasons,
                                            onDecrement = {
                                                if (selectedSeason > 1) {
                                                    onSelectSeason(selectedSeason - 1)
                                                }
                                            },
                                            onIncrement = {
                                                if (selectedSeason < maxSeasons) {
                                                    onSelectSeason(selectedSeason + 1)
                                                }
                                            },
                                            decrementDescription = "Previous season",
                                            incrementDescription = "Next season",
                                            modifier = Modifier.weight(1f)
                                        )

                                        CompactStepperControl(
                                            label = "Episode",
                                            limitHint = maxEpisodesInSelectedSeason?.let { "of $it" },
                                            value = selectedEpisode,
                                            canDecrement = selectedEpisode > 1,
                                            canIncrement = maxEpisodesInSelectedSeason == null || selectedEpisode < maxEpisodesInSelectedSeason,
                                            onDecrement = {
                                                if (selectedEpisode > 1) {
                                                    onSelectEpisode(selectedEpisode - 1)
                                                }
                                            },
                                            onIncrement = {
                                                val maxEp = maxEpisodesInSelectedSeason
                                                if (maxEp == null || selectedEpisode < maxEp) {
                                                    onSelectEpisode(selectedEpisode + 1)
                                                }
                                            },
                                            decrementDescription = "Previous episode",
                                            incrementDescription = "Next episode",
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        if (isLoadingWatchProviders) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = whereColors.goldAccent,
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = stringResource(R.string.ui_checking_availability),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (streamAndFree.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = whereColors.greenAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isMovie) "STREAM NOW" else "WATCH S$selectedSeason:E$selectedEpisode NOW",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = whereColors.greenAccent
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                streamAndFree.forEach { provider ->
                                    Surface(
                                        shape = WpShapes.medium,
                                        color = whereColors.neutralChipContainer,
                                        border = BorderStroke(1.dp, whereColors.neutralChipBorder),
                                        shadowElevation = 1.dp,
                                        modifier = Modifier
                                            .clickable {
                                                WatchProviderLauncher.launchProvider(
                                                    context = context,
                                                    providerName = provider.name,
                                                    mediaId = media.id,
                                                    title = media.title,
                                                    releaseYear = media.releaseYear,
                                                    webLink = provider.webLink ?: providersInfo.justWatchLink,
                                                    regionCode = providersInfo.regionCode.ifBlank { effectiveRegionCode },
                                                    seasonNumber = if (isMovie) null else selectedSeason,
                                                    episodeNumber = if (isMovie) null else selectedEpisode
                                                )
                                            }
                                            .testTag("btn_watch_${provider.name.lowercase().replace(" ", "_")}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (provider.logoUrl != null) {
                                                AsyncImage(
                                                    model = provider.logoUrl,
                                                    contentDescription = provider.name,
                                                    modifier = Modifier
                                                        .size(24.dp)
                                                        .clip(WpShapes.small),
                                                    contentScale = ContentScale.Crop
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.PlayArrow,
                                                    contentDescription = null,
                                                    tint = whereColors.goldAccent,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Text(
                                                text = provider.name,
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Icon(
                                                imageVector = Icons.Default.OpenInNew,
                                                contentDescription = "Where to watch",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        val rentOrBuy = (providersInfo.rent + providersInfo.buy).distinctBy { it.name }
                        if (rentOrBuy.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.ShoppingCart,
                                    contentDescription = null,
                                    tint = whereColors.cyanAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.ui_rent_or_buy),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = whereColors.cyanAccent
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rentOrBuy.forEach { provider ->
                                    Surface(
                                        shape = WpShapes.small,
                                        color = whereColors.neutralChipContainer,
                                        border = BorderStroke(1.dp, whereColors.neutralChipBorder),
                                        modifier = Modifier
                                            .clickable {
                                                WatchProviderLauncher.launchProvider(
                                                    context = context,
                                                    providerName = provider.name,
                                                    mediaId = media.id,
                                                    title = media.title,
                                                    releaseYear = media.releaseYear,
                                                    webLink = provider.webLink ?: providersInfo.justWatchLink,
                                                    regionCode = providersInfo.regionCode.ifBlank { effectiveRegionCode },
                                                    seasonNumber = if (isMovie) null else selectedSeason,
                                                    episodeNumber = if (isMovie) null else selectedEpisode
                                                )
                                            }
                                            .testTag("btn_buy_${provider.name.lowercase().replace(" ", "_")}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (provider.logoUrl != null) {
                                                AsyncImage(
                                                    model = provider.logoUrl,
                                                    contentDescription = provider.name,
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .clip(WpShapes.small),
                                                    contentScale = ContentScale.Crop
                                                )
                                            }
                                            Text(
                                                text = provider.name,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (streamAndFree.isEmpty() && rentOrBuy.isEmpty() && !isLoadingWatchProviders) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.ui_not_on_subscription_in, (RegionalDefaults.getRegionLabel(effectiveRegionCode)).toString()),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            FilledTonalButton(
                                onClick = {
                                    WatchProviderLauncher.launchProvider(
                                        context = context,
                                        providerName = "",
                                        mediaId = "",
                                        title = media.title,
                                        releaseYear = media.releaseYear,
                                        regionCode = providersInfo.regionCode.ifBlank { effectiveRegionCode }
                                    )
                                },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = whereColors.neutralChipContainer,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                border = BorderStroke(1.dp, whereColors.neutralChipBorder),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("btn_search_digital_stores"),
                                shape = WpShapes.medium
                            ) {
                                Icon(
                                    imageVector = Icons.Default.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.ui_check_digital_stores), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.ui_availability_by_justwatch_data_by_tmdb),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        )
                    }
                }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MediaWatchStatusSelectorSection(
    media: MediaEntity,
    isTablet: Boolean,
    onUpdateStatus: (WatchStatus) -> Unit
) {
                Text(
                    text = stringResource(R.string.ui_watch_status),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                val statuses = remember {
                    listOf(
                        WatchStatus.PLAN_TO_WATCH,
                        WatchStatus.WATCHING,
                        WatchStatus.COMPLETED,
                        WatchStatus.ON_HOLD,
                        WatchStatus.DROPPED
                    )
                }

                val detailChipColors = WatchPilotColors.current
                if (isTablet) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        statuses.forEach { st ->
                            val isSelected = media.getWatchStatusEnum() == st
                            FilterChip(
                                selected = isSelected,
                                onClick = { onUpdateStatus(st) },
                                leadingIcon = { Icon(st.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = {
                                    Text(
                                        st.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = detailChipColors.neutralChipContainer,
                                    labelColor = MaterialTheme.colorScheme.onSurface,
                                    selectedContainerColor = detailChipColors.goldSolidBg,
                                    selectedLabelColor = detailChipColors.onGoldSolid,
                                    selectedLeadingIconColor = detailChipColors.onGoldSolid
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = detailChipColors.neutralChipBorder,
                                    selectedBorderColor = detailChipColors.goldChipBorder
                                )
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        statuses.forEach { st ->
                            val isSelected = media.getWatchStatusEnum() == st
                            FilterChip(
                                selected = isSelected,
                                onClick = { onUpdateStatus(st) },
                                leadingIcon = { Icon(st.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = {
                                    Text(
                                        st.label,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = detailChipColors.neutralChipContainer,
                                    labelColor = MaterialTheme.colorScheme.onSurface,
                                    selectedContainerColor = detailChipColors.goldSolidBg,
                                    selectedLabelColor = detailChipColors.onGoldSolid,
                                    selectedLeadingIconColor = detailChipColors.onGoldSolid
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = detailChipColors.neutralChipBorder,
                                    selectedBorderColor = detailChipColors.goldChipBorder
                                )
                            )
                        }
                    }
                }
}

@Composable
private fun MediaEpisodeProgressCard(
    media: MediaEntity,
    maxSeasons: Int,
    nextUpSeason: Int,
    nextUpEpisode: Int,
    showStreamingProviders: Boolean,
    streamAndFree: List<WatchProviderItem>,
    providersInfo: WatchProvidersInfo,
    selectedSeason: Int,
    selectedEpisode: Int,
    onSetWatchedEpisodes: (Int) -> Unit,
    onIncrementEpisode: () -> Unit
) {
    val context = LocalContext.current
    val progressColors = WatchPilotColors.current
    val hasStartedWatching = media.watchedEpisodes > 0
    val isSeriesCompleted = media.watchedEpisodes >= media.totalEpisodes
    val progressPercent = (media.progressFraction * 100).toInt().coerceIn(0, 100)

    Card(
        shape = WpShapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.ui_episode_progress),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.ui_watched, (media.watchedEpisodes).toString(), (media.totalEpisodes).toString()),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (hasStartedWatching) FontWeight.Bold else FontWeight.Medium,
                                        color = if (hasStartedWatching) {
                                            progressColors.cyanAccent
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    if (hasStartedWatching) {
                                        Surface(
                                            shape = WpShapes.small,
                                            color = if (isSeriesCompleted) progressColors.greenChipContainer else progressColors.goldChipContainer,
                                            border = BorderStroke(
                                                1.dp,
                                                if (isSeriesCompleted) progressColors.greenChipBorder else progressColors.goldChipBorder
                                            )
                                        ) {
                                            Text(
                                                text = "$progressPercent%",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isSeriesCompleted) progressColors.greenAccent else progressColors.goldAccent,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            LinearProgressIndicator(
                                progress = { media.progressFraction },
                                drawStopIndicator = {},
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape),
                                color = if (isSeriesCompleted) progressColors.greenSolidBg else progressColors.goldSolidBg,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            // Full-width Up Next summary row separated cleanly from action buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when {
                                        isSeriesCompleted -> "Completed"
                                        hasStartedWatching -> "Up next"
                                        else -> "Not started"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = when {
                                        isSeriesCompleted -> progressColors.greenAccent
                                        hasStartedWatching -> progressColors.cyanAccent
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                                Surface(
                                    shape = WpShapes.small,
                                    color = when {
                                        isSeriesCompleted -> progressColors.greenChipContainer
                                        hasStartedWatching -> progressColors.cyanChipContainer
                                        else -> progressColors.neutralChipContainer
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        when {
                                            isSeriesCompleted -> progressColors.greenChipBorder
                                            hasStartedWatching -> progressColors.cyanChipBorder
                                            else -> progressColors.neutralChipBorder
                                        }
                                    )
                                ) {
                                    Text(
                                        text = when {
                                            isSeriesCompleted -> "All watched"
                                            maxSeasons > 1 -> "S$nextUpSeason · E$nextUpEpisode"
                                            else -> "Episode $nextUpEpisode"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = when {
                                            isSeriesCompleted -> progressColors.greenAccent
                                            hasStartedWatching -> progressColors.cyanAccent
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Dedicated full-width Progress Actions row so buttons never clamp or wrap
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (hasStartedWatching) {
                                    Surface(
                                        shape = WpShapes.small,
                                        color = progressColors.neutralChipContainer,
                                        border = BorderStroke(1.dp, progressColors.neutralChipBorder),
                                        modifier = Modifier
                                            .heightIn(min = 40.dp)
                                            .clip(WpShapes.small)
                                            .clickable {
                                                onSetWatchedEpisodes(media.watchedEpisodes - 1)
                                            }
                                            .testTag("btn_undo_episode")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                                contentDescription = "Undo last watched episode",
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.ui_undo),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    shape = WpShapes.small,
                                    color = if (isSeriesCompleted) {
                                        progressColors.greenChipContainer
                                    } else {
                                        progressColors.cyanChipContainer
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSeriesCompleted) {
                                            progressColors.greenChipBorder
                                        } else {
                                            progressColors.cyanChipBorder
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 40.dp)
                                        .clip(WpShapes.small)
                                        .clickable(enabled = !isSeriesCompleted) {
                                            onIncrementEpisode()
                                        }
                                        .testTag("btn_mark_next_episode")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isSeriesCompleted) {
                                                Icons.Default.CheckCircle
                                            } else {
                                                Icons.Outlined.CheckCircle
                                            },
                                            contentDescription = if (isSeriesCompleted) {
                                                "All episodes watched"
                                            } else {
                                                "Mark episode $nextUpEpisode watched"
                                            },
                                            tint = if (isSeriesCompleted) progressColors.greenAccent else progressColors.cyanAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = when {
                                                isSeriesCompleted -> "All Watched"
                                                maxSeasons > 1 -> "Mark S$nextUpSeason·E$nextUpEpisode Watched"
                                                else -> "Mark E$nextUpEpisode Watched"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isSeriesCompleted) progressColors.greenAccent else progressColors.cyanAccent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            if (showStreamingProviders && streamAndFree.isNotEmpty()) {
                                val topProvider = streamAndFree.first()
                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(
                                    shape = WpShapes.small,
                                    color = progressColors.greenChipContainer,
                                    border = BorderStroke(1.dp, progressColors.greenChipBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(WpShapes.small)
                                        .clickable {
                                            WatchProviderLauncher.launchProvider(
                                                context = context,
                                                providerName = topProvider.name,
                                                mediaId = media.id,
                                                title = media.title,
                                                releaseYear = media.releaseYear,
                                                webLink = topProvider.webLink ?: providersInfo.justWatchLink,
                                                regionCode = providersInfo.regionCode,
                                                seasonNumber = selectedSeason,
                                                episodeNumber = selectedEpisode
                                            )
                                        }
                                        .testTag("btn_watch_episode_progress_direct")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = progressColors.greenAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.ui_watch_s_e_on, selectedSeason.toString(), selectedEpisode.toString(), (topProvider.name).toString()),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = progressColors.greenAccent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Default.OpenInNew,
                                            contentDescription = null,
                                            tint = progressColors.greenAccent.copy(alpha = 0.8f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
}

@Composable
private fun MediaSeasonsSection(
    media: MediaEntity,
    seasons: List<SeasonItem>,
    isLoadingSeasons: Boolean,
    onSetSeasonStatus: (Int, TvWatchStatus) -> Unit,
    onOpenSeasonDetail: (SeasonItem) -> Unit
) {
                    val seasonSecColors = WatchPilotColors.current
                    Column(modifier = Modifier.fillMaxWidth()) {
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Tv,
                                    contentDescription = null,
                                    tint = seasonSecColors.cyanAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.ui_seasons_episodes),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = stringResource(R.string.ui_tap_a_season_for_episodes_details),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (isLoadingSeasons) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = seasonSecColors.goldAccent,
                                strokeWidth = 2.dp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        seasons.forEach { seasonItem ->
                            SeasonOverviewCard(
                                season = seasonItem,
                                media = media,
                                onStatusChange = { newStatus ->
                                    onSetSeasonStatus(seasonItem.seasonNumber, newStatus)
                                },
                                onClick = {
                                    onOpenSeasonDetail(seasonItem)
                                }
                            )
                        }
                    }
                    }
}

@Composable
private fun MediaRatingAndReviewCard(
    media: MediaEntity,
    onEditRating: () -> Unit
) {
    val ratingColors = WatchPilotColors.current
    val isRated = media.userRating > 0f
    // Same one-row shape as the collection card below it.
    Card(
        onClick = onEditRating,
        shape = WpShapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.ui_your_rating_review),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isRated) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            for (i in 1..5) {
                                val isFilled = media.getUserRatingInStars() >= i.toFloat() - 0.25f
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = if (isFilled) ratingColors.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = media.getFormattedUserRating(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = ratingColors.goldAccent
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.ui_not_rated_yet),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (isRated) {
                    IconButton(onClick = onEditRating) {
                        Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit Rating", tint = ratingColors.goldAccent)
                    }
                } else {
                    FilledTonalButton(
                        onClick = onEditRating,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ratingColors.goldChipContainer,
                            contentColor = ratingColors.goldAccent
                        ),
                        border = BorderStroke(1.dp, ratingColors.goldChipBorder),
                        shape = WpShapes.medium
                    ) {
                        Icon(imageVector = Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.ui_rate), fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
            if (isRated && media.userReview.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "\"${media.userReview}\"",
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun MediaCustomCollectionCard(
    media: MediaEntity,
    onChangeClick: () -> Unit
) {
                val collectionColors = WatchPilotColors.current
                Card(
                    shape = WpShapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(end = 12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.ui_collection_list),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = media.customWatchlist ?: "Default Watchlist",
                                style = MaterialTheme.typography.bodyMedium,
                                color = collectionColors.goldAccent,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        FilledTonalButton(
                            onClick = onChangeClick,
                            shape = WpShapes.medium,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = collectionColors.neutralChipContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            border = BorderStroke(1.dp, collectionColors.neutralChipBorder),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 104.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.ui_change),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
}

@Composable
private fun MediaSynopsisAndCastSection(
    media: MediaEntity,
    displayCast: List<CastMemberItem>,
    onCastClick: (CastMemberItem) -> Unit
) {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxWidth()) {

                // Overview / Synopsis
                Text(
                    text = stringResource(R.string.ui_synopsis),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = media.overview.ifBlank { "No overview available." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 22.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Director / Creator
                Text(
                    text = if (media.getMediaTypeEnum() == MediaType.MOVIE) "Director" else "Created By",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = media.directorOrCreator.ifBlank { "Unknown" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Starring Cast with Circular Images & Name Below
                if (displayCast.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.ui_starring_cast),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        displayCast.forEach { member ->
                            val initials = remember(member.name) {
                                member.name
                                    .split(" ")
                                    .filter { it.isNotBlank() }
                                    .take(2)
                                    .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                                    .joinToString("")
                                    .ifBlank { "?" }
                            }
                            val castColors = WatchPilotColors.current
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(80.dp)
                                    .clip(WpShapes.medium)
                                    .clickable { onCastClick(member) }
                                    .padding(vertical = 4.dp, horizontal = 2.dp)
                                    .testTag("cast_chip_${member.name}")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.5.dp, castColors.cyanChipBorder),
                                    modifier = Modifier.size(64.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Text(
                                            text = initials,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = castColors.cyanAccent
                                        )
                                        if (!member.profileUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = ImageRequest.Builder(context)
                                                    .data(member.profileUrl)
                                                    .crossfade(true)
                                                    .build(),
                                                contentDescription = member.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(CircleShape)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = member.name,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!member.character.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = member.character,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
    }
}

@Composable
fun SeasonOverviewCard(
    season: SeasonItem,
    media: MediaEntity,
    onStatusChange: (TvWatchStatus) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardColors = WatchPilotColors.current
    Card(
        shape = WpShapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("season_card_${season.seasonNumber}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Season Poster
                Box(
                    modifier = Modifier
                        .width(60.dp)
                        .aspectRatio(2f / 3f)
                        .clip(WpShapes.small)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Tv,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                        modifier = Modifier.size(20.dp)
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

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = season.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )

                        // Rating badge
                        if (season.rating > 0f) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Star, null, tint = cardColors.goldAccent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = formatRating(season.rating),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cardColors.goldAccent,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = stringResource(R.string.ui_episodes_2, (season.releaseYear).toString(), (season.episodeCount).toString()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Progress bar
                    LinearProgressIndicator(
                        progress = { season.progressFraction },
                        drawStopIndicator = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape),
                        color = cardColors.goldSolidBg,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.ui_eps_watched, (season.watchedEpisodesCount).toString(), (season.episodeCount).toString()),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = cardColors.cyanAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { onClick() }
                        ) {
                            Text(
                                text = stringResource(R.string.ui_episodes),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = cardColors.goldAccent,
                                maxLines = 1,
                                softWrap = false
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "View episodes",
                                tint = cardColors.goldAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Season Watch Status Selection Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    TvWatchStatus.WATCHED to "Watched",
                    TvWatchStatus.WATCHING to "Watching",
                    TvWatchStatus.PLAN_TO_WATCH to "Plan to watch",
                    TvWatchStatus.UNWATCHED to "Clear"
                ).forEach { (status, label) ->
                    val isSelected = season.watchStatus == status
                    val selectedBg = when (status) {
                        TvWatchStatus.WATCHED -> cardColors.greenSolidBg
                        TvWatchStatus.WATCHING -> cardColors.cyanSolidBg
                        TvWatchStatus.PLAN_TO_WATCH -> cardColors.goldSolidBg
                        TvWatchStatus.UNWATCHED -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                    val selectedFg = when (status) {
                        TvWatchStatus.WATCHED -> cardColors.onGreenSolid
                        TvWatchStatus.WATCHING -> cardColors.onCyanSolid
                        TvWatchStatus.PLAN_TO_WATCH -> cardColors.onGoldSolid
                        TvWatchStatus.UNWATCHED -> MaterialTheme.colorScheme.onSurface
                    }
                    val selectedBorder = when (status) {
                        TvWatchStatus.WATCHED -> cardColors.greenChipBorder
                        TvWatchStatus.WATCHING -> cardColors.cyanChipBorder
                        TvWatchStatus.PLAN_TO_WATCH -> cardColors.goldChipBorder
                        TvWatchStatus.UNWATCHED -> cardColors.neutralChipBorder
                    }
                    Surface(
                        shape = WpShapes.small,
                        color = if (isSelected) selectedBg else cardColors.neutralChipContainer,
                        border = BorderStroke(1.dp, if (isSelected) selectedBorder else cardColors.neutralChipBorder),
                        modifier = Modifier
                            .clickable { onStatusChange(status) }
                            .testTag("chip_s_${season.seasonNumber}_${status.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = when (status) {
                                    TvWatchStatus.WATCHED -> Icons.Default.CheckCircle
                                    TvWatchStatus.WATCHING -> Icons.Default.Visibility
                                    TvWatchStatus.PLAN_TO_WATCH -> Icons.Default.Bookmark
                                    TvWatchStatus.UNWATCHED -> Icons.Default.Close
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

@Composable
private fun CompactStepperControl(
    label: String,
    limitHint: String?,
    value: Int,
    canDecrement: Boolean,
    canIncrement: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    decrementDescription: String,
    incrementDescription: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
            if (!limitHint.isNullOrBlank()) {
                Text(
                    text = limitHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Surface(
            shape = WpShapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(enabled = canDecrement, onClick = onDecrement)
                        .testTag("stepper_${label.lowercase()}_minus")
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = decrementDescription,
                        tint = if (canDecrement) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        },
                        modifier = Modifier.size(16.dp)
                    )
                }

                VerticalDivider(
                    thickness = 0.75.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                ) {
                    Text(
                        text = "$value",
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                VerticalDivider(
                    thickness = 0.75.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(enabled = canIncrement, onClick = onIncrement)
                        .testTag("stepper_${label.lowercase()}_plus")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = incrementDescription,
                        tint = if (canIncrement) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        },
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaAiCompanionCard(
    isMovie: Boolean,
    monetizationState: MonetizationState,
    briefState: TitleAiBriefUiState,
    onGenerate: () -> Unit,
    onOpenPaywall: () -> Unit,
    onRewardEarned: () -> Unit
) {
    val aiColors = WatchPilotColors.current
    val pillText = when {
        monetizationState.isPro -> "PRO"
        monetizationState.rewardedTrialCredits > 0 -> "${monetizationState.rewardedTrialCredits} Ad Pass"
        else -> "${monetizationState.remainingFreeAiRecaps}/${MonetizationState.FREE_AI_RECAPS_LIMIT} Free/mo"
    }
    val pillBg = when {
        monetizationState.isPro -> aiColors.goldChipContainer
        monetizationState.canUseAiRecap -> aiColors.cyanChipContainer
        else -> aiColors.redChipContainer
    }
    val pillBorder = when {
        monetizationState.isPro -> aiColors.goldChipBorder
        monetizationState.canUseAiRecap -> aiColors.cyanChipBorder
        else -> aiColors.redChipBorder
    }
    val pillFg = when {
        monetizationState.isPro -> aiColors.goldAccent
        monetizationState.canUseAiRecap -> aiColors.cyanAccent
        else -> aiColors.redAccent
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("media_ai_companion_card"),
        shape = WpShapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        ),
        border = BorderStroke(1.dp, aiColors.cyanChipBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = aiColors.cyanChipContainer,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "AI Companion",
                                tint = aiColors.cyanAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.ui_ai_companion_recap_fit),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isMovie) {
                                "Spoiler-free mood hook & personal watch-fit"
                            } else {
                                "Spoiler-free catch-up & personal watch-fit"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = WpShapes.small,
                    color = pillBg,
                    border = BorderStroke(1.dp, pillBorder)
                ) {
                    Text(
                        text = pillText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = pillFg,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            when (briefState) {
                TitleAiBriefUiState.Idle -> {
                    if (!monetizationState.canUseAiRecap) {
                        RewardedTrialPassBanner(
                            monetizationState = monetizationState,
                            sourceTag = "media_detail_recap",
                            onRewardEarned = onRewardEarned
                        )
                    }

                    Button(
                        onClick = {
                            if (monetizationState.canUseAiRecap) onGenerate() else onOpenPaywall()
                        },
                        shape = WpShapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (monetizationState.canUseAiRecap) aiColors.cyanSolidBg else aiColors.goldSolidBg,
                            contentColor = if (monetizationState.canUseAiRecap) aiColors.onCyanSolid else aiColors.onGoldSolid
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                            .fillMaxWidth()
                            .testTag("btn_generate_ai_brief")
                    ) {
                        Icon(
                            imageVector = if (monetizationState.canUseAiRecap) {
                                Icons.Filled.AutoAwesome
                            } else {
                                Icons.Filled.Lock
                            },
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (monetizationState.canUseAiRecap) {
                                if (isMovie) "Get Watch-Fit & Mood Hook" else "Get Spoiler-Free Recap & Fit"
                            } else {
                                "Get Pro"
                            },
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                TitleAiBriefUiState.Loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = aiColors.cyanAccent
                        )
                        Text(
                            text = stringResource(R.string.ui_generating_spoiler_free_ai_brief),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                is TitleAiBriefUiState.Success -> {
                    val brief = briefState.brief
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = WpShapes.small,
                            color = aiColors.greenChipContainer,
                            border = BorderStroke(1.dp, aiColors.greenChipBorder)
                        ) {
                            Text(
                                text = stringResource(R.string.ui_match_2, (brief.personalMatchScore).toString()),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = aiColors.greenAccent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                        if (brief.watchPriorityTag.isNotBlank()) {
                            Surface(
                                shape = WpShapes.small,
                                color = aiColors.goldChipContainer,
                                border = BorderStroke(1.dp, aiColors.goldChipBorder)
                            ) {
                                Text(
                                    text = brief.watchPriorityTag,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = aiColors.goldAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = WpShapes.medium,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.ui_why_it_fits_you),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = aiColors.cyanAccent,
                                letterSpacing = 0.7.sp
                            )
                            Text(
                                text = brief.fitSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Surface(
                        shape = WpShapes.medium,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isMovie) "SPOILER-FREE HOOK" else "SPOILER-FREE RECAP",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = aiColors.goldAccent,
                                letterSpacing = 0.7.sp
                            )
                            Text(
                                text = brief.seasonRecap,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (!monetizationState.canUseAiRecap) {
                        RewardedTrialPassBanner(
                            monetizationState = monetizationState,
                            sourceTag = "media_detail_refresh",
                            onRewardEarned = onRewardEarned
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            if (monetizationState.canUseAiRecap) onGenerate() else onOpenPaywall()
                        },
                        shape = WpShapes.medium,
                        border = BorderStroke(1.dp, aiColors.neutralChipBorder),
                        modifier = Modifier.heightIn(min = 48.dp)
                            .fillMaxWidth()
                            .testTag("btn_refresh_ai_brief")
                    ) {
                        Icon(
                            imageVector = if (monetizationState.canUseAiRecap) {
                                Icons.Filled.Refresh
                            } else {
                                Icons.Filled.WorkspacePremium
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (monetizationState.canUseAiRecap) {
                                "Refresh Brief"
                            } else {
                                "Get Pro"
                            },
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                is TitleAiBriefUiState.Error -> {
                    Surface(
                        shape = WpShapes.medium,
                        color = aiColors.redChipContainer,
                        border = BorderStroke(1.dp, aiColors.redChipBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = briefState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            if (monetizationState.canUseAiRecap) onGenerate() else onOpenPaywall()
                        },
                        shape = WpShapes.medium,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = aiColors.neutralChipContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = BorderStroke(1.dp, aiColors.neutralChipBorder),
                        modifier = Modifier.heightIn(min = 48.dp)
                            .fillMaxWidth()
                            .testTag("btn_retry_ai_brief")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.ui_try_again), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

