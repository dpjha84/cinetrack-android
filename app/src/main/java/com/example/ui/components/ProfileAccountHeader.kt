package com.example.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.WatchPilotColors
import com.example.ui.theme.WpShapes

/** Who is signed in, as shown at the top of Profile. */
data class ProfileAccount(
    val signedIn: Boolean,
    val name: String?,
    val email: String?,
    val photoUrl: String?,
    /** Titles in the library; shown to guests ("12 titles on this phone"). */
    val librarySize: Int
)

/**
 * The top of Profile in one compact block: the page title with a Settings button, then one card
 * with the person (photo, name, backup status and a Sign in or Sync button) and a slim Pro row.
 */
@Composable
fun ProfileAccountHeader(
    account: ProfileAccount,
    isSyncing: Boolean,
    isPro: Boolean,
    proPlanLabel: String,
    showPlanRow: Boolean = true,
    syncMessage: String?,
    onOpenSettings: () -> Unit,
    onSignIn: () -> Unit,
    onSync: () -> Unit,
    onGetPro: () -> Unit,
    onManagePro: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colors = WatchPilotColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScreenTitle(text = stringResource(R.string.profile_title), modifier = Modifier.weight(1f))
            IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("btn_profile_settings")) {
                Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.ui_settings))
            }
        }

        Card(
            shape = WpShapes.large,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("card_account_status")
        ) {
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProfileAvatar(account)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (account.signedIn) account.name?.takeIf { it.isNotBlank() } ?: account.email.orEmpty()
                        else stringResource(R.string.ui_guest_mode),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (account.signedIn) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = colors.greenAccent, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.profile_backed_up),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.greenAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Text(
                            text = if (account.librarySize > 0) {
                                androidx.compose.ui.res.pluralStringResource(R.plurals.profile_guest_titles_on_phone, account.librarySize, account.librarySize)
                            } else {
                                stringResource(R.string.profile_guest_hint)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                if (account.signedIn) {
                    IconButton(onClick = onSync, enabled = !isSyncing, modifier = Modifier.testTag("btn_sync_now")) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.goldAccent)
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = stringResource(R.string.ui_sync_cloud), tint = colors.goldAccent)
                        }
                    }
                } else {
                    Button(
                        onClick = onSignIn,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.goldSolidBg, contentColor = colors.onGoldSolid),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 40.dp).testTag("btn_google_signin")
                    ) {
                        GoogleSignInIcon(modifier = Modifier.size(18.dp).testTag("icon_google_signin"))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.profile_sign_in), fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }

            // Slim Pro row: one line, never a second full-width button. Hidden while every feature is free.
            if (showPlanRow) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 16.dp))

            if (showPlanRow) Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isPro || onManagePro != null) { if (isPro) onManagePro?.invoke() else onGetPro() }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag(if (isPro) "btn_manage_subscription_profile" else "btn_upgrade_pro_profile"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = colors.goldAccent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPro) stringResource(R.string.ui_active_2, proPlanLabel) else stringResource(R.string.profile_pro_title),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!isPro) {
                        Text(
                            text = stringResource(R.string.profile_pro_benefits),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!isPro) {
                    Text(
                        text = stringResource(R.string.ui_get_pro),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.goldAccent
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null, tint = colors.goldAccent, modifier = Modifier.size(14.dp))
                } else if (onManagePro != null) {
                    Text(
                        text = stringResource(R.string.profile_manage),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!syncMessage.isNullOrBlank()) {
                Text(
                    text = syncMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.greenAccent,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun ProfileAvatar(account: ProfileAccount) {
    val colors = WatchPilotColors.current
    Surface(
        shape = CircleShape,
        color = if (account.signedIn) colors.goldSolidBg else MaterialTheme.colorScheme.surface,
        modifier = Modifier.size(52.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (account.signedIn) {
                Text(
                    text = (account.name?.firstOrNull() ?: account.email?.firstOrNull() ?: 'U').uppercase(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onGoldSolid
                )
                account.photoUrl?.takeIf { it.isNotBlank() }?.let { photo ->
                    AsyncImage(
                        model = photo,
                        contentDescription = stringResource(R.string.profile_photo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape).testTag("img_profile_photo")
                    )
                }
            } else {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp).fillMaxSize()
                )
            }
        }
    }
}
