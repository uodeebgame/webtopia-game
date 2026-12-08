package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.egyphs.webtopia.qrcmrm.R
import com.example.ads.AdConstants
import com.example.ads.AdLoadState
import com.example.ads.AdManager
import com.example.ads.findActivity
import com.example.data.model.Challenge
import com.example.data.model.TempleType
import com.example.data.model.ValidationResult
import com.example.data.util.LiveCheckSummary
import com.example.data.util.ValidationEngine
import com.example.ui.components.CodeEditor
import com.example.ui.components.CodingKeyboard
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.components.backspaceTextField
import com.example.ui.components.insertTextIntoTextField
import com.example.ui.theme.DarkBg
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlitchPurple
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NinjaCyan
import com.example.ui.theme.RubyError
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.util.HapticHelper
import com.example.ui.util.SoundManager
import com.example.ui.util.SoundType
import com.example.viewmodel.ChallengeViewModel
import com.example.viewmodel.GameViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChallengeScreen(
    challengeId: String,
    challengeViewModel: ChallengeViewModel,
    gameViewModel: GameViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToFeedback: (String, Int, Boolean) -> Unit,
    onNavigateToShop: () -> Unit = {}
) {
    val context = LocalContext.current
    val isInspectionMode = LocalInspectionMode.current
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(challengeId, isInspectionMode) {
        challengeViewModel.loadChallenge(challengeId)
        if (!isInspectionMode) {
            AdManager.refreshNetworkStatus(context)
            AdManager.ensureRewardedPreloaded(context.findActivity() ?: context)
        }
    }

    val challenge by challengeViewModel.currentChallenge.collectAsState()
    val userCode by challengeViewModel.userCode.collectAsState()
    val selectedOptionIndex by challengeViewModel.selectedOptionIndex.collectAsState()
    val hintRevealed by challengeViewModel.hintRevealed.collectAsState()
    val validationResult by challengeViewModel.validationResult.collectAsState()
    val earnedXp by challengeViewModel.earnedXp.collectAsState()
    val isFinished by challengeViewModel.isFinished.collectAsState()
    val isMeditating by challengeViewModel.isMeditating.collectAsState()
    val meditationCountdown by challengeViewModel.meditationCountdown.collectAsState()

    val settings by gameViewModel.gameSettings.collectAsState()
    val playerProfile by challengeViewModel.playerProfile.collectAsState()
    val rewardedAdState by AdManager.rewardedAdState.collectAsState()
    val isOnline by AdManager.isOnline.collectAsState()

    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showOutOfHintsDialog by remember { mutableStateOf(false) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var isHintAdWaiting by remember { mutableStateOf(false) }
    var dialogAdError by remember { mutableStateOf<String?>(null) }

    val isAnyDialogVisible = showResetConfirmDialog || showOutOfHintsDialog || isMeditating
    LaunchedEffect(isAnyDialogVisible) {
        SoundManager.setModalDialogVisible(context, isAnyDialogVisible)
    }
    DisposableEffect(Unit) {
        onDispose {
            SoundManager.setModalDialogVisible(context, false)
        }
    }

    LaunchedEffect(isHintAdWaiting) {
        if (isHintAdWaiting) {
            delay(AdConstants.AD_LOAD_TIMEOUT_MS + 2_000L)
            if (isHintAdWaiting) {
                isHintAdWaiting = false
                if (showOutOfHintsDialog) {
                    dialogAdError = "Sponsor video took too long to load. Please try again."
                } else {
                    snackbarHostState.showSnackbar("Sponsor video took too long to load. Please try again.")
                }
            }
        }
    }

    val isHintAdLoading = !isInspectionMode && (isHintAdWaiting || rewardedAdState == AdLoadState.LOADING)
    val isHintAdOffline = !isInspectionMode && (!isOnline || rewardedAdState == AdLoadState.OFFLINE)

    LaunchedEffect(isFinished) {
        if (isFinished && challenge != null) {
            onNavigateToFeedback(challengeId, earnedXp, challenge?.isCapstone == true)
        }
    }

    if (challenge == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBg),
            contentAlignment = Alignment.Center
        ) {
            Text("Loading challenge scrolls...", color = TextWhite)
        }
        return
    }

    val currentCh = challenge ?: return
    val temple = TempleType.fromId(currentCh.temple)
    val isCapstone = currentCh.isCapstone
    val isCodeModified = userCode != currentCh.initialCode

    var codeTextFieldValue by remember(currentCh.id) {
        mutableStateOf(TextFieldValue(text = userCode, selection = TextRange(userCode.length)))
    }

    LaunchedEffect(userCode) {
        if (codeTextFieldValue.text != userCode) {
            codeTextFieldValue = TextFieldValue(
                text = userCode,
                selection = TextRange(userCode.length)
            )
        }
    }

    var isEditorFocused by remember(currentCh.id) { mutableStateOf(false) }
    val isImeVisible = WindowInsets.isImeVisible
    val isTypingActive = isEditorFocused || isImeVisible
    var isPromptExpanded by remember(currentCh.id) { mutableStateOf(false) }

    LaunchedEffect(isTypingActive) {
        if (isTypingActive) {
            isPromptExpanded = false
        }
    }

    val liveSummary = remember(userCode, currentCh) {
        if (currentCh.isMultipleChoice) {
            LiveCheckSummary(
                isEmpty = selectedOptionIndex < 0,
                passedCount = if (selectedOptionIndex >= 0) 1 else 0,
                totalCount = 1,
                isReady = selectedOptionIndex >= 0
            )
        } else {
            ValidationEngine.getLiveCheckSummary(userCode, currentCh)
        }
    }

    val activeFailureResult = validationResult?.takeIf { !it.isSuccess }
    val activeErrorLine = activeFailureResult?.primaryErrorLine
    val activeErrorMessage = activeFailureResult?.ruleStatuses?.firstOrNull { !it.isPassed }?.feedback

    val requestSafeReset: () -> Unit = {
        HapticHelper.perform(haptic, settings.hapticsEnabled)
        gameViewModel.playSfx(SoundType.BUTTON_CLICK)
        if (isCodeModified) {
            showResetConfirmDialog = true
        }
    }

    val triggerHintClick: () -> Unit = {
        HapticHelper.perform(haptic, settings.hapticsEnabled)
        if (challengeViewModel.canRevealHint()) {
            challengeViewModel.revealHint(settings.soundEnabled)
        } else {
            dialogAdError = null
            showOutOfHintsDialog = true
        }
    }

    val triggerSubmitClick: () -> Unit = {
        HapticHelper.perform(haptic, settings.hapticsEnabled, HapticFeedbackType.LongPress)
        challengeViewModel.submitAnswer(settings)
    }

    val triggerRewardedHintClick: () -> Unit = {
        HapticHelper.perform(haptic, settings.hapticsEnabled)
        val activity = context.findActivity()
        if (activity != null) {
            isHintAdWaiting = true
            AdManager.showRewardedAd(
                activity = activity,
                onRewardEarned = { _, _ ->
                    isHintAdWaiting = false
                    challengeViewModel.rewardAdWatchedForHint()
                },
                onDismissedOrFailed = {
                    isHintAdWaiting = false
                },
                onAdUnavailable = { reason ->
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(reason)
                    }
                }
            )
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Ad unavailable right now. Please try again.")
            }
        }
    }

    Scaffold(
        containerColor = DarkBg,
        contentWindowInsets = WindowInsets.systemBars,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isCapstone) "⚔️ ${currentCh.title}" else currentCh.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isCapstone) GlitchPurple else TextWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isCapstone) "Capstone Boss Challenge" else "${currentCh.tier.replaceFirstChar { it.uppercase() }} • ${temple.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = temple.themeColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                            onNavigateBack()
                        },
                        modifier = Modifier.testTag("challenge_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextWhite
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            HapticHelper.perform(haptic, settings.hapticsEnabled)
                            gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                            gameViewModel.toggleMusic()
                        },
                        modifier = Modifier.testTag("challenge_music_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (settings.musicEnabled) Icons.Default.MusicNote else Icons.Default.MusicOff,
                            contentDescription = if (settings.musicEnabled) "Mute Temple Music" else "Unmute Temple Music",
                            tint = if (settings.musicEnabled) temple.themeColor else TextMuted
                        )
                    }

                    // Hint Scrolls Counter Pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(DarkSurfaceVariant)
                            .border(1.dp, GoldPrimary.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Lightbulb,
                                contentDescription = "Hint Scrolls",
                                tint = GoldPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (playerProfile.hasUnlimitedHints) "∞" else "${playerProfile.hintScrollsRemaining}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = GoldPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // XP Reward Pill
                    Box(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(GoldPrimary.copy(alpha = 0.2f))
                            .border(1.dp, GoldPrimary, RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "XP",
                                tint = GoldPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "+${currentCh.xpReward} XP",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = GoldPrimary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DarkSurface
                )
            )
        }
    ) { innerPadding ->
        ResponsiveScreenContainer(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            if (currentCh.isMultipleChoice) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isCapstone) {
                        BossEncounterBanner()
                    }

                    PinnedMissionScrollCard(
                        challenge = currentCh,
                        templeColor = temple.themeColor,
                        liveSummary = liveSummary,
                        isExpanded = isPromptExpanded,
                        isMultipleChoice = true,
                        onToggleExpand = { isPromptExpanded = !isPromptExpanded }
                    )

                    Text(
                        text = "Choose the correct technique:",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextWhite
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        currentCh.options.forEachIndexed { index, option ->
                            val isSelected = selectedOptionIndex == index
                            val optionLetter = ('A' + index).toString()

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 54.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        1.dp,
                                        if (isSelected) GoldPrimary else DarkSurfaceVariant,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                                        challengeViewModel.selectOption(index)
                                    }
                                    .testTag("option_choice_$index"),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) GoldPrimary.copy(alpha = 0.15f) else DarkSurface
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) GoldPrimary else DarkSurfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = optionLetter,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) DarkBg else TextWhite,
                                            fontSize = 14.sp
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Text(
                                        text = option.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isSelected) GoldPrimary else TextWhite,
                                        modifier = Modifier.weight(1f)
                                    )

                                    Icon(
                                        imageVector = if (isSelected) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (isSelected) GoldPrimary else TextMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    HintRevealCard(
                        visible = hintRevealed,
                        hintText = currentCh.hint
                    )

                    activeFailureResult?.let { result ->
                        ValidationFeedbackCard(result = result)
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HintActionButton(
                            hintRevealed = hintRevealed,
                            hasUnlimitedHints = playerProfile.hasUnlimitedHints,
                            hintScrollsRemaining = playerProfile.hintScrollsRemaining,
                            onClick = triggerHintClick,
                            modifier = Modifier.weight(0.42f)
                        )
                        SubmitActionButton(
                            isCapstone = isCapstone,
                            templeColor = temple.themeColor,
                            onClick = triggerSubmitClick,
                            modifier = Modifier.weight(0.58f)
                        )
                    }

                    if (!hintRevealed && !playerProfile.hasUnlimitedHints) {
                        RewardedHintAdButton(
                            isHintAdLoading = isHintAdLoading,
                            isHintAdOffline = isHintAdOffline,
                            onClick = triggerRewardedHintClick
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            } else {
                // Coding Challenge Layout:
                // 1) Single scrollable workspace containing Mission Scroll, CodingKeyboard,
                //    optional Paste Starter Code helper, CodeEditor, Hints, and Validation Feedback
                // 2) Single compact pinned bottom action bar (Hint, Reset, Submit) above IME
                val workspaceScrollState = rememberScrollState()
                val isFixErrorScroll = currentCh.initialCode.isNotBlank() &&
                    (currentCh.type == "fix_error" || currentCh.type == "debugging" || currentCh.errorType != null)

                Column(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(workspaceScrollState)
                            .padding(
                                horizontal = 16.dp,
                                vertical = if (isImeVisible) 8.dp else 10.dp
                            ),
                        verticalArrangement = Arrangement.spacedBy(if (isImeVisible) 8.dp else 10.dp)
                    ) {
                        PinnedMissionScrollCard(
                            challenge = currentCh,
                            templeColor = temple.themeColor,
                            liveSummary = liveSummary,
                            isExpanded = isPromptExpanded,
                            isMultipleChoice = false,
                            onToggleExpand = { isPromptExpanded = !isPromptExpanded },
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (isCapstone && !isTypingActive) {
                            BossEncounterBanner()
                        }

                        CodingKeyboard(
                            templeId = currentCh.temple,
                            onInsertText = { textToInsert, cursorOffset ->
                                gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                                val updated = insertTextIntoTextField(codeTextFieldValue, textToInsert, cursorOffset)
                                codeTextFieldValue = updated
                                challengeViewModel.updateCode(updated.text)
                            },
                            onBackspace = {
                                gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                                val updated = backspaceTextField(codeTextFieldValue)
                                codeTextFieldValue = updated
                                challengeViewModel.updateCode(updated.text)
                            },
                            onIndent = {
                                gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                                val updated = insertTextIntoTextField(codeTextFieldValue, "  ", 2)
                                codeTextFieldValue = updated
                                challengeViewModel.updateCode(updated.text)
                            },
                            accentColor = temple.themeColor,
                            isCompactMode = isImeVisible,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (isFixErrorScroll) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        HapticHelper.perform(haptic, settings.hapticsEnabled)
                                        gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                                        val starter = currentCh.initialCode
                                        codeTextFieldValue = TextFieldValue(
                                            text = starter,
                                            selection = TextRange(starter.length)
                                        )
                                        challengeViewModel.updateCode(starter)
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 40.dp)
                                        .testTag("paste_starter_code_button"),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, temple.themeColor.copy(alpha = 0.6f)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = temple.themeColor
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Paste starter code",
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Paste starter code",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        CodeEditor(
                            textFieldValue = codeTextFieldValue,
                            onTextFieldValueChange = { newValue ->
                                codeTextFieldValue = newValue
                                challengeViewModel.updateCode(newValue.text)
                            },
                            onReset = requestSafeReset,
                            showLineNumbers = settings.showLineNumbers,
                            themeId = playerProfile.equippedThemeId,
                            largeFontMode = settings.largeFontMode,
                            highContrastMode = settings.highContrastMode,
                            errorLine = activeErrorLine,
                            errorMessage = activeErrorMessage,
                            isResetEnabled = isCodeModified,
                            onFocusChanged = { focused -> isEditorFocused = focused }
                        )

                        HintRevealCard(
                            visible = hintRevealed,
                            hintText = currentCh.hint
                        )

                        activeFailureResult?.let { result ->
                            ValidationFeedbackCard(result = result)
                        }

                        if (!hintRevealed && !playerProfile.hasUnlimitedHints) {
                            RewardedHintAdButton(
                                isHintAdLoading = isHintAdLoading,
                                isHintAdOffline = isHintAdOffline,
                                onClick = triggerRewardedHintClick
                            )
                        }
                    }

                    // Compact Pinned Bottom Controls Bar (min 48.dp touch targets, stays visible above IME)
                    Surface(
                        color = DarkSurface,
                        tonalElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, DarkSurfaceVariant.copy(alpha = 0.6f))
                                .padding(
                                    horizontal = 16.dp,
                                    vertical = if (isImeVisible) 8.dp else 10.dp
                                ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HintActionButton(
                                hintRevealed = hintRevealed,
                                hasUnlimitedHints = playerProfile.hasUnlimitedHints,
                                hintScrollsRemaining = playerProfile.hintScrollsRemaining,
                                onClick = triggerHintClick,
                                modifier = Modifier.weight(0.32f)
                            )

                            OutlinedButton(
                                onClick = requestSafeReset,
                                enabled = isCodeModified,
                                modifier = Modifier
                                    .weight(0.28f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("safe_reset_button"),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = RubyError,
                                    disabledContentColor = TextMuted.copy(alpha = 0.5f)
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (isCodeModified) RubyError.copy(alpha = 0.7f) else DarkSurfaceVariant
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Reset Code",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Reset",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            SubmitActionButton(
                                isCapstone = isCapstone,
                                templeColor = temple.themeColor,
                                onClick = triggerSubmitClick,
                                modifier = Modifier.weight(0.40f)
                            )
                        }
                    }
                }
            }
        }
    }

    // Safe Reset Confirmation Dialog
    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = {
                Text(
                    text = "Reset Code Scroll?",
                    color = GoldPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Text(
                    text = "Restore the starter code template? Your current code edits will be cleared.",
                    color = TextWhite,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirmDialog = false
                        challengeViewModel.resetCode()
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("confirm_reset_code_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RubyError,
                        contentColor = TextWhite
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Reset Code", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showResetConfirmDialog = false },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("cancel_reset_code_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DarkSurfaceVariant)
                ) {
                    Text("Keep Editing", color = TextWhite)
                }
            },
            containerColor = DarkSurface,
            shape = RoundedCornerShape(16.dp)
        )
    }

    // Out of Hints / Sensei Meditation Dialog
    if (showOutOfHintsDialog) {
        AlertDialog(
            onDismissRequest = {
                dialogAdError = null
                showOutOfHintsDialog = false
            },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "🧘", fontSize = 24.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Need More Hint Scrolls?",
                        color = GoldPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
            },
            text = {
                Column {
                    Text(
                        text = "You've depleted your current hint scrolls. You can replenish them through peaceful meditation with Sensei or visit the Dojo Shop.",
                        color = TextWhite,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "• Watch Video Ad: Instant +2 Hint Scrolls & Reveal Hint\n• Sensei Meditation (15s zen): +2 Free Hint Scrolls\n• Dojo Shop: Unlimited Hint Passes & Boosts",
                        color = TextMuted,
                        fontSize = 12.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            dialogAdError = null
                            val activity = context.findActivity()
                            if (activity != null) {
                                isHintAdWaiting = true
                                AdManager.showRewardedAd(
                                    activity = activity,
                                    onRewardEarned = { _, _ ->
                                        isHintAdWaiting = false
                                        dialogAdError = null
                                        challengeViewModel.rewardAdWatchedForHint()
                                        showOutOfHintsDialog = false
                                    },
                                    onDismissedOrFailed = {
                                        isHintAdWaiting = false
                                    },
                                    onAdUnavailable = { reason ->
                                        dialogAdError = reason
                                    }
                                )
                            } else {
                                dialogAdError = "Ad unavailable right now. Please try again."
                            }
                        },
                        enabled = !isHintAdLoading && !isHintAdOffline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("watch_ad_hint_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldPrimary,
                            contentColor = DarkBg
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isHintAdOffline) Icons.Default.CloudOff else Icons.Default.PlayArrow,
                                contentDescription = "Watch Ad",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    isHintAdLoading -> "LOADING AD..."
                                    isHintAdOffline -> "AD UNAVAILABLE OFFLINE"
                                    else -> "WATCH AD (+2 SCROLLS & REVEAL)"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    dialogAdError?.let { errorNotice ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = errorNotice,
                            color = RubyError,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.testTag("hint_dialog_ad_error")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showOutOfHintsDialog = false
                        challengeViewModel.startSenseiMeditation()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = DarkBg),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Meditate (15s)", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showOutOfHintsDialog = false
                        onNavigateToShop()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.ShoppingCart,
                            contentDescription = "Shop",
                            tint = NinjaCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Dojo Shop", color = NinjaCyan)
                    }
                }
            },
            containerColor = DarkSurface,
            shape = RoundedCornerShape(16.dp)
        )
    }

    // Sensei Active Meditation Overlay (Rewarded 15s Timer Simulation)
    if (isMeditating) {
        AlertDialog(
            onDismissRequest = { /* Non-dismissible while meditating */ },
            title = {
                Text(
                    text = "🧘 Sensei's Meditation Scroll",
                    color = GoldPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .clip(CircleShape)
                            .background(GoldPrimary.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            progress = { (15 - meditationCountdown) / 15f },
                            modifier = Modifier.size(90.dp),
                            color = GoldPrimary,
                            strokeWidth = 6.dp
                        )
                        Text(
                            text = "${meditationCountdown}s",
                            color = GoldPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "\"Focus your breath, Shinobi. Even the deepest digital anomalies yield to quiet persistence.\"",
                        color = TextWhite,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Reward upon completion: +2 Hint Scrolls",
                        color = EmeraldSuccess,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { challengeViewModel.cancelMeditation() }
                ) {
                    Text("Cancel", color = TextMuted)
                }
            },
            containerColor = DarkSurface,
            shape = RoundedCornerShape(16.dp)
        )
    }
}

@Composable
private fun PinnedMissionScrollCard(
    challenge: Challenge,
    templeColor: Color,
    liveSummary: LiveCheckSummary,
    isExpanded: Boolean,
    isMultipleChoice: Boolean,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val remaining = (liveSummary.totalCount - liveSummary.passedCount).coerceAtLeast(0)
    val statusText = when {
        isMultipleChoice -> if (liveSummary.isReady) "Selected ✓" else "Pick 1"
        liveSummary.isReady -> "Ready ✓"
        liveSummary.isEmpty -> "0/${liveSummary.totalCount} checks"
        else -> "$remaining check${if (remaining == 1) "" else "s"} left"
    }
    val statusColor = when {
        liveSummary.isReady -> EmeraldSuccess
        liveSummary.isEmpty -> TextMuted
        else -> GoldPrimary
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, templeColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .testTag("pinned_mission_scroll"),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isMultipleChoice) "🎯 Ninja Quiz Prompt" else "📜 Mission Scroll",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = templeColor
                )

                challenge.errorType?.let { err ->
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(RubyError.copy(alpha = 0.2f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Bug: $err",
                            color = RubyError,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Compact live status indicator
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(statusColor.copy(alpha = 0.16f))
                        .border(1.dp, statusColor.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                        .testTag("live_checks_badge")
                ) {
                    Text(
                        text = statusText,
                        color = statusColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                // Expand / Collapse button (min 48.dp touch target)
                if (!isMultipleChoice) {
                    IconButton(
                        onClick = onToggleExpand,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("toggle_prompt_expand_button")
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isExpanded) "Collapse Mission Scroll" else "Expand Mission Scroll",
                            tint = templeColor
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(8.dp))
                }
            }

            Text(
                text = challenge.displayPrompt,
                style = MaterialTheme.typography.bodyMedium,
                color = TextWhite,
                lineHeight = 19.sp,
                maxLines = if (isExpanded || isMultipleChoice) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 8.dp)
            )

            AnimatedVisibility(visible = (isExpanded || isMultipleChoice) && challenge.requirements.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Requirements:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = GoldPrimary
                    )
                    challenge.requirements.forEach { req ->
                        Text(
                            text = "• $req",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BossEncounterBanner() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.5.dp, GlitchPurple, RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(GlitchPurple.copy(alpha = 0.25f), DarkSurface)
                    )
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.dark_bug_boss),
                contentDescription = "Dark Bug Boss",
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, GlitchPurple, CircleShape)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = "THE DARK BUG APEX DUEL",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = GlitchPurple
                )
                Text(
                    text = "Neutralize the corruption loop to free the temple and earn the master badge!",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextWhite
                )
            }
        }
    }
}

@Composable
private fun HintRevealCard(
    visible: Boolean,
    hintText: String
) {
    AnimatedVisibility(visible = visible) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, GoldPrimary.copy(alpha = 0.8f), RoundedCornerShape(12.dp)),
            colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.Lightbulb,
                    contentDescription = "Hint",
                    tint = GoldPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Sensei's Hint",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = GoldPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = hintText.ifBlank { "Read the requirements carefully and check syntax." },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextWhite,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ValidationFeedbackCard(result: ValidationResult) {
    val orderedRules = remember(result) {
        val failed = result.ruleStatuses.filter { !it.isPassed }
        val passed = result.ruleStatuses.filter { it.isPassed }
        failed + passed
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, RubyError, RoundedCornerShape(12.dp))
            .testTag("validation_error_card"),
        colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Error,
                    contentDescription = "Error",
                    tint = RubyError,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Check Needed",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = RubyError,
                    modifier = Modifier.weight(1f)
                )
                result.primaryErrorLine?.let { lineNum ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(RubyError.copy(alpha = 0.22f))
                            .border(1.dp, RubyError.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Line $lineNum",
                            color = RubyError,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = result.generalFeedback,
                style = MaterialTheme.typography.bodySmall,
                color = TextWhite,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))

            orderedRules.forEach { status ->
                Row(
                    modifier = Modifier.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (status.isPassed) Icons.Default.CheckCircle else Icons.Default.Close,
                        contentDescription = null,
                        tint = if (status.isPassed) EmeraldSuccess else RubyError,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    if (!status.isPassed && status.errorLine != null) {
                        Text(
                            text = "L${status.errorLine}",
                            color = RubyError,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                    Text(
                        text = status.feedback,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (status.isPassed) EmeraldSuccess else TextWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun HintActionButton(
    hintRevealed: Boolean,
    hasUnlimitedHints: Boolean,
    hintScrollsRemaining: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag("hint_button"),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldPrimary),
        border = BorderStroke(1.5.dp, GoldPrimary)
    ) {
        Icon(
            imageVector = Icons.Default.Lightbulb,
            contentDescription = "Hint",
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = if (hintRevealed) "Hint" else "Hint (${if (hasUnlimitedHints) "∞" else hintScrollsRemaining})",
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SubmitActionButton(
    isCapstone: Boolean,
    templeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag("submit_solution_button"),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isCapstone) GlitchPurple else templeColor,
            contentColor = TextWhite
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
    ) {
        Icon(
            imageVector = if (isCapstone) Icons.Default.Whatshot else Icons.Default.Send,
            contentDescription = "Submit",
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (isCapstone) "DEFEAT BOSS" else "SUBMIT",
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RewardedHintAdButton(
    isHintAdLoading: Boolean,
    isHintAdOffline: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hintAdLabel = when {
        isHintAdLoading -> "LOADING AD..."
        isHintAdOffline -> "AD UNAVAILABLE OFFLINE"
        else -> "NEED A HINT? WATCH AD"
    }

    OutlinedButton(
        onClick = onClick,
        enabled = !isHintAdLoading && !isHintAdOffline,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .testTag("gameplay_rewarded_hint_button"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = NinjaCyan,
            disabledContentColor = TextMuted
        ),
        border = BorderStroke(
            1.dp,
            if (isHintAdLoading || isHintAdOffline) TextMuted.copy(alpha = 0.4f) else NinjaCyan.copy(alpha = 0.7f)
        )
    ) {
        when {
            isHintAdLoading -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = NinjaCyan
                )
            }
            isHintAdOffline -> {
                Icon(
                    imageVector = Icons.Default.CloudOff,
                    contentDescription = "Offline",
                    modifier = Modifier.size(16.dp)
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Watch Ad for Hint",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = hintAdLabel,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
