package com.example.ui.screens

import com.example.ui.components.FinishSetupCardPrefs
import com.example.ui.components.TodayStrip
import com.example.ui.components.FinishSetupCard
import com.example.util.SetupChecklist
import com.example.util.AnalyticsTracker
import com.example.util.UpcomingCalendarRules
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
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.material.icons.filled.Notifications
import com.example.ui.components.ActionCenterSheet
import com.example.util.ActionCenterRules
import com.example.util.ActionCenterPrefs
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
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
import com.example.ui.components.HomePosterRow
import com.example.ui.components.HomeRowHeader
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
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
import com.example.util.findActivity

@Composable
fun HomeScreen(
    viewModel: MediaViewModel,
    onMediaClick: (String) -> Unit,
    onPersonClick: (TmdbSearchResultItem.Person) -> Unit = {},
    onNavigateToSearch: () -> Unit = {},
    onOpenSection: (HomeCatalogSection) -> Unit = {},
    modifier: Modifier = Modifier,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
) {
    val selectedType by viewModel.selectedTypeFilter.collectAsStateWithLifecycle()
    val continueWatchingList by viewModel.continueWatching.collectAsStateWithLifecycle()
    val discoverItems by viewModel.filteredDiscover.collectAsStateWithLifecycle()
    // Not shown on Home any more, but kept collected: the Tonight picker draws candidates from it.
    @Suppress("UNUSED_VARIABLE") val popularHomeItems by viewModel.popularHomeItems.collectAsStateWithLifecycle()
    val popularPeopleHomeItems by viewModel.popularPeopleHomeItems.collectAsStateWithLifecycle()
    val nowPlayingHomeItems by viewModel.nowPlayingHomeItems.collectAsStateWithLifecycle()
    val nowPlayingAppBadges by viewModel.nowPlayingAppBadges.collectAsStateWithLifecycle()
    val upcomingHomeItems by viewModel.upcomingHomeItems.collectAsStateWithLifecycle()
    val isHomeCatalogRefreshing by viewModel.isHomeCatalogRefreshing.collectAsStateWithLifecycle()
    val trendingList by viewModel.trendingItems.collectAsStateWithLifecycle()
    val pickedForYouItems by viewModel.pickedForYouItems.collectAsStateWithLifecycle()
    val homeProviderRows by viewModel.homeProviderRows.collectAsStateWithLifecycle()
    val homeMyApps by viewModel.homeMyApps.collectAsStateWithLifecycle()
    val rowsRegion by viewModel.effectiveRegionCode.collectAsStateWithLifecycle()
    val rowsPrefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val rowsMonetization by viewModel.monetizationState.collectAsStateWithLifecycle()
    LaunchedEffect(rowsRegion, rowsPrefs.languageCode, rowsPrefs.filterCatalogByLanguage, rowsMonetization.subscribedProviders) {
        viewModel.loadHomeProviderRows()
    }
    val isLoadingPickedForYou by viewModel.isLoadingPickedForYou.collectAsStateWithLifecycle()
    val onboardingSelectedGenres by viewModel.onboardingSelectedGenres.collectAsStateWithLifecycle()
    val trackedMediaList by viewModel.trackedMedia.collectAsStateWithLifecycle()
    val todayItems by viewModel.todayItems.collectAsStateWithLifecycle()
    // Empty until the database has been read, so the first-titles card does not flash.
    val libraryLoaded = viewModel.allMedia.collectAsStateWithLifecycle().value.isNotEmpty()
    val favoritePeopleList by viewModel.favoritePeople.collectAsStateWithLifecycle()
    val effectiveRegion by viewModel.effectiveRegionCode.collectAsStateWithLifecycle()
    val monetizationState by viewModel.monetizationState.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val guestTonightUsed by viewModel.guestTonightSessionsUsed.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var showLanguageDialog by remember { mutableStateOf(false) }

    val wrappedYear = remember { YearWrapped.wrappedYear() }
    var wrappedDismissed by remember {
        mutableStateOf(OnboardingPreferences.getDismissedWrappedYear(context) == wrappedYear)
    }
    // Same rule as Profile: only when this year has a finished title or episode.
    // Re-checked whenever the library changes (an episode tick updates its show), not only its size.
    val wrappedHasActivity by produceState(false, trackedMediaList) { value = viewModel.hasWrappedActivity() }
    val showWrappedCard = !wrappedDismissed && remember { YearWrapped.isSeason() } && wrappedHasActivity

    val adaptive = LocalAdaptiveLayoutInfo.current
    val gridColumns = adaptive.posterGridColumns

    val regionOption = remember(effectiveRegion) {
        RegionalDefaults.regionFor(effectiveRegion)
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

    var setupDismissedAt by remember { mutableStateOf(FinishSetupCardPrefs.dismissedAt(context)) }
    var setupDismissCount by remember { mutableStateOf(FinishSetupCardPrefs.dismissCount(context)) }
    val titlesAdded = com.example.util.OnboardingTitleGoal.addedCount(trackedMediaList)
    val setupProgress = SetupChecklist.progress(
        isSignedIn = currentUser != null,
        hasApps = rowsMonetization.subscribedProviders.isNotEmpty(),
        pickedGenresOrPeople = onboardingSelectedGenres.isNotEmpty() || favoritePeopleList.isNotEmpty(),
        titlesAdded = titlesAdded
    )
    val setupSnoozed = SetupChecklist.isSnoozed(setupDismissedAt, setupDismissCount, System.currentTimeMillis())
    val showSetupCard = libraryLoaded && setupProgress.missing.isNotEmpty() && !setupSnoozed
    LaunchedEffect(showSetupCard, setupProgress.done) {
        if (showSetupCard) AnalyticsTracker.logSetupChecklist("shown", doneCount = setupProgress.done)
    }
    // A step that leaves the missing list while Home is open was just done (not on first load).
    var previousMissing by remember { mutableStateOf<List<SetupChecklist.Step>?>(null) }
    LaunchedEffect(libraryLoaded, setupProgress.missing) {
        if (!libraryLoaded) return@LaunchedEffect
        previousMissing?.filterNot { it in setupProgress.missing }?.forEach { step ->
            AnalyticsTracker.logSetupStepDone(step.name.lowercase(), surface = "home", isGuest = currentUser == null)
        }
        previousMissing = setupProgress.missing
    }

    // Action center: the bell on Home. Same setup steps as the Home line, plus updates on saved titles.
    val watchAlerts by viewModel.watchAlerts.collectAsStateWithLifecycle()
    val actionCenterOpen by viewModel.actionCenterOpen.collectAsStateWithLifecycle()
    val openTitleId by viewModel.selectedMediaId.collectAsStateWithLifecycle()
    var actionCenterLastOpened by remember { mutableStateOf(ActionCenterPrefs.lastOpened(context)) }
    var setupStepsSeen by remember { mutableStateOf(ActionCenterPrefs.setupStepsSeen(context)) }
    // A number for news (updates); otherwise a dot while setup is unfinished, cleared by opening the bell.
    val actionCenterBadge = ActionCenterRules.updateCount(watchAlerts.map { it.detectedAtMs }, actionCenterLastOpened)
    val actionCenterDot = actionCenterBadge == 0 && libraryLoaded && ActionCenterRules.showSetupDot(
        missingSteps = setupProgress.missing,
        stepsSeenAtOpen = setupStepsSeen,
        lastOpenedMs = actionCenterLastOpened,
        snoozeEndsMs = SetupChecklist.snoozeEndsAt(setupDismissedAt, setupDismissCount)
    )
    fun openActionCenter() {
        AnalyticsTracker.logEvent(
            "action_center_open",
            mapOf("badge" to if (actionCenterDot) "dot" else actionCenterBadge.toString(), "auth_mode" to if (currentUser == null) "guest" else "google")
        )
        actionCenterLastOpened = ActionCenterPrefs.markOpened(context, if (libraryLoaded) setupProgress.missing else emptyList())
        setupStepsSeen = ActionCenterPrefs.setupStepsSeen(context)
        viewModel.actionCenterOpen.value = true
    }
    val onSetupStep: (SetupChecklist.Step) -> Unit = { step ->
        AnalyticsTracker.logSetupChecklist("tapped", step = step.name.lowercase(), doneCount = setupProgress.done)
        viewModel.actionCenterOpen.value = false
        when (step) {
            SetupChecklist.Step.APPS -> viewModel.openStreamingApps("setup")
            SetupChecklist.Step.TASTE -> viewModel.reopenTastePersonalization()
            SetupChecklist.Step.TITLES -> viewModel.reopenTitlesStep()
            SetupChecklist.Step.SIGN_IN -> viewModel.requestSignIn(com.example.util.GuestBackupRules.message(titlesAdded))
        }
    }

    val upcomingCalendar by viewModel.upcomingCalendar.collectAsStateWithLifecycle()
    val hasCalendarTitles = remember(trackedMediaList) {
        trackedMediaList.any {
            val status = it.getWatchStatusEnum()
            status == WatchStatus.WATCHING || status == WatchStatus.PLAN_TO_WATCH
        }
    }
    LaunchedEffect(hasCalendarTitles) {
        if (hasCalendarTitles) viewModel.loadUpcomingCalendar()
    }
    val calendarThisWeek = remember(upcomingCalendar) {
        UpcomingCalendarRules.countWithin(upcomingCalendar.days, upcomingCalendar.today, 7)
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyVerticalGrid(
            state = gridState,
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

                        IconButton(
                            onClick = { openActionCenter() },
                            modifier = Modifier.testTag("home_action_center_bell")
                        ) {
                            BadgedBox(
                                badge = {
                                    // Same red for the number and the dot, in both themes.
                                    if (actionCenterBadge > 0) Badge(containerColor = themeColors.redAccent, contentColor = Color.White) {
                                        Text(actionCenterBadge.coerceAtMost(9).toString())
                                    } else if (actionCenterDot) Badge(
                                        containerColor = themeColors.redAccent,
                                        modifier = Modifier.testTag("home_action_center_dot")
                                    )
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Notifications,
                                    contentDescription = stringResource(R.string.action_center_bell),
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }

                        // No plan chip while every feature is free for everyone (see ProAccess).
                        if (monetizationState.planType != com.example.data.model.PlanType.PRO_FREE_FOR_NOW) Surface(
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

                    // Signature WatchPilot Action Cards
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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

            if (showSetupCard) {
                item(key = "home_finish_setup", span = { GridItemSpan(gridColumns) }) {
                    // One compact line on Home; the steps themselves live in the action center.
                    Surface(
                        shape = WpShapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(WpShapes.medium)
                            .clickable {
                                AnalyticsTracker.logSetupChecklist("tapped", step = "home_line", doneCount = setupProgress.done)
                                openActionCenter()
                            }
                            .testTag("card_finish_setup")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(R.string.action_center_home_line, setupProgress.done, setupProgress.total),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    setupDismissCount = FinishSetupCardPrefs.dismiss(context)
                                    setupDismissedAt = FinishSetupCardPrefs.dismissedAt(context)
                                    AnalyticsTracker.logSetupChecklist("dismissed", doneCount = setupProgress.done, dismissCount = setupDismissCount)
                                },
                                modifier = Modifier.testTag("finish_setup_not_now")
                            ) { Text(stringResource(R.string.finish_setup_dismiss)) }
                        }
                    }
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

            // 5.7: next episodes and releases for the library ("Your week ahead").
            if (hasCalendarTitles) {
                item(key = "home_calendar", span = { GridItemSpan(gridColumns) }) {
                    com.example.ui.components.UpcomingCalendarHomeCard(
                        countThisWeek = calendarThisWeek,
                        loaded = upcomingCalendar.loaded,
                        onOpen = { viewModel.openUpcomingCalendar("home") }
                    )
                }
            }

            // Today: new episodes of your shows and watchlist titles that just reached your apps.
            if (todayItems.isNotEmpty()) {
                item(key = "home_today", span = { GridItemSpan(gridColumns) }) {
                    TodayStrip(items = todayItems, onOpen = onMediaClick)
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

            // Tonight picker: a free, instant answer to "what should I watch?"
            item(span = { GridItemSpan(gridColumns) }) {
                com.example.ui.components.HomeEntryCard(
                    icon = Icons.Filled.AutoAwesome,
                    accent = themeColors.cyanAccent,
                    container = themeColors.cyanChipContainer,
                    border = themeColors.cyanChipBorder,
                    title = "What to watch tonight?",
                    subtitle = if (currentUser == null && !com.example.util.GuestTonightTrial.canOpen(false, guestTonightUsed)) "Sign in free for unlimited picks for your mood and time."
                        else if (currentUser == null) "Pick a mood and time, get 3 picks. ${com.example.util.GuestTonightTrial.remaining(guestTonightUsed)} free picks left."
                        else if (rowsMonetization.subscribedProviders.isEmpty()) "Pick a mood and time, get 3 picks streaming in ${regionOption.name}."
                        else "Pick a mood and time, get 3 picks from your apps.",
                    action = "Pick for me",
                    onClick = { viewModel.openTonightPicker(watchlistOnly = false) },
                    modifier = Modifier.testTag("home_tonight_picker_card")
                )
            }

            // Everything on the user's own apps, merged
            homeMyApps?.let { myApps ->
                item(key = "home_my_apps", span = { GridItemSpan(gridColumns) }) {
                    val rowTitle = stringResource(R.string.home_from_my_apps)
                    HomePosterRow(
                        title = rowTitle,
                        items = myApps.merged.map { trackedById[it.id] ?: it },
                        onOpen = { viewModel.openMediaFromSearch(trackedById[it.id] ?: it) },
                        onSeeAll = { viewModel.openMyAppsCollection(rowTitle) },
                        rowTag = "home_my_apps_row",
                        headerLogoStack = myApps.logos.values.filterNotNull().filter { it.isNotBlank() },
                        badgeLogoFor = { m -> myApps.badgeById[m.id]?.let { myApps.logos[it] } },
                        otherLanguagesNote = if (myApps.includesOtherLanguages && rowsPrefs.filterCatalogByLanguage && !com.example.util.LanguageSelection.isAll(rowsPrefs.languageCode)) stringResource(R.string.home_other_languages_note, RegionalDefaults.getShortLanguageLabel(rowsPrefs.languageCode)) else null
                    )
                }
            }

            // Everything above this label plays on the user's apps; everything below is ideas from
            // anywhere in their country.
            item(key = "home_discover_label", span = { GridItemSpan(gridColumns) }) {
                // Says which languages the lists below follow, with one tap to change them.
                val languagesOn = rowsPrefs.filterCatalogByLanguage &&
                    !com.example.util.LanguageSelection.isAll(rowsPrefs.languageCode)
                // One line when both fit; otherwise the languages move under the label. In a plain
                // Row, long language names squeezed the label to a letter per line.
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 4.dp, top = 12.dp)
                ) {
                    Text(
                        text = "Discover · ${regionOption.name}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterVertically).testTag("home_discover_label")
                    )
                    TextButton(
                        onClick = {
                            AnalyticsTracker.logEvent("home_language_chip_tap", mapOf("languages_on" to languagesOn.toString()))
                            showLanguageDialog = true
                        },
                        modifier = Modifier.testTag("home_language_chip")
                    ) {
                        Text(
                            text = if (languagesOn) {
                                stringResource(R.string.home_languages_showing, RegionalDefaults.getShortLanguageLabel(rowsPrefs.languageCode))
                            } else {
                                stringResource(R.string.home_languages_all)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // The country's three most popular apps, whether or not the user has them
            homeProviderRows.forEach { row ->
                item(key = "home_provider_${row.canonicalName}", span = { GridItemSpan(gridColumns) }) {
                    val rowTitle = stringResource(R.string.home_popular_on, row.displayName)
                    HomePosterRow(
                        title = rowTitle,
                        items = row.items.map { trackedById[it.id] ?: it },
                        onOpen = { viewModel.openMediaFromSearch(trackedById[it.id] ?: it) },
                        onSeeAll = { viewModel.openProviderCollection(row, rowTitle) },
                        rowTag = "home_provider_row_${row.canonicalName}",
                        headerLogoUrl = row.logoUrl,
                        otherLanguagesNote = if (row.includesOtherLanguages && rowsPrefs.filterCatalogByLanguage && !com.example.util.LanguageSelection.isAll(rowsPrefs.languageCode)) stringResource(R.string.home_other_languages_note, RegionalDefaults.getShortLanguageLabel(rowsPrefs.languageCode)) else null
                    )
                }
            }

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

                        // Taste not known yet: say picks improve with it, and offer to set it.
                        if (libraryLoaded && SetupChecklist.Step.TASTE in setupProgress.missing) {
                            Text(
                                text = stringResource(R.string.home_taste_nudge),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        AnalyticsTracker.logSetupChecklist("tapped", step = "taste_top_picks", doneCount = setupProgress.done)
                                        viewModel.reopenTastePersonalization()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 2.dp)
                                    .testTag("home_taste_nudge")
                            )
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
                }
            }

            // Compact catalog sections: In cinemas (Now Playing) and Upcoming. Popular is not on Home:
            // Trending covers it here and Search has top-rated titles.
            val catalogSections = listOf(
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
                        onMediaClick = onMediaClick,
                        badgeLogoFor = if (section == HomeCatalogSection.NOW_PLAYING) {
                            { m -> nowPlayingAppBadges[m.id] }
                        } else {
                            { null }
                        }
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
    }

    if (actionCenterOpen && openTitleId == null) {
        ActionCenterSheet(
            setupProgress = setupProgress,
            titlesAdded = titlesAdded,
            updates = watchAlerts,
            alertsOn = monetizationState.proAlertsEnabled,
            onStep = onSetupStep,
            onOpenUpdate = { alert ->
                // Left open, so Back from the title returns to the bell.
                viewModel.selectMedia(alert.mediaId)
            },
            onTurnOnAlerts = { viewModel.setProAlertsEnabled(true) },
            onDismiss = { viewModel.actionCenterOpen.value = false }
        )
    }

    if (showLanguageDialog) {
        LocalizationPreferencesDialog(
            currentPreferences = rowsPrefs,
            effectiveRegionCode = effectiveRegion,
            activeApiKey = viewModel.getActiveTmdbApiKey(),
            onDismiss = { showLanguageDialog = false },
            onSave = { regionCode, autoDetect, langCode, filterOnly, tmdbKey ->
                viewModel.saveLocalization(regionCode, autoDetect, langCode, filterOnly, tmdbKey)
                showLanguageDialog = false
            }
        )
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
    val cardWidth = if (isCompactCardTablet) 128.dp else 108.dp
    val accentColor = WatchPilotColors.current.goldAccent
    val sectionTitle = HomeCatalogSection.POPULAR_PEOPLE.formattedTitle(regionName, selectedType)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 8.dp)
    ) {
        HomeRowHeader(
            title = sectionTitle,
            arrowDescription = "View all $sectionTitle",
            arrowTag = "home_section_arrow_popular_people",
            arrowTint = accentColor,
            onClick = onOpenSection,
                        leading = {
                Icon(
                    imageVector = Icons.Filled.Groups,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
        )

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
    onMediaClick: (String) -> Unit,
    badgeLogoFor: (MediaEntity) -> String? = { null }
) {
    val cardWidth = if (isCompactCardTablet) 128.dp else 108.dp
    val sectionTitle = section.formattedTitle(regionName, selectedType)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 8.dp)
    ) {
        HomeRowHeader(
            title = sectionTitle,
            arrowDescription = "View all $sectionTitle",
            arrowTag = "home_section_arrow_${section.name.lowercase()}",
            arrowTint = accentColor,
            onClick = onOpenSection,
                        leading = {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
        )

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
                        testTagPrefix = "home_${section.name.lowercase()}_card",
                        appLogoUrl = badgeLogoFor(media)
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
                    text = listOfNotNull(media.releaseYear.takeIf { it > 0 }?.toString(), media.genres.takeIf { it.isNotBlank() }).joinToString(" • "),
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
                        text = if (isMovie) "Movie" else "TV",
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
                    text = listOfNotNull(media.releaseYear.takeIf { it > 0 }?.toString(), media.genres.substringBefore(",").trim().takeIf { it.isNotBlank() }).joinToString(" • "),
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

private enum class HomeBannerSlot { CONTINUE_WATCHING, TOP_PICKS, SPOTLIGHT }
