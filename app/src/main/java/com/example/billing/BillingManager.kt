package com.example.billing

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.example.ads.AdConstants
import com.example.ads.AdManager
import com.example.data.model.Currency
import com.example.data.model.ShopItem
import com.example.data.repository.ShopCatalog
import com.example.data.repository.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

enum class BillingConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    UNAVAILABLE
}

sealed interface BillingUiEvent {
    data class PurchaseSuccess(val productId: String, val message: String) : BillingUiEvent
    data class PurchasePending(val productId: String, val message: String) : BillingUiEvent
    data class PurchaseCanceled(val productId: String?) : BillingUiEvent
    data class PurchaseError(val message: String) : BillingUiEvent
    data class RestoreResult(val restoredCount: Int, val message: String, val isSuccess: Boolean) : BillingUiEvent
}

/**
 * Centralized Google Play Billing Library manager for Webtopia (com.egyphs.webtopia).
 * Manages BillingClient lifecycle, automatic reconnection, ProductDetails price queries,
 * BillingFlow launches, purchase verification, acknowledgment/consumption, pending purchases,
 * restore queries, and DataStore entitlement + ad-free sync.
 */
object BillingManager {
    private const val TAG = "WebtopiaBilling"
    private const val OPERATION_TIMEOUT_MS = 10_000L
    private const val PURCHASE_LAUNCH_TIMEOUT_MS = 15_000L
    private const val MAX_CONNECT_RETRIES = 3

    private val billingScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var appContext: Context? = null
    private var prefsRepository: UserPreferencesRepository? = null
    private var billingClient: BillingClient? = null
    private val isInitialized = AtomicBoolean(false)

    private val productDetailsMap = ConcurrentHashMap<String, ProductDetails>()
    private var connectRetryCount = 0
    private var pendingPurchaseLaunch: (() -> Unit)? = null
    private var pendingPurchaseProductId: String? = null
    private var pendingUserRestore = false

    private var connectTimeoutRunnable: Runnable? = null
    private var queryProductsTimeoutRunnable: Runnable? = null
    private var restoreTimeoutRunnable: Runnable? = null
    private var purchaseFlowTimeoutRunnable: Runnable? = null

    private val _connectionState = MutableStateFlow(BillingConnectionState.DISCONNECTED)
    val connectionState: StateFlow<BillingConnectionState> = _connectionState.asStateFlow()

    private val _productPrices = MutableStateFlow<Map<String, String>>(emptyMap())
    val productPrices: StateFlow<Map<String, String>> = _productPrices.asStateFlow()

    private val _pendingProductIds = MutableStateFlow<Set<String>>(emptySet())
    val pendingProductIds: StateFlow<Set<String>> = _pendingProductIds.asStateFlow()

    private val _activePurchasingProductId = MutableStateFlow<String?>(null)
    val activePurchasingProductId: StateFlow<String?> = _activePurchasingProductId.asStateFlow()

    private val _isProductQueryLoading = MutableStateFlow(false)
    val isProductQueryLoading: StateFlow<Boolean> = _isProductQueryLoading.asStateFlow()

    private val _isRestoringPurchases = MutableStateFlow(false)
    val isRestoringPurchases: StateFlow<Boolean> = _isRestoringPurchases.asStateFlow()

    private val _events = MutableSharedFlow<BillingUiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<BillingUiEvent> = _events.asSharedFlow()

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        cancelPurchaseFlowTimeout()
        val attemptedProductId = _activePurchasingProductId.value
        _activePurchasingProductId.value = null

        when (billingResult.responseCode) {
            BillingResponseCode.OK -> {
                if (purchases.isNullOrEmpty()) {
                    Log.w(TAG, "Billing OK with empty purchases list")
                } else {
                    billingScope.launch {
                        processPurchases(purchases, isRestore = false)
                    }
                }
            }
            BillingResponseCode.USER_CANCELED -> {
                Log.d(TAG, "User canceled purchase flow for $attemptedProductId")
                emitEvent(BillingUiEvent.PurchaseCanceled(attemptedProductId))
            }
            BillingResponseCode.ITEM_ALREADY_OWNED -> {
                Log.i(TAG, "Item already owned ($attemptedProductId), syncing Play entitlements")
                emitEvent(
                    BillingUiEvent.PurchaseError(
                        "You already own this item. Restoring your Google Play entitlement..."
                    )
                )
                restorePurchases(isUserInitiated = true)
            }
            else -> {
                val message = mapBillingErrorMessage(billingResult, "Purchase failed")
                Log.w(
                    TAG,
                    "PurchasesUpdated error (code=${billingResult.responseCode}): ${billingResult.debugMessage}"
                )
                emitEvent(BillingUiEvent.PurchaseError(message))
            }
        }
    }

    fun initialize(context: Context, prefsRepo: UserPreferencesRepository) {
        appContext = context.applicationContext
        prefsRepository = prefsRepo

        if (isInitialized.get() && billingClient != null) {
            if (_connectionState.value == BillingConnectionState.DISCONNECTED) {
                connectBillingClient()
            } else if (_connectionState.value == BillingConnectionState.CONNECTED) {
                queryProductDetails()
            }
            return
        }

        try {
            val client = BillingClient.newBuilder(context.applicationContext)
                .setListener(purchasesUpdatedListener)
                .enablePendingPurchases(
                    PendingPurchasesParams.newBuilder()
                        .enableOneTimeProducts()
                        .build()
                )
                .enableAutoServiceReconnection()
                .build()
            billingClient = client
            isInitialized.set(true)
            connectBillingClient()
        } catch (e: Throwable) {
            Log.w(TAG, "Google Play Billing unavailable in current environment: ${e.message}")
            _connectionState.value = BillingConnectionState.UNAVAILABLE
            _isProductQueryLoading.value = false
            _isRestoringPurchases.value = false
            _activePurchasingProductId.value = null
        }
    }

    fun refreshPurchasesOnResume() {
        val client = billingClient ?: return
        if (client.isReady) {
            restorePurchases(isUserInitiated = false)
            if (productDetailsMap.isEmpty()) {
                queryProductDetails()
            }
        } else if (_connectionState.value == BillingConnectionState.DISCONNECTED) {
            connectBillingClient()
        }
    }

    private fun connectBillingClient() {
        val client = billingClient ?: return
        if (client.isReady) {
            _connectionState.value = BillingConnectionState.CONNECTED
            return
        }
        if (_connectionState.value == BillingConnectionState.CONNECTING) return

        _connectionState.value = BillingConnectionState.CONNECTING
        scheduleConnectTimeout()

        try {
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    cancelConnectTimeout()
                    when (billingResult.responseCode) {
                        BillingResponseCode.OK -> {
                            Log.d(TAG, "BillingClient connected for ${AdConstants.PACKAGE_NAME}")
                            connectRetryCount = 0
                            _connectionState.value = BillingConnectionState.CONNECTED
                            queryProductDetails()
                            val notifyRestore = pendingUserRestore
                            pendingUserRestore = false
                            executeRestoreQuery(isUserInitiated = notifyRestore)
                            pendingPurchaseLaunch?.let { pendingAction ->
                                pendingPurchaseLaunch = null
                                pendingPurchaseProductId = null
                                pendingAction.invoke()
                            }
                        }
                        BillingResponseCode.BILLING_UNAVAILABLE,
                        BillingResponseCode.FEATURE_NOT_SUPPORTED -> {
                            Log.w(
                                TAG,
                                "Play Billing unavailable (code=${billingResult.responseCode}): ${billingResult.debugMessage}"
                            )
                            _connectionState.value = BillingConnectionState.UNAVAILABLE
                            clearAllLoadingStates()
                            failPendingPurchaseLaunch(
                                "Google Play Billing is unavailable on this device or preview."
                            )
                        }
                        else -> {
                            Log.w(
                                TAG,
                                "Billing setup failed (code=${billingResult.responseCode}): ${billingResult.debugMessage}"
                            )
                            _connectionState.value = BillingConnectionState.DISCONNECTED
                            scheduleReconnect()
                        }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    cancelConnectTimeout()
                    Log.w(TAG, "BillingClient service disconnected")
                    _connectionState.value = BillingConnectionState.DISCONNECTED
                    _isProductQueryLoading.value = false
                    _isRestoringPurchases.value = false
                    scheduleReconnect()
                }
            })
        } catch (e: Throwable) {
            cancelConnectTimeout()
            Log.e(TAG, "Exception starting BillingClient connection", e)
            _connectionState.value = BillingConnectionState.UNAVAILABLE
            clearAllLoadingStates()
            failPendingPurchaseLaunch("Google Play Store connection unavailable.")
        }
    }

    private fun scheduleReconnect() {
        if (connectRetryCount >= MAX_CONNECT_RETRIES) {
            clearAllLoadingStates()
            failPendingPurchaseLaunch("Unable to connect to Google Play Store. Please try again.")
            return
        }
        connectRetryCount++
        val backoffMs = 1_500L * connectRetryCount
        postDelayedOnMain(
            backoffMs,
            Runnable {
                val client = billingClient
                if (client != null && !client.isReady && _connectionState.value != BillingConnectionState.UNAVAILABLE) {
                    connectBillingClient()
                }
            }
        )
    }

    fun queryProductDetails() {
        val client = billingClient
        if (client == null) {
            _isProductQueryLoading.value = false
            return
        }
        if (!client.isReady) {
            if (_connectionState.value != BillingConnectionState.UNAVAILABLE) {
                connectBillingClient()
            }
            return
        }
        if (_isProductQueryLoading.value) return

        _isProductQueryLoading.value = true
        scheduleQueryProductsTimeout()

        try {
            val productList = BillingCatalog.ALL_INAPP_PRODUCT_IDS.map { productId ->
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(productId)
                    .setProductType(BillingClient.ProductType.INAPP)
                    .build()
            }
            val params = QueryProductDetailsParams.newBuilder()
                .setProductList(productList)
                .build()

            client.queryProductDetailsAsync(params) { billingResult, queryProductDetailsResult ->
                cancelQueryProductsTimeout()
                _isProductQueryLoading.value = false
                if (billingResult.responseCode == BillingResponseCode.OK) {
                    val detailsList = queryProductDetailsResult.productDetailsList
                    val updatedPrices = _productPrices.value.toMutableMap()
                    detailsList.forEach { details ->
                        productDetailsMap[details.productId] = details
                        val formattedPrice = details.oneTimePurchaseOfferDetails?.formattedPrice
                        if (!formattedPrice.isNullOrBlank()) {
                            updatedPrices[details.productId] = formattedPrice
                        }
                    }
                    _productPrices.value = updatedPrices
                    Log.d(TAG, "Loaded ${detailsList.size} Play product details")
                } else {
                    Log.w(
                        TAG,
                        "queryProductDetailsAsync failed (code=${billingResult.responseCode}): ${billingResult.debugMessage}"
                    )
                }
            }
        } catch (e: Throwable) {
            cancelQueryProductsTimeout()
            _isProductQueryLoading.value = false
            Log.e(TAG, "Exception querying ProductDetails", e)
        }
    }

    fun launchPurchaseFlow(activity: Activity, productId: String) {
        if (activity.isFinishing || activity.isDestroyed) {
            _activePurchasingProductId.value = null
            emitEvent(BillingUiEvent.PurchaseError("Unable to open Play checkout from an inactive screen."))
            return
        }

        if (_activePurchasingProductId.value != null) {
            return
        }

        val client = billingClient
        if (client == null || _connectionState.value == BillingConnectionState.UNAVAILABLE) {
            _activePurchasingProductId.value = null
            emitEvent(
                BillingUiEvent.PurchaseError(
                    "Google Play Store is unavailable in this environment. Test purchases on a Play-enabled device."
                )
            )
            return
        }

        _activePurchasingProductId.value = productId
        schedulePurchaseFlowTimeout(productId)

        if (!client.isReady) {
            pendingPurchaseProductId = productId
            pendingPurchaseLaunch = {
                launchPurchaseWithDetailsCheck(activity, productId)
            }
            connectBillingClient()
            return
        }

        launchPurchaseWithDetailsCheck(activity, productId)
    }

    private fun launchPurchaseWithDetailsCheck(activity: Activity, productId: String) {
        val cached = productDetailsMap[productId]
        if (cached != null) {
            launchBillingSheet(activity, cached)
            return
        }

        val client = billingClient
        if (client == null || !client.isReady) {
            clearPurchaseLoading()
            emitEvent(BillingUiEvent.PurchaseError("Google Play Store connection unavailable. Please try again."))
            return
        }

        try {
            val params = QueryProductDetailsParams.newBuilder()
                .setProductList(
                    listOf(
                        QueryProductDetailsParams.Product.newBuilder()
                            .setProductId(productId)
                            .setProductType(BillingClient.ProductType.INAPP)
                            .build()
                    )
                )
                .build()

            client.queryProductDetailsAsync(params) { billingResult, queryProductDetailsResult ->
                if (billingResult.responseCode != BillingResponseCode.OK) {
                    clearPurchaseLoading()
                    emitEvent(
                        BillingUiEvent.PurchaseError(
                            mapBillingErrorMessage(billingResult, "Could not load Play Store item details")
                        )
                    )
                    return@queryProductDetailsAsync
                }

                val fetched = queryProductDetailsResult.productDetailsList
                    .firstOrNull { it.productId == productId }
                if (fetched == null) {
                    clearPurchaseLoading()
                    emitEvent(
                        BillingUiEvent.PurchaseError(
                            "Product '$productId' is not configured yet in Google Play Console."
                        )
                    )
                    return@queryProductDetailsAsync
                }

                productDetailsMap[fetched.productId] = fetched
                val formatted = fetched.oneTimePurchaseOfferDetails?.formattedPrice
                if (!formatted.isNullOrBlank()) {
                    _productPrices.value = _productPrices.value + (fetched.productId to formatted)
                }

                activity.runOnUiThread {
                    launchBillingSheet(activity, fetched)
                }
            }
        } catch (e: Throwable) {
            clearPurchaseLoading()
            Log.e(TAG, "Exception fetching ProductDetails for purchase", e)
            emitEvent(BillingUiEvent.PurchaseError("Unable to reach Google Play Store right now."))
        }
    }

    private fun launchBillingSheet(activity: Activity, productDetails: ProductDetails) {
        val client = billingClient
        if (client == null || !client.isReady || activity.isFinishing || activity.isDestroyed) {
            clearPurchaseLoading()
            emitEvent(BillingUiEvent.PurchaseError("Play Store checkout could not be opened."))
            return
        }

        try {
            val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(productDetails)
                .build()

            val billingFlowParams = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(productDetailsParams))
                .build()

            val launchResult = client.launchBillingFlow(activity, billingFlowParams)
            if (launchResult.responseCode != BillingResponseCode.OK) {
                clearPurchaseLoading()
                when (launchResult.responseCode) {
                    BillingResponseCode.USER_CANCELED -> {
                        emitEvent(BillingUiEvent.PurchaseCanceled(productDetails.productId))
                    }
                    BillingResponseCode.ITEM_ALREADY_OWNED -> {
                        emitEvent(
                            BillingUiEvent.PurchaseError(
                                "You already own this item. Restoring entitlement..."
                            )
                        )
                        restorePurchases(isUserInitiated = true)
                    }
                    else -> {
                        emitEvent(
                            BillingUiEvent.PurchaseError(
                                mapBillingErrorMessage(launchResult, "Could not launch Play checkout")
                            )
                        )
                    }
                }
            } else {
                // Sheet opened successfully; PurchasesUpdatedListener will clear _activePurchasingProductId,
                // keep timeout only as safety net in case activity is killed without callback.
                cancelPurchaseFlowTimeout()
            }
        } catch (e: Throwable) {
            clearPurchaseLoading()
            Log.e(TAG, "Exception launching Google Play Billing flow", e)
            emitEvent(BillingUiEvent.PurchaseError("Unable to start Google Play checkout."))
        }
    }

    fun restorePurchases(isUserInitiated: Boolean = true) {
        val client = billingClient
        if (client == null || _connectionState.value == BillingConnectionState.UNAVAILABLE) {
            _isRestoringPurchases.value = false
            if (isUserInitiated) {
                emitEvent(
                    BillingUiEvent.RestoreResult(
                        restoredCount = 0,
                        message = "Google Play Store is unavailable in this environment.",
                        isSuccess = false
                    )
                )
            }
            return
        }

        if (!client.isReady) {
            if (isUserInitiated) {
                pendingUserRestore = true
                _isRestoringPurchases.value = true
                scheduleRestoreTimeout(isUserInitiated = true)
                connectBillingClient()
            }
            return
        }

        if (_isRestoringPurchases.value && !isUserInitiated) return
        executeRestoreQuery(isUserInitiated = isUserInitiated)
    }

    private fun executeRestoreQuery(isUserInitiated: Boolean) {
        val client = billingClient ?: return
        if (!client.isReady) {
            _isRestoringPurchases.value = false
            if (isUserInitiated) {
                emitEvent(
                    BillingUiEvent.RestoreResult(
                        restoredCount = 0,
                        message = "Google Play Store is not connected right now.",
                        isSuccess = false
                    )
                )
            }
            return
        }
        _isRestoringPurchases.value = true
        scheduleRestoreTimeout(isUserInitiated)

        try {
            val params = QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP)
                .build()

            client.queryPurchasesAsync(params) { billingResult, purchasesList ->
                cancelRestoreTimeout()
                _isRestoringPurchases.value = false

                if (billingResult.responseCode != BillingResponseCode.OK) {
                    Log.w(
                        TAG,
                        "queryPurchasesAsync failed (code=${billingResult.responseCode}): ${billingResult.debugMessage}"
                    )
                    if (isUserInitiated) {
                        emitEvent(
                            BillingUiEvent.RestoreResult(
                                restoredCount = 0,
                                message = mapBillingErrorMessage(billingResult, "Failed to restore purchases"),
                                isSuccess = false
                            )
                        )
                    }
                    return@queryPurchasesAsync
                }

                billingScope.launch {
                    val restoredCount = processPurchases(purchasesList, isRestore = true)
                    if (isUserInitiated) {
                        val msg = if (restoredCount > 0) {
                            "Restored $restoredCount active Google Play purchase(s)!"
                        } else {
                            "No active Google Play purchases found to restore."
                        }
                        emitEvent(
                            BillingUiEvent.RestoreResult(
                                restoredCount = restoredCount,
                                message = msg,
                                isSuccess = true
                            )
                        )
                    }
                }
            }
        } catch (e: Throwable) {
            cancelRestoreTimeout()
            _isRestoringPurchases.value = false
            Log.e(TAG, "Exception querying purchases", e)
            if (isUserInitiated) {
                emitEvent(
                    BillingUiEvent.RestoreResult(
                        restoredCount = 0,
                        message = "Unable to query Google Play purchases right now.",
                        isSuccess = false
                    )
                )
            }
        }
    }

    private suspend fun processPurchases(purchases: List<Purchase>, isRestore: Boolean): Int {
        val repo = prefsRepository ?: return 0
        val activeNonConsumables = mutableSetOf<String>()
        val pendingIds = mutableSetOf<String>()
        var processedCount = 0

        for (purchase in purchases) {
            when (purchase.purchaseState) {
                Purchase.PurchaseState.PENDING -> {
                    purchase.products.forEach { productId ->
                        pendingIds.add(productId)
                        if (!isRestore) {
                            val title = ShopCatalog.items.firstOrNull { it.id == productId }?.title ?: productId
                            emitEvent(
                                BillingUiEvent.PurchasePending(
                                    productId = productId,
                                    message = "$title payment is pending. Access will unlock automatically once payment clears."
                                )
                            )
                        }
                    }
                }
                Purchase.PurchaseState.PURCHASED -> {
                    if (!verifyPurchase(purchase)) {
                        Log.w(TAG, "Rejected invalid purchase payload: ${purchase.products}")
                        if (!isRestore) {
                            emitEvent(BillingUiEvent.PurchaseError("Could not verify purchase signature/package."))
                        }
                        continue
                    }

                    for (productId in purchase.products) {
                        val itemTitle = ShopCatalog.items.firstOrNull { it.id == productId }?.title ?: productId
                        if (BillingCatalog.isConsumable(productId)) {
                            val qty = purchase.quantity.coerceAtLeast(1)
                            val granted = repo.grantConsumablePurchase(
                                productId = productId,
                                quantity = qty,
                                purchaseToken = purchase.purchaseToken
                            )
                            consumePurchase(purchase.purchaseToken)
                            processedCount++
                            if (granted && !isRestore) {
                                val scrolls = BillingCatalog.hintScrollsPerUnit(productId) * qty
                                emitEvent(
                                    BillingUiEvent.PurchaseSuccess(
                                        productId = productId,
                                        message = "Unlocked $itemTitle (+$scrolls Hint Scrolls)!"
                                    )
                                )
                            }
                        } else if (BillingCatalog.isNonConsumable(productId)) {
                            activeNonConsumables.add(productId)
                            processedCount++

                            if (!isRestore) {
                                repo.purchaseShopItem(productId)
                                if (BillingCatalog.grantsAdFree(productId)) {
                                    AdManager.setAdFreeUser(true)
                                }
                                emitEvent(
                                    BillingUiEvent.PurchaseSuccess(
                                        productId = productId,
                                        message = "Successfully unlocked $itemTitle!"
                                    )
                                )
                            }
                            if (!purchase.isAcknowledged) {
                                acknowledgePurchase(purchase.purchaseToken)
                            }
                        }
                    }
                }
                else -> {
                    Log.d(TAG, "Purchase in unspecified state (${purchase.purchaseState})")
                }
            }
        }

        _pendingProductIds.value = pendingIds

        if (isRestore) {
            repo.syncPlayEntitlements(activeNonConsumables)
            val adFree = activeNonConsumables.any { BillingCatalog.grantsAdFree(it) }
            AdManager.setAdFreeUser(adFree)
        }

        return processedCount
    }

    private fun verifyPurchase(purchase: Purchase): Boolean {
        if (purchase.purchaseToken.isBlank()) return false
        if (purchase.products.isEmpty()) return false
        if (purchase.products.any { !BillingCatalog.isKnownProduct(it) }) return false
        val pkg = purchase.packageName
        val expectedAppPkg = appContext?.packageName
        if (pkg.isNotBlank() &&
            pkg != AdConstants.PACKAGE_NAME &&
            (expectedAppPkg == null || pkg != expectedAppPkg)
        ) {
            return false
        }
        return true
    }

    private fun acknowledgePurchase(purchaseToken: String) {
        val client = billingClient ?: return
        if (!client.isReady || purchaseToken.isBlank()) return
        try {
            val params = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchaseToken)
                .build()
            client.acknowledgePurchase(params) { billingResult ->
                if (billingResult.responseCode == BillingResponseCode.OK) {
                    Log.d(TAG, "Non-consumable purchase acknowledged")
                } else {
                    Log.w(
                        TAG,
                        "acknowledgePurchase failed (code=${billingResult.responseCode}): ${billingResult.debugMessage}"
                    )
                }
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Exception acknowledging purchase", e)
        }
    }

    private fun consumePurchase(purchaseToken: String) {
        val client = billingClient ?: return
        if (!client.isReady || purchaseToken.isBlank()) return
        try {
            val params = ConsumeParams.newBuilder()
                .setPurchaseToken(purchaseToken)
                .build()
            client.consumeAsync(params) { billingResult, _ ->
                if (billingResult.responseCode == BillingResponseCode.OK) {
                    Log.d(TAG, "Consumable purchase consumed; ready for repurchase")
                } else {
                    Log.w(
                        TAG,
                        "consumeAsync failed (code=${billingResult.responseCode}): ${billingResult.debugMessage}"
                    )
                }
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Exception consuming purchase", e)
        }
    }

    fun getDisplayPrice(
        item: ShopItem,
        fallbackCurrency: Currency,
        isInspectionMode: Boolean
    ): ShopDisplayPrice {
        val isUnavailable = _connectionState.value == BillingConnectionState.UNAVAILABLE ||
            _connectionState.value == BillingConnectionState.DISCONNECTED
        return BillingCatalog.formatDisplayPrice(
            item = item,
            storePrices = _productPrices.value,
            fallbackCurrency = fallbackCurrency,
            isInspectionMode = isInspectionMode,
            isOfflineOrUnavailable = isUnavailable
        )
    }

    private fun mapBillingErrorMessage(billingResult: BillingResult, defaultPrefix: String): String {
        return when (billingResult.responseCode) {
            BillingResponseCode.USER_CANCELED -> "Purchase canceled."
            BillingResponseCode.NETWORK_ERROR -> "Network error. Check your internet connection and try again."
            BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingResponseCode.SERVICE_DISCONNECTED -> "Google Play Store temporarily unavailable. Please try again."
            BillingResponseCode.BILLING_UNAVAILABLE -> "Google Play Billing is unavailable on this device."
            BillingResponseCode.ITEM_UNAVAILABLE -> "This item is not yet available in Google Play."
            BillingResponseCode.ITEM_ALREADY_OWNED -> "You already own this item."
            BillingResponseCode.DEVELOPER_ERROR -> "Store product configuration mismatch. Please try again later."
            else -> "$defaultPrefix. Please try again."
        }
    }

    private fun scheduleConnectTimeout() {
        cancelConnectTimeout()
        val runnable = Runnable {
            if (_connectionState.value == BillingConnectionState.CONNECTING) {
                Log.w(TAG, "BillingClient connection timed out after ${OPERATION_TIMEOUT_MS}ms")
                _connectionState.value = BillingConnectionState.DISCONNECTED
                clearAllLoadingStates()
                failPendingPurchaseLaunch("Google Play Store connection timed out. Please try again.")
            }
        }
        connectTimeoutRunnable = runnable
        postDelayedOnMain(OPERATION_TIMEOUT_MS, runnable)
    }

    private fun cancelConnectTimeout() {
        connectTimeoutRunnable?.let { removeMainCallbacks(it) }
        connectTimeoutRunnable = null
    }

    private fun scheduleQueryProductsTimeout() {
        cancelQueryProductsTimeout()
        val runnable = Runnable {
            if (_isProductQueryLoading.value) {
                Log.w(TAG, "queryProductDetails timed out after ${OPERATION_TIMEOUT_MS}ms")
                _isProductQueryLoading.value = false
            }
        }
        queryProductsTimeoutRunnable = runnable
        postDelayedOnMain(OPERATION_TIMEOUT_MS, runnable)
    }

    private fun cancelQueryProductsTimeout() {
        queryProductsTimeoutRunnable?.let { removeMainCallbacks(it) }
        queryProductsTimeoutRunnable = null
    }

    private fun scheduleRestoreTimeout(isUserInitiated: Boolean) {
        cancelRestoreTimeout()
        val runnable = Runnable {
            if (_isRestoringPurchases.value) {
                Log.w(TAG, "restorePurchases timed out after ${OPERATION_TIMEOUT_MS}ms")
                _isRestoringPurchases.value = false
                if (isUserInitiated) {
                    emitEvent(
                        BillingUiEvent.RestoreResult(
                            restoredCount = 0,
                            message = "Google Play purchase check timed out. Please try again.",
                            isSuccess = false
                        )
                    )
                }
            }
        }
        restoreTimeoutRunnable = runnable
        postDelayedOnMain(OPERATION_TIMEOUT_MS, runnable)
    }

    private fun cancelRestoreTimeout() {
        restoreTimeoutRunnable?.let { removeMainCallbacks(it) }
        restoreTimeoutRunnable = null
    }

    private fun schedulePurchaseFlowTimeout(productId: String) {
        cancelPurchaseFlowTimeout()
        val runnable = Runnable {
            if (_activePurchasingProductId.value == productId) {
                Log.w(TAG, "Purchase flow timed out waiting for Play Store ($productId)")
                pendingPurchaseLaunch = null
                pendingPurchaseProductId = null
                _activePurchasingProductId.value = null
                emitEvent(BillingUiEvent.PurchaseError("Google Play checkout timed out. Please try again."))
            }
        }
        purchaseFlowTimeoutRunnable = runnable
        postDelayedOnMain(PURCHASE_LAUNCH_TIMEOUT_MS, runnable)
    }

    private fun cancelPurchaseFlowTimeout() {
        purchaseFlowTimeoutRunnable?.let { removeMainCallbacks(it) }
        purchaseFlowTimeoutRunnable = null
    }

    private fun clearPurchaseLoading() {
        cancelPurchaseFlowTimeout()
        pendingPurchaseLaunch = null
        pendingPurchaseProductId = null
        _activePurchasingProductId.value = null
    }

    private fun clearAllLoadingStates() {
        cancelQueryProductsTimeout()
        cancelRestoreTimeout()
        cancelPurchaseFlowTimeout()
        _isProductQueryLoading.value = false
        _isRestoringPurchases.value = false
        _activePurchasingProductId.value = null
    }

    private fun failPendingPurchaseLaunch(reason: String) {
        if (pendingPurchaseLaunch != null || _activePurchasingProductId.value != null) {
            pendingPurchaseLaunch = null
            pendingPurchaseProductId = null
            _activePurchasingProductId.value = null
            emitEvent(BillingUiEvent.PurchaseError(reason))
        }
    }

    private fun emitEvent(event: BillingUiEvent) {
        _events.tryEmit(event)
    }

    private fun postDelayedOnMain(delayMs: Long, runnable: Runnable) {
        try {
            Handler(Looper.getMainLooper()).postDelayed(runnable, delayMs)
        } catch (_: Throwable) {
            // Safe no-op on plain JVM unit tests
        }
    }

    private fun removeMainCallbacks(runnable: Runnable) {
        try {
            Handler(Looper.getMainLooper()).removeCallbacks(runnable)
        } catch (_: Throwable) {
            // Safe no-op on plain JVM unit tests
        }
    }

    internal fun resetForTesting() {
        cancelConnectTimeout()
        cancelQueryProductsTimeout()
        cancelRestoreTimeout()
        cancelPurchaseFlowTimeout()
        isInitialized.set(false)
        billingClient = null
        appContext = null
        prefsRepository = null
        productDetailsMap.clear()
        connectRetryCount = 0
        pendingPurchaseLaunch = null
        pendingPurchaseProductId = null
        pendingUserRestore = false
        _connectionState.value = BillingConnectionState.DISCONNECTED
        _productPrices.value = emptyMap()
        _pendingProductIds.value = emptySet()
        _activePurchasingProductId.value = null
        _isProductQueryLoading.value = false
        _isRestoringPurchases.value = false
    }
}
