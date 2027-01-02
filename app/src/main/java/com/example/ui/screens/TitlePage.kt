package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.MediaEntity
import com.example.data.model.MediaType
import com.example.ui.util.LocalAdaptiveLayoutInfo
import com.example.ui.viewmodel.MediaViewModel
import com.example.util.AnalyticsTracker
import com.example.util.AppStoreActions
import com.example.util.EpisodeAlerts
import com.example.util.WatchProviderLauncher

/** The title page on a phone, tablet or TV: opens streaming apps, YouTube and mail, and asks before sending alerts. */
@Composable
fun TitlePage(
    media: MediaEntity,
    viewModel: MediaViewModel,
    availableCollections: List<String>,
    effectiveRegionCode: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val alertShows by viewModel.episodeAlertShows.collectAsStateWithLifecycle()
    val alertOn = media.id in alertShows
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.toggleEpisodeAlert(media.id)
        else Toast.makeText(context, R.string.alert_permission_needed, Toast.LENGTH_LONG).show()
    }
    val hasAlerts = media.getMediaTypeEnum() != MediaType.MOVIE && EpisodeAlerts.supports(media.id) &&
        !LocalAdaptiveLayoutInfo.current.isTelevision
    val toggleAlert = {
        if (!alertOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.toggleEpisodeAlert(media.id)
        }
    }
    MediaDetailScreen(
        media = media,
        viewModel = viewModel,
        actions = remember(context) { AndroidTitlePageActions(context) },
        availableCollections = availableCollections,
        effectiveRegionCode = effectiveRegionCode,
        onBack = onBack,
        onToggleEpisodeAlert = toggleAlert.takeIf { hasAlerts },
        episodeAlertOn = alertOn
    )
}

private class AndroidTitlePageActions(private val context: Context) : TitlePageActions {
    override fun open(link: StreamingLink) = WatchProviderLauncher.launchProvider(
        context = context,
        providerName = link.providerName,
        mediaId = link.mediaId,
        title = link.title,
        releaseYear = link.releaseYear,
        webLink = link.webLink,
        regionCode = link.regionCode,
        seasonNumber = link.seasonNumber,
        episodeNumber = link.episodeNumber
    )

    override fun playTrailer(media: MediaEntity, videoKey: String) {
        AnalyticsTracker.logTrailerPlayed(media.id, media.getMediaTypeEnum(), "title_page")
        playYouTubeVideo(context, videoKey)
    }

    override fun reportProblem(problem: String, media: MediaEntity, regionCode: String, shownProviders: String) {
        AppStoreActions.reportTitleProblem(
            context = context,
            problem = problem,
            title = media.title,
            releaseYear = media.releaseYear,
            mediaId = media.id,
            regionCode = regionCode,
            shownProviders = shownProviders
        )
    }
}
