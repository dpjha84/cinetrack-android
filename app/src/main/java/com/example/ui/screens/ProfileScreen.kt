package com.example.ui.screens

import com.example.ui.components.ScreenTitle
import com.example.ui.theme.WpShapes
import com.example.data.model.ViewingStats
import com.example.data.model.PlanType
import com.example.data.model.MonetizationState
import com.example.data.billing.MonetizationManager
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.IconButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.activity.compose.BackHandler
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.data.model.RegionalDefaults
import com.example.ui.components.GoogleSignInIcon
import com.example.ui.components.LocalizationPreferencesDialog
import com.example.ui.theme.WatchPilotColors
import com.example.ui.util.LocalAdaptiveLayoutInfo
import com.example.ui.viewmodel.MediaViewModel
import com.example.util.AppStoreActions
import com.example.util.FeatureFlags
import com.example.util.findActivity
import androidx.compose.ui.unit.Dp

private enum class ProfilePage { MAIN, STATS, SETTINGS }

@Composable
private fun ProfileSubPageHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("btn_profile_back")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ProfileProRow(
    state: MonetizationState,
    onUpgrade: () -> Unit,
    onManage: (String) -> Unit
) {
    val colors = WatchPilotColors.current
    Spacer(modifier = Modifier.height(12.dp))
    if (!state.isPro) {
        Button(
            onClick = onUpgrade,
            colors = ButtonDefaults.buttonColors(containerColor = colors.goldSolidBg, contentColor = colors.onGoldSolid),
            shape = WpShapes.medium,
            modifier = Modifier.heightIn(min = 48.dp)
                .fillMaxWidth()
                .testTag("btn_upgrade_pro_profile")
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.ui_get_pro), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        return
    }
    Text(
        text = stringResource(R.string.ui_active_2, (state.planType.displayLabel).toString()),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = colors.goldAccent
    )
    val sku = when (state.planType) {
        PlanType.PRO_MONTHLY -> MonetizationManager.SKU_PRO_MONTHLY
        PlanType.PRO_ANNUAL -> MonetizationManager.SKU_PRO_ANNUAL
        else -> null
    }
    if (sku != null) {
        TextButton(onClick = { onManage(sku) }, modifier = Modifier.testTag("btn_manage_subscription_profile")) {
            Text(stringResource(R.string.ui_manage_subscription), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ProfileStatsSummary(stats: ViewingStats, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = WpShapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("card_profile_stats")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.ui_your_stats, (stats.cinephileBadge).toString()),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(stringResource(R.string.ui_see_all), style = MaterialTheme.typography.labelMedium, color = WatchPilotColors.current.goldAccent)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.ui_watched_movies_episodes, (stats.formattedDuration).toString(), (stats.completedMoviesCount).toString(), (stats.totalEpisodesLogged).toString()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ProfileSettingsEntry(onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = WpShapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("btn_profile_settings")
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.ui_settings), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    stringResource(R.string.ui_theme_region_backup_privacy_and_account),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
fun ProfileScreen(
    viewModel: MediaViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val profileColors = WatchPilotColors.current
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncingCloud.collectAsStateWithLifecycle()
    val syncMessage by viewModel.syncStatusMessage.collectAsStateWithLifecycle()
    val userPrefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val effectiveRegion by viewModel.effectiveRegionCode.collectAsStateWithLifecycle()
    val analyticsEnabled by viewModel.analyticsEnabled.collectAsStateWithLifecycle()
    val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val monetizationState by viewModel.monetizationState.collectAsStateWithLifecycle()
    val ottSummary by viewModel.ottMoneySaverSummary.collectAsStateWithLifecycle()
    val watchAlerts by viewModel.watchAlerts.collectAsStateWithLifecycle()
    val isImportingCsv by viewModel.isImportingCsv.collectAsStateWithLifecycle()
    val csvImportMessage by viewModel.csvImportMessage.collectAsStateWithLifecycle()

    var showRegionDialog by remember { mutableStateOf(false) }
    var showDeleteAccountConfirm by remember { mutableStateOf(false) }
    var page by rememberSaveable { mutableStateOf(ProfilePage.MAIN) }
    if (page != ProfilePage.MAIN) {
        BackHandler { page = ProfilePage.MAIN }
    }
    // Each page keeps its own scroll position.
    val listStates = ProfilePage.entries.associateWith { rememberLazyListState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.setProAlertsEnabled(true)
        if (!granted) {
            Toast.makeText(
                context,
                "In-app alerts enabled. Allow notifications in Settings for lock-screen push alerts.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val csvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importLibraryFromUri(context, uri)
        }
    }

    val adaptive = LocalAdaptiveLayoutInfo.current
    val sectionWidthMod = if (adaptive.isTabletOrWide) {
        Modifier.widthIn(max = 860.dp)
    } else {
        Modifier
    }

    LazyColumn(
        state = listStates.getValue(page),
        modifier = modifier
            .fillMaxSize()
            .testTag("profile_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        if (page == ProfilePage.MAIN) {
            // Top Header
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    MaterialTheme.colorScheme.background
                                )
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(sectionWidthMod)
                            .align(Alignment.Center)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                ScreenTitle(text = "Profile")
                            }

                            Surface(
                                shape = CircleShape,
                                color = if (currentUser != null) profileColors.greenChipContainer else profileColors.goldChipContainer,
                                border = BorderStroke(1.dp, if (currentUser != null) profileColors.greenChipBorder else profileColors.goldChipBorder),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = if (currentUser != null) Icons.Default.CloudDone else Icons.Default.Person,
                                    contentDescription = null,
                                    tint = if (currentUser != null) profileColors.greenAccent else profileColors.goldAccent,
                                    modifier = Modifier
                                        .padding(12.dp)
                                        .fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }

            // Account Status Card
            item {
                Card(
                    shape = WpShapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(sectionWidthMod)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("card_account_status")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        if (currentUser != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = profileColors.goldSolidBg,
                                    modifier = Modifier.size(54.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = currentUser?.displayName?.firstOrNull()?.uppercase()
                                                ?: currentUser?.email?.firstOrNull()?.uppercase()
                                                ?: "U",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = profileColors.onGoldSolid
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = currentUser?.displayName ?: "WatchPilot Member",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = currentUser?.email ?: "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = profileColors.greenAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.ui_cloud_sync_active),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = profileColors.greenAccent
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = { viewModel.syncWithCloud() },
                                    enabled = !isSyncing,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = profileColors.goldSolidBg,
                                        contentColor = profileColors.onGoldSolid
                                    ),
                                    shape = WpShapes.medium,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                        .weight(1f)
                                        .testTag("btn_sync_now")
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(modifier = Modifier.size(15.dp), color = profileColors.onGoldSolid, strokeWidth = 2.dp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(stringResource(R.string.ui_syncing), maxLines = 1, softWrap = false, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    } else {
                                        Icon(imageVector = Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(stringResource(R.string.ui_sync_cloud), maxLines = 1, softWrap = false, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    }
                                }

                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.size(54.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .padding(12.dp)
                                            .fillMaxSize()
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.ui_guest_mode),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = stringResource(R.string.ui_saved_on_device),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = profileColors.cyanAccent,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = stringResource(R.string.ui_sign_in_for_cloud_backup_live),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    if (activity != null) {
                                        viewModel.signInWithGoogle(
                                            activity = activity,
                                            onSuccess = { user ->
                                                Toast.makeText(context, "Welcome, ${user.displayName ?: "cinephile"}!", Toast.LENGTH_SHORT).show()
                                            },
                                            onError = { error ->
                                                Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                                            }
                                        )
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = profileColors.goldSolidBg,
                                    contentColor = profileColors.onGoldSolid
                                ),
                                shape = WpShapes.medium,
                                modifier = Modifier.heightIn(min = 48.dp)
                                    .fillMaxWidth()
                                    .testTag("btn_google_signin")
                            ) {
                                GoogleSignInIcon(modifier = Modifier.testTag("icon_google_signin"))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.ui_sign_in_with_google), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        ProfileProRow(
                            state = monetizationState,
                            onUpgrade = { viewModel.openPaywall() },
                            onManage = { sku -> AppStoreActions.openPlayStoreSubscriptions(context, sku) }
                        )

                        if (!syncMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = syncMessage!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = profileColors.greenAccent,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            item {
                Box(modifier = Modifier.fillMaxWidth().then(sectionWidthMod)) {
                    ProfileStatsSummary(stats = stats, onClick = { page = ProfilePage.STATS })
                }
            }

            // OTT Subscription Money-Saver Radar, Alerts & Library Portability
            item {
                Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(sectionWidthMod)
                    ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.ui_my_streaming_apps),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )

                    Card(
                        shape = WpShapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("card_ott_money_saver")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Surface(
                                    shape = WpShapes.medium,
                                    color = profileColors.greenChipContainer,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Savings,
                                        contentDescription = null,
                                        tint = profileColors.greenAccent,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.ui_money_saver),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (ottSummary.subscribedCount > 0) {
                                            "${ottSummary.subscribedCount} apps (~${ottSummary.estimatedMonthlySpendLabel}/mo)"
                                        } else {
                                            "Pick paid apps to spot savings."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (ottSummary.potentialMonthlySavingsUsd > 0f) {
                                Surface(
                                    shape = WpShapes.small,
                                    color = profileColors.greenChipContainer,
                                    border = BorderStroke(1.dp, profileColors.greenChipBorder)
                                ) {
                                    Text(
                                        text = stringResource(R.string.ui_save_mo, (ottSummary.potentialMonthlySavingsShortLabel).toString()),
                                        color = profileColors.greenAccent,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        FilledTonalButton(
                            onClick = { viewModel.openOttMoneySaver() },
                            shape = WpShapes.medium,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = profileColors.greenChipContainer,
                                contentColor = profileColors.greenAccent
                            ),
                            border = BorderStroke(1.dp, profileColors.greenChipBorder),
                            modifier = Modifier.heightIn(min = 48.dp)
                                .fillMaxWidth()
                                .testTag("btn_open_ott_audit")
                        ) {
                            Text(
                                text = if (ottSummary.subscribedCount > 0) "View savings" else "Choose my apps",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Streaming & New-Season Alerts (Pro)
                        Card(
                            shape = WpShapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .testTag("card_pro_alerts")
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 8.dp)
                                    ) {
                                        Surface(
                                            shape = WpShapes.medium,
                                            color = profileColors.cyanChipContainer,
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.NotificationsActive,
                                                contentDescription = null,
                                                tint = profileColors.cyanAccent,
                                                modifier = Modifier.padding(8.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = stringResource(R.string.ui_streaming_season_alerts),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (!monetizationState.isPro) {
                                                    val proPillColors = WatchPilotColors.current
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Surface(
                                                        shape = WpShapes.small,
                                                        color = proPillColors.goldChipContainer,
                                                        border = BorderStroke(1.dp, proPillColors.goldChipBorder)
                                                    ) {
                                                        Text(
                                                            text = stringResource(R.string.ui_pro),
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = proPillColors.goldAccent,
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = if (monetizationState.proAlertsEnabled) {
                                                    "Watching for new episodes, seasons & titles landing on your apps"
                                                } else {
                                                    "Get alerted when Watchlist items hit your subscribed apps"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Switch(
                                        checked = monetizationState.proAlertsEnabled,
                                        onCheckedChange = { wantEnabled ->
                                            if (!wantEnabled) {
                                                viewModel.setProAlertsEnabled(false)
                                            } else if (!monetizationState.isPro) {
                                                viewModel.openPaywall("Unlock Streaming Availability & New-Season Alerts with WatchPilot Pro.")
                                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                            ) {
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                viewModel.setProAlertsEnabled(true)
                                            }
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = profileColors.onCyanSolid,
                                            checkedTrackColor = profileColors.cyanSolidBg
                                        ),
                                        modifier = Modifier.testTag("switch_pro_alerts")
                                    )
                                }

                                if (monetizationState.isPro && monetizationState.proAlertsEnabled) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (watchAlerts.isEmpty()) {
                                                "No new updates yet — tap Check Now to scan"
                                            } else {
                                                "${watchAlerts.size} active watchlist update(s)"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = profileColors.cyanAccent,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(
                                            onClick = { viewModel.refreshWatchAlertsNow() },
                                            modifier = Modifier.testTag("btn_refresh_watch_alerts")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Refresh,
                                                contentDescription = "Check Alerts Now",
                                                tint = profileColors.cyanAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(stringResource(R.string.ui_check_now), style = MaterialTheme.typography.bodySmall, color = profileColors.cyanAccent, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }

                                    watchAlerts.take(4).forEach { alert ->
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Surface(
                                            shape = WpShapes.medium,
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(WpShapes.medium)
                                                .clickable { viewModel.selectMedia(alert.mediaId) }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                    Text(
                                                        text = alert.title,
                                                        fontWeight = FontWeight.SemiBold,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${alert.alertType.badgeLabel} • ${alert.detailMessage}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = profileColors.greenAccent,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                androidx.compose.material3.IconButton(
                                                    onClick = { viewModel.dismissWatchAlert(alert.id) }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Dismiss alert",
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                }
                }

            item {
                Box(modifier = Modifier.fillMaxWidth().then(sectionWidthMod)) {
                    ProfileSettingsEntry(onClick = { page = ProfilePage.SETTINGS })
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(sectionWidthMod)
                        .padding(horizontal = 38.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(WpShapes.small)
                            .clickable { viewModel.rateWatchPilotApp(context) }
                            .padding(vertical = 8.dp)
                            .testTag("btn_profile_rate_app"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = stringResource(R.string.rate_app_title),
                                tint = profileColors.goldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.rate_app_title),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.rate_app_subtitle),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(WpShapes.small)
                            .clickable { viewModel.reportProblem(context) }
                            .padding(vertical = 8.dp)
                            .testTag("btn_profile_report_problem"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Email,
                                contentDescription = stringResource(R.string.report_problem_title),
                                tint = profileColors.cyanAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.report_problem_title),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.report_problem_subtitle),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(WpShapes.small)
                            .clickable { viewModel.shareWatchPilotApp(context) }
                            .padding(vertical = 8.dp)
                            .testTag("btn_profile_share_app"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = stringResource(R.string.share_app_title),
                                tint = profileColors.cyanAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.share_app_title),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.share_app_subtitle),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                }
            }
        }

        if (page == ProfilePage.STATS) {
            item { ProfileSubPageHeader("Your stats", onBack = { page = ProfilePage.MAIN }) }

            // Viewing Analytics, Wrapped Share & Cinema DNA
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(sectionWidthMod)
                ) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.ui_cinema_dna_wrapped),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )

                Card(
                    shape = WpShapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("card_cinephile_rank")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val badgeColors = WatchPilotColors.current
                        Surface(
                            shape = CircleShape,
                            color = badgeColors.goldChipContainer,
                            modifier = Modifier.size(52.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = stats.cinephileBadge, style = MaterialTheme.typography.headlineSmall)
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Text(
                                text = stats.cinephileRank,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = badgeColors.goldAccent
                            )
                        }

                        FilledTonalButton(
                            onClick = {
                                viewModel.shareWrappedCard(context) { intent ->
                                    context.startActivity(Intent.createChooser(intent, "Share WatchPilot Wrapped"))
                                }
                            },
                            shape = WpShapes.medium,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = badgeColors.goldChipContainer,
                                contentColor = badgeColors.goldAccent
                            ),
                            border = BorderStroke(1.dp, badgeColors.goldChipBorder),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_share_wrapped")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share WatchPilot Wrapped",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.ui_wrapped, (com.example.util.YearWrapped.wrappedYear()).toString()),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                }
            }

            // Stats Grid
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(sectionWidthMod)
                ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProfileMetricCard(
                        title = "Watch Time",
                        value = stats.formattedDuration,
                        subtitle = "${stats.totalTimeMinutes / 60} Total Hours",
                        icon = Icons.Default.AccessTime,
                        tint = profileColors.cyanAccent,
                        modifier = Modifier.weight(1f)
                    )

                    ProfileMetricCard(
                        title = "Avg Rating",
                        value = if (stats.ratedItemsCount > 0) String.format("%.1f ★", stats.averageUserRating) else "—",
                        subtitle = if (stats.ratedItemsCount == 1) "1 rated title" else "${stats.ratedItemsCount} rated titles",
                        icon = Icons.Default.Star,
                        tint = profileColors.goldAccent,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProfileMetricCard(
                        title = "Movies Logged",
                        value = "${stats.completedMoviesCount}",
                        subtitle = "Finished films",
                        icon = Icons.Default.Movie,
                        tint = profileColors.greenAccent,
                        modifier = Modifier.weight(1f)
                    )

                    ProfileMetricCard(
                        title = "TV Episodes",
                        value = "${stats.totalEpisodesLogged}",
                        subtitle = "Episodes watched",
                        icon = Icons.Default.Tv,
                        tint = profileColors.redAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
                }
            }

            // Cinema DNA (Completion Rate, Favorite Era / Decades & Top Language — Pro Insights)
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    shape = WpShapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = if (!monetizationState.isPro) BorderStroke(1.dp, profileColors.goldChipBorder) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(sectionWidthMod)
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("card_cinema_dna")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Timeline,
                                    contentDescription = null,
                                    tint = profileColors.cyanAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.ui_cinema_dna_insights),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!monetizationState.isPro) {
                                val dnaLockColors = WatchPilotColors.current
                                Surface(
                                    shape = WpShapes.small,
                                    color = dnaLockColors.goldChipContainer,
                                    border = BorderStroke(1.dp, dnaLockColors.goldChipBorder)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = dnaLockColors.goldAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.ui_pro),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = dnaLockColors.goldAccent
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        val dnaColors = WatchPilotColors.current
                        if (monetizationState.isPro) {
                            Surface(
                                shape = WpShapes.small,
                                color = dnaColors.cyanChipContainer,
                                border = BorderStroke(1.dp, dnaColors.cyanChipBorder)
                            ) {
                                Text(
                                    text = stringResource(R.string.ui_completion, (stats.completionRatePercent).toString(), (stats.topOriginLanguage).toString()),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = dnaColors.cyanAccent,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }

                            if (stats.decadeBreakdown.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                stats.decadeBreakdown.take(4).forEach { decadeStat ->
                                    val countText = if (decadeStat.count == 1) "1 title" else "${decadeStat.count} titles"
                                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = decadeStat.decadeLabel,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 8.dp)
                                            )
                                            Text(
                                                text = countText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = dnaColors.cyanAccent,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        LinearProgressIndicator(
                                            progress = { decadeStat.percentage },
                                            drawStopIndicator = {},
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(CircleShape),
                                            color = dnaColors.cyanSolidBg,
                                            trackColor = MaterialTheme.colorScheme.surface
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.ui_log_titles_to_unlock_your_stats),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.ui_unlock_your_completion_rate_top_origin),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            FilledTonalButton(
                                onClick = {
                                    viewModel.openPaywall("Unlock deep Cinema DNA Insights (Completion Rate, Era Breakdown & Language DNA) with WatchPilot Pro.")
                                },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = dnaColors.goldChipContainer,
                                    contentColor = dnaColors.goldAccent
                                ),
                                border = BorderStroke(1.dp, dnaColors.goldChipBorder),
                                shape = WpShapes.medium,
                                modifier = Modifier.heightIn(min = 48.dp)
                                    .fillMaxWidth()
                                    .testTag("btn_unlock_cinema_dna_pro")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WorkspacePremium,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.ui_get_pro), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // Top Genres Section
            if (stats.topGenres.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Card(
                        shape = WpShapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(sectionWidthMod)
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.ui_top_genres),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            stats.topGenres.take(4).forEach { genreStat ->
                                val countText = if (genreStat.count == 1) "1 title" else "${genreStat.count} titles"
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = genreStat.genre,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 8.dp)
                                        )
                                        Text(
                                            text = countText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = profileColors.goldAccent,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { genreStat.percentage },
                                        drawStopIndicator = {},
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(CircleShape),
                                        color = profileColors.goldSolidBg,
                                        trackColor = MaterialTheme.colorScheme.surface
                                    )
                                }
                            }
                        }
                    }
                }
            }

        }

        if (page == ProfilePage.SETTINGS) {
            item { ProfileSubPageHeader("Settings", onBack = { page = ProfilePage.MAIN }) }

            // Preferences & Region Section
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(sectionWidthMod)
                ) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.ui_preferences),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )

                Card(
                    shape = WpShapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(WpShapes.medium)
                                .clickable { viewModel.setDarkTheme(!isDarkTheme) }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                                    contentDescription = stringResource(R.string.pref_theme_title),
                                    tint = WatchPilotColors.current.goldAccent
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.pref_theme_title),
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = stringResource(
                                            if (isDarkTheme) {
                                                R.string.pref_theme_dark_subtitle
                                            } else {
                                                R.string.pref_theme_light_subtitle
                                            }
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = isDarkTheme,
                                onCheckedChange = { viewModel.setDarkTheme(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = profileColors.onGoldSolid,
                                    checkedTrackColor = profileColors.goldSolidBg
                                ),
                                modifier = Modifier.testTag("switch_dark_theme")
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showRegionDialog = true }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Public, contentDescription = null, tint = profileColors.goldAccent)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(stringResource(R.string.ui_streaming_region), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = if (userPrefs.autoDetect) "Auto (${RegionalDefaults.getRegionLabel(effectiveRegion)})" else RegionalDefaults.getRegionLabel(userPrefs.regionCode),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showRegionDialog = true }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Language, contentDescription = null, tint = profileColors.cyanAccent)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = stringResource(R.string.ui_catalog_language),
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            shape = WpShapes.small,
                                            color = profileColors.cyanChipContainer,
                                            border = BorderStroke(1.dp, profileColors.cyanChipBorder)
                                        ) {
                                            Text(
                                                text = RegionalDefaults.getLanguageLabel(userPrefs.languageCode),
                                                color = profileColors.cyanAccent,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = stringResource(R.string.ui_titles_overviews_search_language),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.LiveTv,
                                contentDescription = null,
                                tint = profileColors.goldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Text(stringResource(R.string.ui_where_to_watch_links), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                Text(stringResource(R.string.ui_show_streaming_apps_on_title_pages), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = userPrefs.showStreamingProviders,
                                onCheckedChange = { viewModel.toggleStreamingProviders(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = profileColors.onGoldSolid,
                                    checkedTrackColor = profileColors.goldSolidBg
                                )
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Insights,
                                contentDescription = null,
                                tint = profileColors.goldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Text(stringResource(R.string.ui_usage_analytics), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                Text(stringResource(R.string.ui_anonymous_insights_to_improve_app_features), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = analyticsEnabled,
                                onCheckedChange = { viewModel.setAnalyticsEnabled(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = profileColors.onGoldSolid,
                                    checkedTrackColor = profileColors.goldSolidBg
                                ),
                                modifier = Modifier.testTag("switch_analytics_enabled")
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.reopenTastePersonalization() }
                                .padding(vertical = 12.dp)
                                .testTag("btn_profile_retune_taste"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, tint = profileColors.goldAccent)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(stringResource(R.string.ui_personalize_taste), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = stringResource(R.string.ui_update_genres_stars_watched_titles),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(sectionWidthMod)
                ) {
                        // Import & Export Library Card
                        Card(
                            shape = WpShapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .testTag("card_library_portability")
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = stringResource(R.string.ui_import_backup),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.ui_free_csv_import_csv_json_export),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                Button(
                                    onClick = {
                                        csvPickerLauncher.launch(
                                            arrayOf(
                                                "text/*",
                                                "text/comma-separated-values",
                                                "application/csv",
                                                "application/octet-stream"
                                            )
                                        )
                                    },
                                    enabled = !isImportingCsv,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = profileColors.goldSolidBg,
                                        contentColor = profileColors.onGoldSolid
                                    ),
                                    shape = WpShapes.medium,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                        .fillMaxWidth()
                                        .testTag("btn_profile_import_csv")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FileUpload,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isImportingCsv) "Importing CSV..." else "Import Watchlist CSV (Free)",
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.exportLibrary(context, asJson = false) { intent ->
                                        context.startActivity(Intent.createChooser(intent, "Export WatchPilot CSV"))
                                    }
                                },
                                shape = WpShapes.medium,
                                border = BorderStroke(1.dp, profileColors.neutralChipBorder),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                                    .weight(1f)
                                    .testTag("btn_export_csv")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FileDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.ui_export_csv),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    viewModel.exportLibrary(context, asJson = true) { intent ->
                                        context.startActivity(Intent.createChooser(intent, "Export WatchPilot JSON"))
                                    }
                                },
                                shape = WpShapes.medium,
                                border = BorderStroke(1.dp, profileColors.neutralChipBorder),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                                    .weight(1f)
                                    .testTag("btn_export_json")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FileDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.ui_export_json),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (!csvImportMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = csvImportMessage.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = profileColors.cyanAccent
                            )
                        }
                    }
                }
            }
            }

            // About WatchPilot, TMDB & JustWatch Attribution & Play Store Data Safety Section
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(sectionWidthMod)
                ) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.ui_about_legal),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )

                Card(
                    shape = WpShapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("card_about_legal")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = profileColors.goldAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.ui_watchpilot),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = WpShapes.small,
                                color = profileColors.neutralChipContainer,
                                border = BorderStroke(1.dp, profileColors.neutralChipBorder)
                            ) {
                                Text(
                                    text = BuildConfig.VERSION_NAME,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = profileColors.goldAccent,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = stringResource(R.string.ui_this_product_uses_the_tmdb_api),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.surface)
                        Spacer(modifier = Modifier.height(8.dp))

                        // Shown only where the law requires a way to change ad consent.
                        if (com.example.util.AdsConsentManager.isPrivacyOptionsRequired(context)) {
                            TextButton(
                                onClick = {
                                    (context as? android.app.Activity)?.let {
                                        com.example.util.AdsConsentManager.showPrivacyOptions(it)
                                    }
                                },
                                modifier = Modifier.testTag("btn_profile_ad_privacy")
                            ) {
                                Text(stringResource(R.string.ui_ad_privacy_choices), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(WpShapes.small)
                                .clickable { viewModel.openLegalCompliance() }
                                .padding(vertical = 8.dp)
                                .testTag("btn_open_legal_compliance"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Gavel,
                                    contentDescription = null,
                                    tint = profileColors.cyanAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = stringResource(R.string.ui_privacy_terms_attribution),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (currentUser != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { viewModel.signOut(context) },
                                shape = WpShapes.medium,
                                modifier = Modifier.heightIn(min = 48.dp)
                                    .fillMaxWidth()
                                    .testTag("btn_sign_out")
                            ) {
                                Icon(imageVector = Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.ui_sign_out), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { showDeleteAccountConfirm = true },
                                shape = WpShapes.medium,
                                border = BorderStroke(1.dp, profileColors.redChipBorder),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = profileColors.redChipContainer,
                                    contentColor = profileColors.redAccent
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                                    .fillMaxWidth()
                                    .testTag("btn_delete_account")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteForever,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.ui_delete_account_2), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                }
            }
        }
    }

    if (showDeleteAccountConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountConfirm = false },
            title = { Text(stringResource(R.string.ui_delete_account), fontWeight = FontWeight.SemiBold) },
            text = {
                Text(stringResource(R.string.ui_permanently_deletes_your_watchpilot_account_library))
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountConfirm = false
                        viewModel.deleteAccountAndCloudData(context) { _, message ->
                            message?.let { android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_LONG).show() }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = profileColors.redAccent, contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_confirm_delete_account"),
                    shape = WpShapes.medium
                ) {
                    Text(stringResource(R.string.ui_delete_permanently), fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountConfirm = false }) {
                    Text(stringResource(R.string.ui_cancel), maxLines = 1, softWrap = false)
                }
            }
        )
    }

    if (showRegionDialog) {
        LocalizationPreferencesDialog(
            currentPreferences = userPrefs,
            effectiveRegionCode = effectiveRegion,
            activeApiKey = viewModel.getActiveTmdbApiKey(),
            onDismiss = { showRegionDialog = false },
            onSave = { regionCode, autoDetect, langCode, filterOnly, tmdbKey ->
                viewModel.updateRegion(regionCode, autoDetect)
                viewModel.updateLanguage(langCode)
                viewModel.toggleFilterByLanguage(filterOnly)
                viewModel.updateCustomTmdbApiKey(tmdbKey)
                showRegionDialog = false
            }
        )
    }
}

@Composable
private fun ProfileMetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = WpShapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Surface(
                shape = WpShapes.small,
                color = tint.copy(alpha = 0.15f),
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier
                        .padding(8.dp)
                        .fillMaxSize()
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
