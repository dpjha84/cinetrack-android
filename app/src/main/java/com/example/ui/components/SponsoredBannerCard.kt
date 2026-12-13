package com.example.ui.components

import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.res.stringResource
import com.example.ui.theme.WpShapes
import android.util.Log
import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.WatchPilotColors
import com.example.util.BannerAdAvailability
import com.example.util.TrailerInterstitialAdManager
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError

@Composable
fun SponsoredBannerCard(
    isPro: Boolean,
    onRemoveAdsClick: () -> Unit,
    modifier: Modifier = Modifier,
    tagSuffix: String = "home"
) {
    var adInitFailed by remember { mutableStateOf(false) }
    // Re-read when the shared flag changes, so every slot hides or returns together.
    val adsUnavailable by BannerAdAvailability.unavailable.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val adFreeWeek = remember { !com.example.util.AdPolicy.adsAllowed(context) }
    if (isPro || adInitFailed || adFreeWeek) return
    if (adsUnavailable && !BannerAdAvailability.shouldShowSlot()) return

    val bannerColors = WatchPilotColors.current

    // No surrounding card: its padding made the slot taller and clipped the 320dp ad.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sponsored_banner_$tagSuffix"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.ui_sponsored),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.ui_remove_ads),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = bannerColors.goldAccent,
                maxLines = 1,
                modifier = Modifier
                    .clip(WpShapes.small)
                    .clickable(onClick = onRemoveAdsClick)
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("remove_ads_cta_$tagSuffix")
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp),
            contentAlignment = Alignment.Center
        ) {
            AdMobBannerHost(onAdInitFailed = { adInitFailed = true })
        }
    }
}

@Composable
private fun AdMobBannerHost(
    onAdInitFailed: () -> Unit
) {
    val isAdsSdkReady by TrailerInterstitialAdManager.isAdsSdkInitialized.collectAsStateWithLifecycle()
    if (!isAdsSdkReady) return

    val lifecycleOwner = LocalLifecycleOwner.current
    var adViewRef by remember { mutableStateOf<AdView?>(null) }

    DisposableEffect(lifecycleOwner, adViewRef) {
        val currentAdView = adViewRef ?: return@DisposableEffect onDispose {}
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> runCatching { currentAdView.resume() }
                Lifecycle.Event.ON_PAUSE -> runCatching { currentAdView.pause() }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    AndroidView(
        modifier = Modifier.wrapContentWidth(),
        factory = { context ->
            val unitId = runCatching { context.getString(R.string.admob_banner_unit_id) }
                .getOrDefault("")
                .trim()
            if (unitId.isBlank()) {
                onAdInitFailed()
                return@AndroidView View(context)
            }
            try {
                AdView(context).apply {
                    setAdSize(AdSize.BANNER)
                    adUnitId = unitId
                    adListener = object : AdListener() {
                        override fun onAdLoaded() {
                            BannerAdAvailability.onLoaded()
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            Log.w("SponsoredBannerCard", "Banner ad skipped (${error.code}): ${error.message}")
                            // No ad can be served: hide the "Sponsored / Remove ads" strip too.
                            if (BannerAdAvailability.onFailed(error.code)) onAdInitFailed()
                        }
                    }
                    loadAd(AdRequest.Builder().build())
                }.also { adViewRef = it }
            } catch (t: Throwable) {
                Log.w("SponsoredBannerCard", "AdView creation skipped safely: ${t.message}")
                onAdInitFailed()
                View(context)
            }
        },
        onRelease = { view ->
            if (view is AdView) {
                if (adViewRef === view) {
                    adViewRef = null
                }
                runCatching { view.pause() }
                runCatching { view.destroy() }
            }
        }
    )
}
