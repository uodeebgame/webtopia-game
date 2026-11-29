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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import com.example.billing.BillingUiEvent
import com.example.data.model.Currency
import com.example.data.model.ShopCategory
import com.example.data.model.ShopItem
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.theme.DarkBg
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldSecondary
import com.example.ui.theme.NinjaCyan
import com.example.ui.theme.NinjaGreen
import com.example.ui.theme.NinjaPurple
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.util.SoundType
import com.example.viewmodel.GameViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    val storeProductPrices by gameViewModel.storeProductPrices.collectAsState()
    val pendingProductIds by gameViewModel.pendingProductIds.collectAsState()
    val activePurchasingProductId by gameViewModel.activePurchasingProductId.collectAsState()
    val isRestoringPurchases by gameViewModel.isRestoringPurchases.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(isInspectionMode) {
        if (!isInspectionMode) {
            AdManager.refreshNetworkStatus(context)
            AdManager.refreshExpiredAdsIfNeeded(context)
            gameViewModel.refreshStoreCatalog()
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
                    snackbarHostState.showSnackbar(event.message)
                }
                is BillingUiEvent.RestoreResult -> {
                    snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedItemForPurchase by remember { mutableStateOf<ShopItem?>(null) }
    var currencyMenuExpanded by remember { mutableStateOf(false) }
    var isClaimAdWaiting by remember { mutableStateOf(false) }

    LaunchedEffect(isClaimAdWaiting) {
        if (isClaimAdWaiting) {
            delay(AdConstants.AD_LOAD_TIMEOUT_MS + 2_000L)
            if (isClaimAdWaiting) {
                isClaimAdWaiting = false
                snackbarHostState.showSnackbar("Sponsor video took too long to load. Please try again.")
            }
        }
    }

    val isClaimAdLoading = !isInspectionMode && (isClaimAdWaiting || rewardedAdState == AdLoadState.LOADING)
    val isClaimAdOffline = !isInspectionMode && (!isOnline || rewardedAdState == AdLoadState.OFFLINE)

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
                            billingConnectionState != BillingConnectionState.CONNECTED
                        ) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Store prices offline/unavailable — showing estimated fallback prices",
                                color = GoldSecondary,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            // Category Tab Row
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = DarkBg,
                contentColor = GoldPrimary,
                edgePadding = 16.dp,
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
                                fontSize = 14.sp
                            )
                        }
                    )
                }
            }

            // Items List
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
                    .testTag("shop_item_list"),
                contentPadding = PaddingValues(16.dp),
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
                                    val activity = context.findActivity()
                                    if (activity != null) {
                                        isClaimAdWaiting = true
                                        AdManager.showRewardedAd(
                                            activity = activity,
                                            onRewardEarned = { _, _ ->
                                                isClaimAdWaiting = false
                                                gameViewModel.addHintScrolls(2)
                                                gameViewModel.addBonusXp(50)
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar("Dojo sponsor reward granted: +2 Scrolls & +50 XP!")
                                                }
                                            },
                                            onDismissedOrFailed = {
                                                isClaimAdWaiting = false
                                            },
                                            onAdUnavailable = { reason ->
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar(reason)
                                                }
                                            }
                                        )
                                    } else {
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar("Sponsor video unavailable right now.")
                                        }
                                    }
                                },
                                enabled = !isClaimAdLoading && !isClaimAdOffline,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldPrimary,
                                    contentColor = DarkBg,
                                    disabledContainerColor = GoldPrimary.copy(alpha = 0.25f),
                                    disabledContentColor = TextMuted
                                ),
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
                                        else -> "CLAIM"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                items(filteredItems, key = { it.id }) { item ->
                    val isConsumable = BillingCatalog.isConsumable(item.id)
                    val isPurchased = !isConsumable && (
                        playerProfile.purchasedItemIds.contains(item.id) ||
                            (item.id == BillingCatalog.PRODUCT_MASTER_TRAINER && playerProfile.isMasterTrainer) ||
                            (item.id == BillingCatalog.PRODUCT_REMOVE_ADS && playerProfile.effectiveAdFree)
                        )
                    val isEquipped = (item.id == playerProfile.equippedSkinId) || (item.id == playerProfile.equippedThemeId)
                    val displayPrice = gameViewModel.getDisplayPrice(item, storeProductPrices, isInspectionMode)
                    val isPending = pendingProductIds.contains(item.id)
                    val isPurchasing = activePurchasingProductId == item.id

                    ShopItemCard(
                        item = item,
                        priceText = displayPrice.text,
                        isPurchased = isPurchased,
                        isEquipped = isEquipped,
                        isPending = isPending,
                        isPurchasing = isPurchasing,
                        onAction = {
                            if (isPurchased) {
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
                                selectedItemForPurchase = item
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

            // Bottom Banner Ad
            BannerAdView(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        }
        }
    }

    // Google Play Billing Confirmation Dialog
    selectedItemForPurchase?.let { item ->
        val displayPrice = gameViewModel.getDisplayPrice(item, storeProductPrices, isInspectionMode)
        val priceString = displayPrice.text
        val isConsumable = BillingCatalog.isConsumable(item.id)
        AlertDialog(
            onDismissRequest = { selectedItemForPurchase = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.ShoppingCart,
                        contentDescription = "Google Play Purchase",
                        tint = GoldPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Google Play Store",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
            },
            text = {
                Column {
                    Text(
                        text = item.title,
                        fontWeight = FontWeight.Bold,
                        color = GoldPrimary,
                        fontSize = 16.sp
                    )
                    Text(
                        text = item.subtitle,
                        color = TextMuted,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = item.description,
                        color = TextPrimary,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(DarkBg)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (displayPrice.isStorePrice) "Google Play Price:" else "Estimated Price:",
                            color = TextMuted,
                            fontSize = 13.sp
                        )
                        Text(
                            text = priceString,
                            color = GoldPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isConsumable) {
                            "🔒 Google Play consumable pack. Can be purchased again anytime."
                        } else {
                            "🔒 Google Play permanent unlock. Restorable across devices."
                        },
                        color = NinjaGreen,
                        fontSize = 11.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val activity = if (isInspectionMode) null else context.findActivity()
                        selectedItemForPurchase = null
                        if (activity != null) {
                            gameViewModel.launchBillingPurchase(activity, item)
                        } else {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Google Play checkout requires an active device screen.")
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldPrimary,
                        contentColor = DarkBg
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("confirm_purchase_button")
                ) {
                    Text("Unlock ($priceString)", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { selectedItemForPurchase = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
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
                    color = if (isPurchased) NinjaGreen else GoldPrimary,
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
                                disabledContainerColor = NinjaGreen.copy(alpha = 0.2f),
                                disabledContentColor = NinjaGreen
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
