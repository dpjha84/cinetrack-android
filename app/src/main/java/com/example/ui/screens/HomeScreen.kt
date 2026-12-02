package com.example.ui.screens

import com.example.ui.components.FirstTitlesCardPrefs
import com.example.ui.components.FirstTitlesCard
import androidx.compose.foundation.lazy.grid.LazyGridScope
import android.content.Intent
import com.example.util.YearWrapped
import com.example.ui.components.WrappedCard
import com.example.ui.components.ScreenTitle
import com.example.ui.theme.WpShapes
import com.example.ui.components.formatRating
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.data.local.MediaEntity
import com.example.data.model.HomeCatalogSection
import com.example.data.model.MediaType
import com.example.data.model.TmdbSearchResultItem
import com.example.ui.components.CompactMediaPosterCard
import com.example.ui.components.CompactPersonCircleCard
import com.example.ui.components.ContinueWatchingCard
import androidx.compose.material.icons.filled.Public
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.data.model.RegionalDefaults
import com.example.data.model.WatchStatus
import com.example.ui.components.LocalizationPreferencesDialog
import com.example.ui.components.SponsoredBannerCard
import com.example.ui.components.WatchStatusPill
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.WatchPilotColors
import com.example.ui.util.LocalAdaptiveLayoutInfo
import com.example.ui.viewmodel.MediaViewModel
import com.example.util.PersonalizationEngine
import android.widget.Toast
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.LaunchedEffect
import com.example.ui.components.HomeMyAppsRow
import com.example.ui.components.MyAppsTitlesSheet
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upcoming
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import com.example.data.local.OnboardingPreferences
import com.example.ui.components.GoogleSignInIcon
import com.example.util.FeatureFlags
import com.example.util.findActivity

@Composable
fun HomeScreen(
    viewModel: MediaViewModel,
    onMediaClick: (String) -> Unit,
    onPersonClick: (TmdbSearchResultItem.Person) -> Unit = {},
    onNavigateToSearch: () -> Unit = {},
    onOpenSection: (HomeCatalogSection) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val selectedType by viewModel.selectedTypeFilter.collectAsStateWithLifecycle()
    val selectedGenre by viewModel.selectedGenreFilter.collectAsStateWithLifecycle()
    val availableGenres by viewModel.availableGenres.collectAsStateWithLifecycle()
    val continueWatchingList by viewModel.continueWatching.collectAsStateWithLifecycle()
    val discoverItems by viewModel.filteredDiscover.collectAsStateWithLifecycle()
    val popularHomeItems by viewModel.popularHomeItems.collectAsStateWithLifecycle()
    val popularPeopleHomeItems by viewModel.popularPeopleHomeItems.collectAsStateWithLifecycle()
    val nowPlayingHomeItems by viewModel.nowPlayingHomeItems.collectAsStateWithLifecycle()
    val upcomingHomeItems by viewModel.upcomingHomeItems.collectAsStateWithLifecycle()
    val isHomeCatalogRefreshing by viewModel.isHomeCatalogRefreshing.collectAsStateWithLifecycle()
    val trendingList by viewModel.trendingItems.collectAsStateWithLifecycle()
    val pickedForYouItems by viewModel.pickedForYouItems.collectAsStateWithLifecycle()
    val homeProviderRows by viewModel.homeProviderRows.collectAsStateWithLifecycle()
    val homeMyApps by viewModel.homeMyApps.collectAsStateWithLifecycle()
    var showMyAppsGrid by remember { mutableStateOf(false) }
    val rowsRegion by viewModel.effectiveRegionCode.collectAsStateWithLifecycle()
    val rowsPrefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val rowsMonetization by viewModel.monetizationState.collectAsStateWithLifecycle()
    LaunchedEffect(rowsRegion, rowsPrefs.languageCode, rowsPrefs.filterCatalogByLanguage, rowsMonetization.subscribedProviders) {
        viewModel.loadHomeProviderRows()
    }
    val isLoadingPickedForYou by viewModel.isLoadingPickedForYou.collectAsStateWithLifecycle()
    val onboardingSelectedGenres by viewModel.onboardingSelectedGenres.collectAsStateWithLifecycle()
    val trackedMediaList by viewModel.trackedMedia.collectAsStateWithLifecycle()
    // Empty until the database has been read, so the first-titles card does not flash.
    val libraryLoaded = viewModel.allMedia.collectAsStateWithLifecycle().value.isNotEmpty()
    val favoritePeopleList by viewModel.favoritePeople.collectAsStateWithLifecycle()
    val effectiveRegion by viewModel.effectiveRegionCode.collectAsStateWithLifecycle()
    val monetizationState by viewModel.monetizationState.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val hasDismissedGuestSaveBanner by viewModel.hasDismissedGuestSaveBanner.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var showGoogleSavePromptDialog by remember { mutableStateOf(false) }
    var isSigningInFromBanner by remember { mutableStateOf(false) }
    var bannerSignInError by remember { mutableStateOf<String?>(null) }

    val wrappedYear = remember { YearWrapped.wrappedYear() }
    var wrappedDismissed by remember {
        mutableStateOf(OnboardingPreferences.getDismissedWrappedYear(context) == wrappedYear)
    }
    val showWrappedCard = !wrappedDismissed && remember { YearWrapped.isSeason() } &&
        trackedMediaList.any { it.watchedEpisodes > 0 || it.status == "COMPLETED" }

    val showGuestSaveBanner = OnboardingPreferences.shouldShowGuestSaveBanner(
        isSignedIn = currentUser != null,
        isDismissed = hasDismissedGuestSaveBanner
    )

    val adaptive = LocalAdaptiveLayoutInfo.current
    val gridColumns = adaptive.posterGridColumns

    val regionOption = remember(effectiveRegion) {
        RegionalDefaults.supportedRegions.find { it.code.equals(effectiveRegion, ignoreCase = true) }
            ?: RegionalDefaults.detectDeviceRegion()
    }

    val topSpotlightItems = remember(trendingList, discoverItems) {
        if (trendingList.isNotEmpty()) trendingList.take(10) else discoverItems.take(10)
    }
    val themeColors = WatchPilotColors.current
    val trackedById = remember(trackedMediaList) { trackedMediaList.associateBy { it.id } }

    // Under the first section with content, so it shows without scrolling but never comes first.
    val bannerSlot = when {
        continueWatchingList.isNotEmpty() -> HomeBannerSlot.CONTINUE_WATCHING
        pickedForYouItems.isNotEmpty() || isLoadingPickedForYou -> HomeBannerSlot.TOP_PICKS
        else -> HomeBannerSlot.SPOTLIGHT
    }
    val sponsoredBanner: LazyGridScope.() -> Unit = {
        // Collapses to nothing when WatchPilot Pro is active
        if (!monetizationState.isPro) {
            item(key = "home_sponsored_banner", span = { GridItemSpan(gridColumns) }) {
                SponsoredBannerCard(
                    isPro = monetizationState.isPro,
                    onRemoveAdsClick = {
                        viewModel.openPaywall("Go 100% Ad-Free across WatchPilot with WatchPilot Pro.")
                    },
                    modifier = Modifier.padding(vertical = 4.dp),
                    tagSuffix = "home"
                )
            }
        }
    }

    var firstThreeDismissed by remember { mutableStateOf(FirstTitlesCardPrefs.isDismissed(context)) }

    if (showMyAppsGrid) {
        homeMyApps?.let { myApps ->
            MyAppsTitlesSheet(
                data = myApps,
                onDismiss = { showMyAppsGrid = false },
                onOpen = { media ->
                    showMyAppsGrid = false
                    viewModel.openMediaFromSearch(trackedById[media.id] ?: media)
                }
            )
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(gridColumns),
            contentPadding = PaddingValues(
                start = if (adaptive.isTabletOrWide) 8.dp else 0.dp,
                end = if (adaptive.isTabletOrWide) 8.dp else 0.dp,
                bottom = 24.dp
            ),
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_screen_grid")
        ) {
            // WatchPilot Brand Header & Signature Quick Actions
            item(span = { GridItemSpan(gridColumns) }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        ) {
                            ScreenTitle(text = "WatchPilot")
                            Text(
                                text = stringResource(R.string.ui_track_decide_stream),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            shape = WpShapes.large,
                            color = if (monetizationState.isPro) themeColors.goldSolidBg else themeColors.goldChipContainer,
                            border = BorderStroke(1.dp, themeColors.goldChipBorder),
                            modifier = Modifier
                                .clip(WpShapes.large)
                                .clickable { viewModel.openPaywall() }
                                .testTag("home_pro_badge_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WorkspacePremium,
                                    contentDescription = "WatchPilot Pro",
                                    tint = if (monetizationState.isPro) themeColors.onGoldSolid else themeColors.goldAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (monetizationState.isPro) "Pro" else "Get Pro",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (monetizationState.isPro) themeColors.onGoldSolid else themeColors.goldAccent,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showGuestSaveBanner,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        GuestSaveLibraryBanner(
                            onSaveClick = {
                                bannerSignInError = null
                                showGoogleSavePromptDialog = true
                            },
                            onDismissClick = {
                                viewModel.dismissGuestSaveBanner()
                            }
                        )
                    }

                    // Signature WatchPilot Action Cards
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (FeatureFlags.ENABLE_AI_FEATURES) {
                            HomeQuickFeatureChip(
                                icon = Icons.Filled.AutoAwesome,
                                title = "Tonight's Pick",
                                subtitle = "AI Concierge",
                                accent = themeColors.goldAccent,
                                borderColor = themeColors.goldChipBorder,
                                onClick = { viewModel.openAiConcierge() },
                                modifier = Modifier.weight(1f),
                                testTag = "home_btn_ai_concierge"
                            )
                            HomeQuickFeatureChip(
                                icon = Icons.Filled.Favorite,
                                title = "Swipe Match",
                                subtitle = "Live Room",
                                accent = themeColors.greenAccent,
                                borderColor = themeColors.greenChipBorder,
                                onClick = { viewModel.openSwipeMatch() },
                                modifier = Modifier.weight(1f),
                                testTag = "home_btn_swipe_match"
                            )
                            HomeQuickFeatureChip(
                                icon = Icons.Filled.PhotoCamera,
                                title = "Snap Scan",
                                subtitle = "Screenshot AI",
                                accent = themeColors.cyanAccent,
                                borderColor = themeColors.cyanChipBorder,
                                onClick = { viewModel.openSnapScanner() },
                                modifier = Modifier.weight(1f),
                                testTag = "home_btn_snap_scan"
                            )
                        } else {
                            HomeQuickFeatureChip(
                                icon = Icons.Filled.Favorite,
                                title = "Swipe Match",
                                subtitle = "Live Room",
                                accent = themeColors.greenAccent,
                                borderColor = themeColors.greenChipBorder,
                                onClick = { viewModel.openSwipeMatch() },
                                modifier = Modifier.weight(1f),
                                testTag = "home_btn_swipe_match"
                            )
                            HomeQuickFeatureChip(
                                icon = Icons.Filled.Savings,
                                title = "Money saver",
                                subtitle = "Audit Spend",
                                accent = themeColors.goldAccent,
                                borderColor = themeColors.goldChipBorder,
                                onClick = { viewModel.openOttMoneySaver() },
                                modifier = Modifier.weight(1f),
                                testTag = "home_btn_ott_saver"
                            )
                        }
                    }
                }
            }

            if (libraryLoaded && !firstThreeDismissed && trackedMediaList.count { it.status != "NONE" } < 3) {
                item(key = "home_first_titles", span = { GridItemSpan(gridColumns) }) {
                    FirstTitlesCard(
                        added = trackedMediaList.count { it.status != "NONE" },
                        onFind = onNavigateToSearch,
                        onDismiss = {
                            FirstTitlesCardPrefs.dismiss(context)
                            firstThreeDismissed = true
                        }
                    )
                }
            }

            if (showWrappedCard) {
                item(span = { GridItemSpan(gridColumns) }) {
                    WrappedCard(
                        year = wrappedYear,
                        onShare = {
                            viewModel.shareWrappedCard(context) { intent ->
                                context.startActivity(Intent.createChooser(intent, "Share WatchPilot Wrapped"))
                            }
                        },
                        onDismiss = {
                            OnboardingPreferences.setDismissedWrappedYear(context, wrappedYear)
                            wrappedDismissed = true
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            // Continue Watching Section (if active)
            if (continueWatchingList.isNotEmpty()) {
                item(span = { GridItemSpan(gridColumns) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.ui_continue_watching),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Text(
                                text = stringResource(R.string.ui_active, (continueWatchingList.size).toString()),
                                style = MaterialTheme.typography.labelMedium,
                                color = themeColors.cyanAccent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        if (adaptive.isTabletOrWide) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                continueWatchingList.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        pair.forEach { item ->
                                            ContinueWatchingCard(
                                                media = item,
                                                onClick = { onMediaClick(item.id) },
                                                onIncrementEpisode = { viewModel.incrementEpisode(item.id) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (pair.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                continueWatchingList.forEach { item ->
                                    ContinueWatchingCard(
                                        media = item,
                                        onClick = { onMediaClick(item.id) },
                                        onIncrementEpisode = { viewModel.incrementEpisode(item.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (bannerSlot == HomeBannerSlot.CONTINUE_WATCHING) sponsoredBanner()

            // Personalized "Top Picks For You" Carousel (populated from onboarding & library taste)
            if (pickedForYouItems.isNotEmpty() || isLoadingPickedForYou) {
                item(span = { GridItemSpan(gridColumns) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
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
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = themeColors.cyanAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.ui_top_picks_for_you),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                onClick = { viewModel.reopenTastePersonalization() },
                                shape = WpShapes.medium,
                                color = themeColors.cyanChipContainer,
                                border = BorderStroke(1.dp, themeColors.cyanChipBorder),
                                modifier = Modifier.testTag("home_tune_top_picks_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Tune,
                                        contentDescription = "Tune Top Picks",
                                        tint = themeColors.cyanAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.ui_tune),
                                        color = themeColors.cyanAccent,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        if (pickedForYouItems.isEmpty() && isLoadingPickedForYou) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_picked_for_you_loading")
                            ) {
                                items(4) {
                                    Surface(
                                        shape = WpShapes.medium,
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .width(136.dp)
                                            .height(266.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(
                                                color = themeColors.cyanAccent,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_picked_for_you_carousel")
                            ) {
                                items(
                                    items = pickedForYouItems.distinctBy { it.id },
                                    key = { item -> "picked_for_you_${item.id}" }
                                ) { item ->
                                    val reasonLabel = remember(
                                        item.id,
                                        trackedMediaList,
                                        favoritePeopleList,
                                        onboardingSelectedGenres
                                    ) {
                                        PersonalizationEngine.buildRecommendationReason(
                                            candidate = item,
                                            trackedMedia = trackedMediaList,
                                            favoritePeople = favoritePeopleList,
                                            preferredGenres = onboardingSelectedGenres
                                        )
                                    }
                                    val resolvedMedia = trackedById[item.id] ?: item
                                    PickedForYouCard(
                                        media = resolvedMedia,
                                        reasonLabel = reasonLabel,
                                        onClick = { viewModel.openMediaFromSearch(resolvedMedia) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (bannerSlot == HomeBannerSlot.TOP_PICKS) sponsoredBanner()

            // Everything on the user's own apps, merged
            homeMyApps?.let { myApps ->
                item(key = "home_my_apps", span = { GridItemSpan(gridColumns) }) {
                    HomeMyAppsRow(
                        data = myApps,
                        onOpen = { viewModel.openMediaFromSearch(trackedById[it.id] ?: it) },
                        onSeeAll = { showMyAppsGrid = true }
                    )
                }
            }

            // "Streaming now" rows: the user's own apps, or the region's top apps
            homeProviderRows.forEach { row ->
                item(key = "home_provider_${row.canonicalName}", span = { GridItemSpan(gridColumns) }) {
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!row.logoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = row.logoUrl,
                                    contentDescription = row.displayName,
                                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(7.dp))
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                            }
                            Text(
                                text = stringResource(R.string.home_streaming_now_on, row.displayName),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("home_provider_row_${row.canonicalName}")
                        ) {
                            items(items = row.items, key = { m -> "prov_${row.canonicalName}_${m.id}" }) { media ->
                                val resolved = trackedById[media.id] ?: media
                                CompactMediaPosterCard(
                                    media = resolved,
                                    onClick = { viewModel.openMediaFromSearch(resolved) },
                                    modifier = Modifier.width(108.dp),
                                    testTagPrefix = "home_provider_card"
                                )
                            }
                        }
                    }
                }
            }

            // Top Horizontal Scrolling Spotlight Carousel (Trending & Featured)
            if (topSpotlightItems.isNotEmpty()) {
                item(span = { GridItemSpan(gridColumns) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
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
                                    imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                    contentDescription = null,
                                    tint = themeColors.goldAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.ui_trending_in, (regionOption.flag).toString(), (regionOption.name).toString()),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_top_spotlight_carousel")
                        ) {
                            itemsIndexed(
                                items = topSpotlightItems,
                                key = { index, item -> "top_spotlight_${item.id}_$index" }
                            ) { index, item ->
                                val resolvedMedia = trackedById[item.id] ?: item
                                SpotlightBannerCard(
                                    rank = index + 1,
                                    media = resolvedMedia,
                                    onClick = { onMediaClick(resolvedMedia.id) }
                                )
                            }
                        }
                    }
                }
            }

            if (bannerSlot == HomeBannerSlot.SPOTLIGHT) sponsoredBanner()

            // Category & Genre Filter Section (Consolidated & Streamlined)
            item(span = { GridItemSpan(gridColumns) }) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    val chipColors = WatchPilotColors.current
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedType == null,
                            onClick = { viewModel.selectedTypeFilter.value = null },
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
                            )
                        )
                        FilterChip(
                            selected = selectedType == MediaType.MOVIE,
                            onClick = { viewModel.selectedTypeFilter.value = MediaType.MOVIE },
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
                            )
                        )
                        FilterChip(
                            selected = selectedType == MediaType.TV_SHOW,
                            onClick = { viewModel.selectedTypeFilter.value = MediaType.TV_SHOW },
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
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Genre Scrollable Pills
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedGenre == null,
                            onClick = { viewModel.selectedGenreFilter.value = null },
                            label = { Text(stringResource(R.string.ui_all_genres), style = MaterialTheme.typography.bodySmall, fontWeight = if (selectedGenre == null) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = chipColors.neutralChipContainer,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedContainerColor = chipColors.goldSolidBg,
                                selectedLabelColor = chipColors.onGoldSolid
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedGenre == null,
                                borderColor = chipColors.neutralChipBorder,
                                selectedBorderColor = chipColors.goldChipBorder
                            )
                        )

                        availableGenres.forEach { genre ->
                            val isGenreSelected = selectedGenre == genre
                            FilterChip(
                                selected = isGenreSelected,
                                onClick = {
                                    viewModel.selectedGenreFilter.value =
                                        if (isGenreSelected) null else genre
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
                                )
                            )
                        }
                    }
                }
            }

            // 3 Compact Horizontal Catalog Sections: Popular, Now Playing, Upcoming
            val catalogSections = listOf(
                Triple(
                    HomeCatalogSection.POPULAR,
                    popularHomeItems,
                    Pair(Icons.Filled.LocalFireDepartment, themeColors.goldAccent)
                ),
                Triple(
                    HomeCatalogSection.NOW_PLAYING,
                    nowPlayingHomeItems,
                    Pair(Icons.Filled.Theaters, themeColors.cyanAccent)
                ),
                Triple(
                    HomeCatalogSection.UPCOMING,
                    upcomingHomeItems,
                    Pair(Icons.Filled.Upcoming, themeColors.greenAccent)
                )
            )

            catalogSections.forEach { (section, sectionItems, badgeVisuals) ->
                val (sectionIcon, accentColor) = badgeVisuals
                item(
                    key = "home_section_${section.name}",
                    span = { GridItemSpan(gridColumns) }
                ) {
                    HomeHorizontalCatalogSection(
                        section = section,
                        regionName = regionOption.name,
                        selectedType = selectedType,
                        icon = sectionIcon,
                        accentColor = accentColor,
                        items = sectionItems.take(20),
                        trackedById = trackedById,
                        totalCount = sectionItems.size,
                        isRefreshing = isHomeCatalogRefreshing,
                        isCompactCardTablet = adaptive.isTabletOrWide,
                        onOpenSection = { onOpenSection(section) },
                        onMediaClick = onMediaClick
                    )
                }
            }

            // 4th Compact Horizontal Section: Popular People (Rounded cards + right arrow + infinite grid)
            item(
                key = "home_section_${HomeCatalogSection.POPULAR_PEOPLE.name}",
                span = { GridItemSpan(gridColumns) }
            ) {
                HomeHorizontalPeopleSection(
                    regionName = regionOption.name,
                    selectedType = selectedType,
                    people = popularPeopleHomeItems.take(20),
                    totalCount = popularPeopleHomeItems.size,
                    isRefreshing = isHomeCatalogRefreshing,
                    isCompactCardTablet = adaptive.isTabletOrWide,
                    onOpenSection = { onOpenSection(HomeCatalogSection.POPULAR_PEOPLE) },
                    onPersonClick = onPersonClick
                )
            }
        }

        if (showGoogleSavePromptDialog) {
            GoogleSignInBenefitsDialog(
                isLoading = isSigningInFromBanner,
                errorMessage = bannerSignInError,
                onContinueWithGoogle = {
                    val hostActivity = activity
                    if (hostActivity == null) {
                        bannerSignInError = context.getString(R.string.guest_save_dialog_unavailable)
                    } else {
                        bannerSignInError = null
                        isSigningInFromBanner = true
                        viewModel.signInWithGoogle(
                            activity = hostActivity,
                            onSuccess = {
                                isSigningInFromBanner = false
                                showGoogleSavePromptDialog = false
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.guest_save_dialog_success),
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            onError = { error ->
                                isSigningInFromBanner = false
                                bannerSignInError = error
                            }
                        )
                    }
                },
                onDismiss = {
                    if (!isSigningInFromBanner) {
                        bannerSignInError = null
                        showGoogleSavePromptDialog = false
                    }
                }
            )
        }
    }
}

@Composable
private fun HomeHorizontalPeopleSection(
    regionName: String,
    selectedType: MediaType?,
    people: List<TmdbSearchResultItem.Person>,
    totalCount: Int,
    isRefreshing: Boolean,
    isCompactCardTablet: Boolean,
    onOpenSection: () -> Unit,
    onPersonClick: (TmdbSearchResultItem.Person) -> Unit
) {
    val cardWidth = if (isCompactCardTablet) 124.dp else 104.dp
    val accentColor = WatchPilotColors.current.goldAccent
    val sectionTitle = HomeCatalogSection.POPULAR_PEOPLE.formattedTitle(regionName, selectedType)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenSection)
                .padding(start = 16.dp, end = 8.dp, top = 2.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Groups,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = sectionTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                IconButton(
                    onClick = onOpenSection,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("home_section_arrow_popular_people")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "View all $sectionTitle",
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (totalCount > 0) {
                Surface(
                    shape = WpShapes.small,
                    color = accentColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Text(
                        text = "$totalCount+",
                        color = accentColor,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (people.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Surface(
                    shape = WpShapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                color = accentColor,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.ui_loading),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.ui_no_matching_people),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onOpenSection) {
                                Text(stringResource(R.string.ui_explore), color = accentColor, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_section_row_popular_people")
            ) {
                items(
                    items = people.distinctBy { it.id },
                    key = { person -> "popular_person_${person.id}" }
                ) { person ->
                    CompactPersonCircleCard(
                        person = person,
                        onClick = { onPersonClick(person) },
                        modifier = Modifier.width(cardWidth),
                        testTagPrefix = "home_popular_people_card"
                    )
                }

                if (people.size >= 4) {
                    item(key = "popular_people_see_all") {
                        Card(
                            shape = WpShapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                            ),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .width(92.dp)
                                .height(if (isCompactCardTablet) 168.dp else 148.dp)
                                .clip(WpShapes.large)
                                .clickable(onClick = onOpenSection)
                                .testTag("home_section_see_all_popular_people")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = accentColor.copy(alpha = 0.16f),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = "See all $sectionTitle",
                                            tint = accentColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.ui_view_all),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accentColor,
                                    maxLines = 1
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
private fun HomeHorizontalCatalogSection(
    section: HomeCatalogSection,
    regionName: String,
    selectedType: MediaType?,
    icon: ImageVector,
    accentColor: Color,
    items: List<MediaEntity>,
    trackedById: Map<String, MediaEntity>,
    totalCount: Int,
    isRefreshing: Boolean,
    isCompactCardTablet: Boolean,
    onOpenSection: () -> Unit,
    onMediaClick: (String) -> Unit
) {
    val cardWidth = if (isCompactCardTablet) 128.dp else 108.dp
    val sectionTitle = section.formattedTitle(regionName, selectedType)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenSection)
                .padding(start = 16.dp, end = 8.dp, top = 2.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = sectionTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                IconButton(
                    onClick = onOpenSection,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("home_section_arrow_${section.name.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "View all $sectionTitle",
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (totalCount > 0) {
                Surface(
                    shape = WpShapes.small,
                    color = accentColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Text(
                        text = "$totalCount+",
                        color = accentColor,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Surface(
                    shape = WpShapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                color = accentColor,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.ui_loading),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.ui_no_matching_titles),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onOpenSection) {
                                Text(stringResource(R.string.ui_explore), color = accentColor, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_section_row_${section.name.lowercase()}")
            ) {
                items(
                    items = items.distinctBy { it.id },
                    key = { media -> "${section.name}_${media.id}" }
                ) { media ->
                    val resolvedMedia = trackedById[media.id] ?: media
                    CompactMediaPosterCard(
                        media = resolvedMedia,
                        onClick = { onMediaClick(resolvedMedia.id) },
                        modifier = Modifier.width(cardWidth),
                        testTagPrefix = "home_${section.name.lowercase()}_card"
                    )
                }

                if (items.size >= 4) {
                    item(key = "${section.name}_see_all") {
                        Card(
                            shape = WpShapes.small,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                            ),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .width(92.dp)
                                .aspectRatio(2f / 3f)
                                .clip(WpShapes.small)
                                .clickable(onClick = onOpenSection)
                                .testTag("home_section_see_all_${section.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = accentColor.copy(alpha = 0.16f),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = "See all ${section.displayPrefix}",
                                            tint = accentColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.ui_view_all),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accentColor,
                                    maxLines = 1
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
fun SpotlightBannerCard(
    rank: Int,
    media: MediaEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val adaptive = LocalAdaptiveLayoutInfo.current
    val isMovie = media.getMediaTypeEnum() == MediaType.MOVIE
    Card(
        shape = WpShapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = modifier
            .width(if (adaptive.isTabletOrWide) 340.dp else 290.dp)
            .height(if (adaptive.isTabletOrWide) 204.dp else 175.dp)
            .clickable(onClick = onClick)
            .testTag("spotlight_card_${media.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.banner_cinema),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            val bgUrl = media.backdropUrl.ifBlank { media.posterUrl }
            if (bgUrl.isNotBlank()) {
                val context = LocalContext.current
                val imageRequest = remember(bgUrl, context) {
                    ImageRequest.Builder(context)
                        .data(bgUrl)
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = media.title,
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
                                Color.Black.copy(alpha = 0.25f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.85f)
                            )
                        )
                    )
            )

            // Top Badges
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = WpShapes.medium,
                    color = Color.Black.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#$rank",
                            color = CinemaGold,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "• ${if (isMovie) "MOVIE" else "SERIES"}",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (media.userRating > 0f || media.communityRating > 0f) {
                    Surface(
                        shape = WpShapes.medium,
                        color = Color.Black.copy(alpha = 0.65f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = CinemaGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (media.userRating > 0f) media.getFormattedUserRating() else formatRating(media.communityRating),
                                color = CinemaGold,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Bottom Info + At-a-Glance Watch Status Pill
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                if (media.getWatchStatusEnum() != WatchStatus.NONE) {
                    WatchStatusPill(status = media.getWatchStatusEnum())
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(
                    text = media.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${media.releaseYear} • ${media.genres.ifBlank { "Drama" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HomeQuickFeatureChip(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Card(
        shape = WpShapes.medium,
        colors = CardDefaults.cardColors(containerColor = WatchPilotColors.current.neutralChipContainer),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .clip(WpShapes.medium)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                color = accent
            )
        }
    }
}

@Composable
private fun PickedForYouCard(
    media: MediaEntity,
    reasonLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val adaptive = LocalAdaptiveLayoutInfo.current
    val context = LocalContext.current
    val isMovie = media.getMediaTypeEnum() == MediaType.MOVIE
    val isStarReason = reasonLabel.startsWith("★")
    Card(
        shape = WpShapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = modifier
            .width(if (adaptive.isTabletOrWide) 156.dp else 136.dp)
            .clickable(onClick = onClick)
            .testTag("picked_card_${media.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isMovie) Icons.Default.Movie else Icons.Default.Tv,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                        modifier = Modifier.size(30.dp)
                    )
                }
                val poster = media.posterUrl.ifBlank { media.backdropUrl }
                if (poster.isNotBlank()) {
                    val req = remember(poster, context) {
                        ImageRequest.Builder(context)
                            .data(poster)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = media.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.banner_cinema),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.8f)
                                )
                            )
                        )
                )

                Surface(
                    shape = WpShapes.small,
                    color = Color.Black.copy(alpha = 0.7f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = if (isMovie) "Film" else "TV",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isMovie) CinemaGold else CinemaCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }

                if (media.communityRating > 0f) {
                    Surface(
                        shape = WpShapes.small,
                        color = Color.Black.copy(alpha = 0.7f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = CinemaGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = formatRating(media.communityRating),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = media.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${media.releaseYear} • ${media.genres.substringBefore(",").trim()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val cardColors = WatchPilotColors.current
                Surface(
                    shape = WpShapes.small,
                    color = if (isStarReason) cardColors.goldChipContainer else cardColors.cyanChipContainer,
                    border = BorderStroke(1.dp, if (isStarReason) cardColors.goldChipBorder else cardColors.cyanChipBorder)
                ) {
                    Text(
                        text = reasonLabel,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isStarReason) cardColors.goldAccent else cardColors.cyanAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun GuestSaveLibraryBanner(
    onSaveClick: () -> Unit,
    onDismissClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeColors = WatchPilotColors.current
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            themeColors.goldAccent.copy(alpha = 0.85f),
            themeColors.cyanAccent.copy(alpha = 0.80f)
        )
    )
    val backdropBrush = Brush.linearGradient(
        colors = listOf(
            themeColors.goldChipContainer.copy(alpha = 0.70f),
            Color.Transparent,
            themeColors.cyanChipContainer.copy(alpha = 0.45f)
        )
    )

    Surface(
        shape = WpShapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 2.dp,
        border = BorderStroke(1.25.dp, borderBrush),
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_guest_save_banner")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(backdropBrush)
        ) {
            IconButton(
                onClick = onDismissClick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("home_btn_dismiss_save_banner")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.guest_save_banner_dismiss_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 36.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        shape = WpShapes.medium,
                        color = themeColors.goldChipContainer,
                        border = BorderStroke(1.dp, themeColors.goldChipBorder),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.CloudSync,
                                contentDescription = null,
                                tint = themeColors.goldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(R.string.guest_save_banner_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.guest_save_banner_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 17.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = WpShapes.small,
                        color = themeColors.cyanChipContainer,
                        border = BorderStroke(1.dp, themeColors.cyanChipBorder)
                    ) {
                        Text(
                            text = stringResource(R.string.guest_save_dialog_badge),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = themeColors.cyanAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Button(
                        onClick = onSaveClick,
                        shape = WpShapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = themeColors.goldSolidBg,
                            contentColor = themeColors.onGoldSolid
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("home_btn_save_library_banner")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDone,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.guest_save_banner_cta),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GoogleSignInBenefitsDialog(
    isLoading: Boolean,
    errorMessage: String?,
    onContinueWithGoogle: () -> Unit,
    onDismiss: () -> Unit
) {
    val themeColors = WatchPilotColors.current

    Dialog(onDismissRequest = { if (!isLoading) onDismiss() }) {
        Surface(
            shape = WpShapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, themeColors.goldChipBorder),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .testTag("dialog_google_save_benefits")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = WpShapes.small,
                        color = themeColors.cyanChipContainer,
                        border = BorderStroke(1.dp, themeColors.cyanChipBorder)
                    ) {
                        Text(
                            text = stringResource(R.string.guest_save_dialog_badge),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = themeColors.cyanAccent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        enabled = !isLoading,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dialog_btn_close_google_benefits")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.guest_save_dialog_cta_later),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.guest_save_dialog_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.guest_save_dialog_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GoogleSignInBenefitRow(
                        icon = Icons.Filled.CloudSync,
                        accent = themeColors.cyanAccent,
                        containerColor = themeColors.cyanChipContainer,
                        borderColor = themeColors.cyanChipBorder,
                        title = stringResource(R.string.guest_save_benefit_sync_title),
                        description = stringResource(R.string.guest_save_benefit_sync_desc)
                    )
                    GoogleSignInBenefitRow(
                        icon = Icons.Filled.Star,
                        accent = themeColors.goldAccent,
                        containerColor = themeColors.goldChipContainer,
                        borderColor = themeColors.goldChipBorder,
                        title = stringResource(R.string.guest_save_benefit_ratings_title),
                        description = stringResource(R.string.guest_save_benefit_ratings_desc)
                    )
                    GoogleSignInBenefitRow(
                        icon = Icons.Filled.Groups,
                        accent = themeColors.greenAccent,
                        containerColor = themeColors.greenChipContainer,
                        borderColor = themeColors.greenChipBorder,
                        title = stringResource(R.string.guest_save_benefit_rooms_title),
                        description = stringResource(R.string.guest_save_benefit_rooms_desc)
                    )
                    GoogleSignInBenefitRow(
                        icon = Icons.Filled.VerifiedUser,
                        accent = themeColors.goldAccent,
                        containerColor = themeColors.goldChipContainer,
                        borderColor = themeColors.goldChipBorder,
                        title = stringResource(R.string.guest_save_benefit_pro_title),
                        description = stringResource(R.string.guest_save_benefit_pro_desc)
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = WpShapes.small,
                        color = themeColors.redChipContainer,
                        border = BorderStroke(1.dp, themeColors.redChipBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.labelMedium,
                            color = themeColors.redAccent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onContinueWithGoogle,
                        enabled = !isLoading,
                        shape = WpShapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = themeColors.goldSolidBg,
                            contentColor = themeColors.onGoldSolid
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                            .fillMaxWidth()
                            .testTag("dialog_btn_google_signin")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = themeColors.onGoldSolid,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.guest_save_dialog_signing_in),
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            GoogleSignInIcon(modifier = Modifier.testTag("dialog_icon_google_signin"))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.guest_save_dialog_cta_google),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    TextButton(
                        onClick = onDismiss,
                        enabled = !isLoading,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .minimumInteractiveComponentSize()
                            .testTag("dialog_btn_google_later")
                    ) {
                        Text(
                            text = stringResource(R.string.guest_save_dialog_cta_later),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GoogleSignInBenefitRow(
    icon: ImageVector,
    accent: Color,
    containerColor: Color,
    borderColor: Color,
    title: String,
    description: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = WpShapes.small,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )
        }
    }
}

private enum class HomeBannerSlot { CONTINUE_WATCHING, TOP_PICKS, SPOTLIGHT }
