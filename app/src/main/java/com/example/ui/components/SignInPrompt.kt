package com.example.ui.components

import com.example.util.SetupChecklist
import androidx.compose.foundation.lazy.grid.LazyGridScope
import android.content.Intent
import com.example.util.YearWrapped
import com.example.ui.theme.WpShapes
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.material.icons.filled.Public
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.data.model.RegionalDefaults
import com.example.data.model.WatchStatus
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
import com.example.util.FeatureFlags
import com.example.util.findActivity

/**
 * Shows the sign-in dialog whenever [MediaViewModel.signInPrompt] is set, i.e. when a guest tries
 * something that saves personal data. Signing in keeps their local library and syncs it.
 */
@Composable
fun SignInPromptHost(viewModel: MediaViewModel) {
    val reason by viewModel.signInPrompt.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var isSigningIn by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val current = reason ?: return

    GoogleSignInBenefitsDialog(
        isLoading = isSigningIn,
        errorMessage = error,
        reason = current,
        onContinueWithGoogle = {
            val hostActivity = activity
            if (hostActivity == null) {
                error = context.getString(R.string.guest_save_dialog_unavailable)
            } else {
                error = null
                isSigningIn = true
                viewModel.signInWithGoogle(
                    activity = hostActivity,
                    onSuccess = {
                        isSigningIn = false
                        viewModel.dismissSignInPrompt()
                        Toast.makeText(context, context.getString(R.string.guest_save_dialog_success), Toast.LENGTH_SHORT).show()
                    },
                    onError = { e ->
                        isSigningIn = false
                        error = e
                    }
                )
            }
        },
        onDismiss = {
            if (!isSigningIn) {
                error = null
                viewModel.dismissSignInPrompt()
            }
        }
    )
}

@Composable
fun GoogleSignInBenefitsDialog(
    isLoading: Boolean,
    errorMessage: String?,
    onContinueWithGoogle: () -> Unit,
    onDismiss: () -> Unit,
    /** What the guest just tried, e.g. "Sign in to save titles to your watchlist." */
    reason: String? = null
) {
    val themeColors = WatchPilotColors.current

    Dialog(onDismissRequest = { if (!isLoading) onDismiss() }) {
        Surface(
            shape = WpShapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, themeColors.goldChipBorder),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .testTag("dialog_google_save_benefits")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = WpShapes.small,
                        color = themeColors.cyanChipContainer,
                        border = BorderStroke(1.dp, themeColors.cyanChipBorder)
                    ) {
                        Text(
                            text = stringResource(R.string.guest_save_dialog_badge),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = themeColors.cyanAccent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        enabled = !isLoading,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dialog_btn_close_google_benefits")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.guest_save_dialog_cta_later),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (reason != null) {
                        Text(
                            text = reason,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("dialog_sign_in_reason")
                        )
                    }
                    Text(
                        text = stringResource(R.string.guest_save_dialog_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.guest_save_dialog_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GoogleSignInBenefitRow(
                        icon = Icons.Filled.CloudSync,
                        accent = themeColors.cyanAccent,
                        containerColor = themeColors.cyanChipContainer,
                        borderColor = themeColors.cyanChipBorder,
                        title = stringResource(R.string.guest_save_benefit_sync_title),
                        description = stringResource(R.string.guest_save_benefit_sync_desc)
                    )
                    GoogleSignInBenefitRow(
                        icon = Icons.Filled.Star,
                        accent = themeColors.goldAccent,
                        containerColor = themeColors.goldChipContainer,
                        borderColor = themeColors.goldChipBorder,
                        title = stringResource(R.string.guest_save_benefit_ratings_title),
                        description = stringResource(R.string.guest_save_benefit_ratings_desc)
                    )
                    GoogleSignInBenefitRow(
                        icon = Icons.Filled.Groups,
                        accent = themeColors.greenAccent,
                        containerColor = themeColors.greenChipContainer,
                        borderColor = themeColors.greenChipBorder,
                        title = stringResource(R.string.guest_save_benefit_rooms_title),
                        description = stringResource(R.string.guest_save_benefit_rooms_desc)
                    )
                    GoogleSignInBenefitRow(
                        icon = Icons.Filled.VerifiedUser,
                        accent = themeColors.goldAccent,
                        containerColor = themeColors.goldChipContainer,
                        borderColor = themeColors.goldChipBorder,
                        title = stringResource(R.string.guest_save_benefit_pro_title),
                        description = stringResource(R.string.guest_save_benefit_pro_desc)
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = WpShapes.small,
                        color = themeColors.redChipContainer,
                        border = BorderStroke(1.dp, themeColors.redChipBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.labelMedium,
                            color = themeColors.redAccent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onContinueWithGoogle,
                        enabled = !isLoading,
                        shape = WpShapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = themeColors.goldSolidBg,
                            contentColor = themeColors.onGoldSolid
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                            .fillMaxWidth()
                            .testTag("dialog_btn_google_signin")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = themeColors.onGoldSolid,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.guest_save_dialog_signing_in),
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            GoogleSignInIcon(modifier = Modifier.testTag("dialog_icon_google_signin"))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.guest_save_dialog_cta_google),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    TextButton(
                        onClick = onDismiss,
                        enabled = !isLoading,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .minimumInteractiveComponentSize()
                            .testTag("dialog_btn_google_later")
                    ) {
                        Text(
                            text = stringResource(R.string.guest_save_dialog_cta_later),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GoogleSignInBenefitRow(
    icon: ImageVector,
    accent: Color,
    containerColor: Color,
    borderColor: Color,
    title: String,
    description: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = WpShapes.small,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.size(34.dp)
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
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )
        }
    }
}
