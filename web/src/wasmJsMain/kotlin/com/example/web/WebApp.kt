package com.example.web

import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.MediaEntity
import com.example.data.model.RegionalDefaults
import com.example.ui.components.LocalizationPreferencesDialog
import com.example.ui.components.StreamingAppsSheet
import com.example.ui.components.SubScreenHeader
import com.example.ui.components.TonightPickerScreen
import com.example.ui.components.wpButtonColors
import com.example.ui.screens.MediaDetailScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.StreamingLink
import com.example.ui.screens.TitlePageActions
import com.example.ui.theme.WatchPilotColors
import com.example.ui.theme.WatchPilotTheme
import com.example.ui.util.AdaptiveLayoutProvider
import com.example.ui.util.AdaptiveMediumMax
import com.example.ui.util.LocalAdaptiveLayoutInfo
import com.example.ui.util.LocalHasLibrary
import com.example.ui.util.contentWidth
import com.example.util.LanguageSelection
import com.example.util.SocialLinks
import com.example.res.Res as AppRes
import com.example.res.support_email
import com.example.res.tmdb_attribution
import com.example.web.res.Res
import com.example.web.res.ic_tmdb_logo
import kotlinx.browser.window
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val ANDROID_APP = "https://play.google.com/store/apps/details?id=com.dpjha.moviebuddy"
private const val PRIVACY = "https://dpjha84.github.io/pixelpocket/watchpilot/privacy.html"
private const val TMDB = "https://www.themoviedb.org"

private class Tab(val page: Page, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Page.Tonight, "Tonight", Icons.Filled.Star),
    Tab(Page.Search, "Search", Icons.Filled.Search),
    Tab(Page.About, "About", Icons.Filled.Info)
)

@Composable
fun WebApp(model: WebModel) {
    WatchPilotTheme(darkTheme = isSystemInDarkTheme()) {
        CompositionLocalProvider(LocalHasLibrary provides false) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                AdaptiveLayoutProvider { Frame(model) }
            }
        }
    }
}

/** The tabs go below on a narrow window and to the side on a wide one, as in the app. */
@Composable
private fun Frame(model: WebModel) {
    val page by model.page.collectAsStateWithLifecycle()
    val wide = LocalAdaptiveLayoutInfo.current.isTabletOrWide
    val choosingApps by model.choosingApps.collectAsStateWithLifecycle()

    if (wide) {
        Row(Modifier.fillMaxSize()) {
            NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tabs.forEach { tab ->
                        NavigationRailItem(
                            selected = page == tab.page, onClick = { model.go(tab.page) },
                            icon = { Icon(tab.icon, contentDescription = null) }, label = { Text(tab.label) },
                            colors = NavigationRailItemDefaults.colors(
                                indicatorColor = WatchPilotColors.current.goldChipContainer,
                                selectedIconColor = WatchPilotColors.current.goldAccent, selectedTextColor = WatchPilotColors.current.goldAccent,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
            // Measured again, so the pages suit the room they have and not the whole window.
            Box(Modifier.weight(1f)) { AdaptiveLayoutProvider { PageContent(model, page) } }
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { PageContent(model, page) }
            if (page !is Page.Title) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = page == tab.page, onClick = { model.go(tab.page) },
                        icon = { Icon(tab.icon, contentDescription = null) }, label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = WatchPilotColors.current.goldChipContainer,
                            selectedIconColor = WatchPilotColors.current.goldAccent, selectedTextColor = WatchPilotColors.current.goldAccent,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    }

    if (choosingApps) {
        val own by model.monetizationState.collectAsStateWithLifecycle()
        val logos by model.appLogos.collectAsStateWithLifecycle()
        val region by model.effectiveRegionCode.collectAsStateWithLifecycle()
        StreamingAppsSheet(
            regionCode = region, selected = own.subscribedProviders, logos = logos,
            onToggle = model::toggleApp, onDone = model::closeApps, onDismiss = model::closeApps
        )
    }
}

@Composable
private fun PageContent(model: WebModel, page: Page) {
    when (page) {
        Page.Tonight -> TonightPage(model)
        Page.Search -> SearchScreen(viewModel = model, onMediaClick = { })
        Page.About -> AboutPage(model)
        is Page.Title -> TitlePage(model)
    }
}

@Composable
private fun TonightPage(model: WebModel) {
    val ui by model.tonight.collectAsStateWithLifecycle()
    val own by model.monetizationState.collectAsStateWithLifecycle()
    val preferences by model.userPreferences.collectAsStateWithLifecycle()
    val region by model.effectiveRegionCode.collectAsStateWithLifecycle()
    TonightPickerScreen(
        ui = ui,
        watchlistOnly = false,
        hasMyApps = own.subscribedProviders.isNotEmpty(),
        scrollState = rememberScrollState(),
        onOptions = model::setTonightOptions,
        onPage = model::setTonightPage,
        onAddApps = { model.openStreamingApps("tonight") },
        onBack = null,
        onOpen = model::openPick,
        onAddToWatchlist = { },
        logoFor = model::logoFor,
        onWatch = { media, _ -> openTab(whereToWatch(media.id, region)) },
        languageCodes = if (preferences.filterCatalogByLanguage) preferences.languageCode else LanguageSelection.ALL,
        regionCode = region,
        onLanguagesChange = model::setTonightLanguages
    )
}

@Composable
private fun TitlePage(model: WebModel) {
    val title by model.title.collectAsStateWithLifecycle()
    val failed by model.titleFailed.collectAsStateWithLifecycle()
    val region by model.effectiveRegionCode.collectAsStateWithLifecycle()
    val support = stringResource(AppRes.string.support_email)
    val actions = remember(support) { BrowserActions(support) }
    val media = title
    if (media != null) {
        MediaDetailScreen(
            media = media, viewModel = model, actions = actions, availableCollections = emptyList(),
            effectiveRegionCode = region, onBack = model::back
        )
    } else Column(
        Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (failed) {
            Text("This title couldn't be loaded.", style = MaterialTheme.typography.bodyLarge)
            Button(onClick = model::retryTitle, colors = wpButtonColors()) { Text("Try again") }
            TextButton(onClick = { model.go(Page.Tonight) }) { Text("Go to Tonight") }
        } else CircularProgressIndicator()
    }
}

@Composable
private fun AboutPage(model: WebModel) {
    val region by model.effectiveRegionCode.collectAsStateWithLifecycle()
    val preferences by model.userPreferences.collectAsStateWithLifecycle()
    var choosing by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SubScreenHeader("About WatchPilot", "What to watch tonight, and where", onBack = null, Modifier.contentWidth(AdaptiveMediumMax))
        Column(
            Modifier.contentWidth(AdaptiveMediumMax).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Section("Region and languages", "${RegionalDefaults.getRegionLabel(region)} · ${RegionalDefaults.getLanguageLabel(preferences.languageCode)}") {
                Button(onClick = { choosing = true }, colors = wpButtonColors()) { Text("Change") }
            }
            Section("WatchPilot for Android", "The free app also keeps your watchlist, tracks episodes, and lets you choose with friends.") {
                Button(onClick = { openTab(ANDROID_APP) }, colors = wpButtonColors()) { Text("Open Google Play") }
            }
            Section("Follow WatchPilot", "New picks every week, and where to watch them.") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { openTab(SocialLinks.INSTAGRAM) }) { Text("Instagram") }
                    TextButton(onClick = { openTab(SocialLinks.WHATSAPP) }) { Text("WhatsApp channel") }
                }
            }
            Section("Your data", "You don't need an account here. Your region, languages and streaming apps are kept in this browser only.") {
                TextButton(onClick = { openTab(PRIVACY) }) { Text("Privacy policy") }
            }
            Section(
                "Where the information comes from",
                stringResource(AppRes.string.tmdb_attribution)
            ) {
                Image(painterResource(Res.drawable.ic_tmdb_logo), contentDescription = "TMDB", modifier = Modifier.width(154.dp).height(20.dp))
                TextButton(onClick = { openTab(TMDB) }) { Text("themoviedb.org") }
            }
        }
    }
    if (choosing) LocalizationPreferencesDialog(
        currentPreferences = preferences, effectiveRegionCode = region, onDismiss = { choosing = false },
        onSave = { code, auto, languages, only, key ->
            model.saveLocalization(code, auto, languages, only, key)
            choosing = false
        }
    )
}

@Composable
private fun Section(title: String, text: String, action: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        action()
    }
}

private fun openTab(url: String) { window.open(url, "_blank", "noopener") }

/** TMDB's page of where a title streams in a country, with a link into each app's own page for it. */
private fun whereToWatch(mediaId: String, region: String): String {
    val kind = if (mediaId.startsWith("tmdb_tv_")) "tv" else "movie"
    return "$TMDB/$kind/${mediaId.substringAfterLast('_')}/watch?locale=$region"
}

private class BrowserActions(private val support: String) : TitlePageActions {
    override val opensEpisodes = false

    override fun open(link: StreamingLink) = openTab(
        when {
            link.mediaId.isNotBlank() -> link.webLink ?: whereToWatch(link.mediaId, link.regionCode)
            else -> "https://www.google.com/search?q=" + encode("watch ${link.title} ${link.releaseYear.takeIf { it > 0 } ?: ""} online".trim())
        }
    )

    override fun playTrailer(media: MediaEntity, videoKey: String) = openTab("https://www.youtube.com/watch?v=" + encode(videoKey))

    override fun reportProblem(problem: String, media: MediaEntity, regionCode: String, shownProviders: String) = openTab(
        "mailto:$support?subject=" + encode("WatchPilot web: $problem") +
            "&body=" + encode("${media.title} (${media.releaseYear}), ${media.id}\nRegion: $regionCode\nShown on: $shownProviders\n\nWhat is wrong:\n")
    )
}

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun encode(text: String): String = js("encodeURIComponent(text)")
