package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.catalog.WpCatalog
import com.example.data.catalog.WpCatalogSwitches
import com.example.data.catalog.WpSurface
import com.example.data.local.MediaEntity

/**
 * Debug builds only: says where this title page's data came from, so a tester can check it
 * against the source. Catalog titles link to their Wikidata page and to the platform page
 * our check read.
 */
@Composable
fun WpCatalogSourceLine(media: MediaEntity) {
    val context = LocalContext.current
    val config by WpCatalogSwitches.config.collectAsState()
    val isMovie = media.id.startsWith("tmdb_m_")
    val tmdbId = media.id.substringAfterLast('_').toLongOrNull()
    val title = tmdbId?.let { WpCatalog.data()?.find(isMovie, it) }
    val routed = config.routes(WpSurface.DETAILS, title?.language ?: media.originalLanguage)

    fun open(url: String) = runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    val small = MaterialTheme.typography.bodySmall
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val link = MaterialTheme.colorScheme.primary

    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        when {
            title != null && routed -> {
                val q = title.wikidataId
                if (q != null) {
                    Text(
                        "Source (test): WatchPilot catalog · Wikidata $q",
                        style = small, color = link, textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable { open("https://www.wikidata.org/wiki/$q") }
                    )
                } else {
                    Text("Source (test): WatchPilot catalog · our WhatsApp checks only", style = small, color = muted)
                }
                title.availability.firstOrNull { it.evidenceUrl.isNotBlank() }?.let { a ->
                    Text(
                        "Where to watch (test): our check of ${WpCatalog.data()?.providerName(a.providerKey) ?: a.providerKey}",
                        style = small, color = link, textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable { open(a.evidenceUrl) }
                    )
                }
            }
            routed -> Text("Source (test): not in the WatchPilot catalog (shown from TMDB or cache)", style = small, color = muted)
            else -> Text(
                if (config.active) "Source (test): TMDB · catalog not on for this language" else "Source (test): TMDB · catalog off",
                style = small, color = muted
            )
        }
    }
}
