package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.catalog.WpCatalog
import com.example.data.catalog.WpCatalogConfig
import com.example.data.catalog.WpCatalogInterceptor
import com.example.data.catalog.WpCatalogStats
import com.example.data.catalog.WpCatalogSwitches
import com.example.data.catalog.WpConfigSource
import com.example.data.catalog.WpSurface
import com.example.data.local.AppDatabase
import com.example.ui.theme.WpShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val CATALOG_LANGUAGES = listOf("ta", "hi", "te", "ml", "kn", "bn", "mr", "pa", "gu")

/**
 * Test panel for the WatchPilot catalog POC (debug builds only): switch languages and surfaces on
 * this phone, and see how many titles came from the WatchPilot catalog vs TMDB, and what's missing.
 */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun WpCatalogTestPanel(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val active by WpCatalogSwitches.config.collectAsState()
    val stats by WpCatalogStats.stats.collectAsState()
    var mode by remember { mutableStateOf(if (WpCatalogSwitches.source == WpConfigSource.PHONE_OVERRIDE) if (active.active) 2 else 0 else 1) }
    var draft by remember { mutableStateOf(if (active.active) active else WpCatalogConfig(languages = setOf("ta"))) }
    var showCatalog by remember { mutableStateOf(false) }

    Card(
        shape = WpShapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).testTag("card_wp_catalog_test"),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("WatchPilot catalog (test)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                "Now: " + if (!active.active) "off" else "on for ${active.languages.joinToString { WpCatalogInterceptor.LANGUAGE_NAMES[it] ?: it }}" +
                    (if (active.fallbackToTmdb) ", falls back to TMDB" else ", no fallback") +
                    " (from ${if (WpCatalogSwitches.source == WpConfigSource.PHONE_OVERRIDE) "this phone" else "Remote Config"})",
                style = MaterialTheme.typography.bodySmall,
            )

            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("Off", "Remote Config", "On here").forEachIndexed { i, label ->
                    SegmentedButton(selected = mode == i, onClick = { mode = i }, shape = SegmentedButtonDefaults.itemShape(i, 3)) {
                        Text(label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            if (mode == 1) {
                Text(
                    "Remote Config parameter \"${WpCatalogSwitches.REMOTE_CONFIG_KEY}\": " +
                        WpCatalogSwitches.remoteValue.ifBlank { "not set (off)" },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (mode == 2) {
                Text("Languages served by the WatchPilot catalog", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CATALOG_LANGUAGES.forEach { l ->
                        FilterChip(
                            selected = l in draft.languages,
                            onClick = { draft = draft.copy(languages = if (l in draft.languages) draft.languages - l else draft.languages + l) },
                            label = { Text(WpCatalogInterceptor.LANGUAGE_NAMES[l] ?: l) },
                        )
                    }
                }
                WpSurface.entries.forEach { s ->
                    SwitchRow(s.label, draft.surfaces[s] == true) { on -> draft = draft.copy(surfaces = draft.surfaces + (s to on)) }
                }
                SwitchRow("Fall back to TMDB when the catalog has nothing", draft.fallbackToTmdb) { draft = draft.copy(fallbackToTmdb = it) }
            }
            Button(
                onClick = {
                    val override = when (mode) { 0 -> WpCatalogConfig.OFF; 2 -> draft; else -> null }
                    scope.launch { applyAndRestart(context, override) }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Apply and restart app") }

            HorizontalDivider()
            val total = stats.total
            val shown = total.wpItems + total.tmdbItems + total.fallbackItems
            fun pct(n: Int) = if (shown == 0) "–" else "${(100.0 * n / shown).toInt()}%"
            Text("Titles shown since start", style = MaterialTheme.typography.labelMedium)
            Text(
                "WatchPilot catalog ${total.wpItems} (${pct(total.wpItems)}) · TMDB ${total.tmdbItems + total.fallbackItems} (${pct(total.tmdbItems + total.fallbackItems)})" +
                    "\nMissing from the catalog (left out): ${total.missingItems}" +
                    (if (total.fallbackItems > 0) "\nOf TMDB, fallback for switched languages: ${total.fallbackItems}" else "") +
                    "\nRequests answered without TMDB: ${total.wpRequests} · sent to TMDB: ${total.tmdbRequests}",
                style = MaterialTheme.typography.bodySmall,
            )
            stats.bySurface.toSortedMap(compareBy { it.ordinal }).forEach { (s, c) ->
                Text("${s.label}: catalog ${c.wpItems}, TMDB ${c.tmdbItems + c.fallbackItems}, missing ${c.missingItems}", style = MaterialTheme.typography.bodySmall)
            }
            if (stats.recentMisses.isNotEmpty()) {
                Text("Recent gaps (newest first)", style = MaterialTheme.typography.labelMedium)
                stats.recentMisses.take(15).forEach { Text("• ${it.what}", style = MaterialTheme.typography.bodySmall) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { WpCatalogStats.reset() }) { Text("Reset counts") }
                OutlinedButton(onClick = { showCatalog = !showCatalog }) { Text(if (showCatalog) "Hide catalog info" else "Catalog info") }
            }
            if (showCatalog) {
                val data = remember { WpCatalog.data() }
                Text(
                    if (data == null) "Catalog file not loaded." else
                        "Built ${data.generatedAt.take(10)} from Wikidata (CC0) and our platform checks.\n" +
                            data.countByLanguage().entries.sortedByDescending { it.value }
                                .joinToString(" · ") { "${WpCatalogInterceptor.LANGUAGE_NAMES[it.key] ?: it.key} ${it.value}" } +
                            "\nNo images, ratings, trailers or reviews. Overviews are generated from the facts.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Saves the switches, clears cached home rows and search results, and restarts the app. */
private suspend fun applyAndRestart(context: Context, override: WpCatalogConfig?) {
    WpCatalogSwitches.setOverride(context, override)
    withContext(Dispatchers.IO) {
        runCatching {
            val db = AppDatabase.getDatabase(context)
            db.mediaDao().deleteAllUntouched()
                    db.mediaDao().clearAllFeedTags()
            db.cachedSearchDao().clearAll()
        }
    }
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    if (intent != null) context.startActivity(intent)
    Runtime.getRuntime().exit(0)
}
