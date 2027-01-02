package com.example

import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import com.example.ui.components.MessageFrame
import com.example.ui.util.TelevisionEdge
import com.example.ui.util.televisionMargins
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.animation.EnterExitState
import com.example.ui.util.rememberPageFocusMemory
import com.example.ui.util.FocusedPage
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.ui.platform.LocalLayoutDirection
import com.example.util.EpisodeAlerts
import android.content.Intent
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Snackbar
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.widget.Toast
import android.os.Build
import android.content.pm.PackageManager
import android.Manifest
import com.example.util.LibraryNotice
import com.example.util.RichNotifications
import com.example.util.MomentAsk
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.foundation.isSystemInDarkTheme
import com.example.R
import androidx.compose.ui.res.stringResource
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.components.OpeningProviderDialog
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.ui.theme.CinemaCyan
import kotlinx.coroutines.delay
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.data.model.RegionalDefaults
import com.example.data.model.WatchStatus
import com.example.ui.components.LegalComplianceDialog
import com.example.ui.components.OttMoneySaverSheet
import com.example.ui.components.SwipeToMatchSheet
import com.example.ui.components.WatchPilotProPaywallSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HomeSectionGridScreen
import com.example.ui.screens.HomeCollectionGridScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.TitlePage
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PersonDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SeasonDetailScreen
import com.example.ui.screens.TrailersScreen
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.WatchPilotColors
import com.example.ui.theme.WatchPilotTheme
import com.example.ui.util.AdaptiveLayoutProvider
import com.example.ui.util.LocalAdaptiveLayoutInfo
import com.example.ui.viewmodel.MediaViewModel
import com.example.util.AdsConsentManager
import com.example.util.AnalyticsTracker
import com.example.util.InAppReview
import com.example.util.TrailerInterstitialAdManager
import com.example.util.configureAppCheck
import com.example.util.findActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

enum class MainNavDestination(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    TRAILERS("Trailers", Icons.Filled.PlayCircle, Icons.Outlined.PlayCircle, "nav_trailers"),
    SEARCH("Search", Icons.Filled.Search, Icons.Outlined.Search, "nav_search"),
    LIBRARY("Library", Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary, "nav_library"),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
}

/** Names what is on top: a title page is the same page for as long as it shows the same title. */
private fun pageKey(shown: Pair<Triple<Any?, com.example.data.local.MediaEntity?, com.example.data.model.SeasonItem?>, Pair<com.example.data.model.HomeCatalogSection?, String?>>): String {
    val (detail, under) = shown
    val (person, media, season) = detail
    return "${person != null}|${media?.id}|${season?.seasonNumber}|${under.first?.name}|${under.second}"
}

private const val OVERLAY_TONIGHT = "tonight"
private const val OVERLAY_CALENDAR = "calendar"
private const val EXTRA_CONTENT_RETRY = "com.example.extra.CONTENT_RETRY"

class MainActivity : ComponentActivity() {
    private val viewModel: MediaViewModel by viewModels()

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openShowFromNotification(intent)
    }

    /** A tapped notification: open the show, the Tonight picker or the calendar it points to. */
    private fun openShowFromNotification(intent: Intent?) {
        intent?.getStringExtra(com.example.util.RichNotifications.EXTRA_NOTIF_TYPE)?.takeIf { it.isNotBlank() }?.let { type ->
            intent.removeExtra(com.example.util.RichNotifications.EXTRA_NOTIF_TYPE)
            AnalyticsTracker.logNotificationOpened(type)
        }
        if (intent?.getBooleanExtra(com.example.util.TonightNudgeWorker.EXTRA_OPEN_CALENDAR, false) == true) {
            intent.removeExtra(com.example.util.TonightNudgeWorker.EXTRA_OPEN_CALENDAR)
            viewModel.openUpcomingCalendar("notification")
            return
        }
        if (intent?.getBooleanExtra(com.example.util.TonightNudgeWorker.EXTRA_OPEN_TONIGHT, false) == true) {
            intent.removeExtra(com.example.util.TonightNudgeWorker.EXTRA_OPEN_TONIGHT)
            // Setup not finished: it comes first, and opens Tonight itself at the end.
            if (viewModel.hasCompletedOnboarding.value) viewModel.openTonightPicker(watchlistOnly = false)
            return
        }
        if (intent?.getBooleanExtra(com.example.util.RenewalReminderWorker.EXTRA_OPEN_MONEY_SAVER, false) == true) {
            intent.removeExtra(com.example.util.RenewalReminderWorker.EXTRA_OPEN_MONEY_SAVER)
            viewModel.openOttMoneySaver()
            return
        }
        val id = intent?.getStringExtra(EpisodeAlerts.EXTRA_OPEN_MEDIA_ID)?.takeIf { it.isNotBlank() } ?: return
        intent.removeExtra(EpisodeAlerts.EXTRA_OPEN_MEDIA_ID)
        viewModel.selectMedia(id)
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppShown()
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppLeft()
        // Progress may have changed while the app was open.
        com.example.util.NextEpisodeWidget.requestUpdate(applicationContext)
    }

    override fun onResume() {
        super.onResume()
        // The evening pick stays quiet on days the app was already opened.
        com.example.util.TonightNudgeWorker.noteAppOpened(this)
        AnalyticsTracker.trackAppOpen(this, com.example.util.AdPolicy.firstInstallMs(this))
        viewModel.refreshHomeIfStale()
        // Also runs after a permission prompt and on the way back from system settings.
        AnalyticsTracker.setNotificationsAllowedUserProperty(RichNotifications.canPost(this))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // CRITICAL: Configure Firebase App Check with launch intent BEFORE ViewModels, Firebase calls, or setContent
        configureAppCheck(this, intent)

        // Rarely the window cannot build its content container: findViewById returns null, or
        // (Android 12 on some Xiaomi, Motorola and Samsung phones) throws "Window couldn't find
        // content container view". setContent would crash either way, so restart the activity
        // once instead; give up after that. It has not repeated for the same user.
        val contentProblem = try {
            if (findViewById<android.view.ViewGroup?>(android.R.id.content) == null) {
                IllegalStateException("android.R.id.content missing in onCreate")
            } else {
                null
            }
        } catch (e: RuntimeException) {
            e
        }
        if (contentProblem != null) {
            runCatching {
                com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(contentProblem)
            }
            if (!intent.getBooleanExtra(EXTRA_CONTENT_RETRY, false)) {
                // A copy of the launcher intent (NEW_TASK, matching this task's root) only brings
                // this closing task to the front, so start a fresh instance in a cleared task.
                runCatching {
                    val restart = Intent(this, MainActivity::class.java).apply {
                        action = intent.action
                        data = intent.data
                        intent.categories?.forEach { addCategory(it) }
                        intent.extras?.let { putExtras(it) }
                        putExtra(EXTRA_CONTENT_RETRY, true)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    }
                    startActivity(restart)
                }
            }
            finish()
            return
        }
        if (savedInstanceState == null) openShowFromNotification(intent)

        // Pro users see no ads, so they are not asked for ad consent. Asked only once the window
        // is usable, so a consent dialog is never shown on an activity that is closing.
        if (!viewModel.monetizationState.value.isPro) {
            AdsConsentManager.gather(this) {
                lifecycleScope.launch(Dispatchers.IO) {
                    TrailerInterstitialAdManager.initializeAdsSdk(applicationContext)
                }
            }
        }

        enableEdgeToEdge()
        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            WatchPilotTheme(darkTheme = themeMode.isDark(isSystemInDarkTheme())) {
                AdaptiveLayoutProvider {
                    var showLaunchSplash by rememberSaveable { mutableStateOf(true) }
                    val hasCompletedOnboarding by viewModel.hasCompletedOnboarding.collectAsStateWithLifecycle()
                    val onboardingStep by viewModel.onboardingStep.collectAsStateWithLifecycle()
                    LaunchedEffect(hasCompletedOnboarding, onboardingStep) {
                        if (!hasCompletedOnboarding) {
                            val stepScreen = when (onboardingStep) {
                                com.example.ui.viewmodel.STEP_WELCOME -> "onboarding_welcome"
                                com.example.ui.viewmodel.STEP_TASTE -> "onboarding_genres_stars"
                                com.example.ui.viewmodel.STEP_APPS -> "onboarding_apps"
                                else -> "onboarding_watched"
                            }
                            AnalyticsTracker.logScreenView(stepScreen)
                            if (onboardingStep == 0) {
                                AnalyticsTracker.logOnboardingBegin()
                            } else {
                                AnalyticsTracker.logOnboardingStep(onboardingStep, stepScreen)
                            }
                        }
                    }
                    LaunchedEffect(Unit) {
                        if (showLaunchSplash) {
                            delay(780)
                            // On a slow phone the saved lists take a moment longer: Home shouldn't be
                            // seen without them. Limited, so the logo can never get stuck.
                            kotlinx.coroutines.withTimeoutOrNull(3_000L) { viewModel.awaitSavedHome() }
                            showLaunchSplash = false
                        }
                    }
                    Box(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = hasCompletedOnboarding,
                            transitionSpec = { fadeIn(animationSpec = tween(320)) togetherWith fadeOut(animationSpec = tween(240)) },
                            label = "onboardingGateTransition"
                        ) { completed ->
                            if (completed) {
                                MovieverseApp(viewModel = viewModel)
                            } else {
                                val syncing by viewModel.isSyncingCloud.collectAsStateWithLifecycle()
                                val signingIn by viewModel.onboardingAuthLoading.collectAsStateWithLifecycle()
                                // Stay up until the sign-in flow itself is done, so the spinner doesn't stop
                                // while the app is still finishing up before it moves to the next step
                                val signedInUser by viewModel.currentUser.collectAsStateWithLifecycle()
                                // Only counts once the account is actually signed in: "signingIn" is already true
                                // while the Google account picker is open, which must not use up the timeout
                                val restoring = (syncing || signingIn) && signedInUser != null
                                var restoreTimedOut by remember { mutableStateOf(false) }
                                LaunchedEffect(restoring) {
                                    if (restoring) {
                                        restoreTimedOut = false
                                        delay(30_000) // a big library takes about 20 seconds
                                        restoreTimedOut = true
                                    } else {
                                        restoreTimedOut = false
                                    }
                                }
                                // After the sync ends the next step still has to be drawn, which can take a few seconds
                                // on a busy phone. Keep the overlay until two frames have actually been drawn.
                                var holdOverlay by remember { mutableStateOf(false) }
                                LaunchedEffect(restoring) {
                                    if (restoring) {
                                        holdOverlay = true
                                    } else if (holdOverlay) {
                                        androidx.compose.runtime.withFrameNanos { }
                                        androidx.compose.runtime.withFrameNanos { }
                                        holdOverlay = false
                                    }
                                }
                                val setupFocus = rememberPageFocusMemory()
                                Box(modifier = Modifier.fillMaxSize()) {
                                    FocusedPage(setupFocus, "setup", 0, current = true, part = onboardingStep) {
                                        // Measured inside the margins, so each step fits what is left.
                                        if (LocalAdaptiveLayoutInfo.current.isTelevision) {
                                            Box(Modifier.televisionMargins()) { AdaptiveLayoutProvider { OnboardingScreen(viewModel = viewModel) } }
                                        } else {
                                            OnboardingScreen(viewModel = viewModel)
                                        }
                                    }
                                    // Blocks taps while the account's data is restored, so picks made now
                                    // can't be overwritten or mixed with the incoming library.
                                    if ((restoring && !restoreTimedOut) || (holdOverlay && !restoring && signedInUser != null)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f))
                                                .pointerInput(Unit) { awaitPointerEventScope { while (true) { awaitPointerEvent().changes.forEach { it.consume() } } } }
                                                .testTag("onboarding_restore_overlay"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                androidx.compose.material3.CircularProgressIndicator()
                                                Spacer(modifier = Modifier.height(16.dp))
                                                Text(
                                                    text = stringResource(R.string.onboarding_restoring),
                                                    color = androidx.compose.ui.graphics.Color.White,
                                                    style = MaterialTheme.typography.bodyLarge
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        AnimatedVisibility(
                            visible = showLaunchSplash,
                            exit = fadeOut(animationSpec = tween(durationMillis = 420))
                        ) {
                            WatchPilotLaunchSplash()
                        }
                        OpeningProviderDialog()
                        val deletingAccount by viewModel.isDeletingAccount.collectAsStateWithLifecycle()
                        com.example.ui.components.DeletingAccountDialog(deletingAccount)
                        // Guests asked to sign in when they try to save something.
                        com.example.ui.components.SignInPromptHost(viewModel)
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchPilotLaunchSplash() {
    var animateIn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateIn = true }

    val logoScale by animateFloatAsState(
        targetValue = if (animateIn) 1f else 0.86f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "splashLogoScale"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (animateIn) 1f else 0.25f,
        animationSpec = tween(durationMillis = 420),
        label = "splashAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A1119),
                        Color(0xFF0B0D13),
                        Color(0xFF0E131D)
                    )
                )
            )
            .testTag("launch_splash_overlay"),
        contentAlignment = Alignment.Center
    ) {
        // Subtle dual radial spotlight behind the Titanium Aperture
        Box(
            modifier = Modifier
                .size(280.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            CinemaGold.copy(alpha = 0.16f),
                            CinemaCyan.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .alpha(contentAlpha)
                .padding(horizontal = 16.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF0A1119),
                border = BorderStroke(
                    1.5.dp,
                    Brush.linearGradient(
                        listOf(
                            CinemaGold.copy(alpha = 0.75f),
                            CinemaCyan.copy(alpha = 0.65f)
                        )
                    )
                ),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .size(132.dp)
                    .scale(logoScale)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.watchpilot_aperture_icon),
                    contentDescription = "WatchPilot",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.ui_watchpilot),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                letterSpacing = 0.5.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.ui_stream_smarter_decide_faster),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = CinemaGold,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun MovieverseApp(viewModel: MediaViewModel) {
    val context = LocalContext.current
    var currentNav by rememberSaveable { mutableStateOf(MainNavDestination.HOME) }
    // Lives here so Home keeps its scroll position while a See all page or title is open on top of it
    val homeGridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()

    val allMedia by viewModel.allMedia.collectAsStateWithLifecycle()
    val trackedMedia by viewModel.trackedMedia.collectAsStateWithLifecycle()
    val customCollections by viewModel.customCollections.collectAsStateWithLifecycle()
    val selectedMediaId by viewModel.selectedMediaId.collectAsStateWithLifecycle()
    val effectiveRegion by viewModel.effectiveRegionCode.collectAsStateWithLifecycle()
    val selectedSeasonForDetail by viewModel.selectedSeasonForDetail.collectAsStateWithLifecycle()

    val trendingItems by viewModel.trendingItems.collectAsStateWithLifecycle()
    val currentTopRatedList by viewModel.currentTopRatedList.collectAsStateWithLifecycle()
    val pickedForYouItems by viewModel.pickedForYouItems.collectAsStateWithLifecycle()
    val popularHomeItems by viewModel.popularHomeItems.collectAsStateWithLifecycle()
    val nowPlayingHomeItems by viewModel.nowPlayingHomeItems.collectAsStateWithLifecycle()
    val upcomingHomeItems by viewModel.upcomingHomeItems.collectAsStateWithLifecycle()
    val selectedTypeFilter by viewModel.selectedTypeFilter.collectAsStateWithLifecycle()
    val selectedGenreFilter by viewModel.selectedGenreFilter.collectAsStateWithLifecycle()
    val availableGenres by viewModel.availableGenres.collectAsStateWithLifecycle()
    val activeSectionGridState by viewModel.activeSectionGridUiState.collectAsStateWithLifecycle()
    val isHomeSectionFilterLocked by viewModel.isHomeSectionFilterLocked.collectAsStateWithLifecycle()
    val isHomeSectionGenreLocked by viewModel.isHomeSectionGenreLocked.collectAsStateWithLifecycle()
    val favoritePeople by viewModel.favoritePeople.collectAsStateWithLifecycle()
    val selectedPerson by viewModel.selectedPersonForDetail.collectAsStateWithLifecycle()
    val personDetail by viewModel.personDetailData.collectAsStateWithLifecycle()
    val isLoadingPersonDetail by viewModel.isLoadingPersonDetail.collectAsStateWithLifecycle()

    // WatchPilot v2.0 Sheet States
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val monetizationState by viewModel.monetizationState.collectAsStateWithLifecycle()
    val ottMoneySaverSummary by viewModel.ottMoneySaverSummary.collectAsStateWithLifecycle()
    val matchRoomState by viewModel.matchRoomState.collectAsStateWithLifecycle()
    val skippedMatchIds by viewModel.skippedMatchCandidateIds.collectAsStateWithLifecycle()

    val showPaywall by viewModel.showPaywallSheet.collectAsStateWithLifecycle()
    val paywallReason by viewModel.paywallTriggerReason.collectAsStateWithLifecycle()
    val tonightWatchlistOnly by viewModel.tonightPickerWatchlistOnly.collectAsStateWithLifecycle()
    val showSwipeMatch by viewModel.showSwipeMatchSheet.collectAsStateWithLifecycle()
    val swipeMatchBehindTitle by viewModel.swipeMatchBehindTitle.collectAsStateWithLifecycle()
    val showOttMoneySaver by viewModel.showOttMoneySaverSheet.collectAsStateWithLifecycle()
    val showStreamingApps by viewModel.showStreamingAppsSheet.collectAsStateWithLifecycle()
    val providerLogos by viewModel.providerLogos.collectAsStateWithLifecycle()
    val showLegalDialog by viewModel.showLegalComplianceDialog.collectAsStateWithLifecycle()
    val reviewRequested by viewModel.reviewRequested.collectAsStateWithLifecycle()
    val showWhatsNew by viewModel.showWhatsNew.collectAsStateWithLifecycle()
    val showUpcomingCalendar by viewModel.upcomingCalendarOpen.collectAsStateWithLifecycle()
    val upcomingCalendar by viewModel.upcomingCalendar.collectAsStateWithLifecycle()

    val selectedMedia = remember(
        selectedMediaId,
        allMedia,
        popularHomeItems,
        nowPlayingHomeItems,
        upcomingHomeItems,
        trendingItems,
        currentTopRatedList,
        pickedForYouItems
    ) {
        allMedia.find { it.id == selectedMediaId }
            ?: popularHomeItems.find { it.id == selectedMediaId }
            ?: nowPlayingHomeItems.find { it.id == selectedMediaId }
            ?: upcomingHomeItems.find { it.id == selectedMediaId }
            ?: trendingItems.find { it.id == selectedMediaId }
            ?: currentTopRatedList.find { it.id == selectedMediaId }
            ?: pickedForYouItems.find { it.id == selectedMediaId }
    }

    val regionDisplayName = remember(effectiveRegion) {
        RegionalDefaults.regionFor(effectiveRegion)?.name
            ?: RegionalDefaults.detectDeviceRegion().name
    }

    val adaptive = LocalAdaptiveLayoutInfo.current
    val activeHomeSection = activeSectionGridState.section
    val activeCollection by viewModel.activeHomeCollection.collectAsStateWithLifecycle()
    val languageFilter by viewModel.selectedLanguageFilter.collectAsStateWithLifecycle()
    // Screens that sit under title pages, whatever tab they were opened from.
    val overlay = when {
        tonightWatchlistOnly != null -> OVERLAY_TONIGHT
        showUpcomingCalendar -> OVERLAY_CALENDAR
        else -> null
    }
    // A new visit starts at the top; coming back from a title keeps the place.
    val tonightScroll = remember(tonightWatchlistOnly) { androidx.compose.foundation.ScrollState(0) }
    val calendarListState = remember(showUpcomingCalendar) { androidx.compose.foundation.lazy.LazyListState() }
    val showTopNav = selectedMedia == null &&
        selectedPerson == null &&
        overlay == null &&
        !(currentNav == MainNavDestination.HOME && (activeHomeSection != null || activeCollection != null))
    val useNavigationRail = adaptive.isTabletOrWide

    val activeScreenName = remember(
        currentNav,
        activeHomeSection,
        selectedPerson,
        selectedMedia,
        selectedSeasonForDetail,
        showPaywall,
        showSwipeMatch,
        swipeMatchBehindTitle,
        showOttMoneySaver,
        showStreamingApps,
        overlay
    ) {
        when {
            showPaywall -> "sheet_paywall"
            showSwipeMatch && !swipeMatchBehindTitle -> "sheet_swipe_match"
            showOttMoneySaver -> "sheet_ott_money_saver"
            showStreamingApps -> "sheet_streaming_apps"
            selectedPerson != null -> "person_detail"
            selectedMedia != null && selectedSeasonForDetail != null -> "season_detail"
            selectedMedia != null -> "media_detail"
            overlay == OVERLAY_TONIGHT -> "tonight_picker"
            overlay == OVERLAY_CALENDAR -> "sheet_upcoming_calendar" // name kept so reports stay comparable
            currentNav == MainNavDestination.HOME && activeHomeSection != null ->
                "section_${activeHomeSection.name.lowercase()}"
            else -> currentNav.name.lowercase()
        }
    }
    LaunchedEffect(activeScreenName) {
        AnalyticsTracker.logScreenView(activeScreenName)
    }

    val pageFocus = rememberPageFocusMemory()
    // With a remote, choosing a tab goes into it; the menu is one press to the left.
    var tabChoices by remember { mutableIntStateOf(0) }
    val menuFocus = remember { FocusRequester() }
    var menuHasFocus by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalContext.current.resources
    val alertContext = LocalContext.current
    val alertScope = rememberCoroutineScope()
    var pendingAlertShowId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingReminder by rememberSaveable { mutableStateOf(false) }
    // The show whose alert goes on if the person comes back from system settings with notifications allowed.
    var settingsAlertShowId by rememberSaveable { mutableStateOf<String?>(null) }
    LifecycleResumeEffect(Unit) {
        settingsAlertShowId?.let { showId ->
            settingsAlertShowId = null
            if (RichNotifications.canPost(alertContext) && showId !in viewModel.episodeAlertShows.value) {
                viewModel.toggleEpisodeAlert(showId)
            }
        }
        onPauseOrDispose { }
    }
    val alertPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val showId = pendingAlertShowId
        pendingAlertShowId = null
        val forReminder = pendingReminder
        pendingReminder = false
        if (granted && forReminder) {
            Toast.makeText(alertContext, R.string.reminder_set, Toast.LENGTH_LONG).show()
        } else if (granted && showId != null) {
            viewModel.toggleEpisodeAlert(showId)
        } else if (!granted) {
            // After "Don't allow" twice Android stops showing the prompt; only system settings can help.
            val askable = alertContext.findActivity()?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.POST_NOTIFICATIONS)
            } == true
            if (askable || (showId == null && !forReminder)) {
                val needed = if (forReminder) R.string.reminder_permission_needed else R.string.alert_permission_needed
                Toast.makeText(alertContext, needed, Toast.LENGTH_LONG).show()
            } else {
                alertScope.launch {
                    val choice = snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.alert_blocked_message),
                        actionLabel = resources.getString(R.string.alert_blocked_action),
                        duration = SnackbarDuration.Long
                    )
                    if (choice == SnackbarResult.ActionPerformed) {
                        settingsAlertShowId = showId
                        runCatching { alertContext.startActivity(RichNotifications.settingsIntent(alertContext)) }
                            .onFailure { settingsAlertShowId = null }
                    }
                }
            }
        }
    }
    val onAlertMe: (String) -> Unit = { showId ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(alertContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            pendingAlertShowId = showId
            alertPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.toggleEpisodeAlert(showId)
        }
    }
    val onRemindMe: (String) -> Unit = { mediaId ->
        viewModel.remindTomorrow(mediaId)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(alertContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            pendingReminder = true
            alertPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            Toast.makeText(alertContext, R.string.reminder_set, Toast.LENGTH_LONG).show()
        }
    }
    LaunchedEffect(Unit) {
        // collectLatest: a newer change replaces the message still on screen.
        viewModel.libraryNotices.collectLatest { notice ->
            val question = when (notice) {
                is LibraryNotice.Status -> notice.question
                is LibraryNotice.AskEpisodes -> MomentAsk.Question.EPISODES
                is LibraryNotice.AskStarted -> MomentAsk.Question.STARTED
                else -> null
            }
            val message = when (notice) {
                is LibraryNotice.Status -> if (notice.status == WatchStatus.PLAN_TO_WATCH) {
                    resources.getString(R.string.status_added_to_watchlist)
                } else {
                    resources.getString(R.string.status_marked_as, notice.status.label)
                }.let { base ->
                    when {
                        question == MomentAsk.Question.LIKED -> resources.getString(R.string.question_liked, base)
                        question == MomentAsk.Question.EPISODES -> resources.getString(R.string.question_episodes, base)
                        question == MomentAsk.Question.REMINDER -> resources.getString(R.string.question_reminder, base)
                        notice.alertsTurnedOn -> resources.getString(R.string.status_alerts_turned_on, base)
                        else -> base
                    }
                }
                is LibraryNotice.AskEpisodes -> resources.getString(R.string.question_episodes_show, notice.title)
                is LibraryNotice.AskStarted ->
                    resources.getString(if (notice.isMovie) R.string.question_watched else R.string.question_started, notice.title)
                LibraryNotice.FavoriteTitle -> resources.getString(R.string.favorite_title_added)
                is LibraryNotice.FavoritePerson ->
                    resources.getString(R.string.favorite_person_added, notice.name)
                is LibraryNotice.Removed -> 
                    resources.getString(if (notice.fromWatchlist) R.string.status_removed_from_watchlist else R.string.status_removed)
                is LibraryNotice.EpisodesMarked -> resources.getQuantityString(
                    R.plurals.episodes_marked_up_to, notice.count, notice.count, notice.season, notice.episode
                )
            }
            val viewLabel = notice.tab?.let { resources.getString(R.string.status_view_in_library) }
            // The episode question replaces "Alert me", which offers the same thing.
            val alertShowId = (notice as? LibraryNotice.Status)?.alertShowId.takeIf { question != MomentAsk.Question.EPISODES }
            val askedAbout = (notice as? LibraryNotice.Status)?.mediaId ?: (notice as? LibraryNotice.AskEpisodes)?.showId
                ?: (notice as? LibraryNotice.AskStarted)?.mediaId
            val result = if (alertShowId != null || notice.undoToken != null || question != null) {
                val visuals = NoticeSnackbarVisuals(
                    // Yes, Not now and Undo fill the row; Library is one tap away in the bar below.
                    message, viewLabel.takeIf { question != MomentAsk.Question.EPISODES && question != MomentAsk.Question.REMINDER }, alertShowId, notice.undoToken,
                    question = question, mediaId = askedAbout, isMovie = (notice as? LibraryNotice.AskStarted)?.isMovie == true
                )
                val shown = snackbarHostState.showSnackbar(visuals)
                // Left to pass: a no, so it doesn't come back tomorrow.
                if (question != null && !visuals.answered && shown == SnackbarResult.Dismissed) viewModel.answerAsk(question, yes = false)
                shown
            } else {
                snackbarHostState.showSnackbar(
                    message = message,
                    actionLabel = viewLabel,
                    duration = SnackbarDuration.Short
                )
            }
            val tab = notice.tab
            if (result == SnackbarResult.ActionPerformed && tab != null) {
                viewModel.showInLibrary(tab)
                currentNav = MainNavDestination.LIBRARY
            }
        }
    }

    Row(modifier = Modifier.fillMaxSize()) {
        if (useNavigationRail && showTopNav) {
            AdaptiveTabletNavigationRail(
                currentNav = currentNav,
                availableHeight = adaptive.availableHeight,
                modifier = if (adaptive.isTelevision) {
                    Modifier.focusRequester(menuFocus).onFocusChanged { menuHasFocus = it.hasFocus }
                } else Modifier,
                onSelectDestination = { destination ->
                    if (destination == MainNavDestination.HOME) {
                        viewModel.closeHomeCatalogSection()
                    }
                    currentNav = destination
                    tabChoices++
                }
            )
        }

        Scaffold(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentWindowInsets = if (adaptive.isTelevision) {
                // Lists run on to the bottom and right edges. Title, season and person pages fill the screen.
                WindowInsets(left = if (showTopNav || selectedMedia != null || selectedPerson != null) 0.dp else 16.dp, top = 12.dp)
            } else if (useNavigationRail && showTopNav) {
                WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End)
            } else {
                WindowInsets.safeDrawing
            },
            snackbarHost = {
                // Above the keyboard, so Undo and View stay reachable while typing in Search.
                SnackbarHost(snackbarHostState, modifier = Modifier.imePadding()) { data ->
                    val notice = data.visuals as? NoticeSnackbarVisuals
                    MessageFrame(hasButtons = data.visuals.actionLabel != null || notice != null, onLeave = { data.dismiss() }) {
                    if (notice == null) {
                        Snackbar(data)
                    } else {
                        val buttonColor = MaterialTheme.colorScheme.inversePrimary
                        Snackbar(
                            modifier = Modifier.padding(12.dp),
                            actionOnNewLine = true,
                            action = {
                                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                                androidx.compose.foundation.layout.FlowRow {
                                    val yesNo = notice.question?.takeIf {
                                        it != MomentAsk.Question.LIKED
                                    }
                                    val askedAbout = notice.mediaId
                                    if (yesNo != null && askedAbout != null) {
                                        TextButton(
                                            onClick = {
                                                notice.answered = true
                                                when (yesNo) {
                                                    MomentAsk.Question.REMINDER -> onRemindMe(askedAbout)
                                                    MomentAsk.Question.STARTED -> viewModel.startedFromMessage(askedAbout, notice.isMovie)
                                                    else -> {
                                                        viewModel.answerAsk(MomentAsk.Question.EPISODES, yes = true)
                                                        onAlertMe(askedAbout)
                                                    }
                                                }
                                                data.dismiss()
                                            },
                                            modifier = Modifier.testTag("question_yes")
                                        ) {
                                            Text(
                                                stringResource(
                                                    when (yesNo) {
                                                        MomentAsk.Question.REMINDER -> R.string.question_yes_remind_me
                                                        MomentAsk.Question.STARTED -> if (notice.isMovie) R.string.question_yes_watched else R.string.question_yes_started
                                                        else -> R.string.question_yes_tell_me
                                                    }
                                                ),
                                                color = buttonColor
                                            )
                                        }
                                        TextButton(
                                            onClick = {
                                                notice.answered = true
                                                viewModel.answerAsk(yesNo, yes = false)
                                                data.dismiss()
                                            },
                                            modifier = Modifier.testTag("question_not_now")
                                        ) { Text(stringResource(R.string.question_not_now), color = buttonColor) }
                                    }
                                    notice.alertShowId?.let { showId ->
                                        TextButton(
                                            onClick = {
                                                onAlertMe(showId)
                                                data.dismiss()
                                            },
                                            modifier = Modifier.testTag("snackbar_alert_me")
                                        ) { Text(stringResource(R.string.alert_me_action), color = buttonColor) }
                                    }
                                    notice.undoToken?.let { token ->
                                        TextButton(
                                            onClick = {
                                                notice.answered = true
                                                viewModel.undoLastChange(token)
                                                data.dismiss()
                                            },
                                            modifier = Modifier.testTag("snackbar_undo")
                                        ) { Text(stringResource(R.string.undo_action), color = buttonColor) }
                                    }
                                    notice.actionLabel?.let { label ->
                                        TextButton(onClick = { data.performAction() }) {
                                            Text(label, color = buttonColor)
                                        }
                                    }
                                }
                            }
                        ) {
                            Column {
                                Text(notice.message)
                                val rated = notice.mediaId.takeIf { notice.question == MomentAsk.Question.LIKED }
                                if (rated != null) Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                                ) {
                                    (1..10).forEach { points ->
                                        val label = stringResource(R.string.question_points, points)
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .clip(com.example.ui.theme.WpShapes.small)
                                                .border(1.dp, buttonColor.copy(alpha = 0.5f), com.example.ui.theme.WpShapes.small)
                                                .clickable(onClickLabel = label) {
                                                    notice.answered = true
                                                    viewModel.rateFromMessage(rated, points)
                                                    data.dismiss()
                                                }
                                                .testTag("question_points_$points")
                                        ) {
                                            Text("$points", color = buttonColor, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            },
            bottomBar = {
                if (!useNavigationRail && showTopNav) {
                    NavigationBar(
                        modifier = Modifier
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .testTag("bottom_nav_bar"),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        tonalElevation = MaterialTheme.colorScheme.surfaceVariant.let { 4.dp }
                    ) {
                        MainNavDestination.entries.forEach { destination ->
                            val selected = currentNav == destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentNav = destination },
                                alwaysShowLabel = true,
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = destination.title
                                    )
                                },
                                label = {
                                    Text(
                                        text = destination.title,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = WatchPilotColors.current.goldChipContainer,
                                    selectedIconColor = WatchPilotColors.current.goldAccent,
                                    selectedTextColor = WatchPilotColors.current.goldAccent,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(destination.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            AnimatedContent(
                targetState = Pair(
                    Triple(selectedPerson, selectedMedia, selectedSeasonForDetail),
                    Pair(if (currentNav == MainNavDestination.HOME) activeHomeSection else null, overlay)
                ),
                contentKey = ::pageKey,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "screenTransition",
                modifier = if ((selectedMedia != null && selectedPerson == null && selectedSeasonForDetail == null) || selectedPerson != null) {
                    // Title and person details run edge to edge, so the backdrop reaches under the status bar.
                    val direction = LocalLayoutDirection.current
                    Modifier.padding(
                        start = innerPadding.calculateStartPadding(direction),
                        end = innerPadding.calculateEndPadding(direction),
                        bottom = innerPadding.calculateBottomPadding()
                    )
                } else {
                    Modifier.padding(innerPadding)
                }
            ) { shown ->
            val (detailTriple, under) = shown
            val (activeSection, activeOverlay) = under
            val (activePerson, activeMedia, activeSeason) = detailTriple
            val depth = when {
                activePerson != null || activeMedia != null -> 2
                activeOverlay != null || activeSection != null -> 1
                else -> 0
            }
            FocusedPage(pageFocus, pageKey(shown), depth, current = transition.targetState == EnterExitState.Visible, part = activeCollection to tabChoices) {
            if (activePerson != null) {
                val resolvedId = personDetail?.id?.takeIf { it > 0L } ?: activePerson.id
                val resolvedName = personDetail?.name?.takeIf { it.isNotBlank() } ?: activePerson.name
                val isPersonFavorite = remember(resolvedId, resolvedName, favoritePeople) {
                    favoritePeople.any { fav ->
                        (resolvedId > 0L && fav.personId == resolvedId) ||
                            fav.name.equals(resolvedName, ignoreCase = true)
                    }
                }
                PersonDetailScreen(
                    person = activePerson,
                    detailDto = personDetail,
                    isLoading = isLoadingPersonDetail,
                    isFavorite = isPersonFavorite,
                    trackedMedia = allMedia,
                    onBack = { viewModel.selectPersonForDetail(null) },
                    onToggleFavorite = { viewModel.toggleFavoritePerson(activePerson, personDetail) },
                    onMediaClick = { media -> viewModel.openMediaFromDetail(media) },
                    onToggleWatchlist = { media ->
                        viewModel.toggleWatchlistQuick(media)
                    }
                )
            } else if (activeMedia != null) {
                if (activeSeason != null) {
                    SeasonDetailScreen(
                        media = activeMedia,
                        season = activeSeason,
                        viewModel = viewModel,
                        effectiveRegionCode = effectiveRegion,
                        onBack = { viewModel.closeSeasonDetail() }
                    )
                } else {
                    TitlePage(
                        media = activeMedia,
                        viewModel = viewModel,
                        availableCollections = customCollections,
                        effectiveRegionCode = effectiveRegion,
                        onBack = { viewModel.closeMediaDetail() }
                    )
                }
            } else if (activeOverlay == OVERLAY_TONIGHT) {
                val tonightUi by viewModel.tonightUi.collectAsStateWithLifecycle()
                val trialUsed by viewModel.guestTonightSessionsUsed.collectAsStateWithLifecycle()
                val firstOpening by viewModel.tonightIsFirstOpening.collectAsStateWithLifecycle()
                val seenTitles by viewModel.seenQuestionTitles.collectAsStateWithLifecycle()
                val seenSaved by viewModel.seenQuestionSaved.collectAsStateWithLifecycle()
                val tonightPrefs by viewModel.userPreferences.collectAsStateWithLifecycle()
                val tonightLanguages = if (tonightPrefs.filterCatalogByLanguage) tonightPrefs.languageCode else com.example.util.LanguageSelection.ALL
                com.example.ui.components.TonightPickerScreen(
                    ui = tonightUi,
                    watchlistOnly = tonightWatchlistOnly == true,
                    hasMyApps = monetizationState.subscribedProviders.isNotEmpty(),
                    scrollState = tonightScroll,
                    onOptions = { mood, time, audience -> viewModel.setTonightOptions(mood, time, audience) },
                    onPage = { viewModel.setTonightPage(it) },
                    // Guests keep their apps on this phone; they move to the account at sign-in.
                    onAddApps = { viewModel.openStreamingApps("tonight") },
                    onBack = { viewModel.closeTonightPicker() },
                    onOpen = { entity ->
                        viewModel.onTonightPickChosen(entity, action = "open")
                        viewModel.openMediaFromSearch(entity)
                    },
                    onAddToWatchlist = { entity ->
                        viewModel.onTonightPickChosen(entity, action = "watchlist")
                        viewModel.updateStatus(entity.id, WatchStatus.PLAN_TO_WATCH)
                    },
                    logoFor = { name -> viewModel.logoForProvider(name) },
                    onWatch = { entity, provider ->
                        viewModel.onTonightPickChosen(entity, action = "watch", provider = provider)
                        com.example.util.WatchProviderLauncher.launchProvider(
                            context = context,
                            providerName = provider,
                            mediaId = entity.id,
                            title = entity.title,
                            releaseYear = entity.releaseYear,
                            regionCode = viewModel.effectiveRegionCode.value
                        )
                    },
                    languageCodes = tonightLanguages.takeIf { tonightWatchlistOnly != true },
                    regionCode = effectiveRegion,
                    onLanguagesChange = { viewModel.setTonightLanguages(it) },
                    seenTitles = seenTitles,
                    seenSaved = seenSaved,
                    onSeen = { viewModel.onSeenTitleTapped(it) },
                    onSeenDismiss = { viewModel.dismissSeenQuestion() },
                    // The opening that ends first setup isn't one of the free sessions, so nothing to count there.
                    trialNote = if (firstOpening) null else com.example.util.GuestTonightTrial.note(com.example.util.GuestTonightTrial.unlimited(context, currentUser != null), trialUsed),
                    onSwipeTogether = if (adaptive.isTelevision) null else {{
                        com.example.util.AnalyticsTracker.logEvent("match_entry", mapOf("surface" to "tonight"))
                        viewModel.openSwipeMatch()
                    }},
                    // Someone picking from the watchlist came from Library and goes back there.
                    onGoHome = if (tonightWatchlistOnly == true) null else {
                        {
                            com.example.util.AnalyticsTracker.logEvent("tonight_go_home", mapOf("setup" to firstOpening.toString()))
                            currentNav = MainNavDestination.HOME
                            viewModel.closeTonightPicker()
                        }
                    },
                    // Only someone who picked apps: it's about what those apps cost.
                    onMoneySaver = if (!firstOpening || adaptive.isTelevision || monetizationState.subscribedProviders.isEmpty()) null else {
                        {
                            com.example.util.AnalyticsTracker.logEvent("money_saver_entry", mapOf("surface" to "tonight"))
                            viewModel.openOttMoneySaver()
                        }
                    }
                )
            } else if (activeOverlay == OVERLAY_CALENDAR) {
                // A status changed on a title page opened from here changes what is coming up.
                LaunchedEffect(trackedMedia) { viewModel.loadUpcomingCalendar() }
                com.example.ui.components.UpcomingCalendarScreen(
                    loading = upcomingCalendar.loading,
                    today = upcomingCalendar.today,
                    days = upcomingCalendar.days,
                    listState = calendarListState,
                    onOpenTitle = { id -> viewModel.selectMedia(id) },
                    onFindShows = {
                        viewModel.closeUpcomingCalendar()
                        currentNav = MainNavDestination.SEARCH
                    },
                    onBack = { viewModel.closeUpcomingCalendar() }
                )
            } else if (activeCollection != null && currentNav == MainNavDestination.HOME) {
                val trackedMediaById = remember(trackedMedia) { trackedMedia.associateBy { it.id } }
                HomeCollectionGridScreen(
                    collection = activeCollection!!,
                    trackedMediaById = trackedMediaById,
                    // The list stays open underneath, so Back from the title returns to it.
                    onMediaClick = { media -> viewModel.openMediaFromSearch(media) },
                    onBack = { viewModel.closeHomeCollection() },
                    onToggleWatchlist = { viewModel.toggleWatchlistQuick(it) }
                )
            } else if (activeSection != null && currentNav == MainNavDestination.HOME) {
                val trackedMediaById = remember(trackedMedia) { trackedMedia.associateBy { it.id } }
                val sectionLanguages = remember(activeSectionGridState.items) {
                    com.example.util.CatalogFilterRules.languagesIn(activeSectionGridState.items)
                }
                val sectionItems = remember(activeSectionGridState.items, languageFilter) {
                    com.example.util.CatalogFilterRules.apply(activeSectionGridState.items, language = languageFilter)
                }
                HomeSectionGridScreen(
                    section = activeSection,
                    regionName = regionDisplayName,
                    selectedLanguage = languageFilter,
                    availableLanguages = sectionLanguages,
                    onSelectLanguage = { viewModel.selectedLanguageFilter.value = it },
                    items = sectionItems,
                    totalAvailableCount = activeSectionGridState.totalAvailableCount,
                    selectedType = selectedTypeFilter,
                    selectedGenre = selectedGenreFilter,
                    availableGenres = availableGenres,
                    isLoadingMore = activeSectionGridState.isLoadingMore,
                    hasMore = activeSectionGridState.hasMore,
                    onSelectType = { type -> viewModel.selectedTypeFilter.value = type },
                    onSelectGenre = { genre -> viewModel.selectedGenreFilter.value = genre },
                    onLoadMore = { viewModel.loadMoreForHomeSection(activeSection) },
                    onMediaClick = { id -> viewModel.selectMedia(id) },
                    onBack = { viewModel.closeHomeCatalogSection() },
                    onToggleWatchlist = { viewModel.toggleWatchlistQuick(it) },
                    people = activeSectionGridState.people,
                    onPersonClick = { person -> viewModel.selectPersonForDetail(person) },
                    isFilterLocked = isHomeSectionFilterLocked,
                    isGenreFilterLocked = isHomeSectionGenreLocked,
                    trackedMediaById = trackedMediaById
                )
            } else {
                if (currentNav != MainNavDestination.HOME) {
                    BackHandler {
                        currentNav = MainNavDestination.HOME
                    }
                } else if (adaptive.isTelevision && !menuHasFocus) {
                    // However far down Home someone is, Back reaches the menu; from there it leaves the app.
                    BackHandler { runCatching { menuFocus.requestFocus() } }
                }

                when (currentNav) {
                    MainNavDestination.HOME -> HomeScreen(
                        viewModel = viewModel,
                        onMediaClick = { id -> viewModel.selectMedia(id) },
                        onPersonClick = { person -> viewModel.selectPersonForDetail(person) },
                        onNavigateToSearch = { currentNav = MainNavDestination.SEARCH },
                        onOpenSection = { section -> viewModel.openHomeCatalogSection(section) },
                        gridState = homeGridState
                    )

                    MainNavDestination.TRAILERS -> TrailersScreen(
                        viewModel = viewModel,
                        onMediaClick = { id -> viewModel.selectMedia(id) }
                    )

                    MainNavDestination.SEARCH -> SearchScreen(
                        viewModel = viewModel,
                        onMediaClick = { id -> viewModel.selectMedia(id) },
                        sponsored = if (monetizationState.isPro) null else { adModifier ->
                            com.example.ui.components.SponsoredBannerCard(
                                isPro = false,
                                onRemoveAdsClick = { viewModel.openPaywall("Remove all ads across WatchPilot with WatchPilot Pro.") },
                                tagSuffix = "search",
                                modifier = adModifier
                            )
                        }
                    )

                    MainNavDestination.LIBRARY -> LibraryScreen(
                        viewModel = viewModel,
                        onMediaClick = { id -> viewModel.selectMedia(id) },
                        onExploreClick = {
                            viewModel.closeHomeCatalogSection()
                            currentNav = MainNavDestination.HOME
                        }
                    )

                    MainNavDestination.PROFILE -> ProfileScreen(
                        viewModel = viewModel
                    )
                }
            }
            }
        }

        // WatchPilot Global Modal Bottom Sheets
        if (showPaywall) {
            val watchingShows = remember(allMedia) {
                allMedia.count { it.getWatchStatusEnum() == WatchStatus.WATCHING && EpisodeAlerts.supports(it.id) }
            }
            WatchPilotProPaywallSheet(
                monetizationState = monetizationState,
                triggerReason = paywallReason,
                onDismiss = { viewModel.dismissPaywall() },
                onPurchaseSku = { act, sku -> viewModel.purchasePro(act, sku) },
                onRestorePurchases = { viewModel.restorePurchases() },
                onActivateSandboxPro = { viewModel.activateSandboxPro() },
                onDeactivateSandboxPro = { viewModel.deactivateSandboxPro() },
                onWatchRewardedTrialAd = { viewModel.grantRewardedTrialPass("paywall") },
                trackedShows = watchingShows,
                onPlanSelected = { viewModel.onPaywallPlanSelected(it) }
            )
        }

        val pendingMatchInviteCode by viewModel.pendingMatchInviteCode.collectAsStateWithLifecycle()
        // MovieverseApp only renders after onboarding, so an invite never interrupts it.
        LaunchedEffect(pendingMatchInviteCode) {
            if (pendingMatchInviteCode != null) viewModel.openMatchInvite()
        }

        if (showSwipeMatch && !swipeMatchBehindTitle) {
            SwipeToMatchSheet(
                currentUser = currentUser,
                matchRoomState = matchRoomState,
                skippedIds = skippedMatchIds,
                monetizationState = monetizationState,
                onDismiss = { viewModel.closeSwipeMatch() },
                onSignInWithGoogle = { act ->
                    viewModel.signInWithGoogle(
                        activity = act,
                        onError = { err -> viewModel.reportMatchRoomAuthError(err) }
                    )
                },
                onCreateRoom = { providers -> viewModel.createMatchRoom(providers) },
                onJoinRoom = { code, via -> viewModel.joinMatchRoom(code, via) },
                onSwipeCandidate = { cand, liked -> viewModel.swipeMatchCard(cand, liked) },
                onLeaveOrCloseRoom = { viewModel.leaveOrCloseMatchRoom() },
                onOpenMatchedMedia = { id, title, yr, type ->
                    viewModel.openMatchedMediaFromRoom(id, title, yr, type)
                },
                onWatchRewardedTrialAd = { viewModel.grantRewardedTrialPass("swipe_match") },
                effectiveRegionCode = effectiveRegion,
                prefillJoinCode = pendingMatchInviteCode,
                onAddMatchedToWatchlist = { id, title, yr, type ->
                    viewModel.addMatchedTitleToWatchlist(id, title, yr, type)
                },
                onPickResult = { candidateId -> viewModel.pickMatchRoomResult(candidateId) },
                onGuestUpgrade = { viewModel.onMatchGuestUpgradeTap() }
            )
        }

        if (showStreamingApps) {
            com.example.ui.components.StreamingAppsSheet(
                regionCode = effectiveRegion,
                selected = monetizationState.subscribedProviders,
                logos = providerLogos,
                onToggle = { name -> viewModel.toggleSubscribedProvider(name) },
                onDone = { viewModel.closeStreamingApps(done = true) },
                onDismiss = { viewModel.closeStreamingApps(done = false) }
            )
        }

        if (showOttMoneySaver) {
            val autopilot by viewModel.autopilotState.collectAsStateWithLifecycle()
            OttMoneySaverSheet(
                monetizationState = monetizationState,
                summary = ottMoneySaverSummary,
                providerLogos = providerLogos,
                effectiveRegionCode = effectiveRegion,
                onDismiss = { viewModel.closeOttMoneySaver() },
                onToggleProvider = { name -> viewModel.toggleSubscribedProvider(name) },
                onSetPrice = { name, price, months -> viewModel.setSubscriptionPrice(name, price, months) },
                onToggleStreamOnMyAppsOnly = { enabled -> viewModel.setStreamOnMyAppsOnly(enabled) },
                onUpgradePro = {
                    viewModel.closeOttMoneySaver()
                    viewModel.openPaywall("Unlock the full Money saver with WatchPilot Pro: see which apps to keep, pause or cancel.")
                },
                autopilot = autopilot,
                onSetAutopilotPace = { hours -> viewModel.setAutopilotPace(hours) },
                onAutopilotShare = { viewModel.logAutopilotShare() },
                onAutopilotUpgrade = {
                    viewModel.logAutopilotUpgradeTap()
                    viewModel.closeOttMoneySaver()
                    viewModel.openPaywall("Turn on Streaming Autopilot with WatchPilot Pro: a 3-month plan of which apps to keep, start and pause, with a reminder before each renewal you don't need.")
                },
                onSetRenewalDay = { name, day -> viewModel.setRenewalDay(name, day) }
            )
        }

        if (showWhatsNew && selectedMedia == null && selectedPerson == null) {
            com.example.ui.components.WhatsNewSheet(
                onDismiss = { viewModel.dismissWhatsNew() },
                onTryTonight = {
                    viewModel.dismissWhatsNew()
                    currentNav = MainNavDestination.HOME
                    viewModel.openTonightPicker(watchlistOnly = false)
                },
                onChooseLanguages = {
                    currentNav = MainNavDestination.PROFILE
                    viewModel.openRegionLanguageRequest.value = true
                },
                onOpenCalendar = {
                    viewModel.dismissWhatsNew()
                    currentNav = MainNavDestination.HOME
                    viewModel.openUpcomingCalendar("whats_new")
                },
                onOpenAutopilot = {
                    viewModel.dismissWhatsNew()
                    viewModel.openOttMoneySaver()
                }
            )
        }

        if (showLegalDialog) {
            LegalComplianceDialog(
                onDismiss = { viewModel.closeLegalCompliance() }
            )
        }

        LaunchedEffect(reviewRequested) {
            if (reviewRequested) {
                // Let the "marked watched" feedback finish before Play's card appears.
                delay(1_500)
                context.findActivity()?.let { InAppReview.launch(it) }
                viewModel.onReviewRequestLaunched()
            }
        }
    }
    }
}

@Composable
internal fun AdaptiveTabletNavigationRail(
    currentNav: MainNavDestination,
    availableHeight: Dp,
    onSelectDestination: (MainNavDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val isShortLandscapeHeight = availableHeight < 540.dp
    val isUltraShortHeight = availableHeight < 420.dp

    val television = LocalAdaptiveLayoutInfo.current.isTelevision
    val selectedItem = remember { FocusRequester() }

    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        // On a TV the panel reaches the edges of the screen; what is on it keeps its distance.
        windowInsets = if (television) WindowInsets(left = TelevisionEdge, top = TelevisionEdge, bottom = TelevisionEdge)
        else WindowInsets.safeDrawing.only(
            WindowInsetsSides.Vertical + WindowInsetsSides.Start
        ),
        header = if (isUltraShortHeight) {
            null
        } else {
            {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(
                        top = if (isShortLandscapeHeight) 2.dp else 8.dp,
                        bottom = if (isShortLandscapeHeight) 4.dp else 12.dp
                    )
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF0A1119),
                        border = BorderStroke(
                            1.5.dp,
                            Brush.linearGradient(listOf(CinemaGold, CinemaCyan))
                        ),
                        modifier = Modifier.size(if (isShortLandscapeHeight) 32.dp else 40.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.watchpilot_aperture_icon),
                            contentDescription = "WatchPilot",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }
                }
            }
        },
        modifier = modifier
            // Coming in with a remote lands on the open tab, not on whichever item is level with the page.
            .then(if (television) Modifier.focusProperties { onEnter = { selectedItem.requestFocus() } }.focusGroup() else Modifier)
            .fillMaxHeight()
            .testTag("tablet_nav_rail")
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (isShortLandscapeHeight) {
                Arrangement.spacedBy(0.dp, Alignment.Top)
            } else {
                Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
            }
        ) {
            MainNavDestination.entries.forEach { destination ->
                val selected = currentNav == destination
                NavigationRailItem(
                    selected = selected,
                    onClick = { onSelectDestination(destination) },
                    alwaysShowLabel = true,
                    icon = {
                        Icon(
                            imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                            contentDescription = destination.title,
                            modifier = if (isShortLandscapeHeight) Modifier.size(20.dp) else Modifier
                        )
                    },
                    label = {
                        Text(
                            text = destination.title,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = NavigationRailItemDefaults.colors(
                        indicatorColor = WatchPilotColors.current.goldChipContainer,
                        selectedIconColor = WatchPilotColors.current.goldAccent,
                        selectedTextColor = WatchPilotColors.current.goldAccent,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = (if (selected) Modifier.focusRequester(selectedItem) else Modifier).testTag(destination.testTag)
                )
            }
        }
    }
}

/** A status message that also offers to turn on new episode alerts for the show. */
private class NoticeSnackbarVisuals(
    override val message: String,
    override val actionLabel: String?,
    /** Set to offer "Alert me" for this show. */
    val alertShowId: String?,
    /** Set to offer "Undo" for the change. */
    val undoToken: Long?,
    /** Asked in the message, about [mediaId]. */
    val question: MomentAsk.Question? = null,
    val mediaId: String? = null,
    val isMovie: Boolean = false
) : SnackbarVisuals {
    /** Set when a button was used, so closing the message doesn't also count as "no". */
    var answered = false
    override val withDismissAction: Boolean = false
    override val duration: SnackbarDuration = SnackbarDuration.Long
}
