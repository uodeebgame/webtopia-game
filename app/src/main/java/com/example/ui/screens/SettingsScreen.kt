package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ads.AdManager
import com.example.ads.findActivity
import com.example.billing.BillingUiEvent
import com.example.data.cloud.CloudAuthManager
import com.example.data.cloud.CloudSyncStatus
import com.example.data.model.Currency
import com.example.data.model.GameDifficulty
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.theme.DarkBg
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NinjaCyan
import com.example.ui.theme.RubyError
import com.example.ui.theme.TextDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.util.HapticHelper
import com.example.ui.util.SoundType
import com.example.viewmodel.GameViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    gameViewModel: GameViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val isInspectionMode = LocalInspectionMode.current
    val haptic = LocalHapticFeedback.current
    val settings by gameViewModel.gameSettings.collectAsState()
    val playerProfile by gameViewModel.playerProfile.collectAsState()
    val isRestoringPurchases by gameViewModel.isRestoringPurchases.collectAsState()
    val cloudAccount by gameViewModel.cloudAccount.collectAsState()
    val cloudSyncStatus by gameViewModel.cloudSyncStatus.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var showResetDialog by remember { mutableStateOf(false) }
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }
    var isGoogleSignInLoading by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        gameViewModel.billingEvents.collect { event ->
            if (event is BillingUiEvent.RestoreResult) {
                snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    Scaffold(
        containerColor = DarkBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Game Settings",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextWhite
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            HapticHelper.perform(haptic, settings.hapticsEnabled)
                            gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                            onNavigateBack()
                        },
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextWhite
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DarkSurface
                )
            )
        }
    ) { innerPadding ->
        ResponsiveScreenContainer(
            modifier = Modifier.padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Audio & Haptics Settings
                Text(
                    text = "🔊 Sound & Haptics",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = GoldPrimary
                )

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Background Music
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.MusicNote,
                                    contentDescription = "Background Music",
                                    tint = GoldPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Temple Ambient Music",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TextWhite
                                    )
                                    Text(
                                        text = "Dynamic looping music inside Structure, Style & Logic temples",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                            }

                            Switch(
                                checked = settings.musicEnabled,
                                onCheckedChange = {
                                    HapticHelper.perform(haptic, settings.hapticsEnabled)
                                    gameViewModel.toggleMusic()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = TextDark,
                                    checkedTrackColor = GoldPrimary
                                ),
                                modifier = Modifier.testTag("music_switch")
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(DarkSurfaceVariant)
                        )

                        // Sound Effects
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.VolumeUp,
                                    contentDescription = "Sound Effects",
                                    tint = GoldPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Sound Effects (SFX)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TextWhite
                                    )
                                    Text(
                                        text = "Synthesized blade taps, victory fanfares & chimes",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                            }

                            Switch(
                                checked = settings.soundEnabled,
                                onCheckedChange = {
                                    HapticHelper.perform(haptic, settings.hapticsEnabled)
                                    gameViewModel.toggleSound()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = TextDark,
                                    checkedTrackColor = GoldPrimary
                                ),
                                modifier = Modifier.testTag("sound_switch")
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(DarkSurfaceVariant)
                        )

                        // Haptics Toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Vibration,
                                    contentDescription = "Haptic Feedback",
                                    tint = GoldPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Haptics & Tactile Feedback",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TextWhite
                                    )
                                    Text(
                                        text = "Subtle vibrations on button taps, submissions & victories",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                            }

                            Switch(
                                checked = settings.hapticsEnabled,
                                onCheckedChange = { enabled ->
                                    HapticHelper.perform(haptic, enabled)
                                    gameViewModel.toggleHaptics()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = TextDark,
                                    checkedTrackColor = GoldPrimary
                                ),
                                modifier = Modifier.testTag("haptics_switch")
                            )
                        }
                    }
                }

                // Accessibility & Display Settings
                Text(
                    text = "👓 Accessibility & Display",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = GoldPrimary
                )

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Large Text Mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.FormatSize,
                                    contentDescription = "Large Text Mode",
                                    tint = GoldPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Large Text Mode",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TextWhite
                                    )
                                    Text(
                                        text = "Scales up font sizes across instructions and scrolls for easy reading",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                            }

                            Switch(
                                checked = settings.largeFontMode,
                                onCheckedChange = {
                                    HapticHelper.perform(haptic, settings.hapticsEnabled)
                                    gameViewModel.toggleLargeFont(it)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = TextDark,
                                    checkedTrackColor = GoldPrimary
                                ),
                                modifier = Modifier.testTag("large_font_switch")
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(DarkSurfaceVariant)
                        )

                        // High Contrast Mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Contrast,
                                    contentDescription = "High Contrast Mode",
                                    tint = GoldPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "High Contrast Theme",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TextWhite
                                    )
                                    Text(
                                        text = "Deep pitch-black canvas with brightened text and high-visibility borders",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                            }

                            Switch(
                                checked = settings.highContrastMode,
                                onCheckedChange = {
                                    HapticHelper.perform(haptic, settings.hapticsEnabled)
                                    gameViewModel.toggleHighContrast(it)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = TextDark,
                                    checkedTrackColor = GoldPrimary
                                ),
                                modifier = Modifier.testTag("high_contrast_switch")
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(DarkSurfaceVariant)
                        )

                        // Line Numbers in Editor
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.FormatListNumbered,
                                    contentDescription = "Line Numbers",
                                    tint = GoldPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Code Line Numbers",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TextWhite
                                    )
                                    Text(
                                        text = "Show numbering gutter alongside code scrolls to track lines easily",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                            }

                            Switch(
                                checked = settings.showLineNumbers,
                                onCheckedChange = {
                                    HapticHelper.perform(haptic, settings.hapticsEnabled)
                                    gameViewModel.toggleLineNumbers(it)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = TextDark,
                                    checkedTrackColor = GoldPrimary
                                ),
                                modifier = Modifier.testTag("line_numbers_switch")
                            )
                        }
                    }
                }

                // Currency Setting
                Text(
                    text = "💱 Preferred Dojo Currency",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = GoldPrimary
                )

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Currency.values().forEach { cur ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        HapticHelper.perform(haptic, settings.hapticsEnabled)
                                        gameViewModel.setCurrency(cur)
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = settings.selectedCurrency == cur,
                                    onClick = {
                                        HapticHelper.perform(haptic, settings.hapticsEnabled)
                                        gameViewModel.setCurrency(cur)
                                    },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = GoldPrimary
                                    )
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${cur.name} (${cur.symbol})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (settings.selectedCurrency == cur) GoldPrimary else TextWhite,
                                    fontWeight = if (settings.selectedCurrency == cur) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                // Difficulty Setting
                Text(
                    text = "⚔️ Shinobi Difficulty",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = GoldPrimary
                )

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        GameDifficulty.entries.forEach { diff ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        HapticHelper.perform(haptic, settings.hapticsEnabled)
                                        gameViewModel.setDifficulty(diff)
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = settings.difficulty == diff,
                                    onClick = {
                                        HapticHelper.perform(haptic, settings.hapticsEnabled)
                                        gameViewModel.setDifficulty(diff)
                                    },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = GoldPrimary
                                    )
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = diff.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (settings.difficulty == diff) GoldPrimary else TextWhite,
                                    fontWeight = if (settings.difficulty == diff) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                // Privacy & Ad Preferences (UMP Trigger + Privacy Policy)
                Text(
                    text = "🛡️ Privacy & Ad Preferences",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = GoldPrimary
                )

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, NinjaCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Manage personalized ad consent via Google User Messaging Platform (UMP) or review how Webtopia stores local and optional cloud training progress.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )

                        Button(
                            onClick = {
                                HapticHelper.perform(haptic, settings.hapticsEnabled)
                                gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                                val activity = context.findActivity()
                                if (activity != null) {
                                    AdManager.showPrivacyOptionsForm(activity) { message ->
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(message)
                                        }
                                    }
                                } else {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Privacy preferences available on device.")
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("manage_privacy_preferences_button"),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NinjaCyan,
                                contentColor = TextDark
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PrivacyTip,
                                contentDescription = "Manage Privacy Preferences",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Manage Privacy / Ad Preferences",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                HapticHelper.perform(haptic, settings.hapticsEnabled)
                                gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                                showPrivacyPolicyDialog = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("privacy_policy_button"),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldPrimary)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Policy,
                                contentDescription = "Privacy Policy",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Privacy Policy",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Purchases & Ad-Free Entitlements
                Text(
                    text = "🛍️ Purchases & Ad-Free Status",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = GoldPrimary
                )

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(
                            1.dp,
                            if (playerProfile.effectiveAdFree) EmeraldSuccess.copy(alpha = 0.55f) else DarkSurfaceVariant,
                            RoundedCornerShape(14.dp)
                        ),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Entitlement Status",
                                tint = if (playerProfile.effectiveAdFree) EmeraldSuccess else TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (playerProfile.effectiveAdFree) {
                                    "Ad-Free Shield Active ✓ (Banners & Interstitials Disabled)"
                                } else {
                                    "Standard Plan (Ad-Supported) • Restore Google Play unlocks anytime"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (playerProfile.effectiveAdFree) EmeraldSuccess else TextMuted,
                                fontWeight = if (playerProfile.effectiveAdFree) FontWeight.Bold else FontWeight.Normal
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                HapticHelper.perform(haptic, settings.hapticsEnabled)
                                if (!isInspectionMode) {
                                    gameViewModel.restorePurchases()
                                }
                            },
                            enabled = !isRestoringPurchases,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_restore_purchases_button"),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, NinjaCyan.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = NinjaCyan)
                        ) {
                            if (isRestoringPurchases) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = NinjaCyan
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Restoring Purchases...",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Restore Purchases",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Restore Purchases",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Cloud Progress Sync (Google Sign-In + Firestore)
                Text(
                    text = "☁️ Cloud Progress Sync",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = GoldPrimary
                )

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(
                            1.dp,
                            if (cloudAccount != null) EmeraldSuccess.copy(alpha = 0.55f) else NinjaCyan.copy(alpha = 0.35f),
                            RoundedCornerShape(14.dp)
                        )
                        .testTag("cloud_sync_card"),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val activeAccount = cloudAccount
                        if (activeAccount == null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudOff,
                                    contentDescription = "Local Save Mode",
                                    tint = TextMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Progress saves automatically on this device. Sign in with Google to back up XP, levels, badges, and cosmetics to Cloud Firestore.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }

                            Button(
                                onClick = {
                                    HapticHelper.perform(haptic, settings.hapticsEnabled)
                                    gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                                    val activity = if (isInspectionMode) null else context.findActivity()
                                    if (activity == null) {
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar("Google Sign-In requires an active device screen.")
                                        }
                                        return@Button
                                    }
                                    isGoogleSignInLoading = true
                                    CloudAuthManager.onGoogleSignInClicked(
                                        activity = activity,
                                        scope = coroutineScope,
                                        onAuthSuccess = { uid ->
                                            isGoogleSignInLoading = false
                                            gameViewModel.syncCloudNow(uid)
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("Signed in with Google. Syncing Dojo progress...")
                                            }
                                        },
                                        onAuthCancelled = {
                                            isGoogleSignInLoading = false
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("Google Sign-In cancelled.")
                                            }
                                        },
                                        onAuthError = { message ->
                                            isGoogleSignInLoading = false
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar(message)
                                            }
                                        }
                                    )
                                },
                                enabled = !isGoogleSignInLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("google_sign_in_button"),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldPrimary,
                                    contentColor = TextDark
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                if (isGoogleSignInLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = TextDark
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Signing in...", fontWeight = FontWeight.Bold)
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.AccountCircle,
                                        contentDescription = "Sign in with Google",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Sign in with Google",
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = when (cloudSyncStatus) {
                                        is CloudSyncStatus.Synced -> Icons.Default.CloudDone
                                        is CloudSyncStatus.Syncing -> Icons.Default.CloudSync
                                        else -> Icons.Default.AccountCircle
                                    },
                                    contentDescription = "Cloud Account",
                                    tint = if (cloudSyncStatus is CloudSyncStatus.Error) RubyError else EmeraldSuccess,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeAccount.displayName?.takeIf { it.isNotBlank() }
                                            ?: activeAccount.email?.takeIf { it.isNotBlank() }
                                            ?: "Google Shinobi Account",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TextWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = when (val status = cloudSyncStatus) {
                                            CloudSyncStatus.Syncing -> "Syncing Dojo save with Cloud Firestore..."
                                            CloudSyncStatus.Synced -> "Cloud backup up to date ✓"
                                            is CloudSyncStatus.Error -> status.message
                                            CloudSyncStatus.SignedOut -> "Connected"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (cloudSyncStatus is CloudSyncStatus.Error) RubyError else EmeraldSuccess
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        HapticHelper.perform(haptic, settings.hapticsEnabled)
                                        gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                                        gameViewModel.syncCloudNow()
                                    },
                                    enabled = cloudSyncStatus != CloudSyncStatus.Syncing,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("cloud_sync_now_button"),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, NinjaCyan.copy(alpha = 0.7f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NinjaCyan)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudSync,
                                        contentDescription = "Sync Now",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sync Now", fontWeight = FontWeight.Bold, maxLines = 1)
                                }

                                OutlinedButton(
                                    onClick = {
                                        HapticHelper.perform(haptic, settings.hapticsEnabled)
                                        gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                                        CloudAuthManager.signOut(
                                            context = context,
                                            scope = coroutineScope,
                                            onSignOutComplete = {
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar("Signed out. Local save kept on device.")
                                                }
                                            }
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("google_sign_out_button"),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, RubyError.copy(alpha = 0.6f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RubyError)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = "Sign Out",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sign Out", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // Data & Progress
                Text(
                    text = "💾 Save Data",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = GoldPrimary
                )

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, RubyError.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Reset All Training Progress",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = RubyError
                        )
                        Text(
                            text = "Clears all unlocked levels, badges, and XP. This cannot be undone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = {
                                HapticHelper.perform(haptic, settings.hapticsEnabled)
                                showResetDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RubyError,
                                contentColor = TextWhite
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("reset_progress_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteForever,
                                contentDescription = "Reset",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reset Progress", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showPrivacyPolicyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyPolicyDialog = false },
            title = {
                Text("Webtopia Privacy Policy", color = GoldPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "• Unified Local & Cloud Progress Storage: Your XP, completed temple challenges, unlocked mastery badges, and display/audio preferences always save locally via Android Jetpack DataStore. When you sign in with Google, progress also syncs securely to your private Cloud Firestore profile.",
                        color = TextWhite,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Text(
                        text = "• Advertising & Consent (Google AdMob & UMP): Webtopia uses Google Mobile Ads to provide optional rewarded hints, 2x XP bonuses, adaptive banners, and cooldown-gated interstitials. You can review or withdraw ad personalization consent anytime via 'Manage Privacy / Ad Preferences'.",
                        color = TextMuted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Text(
                        text = "• Optional Sign-In & Store Purchases: Offline play requires no account. Google Play in-app unlocks restore automatically for your Google Play account via Google Play Billing.",
                        color = TextMuted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showPrivacyPolicyDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = TextDark),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Close", fontWeight = FontWeight.Bold)
                }
            },
            containerColor = DarkSurfaceVariant
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = {
                Text("Confirm Reset Progress", color = TextWhite, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Are you sure you want to reset all Webtopia progress? All temple cleansings and mastery badges will be erased.",
                    color = TextMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        gameViewModel.resetAllProgress()
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RubyError),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Yes, Reset")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel", color = TextWhite)
                }
            },
            containerColor = DarkSurfaceVariant
        )
    }
}
