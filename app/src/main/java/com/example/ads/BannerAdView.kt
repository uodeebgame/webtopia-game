package com.example.ads

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.TextMuted
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import kotlinx.coroutines.delay

/**
 * Anchored Adaptive Banner Ad wrapper adhering to Google AdMob standards,
 * respecting [AdManager.isAdFreeUser], offline availability, load timeouts,
 * and Compose preview/non-Android environments.
 */
@Composable
fun BannerAdView(
    modifier: Modifier = Modifier,
    adUnitId: String = AdConstants.BANNER_AD_UNIT_ID
) {
    val isInspectionMode = LocalInspectionMode.current
    val isAdFreeUser by AdManager.isAdFreeUser.collectAsState()
    val isOnline by AdManager.isOnline.collectAsState()
    val canRequestAds by AdManager.canRequestAds.collectAsState()

    if (isAdFreeUser) return

    if (isInspectionMode) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(DarkSurface)
                .border(1.dp, DarkSurfaceVariant.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                .padding(vertical = 10.dp)
                .testTag("admob_banner_preview"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "SPONSORED BANNER PREVIEW",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted.copy(alpha = 0.7f),
                fontSize = 10.sp
            )
        }
        return
    }

    if (!canRequestAds) return

    val context = LocalContext.current
    var adLoadState by remember(adUnitId) { mutableStateOf(AdLoadState.LOADING) }

    if (!isOnline && adLoadState != AdLoadState.READY) {
        return
    }
    if (adLoadState == AdLoadState.FAILED) {
        return
    }

    LaunchedEffect(adUnitId, adLoadState) {
        if (adLoadState == AdLoadState.LOADING) {
            delay(AdConstants.AD_LOAD_TIMEOUT_MS)
            if (adLoadState == AdLoadState.LOADING) {
                adLoadState = AdLoadState.FAILED
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("admob_banner_container"),
        contentAlignment = Alignment.Center
    ) {
        val adWidthDp = maxWidth.value.toInt().coerceAtLeast(320)
        val adaptiveSize = remember(adWidthDp) {
            try {
                AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, adWidthDp)
            } catch (_: Throwable) {
                AdSize.BANNER
            }
        }

        val adView = remember(adUnitId, adaptiveSize) {
            try {
                AdView(context).apply {
                    setAdSize(adaptiveSize)
                    this.adUnitId = adUnitId
                    adListener = object : AdListener() {
                        override fun onAdLoaded() {
                            adLoadState = AdLoadState.READY
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            adLoadState = AdLoadState.FAILED
                        }
                    }
                    loadAd(AdRequest.Builder().build())
                }
            } catch (_: Throwable) {
                null
            }
        }

        if (adView == null) {
            LaunchedEffect(Unit) {
                adLoadState = AdLoadState.FAILED
            }
            return@BoxWithConstraints
        }

        DisposableEffect(adView) {
            onDispose {
                try {
                    adView.destroy()
                } catch (_: Throwable) {
                    // Ignore cleanup exceptions on non-standard contexts
                }
            }
        }

        val isReady = adLoadState == AdLoadState.READY
        Box(
            modifier = if (isReady) {
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(DarkSurface)
                    .border(1.dp, DarkSurfaceVariant.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .padding(vertical = 4.dp)
            } else {
                // Keep AdView attached at 0dp/invisible while loading so no empty box shows on slow fill
                Modifier
                    .fillMaxWidth()
                    .height(0.dp)
                    .alpha(0f)
            },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isReady) {
                    Text(
                        text = "SPONSORED",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted.copy(alpha = 0.6f),
                        fontSize = 9.sp,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }

                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .let { if (isReady) it.defaultMinSize(minHeight = 50.dp) else it }
                        .testTag("admob_banner_view"),
                    factory = { adView }
                )
            }
        }
    }
}
