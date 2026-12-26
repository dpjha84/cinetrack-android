package com.example.ui.screens

import com.example.ui.theme.WpShapes
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import com.example.util.OttMoneySaverCalculator
import com.example.util.OnboardingTitleGoal
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import android.os.Build
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.FavoritePersonEntity
import com.example.data.local.MediaEntity
import com.example.data.local.SampleMediaData
import com.example.data.model.MediaType
import com.example.data.model.TmdbSearchResultItem
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.LightBackground
import com.example.ui.theme.WatchPilotColors
import com.example.ui.util.LocalAdaptiveLayoutInfo
import com.example.ui.viewmodel.MediaViewModel
import com.example.ui.viewmodel.STEP_APPS
import com.example.ui.viewmodel.STEP_TASTE
import com.example.ui.viewmodel.STEP_TITLES
import com.example.ui.viewmodel.STEP_WELCOME
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.example.util.findActivity
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

@Composable
fun OnboardingScreen(
    viewModel: MediaViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    val step by viewModel.onboardingStep.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val authLoading by viewModel.onboardingAuthLoading.collectAsStateWithLifecycle()
    val authError by viewModel.onboardingAuthError.collectAsStateWithLifecycle()

    val selectedGenres by viewModel.onboardingSelectedGenres.collectAsStateWithLifecycle()
    val favoritePeople by viewModel.favoritePeople.collectAsStateWithLifecycle()
    val popularPeople by viewModel.onboardingPopularPeople.collectAsStateWithLifecycle()
    val personQuery by viewModel.onboardingPersonQuery.collectAsStateWithLifecycle()
    val personSearchResults by viewModel.onboardingPersonSearchResults.collectAsStateWithLifecycle()
    val isLoadingPeople by viewModel.isLoadingOnboardingPeople.collectAsStateWithLifecycle()

    val popularTitles by viewModel.onboardingPopularTitles.collectAsStateWithLifecycle()
    val titleQuery by viewModel.onboardingTitleQuery.collectAsStateWithLifecycle()
    val titleSearchResults by viewModel.onboardingTitleSearchResults.collectAsStateWithLifecycle()
    val isLoadingTitles by viewModel.isLoadingOnboardingTitles.collectAsStateWithLifecycle()
    val allMedia by viewModel.allMedia.collectAsStateWithLifecycle()
    val effectiveRegion by viewModel.effectiveRegionCode.collectAsStateWithLifecycle()
    val welcomeShowcaseTitles = remember(popularTitles, allMedia) {
        val pool = (popularTitles + allMedia + SampleMediaData.getInitialCatalog())
            .distinctBy { it.id }
            .filter { it.posterUrl.isNotBlank() || it.backdropUrl.isNotBlank() }
        val movies = pool.filter { it.getMediaTypeEnum() == MediaType.MOVIE }
        val shows = pool.filter { it.getMediaTypeEnum() == MediaType.TV_SHOW }
        buildList {
            val maxPairs = maxOf(movies.size, shows.size).coerceAtMost(5)
            for (i in 0 until maxPairs) {
                if (i < movies.size) add(movies[i])
                if (i < shows.size) add(shows[i])
            }
        }.take(8).ifEmpty { SampleMediaData.getInitialCatalog().take(8) }
    }

    var ambientActiveIndex by remember(welcomeShowcaseTitles.size) { mutableIntStateOf(0) }
    LaunchedEffect(welcomeShowcaseTitles.size, ambientActiveIndex) {
        if (welcomeShowcaseTitles.size > 1) {
            delay(3200L)
            ambientActiveIndex = (ambientActiveIndex + 1) % welcomeShowcaseTitles.size
        }
    }
    val safeAmbientIndex = if (welcomeShowcaseTitles.isNotEmpty()) ambientActiveIndex % welcomeShowcaseTitles.size else 0
    val activeAmbientMedia = welcomeShowcaseTitles.getOrNull(safeAmbientIndex)
    val backdropAlpha by animateFloatAsState(
        targetValue = if (step == 0) 0.36f else 0.30f,
        animationSpec = tween(durationMillis = 520),
        label = "onboardingBackdropAlpha"
    )

    val enjoyedIds = remember(allMedia) { allMedia.filter { it.isFavorite }.mapTo(HashSet()) { it.id } }

    val isRetune by viewModel.onboardingIsRetune.collectAsStateWithLifecycle()
    // Already while Welcome is on screen: the apps question comes next.
    LaunchedEffect(effectiveRegion, isRetune) { if (!isRetune) viewModel.loadSetupApps() }
    val titlesOnly by viewModel.onboardingTitlesOnly.collectAsStateWithLifecycle()
    // Opened from Home, Back ends there; in first setup it goes to Welcome.
    val goBack: () -> Unit = {
        when {
            step == STEP_TITLES && !titlesOnly -> viewModel.setOnboardingStep(STEP_TASTE)
            isRetune -> viewModel.completeOnboarding()
            else -> viewModel.setOnboardingStep(STEP_WELCOME)
        }
    }
    if (step > STEP_WELCOME) BackHandler(onBack = goBack)

    val adaptive = LocalAdaptiveLayoutInfo.current
    val containerMaxWidth = when {
        adaptive.isExpanded -> 1040.dp
        adaptive.isTabletOrWide -> 760.dp
        else -> 640.dp
    }

    val themeColors = WatchPilotColors.current
    val rootGradientColors = if (themeColors.isDark) {
        listOf(
            Color(0xFF0A1119),
            DarkBackground,
            Color(0xFF101521)
        )
    } else {
        listOf(
            LightBackground,
            Color(0xFFF1F5F9),
            Color(0xFFE9EFF8)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(colors = rootGradientColors))
            .imePadding()
            .testTag("onboarding_root")
    ) {
        OnboardingAmbientBackdrop(
            activeMedia = activeAmbientMedia,
            imageAlpha = backdropAlpha,
            isInteractiveStep = step > 0,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally { width -> if (forward) width / 4 else -width / 4 } + fadeIn(tween(240))) togetherWith
                        (slideOutHorizontally { width -> if (forward) -width / 4 else width / 4 } + fadeOut(tween(180)))
                },
                label = "onboardingStepTransition",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { activeStep ->
                when (activeStep) {
                    STEP_WELCOME -> OnboardingWelcomeStep(
                        currentUser = currentUser,
                        isLoading = authLoading,
                        errorMessage = authError,
                        showcaseTitles = welcomeShowcaseTitles,
                        sharedActiveIndex = safeAmbientIndex,
                        onSelectShowcaseIndex = { ambientActiveIndex = it },
                        showAmbientBackdrop = false,
                        onGoogleSignIn = {
                            if (activity != null) {
                                viewModel.signInWithGoogleDuringOnboarding(activity)
                            }
                        },
                        onContinueSignedIn = { viewModel.advanceFromOnboardingWelcome() },
                        onStart = { viewModel.startWatching() }
                    )

                    STEP_TASTE -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = containerMaxWidth)
                                .fillMaxSize()
                        ) {
                            OnboardingFavoritePeopleStep(
                                query = personQuery,
                                onQueryChange = { viewModel.updateOnboardingPersonQuery(it) },
                                people = if (personQuery.isNotBlank()) personSearchResults else popularPeople,
                                favoritePeople = favoritePeople,
                                isLoading = isLoadingPeople,
                                onTogglePerson = { person -> viewModel.toggleOnboardingPerson(person) },
                                onBack = goBack,
                                onNext = { viewModel.setOnboardingStep(STEP_TITLES) }
                            )
                        }
                    }

                    STEP_APPS -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = containerMaxWidth)
                                .fillMaxSize()
                        ) {
                            val appsMonetization by viewModel.monetizationState.collectAsStateWithLifecycle()
                            val appLogos by viewModel.providerLogos.collectAsStateWithLifecycle()
                            val pickedLanguages by viewModel.onboardingLanguages.collectAsStateWithLifecycle()
                            val languagePrefs by viewModel.userPreferences.collectAsStateWithLifecycle()
                            // The country's own list and the logos come together. Wait for them a little, so
                            // apps don't change places under a finger; offline the built-in list has to do.
                            var waited by remember { mutableStateOf(false) }
                            LaunchedEffect(Unit) {
                                delay(5_000)
                                waited = true
                            }
                            OnboardingStreamingAppsStep(
                                regionCode = effectiveRegion,
                                selected = appsMonetization.subscribedProviders,
                                logos = appLogos,
                                isLoading = appLogos.isEmpty() && !waited,
                                onToggle = { viewModel.toggleSubscribedProvider(it) },
                                languages = pickedLanguages ?: com.example.util.LanguageSelection.parse(languagePrefs.languageCode),
                                onLanguagesChange = { viewModel.onboardingLanguages.value = it },
                                onBack = goBack,
                                onNext = { viewModel.finishAppsQuestion() }
                            )
                        }
                    }

                    else -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = containerMaxWidth)
                                .fillMaxSize()
                        ) {
                            val rankedPopularTitles = remember(popularTitles, selectedGenres) {
                                OnboardingTitleGoal.rankForTaste(popularTitles, selectedGenres)
                            }
                            OnboardingWatchedTitlesStep(
                                query = titleQuery,
                                onQueryChange = { viewModel.updateOnboardingTitleQuery(it) },
                                titles = if (titleQuery.isNotBlank()) titleSearchResults else rankedPopularTitles,
                                enjoyedIds = enjoyedIds,
                                isLoading = isLoadingTitles,
                                onToggle = { media -> viewModel.toggleOnboardingTitleFavorite(media) },
                                onBack = goBack,
                                onFinish = { viewModel.completeOnboarding() }
                            )
                        }
                    }
                }
            }
        }

    }
}

@Composable
internal fun OnboardingAmbientBackdrop(
    activeMedia: MediaEntity?,
    imageAlpha: Float,
    isInteractiveStep: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "onboardingBackdropMotion")
    val ambientScale by infiniteTransition.animateFloat(
        initialValue = 1.03f,
        targetValue = 1.11f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "onboardingAmbientScale"
    )
    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(if (isInteractiveStep) 22.dp else 26.dp)
    } else {
        Modifier
    }

    val colors = WatchPilotColors.current
    val effectiveImageAlpha = if (colors.isDark) imageAlpha else (imageAlpha * 0.55f)
    val scrimColors = if (colors.isDark) {
        if (isInteractiveStep) {
            listOf(
                Color(0x840A1119),
                Color(0x9A0B0D13),
                DarkBackground.copy(alpha = 0.86f)
            )
        } else {
            listOf(
                Color(0x880A1119),
                Color(0x9E0B0D13),
                DarkBackground.copy(alpha = 0.95f)
            )
        }
    } else {
        if (isInteractiveStep) {
            listOf(
                LightBackground.copy(alpha = 0.86f),
                LightBackground.copy(alpha = 0.82f),
                LightBackground.copy(alpha = 0.94f)
            )
        } else {
            listOf(
                LightBackground.copy(alpha = 0.84f),
                LightBackground.copy(alpha = 0.78f),
                LightBackground.copy(alpha = 0.95f)
            )
        }
    }

    Box(modifier = modifier.testTag("onboarding_ambient_backdrop")) {
        AnimatedContent(
            targetState = activeMedia,
            transitionSpec = {
                fadeIn(tween(850)) togetherWith fadeOut(tween(850))
            },
            label = "onboardingAmbientCrossfade",
            modifier = Modifier.fillMaxSize()
        ) { media ->
            val ambientSource = media?.backdropUrl?.ifBlank { media.posterUrl }.orEmpty()
            if (ambientSource.isNotBlank()) {
                AsyncImage(
                    model = ambientSource,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(ambientScale)
                        .then(blurModifier)
                        .alpha(effectiveImageAlpha)
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.banner_cinema),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(ambientScale)
                        .then(blurModifier)
                        .alpha(effectiveImageAlpha * 0.92f)
                )
            }
        }

        // Scrim ensures comfortable readability while preserving subtle cinema glow across Light & Dark themes
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(colors = scrimColors))
        )

        if (isInteractiveStep) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                colors.goldAccent.copy(alpha = if (colors.isDark) 0.08f else 0.05f),
                                colors.cyanAccent.copy(alpha = if (colors.isDark) 0.06f else 0.04f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OnboardingWelcomeStep(
    currentUser: FirebaseUser?,
    isLoading: Boolean,
    errorMessage: String?,
    onGoogleSignIn: () -> Unit,
    onContinueSignedIn: () -> Unit,
    onStart: () -> Unit,
    showcaseTitles: List<MediaEntity> = emptyList(),
    sharedActiveIndex: Int? = null,
    onSelectShowcaseIndex: ((Int) -> Unit)? = null,
    showAmbientBackdrop: Boolean = true
) {
    val adaptive = LocalAdaptiveLayoutInfo.current
    val resolvedShowcase = remember(showcaseTitles) {
        if (showcaseTitles.isNotEmpty()) {
            showcaseTitles
        } else {
            SampleMediaData.getInitialCatalog().take(8)
        }
    }

    var localActiveIndex by remember(resolvedShowcase.size) { mutableIntStateOf(0) }
    LaunchedEffect(resolvedShowcase.size, localActiveIndex, sharedActiveIndex == null) {
        if (sharedActiveIndex == null && resolvedShowcase.size > 1) {
            delay(3200L)
            localActiveIndex = (localActiveIndex + 1) % resolvedShowcase.size
        }
    }

    val rawIndex = sharedActiveIndex ?: localActiveIndex
    val safeIndex = if (resolvedShowcase.isNotEmpty()) rawIndex % resolvedShowcase.size else 0
    val activeMedia = resolvedShowcase.getOrNull(safeIndex)
    val selectIndex: (Int) -> Unit = onSelectShowcaseIndex ?: { localActiveIndex = it }

    val infiniteTransition = rememberInfiniteTransition(label = "welcomeAmbient")
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "welcomeGlowPulse"
    )
    val driftOffset by infiniteTransition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "welcomeAmbientDrift"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        if (showAmbientBackdrop) {
            OnboardingAmbientBackdrop(
                activeMedia = activeMedia,
                imageAlpha = 0.34f,
                isInteractiveStep = false,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (adaptive.useTwoPaneLayout) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(0.86f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.widthIn(max = 420.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        WelcomeHeadlineAndPills(isTablet = true)
                        Spacer(modifier = Modifier.height(16.dp))
                        WelcomeAuthActionsSection(
                            currentUser = currentUser,
                            isLoading = isLoading,
                            errorMessage = errorMessage,
                            onGoogleSignIn = onGoogleSignIn,
                            onContinueSignedIn = onContinueSignedIn,
                            onStart = onStart
                        )
                    }
                }

                WelcomeAmbientCinemaShowcase(
                    items = resolvedShowcase,
                    activeIndex = safeIndex,
                    onSelectIndex = selectIndex,
                    glowPulse = glowPulse,
                    driftOffset = driftOffset,
                    isTablet = true,
                    fillStage = true,
                    modifier = Modifier
                        .weight(1.14f)
                        .fillMaxHeight()
                        .padding(vertical = 8.dp)
                )
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                val fillStage = maxHeight >= 520.dp
                if (fillStage) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // 1. Welcome to WatchPilot + Top App Features
                        Column(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .widthIn(max = 520.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = 8.dp, bottom = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            WelcomeHeadlineAndPills(isTablet = adaptive.isTabletOrWide)
                        }

                        // 2. Giant borderless rotating title cards filling the hero space
                        WelcomeAmbientCinemaShowcase(
                            items = resolvedShowcase,
                            activeIndex = safeIndex,
                            onSelectIndex = selectIndex,
                            glowPulse = glowPulse,
                            driftOffset = driftOffset,
                            isTablet = adaptive.isTabletOrWide,
                            fillStage = true,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )

                        // 3. Login buttons directly below title cards
                        Column(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .widthIn(max = 520.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = 8.dp, bottom = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            WelcomeAuthActionsSection(
                                currentUser = currentUser,
                                isLoading = isLoading,
                                errorMessage = errorMessage,
                                onGoogleSignIn = onGoogleSignIn,
                                onContinueSignedIn = onContinueSignedIn,
                                onStart = onStart
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 520.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            WelcomeHeadlineAndPills(isTablet = adaptive.isTabletOrWide)
                        }

                        WelcomeAmbientCinemaShowcase(
                            items = resolvedShowcase,
                            activeIndex = safeIndex,
                            onSelectIndex = selectIndex,
                            glowPulse = glowPulse,
                            driftOffset = driftOffset,
                            isTablet = adaptive.isTabletOrWide,
                            fillStage = false,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Column(
                            modifier = Modifier
                                .widthIn(max = 520.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            WelcomeAuthActionsSection(
                                currentUser = currentUser,
                                isLoading = isLoading,
                                errorMessage = errorMessage,
                                onGoogleSignIn = onGoogleSignIn,
                                onContinueSignedIn = onContinueSignedIn,
                                onStart = onStart
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeAmbientCinemaShowcase(
    items: List<MediaEntity>,
    activeIndex: Int,
    onSelectIndex: (Int) -> Unit,
    glowPulse: Float,
    driftOffset: Float,
    isTablet: Boolean,
    fillStage: Boolean,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val count = items.size
    val coroutineScope = rememberCoroutineScope()

    var targetVirtualSlot by remember { mutableIntStateOf(activeIndex.coerceIn(0, (count - 1).coerceAtLeast(0))) }
    var lastPreferredDirection by remember { mutableIntStateOf(1) }
    var isDragging by remember { mutableStateOf(false) }
    val animatableSlot = remember {
        Animatable(targetVirtualSlot.toFloat(), visibilityThreshold = 0.001f)
    }

    LaunchedEffect(activeIndex, count) {
        if (count <= 1) {
            targetVirtualSlot = 0
            animatableSlot.snapTo(0f)
            return@LaunchedEffect
        }
        val normalizedActive = ((activeIndex % count) + count) % count
        val currentMod = ((targetVirtualSlot % count) + count) % count
        if (normalizedActive != currentMod) {
            val forwardStep = (normalizedActive - currentMod + count) % count
            val backwardStep = forwardStep - count
            val delta = when {
                forwardStep == 1 && (count > 2 || lastPreferredDirection >= 0) -> 1
                backwardStep == -1 && (count > 2 || lastPreferredDirection < 0) -> -1
                abs(forwardStep) <= abs(backwardStep) -> forwardStep
                else -> backwardStep
            }
            targetVirtualSlot += delta
            lastPreferredDirection = if (delta >= 0) 1 else -1
        }
        if (!isDragging && animatableSlot.value != targetVirtualSlot.toFloat()) {
            animatableSlot.animateTo(
                targetValue = targetVirtualSlot.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.86f,
                    stiffness = 260f,
                    visibilityThreshold = 0.001f
                )
            )
        }
    }

    fun stepBy(delta: Int) {
        if (count <= 1 || delta == 0) return
        lastPreferredDirection = if (delta >= 0) 1 else -1
        targetVirtualSlot += delta
        val nextMod = ((targetVirtualSlot % count) + count) % count
        onSelectIndex(nextMod)
        coroutineScope.launch {
            animatableSlot.animateTo(
                targetValue = targetVirtualSlot.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.86f,
                    stiffness = 260f,
                    visibilityThreshold = 0.001f
                )
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("welcome_ambient_showcase")
    ) {
        val spotlightColors = WatchPilotColors.current
        // Subtle breathing radial cinema spotlight behind the sliding title posters
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(340.dp)
                .scale(glowPulse)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            spotlightColors.goldAccent.copy(alpha = if (spotlightColors.isDark) 0.20f else 0.14f),
                            spotlightColors.cyanAccent.copy(alpha = if (spotlightColors.isDark) 0.14f else 0.10f),
                            Color.Transparent
                        )
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (fillStage) Modifier.fillMaxHeight()
                    else Modifier.height(if (isTablet) 290.dp else 250.dp)
                )
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            val desiredCenterHeight = (maxHeight - 4.dp).coerceIn(210.dp, 440.dp)
            val maxAllowedCenterWidth = (maxWidth * 0.62f).coerceAtLeast(170.dp)
            val centerCardWidth = (desiredCenterHeight * (2f / 3f)).coerceAtMost(maxAllowedCenterWidth)
            val sideHorizontalSpread = maxWidth * 0.30f
            val spreadPx = with(androidx.compose.ui.platform.LocalDensity.current) {
                sideHorizontalSpread.toPx().coerceAtLeast(1f)
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (count > 1) {
                            Modifier.pointerInput(count, spreadPx) {
                                detectHorizontalDragGestures(
                                    onDragStart = { isDragging = true },
                                    onHorizontalDrag = { _, dragAmount ->
                                        val deltaSlots = -dragAmount / spreadPx
                                        coroutineScope.launch {
                                            val clamped = (animatableSlot.value + deltaSlots).coerceIn(
                                                targetVirtualSlot - 1.35f,
                                                targetVirtualSlot + 1.35f
                                            )
                                            animatableSlot.snapTo(clamped)
                                        }
                                    },
                                    onDragEnd = {
                                        isDragging = false
                                        val displacement = animatableSlot.value - targetVirtualSlot.toFloat()
                                        val stepDelta = when {
                                            displacement > 0.20f -> 1
                                            displacement < -0.20f -> -1
                                            else -> 0
                                        }
                                        if (stepDelta != 0) {
                                            stepBy(stepDelta)
                                        } else {
                                            coroutineScope.launch {
                                                animatableSlot.animateTo(
                                                    targetValue = targetVirtualSlot.toFloat(),
                                                    animationSpec = spring(
                                                        dampingRatio = 0.86f,
                                                        stiffness = 280f,
                                                        visibilityThreshold = 0.001f
                                                    )
                                                )
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        isDragging = false
                                        coroutineScope.launch {
                                            animatableSlot.animateTo(
                                                targetValue = targetVirtualSlot.toFloat(),
                                                animationSpec = spring(
                                                    dampingRatio = 0.86f,
                                                    stiffness = 280f,
                                                    visibilityThreshold = 0.001f
                                                )
                                            )
                                        }
                                    }
                                )
                            }
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                val currentPos = animatableSlot.value
                val focusedSlot = currentPos.roundToInt()
                val slotRange = if (count == 1) {
                    0..0
                } else {
                    val startSlot = floor(currentPos).toInt() - 1
                    val endSlot = ceil(currentPos).toInt() + 1
                    startSlot..endSlot
                }

                for (slot in slotRange) {
                    key(slot) {
                        val itemIndex = ((slot % count) + count) % count
                        val media = items[itemIndex]
                        val d = slot.toFloat() - currentPos
                        val absD = abs(d)
                        val isFocused = slot == focusedSlot

                        val cardScale = (1f - 0.22f * absD.coerceAtMost(1.5f)).coerceAtLeast(0.65f)
                        val cardAlpha = if (absD <= 1f) {
                            1f - 0.38f * absD
                        } else {
                            (0.62f * (1f - (absD - 1f))).coerceIn(0f, 0.62f)
                        }
                        val cardBlur = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && absD > 0.35f) {
                            val blurDp = ((absD - 0.35f).coerceIn(0f, 0.65f) / 0.65f) * 2.5f
                            Modifier.blur(blurDp.dp)
                        } else {
                            Modifier
                        }

                        if (cardAlpha > 0.01f) {
                            WelcomeShowcasePosterCard(
                                media = media,
                                isFocused = isFocused,
                                onClick = {
                                    when {
                                        slot < focusedSlot -> stepBy(-1)
                                        else -> stepBy(1)
                                    }
                                },
                                modifier = Modifier
                                    .width(centerCardWidth)
                                    .aspectRatio(2f / 3f)
                                    .zIndex(10f - absD)
                                    .graphicsLayer {
                                        translationX = d * spreadPx - d.coerceIn(-1f, 1f) * driftOffset
                                        translationY = absD.coerceAtMost(1.5f) * 6.dp.toPx()
                                        rotationZ = (d * 8f).coerceIn(-12f, 12f)
                                        scaleX = cardScale
                                        scaleY = cardScale
                                    }
                                    .then(cardBlur)
                                    .alpha(cardAlpha)
                                    .then(if (isFocused) Modifier.testTag("welcome_center_poster") else Modifier)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeShowcasePosterCard(
    media: MediaEntity,
    isFocused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isMovie = media.getMediaTypeEnum() == MediaType.MOVIE
    val colors = WatchPilotColors.current
    Surface(
        shape = WpShapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = when {
            isFocused && colors.isDark -> BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
            isFocused -> BorderStroke(1.5.dp, Color.Black.copy(alpha = 0.14f))
            !colors.isDark -> BorderStroke(1.dp, Color.Black.copy(alpha = 0.08f))
            else -> null
        },
        shadowElevation = if (isFocused) 20.dp else 4.dp,
        modifier = modifier
            .clip(WpShapes.large)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isMovie) Icons.Default.Movie else Icons.Default.Tv,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                modifier = Modifier.size(34.dp)
            )
            val posterSource = media.posterUrl.ifBlank { media.backdropUrl }
            if (posterSource.isNotBlank()) {
                AsyncImage(
                    model = posterSource,
                    contentDescription = media.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (isFocused) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.35f)
                                )
                            )
                        )
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WelcomeHeadlineAndPills(
    isTablet: Boolean
) {
    val colors = WatchPilotColors.current
    Text(
        text = stringResource(R.string.ui_welcome_to_watchpilot),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(4.dp))

    Text(
        text = stringResource(R.string.ui_your_cinema_guide_personalized_and_synced),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(12.dp))

    val featuresModifier = Modifier.testTag("welcome_features_row")
    FlowRow(
        modifier = featuresModifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        WelcomeFeaturePill(
            icon = Icons.Filled.AutoAwesome,
            label = "Top Picks",
            accent = colors.goldAccent,
            containerColor = colors.goldChipContainer,
            borderColor = colors.goldChipBorder
        )
        WelcomeFeaturePill(
            icon = Icons.Filled.LiveTv,
            label = "Where to watch",
            accent = colors.cyanAccent,
            containerColor = colors.cyanChipContainer,
            borderColor = colors.cyanChipBorder
        )
        WelcomeFeaturePill(
            icon = Icons.Filled.CloudSync,
            label = "Cloud Sync",
            accent = colors.greenAccent,
            containerColor = colors.greenChipContainer,
            borderColor = colors.greenChipBorder
        )
    }
}

@Composable
private fun WelcomeAuthActionsSection(
    currentUser: FirebaseUser?,
    isLoading: Boolean,
    errorMessage: String?,
    onGoogleSignIn: () -> Unit,
    onContinueSignedIn: () -> Unit,
    onStart: () -> Unit
) {
    val colors = WatchPilotColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!errorMessage.isNullOrBlank()) {
            Surface(
                shape = WpShapes.medium,
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = if (colors.isDark) 0.35f else 0.85f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        if (currentUser != null) {
            Surface(
                shape = WpShapes.medium,
                color = colors.greenChipContainer,
                border = BorderStroke(1.dp, colors.greenChipBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Signed in",
                        tint = colors.greenAccent
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.ui_cloud_sync_active),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.greenAccent
                        )
                        Text(
                            text = currentUser.email ?: currentUser.displayName ?: "Signed in",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Button(
                onClick = onContinueSignedIn,
                shape = WpShapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.goldSolidBg,
                    contentColor = colors.onGoldSolid
                ),
                modifier = Modifier.heightIn(min = 48.dp)
                    .fillMaxWidth()
                    .testTag("onboarding_btn_continue_signed_in")
            ) {
                Text(
                    text = stringResource(R.string.ui_continue),
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null
                )
            }
        } else {
            // Signing in is preferred; using the app without an account stays one tap away.
            Button(
                onClick = onGoogleSignIn,
                enabled = !isLoading,
                shape = WpShapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.goldSolidBg,
                    contentColor = colors.onGoldSolid
                ),
                modifier = Modifier.heightIn(min = 48.dp)
                    .fillMaxWidth()
                    .testTag("onboarding_btn_google_signin")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = LocalContentColor.current
                    )
                } else {
                    com.example.ui.components.GoogleSignInIcon(
                        modifier = Modifier.testTag("icon_google_onboarding_signin")
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(if (isLoading) R.string.ui_signing_in else R.string.ui_continue_with_google),
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onStart,
                enabled = !isLoading,
                shape = WpShapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    disabledContainerColor = Color.Transparent
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.heightIn(min = 48.dp)
                    .fillMaxWidth()
                    .testTag("onboarding_btn_start")
            ) {
                // Home's "What to watch tonight?" icon: this button leads to the same page.
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = WatchPilotColors.current.cyanAccent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.welcome_start),
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = stringResource(R.string.welcome_no_account),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun WelcomeFeaturePill(
    icon: ImageVector,
    label: String,
    accent: Color,
    containerColor: Color = accent.copy(alpha = 0.14f),
    borderColor: Color = accent.copy(alpha = 0.35f)
) {
    Surface(
        shape = WpShapes.large,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun OnboardingBenefitRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = WpShapes.small,
            color = accent.copy(alpha = 0.16f),
            modifier = Modifier.size(36.dp)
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
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** "Tap a few stars you love": the same page as the titles one below, with faces. */
@Composable
internal fun OnboardingFavoritePeopleStep(
    query: String,
    onQueryChange: (String) -> Unit,
    people: List<TmdbSearchResultItem.Person>,
    favoritePeople: List<FavoritePersonEntity>,
    isLoading: Boolean,
    onTogglePerson: (TmdbSearchResultItem.Person) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit
) {
    val colors = WatchPilotColors.current
    // Stars chosen earlier, or found by search, come first so they can be cleared again. A star
    // stays in place after a second tap, so a slip is easy to undo.
    var chosenElsewhere by remember { mutableStateOf(emptyList<TmdbSearchResultItem.Person>()) }
    LaunchedEffect(favoritePeople, people, query) {
        if (query.isBlank() && people.isNotEmpty()) {
            val missing = favoritePeople.filter { fav -> (people + chosenElsewhere).none { it.isSameAs(fav) } }
            if (missing.isNotEmpty()) {
                chosenElsewhere = missing.map { fav ->
                    TmdbSearchResultItem.Person(
                        id = fav.personId,
                        name = fav.name,
                        profileUrl = fav.profileUrl.ifBlank { null },
                        department = fav.department.ifBlank { "Acting" },
                        knownFor = emptyList(),
                        popularity = 0.0
                    )
                } + chosenElsewhere
            }
        }
    }
    val shown = if (query.isBlank()) {
        chosenElsewhere.filter { chosen -> people.none { it.id == chosen.id && it.name == chosen.name } } + people
    } else people

    Column(modifier = Modifier.fillMaxSize()) {
        TapAFewHeader(
            title = stringResource(R.string.stars_tap_loved),
            searchLabel = stringResource(R.string.ui_search_people),
            query = query,
            onQueryChange = onQueryChange,
            searchTag = "onboarding_people_search"
        )
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (isLoading && shown.isEmpty()) {
                CircularProgressIndicator(color = colors.goldAccent, modifier = Modifier.align(Alignment.Center))
            } else if (shown.isEmpty()) {
                Text(
                    text = stringResource(R.string.ui_no_people_found),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
            } else {
                LazyVerticalGrid(
                    columns = tapAFewColumns(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize().testTag("onboarding_people_grid")
                ) {
                    items(items = shown, key = { "${it.id}_${it.name}" }) { person ->
                        com.example.ui.components.StarPosterTile(
                            name = person.name,
                            photoUrl = person.profileUrl,
                            selected = favoritePeople.any { person.isSameAs(it) },
                            onToggle = { onTogglePerson(person) },
                            modifier = Modifier.fillMaxWidth().testTag("onboarding_person_${person.id}")
                        )
                    }
                }
            }
        }

        OnboardingBottomActionBar(
            backTag = "onboarding_btn_back_people",
            nextTag = "onboarding_btn_next_people",
            nextLabel = stringResource(if (favoritePeople.isEmpty()) R.string.onboarding_skip else R.string.stars_next),
            onBack = onBack,
            onNext = onNext,
            isSkip = favoritePeople.isEmpty()
        )
    }
}

private fun TmdbSearchResultItem.Person.isSameAs(fav: FavoritePersonEntity): Boolean =
    (id > 0L && fav.personId == id) || fav.name.equals(name, ignoreCase = true)

@Composable
private fun tapAFewColumns(): GridCells =
    if (LocalAdaptiveLayoutInfo.current.isTabletOrWide) GridCells.Adaptive(minSize = 132.dp) else GridCells.Fixed(3)

/** The top of the "Tap a few…" pages: the title with a search button, or the search field in its place. */
@Composable
private fun TapAFewHeader(
    title: String,
    searchLabel: String,
    query: String,
    onQueryChange: (String) -> Unit,
    searchTag: String
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val colors = WatchPilotColors.current
    var searching by rememberSaveable { mutableStateOf(query.isNotEmpty()) }
    val searchFocus = remember { FocusRequester() }
    fun closeSearch() {
        searching = false
        onQueryChange("")
        keyboardController?.hide()
    }
    if (searching) {
        BackHandler { closeSearch() }
        LaunchedEffect(Unit) { searchFocus.requestFocus() }
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium,
            placeholder = {
                Text(searchLabel, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                IconButton(onClick = { closeSearch() }) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.titles_close_search))
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
            shape = WpShapes.medium,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.goldAccent),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .focusRequester(searchFocus)
                .testTag(searchTag)
        )
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { searching = true }, modifier = Modifier.testTag("${searchTag}_open")) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = searchLabel,
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}

/** "Tap a few you've enjoyed": posters only. One tap ticks a title, another clears it. */
@Composable
internal fun OnboardingWatchedTitlesStep(
    query: String,
    onQueryChange: (String) -> Unit,
    titles: List<MediaEntity>,
    enjoyedIds: Set<String>,
    isLoading: Boolean,
    onToggle: (MediaEntity) -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit
) {
    val colors = WatchPilotColors.current

    Column(modifier = Modifier.fillMaxSize()) {
        TapAFewHeader(
            title = stringResource(R.string.titles_tap_enjoyed),
            searchLabel = stringResource(R.string.ui_search_titles),
            query = query,
            onQueryChange = onQueryChange,
            searchTag = "onboarding_titles_search"
        )
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (isLoading && titles.isEmpty()) {
                CircularProgressIndicator(color = colors.goldAccent, modifier = Modifier.align(Alignment.Center))
            } else if (titles.isEmpty()) {
                Text(
                    text = stringResource(R.string.ui_no_titles_found),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
            } else {
                LazyVerticalGrid(
                    columns = tapAFewColumns(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize().testTag("onboarding_titles_grid")
                ) {
                    items(items = titles, key = { it.id }) { media ->
                        com.example.ui.components.SeenPosterTile(
                            media = media,
                            selected = media.id in enjoyedIds,
                            onToggle = { onToggle(media) },
                            modifier = Modifier.fillMaxWidth().testTag("onboarding_title_${media.id}")
                        )
                    }
                }
            }
        }

        OnboardingBottomActionBar(
            backTag = "onboarding_btn_back_titles",
            nextTag = "onboarding_btn_finish",
            nextLabel = stringResource(if (enjoyedIds.isEmpty()) R.string.onboarding_skip else R.string.titles_done),
            onBack = onBack,
            onNext = onFinish,
            isSkip = enjoyedIds.isEmpty()
        )
    }
}

@Composable
private fun OnboardingBottomActionBar(
    backTag: String,
    nextTag: String,
    nextLabel: String,
    onBack: () -> Unit,
    onNext: () -> Unit,
    /** Nothing chosen yet: the button only skips, so it isn't gold. */
    isSkip: Boolean = false,
    /** False greys the button out until something is chosen. */
    nextEnabled: Boolean = true
) {
    val colors = WatchPilotColors.current
    Surface(
        color = if (colors.isDark) Color(0xCC0A1119) else MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(
                color = if (colors.isDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag(backTag)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Button(
                    onClick = onNext,
                    enabled = nextEnabled,
                    shape = WpShapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSkip) Color.Transparent else colors.goldSolidBg,
                        contentColor = if (isSkip) MaterialTheme.colorScheme.onSurface else colors.onGoldSolid
                    ),
                    border = if (isSkip) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                    modifier = Modifier.heightIn(min = 48.dp)
                        .testTag(nextTag)
                ) {
                    Text(
                        text = nextLabel,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/** The only page of first setup: which streaming apps the person has, and the languages, filled in already. Tonight is next. */
@Composable
internal fun OnboardingStreamingAppsStep(
    regionCode: String,
    selected: Set<String>,
    logos: Map<String, String>,
    onToggle: (String) -> Unit,
    languages: List<String>,
    onLanguagesChange: (List<String>) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
    isLoading: Boolean = false
) {
    Column(modifier = Modifier.fillMaxSize().testTag("onboarding_apps_step")) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.apps_sheet_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(R.string.onboarding_apps_why),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            if (isLoading) CircularProgressIndicator(
                color = WatchPilotColors.current.goldAccent,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 48.dp)
            ) else com.example.ui.components.StreamingAppPicker(
                regionCode = regionCode,
                selected = selected,
                logos = logos,
                onToggle = onToggle,
                tagPrefix = "onboarding_app_",
                // Kept as first shown: the full list may arrive while someone is choosing.
                // The services known everywhere first, so none of them hides behind "More apps".
                services = remember(regionCode) {
                    val big = OttMoneySaverCalculator.supportedServices.mapTo(HashSet()) { it.canonicalName }
                    OttMoneySaverCalculator.servicesForRegion(regionCode).sortedBy { it.canonicalName !in big }
                },
                showFirst = OttMoneySaverCalculator.MAIN_APPS
            )
            if (!isLoading) com.example.ui.components.LanguageQuickRow(
                selected = languages,
                regionCode = regionCode,
                onSelectionChange = onLanguagesChange,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        // An answer rather than a skip, and always in view: nobody gets stuck for lack of a listed app.
        if (selected.isEmpty()) TextButton(
            onClick = onNext,
            modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp).testTag("onboarding_apps_none")
        ) {
            Text(stringResource(R.string.onboarding_apps_none), fontWeight = FontWeight.SemiBold)
        }
        OnboardingBottomActionBar(
            backTag = "onboarding_apps_back",
            nextTag = "onboarding_apps_next",
            nextLabel = stringResource(R.string.onboarding_see_picks),
            onBack = onBack,
            onNext = onNext,
            nextEnabled = selected.isNotEmpty()
        )
    }
}
