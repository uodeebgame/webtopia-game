package com.example.billing

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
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
import kotlinx.coroutines.CoroutineExceptionHandler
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
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

enum class BillingConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    UNAVAILABLE
}

enum class BillingIssueType {
    NONE,
    PREVIEW_OR_UNSUPPORTED,
    OFFLINE,
    SERVICE_DISCONNECTED,
    SKU_NOT_CONFIGURED,
    DEVELOPER_CONFIG,
    CHECKOUT_FAILED
}

data class BillingDiagnostic(
    val type: BillingIssueType = BillingIssueType.NONE,
    val message: String = "",
    val canRetry: Boolean = false,
    val responseCode: Int? = null,
    val debugMessage: String? = null
)

sealed interface BillingUiEvent {
    data class PurchaseSuccess(val productId: String, val message: String) : BillingUiEvent
    data class PurchasePending(val productId: String, val message: String) : BillingUiEvent
    data class PurchaseCanceled(val productId: String?) : BillingUiEvent
    data class PurchaseError(
        val message: String,
        val canRetry: Boolean = false,
        val issueType: BillingIssueType = BillingIssueType.CHECKOUT_FAILED
    ) : BillingUiEvent
    data class RestoreResult(
        val restoredCount: Int,
        val message: String,
        val isSuccess: Boolean,
        val canRetry: Boolean = false
    ) : BillingUiEvent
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

    private val billingExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(TAG, "Unhandled coroutine exception in BillingManager", throwable)
        clearAllLoadingStates()
    }

    private val billingScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + billingExceptionHandler)

    private fun isActivitySafeForBilling(activity: Activity?): Boolean {
        if (activity == null || activity.isFinishing || activity.isDestroyed) return false
        return if (activity is ComponentActivity) {
            activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        } else {
            true
        }
    }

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

    private val _diagnosticState = MutableStateFlow(BillingDiagnostic())
    val diagnosticState: StateFlow<BillingDiagnostic> = _diagnosticState.asStateFlow()

    private val _ownedNonConsumableIds = MutableStateFlow<Set<String>>(emptySet())
    val ownedNonConsumableIds: StateFlow<Set<String>> = _ownedNonConsumableIds.asStateFlow()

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
                val diagnostic = classifyBillingFailure(
                    responseCode = billingResult.responseCode,
                    debugMessage = billingResult.debugMessage,
                    contextLabel = "Purchase failed"
                )
                _diagnosticState.value = diagnostic
                Log.w(
                    TAG,
                    "PurchasesUpdated error (code=${billingResult.responseCode}): ${billingResult.debugMessage}"
                )
                emitEvent(
                    BillingUiEvent.PurchaseError(
                        message = diagnostic.message,
                        canRetry = diagnostic.canRetry,
                        issueType = diagnostic.type
                    )
                )
            }
        }
    }

    fun initialize(context: Context, prefsRepo: UserPreferencesRepository) {
        appContext = context.applicationContext
        prefsRepository = prefsRepo

        if (!isPlayStoreInstalledAndEnabled(context.applicationContext)) {
            Log.i(TAG, "Google Play Store app unavailable; running in preview/non-Play mode.")
            _connectionState.value = BillingConnectionState.UNAVAILABLE
            _diagnosticState.value = previewDiagnostic()
            clearAllLoadingStates()
            return
        }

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
            _diagnosticState.value = previewDiagnostic(e.message)
            clearAllLoadingStates()
        }
    }

    fun refreshPurchasesOnResume() {
        val client = billingClient ?: return
        if (_connectionState.value == BillingConnectionState.UNAVAILABLE) return
        if (client.isReady) {
            restorePurchases(isUserInitiated = false)
            if (productDetailsMap.isEmpty()) {
                queryProductDetails()
            }
        } else if (_connectionState.value == BillingConnectionState.DISCONNECTED) {
            connectBillingClient()
        }
    }

    fun reconnectAndRefresh() {
        val ctx = appContext
        if (ctx != null && !isPlayStoreInstalledAndEnabled(ctx)) {
            _connectionState.value = BillingConnectionState.UNAVAILABLE
            val diag = previewDiagnostic()
            _diagnosticState.value = diag
            clearAllLoadingStates()
            emitEvent(BillingUiEvent.PurchaseError(diag.message, canRetry = false, issueType = diag.type))
            return
        }

        if (ctx != null) {
            AdManager.refreshNetworkStatus(ctx)
        }
        if (!AdManager.isOnline.value) {
            val offlineDiag = BillingDiagnostic(
                type = BillingIssueType.OFFLINE,
                message = "You are offline. Connect to the internet and tap Retry to load Play Store items.",
                canRetry = true
            )
            _diagnosticState.value = offlineDiag
            emitEvent(BillingUiEvent.PurchaseError(offlineDiag.message, canRetry = true, issueType = offlineDiag.type))
            return
        }

        connectRetryCount = 0
        if (_connectionState.value == BillingConnectionState.UNAVAILABLE) {
            _connectionState.value = BillingConnectionState.DISCONNECTED
        }
        _diagnosticState.value = BillingDiagnostic()

        val client = billingClient
        if (client == null) {
            val repo = prefsRepository
            if (ctx != null && repo != null) {
                initialize(ctx, repo)
            }
            return
        }

        if (client.isReady) {
            _connectionState.value = BillingConnectionState.CONNECTED
            queryProductDetails()
            restorePurchases(isUserInitiated = false)
        } else {
            connectBillingClient()
        }
    }

    fun clearTransientPurchaseState() {
        clearPurchaseLoading()
    }

    private fun isPlayStoreInstalledAndEnabled(context: Context?): Boolean {
        if (context == null) return true
        return try {
            val info = context.packageManager.getApplicationInfo("com.android.vending", 0)
            info.enabled
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Throwable) {
            // In plain JVM/Robolectric test environments, defer to BillingClient callbacks.
            true
        }
    }

    private fun connectBillingClient() {
        val client = billingClient ?: return
        if (client.isReady) {
            _connectionState.value = BillingConnectionState.CONNECTED
            _diagnosticState.value = BillingDiagnostic()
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
                            Log.d(TAG, "BillingClient connected for ${effectivePackageName()}")
                            connectRetryCount = 0
                            _connectionState.value = BillingConnectionState.CONNECTED
                            _diagnosticState.value = BillingDiagnostic()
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
                        else -> {
                            val diagnostic = classifyBillingFailure(
                                responseCode = billingResult.responseCode,
                                debugMessage = billingResult.debugMessage,
                                contextLabel = "Play Billing setup failed"
                            )
                            _diagnosticState.value = diagnostic
                            Log.w(
                                TAG,
                                "Billing setup failed (code=${billingResult.responseCode}, type=${diagnostic.type}): ${billingResult.debugMessage}"
                            )
                            if (diagnostic.type == BillingIssueType.PREVIEW_OR_UNSUPPORTED) {
                                _connectionState.value = BillingConnectionState.UNAVAILABLE
                                clearAllLoadingStates()
                                failPendingPurchaseLaunch(diagnostic)
                            } else {
                                _connectionState.value = BillingConnectionState.DISCONNECTED
                                scheduleReconnect(diagnostic)
                            }
                        }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    cancelConnectTimeout()
                    Log.w(TAG, "BillingClient service disconnected")
                    _connectionState.value = BillingConnectionState.DISCONNECTED
                    _isProductQueryLoading.value = false
                    _isRestoringPurchases.value = false
                    val diag = BillingDiagnostic(
                        type = BillingIssueType.SERVICE_DISCONNECTED,
                        message = "Google Play Store disconnected. Tap Retry to reconnect.",
                        canRetry = true,
                        responseCode = BillingResponseCode.SERVICE_DISCONNECTED
                    )
                    _diagnosticState.value = diag
                    scheduleReconnect(diag)
                }
            })
        } catch (e: Throwable) {
            cancelConnectTimeout()
            Log.e(TAG, "Exception starting BillingClient connection", e)
            _connectionState.value = BillingConnectionState.UNAVAILABLE
            val diag = previewDiagnostic(e.message)
            _diagnosticState.value = diag
            clearAllLoadingStates()
            failPendingPurchaseLaunch(diag)
        }
    }

    private fun scheduleReconnect(lastDiagnostic: BillingDiagnostic? = null) {
        if (!AdManager.isOnline.value) {
            val offlineDiag = BillingDiagnostic(
                type = BillingIssueType.OFFLINE,
                message = "No internet connection. Go online and tap Retry to reach Google Play.",
                canRetry = true
            )
            _diagnosticState.value = offlineDiag
            clearAllLoadingStates()
            failPendingPurchaseLaunch(offlineDiag)
            return
        }
        if (connectRetryCount >= MAX_CONNECT_RETRIES) {
            val diag = lastDiagnostic ?: BillingDiagnostic(
                type = BillingIssueType.SERVICE_DISCONNECTED,
                message = "Unable to connect to Google Play Store. Check your Play Store account and tap Retry.",
                canRetry = true
            )
            _diagnosticState.value = diag
            clearAllLoadingStates()
            failPendingPurchaseLaunch(diag)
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
                    if (detailsList.isEmpty()) {
                        Log.w(
                            TAG,
                            "queryProductDetailsAsync returned 0 SKUs for ${effectivePackageName()}. Ensure all 12 SKUs are active in Google Play Console."
                        )
                    } else {
                        Log.d(TAG, "Loaded ${detailsList.size} Play product details")
                    }
                } else {
                    val diag = classifyBillingFailure(
                        responseCode = billingResult.responseCode,
                        debugMessage = billingResult.debugMessage,
                        contextLabel = "Could not load shop prices"
                    )
                    _diagnosticState.value = diag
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

    fun launchPurchaseFlow(
        activity: Activity,
        productId: String,
        knownOwnedIds: Set<String> = emptySet()
    ) {
        if (BillingCatalog.isItemOwned(productId, knownOwnedIds, _ownedNonConsumableIds.value)) {
            _activePurchasingProductId.value = null
            val title = ShopCatalog.items.firstOrNull { it.id == productId }?.title ?: productId
            emitEvent(BillingUiEvent.PurchaseSuccess(productId, "$title is already unlocked!"))
            return
        }

        if (!isActivitySafeForBilling(activity)) {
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
            val diag = if (_diagnosticState.value.type == BillingIssueType.PREVIEW_OR_UNSUPPORTED) {
                _diagnosticState.value
            } else {
                previewDiagnostic()
            }
            _diagnosticState.value = diag
            emitEvent(
                BillingUiEvent.PurchaseError(
                    message = diag.message,
                    canRetry = false,
                    issueType = BillingIssueType.PREVIEW_OR_UNSUPPORTED
                )
            )
            return
        }

        if (!AdManager.isOnline.value) {
            _activePurchasingProductId.value = null
            val offlineDiag = BillingDiagnostic(
                type = BillingIssueType.OFFLINE,
                message = "You are offline. Connect to the internet and tap Retry to purchase.",
                canRetry = true
            )
            _diagnosticState.value = offlineDiag
            emitEvent(
                BillingUiEvent.PurchaseError(
                    message = offlineDiag.message,
                    canRetry = true,
                    issueType = offlineDiag.type
                )
            )
            return
        }

        _activePurchasingProductId.value = productId
        schedulePurchaseFlowTimeout(productId)

        val activityRef = WeakReference(activity)
        if (!client.isReady) {
            pendingPurchaseProductId = productId
            pendingPurchaseLaunch = {
                val liveActivity = activityRef.get()
                if (liveActivity != null && isActivitySafeForBilling(liveActivity)) {
                    launchPurchaseWithDetailsCheck(liveActivity, productId)
                } else {
                    clearPurchaseLoading()
                    emitEvent(BillingUiEvent.PurchaseError("Checkout screen closed before Play Store connected."))
                }
            }
            connectBillingClient()
            return
        }

        launchPurchaseWithDetailsCheck(activity, productId)
    }

    private fun launchPurchaseWithDetailsCheck(activity: Activity, productId: String) {
        val activityRef = WeakReference(activity)
        val cached = productDetailsMap[productId]
        if (cached != null) {
            launchBillingSheet(activity, cached)
            return
        }

        val client = billingClient
        if (client == null || !client.isReady) {
            clearPurchaseLoading()
            val diag = BillingDiagnostic(
                type = BillingIssueType.SERVICE_DISCONNECTED,
                message = "Google Play Store disconnected before checkout opened. Tap Retry to reconnect.",
                canRetry = true,
                responseCode = BillingResponseCode.SERVICE_DISCONNECTED
            )
            _diagnosticState.value = diag
            emitEvent(BillingUiEvent.PurchaseError(diag.message, canRetry = true, issueType = diag.type))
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
                    val diag = classifyBillingFailure(
                        responseCode = billingResult.responseCode,
                        debugMessage = billingResult.debugMessage,
                        contextLabel = "Could not load Play Store item details",
                        skuId = productId
                    )
                    _diagnosticState.value = diag
                    emitEvent(
                        BillingUiEvent.PurchaseError(
                            message = diag.message,
                            canRetry = diag.canRetry,
                            issueType = diag.type
                        )
                    )
                    return@queryProductDetailsAsync
                }

                val fetched = queryProductDetailsResult.productDetailsList
                    .firstOrNull { it.productId == productId }
                if (fetched == null) {
                    clearPurchaseLoading()
                    val diag = BillingDiagnostic(
                        type = BillingIssueType.SKU_NOT_CONFIGURED,
                        message = "Product '$productId' is not active in Google Play Console for ${effectivePackageName()} yet.",
                        canRetry = true,
                        responseCode = BillingResponseCode.ITEM_UNAVAILABLE
                    )
                    _diagnosticState.value = diag
                    emitEvent(
                        BillingUiEvent.PurchaseError(
                            message = diag.message,
                            canRetry = true,
                            issueType = diag.type
                        )
                    )
                    return@queryProductDetailsAsync
                }

                productDetailsMap[fetched.productId] = fetched
                val formatted = fetched.oneTimePurchaseOfferDetails?.formattedPrice
                if (!formatted.isNullOrBlank()) {
                    _productPrices.value = _productPrices.value + (fetched.productId to formatted)
                }

                val liveActivity = activityRef.get()
                if (liveActivity == null || !isActivitySafeForBilling(liveActivity)) {
                    clearPurchaseLoading()
                    return@queryProductDetailsAsync
                }
                try {
                    liveActivity.runOnUiThread {
                        launchBillingSheet(liveActivity, fetched)
                    }
                } catch (e: Throwable) {
                    clearPurchaseLoading()
                    Log.e(TAG, "Unable to dispatch Play Billing launch on UI thread", e)
                }
            }
        } catch (e: Throwable) {
            clearPurchaseLoading()
            Log.e(TAG, "Exception fetching ProductDetails for purchase", e)
            val diag = BillingDiagnostic(
                type = BillingIssueType.SERVICE_DISCONNECTED,
                message = "Unable to reach Google Play Store right now. Tap Retry to reconnect.",
                canRetry = true
            )
            _diagnosticState.value = diag
            emitEvent(BillingUiEvent.PurchaseError(diag.message, canRetry = true, issueType = diag.type))
        }
    }

    private fun launchBillingSheet(activity: Activity, productDetails: ProductDetails) {
        val client = billingClient
        if (client == null || !client.isReady || !isActivitySafeForBilling(activity)) {
            clearPurchaseLoading()
            emitEvent(
                BillingUiEvent.PurchaseError(
                    message = "Play Store checkout could not be opened. Tap Retry to reconnect.",
                    canRetry = true,
                    issueType = BillingIssueType.SERVICE_DISCONNECTED
                )
            )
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
                                message = "You already own this item. Syncing your Google Play entitlement...",
                                canRetry = false,
                                issueType = BillingIssueType.NONE
                            )
                        )
                        restorePurchases(isUserInitiated = true)
                    }
                    else -> {
                        val diag = classifyBillingFailure(
                            responseCode = launchResult.responseCode,
                            debugMessage = launchResult.debugMessage,
                            contextLabel = "Could not launch Play checkout",
                            skuId = productDetails.productId
                        )
                        _diagnosticState.value = diag
                        emitEvent(
                            BillingUiEvent.PurchaseError(
                                message = diag.message,
                                canRetry = diag.canRetry,
                                issueType = diag.type
                            )
                        )
                    }
                }
            } else {
                // Sheet opened successfully; PurchasesUpdatedListener clears _activePurchasingProductId on callback,
                // while a generous timeout protects against abnormal process/sheet termination.
                schedulePurchaseFlowTimeout(productDetails.productId, durationMs = 60_000L)
            }
        } catch (e: Throwable) {
            clearPurchaseLoading()
            Log.e(TAG, "Exception launching Google Play Billing flow", e)
            emitEvent(
                BillingUiEvent.PurchaseError(
                    message = "Unable to start Google Play checkout (${e.message ?: "unexpected error"}).",
                    canRetry = true,
                    issueType = BillingIssueType.CHECKOUT_FAILED
                )
            )
        }
    }

    fun restorePurchases(isUserInitiated: Boolean = true) {
        val client = billingClient
        if (client == null || _connectionState.value == BillingConnectionState.UNAVAILABLE) {
            _isRestoringPurchases.value = false
            if (isUserInitiated) {
                val diag = if (_diagnosticState.value.type == BillingIssueType.PREVIEW_OR_UNSUPPORTED) {
                    _diagnosticState.value
                } else {
                    previewDiagnostic()
                }
                emitEvent(
                    BillingUiEvent.RestoreResult(
                        restoredCount = 0,
                        message = diag.message,
                        isSuccess = false,
                        canRetry = false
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
                        message = "Google Play Store is not connected right now. Tap Retry to reconnect.",
                        isSuccess = false,
                        canRetry = true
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
                    val diag = classifyBillingFailure(
                        responseCode = billingResult.responseCode,
                        debugMessage = billingResult.debugMessage,
                        contextLabel = "Failed to restore purchases"
                    )
                    _diagnosticState.value = diag
                    Log.w(
                        TAG,
                        "queryPurchasesAsync failed (code=${billingResult.responseCode}): ${billingResult.debugMessage}"
                    )
                    if (isUserInitiated) {
                        emitEvent(
                            BillingUiEvent.RestoreResult(
                                restoredCount = 0,
                                message = diag.message,
                                isSuccess = false,
                                canRetry = diag.canRetry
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
                            "No active Google Play purchases found for this Google account."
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
                        message = "Unable to query Google Play purchases right now. Tap Retry to try again.",
                        isSuccess = false,
                        canRetry = true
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
                                _ownedNonConsumableIds.value = BillingCatalog.expandOwnedEntitlements(
                                    _ownedNonConsumableIds.value + productId
                                ).intersect(BillingCatalog.NON_CONSUMABLE_PRODUCT_IDS)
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
            val expanded = BillingCatalog.expandOwnedEntitlements(activeNonConsumables)
                .intersect(BillingCatalog.NON_CONSUMABLE_PRODUCT_IDS)
            _ownedNonConsumableIds.value = expanded
            repo.syncPlayEntitlements(expanded)
            val adFree = expanded.any { BillingCatalog.grantsAdFree(it) }
            AdManager.setAdFreeUser(adFree)
        } else if (activeNonConsumables.isNotEmpty()) {
            _ownedNonConsumableIds.value = BillingCatalog.expandOwnedEntitlements(
                _ownedNonConsumableIds.value + activeNonConsumables
            ).intersect(BillingCatalog.NON_CONSUMABLE_PRODUCT_IDS)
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

    private fun effectivePackageName(): String =
        appContext?.packageName?.takeIf { it.isNotBlank() } ?: AdConstants.PACKAGE_NAME

    private fun previewDiagnostic(detail: String? = null): BillingDiagnostic = BillingDiagnostic(
        type = BillingIssueType.PREVIEW_OR_UNSUPPORTED,
        message = "Preview or non-Play device detected. Test purchases on a Play-enabled Android device with an Internal Testing build and License Tester account.",
        canRetry = false,
        responseCode = BillingResponseCode.BILLING_UNAVAILABLE,
        debugMessage = detail
    )

    internal fun classifyBillingFailure(
        responseCode: Int,
        debugMessage: String?,
        contextLabel: String,
        skuId: String? = null,
        isOnline: Boolean = AdManager.isOnline.value,
        hasPlayStore: Boolean = isPlayStoreInstalledAndEnabled(appContext)
    ): BillingDiagnostic {
        val pkg = effectivePackageName()
        val debugLower = debugMessage?.lowercase().orEmpty()
        val indicatesUnsupportedDevice = !hasPlayStore ||
            responseCode == BillingResponseCode.BILLING_UNAVAILABLE ||
            responseCode == BillingResponseCode.FEATURE_NOT_SUPPORTED ||
            (responseCode == BillingResponseCode.SERVICE_UNAVAILABLE && (
                debugLower.contains("unavailable on device") ||
                    debugLower.contains("api version is less") ||
                    debugLower.contains("play store")
                ))

        if (indicatesUnsupportedDevice) {
            return BillingDiagnostic(
                type = BillingIssueType.PREVIEW_OR_UNSUPPORTED,
                message = "Play Billing is unavailable in this preview/emulator environment (code=$responseCode). Test real purchases on a Play-enabled device via Internal Testing.",
                canRetry = false,
                responseCode = responseCode,
                debugMessage = debugMessage
            )
        }

        if (!isOnline || responseCode == BillingResponseCode.NETWORK_ERROR) {
            return BillingDiagnostic(
                type = BillingIssueType.OFFLINE,
                message = "No internet connection. Connect online and tap Retry to reach Google Play.",
                canRetry = true,
                responseCode = responseCode,
                debugMessage = debugMessage
            )
        }

        return when (responseCode) {
            BillingResponseCode.USER_CANCELED -> BillingDiagnostic(
                type = BillingIssueType.NONE,
                message = "Purchase canceled.",
                canRetry = false,
                responseCode = responseCode,
                debugMessage = debugMessage
            )
            BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingResponseCode.SERVICE_DISCONNECTED -> BillingDiagnostic(
                type = BillingIssueType.SERVICE_DISCONNECTED,
                message = "Google Play connection dropped (code=$responseCode). Check your Play Store sign-in and tap Retry.",
                canRetry = true,
                responseCode = responseCode,
                debugMessage = debugMessage
            )
            BillingResponseCode.ITEM_UNAVAILABLE -> BillingDiagnostic(
                type = BillingIssueType.SKU_NOT_CONFIGURED,
                message = if (!skuId.isNullOrBlank()) {
                    "Product '$skuId' is not active in Google Play Console for $pkg yet."
                } else {
                    "This item is not active in Google Play Console for $pkg yet."
                },
                canRetry = true,
                responseCode = responseCode,
                debugMessage = debugMessage
            )
            BillingResponseCode.ITEM_ALREADY_OWNED -> BillingDiagnostic(
                type = BillingIssueType.NONE,
                message = "You already own this item. Syncing your entitlement...",
                canRetry = false,
                responseCode = responseCode,
                debugMessage = debugMessage
            )
            BillingResponseCode.DEVELOPER_ERROR -> BillingDiagnostic(
                type = BillingIssueType.DEVELOPER_CONFIG,
                message = "Play Console package/signing configuration mismatch for $pkg (DEVELOPER_ERROR).",
                canRetry = true,
                responseCode = responseCode,
                debugMessage = debugMessage
            )
            else -> BillingDiagnostic(
                type = BillingIssueType.CHECKOUT_FAILED,
                message = "$contextLabel (code=$responseCode). Tap Retry to try again.",
                canRetry = true,
                responseCode = responseCode,
                debugMessage = debugMessage
            )
        }
    }

    private fun scheduleConnectTimeout() {
        cancelConnectTimeout()
        val runnable = Runnable {
            if (_connectionState.value == BillingConnectionState.CONNECTING) {
                Log.w(TAG, "BillingClient connection timed out after ${OPERATION_TIMEOUT_MS}ms")
                _connectionState.value = BillingConnectionState.DISCONNECTED
                val diag = BillingDiagnostic(
                    type = BillingIssueType.SERVICE_DISCONNECTED,
                    message = "Google Play Store connection timed out. Tap Retry to reconnect.",
                    canRetry = true
                )
                _diagnosticState.value = diag
                clearAllLoadingStates()
                failPendingPurchaseLaunch(diag)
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
                            message = "Google Play purchase check timed out. Tap Retry to try again.",
                            isSuccess = false,
                            canRetry = true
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

    private fun schedulePurchaseFlowTimeout(
        productId: String,
        durationMs: Long = PURCHASE_LAUNCH_TIMEOUT_MS
    ) {
        cancelPurchaseFlowTimeout()
        val runnable = Runnable {
            if (_activePurchasingProductId.value == productId) {
                Log.w(TAG, "Purchase flow timed out waiting for Play Store ($productId)")
                pendingPurchaseLaunch = null
                pendingPurchaseProductId = null
                _activePurchasingProductId.value = null
                val diag = BillingDiagnostic(
                    type = BillingIssueType.SERVICE_DISCONNECTED,
                    message = "Google Play checkout timed out. Tap Retry to reconnect.",
                    canRetry = true
                )
                _diagnosticState.value = diag
                emitEvent(
                    BillingUiEvent.PurchaseError(
                        message = diag.message,
                        canRetry = true,
                        issueType = diag.type
                    )
                )
            }
        }
        purchaseFlowTimeoutRunnable = runnable
        postDelayedOnMain(durationMs, runnable)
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

    private fun failPendingPurchaseLaunch(diagnostic: BillingDiagnostic) {
        if (pendingPurchaseLaunch != null || _activePurchasingProductId.value != null) {
            pendingPurchaseLaunch = null
            pendingPurchaseProductId = null
            _activePurchasingProductId.value = null
            emitEvent(
                BillingUiEvent.PurchaseError(
                    message = diagnostic.message,
                    canRetry = diagnostic.canRetry,
                    issueType = diagnostic.type
                )
            )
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
        _diagnosticState.value = BillingDiagnostic()
        _ownedNonConsumableIds.value = emptySet()
    }
}
