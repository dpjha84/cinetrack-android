package com.example.ui.screens

import com.example.ui.theme.WpShapes
import com.example.ui.components.formatRating
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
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
import com.example.ui.components.ProviderTile
import com.example.util.OttMoneySaverCalculator
import com.example.util.OnboardingTitleGoal
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.FavoritePersonEntity
import com.example.data.local.MediaEntity
import com.example.data.local.SampleMediaData
import com.example.data.model.MediaType
import com.example.data.model.RegionOption
import com.example.data.model.RegionalDefaults
import com.example.data.model.TmdbSearchResultItem
import com.example.data.model.WatchStatus
import com.example.ui.components.LocalizationPreferencesDialog
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaGreen
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.LightBackground
import com.example.ui.theme.WatchPilotColors
import com.example.ui.util.LocalAdaptiveLayoutInfo
import com.example.ui.viewmodel.MediaViewModel
import com.example.util.findActivity
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private val ONBOARDING_GENRES = listOf(
    "Sci-Fi",
    "Action",
    "Thriller",
    "Drama",
    "Comedy",
    "Crime",
    "Mystery",
    "Romance",
    "Fantasy",
    "Horror",
    "Animation",
    "Documentary"
)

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
    val syncNotice by viewModel.onboardingSyncNotice.collectAsStateWithLifecycle()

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
    val trackedMedia by viewModel.trackedMedia.collectAsStateWithLifecycle()
    val effectiveRegion by viewModel.effectiveRegionCode.collectAsStateWithLifecycle()
    val userPreferences by viewModel.userPreferences.collectAsStateWithLifecycle()

    var showLocalizationDialog by remember { mutableStateOf(false) }
    val detectedRegionOption = remember(effectiveRegion) {
        RegionalDefaults.regionFor(effectiveRegion)
            ?: RegionalDefaults.detectDeviceRegion()
    }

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

    val hasAnyPersonalizationSignal = remember(selectedGenres, favoritePeople, trackedMedia, allMedia) {
        selectedGenres.isNotEmpty() ||
            favoritePeople.isNotEmpty() ||
            trackedMedia.isNotEmpty() ||
            allMedia.any { it.isFavorite || it.getWatchStatusEnum() != WatchStatus.NONE }
    }

    val isRetune by viewModel.onboardingIsRetune.collectAsStateWithLifecycle()
    val titlesOnly by viewModel.onboardingTitlesOnly.collectAsStateWithLifecycle()
    if (step > 0) {
        BackHandler {
            if (titlesOnly) viewModel.completeOnboarding()
            else viewModel.setOnboardingStep(if (isRetune && step == 3) 1 else step - 1)
        }
    }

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
            if (!titlesOnly) OnboardingProgressBar(
                currentStep = if (isRetune && step == 3) 2 else step,
                totalSteps = if (isRetune) 3 else 4,
                isRetune = isRetune,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = containerMaxWidth)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )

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
                    0 -> OnboardingWelcomeStep(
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
                        onContinueAsGuest = { viewModel.continueAsGuestDuringOnboarding() }
                    )

                    1 -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = containerMaxWidth)
                                .fillMaxSize()
                        ) {
                            OnboardingFavoritePeopleStep(
                                syncNotice = syncNotice,
                                onDismissSyncNotice = { viewModel.dismissOnboardingSyncNotice() },
                                detectedRegion = detectedRegionOption,
                                onRegionClick = { showLocalizationDialog = true },
                                selectedGenres = selectedGenres,
                                onToggleGenre = { genre -> viewModel.toggleOnboardingGenre(genre) },
                                query = personQuery,
                                onQueryChange = { viewModel.updateOnboardingPersonQuery(it) },
                                people = if (personQuery.isNotBlank()) personSearchResults else popularPeople,
                                favoritePeople = favoritePeople,
                                isLoading = isLoadingPeople,
                                onTogglePerson = { person -> viewModel.toggleOnboardingPerson(person) },
                                onRemoveFavoritePerson = { fav -> viewModel.removeFavoritePerson(fav) },
                                onBack = { viewModel.setOnboardingStep(0) },
                                onNext = { viewModel.setOnboardingStep(if (isRetune) 3 else 2) }
                            )
                        }
                    }

                    2 -> Box(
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
                            LaunchedEffect(effectiveRegion) { viewModel.loadProviderLogos() }
                            OnboardingStreamingAppsStep(
                                regionCode = effectiveRegion,
                                selected = appsMonetization.subscribedProviders,
                                logos = appLogos,
                                onToggle = { viewModel.toggleSubscribedProvider(it) },
                                monetization = appsMonetization,
                                onSetPrice = { name, price, months -> viewModel.setSubscriptionPrice(name, price, months) },
                                languageCodes = userPreferences.languageCode,
                                onLanguagesChange = { codes ->
                                    val chosen = com.example.util.LanguageSelection.parse(codes)
                                    viewModel.updatePreferences(
                                        userPreferences.copy(
                                            languageCode = com.example.util.LanguageSelection.join(chosen),
                                            filterCatalogByLanguage = chosen.isNotEmpty()
                                        )
                                    )
                                },
                                onBack = { viewModel.setOnboardingStep(1) },
                                onNext = { viewModel.setOnboardingStep(3) }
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
                                syncNotice = syncNotice,
                                onDismissSyncNotice = { viewModel.dismissOnboardingSyncNotice() },
                                detectedRegion = detectedRegionOption,
                                onRegionClick = { showLocalizationDialog = true },
                                query = titleQuery,
                                onQueryChange = { viewModel.updateOnboardingTitleQuery(it) },
                                titles = if (titleQuery.isNotBlank()) titleSearchResults else rankedPopularTitles,
                                allMedia = allMedia,
                                hasAnyTasteSignal = hasAnyPersonalizationSignal,
                                isLoading = isLoadingTitles,
                                onToggleFavorite = { media -> viewModel.toggleOnboardingTitleFavorite(media) },
                                onToggleStatus = { media, status ->
                                    viewModel.toggleOnboardingTitleStatus(media, status)
                                },
                                onBack = {
                                    if (titlesOnly) viewModel.completeOnboarding()
                                    else viewModel.setOnboardingStep(if (isRetune) 1 else 2)
                                },
                                onFinish = { viewModel.completeOnboarding() }
                            )
                        }
                    }
                }
            }
        }

        if (showLocalizationDialog) {
            LocalizationPreferencesDialog(
                currentPreferences = userPreferences,
                effectiveRegionCode = effectiveRegion,
                activeApiKey = viewModel.getActiveTmdbApiKey(),
                onDismiss = { showLocalizationDialog = false },
                onSave = { regionCode, autoDetect, languageCode, filterOnly, customKey ->
                    viewModel.updatePreferences(
                        userPreferences.copy(
                            regionCode = regionCode,
                            autoDetect = autoDetect,
                            languageCode = languageCode,
                            filterCatalogByLanguage = filterOnly,
                            customTmdbApiKey = customKey
                        )
                    )
                    viewModel.loadOnboardingCatalog()
                    showLocalizationDialog = false
                }
            )
        }
    }
}

@Composable
internal fun OnboardingProgressBar(
    currentStep: Int,
    totalSteps: Int,
    modifier: Modifier = Modifier,
    isRetune: Boolean = false
) {
    val colors = WatchPilotColors.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.ui_step_of, (currentStep + 1).toString(), totalSteps.toString()),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                color = colors.goldAccent
            )
            Text(
                text = when (currentStep) {
                    0 -> "Welcome"
                    1 -> "Genres & Stars"
                    2 -> if (isRetune) "Favorites" else "Your apps"
                    else -> "Favorites"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (index in 0 until totalSteps) {
                val isCompleted = index < currentStep
                val isActive = index == currentStep
                val barColor by animateColorAsState(
                    targetValue = when {
                        isActive -> colors.goldSolidBg
                        isCompleted -> colors.cyanSolidBg
                        else -> if (colors.isDark) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    },
                    animationSpec = tween(260),
                    label = "stepBarColor_$index"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(WpShapes.small)
                        .background(barColor)
                )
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
    onContinueAsGuest: () -> Unit,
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
                            onContinueAsGuest = onContinueAsGuest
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
                                onContinueAsGuest = onContinueAsGuest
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
                                onContinueAsGuest = onContinueAsGuest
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
            label = "Streaming",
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
    onContinueAsGuest: () -> Unit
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
                        color = colors.onGoldSolid
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.ui_signing_in),
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    com.example.ui.components.GoogleSignInIcon(
                        modifier = Modifier.testTag("icon_google_onboarding_signin")
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.ui_continue_with_google),
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            OutlinedButton(
                onClick = onContinueAsGuest,
                enabled = !isLoading,
                shape = WpShapes.medium,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (colors.isDark) Color.Transparent else MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = if (colors.isDark) 0.55f else 0.70f)),
                modifier = Modifier.heightIn(min = 48.dp)
                    .fillMaxWidth()
                    .testTag("onboarding_btn_guest")
            ) {
                Text(
                    text = stringResource(R.string.ui_continue_as_guest),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = stringResource(R.string.ui_2_quick_steps_next),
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

@Composable
private fun OnboardingSyncBanner(
    message: String?,
    onDismiss: () -> Unit
) {
    val colors = WatchPilotColors.current
    AnimatedVisibility(visible = !message.isNullOrBlank()) {
        if (!message.isNullOrBlank()) {
            Surface(
                shape = WpShapes.medium,
                color = colors.greenChipContainer,
                border = BorderStroke(1.dp, colors.greenChipBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudSync,
                        contentDescription = null,
                        tint = colors.greenAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss sync notice",
                            tint = colors.greenAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OnboardingFavoritePeopleStep(
    syncNotice: String?,
    onDismissSyncNotice: () -> Unit,
    detectedRegion: RegionOption = RegionalDefaults.detectDeviceRegion(),
    onRegionClick: () -> Unit = {},
    selectedGenres: Set<String>,
    onToggleGenre: (String) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    people: List<TmdbSearchResultItem.Person>,
    favoritePeople: List<FavoritePersonEntity>,
    isLoading: Boolean,
    onTogglePerson: (TmdbSearchResultItem.Person) -> Unit,
    onRemoveFavoritePerson: (FavoritePersonEntity) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit
) {
    val adaptive = LocalAdaptiveLayoutInfo.current
    val colors = WatchPilotColors.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val totalSelected = selectedGenres.size + favoritePeople.size

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OnboardingSyncBanner(message = syncNotice, onDismiss = onDismissSyncNotice)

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
                        text = stringResource(R.string.ui_genres_stars),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.ui_shape_your_top_picks),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OnboardingRegionBadge(
                        region = detectedRegion,
                        onClick = onRegionClick,
                        testTag = "onboarding_region_chip_people"
                    )
                }
            }

            // Favorite Genres / Vibes Quick Strip (FlowRow on tablet, LazyRow on phone)
            if (adaptive.isTabletOrWide) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ONBOARDING_GENRES.forEach { genre ->
                        val isSelected = selectedGenres.contains(genre)
                        FilterChip(
                            selected = isSelected,
                            onClick = { onToggleGenre(genre) },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            label = {
                                Text(
                                    text = genre,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = colors.neutralChipContainer,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedContainerColor = colors.cyanChipContainer,
                                selectedLabelColor = colors.cyanAccent,
                                selectedLeadingIconColor = colors.cyanAccent
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = colors.neutralChipBorder,
                                selectedBorderColor = colors.cyanChipBorder
                            ),
                            modifier = Modifier.testTag("onboarding_genre_$genre")
                        )
                    }
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(ONBOARDING_GENRES, key = { it }) { genre ->
                        val isSelected = selectedGenres.contains(genre)
                        FilterChip(
                            selected = isSelected,
                            onClick = { onToggleGenre(genre) },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            label = {
                                Text(
                                    text = genre,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = colors.neutralChipContainer,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedContainerColor = colors.cyanChipContainer,
                                selectedLabelColor = colors.cyanAccent,
                                selectedLeadingIconColor = colors.cyanAccent
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = colors.neutralChipBorder,
                                selectedBorderColor = colors.cyanChipBorder
                            ),
                            modifier = Modifier.testTag("onboarding_genre_$genre")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium,
                placeholder = {
                    Text(
                        text = stringResource(R.string.ui_search_people),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                shape = WpShapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.goldAccent,
                    unfocusedBorderColor = if (colors.isDark) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = if (colors.isDark) Color(0xAA131A26) else MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = if (colors.isDark) Color(0x99131A26) else MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_people_search")
            )

            if (favoritePeople.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(favoritePeople, key = { it.id }) { fav ->
                        FilterChip(
                            selected = true,
                            onClick = { onRemoveFavoritePerson(fav) },
                            label = {
                                Text(
                                    text = fav.name,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove ${fav.name}",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.goldChipContainer,
                                selectedLabelColor = colors.goldAccent,
                                selectedTrailingIconColor = colors.goldAccent
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = true,
                                selectedBorderColor = colors.goldChipBorder
                            )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (isLoading && people.isEmpty()) {
                CircularProgressIndicator(
                    color = colors.goldAccent,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else if (people.isEmpty()) {
                Text(
                    text = stringResource(R.string.ui_no_people_found),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = if (adaptive.isTabletOrWide) 128.dp else 104.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (adaptive.isTabletOrWide) 12.dp else 12.dp),
                    verticalArrangement = Arrangement.spacedBy(if (adaptive.isTabletOrWide) 12.dp else 12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = people,
                        key = { "${it.id}_${it.name}" }
                    ) { person ->
                        val isSelected = favoritePeople.any { fav ->
                            (person.id > 0L && fav.personId == person.id) ||
                                fav.name.equals(person.name, ignoreCase = true)
                        }
                        OnboardingPersonCard(
                            person = person,
                            isSelected = isSelected,
                            onClick = { onTogglePerson(person) }
                        )
                    }
                }
            }
        }

        OnboardingBottomActionBar(
            backTag = "onboarding_btn_back_people",
            nextTag = "onboarding_btn_next_people",
            nextLabel = if (totalSelected > 0) "Next ($totalSelected)" else "Next",
            onBack = onBack,
            onNext = onNext
        )
    }
}

@Composable
private fun OnboardingPersonCard(
    person: TmdbSearchResultItem.Person,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val colors = WatchPilotColors.current
    val cardScale by animateFloatAsState(
        targetValue = if (isSelected) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "personScale_${person.id}"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .scale(cardScale)
            .clip(WpShapes.medium)
            .background(
                when {
                    isSelected -> colors.goldChipContainer
                    colors.isDark -> Color(0x88131A26)
                    else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                }
            )
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = when {
                    isSelected -> colors.goldAccent
                    colors.isDark -> Color.White.copy(alpha = 0.08f)
                    else -> MaterialTheme.colorScheme.outlineVariant
                },
                shape = WpShapes.medium
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp)
            .testTag("onboarding_person_${person.id}")
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    width = if (isSelected) 2.5.dp else 1.dp,
                    color = if (isSelected) colors.goldAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                ),
                modifier = Modifier.size(72.dp)
            ) {
                if (!person.profileUrl.isNullOrBlank()) {
                    val req = remember(person.profileUrl, context) {
                        ImageRequest.Builder(context)
                            .data(person.profileUrl)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = person.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = person.name,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }

            if (isSelected) {
                com.example.ui.components.SelectedTickBadge(size = 24.dp)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = person.name,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (isSelected) colors.goldAccent else MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )

        Text(
            text = person.department.ifBlank { "Acting" },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun OnboardingWatchedTitlesStep(
    syncNotice: String?,
    onDismissSyncNotice: () -> Unit,
    detectedRegion: RegionOption = RegionalDefaults.detectDeviceRegion(),
    onRegionClick: () -> Unit = {},
    query: String,
    onQueryChange: (String) -> Unit,
    titles: List<MediaEntity>,
    allMedia: List<MediaEntity>,
    hasAnyTasteSignal: Boolean,
    isLoading: Boolean,
    onToggleFavorite: (MediaEntity) -> Unit,
    onToggleStatus: (MediaEntity, WatchStatus) -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit
) {
    val adaptive = LocalAdaptiveLayoutInfo.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var selectedType by remember { mutableStateOf<MediaType?>(null) }

    val statusById = remember(allMedia) {
        allMedia.associate { it.id to it.getWatchStatusEnum() }
    }
    val favoriteIds = remember(allMedia) {
        allMedia.filter { it.isFavorite }.map { it.id }.toHashSet()
    }
    val favoriteCount = remember(allMedia) { allMedia.count { it.isFavorite } }
    val watchedCount = remember(allMedia) {
        allMedia.count { it.getWatchStatusEnum() == WatchStatus.COMPLETED }
    }
    val watchlistCount = remember(allMedia) {
        allMedia.count { it.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH }
    }
    val goalCount = remember(allMedia) { OnboardingTitleGoal.addedCount(allMedia) }

    val displayedTitles = remember(titles, selectedType) {
        if (selectedType == null) titles
        else titles.filter { it.getMediaTypeEnum() == selectedType }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OnboardingSyncBanner(message = syncNotice, onDismiss = onDismissSyncNotice)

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
                        text = stringResource(R.string.ui_titles_you_love),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildList {
                            if (favoriteCount > 0) add("$favoriteCount ♥")
                            if (watchedCount > 0) add("$watchedCount watched")
                            if (watchlistCount > 0) add("$watchlistCount saved")
                        }.joinToString(" • ").ifEmpty { "Heart favorites, mark watched, or save." },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OnboardingRegionBadge(
                    region = detectedRegion,
                    onClick = onRegionClick,
                    testTag = "onboarding_region_chip_titles"
                )
            }

            OnboardingTitleGoalRow(count = goalCount)

            val colors = WatchPilotColors.current
            OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.ui_search_titles),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { onQueryChange("") },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                    shape = WpShapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.goldAccent,
                        unfocusedBorderColor = if (colors.isDark) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = if (colors.isDark) Color(0xAA131A26) else MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = if (colors.isDark) Color(0x99131A26) else MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_titles_search")
                )

                val chipColors = FilterChipDefaults.filterChipColors(
                    containerColor = colors.neutralChipContainer,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedContainerColor = colors.goldSolidBg,
                    selectedLabelColor = colors.onGoldSolid,
                    selectedLeadingIconColor = colors.onGoldSolid
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedType == null,
                        onClick = { selectedType = null },
                        label = { Text(stringResource(R.string.ui_all), maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold) },
                        colors = chipColors,
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedType == null,
                            borderColor = colors.neutralChipBorder,
                            selectedBorderColor = colors.goldChipBorder
                        )
                    )
                    FilterChip(
                        selected = selectedType == MediaType.MOVIE,
                        onClick = {
                            selectedType = if (selectedType == MediaType.MOVIE) null else MediaType.MOVIE
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Movie,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(stringResource(R.string.ui_movies), maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold) },
                        colors = chipColors,
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedType == MediaType.MOVIE,
                            borderColor = colors.neutralChipBorder,
                            selectedBorderColor = colors.goldChipBorder
                        )
                    )
                    FilterChip(
                        selected = selectedType == MediaType.TV_SHOW,
                        onClick = {
                            selectedType = if (selectedType == MediaType.TV_SHOW) null else MediaType.TV_SHOW
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Tv,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(stringResource(R.string.ui_series), maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold) },
                        colors = chipColors,
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedType == MediaType.TV_SHOW,
                            borderColor = colors.neutralChipBorder,
                            selectedBorderColor = colors.goldChipBorder
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (isLoading && displayedTitles.isEmpty()) {
                    CircularProgressIndicator(
                        color = WatchPilotColors.current.goldAccent,
                        modifier = Modifier.align(Alignment.Center)
                    )
            } else if (displayedTitles.isEmpty()) {
                Text(
                    text = stringResource(R.string.ui_no_titles_found),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = if (adaptive.isTabletOrWide) 174.dp else 152.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (adaptive.isTabletOrWide) 12.dp else 12.dp),
                    verticalArrangement = Arrangement.spacedBy(if (adaptive.isTabletOrWide) 12.dp else 12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = displayedTitles,
                        key = { it.id }
                    ) { media ->
                        val status = statusById[media.id] ?: WatchStatus.NONE
                        val isFav = favoriteIds.contains(media.id)
                        OnboardingTitlePickerCard(
                            media = media,
                            currentStatus = status,
                            isFavorite = isFav,
                            onToggleFavorite = { onToggleFavorite(media) },
                            onMarkWatching = { onToggleStatus(media, WatchStatus.WATCHING) },
                            onMarkWatched = { onToggleStatus(media, WatchStatus.COMPLETED) },
                            onMarkWatchlist = { onToggleStatus(media, WatchStatus.PLAN_TO_WATCH) }
                        )
                    }
                }
            }
        }

        OnboardingBottomActionBar(
            backTag = "onboarding_btn_back_titles",
            nextTag = "onboarding_btn_finish",
            nextLabel = if (hasAnyTasteSignal) "Finish" else "Explore",
            onBack = onBack,
            onNext = onFinish
        )
    }
}

@Composable
private fun OnboardingTitleGoalRow(count: Int) {
    val colors = WatchPilotColors.current
    val reached = OnboardingTitleGoal.reached(count)
    val progress by animateFloatAsState(
        targetValue = OnboardingTitleGoal.progress(count),
        animationSpec = tween(durationMillis = 320),
        label = "onboardingTitleGoal"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onboarding_title_goal"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (reached) {
                    stringResource(R.string.onboarding_title_goal_done)
                } else {
                    stringResource(R.string.onboarding_title_goal, OnboardingTitleGoal.TARGET)
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = if (reached) colors.greenAccent else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            androidx.compose.material3.LinearProgressIndicator(
                progress = { progress },
                drawStopIndicator = {},
                color = if (reached) colors.greenAccent else colors.goldAccent,
                trackColor = colors.neutralChipContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
        }
        Text(
            text = "${count.coerceAtMost(OnboardingTitleGoal.TARGET)}/${OnboardingTitleGoal.TARGET}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (reached) colors.greenAccent else colors.goldAccent
        )
    }
}

@Composable
private fun OnboardingTitlePickerCard(
    media: MediaEntity,
    currentStatus: WatchStatus,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onMarkWatching: () -> Unit,
    onMarkWatched: () -> Unit,
    onMarkWatchlist: () -> Unit
) {
    val context = LocalContext.current
    val isWatching = currentStatus == WatchStatus.WATCHING
    val isWatched = currentStatus == WatchStatus.COMPLETED
    val isWatchlist = currentStatus == WatchStatus.PLAN_TO_WATCH
    val isShow = media.getMediaTypeEnum() == MediaType.TV_SHOW
    val heartScale by animateFloatAsState(
        targetValue = if (isFavorite) 1.12f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "heartScale_${media.id}"
    )

    val colors = WatchPilotColors.current
    Card(
        shape = WpShapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (colors.isDark) Color(0x99131A26) else MaterialTheme.colorScheme.surface
        ),
        border = when {
            isFavorite -> BorderStroke(1.5.dp, colors.redAccent)
            isWatching -> BorderStroke(1.5.dp, colors.goldAccent)
            isWatched -> BorderStroke(1.5.dp, colors.greenAccent)
            isWatchlist -> BorderStroke(1.5.dp, colors.cyanAccent)
            else -> BorderStroke(1.dp, if (colors.isDark) Color.White.copy(alpha = 0.09f) else MaterialTheme.colorScheme.outlineVariant)
        },
        elevation = CardDefaults.cardElevation(defaultElevation = if (colors.isDark) 0.dp else 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onboarding_title_card_${media.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(onClick = onToggleFavorite)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Movie,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
                        modifier = Modifier.size(32.dp)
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
                                    Color.Black.copy(alpha = 0.25f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.85f)
                                )
                            )
                        )
                )

                // Top-Start Type + Rating pill
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = WpShapes.small,
                        color = Color.Black.copy(alpha = 0.72f)
                    ) {
                        Text(
                            text = if (media.getMediaTypeEnum() == MediaType.MOVIE) "Movie" else "TV",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (media.getMediaTypeEnum() == MediaType.MOVIE) CinemaGold else CinemaCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (media.communityRating > 0f) {
                        Surface(
                            shape = WpShapes.small,
                            color = Color.Black.copy(alpha = 0.72f)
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

                // Top-End 48dp Favorite Heart Button
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                        .testTag("onboarding_title_fav_${media.id}")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isFavorite) CinemaRed.copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.65f),
                        border = BorderStroke(
                            1.dp,
                            if (isFavorite) Color.White.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.28f)
                        ),
                        modifier = Modifier
                            .size(32.dp)
                            .scale(heartScale)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = if (isFavorite) {
                                    "Remove ${media.title} from favorites"
                                } else {
                                    "Favorite ${media.title}"
                                },
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = media.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(media.releaseYear.takeIf { it > 0 }?.toString(), media.genres.substringBefore(",").trim().takeIf { it.isNotBlank() }).joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Shows can be marked Watching: that is what fills Continue Watching, Today and new-episode alerts.
            if (isShow) {
                Surface(
                    onClick = onMarkWatching,
                    shape = WpShapes.small,
                    color = if (isWatching) colors.goldSolidBg else colors.neutralChipContainer,
                    border = BorderStroke(1.dp, if (isWatching) colors.goldChipBorder else colors.neutralChipBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 8.dp)
                        .heightIn(min = 48.dp)
                        .testTag("onboarding_title_watching_${media.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LiveTv,
                            contentDescription = "Mark ${media.title} as watching",
                            tint = if (isWatching) colors.onGoldSolid else colors.goldAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.onboarding_title_watching_now),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isWatching) colors.onGoldSolid else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Quick Watched & Watchlist 48dp accessible toggles
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onMarkWatched,
                    shape = WpShapes.small,
                    color = if (isWatched) colors.greenSolidBg else colors.neutralChipContainer,
                    border = BorderStroke(1.dp, if (isWatched) colors.greenChipBorder else colors.neutralChipBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("onboarding_title_watched_${media.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = if (isWatched) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                            contentDescription = "Mark ${media.title} as watched",
                            tint = if (isWatched) colors.onGreenSolid else colors.greenAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.ui_watched_2),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isWatched) colors.onGreenSolid else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Surface(
                    onClick = onMarkWatchlist,
                    shape = WpShapes.small,
                    color = if (isWatchlist) colors.cyanSolidBg else colors.neutralChipContainer,
                    border = BorderStroke(1.dp, if (isWatchlist) colors.cyanChipBorder else colors.neutralChipBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("onboarding_title_watchlist_${media.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = if (isWatchlist) Icons.Filled.Bookmark else Icons.Outlined.BookmarkAdd,
                            contentDescription = "Add ${media.title} to watchlist",
                            tint = if (isWatchlist) colors.onCyanSolid else colors.cyanAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.ui_save),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isWatchlist) colors.onCyanSolid else MaterialTheme.colorScheme.onSurface,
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
private fun OnboardingBottomActionBar(
    backTag: String,
    nextTag: String,
    nextLabel: String,
    onBack: () -> Unit,
    onNext: () -> Unit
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
                    shape = WpShapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.goldSolidBg,
                        contentColor = colors.onGoldSolid
                    ),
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

@Composable
private fun OnboardingRegionBadge(
    region: RegionOption,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = WatchPilotColors.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(WpShapes.medium)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Surface(
            shape = WpShapes.medium,
            color = colors.cyanChipContainer,
            border = BorderStroke(1.dp, colors.cyanChipBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = region.flag,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = stringResource(R.string.onboarding_region_popular, region.code),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.cyanAccent,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/** Optional step: which streaming apps the person pays for. Feeds Home rows and Money saver. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OnboardingStreamingAppsStep(
    regionCode: String,
    selected: Set<String>,
    logos: Map<String, String>,
    onToggle: (String) -> Unit,
    monetization: com.example.data.model.MonetizationState,
    onSetPrice: (String, Float?, Int) -> Unit,
    languageCodes: String,
    onLanguagesChange: (String) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit
) {
    val services = OttMoneySaverCalculator.servicesForRegion(regionCode)
    Column(modifier = Modifier.fillMaxSize().testTag("onboarding_apps_step")) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Languages you watch in",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Pick one or more. Home and Trending will match.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            com.example.ui.components.LanguageChoiceChips(
                selected = com.example.util.LanguageSelection.parse(languageCodes),
                regionCode = regionCode,
                onSelectionChange = { onLanguagesChange(com.example.util.LanguageSelection.join(it)) }
            )
            Text(
                text = stringResource(R.string.onboarding_apps_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.onboarding_apps_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            com.example.ui.components.StreamingAppPicker(
                regionCode = regionCode,
                selected = selected,
                logos = logos,
                onToggle = onToggle,
                tagPrefix = "onboarding_app_"
            )
            if (selected.isNotEmpty()) {
                // Same rows and editor as Money saver, so both always agree on what each app costs.
                var editing by remember { mutableStateOf<String?>(null) }
                Text(
                    text = "What do you pay? (optional)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Tap an app to enter your price, monthly or for 3, 6 or 12 months. Stays on this phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                com.example.ui.components.AppPriceList(
                    prices = services.filter { it.canonicalName in selected }
                        .map { com.example.ui.components.appPrice(monetization, regionCode, it.canonicalName) },
                    regionCode = regionCode,
                    logos = logos,
                    onEdit = { editing = it }
                )
                editing?.let { provider ->
                    com.example.ui.components.AppPriceEditorDialog(
                        price = com.example.ui.components.appPrice(monetization, regionCode, provider),
                        regionCode = regionCode,
                        onSave = { amount, months -> onSetPrice(provider, amount, months); editing = null },
                        onUseEstimate = { onSetPrice(provider, null, 1); editing = null },
                        onDismiss = { editing = null }
                    )
                }
            }
        }
        OnboardingBottomActionBar(
            backTag = "onboarding_apps_back",
            nextTag = "onboarding_apps_next",
            nextLabel = if (selected.isEmpty()) stringResource(R.string.onboarding_apps_skip) else stringResource(R.string.onboarding_apps_continue),
            onBack = onBack,
            onNext = onNext
        )
    }
}
