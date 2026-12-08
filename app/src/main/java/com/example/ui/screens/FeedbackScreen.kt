package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ads.AdConstants
import com.example.ads.AdLoadState
import com.example.ads.AdManager
import com.example.ads.findActivity
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.theme.DarkBg
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlitchPurple
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.TextDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.util.HapticHelper
import com.example.ui.util.SoundType
import com.example.viewmodel.GameViewModel
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay

@Composable
fun FeedbackScreen(
    challengeId: String,
    earnedXp: Int,
    isCapstone: Boolean,
    gameViewModel: GameViewModel,
    onContinue: () -> Unit
) {
    val challenge = gameViewModel.challengeRepo.getChallengeById(challengeId)
    val context = LocalContext.current
    val isInspectionMode = LocalInspectionMode.current
    val haptic = LocalHapticFeedback.current
    val settings by gameViewModel.gameSettings.collectAsState()
    val rewardedAdState by AdManager.rewardedAdState.collectAsState()
    val isOnline by AdManager.isOnline.collectAsState()

    var animationStarted by remember { mutableStateOf(false) }
    var isRewardDoubled by remember { mutableStateOf(false) }
    var isAdShowingOrWaiting by remember { mutableStateOf(false) }
    var isContinuing by remember { mutableStateOf(false) }
    var adUnavailableNotice by remember { mutableStateOf<String?>(null) }
    val rewardDoubleClaimed = remember(challengeId) { AtomicBoolean(false) }

    LaunchedEffect(isInspectionMode) {
        animationStarted = true
        if (!isInspectionMode) {
            AdManager.refreshNetworkStatus(context)
            AdManager.ensureRewardedPreloaded(context.findActivity() ?: context)
        }
        HapticHelper.perform(haptic, settings.hapticsEnabled, HapticFeedbackType.LongPress)
    }

    LaunchedEffect(isAdShowingOrWaiting) {
        if (isAdShowingOrWaiting) {
            delay(AdConstants.AD_LOAD_TIMEOUT_MS + 2_000L)
            if (isAdShowingOrWaiting) {
                isAdShowingOrWaiting = false
                adUnavailableNotice = "Sponsor video took too long to load. Please try again."
            }
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (animationStarted) 1f else 0.4f,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "victory_scale"
    )

    val isLoadingAd = !isInspectionMode && !isRewardDoubled && (isAdShowingOrWaiting || rewardedAdState == AdLoadState.LOADING)
    val isOffline = !isInspectionMode && !isRewardDoubled && (!isOnline || rewardedAdState == AdLoadState.OFFLINE)

    val rewardedLabel = when {
        isRewardDoubled -> "REWARD DOUBLED (+${earnedXp * 2} XP) ✓"
        isLoadingAd -> "LOADING AD..."
        isOffline -> "AD UNAVAILABLE OFFLINE"
        else -> "2X REWARD (+$earnedXp XP) • WATCH AD"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        if (isCapstone) GlitchPurple.copy(alpha = 0.3f) else EmeraldSuccess.copy(alpha = 0.15f),
                        DarkBg,
                        DarkBg
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        ResponsiveScreenContainer(
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp)
                    .scale(scale)
            ) {
                // Victory Crest
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .clip(CircleShape)
                        .background(
                            if (isCapstone) GlitchPurple.copy(alpha = 0.2f) else EmeraldSuccess.copy(alpha = 0.2f)
                        )
                        .border(
                            2.5.dp,
                            if (isCapstone) GlitchPurple else EmeraldSuccess,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isCapstone) Icons.Default.WorkspacePremium else Icons.Default.CheckCircle,
                        contentDescription = "Success",
                        tint = if (isCapstone) GoldPrimary else EmeraldSuccess,
                        modifier = Modifier.size(64.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = if (isCapstone) "BOSS DEFEATED!" else "VICTORY ACHIEVED!",
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = FontFamily.Serif,
                        letterSpacing = 2.sp
                    ),
                    color = if (isCapstone) GlitchPurple else EmeraldSuccess,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = challenge?.title ?: "Challenge Completed",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextWhite,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(18.dp))

                // XP Reward Display
                Card(
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, GoldPrimary, RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "XP",
                            tint = GoldPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (isRewardDoubled) "+${earnedXp * 2} XP" else "+$earnedXp XP",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isRewardDoubled) EmeraldSuccess else GoldPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Lore / Success Message Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant)
                ) {
                    Text(
                        text = challenge?.successMessage ?: "The temple rejoices in your coding mastery!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextWhite,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp),
                        lineHeight = 22.sp
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Double XP Rewarded Ad Button (>= 48dp touch target, single-line label, explicit state handling)
                OutlinedButton(
                    onClick = {
                        HapticHelper.perform(haptic, settings.hapticsEnabled)
                        adUnavailableNotice = null
                        val activity = context.findActivity()
                        if (activity != null) {
                            isAdShowingOrWaiting = true
                            AdManager.showRewardedAd(
                                activity = activity,
                                onRewardEarned = { _, _ ->
                                    isRewardDoubled = true
                                    isAdShowingOrWaiting = false
                                    adUnavailableNotice = null
                                    if (rewardDoubleClaimed.compareAndSet(false, true)) {
                                        gameViewModel.addBonusXp(earnedXp)
                                    }
                                },
                                onDismissedOrFailed = {
                                    isAdShowingOrWaiting = false
                                },
                                onAdUnavailable = { reason ->
                                    adUnavailableNotice = reason
                                }
                            )
                        } else {
                            adUnavailableNotice = "Ad unavailable right now. Please try again."
                        }
                    },
                    enabled = !isRewardDoubled && !isLoadingAd && !isOffline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("double_xp_ad_button"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isRewardDoubled) EmeraldSuccess.copy(alpha = 0.16f) else DarkSurface.copy(alpha = 0.7f),
                        contentColor = GoldPrimary,
                        disabledContainerColor = when {
                            isRewardDoubled -> EmeraldSuccess.copy(alpha = 0.18f)
                            else -> DarkSurfaceVariant.copy(alpha = 0.5f)
                        },
                        disabledContentColor = when {
                            isRewardDoubled -> EmeraldSuccess
                            else -> TextMuted
                        }
                    ),
                    border = BorderStroke(
                        1.5.dp,
                        when {
                            isRewardDoubled -> EmeraldSuccess
                            isOffline || isLoadingAd -> TextMuted.copy(alpha = 0.45f)
                            else -> GoldPrimary
                        }
                    )
                ) {
                    when {
                        isLoadingAd -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = GoldPrimary
                            )
                        }
                        isRewardDoubled -> {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Reward Doubled",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        isOffline -> {
                            Icon(
                                imageVector = Icons.Default.CloudOff,
                                contentDescription = "Offline",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Default.CardGiftcard,
                                contentDescription = "Watch Ad for Double XP",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = rewardedLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!isRewardDoubled) {
                    adUnavailableNotice?.let { notice ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("double_xp_ad_notice")
                        )
                    }
                }

                // Minimum 12dp+ (16dp) vertical spacing between Ad CTA and Continue CTA
                Spacer(modifier = Modifier.height(16.dp))

                // Continue Button (triggers 90s cooldown-gated interstitial, skipped on Level 1)
                Button(
                    onClick = {
                        if (isContinuing) return@Button
                        isContinuing = true
                        HapticHelper.perform(haptic, settings.hapticsEnabled)
                        gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                        val activity = if (isInspectionMode) null else context.findActivity()
                        val challengeLevel = challenge?.level ?: 1
                        if (activity != null) {
                            AdManager.showInterstitialAdIfEligible(
                                activity = activity,
                                challengeLevel = challengeLevel
                            ) {
                                isContinuing = false
                                onContinue()
                            }
                        } else {
                            isContinuing = false
                            onContinue()
                        }
                    },
                    enabled = !isContinuing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 54.dp)
                        .testTag("continue_journey_button"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldPrimary,
                        contentColor = TextDark
                    ),
                    shape = RoundedCornerShape(14.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "CONTINUE JOURNEY",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Continue",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
