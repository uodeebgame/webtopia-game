package com.example.ads

import android.content.Context
import android.view.ViewGroup
import android.widget.FrameLayout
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
import androidx.compose.runtime.remember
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private object SharedBannerHolder {
    private var cachedAdView: AdView? = null
    private var cachedUnitId: String? = null
    private var cachedWidthDp: Int = 0
    private val _loadState = MutableStateFlow(AdLoadState.IDLE)
    val loadState: StateFlow<AdLoadState> = _loadState.asStateFlow()

    fun getOrCreate(
        context: Context,
        adUnitId: String,
        adWidthDp: Int,
        adaptiveSize: AdSize
    ): AdView? {
        val existing = cachedAdView
        if (existing != null && cachedUnitId == adUnitId && cachedWidthDp == adWidthDp) {
            if (_loadState.value == AdLoadState.FAILED || _loadState.value == AdLoadState.IDLE) {
                _loadState.value = AdLoadState.LOADING
                try {
                    existing.loadAd(AdRequest.Builder().build())
                } catch (_: Throwable) {
                    _loadState.value = AdLoadState.FAILED
                }
            }
            return existing
        }

        destroy()
        return try {
            val created = AdView(context.applicationContext).apply {
                setAdSize(adaptiveSize)
                this.adUnitId = adUnitId
                adListener = object : AdListener() {
                    override fun onAdLoaded() {
                        _loadState.value = AdLoadState.READY
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        _loadState.value = AdLoadState.FAILED
                    }
                }
            }
            cachedAdView = created
            cachedUnitId = adUnitId
            cachedWidthDp = adWidthDp
            _loadState.value = AdLoadState.LOADING
            created.loadAd(AdRequest.Builder().build())
            created
        } catch (_: Throwable) {
            _loadState.value = AdLoadState.FAILED
            null
        }
    }

    fun markFailedIfStillLoading() {
        if (_loadState.value == AdLoadState.LOADING) {
            _loadState.value = AdLoadState.FAILED
        }
    }

    fun destroy() {
        try {
            (cachedAdView?.parent as? ViewGroup)?.removeView(cachedAdView)
            cachedAdView?.destroy()
        } catch (_: Throwable) {
            // Safe no-op during teardown
        }
        cachedAdView = null
        cachedUnitId = null
        cachedWidthDp = 0
        _loadState.value = AdLoadState.IDLE
    }
}

/**
 * Anchored Adaptive Banner Ad wrapper adhering to Google AdMob standards,
 * reusing a single shared AdView instance across screens and respecting
 * [AdManager.isAdFreeUser], offline availability, load timeouts, and preview mode.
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
    val adLoadState by SharedBannerHolder.loadState.collectAsState()

    LaunchedEffect(isAdFreeUser) {
        if (isAdFreeUser) {
            SharedBannerHolder.destroy()
        }
    }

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

    if (!isOnline && adLoadState != AdLoadState.READY) {
        return
    }

    LaunchedEffect(adUnitId, adLoadState) {
        if (adLoadState == AdLoadState.LOADING) {
            delay(AdConstants.AD_LOAD_TIMEOUT_MS)
            SharedBannerHolder.markFailedIfStillLoading()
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

        val adView = remember(adUnitId, adWidthDp) {
            SharedBannerHolder.getOrCreate(
                context = context,
                adUnitId = adUnitId,
                adWidthDp = adWidthDp,
                adaptiveSize = adaptiveSize
            )
        } ?: return@BoxWithConstraints

        DisposableEffect(adView) {
            onDispose {
                (adView.parent as? ViewGroup)?.removeView(adView)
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
                // Collapse visual box while loading/failed so empty space never blocks UI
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
                    factory = { hostContext ->
                        FrameLayout(hostContext).apply {
                            (adView.parent as? ViewGroup)?.removeView(adView)
                            addView(
                                adView,
                                FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.WRAP_CONTENT
                                )
                            )
                        }
                    },
                    update = { container ->
                        if (adView.parent !== container) {
                            (adView.parent as? ViewGroup)?.removeView(adView)
                            container.removeAllViews()
                            container.addView(
                                adView,
                                FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.WRAP_CONTENT
                                )
                            )
                        }
                    }
                )
            }
        }
    }
}
