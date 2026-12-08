package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ads.AdConstants
import com.example.ads.AdLoadState
import com.example.ads.AdManager
import com.example.ads.BannerAdView
import com.example.ads.NativeAdCard
import com.example.ads.findActivity
import com.example.billing.BillingCatalog
import com.example.billing.BillingConnectionState
import com.example.billing.BillingIssueType
import com.example.billing.BillingUiEvent
import com.example.data.model.Currency
import com.example.data.model.ShopCategory
import com.example.data.model.ShopItem
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.theme.DarkBg
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldSecondary
import com.example.ui.theme.NinjaCyan
import com.example.ui.theme.NinjaPurple
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.util.SoundType
import com.example.viewmodel.GameViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DojoShopScreen(
    gameViewModel: GameViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val isInspectionMode = LocalInspectionMode.current
    val playerProfile by gameViewModel.playerProfile.collectAsState()
    val gameSettings by gameViewModel.gameSettings.collectAsState()
    val rewardedAdState by AdManager.rewardedAdState.collectAsState()
    val isOnline by AdManager.isOnline.collectAsState()
    val billingConnectionState by gameViewModel.billingConnectionState.collectAsState()
    val billingDiagnostic by gameViewModel.billingDiagnostic.collectAsState()
    val liveOwnedPlayProductIds by gameViewModel.liveOwnedPlayProductIds.collectAsState()
    val storeProductPrices by gameViewModel.storeProductPrices.collectAsState()
    val pendingProductIds by gameViewModel.pendingProductIds.collectAsState()
    val activePurchasingProductId by gameViewModel.activePurchasingProductId.collectAsState()
    val isRestoringPurchases by gameViewModel.isRestoringPurchases.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(isInspectionMode) {
        if (!isInspectionMode) {
            AdManager.refreshNetworkStatus(context)
            AdManager.ensureRewardedPreloaded(context.findActivity() ?: context)
            gameViewModel.refreshStoreCatalog()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            gameViewModel.clearShopTransientState()
        }
    }

    LaunchedEffect(Unit) {
        gameViewModel.billingEvents.collect { event ->
            when (event) {
                is BillingUiEvent.PurchaseSuccess -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is BillingUiEvent.PurchasePending -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is BillingUiEvent.PurchaseCanceled -> {
                    snackbarHostState.showSnackbar("Purchase canceled.")
                }
                is BillingUiEvent.PurchaseError -> {
                    if (event.canRetry) {
                        val result = snackbarHostState.showSnackbar(
                            message = event.message,
                            actionLabel = "Retry",
                            duration = SnackbarDuration.Long
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            gameViewModel.retryBillingConnection()
                        }
                    } else {
                        snackbarHostState.showSnackbar(
                            message = event.message,
                            duration = SnackbarDuration.Long
                        )
                    }
                }
                is BillingUiEvent.RestoreResult -> {
                    if (!event.isSuccess && event.canRetry) {
                        val result = snackbarHostState.showSnackbar(
                            message = event.message,
                            actionLabel = "Retry",
                            duration = SnackbarDuration.Long
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            gameViewModel.retryBillingConnection()
                        }
                    } else {
                        snackbarHostState.showSnackbar(event.message)
                    }
                }
            }
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var currencyMenuExpanded by remember { mutableStateOf(false) }
    var isClaimAdWaiting by remember { mutableStateOf(false) }
    var sponsorAdNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(rewardedAdState, isOnline) {
        when {
            !isOnline || rewardedAdState == AdLoadState.OFFLINE -> {
                isClaimAdWaiting = false
            }
            rewardedAdState == AdLoadState.READY -> {
                sponsorAdNotice = null
            }
            rewardedAdState == AdLoadState.FAILED -> {
                isClaimAdWaiting = false
                sponsorAdNotice = "No sponsor clip available right now."
            }
        }
    }

    LaunchedEffect(isClaimAdWaiting) {
        if (isClaimAdWaiting) {
            delay(AdConstants.AD_LOAD_TIMEOUT_MS + 2_000L)
            if (isClaimAdWaiting) {
                isClaimAdWaiting = false
                sponsorAdNotice = "No sponsor clip available right now."
                snackbarHostState.showSnackbar("No sponsor clip available right now.")
            }
        }
    }

    val isClaimAdOffline = !isInspectionMode && (!isOnline || rewardedAdState == AdLoadState.OFFLINE)
    val isClaimAdLoading = !isInspectionMode && !isClaimAdOffline &&
        (isClaimAdWaiting || rewardedAdState == AdLoadState.LOADING || rewardedAdState == AdLoadState.IDLE)
    val isClaimAdFailed = !isInspectionMode && !isClaimAdOffline && !isClaimAdLoading &&
        rewardedAdState == AdLoadState.FAILED

    val categories = ShopCategory.values()
    val currentCategory = categories[selectedTab]
    val filteredItems = gameViewModel.shopCatalogItems.filter { it.category == currentCategory }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "🥋 Dojo Shop",
                            color = GoldPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                            onNavigateBack()
                        },
                        modifier = Modifier.testTag("shop_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Menu",
                            tint = GoldPrimary
                        )
                    }
                },
                actions = {
                    // Currency Selector Pill
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(DarkSurface)
                                .border(1.dp, GoldPrimary.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                                .clickable { currencyMenuExpanded = true }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "💱 ${gameSettings.selectedCurrency.name}",
                                color = GoldPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        DropdownMenu(
                            expanded = currencyMenuExpanded,
                            onDismissRequest = { currencyMenuExpanded = false },
                            modifier = Modifier.background(DarkSurface)
                        ) {
                            Currency.values().forEach { currency ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "${currency.name} (${currency.symbol})",
                                            color = if (currency == gameSettings.selectedCurrency) GoldPrimary else TextPrimary
                                        )
                                    },
                                    onClick = {
                                        gameViewModel.setCurrency(currency)
                                        currencyMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DarkBg
                )
            )
        },
        bottomBar = {
            BannerAdView(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = DarkBg
    ) { paddingValues ->
        ResponsiveScreenContainer(
            modifier = Modifier.padding(paddingValues)
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
            // Sensei Banner
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(GoldPrimary, NinjaPurple)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "🥋", fontSize = 22.sp)
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Webtopia Secret Dojo",
                            color = GoldPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = when {
                                playerProfile.isMasterTrainer ->
                                    "✨ Master Trainer active: Unlimited hints, +50% XP & Ad-Free!"
                                playerProfile.effectiveAdFree ->
                                    "🛡️ Ad-Free Shield active! Unlock mastery modules, skins & themes."
                                else ->
                                    "Unlock mastery modules, legendary shinobi skins & scroll themes."
                            },
                            color = TextMuted,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                        if (!isInspectionMode && storeProductPrices.isEmpty() &&
                            billingConnectionState == BillingConnectionState.CONNECTING
                        ) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Loading local prices from Google Play...",
                                color = GoldSecondary,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = !isInspectionMode &&
                    billingDiagnostic.type != BillingIssueType.NONE &&
                    billingDiagnostic.message.isNotBlank(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("shop_billing_diagnostic_card"),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (billingDiagnostic.canRetry) NinjaCyan.copy(alpha = 0.55f) else GoldSecondary.copy(alpha = 0.45f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = billingDiagnostic.message,
                            color = TextMuted,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            modifier = Modifier.weight(1f)
                        )
                        if (billingDiagnostic.canRetry) {
                            OutlinedButton(
                                onClick = { gameViewModel.retryBillingConnection() },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("shop_billing_retry_button"),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, NinjaCyan),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = NinjaCyan)
                            ) {
                                Text(
                                    text = "Retry",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Category Tab Row with subtle edge fade & scroll affordance
            Box(
                modifier = Modifier.fillMaxWidth()
            ) {
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = DarkBg,
                    contentColor = GoldPrimary,
                    edgePadding = 12.dp,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = GoldPrimary
                        )
                    }
                ) {
                    categories.forEachIndexed { index, category ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = {
                                gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                                selectedTab = index
                            },
                            text = {
                                Text(
                                    text = category.displayName,
                                    fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedTab == index) GoldPrimary else TextMuted,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }

                if (selectedTab > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(20.dp)
                            .height(44.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(DarkBg, Color.Transparent)
                                )
                            )
                    )
                }

                if (selectedTab < categories.lastIndex) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(34.dp)
                            .height(44.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, DarkBg.copy(alpha = 0.92f), DarkBg)
                                )
                            )
                            .clickable {
                                gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                                selectedTab = (selectedTab + 1).coerceAtMost(categories.lastIndex)
                            }
                            .testTag("shop_tabs_scroll_hint"),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Scroll tabs right",
                            tint = GoldPrimary,
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .size(18.dp)
                        )
                    }
                }
            }

            // Items List
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
                    .testTag("shop_item_list"),
                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Daily Rewarded Ad Bonus Card
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, GoldPrimary.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                            .testTag("shop_daily_ad_reward_card"),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Watch Ad",
                                        tint = GoldPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "FREE SPONSOR BONUS",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = GoldPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Watch a sponsor clip for +2 Hint Scrolls & +50 Dojo XP",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }

                            Button(
                                onClick = {
                                    sponsorAdNotice = null
                                    val activity = context.findActivity()
                                    if (isClaimAdFailed) {
                                        isClaimAdWaiting = true
                                        AdManager.ensureRewardedPreloaded(activity ?: context)
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar("No sponsor clip available right now.")
                                        }
                                    } else if (activity != null) {
                                        val rewardGranted = AtomicBoolean(false)
                                        isClaimAdWaiting = true
                                        AdManager.showRewardedAd(
                                            activity = activity,
                                            onRewardEarned = { _, _ ->
                                                if (rewardGranted.compareAndSet(false, true)) {
                                                    isClaimAdWaiting = false
                                                    sponsorAdNotice = null
                                                    gameViewModel.addHintScrolls(2)
                                                    gameViewModel.addBonusXp(50)
                                                    coroutineScope.launch {
                                                        snackbarHostState.showSnackbar("Dojo sponsor reward granted: +2 Scrolls & +50 XP!")
                                                    }
                                                }
                                            },
                                            onDismissedOrFailed = {
                                                isClaimAdWaiting = false
                                            },
                                            onAdUnavailable = { reason ->
                                                isClaimAdWaiting = false
                                                sponsorAdNotice = reason
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar(reason)
                                                }
                                            }
                                        )
                                    } else {
                                        sponsorAdNotice = "No sponsor clip available right now."
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar("No sponsor clip available right now.")
                                        }
                                    }
                                },
                                enabled = !isClaimAdLoading && !isClaimAdOffline,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isClaimAdFailed) DarkSurface else GoldPrimary,
                                    contentColor = if (isClaimAdFailed) GoldPrimary else DarkBg,
                                    disabledContainerColor = GoldPrimary.copy(alpha = 0.25f),
                                    disabledContentColor = TextMuted
                                ),
                                border = if (isClaimAdFailed) {
                                    androidx.compose.foundation.BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.55f))
                                } else {
                                    null
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("claim_ad_reward_button")
                            ) {
                                when {
                                    isClaimAdLoading -> {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = GoldPrimary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    isClaimAdOffline -> {
                                        Icon(
                                            imageVector = Icons.Default.CloudOff,
                                            contentDescription = "Offline",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    isClaimAdFailed -> {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Retry Sponsor Clip",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    else -> {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Watch Ad",
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                }
                                Text(
                                    text = when {
                                        isClaimAdLoading -> "LOADING AD..."
                                        isClaimAdOffline -> "AD UNAVAILABLE OFFLINE"
                                        isClaimAdFailed -> "RETRY SPONSOR CLIP"
                                        else -> "CLAIM"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            val statusNotice = when {
                                isClaimAdOffline -> "No sponsor clip available right now."
                                isClaimAdFailed -> sponsorAdNotice ?: "No sponsor clip available right now."
                                else -> sponsorAdNotice
                            }
                            if (!statusNotice.isNullOrBlank()) {
                                Text(
                                    text = statusNotice,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GoldSecondary,
                                    fontSize = 11.sp,
                                    modifier = Modifier.testTag("sponsor_clip_status_text")
                                )
                            }
                        }
                    }
                }

                items(filteredItems, key = { it.id }) { item ->
                    val isOwned = BillingCatalog.isItemOwned(
                        itemId = item.id,
                        profilePurchasedIds = playerProfile.purchasedItemIds,
                        livePlayOwnedIds = liveOwnedPlayProductIds,
                        isMasterTrainer = playerProfile.isMasterTrainer,
                        isAdFree = playerProfile.effectiveAdFree
                    )
                    val isEquipped = (item.id == playerProfile.equippedSkinId) || (item.id == playerProfile.equippedThemeId)
                    val displayPrice = gameViewModel.getDisplayPrice(item, storeProductPrices, isInspectionMode)
                    val isPending = pendingProductIds.contains(item.id)
                    val isPurchasing = activePurchasingProductId == item.id

                    ShopItemCard(
                        item = item,
                        priceText = displayPrice.text,
                        isPurchased = isOwned,
                        isEquipped = isEquipped,
                        isPending = isPending,
                        isPurchasing = isPurchasing,
                        onAction = {
                            if (isOwned) {
                                if (item.category == ShopCategory.KAI_SKIN) {
                                    gameViewModel.equipSkin(item.id)
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Equipped ${item.title}!")
                                    }
                                } else if (item.category == ShopCategory.EDITOR_THEME) {
                                    gameViewModel.equipTheme(item.id)
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Equipped ${item.title}!")
                                    }
                                }
                            } else {
                                val activity = if (isInspectionMode) null else context.findActivity()
                                if (activity != null) {
                                    gameViewModel.launchBillingPurchase(activity, item)
                                } else {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            "Preview mode: test real purchases on a Play-enabled Android device via Internal Testing."
                                        )
                                    }
                                }
                            }
                        }
                    )
                }

                // Native Ad Card
                item {
                    NativeAdCard(modifier = Modifier.padding(vertical = 4.dp))
                }

                // Restore Purchases Button
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            if (!isInspectionMode) {
                                gameViewModel.restorePurchases()
                            } else {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        "Restore Purchases requires a Google Play-enabled device."
                                    )
                                }
                            }
                        },
                        enabled = !isRestoringPurchases,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("restore_purchases_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = NinjaCyan
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NinjaCyan.copy(alpha = 0.5f))
                    ) {
                        if (isRestoringPurchases) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = NinjaCyan
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Restoring Purchases...", fontSize = 13.sp, maxLines = 1)
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Restore Purchases",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Restore Purchases", fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun ShopItemCard(
    item: ShopItem,
    priceText: String,
    isPurchased: Boolean,
    isEquipped: Boolean,
    isPending: Boolean = false,
    isPurchasing: Boolean = false,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shop_card_${item.id}"),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isEquipped) GoldPrimary else DarkSurface.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.title,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        item.badgeTag?.let { tag ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        when (tag) {
                                            "NEW DLC" -> NinjaPurple
                                            "LEGENDARY" -> GoldPrimary
                                            "BEST VALUE" -> GoldSecondary
                                            "RETRO" -> NinjaCyan
                                            else -> DarkBg
                                        }
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = tag,
                                    color = if (tag == "LEGENDARY" || tag == "BEST VALUE") DarkBg else Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Text(
                        text = item.subtitle,
                        color = TextMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }

                // Price Tag
                Text(
                    text = if (isPurchased && item.basePriceUsd > 0) "OWNED" else priceText,
                    color = if (isPurchased) EmeraldSuccess else GoldPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = item.description,
                color = TextMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Action Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    isEquipped -> {
                        Button(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                disabledContainerColor = GoldPrimary.copy(alpha = 0.2f),
                                disabledContentColor = GoldPrimary
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Equipped",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Equipped", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    isPurchased && (item.category == ShopCategory.KAI_SKIN || item.category == ShopCategory.EDITOR_THEME) -> {
                        OutlinedButton(
                            onClick = onAction,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, GoldPrimary),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldPrimary)
                        ) {
                            Text("Equip", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    isPurchased -> {
                        Button(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                disabledContainerColor = EmeraldSuccess.copy(alpha = 0.2f),
                                disabledContentColor = EmeraldSuccess
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Owned",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Unlocked", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    isPending -> {
                        Button(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                disabledContainerColor = GoldSecondary.copy(alpha = 0.2f),
                                disabledContentColor = GoldPrimary
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Pending Payment", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    isPurchasing -> {
                        Button(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                disabledContainerColor = GoldPrimary.copy(alpha = 0.25f),
                                disabledContentColor = GoldPrimary
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = GoldPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Processing...", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    else -> {
                        Button(
                            onClick = onAction,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("buy_btn_${item.id}"),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldPrimary,
                                contentColor = DarkBg
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Unlock",
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Unlock ($priceText)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
