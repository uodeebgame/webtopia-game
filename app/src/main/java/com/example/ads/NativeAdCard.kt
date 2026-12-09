package com.example.ads

import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import kotlinx.coroutines.delay

/**
 * Native Ad Component adhering to Google AdMob compliance rules.
 * Uses NativeAdView so AdMob properly registers asset clicks and impressions,
 * with timeout handling and safe Compose preview / non-Android fallbacks.
 */
@Composable
fun NativeAdCard(
    modifier: Modifier = Modifier,
    adUnitId: String = AdConstants.NATIVE_AD_UNIT_ID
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
                .clip(RoundedCornerShape(12.dp))
                .background(DarkSurface)
                .border(1.dp, DarkSurfaceVariant.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                .padding(14.dp)
                .testTag("native_ad_preview"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "SPONSORED NATIVE AD PREVIEW",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted.copy(alpha = 0.7f),
                fontSize = 10.sp
            )
        }
        return
    }

    if (!isOnline || !canRequestAds) return

    val context = LocalContext.current
    var loadedNativeAd by remember(adUnitId) { mutableStateOf<NativeAd?>(null) }
    var isLoading by remember(adUnitId) { mutableStateOf(true) }

    LaunchedEffect(adUnitId, isLoading) {
        if (isLoading && loadedNativeAd == null) {
            delay(AdConstants.AD_LOAD_TIMEOUT_MS)
            isLoading = false
        }
    }

    DisposableEffect(adUnitId) {
        var isDisposed = false
        try {
            val adLoader = AdLoader.Builder(context, adUnitId)
                .forNativeAd { ad ->
                    if (isDisposed) {
                        ad.destroy()
                    } else {
                        loadedNativeAd?.destroy()
                        loadedNativeAd = ad
                        isLoading = false
                    }
                }
                .withAdListener(object : AdListener() {
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        loadedNativeAd?.destroy()
                        loadedNativeAd = null
                        isLoading = false
                    }
                })
                .build()

            adLoader.loadAd(AdRequest.Builder().build())
        } catch (_: Throwable) {
            isLoading = false
        }

        onDispose {
            isDisposed = true
            try {
                loadedNativeAd?.destroy()
            } catch (_: Throwable) {
                // Ignore cleanup issues on non-standard contexts
            }
            loadedNativeAd = null
        }
    }

    val ad = loadedNativeAd
    if (ad != null) {
        AndroidView(
            modifier = modifier
                .fillMaxWidth()
                .testTag("native_ad_view_container"),
            factory = { ctx ->
                try {
                    NativeAdView(ctx).apply {
                        val rootLayout = android.widget.LinearLayout(ctx).apply {
                            orientation = android.widget.LinearLayout.VERTICAL
                            setPadding(32, 28, 32, 28)
                            setBackgroundColor(android.graphics.Color.parseColor("#111827"))
                        }

                        // Header row: Ad badge + Advertiser
                        val headerRow = android.widget.LinearLayout(ctx).apply {
                            orientation = android.widget.LinearLayout.HORIZONTAL
                        }
                        val badgeView = TextView(ctx).apply {
                            text = "AD • SPONSORED"
                            setTextColor(android.graphics.Color.parseColor("#EAB308"))
                            textSize = 10f
                            setTypeface(null, android.graphics.Typeface.BOLD)
                        }
                        headerRow.addView(badgeView)
                        rootLayout.addView(headerRow)

                        // Headline
                        val headlineView = TextView(ctx).apply {
                            text = ad.headline ?: "Recommended Partner"
                            setTextColor(android.graphics.Color.WHITE)
                            textSize = 15f
                            setTypeface(null, android.graphics.Typeface.BOLD)
                            setPadding(0, 8, 0, 4)
                            maxLines = 1
                        }
                        this.headlineView = headlineView
                        rootLayout.addView(headlineView)

                        // Main image / video asset (MediaView required by AdMob native ads)
                        val mediaView = MediaView(ctx).apply {
                            layoutParams = android.widget.LinearLayout.LayoutParams(
                                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                                (ctx.resources.displayMetrics.density * 140).toInt()
                            )
                            setImageScaleType(ImageView.ScaleType.CENTER_CROP)
                        }
                        this.mediaView = mediaView
                        rootLayout.addView(mediaView)

                        // Body
                        ad.body?.let { bodyText ->
                            val bodyView = TextView(ctx).apply {
                                text = bodyText
                                setTextColor(android.graphics.Color.parseColor("#94A3B8"))
                                textSize = 12f
                                maxLines = 2
                            }
                            this.bodyView = bodyView
                            rootLayout.addView(bodyView)
                        }

                        // CTA Button
                        val ctaButton = Button(ctx).apply {
                            text = ad.callToAction ?: "LEARN MORE"
                            setBackgroundColor(android.graphics.Color.parseColor("#EAB308"))
                            setTextColor(android.graphics.Color.parseColor("#0A0E14"))
                            textSize = 12f
                            setTypeface(null, android.graphics.Typeface.BOLD)
                        }
                        this.callToActionView = ctaButton
                        rootLayout.addView(ctaButton)

                        addView(rootLayout)
                        setNativeAd(ad)
                    }
                } catch (_: Throwable) {
                    android.view.View(ctx)
                }
            }
        )
    }
}
