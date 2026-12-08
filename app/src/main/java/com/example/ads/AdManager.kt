package com.example.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import com.example.ui.util.SoundManager
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicBoolean

enum class AdLoadState {
    IDLE,
    LOADING,
    READY,
    FAILED,
    OFFLINE
}

/**
 * Centralized manager for Google AdMob SDK and UMP Consent.
 * Handles UMP consent completion prior to MobileAds initialization and ad loading,
 * network awareness, ad preloading with strict timeouts so loading states never stick,
 * 4-hour cache expiration refresh, 90-second interstitial cooldowns, Level 1 skip,
 * and ad-free bypass.
 */
object AdManager {
    private const val TAG = "WebtopiaAdManager"
    private const val MAX_PRELOAD_RETRIES = 2
    private const val RETRY_DELAY_MS = 4_000L
    private const val INIT_TIMEOUT_MS = 6_000L

    private var isInitialized = false
    private val isInitializingMobileAds = AtomicBoolean(false)
    private var isUmpRequestInFlight = false
    private var hasCompletedUmp = false
    private var isNetworkCallbackRegistered = false

    private var rewardedAd: RewardedAd? = null
    private var interstitialAd: InterstitialAd? = null

    private var rewardedLoadedAtMs: Long = 0L
    private var interstitialLoadedAtMs: Long = 0L
    private var lastInterstitialShownAtMs: Long = 0L

    private var rewardedRetryCount = 0
    private var interstitialRetryCount = 0

    private var rewardedLoadGeneration = 0L
    private var interstitialLoadGeneration = 0L
    private var rewardedTimeoutRunnable: Runnable? = null
    private var interstitialTimeoutRunnable: Runnable? = null
    private var umpTimeoutRunnable: Runnable? = null
    private var mobileAdsInitTimeoutRunnable: Runnable? = null

    private var isRewardedShowing = false
    private var isInterstitialShowing = false

    private data class PendingRewardedShow(
        val activityRef: WeakReference<Activity>,
        val onRewardEarned: (amount: Int, type: String) -> Unit,
        val onDismissedOrFailed: () -> Unit,
        val onAdUnavailable: ((String) -> Unit)?
    )

    private var pendingRewardedShow: PendingRewardedShow? = null

    private fun isActivitySafeForUi(activity: Activity?): Boolean {
        if (activity == null || activity.isFinishing || activity.isDestroyed) return false
        return if (activity is ComponentActivity) {
            activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        } else {
            true
        }
    }

    private val _isRewardedAdLoaded = MutableStateFlow(false)
    val isRewardedAdLoaded: StateFlow<Boolean> = _isRewardedAdLoaded.asStateFlow()

    private val _isInterstitialAdLoaded = MutableStateFlow(false)
    val isInterstitialAdLoaded: StateFlow<Boolean> = _isInterstitialAdLoaded.asStateFlow()

    private val _rewardedAdState = MutableStateFlow(AdLoadState.IDLE)
    val rewardedAdState: StateFlow<AdLoadState> = _rewardedAdState.asStateFlow()

    private val _interstitialAdState = MutableStateFlow(AdLoadState.IDLE)
    val interstitialAdState: StateFlow<AdLoadState> = _interstitialAdState.asStateFlow()

    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _isAdFreeUser = MutableStateFlow(false)
    val isAdFreeUser: StateFlow<Boolean> = _isAdFreeUser.asStateFlow()

    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _isPrivacyOptionsRequired = MutableStateFlow(false)
    val isPrivacyOptionsRequired: StateFlow<Boolean> = _isPrivacyOptionsRequired.asStateFlow()

    private var isRewardedLoading = false
    private var isInterstitialLoading = false

    fun setAdFreeUser(adFree: Boolean) {
        _isAdFreeUser.value = adFree
        if (adFree) {
            cancelInterstitialTimeout()
            isInterstitialLoading = false
            interstitialAd = null
            interstitialLoadedAtMs = 0L
            _isInterstitialAdLoaded.value = false
            _interstitialAdState.value = AdLoadState.IDLE
        }
    }

    fun initialize(activity: Activity) {
        val appContext = activity.applicationContext
        registerNetworkMonitor(appContext)
        refreshNetworkStatus(appContext)

        if (isInitialized) {
            refreshExpiredAdsIfNeeded(appContext)
            return
        }
        if (isUmpRequestInFlight) return

        try {
            isUmpRequestInFlight = true
            val consentInformation = UserMessagingPlatform.getConsentInformation(activity)
            val params = ConsentRequestParameters.Builder()
                .setTagForUnderAgeOfConsent(false)
                .build()

            scheduleUmpTimeout(appContext, consentInformation)

            consentInformation.requestConsentInfoUpdate(
                activity,
                params,
                {
                    if (!isActivitySafeForUi(activity)) {
                        cancelUmpTimeout()
                        isUmpRequestInFlight = false
                        updateConsentFlags(consentInformation)
                        if (consentInformation.canRequestAds() || !AdConstants.isReleaseMode) {
                            hasCompletedUmp = true
                            _canRequestAds.value = true
                            initializeMobileAds(appContext)
                        } else {
                            clearStuckRewardedLoadingOnConsentUnavailable()
                        }
                        return@requestConsentInfoUpdate
                    }
                    try {
                        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                            cancelUmpTimeout()
                            isUmpRequestInFlight = false
                            hasCompletedUmp = true
                            if (formError != null) {
                                Log.w(TAG, "UMP consent form warning: ${formError.message}")
                            }
                            updateConsentFlags(consentInformation)
                            if (consentInformation.canRequestAds() || (!AdConstants.isReleaseMode && _isOnline.value)) {
                                _canRequestAds.value = true
                                initializeMobileAds(appContext)
                            } else {
                                Log.w(TAG, "UMP consent does not allow ad requests yet")
                                clearStuckRewardedLoadingOnConsentUnavailable()
                            }
                        }
                    } catch (e: Throwable) {
                        cancelUmpTimeout()
                        isUmpRequestInFlight = false
                        hasCompletedUmp = true
                        _canRequestAds.value = consentInformation.canRequestAds() || !AdConstants.isReleaseMode
                        Log.w(TAG, "UMP consent form failed safely: ${e.message}")
                        if (_canRequestAds.value) {
                            initializeMobileAds(appContext)
                        } else {
                            clearStuckRewardedLoadingOnConsentUnavailable()
                        }
                    }
                },
                { requestConsentError ->
                    cancelUmpTimeout()
                    isUmpRequestInFlight = false
                    Log.w(TAG, "UMP consent info update failed: ${requestConsentError.message}")
                    updateConsentFlags(consentInformation)
                    if (consentInformation.canRequestAds() || (!AdConstants.isReleaseMode && _isOnline.value)) {
                        hasCompletedUmp = true
                        _canRequestAds.value = true
                        initializeMobileAds(appContext)
                    } else {
                        clearStuckRewardedLoadingOnConsentUnavailable()
                    }
                }
            )
        } catch (e: Throwable) {
            cancelUmpTimeout()
            isUmpRequestInFlight = false
            hasCompletedUmp = true
            _canRequestAds.value = !AdConstants.isReleaseMode
            Log.w(TAG, "UMP unavailable in current environment, handling fallback safely", e)
            if (_canRequestAds.value) {
                initializeMobileAds(appContext)
            } else {
                clearStuckRewardedLoadingOnConsentUnavailable()
            }
        }
    }

    fun initialize(context: Context) {
        val appContext = context.applicationContext
        registerNetworkMonitor(appContext)
        refreshNetworkStatus(appContext)
        if (!hasCompletedUmp && !AdConstants.isReleaseMode) {
            hasCompletedUmp = true
            _canRequestAds.value = true
        }
        if (hasCompletedUmp) {
            initializeMobileAds(appContext)
        }
    }

    private fun scheduleUmpTimeout(appContext: Context, consentInformation: ConsentInformation) {
        cancelUmpTimeout()
        val timeout = Runnable {
            if (isUmpRequestInFlight) {
                Log.w(TAG, "UMP consent request timed out after ${INIT_TIMEOUT_MS}ms")
                isUmpRequestInFlight = false
                updateConsentFlags(consentInformation)
                if (consentInformation.canRequestAds() || (!AdConstants.isReleaseMode && _isOnline.value)) {
                    hasCompletedUmp = true
                    _canRequestAds.value = true
                    initializeMobileAds(appContext)
                } else {
                    clearStuckRewardedLoadingOnConsentUnavailable()
                }
            }
        }
        umpTimeoutRunnable = timeout
        postDelayedOnMain(INIT_TIMEOUT_MS, timeout)
    }

    private fun cancelUmpTimeout() {
        umpTimeoutRunnable?.let { removeMainCallbacks(it) }
        umpTimeoutRunnable = null
    }

    private fun clearStuckRewardedLoadingOnConsentUnavailable() {
        isRewardedLoading = false
        if (rewardedAd == null) {
            _rewardedAdState.value = if (_isOnline.value) AdLoadState.FAILED else AdLoadState.OFFLINE
        }
        failPendingRewardedShow("Ad consent is not available right now. Please try again.")
    }

    private fun updateConsentFlags(consentInformation: ConsentInformation) {
        try {
            _canRequestAds.value = consentInformation.canRequestAds()
            _isPrivacyOptionsRequired.value =
                consentInformation.privacyOptionsRequirementStatus ==
                    ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        } catch (e: Throwable) {
            Log.w(TAG, "Unable to read UMP consent flags safely: ${e.message}")
        }
    }

    private fun initializeMobileAds(context: Context) {
        val appContext = context.applicationContext
        if (isInitialized) {
            refreshExpiredAdsIfNeeded(appContext)
            return
        }
        if (!isInitializingMobileAds.compareAndSet(false, true)) {
            return
        }

        val initTimeout = Runnable {
            if (isInitializingMobileAds.compareAndSet(true, false) && !isInitialized) {
                Log.w(TAG, "MobileAds initialization timed out after ${INIT_TIMEOUT_MS}ms")
                isRewardedLoading = false
                isInterstitialLoading = false
                _rewardedAdState.value = if (_isOnline.value) AdLoadState.FAILED else AdLoadState.OFFLINE
                _interstitialAdState.value = if (_isOnline.value) AdLoadState.FAILED else AdLoadState.OFFLINE
                failPendingRewardedShow("Ad service timed out. Please try again.")
            }
        }
        mobileAdsInitTimeoutRunnable = initTimeout
        postDelayedOnMain(INIT_TIMEOUT_MS, initTimeout)

        try {
            MobileAds.initialize(appContext) { status ->
                cancelMobileAdsInitTimeout()
                Log.d(TAG, "MobileAds initialized for ${AdConstants.PACKAGE_NAME}: $status")
                isInitialized = true
                isInitializingMobileAds.set(false)
                _canRequestAds.value = true
                preloadRewardedAd(appContext)
                if (!_isAdFreeUser.value) {
                    preloadInterstitialAd(appContext)
                }
            }
        } catch (e: Throwable) {
            cancelMobileAdsInitTimeout()
            isInitializingMobileAds.set(false)
            isRewardedLoading = false
            isInterstitialLoading = false
            _rewardedAdState.value = AdLoadState.FAILED
            _interstitialAdState.value = AdLoadState.FAILED
            Log.e(TAG, "Failed to initialize MobileAds", e)
            failPendingRewardedShow("Sponsor ads are unavailable in this environment.")
        }
    }

    private fun cancelMobileAdsInitTimeout() {
        mobileAdsInitTimeoutRunnable?.let { removeMainCallbacks(it) }
        mobileAdsInitTimeoutRunnable = null
    }

    fun showPrivacyOptionsForm(
        activity: Activity,
        onComplete: (message: String) -> Unit
    ) {
        refreshNetworkStatus(activity)
        if (!isActivitySafeForUi(activity)) {
            onComplete("Privacy settings saved for this session.")
            return
        }
        try {
            val consentInformation = UserMessagingPlatform.getConsentInformation(activity)
            UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
                updateConsentFlags(consentInformation)
                if (formError != null) {
                    val msg = if (!_isOnline.value) {
                        "Privacy preferences unavailable offline. Connect to the internet to update consent."
                    } else {
                        "Privacy choices are currently up to date."
                    }
                    Log.w(TAG, "showPrivacyOptionsForm: ${formError.message}")
                    onComplete(msg)
                } else {
                    hasCompletedUmp = true
                    if (consentInformation.canRequestAds()) {
                        initializeMobileAds(activity.applicationContext)
                    }
                    onComplete("Privacy and ad preferences updated.")
                }
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Unable to show UMP privacy options form", e)
            onComplete("Privacy settings saved for this session.")
        }
    }

    fun isCacheExpired(loadedAtMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (loadedAtMs <= 0L) return true
        return (nowMs - loadedAtMs) >= AdConstants.AD_CACHE_EXPIRATION_MS
    }

    fun isInterstitialEligible(
        challengeLevel: Int,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (_isAdFreeUser.value) return false
        if (challengeLevel <= 1) return false
        if (lastInterstitialShownAtMs > 0L &&
            (nowMs - lastInterstitialShownAtMs) < AdConstants.INTERSTITIAL_COOLDOWN_MS
        ) {
            return false
        }
        return true
    }

    fun refreshExpiredAdsIfNeeded(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val appContext = context.applicationContext
        if (!isInitialized) return

        if (rewardedAd != null && isCacheExpired(rewardedLoadedAtMs, nowMs)) {
            Log.d(TAG, "Rewarded ad cache expired (>4h), refreshing")
            rewardedAd = null
            rewardedLoadedAtMs = 0L
            _isRewardedAdLoaded.value = false
            _rewardedAdState.value = AdLoadState.IDLE
        }
        if (rewardedAd == null && !isRewardedLoading) {
            rewardedRetryCount = 0
            preloadRewardedAd(appContext)
        }

        if (!_isAdFreeUser.value) {
            if (interstitialAd != null && isCacheExpired(interstitialLoadedAtMs, nowMs)) {
                Log.d(TAG, "Interstitial ad cache expired (>4h), refreshing")
                interstitialAd = null
                interstitialLoadedAtMs = 0L
                _isInterstitialAdLoaded.value = false
                _interstitialAdState.value = AdLoadState.IDLE
            }
            if (interstitialAd == null && !isInterstitialLoading) {
                interstitialRetryCount = 0
                preloadInterstitialAd(appContext)
            }
        }
    }

    fun ensureRewardedPreloaded(context: Context) {
        val appContext = context.applicationContext
        if (!refreshNetworkStatus(appContext)) {
            if (rewardedAd == null) {
                _rewardedAdState.value = AdLoadState.OFFLINE
            }
            return
        }
        val activity = context.findActivity()
        if (!isInitialized) {
            if (activity != null) {
                if (!isUmpRequestInFlight) {
                    initialize(activity)
                } else {
                    _rewardedAdState.value = AdLoadState.LOADING
                }
            } else {
                initialize(appContext)
            }
            return
        }
        refreshExpiredAdsIfNeeded(appContext)
    }

    fun preloadRewardedAd(context: Context) {
        val appContext = context.applicationContext
        if (!refreshNetworkStatus(appContext)) {
            isRewardedLoading = false
            cancelRewardedTimeout()
            if (rewardedAd == null) {
                _rewardedAdState.value = AdLoadState.OFFLINE
            }
            failPendingRewardedShow("Ad unavailable offline. Connect to the internet and try again.")
            return
        }
        if (!isInitialized) {
            if (!isUmpRequestInFlight && !isInitializingMobileAds.get()) {
                if (_canRequestAds.value || !AdConstants.isReleaseMode) {
                    _rewardedAdState.value = AdLoadState.LOADING
                    initializeMobileAds(appContext)
                } else {
                    isRewardedLoading = false
                    _rewardedAdState.value = AdLoadState.FAILED
                    failPendingRewardedShow("No sponsor clip available right now.")
                }
            } else {
                _rewardedAdState.value = AdLoadState.LOADING
            }
            return
        }
        val readyAd = rewardedAd
        if (readyAd != null && !isCacheExpired(rewardedLoadedAtMs)) {
            isRewardedLoading = false
            cancelRewardedTimeout()
            _rewardedAdState.value = AdLoadState.READY
            val pending = pendingRewardedShow
            pendingRewardedShow = null
            if (pending != null) {
                val pendingActivity = pending.activityRef.get()
                if (pendingActivity != null && isActivitySafeForUi(pendingActivity)) {
                    showLoadedRewardedAd(
                        activity = pendingActivity,
                        ad = readyAd,
                        onRewardEarned = pending.onRewardEarned,
                        onDismissedOrFailed = pending.onDismissedOrFailed,
                        onAdUnavailable = pending.onAdUnavailable
                    )
                } else {
                    pending.onDismissedOrFailed()
                }
            }
            return
        }
        if (isRewardedLoading) return

        rewardedAd = null
        _isRewardedAdLoaded.value = false
        isRewardedLoading = true
        _rewardedAdState.value = AdLoadState.LOADING

        val generation = ++rewardedLoadGeneration
        scheduleRewardedTimeout(generation)

        try {
            val adRequest = AdRequest.Builder().build()
            RewardedAd.load(
                appContext,
                AdConstants.REWARDED_AD_UNIT_ID,
                adRequest,
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        cancelRewardedTimeout()
                        Log.d(TAG, "Rewarded ad loaded successfully (${AdConstants.REWARDED_AD_UNIT_ID})")
                        rewardedAd = ad
                        rewardedLoadedAtMs = System.currentTimeMillis()
                        rewardedRetryCount = 0
                        _isRewardedAdLoaded.value = true
                        _rewardedAdState.value = AdLoadState.READY
                        isRewardedLoading = false

                        val pending = pendingRewardedShow
                        pendingRewardedShow = null
                        val pendingActivity = pending?.activityRef?.get()
                        if (pending != null && rewardedLoadGeneration == generation && pendingActivity != null && isActivitySafeForUi(pendingActivity)) {
                            showLoadedRewardedAd(
                                activity = pendingActivity,
                                ad = ad,
                                onRewardEarned = pending.onRewardEarned,
                                onDismissedOrFailed = pending.onDismissedOrFailed,
                                onAdUnavailable = pending.onAdUnavailable
                            )
                        } else {
                            pending?.onDismissedOrFailed?.invoke()
                        }
                    }

                    override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                        cancelRewardedTimeout()
                        Log.w(
                            TAG,
                            "Rewarded ad failed to load (code=${loadAdError.code}, domain=${loadAdError.domain}): ${loadAdError.message}"
                        )
                        rewardedAd = null
                        rewardedLoadedAtMs = 0L
                        _isRewardedAdLoaded.value = false
                        _rewardedAdState.value =
                            if (_isOnline.value) AdLoadState.FAILED else AdLoadState.OFFLINE
                        isRewardedLoading = false

                        failPendingRewardedShow("No sponsor clip available right now.")
                        scheduleRewardedReload(appContext)
                    }
                }
            )
        } catch (e: Throwable) {
            cancelRewardedTimeout()
            Log.e(TAG, "Exception loading rewarded ad", e)
            isRewardedLoading = false
            rewardedAd = null
            _isRewardedAdLoaded.value = false
            _rewardedAdState.value = AdLoadState.FAILED
            failPendingRewardedShow("No sponsor clip available right now.")
        }
    }

    private fun scheduleRewardedTimeout(generation: Long) {
        cancelRewardedTimeout()
        val timeout = Runnable {
            if (rewardedLoadGeneration == generation && isRewardedLoading) {
                Log.w(TAG, "Rewarded ad load timed out after ${AdConstants.AD_LOAD_TIMEOUT_MS}ms")
                isRewardedLoading = false
                rewardedAd = null
                rewardedLoadedAtMs = 0L
                _isRewardedAdLoaded.value = false
                _rewardedAdState.value = if (_isOnline.value) AdLoadState.FAILED else AdLoadState.OFFLINE
                failPendingRewardedShow("No sponsor clip available right now.")
            }
        }
        rewardedTimeoutRunnable = timeout
        postDelayedOnMain(AdConstants.AD_LOAD_TIMEOUT_MS, timeout)
    }

    private fun cancelRewardedTimeout() {
        rewardedTimeoutRunnable?.let { removeMainCallbacks(it) }
        rewardedTimeoutRunnable = null
    }

    private fun failPendingRewardedShow(reason: String) {
        val pending = pendingRewardedShow ?: return
        pendingRewardedShow = null
        pending.onAdUnavailable?.invoke(reason)
        pending.onDismissedOrFailed()
    }

    private fun scheduleRewardedReload(appContext: Context) {
        if (!_isOnline.value || rewardedRetryCount >= MAX_PRELOAD_RETRIES) return
        rewardedRetryCount++
        val delayMs = RETRY_DELAY_MS * rewardedRetryCount
        postDelayedOnMain(
            delayMs,
            Runnable {
                if (rewardedAd == null && !isRewardedLoading && _isOnline.value) {
                    Log.d(TAG, "Reloading rewarded ad after load failure (attempt $rewardedRetryCount)")
                    preloadRewardedAd(appContext)
                }
            }
        )
    }

    fun showRewardedAd(
        activity: Activity,
        onRewardEarned: (amount: Int, type: String) -> Unit,
        onDismissedOrFailed: () -> Unit = {},
        onAdUnavailable: ((String) -> Unit)? = null
    ) {
        if (!isActivitySafeForUi(activity) || isRewardedShowing) {
            onDismissedOrFailed()
            return
        }

        val appContext = activity.applicationContext
        if (!refreshNetworkStatus(appContext)) {
            isRewardedLoading = false
            _rewardedAdState.value = AdLoadState.OFFLINE
            onAdUnavailable?.invoke("Ad unavailable offline. Connect to the internet and try again.")
            onDismissedOrFailed()
            return
        }

        if (rewardedAd != null && isCacheExpired(rewardedLoadedAtMs)) {
            Log.d(TAG, "Cached rewarded ad expired before show, reloading")
            rewardedAd = null
            rewardedLoadedAtMs = 0L
            _isRewardedAdLoaded.value = false
        }

        val currentAd = rewardedAd
        if (currentAd != null) {
            showLoadedRewardedAd(
                activity = activity,
                ad = currentAd,
                onRewardEarned = onRewardEarned,
                onDismissedOrFailed = onDismissedOrFailed,
                onAdUnavailable = onAdUnavailable
            )
        } else {
            Log.d(TAG, "Rewarded ad not cached yet, loading on demand before showing")
            pendingRewardedShow?.onDismissedOrFailed?.invoke()
            rewardedRetryCount = 0
            pendingRewardedShow = PendingRewardedShow(
                activityRef = WeakReference(activity),
                onRewardEarned = onRewardEarned,
                onDismissedOrFailed = onDismissedOrFailed,
                onAdUnavailable = onAdUnavailable
            )
            if (!isInitialized) {
                _rewardedAdState.value = AdLoadState.LOADING
                initialize(activity)
                if (!isInitialized && !isUmpRequestInFlight && !isInitializingMobileAds.get()) {
                    _rewardedAdState.value = AdLoadState.FAILED
                    failPendingRewardedShow("Sponsor ads are unavailable right now. Please try again.")
                }
            } else {
                preloadRewardedAd(appContext)
            }
        }
    }

    private fun showLoadedRewardedAd(
        activity: Activity,
        ad: RewardedAd,
        onRewardEarned: (amount: Int, type: String) -> Unit,
        onDismissedOrFailed: () -> Unit,
        onAdUnavailable: ((String) -> Unit)?
    ) {
        if (!isActivitySafeForUi(activity)) {
            onDismissedOrFailed()
            return
        }
        val appContext = activity.applicationContext
        val finished = AtomicBoolean(false)
        val rewardGranted = AtomicBoolean(false)
        isRewardedShowing = true

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                Log.d(TAG, "Rewarded ad showed full-screen content")
                SoundManager.setFullScreenAdShowing(appContext, true)
            }

            override fun onAdImpression() {
                Log.d(TAG, "Rewarded ad impression logged")
            }

            override fun onAdClicked() {
                Log.d(TAG, "Rewarded ad clicked")
            }

            override fun onAdDismissedFullScreenContent() {
                Log.d(TAG, "Rewarded ad dismissed by user")
                SoundManager.setFullScreenAdShowing(appContext, false)
                isRewardedShowing = false
                isRewardedLoading = false
                rewardedAd = null
                rewardedLoadedAtMs = 0L
                rewardedRetryCount = 0
                _isRewardedAdLoaded.value = false
                _rewardedAdState.value = AdLoadState.IDLE
                if (finished.compareAndSet(false, true)) {
                    onDismissedOrFailed()
                }
                preloadRewardedAd(appContext)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.e(
                    TAG,
                    "Rewarded ad failed to show (code=${adError.code}, domain=${adError.domain}): ${adError.message}"
                )
                SoundManager.setFullScreenAdShowing(appContext, false)
                isRewardedShowing = false
                isRewardedLoading = false
                rewardedAd = null
                rewardedLoadedAtMs = 0L
                rewardedRetryCount = 0
                _isRewardedAdLoaded.value = false
                _rewardedAdState.value = AdLoadState.FAILED
                onAdUnavailable?.invoke("No sponsor clip available right now.")
                if (finished.compareAndSet(false, true)) {
                    onDismissedOrFailed()
                }
                preloadRewardedAd(appContext)
            }
        }

        try {
            SoundManager.setFullScreenAdShowing(appContext, true)
            ad.show(activity) { rewardItem ->
                Log.d(TAG, "User earned reward: ${rewardItem.amount} ${rewardItem.type}")
                if (rewardGranted.compareAndSet(false, true)) {
                    onRewardEarned(rewardItem.amount, rewardItem.type)
                }
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Exception showing rewarded ad", e)
            SoundManager.setFullScreenAdShowing(appContext, false)
            isRewardedShowing = false
            isRewardedLoading = false
            rewardedAd = null
            rewardedLoadedAtMs = 0L
            _isRewardedAdLoaded.value = false
            _rewardedAdState.value = AdLoadState.FAILED
            onAdUnavailable?.invoke("Unable to display sponsor ad right now.")
            if (finished.compareAndSet(false, true)) {
                onDismissedOrFailed()
            }
            preloadRewardedAd(appContext)
        }
    }

    fun preloadInterstitialAd(context: Context) {
        if (_isAdFreeUser.value) return
        val appContext = context.applicationContext
        if (!refreshNetworkStatus(appContext)) {
            isInterstitialLoading = false
            cancelInterstitialTimeout()
            if (interstitialAd == null) {
                _interstitialAdState.value = AdLoadState.OFFLINE
            }
            return
        }
        if (!isInitialized) {
            if (!isUmpRequestInFlight && !isInitializingMobileAds.get() &&
                (_canRequestAds.value || !AdConstants.isReleaseMode)
            ) {
                initializeMobileAds(appContext)
            }
            return
        }
        if (interstitialAd != null && !isCacheExpired(interstitialLoadedAtMs)) {
            isInterstitialLoading = false
            cancelInterstitialTimeout()
            _interstitialAdState.value = AdLoadState.READY
            return
        }
        if (isInterstitialLoading) return

        interstitialAd = null
        _isInterstitialAdLoaded.value = false
        isInterstitialLoading = true
        _interstitialAdState.value = AdLoadState.LOADING

        val generation = ++interstitialLoadGeneration
        scheduleInterstitialTimeout(generation)

        try {
            val adRequest = AdRequest.Builder().build()
            InterstitialAd.load(
                appContext,
                AdConstants.INTERSTITIAL_AD_UNIT_ID,
                adRequest,
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        cancelInterstitialTimeout()
                        Log.d(TAG, "Interstitial ad loaded successfully (${AdConstants.INTERSTITIAL_AD_UNIT_ID})")
                        interstitialAd = ad
                        interstitialLoadedAtMs = System.currentTimeMillis()
                        interstitialRetryCount = 0
                        _isInterstitialAdLoaded.value = true
                        _interstitialAdState.value = AdLoadState.READY
                        isInterstitialLoading = false
                    }

                    override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                        cancelInterstitialTimeout()
                        Log.w(
                            TAG,
                            "Interstitial ad failed to load (code=${loadAdError.code}, domain=${loadAdError.domain}): ${loadAdError.message}"
                        )
                        interstitialAd = null
                        interstitialLoadedAtMs = 0L
                        _isInterstitialAdLoaded.value = false
                        _interstitialAdState.value =
                            if (_isOnline.value) AdLoadState.FAILED else AdLoadState.OFFLINE
                        isInterstitialLoading = false
                        scheduleInterstitialReload(appContext)
                    }
                }
            )
        } catch (e: Throwable) {
            cancelInterstitialTimeout()
            Log.e(TAG, "Exception loading interstitial ad", e)
            isInterstitialLoading = false
            interstitialAd = null
            _isInterstitialAdLoaded.value = false
            _interstitialAdState.value = AdLoadState.FAILED
        }
    }

    private fun scheduleInterstitialTimeout(generation: Long) {
        cancelInterstitialTimeout()
        val timeout = Runnable {
            if (interstitialLoadGeneration == generation && isInterstitialLoading) {
                Log.w(TAG, "Interstitial ad load timed out after ${AdConstants.AD_LOAD_TIMEOUT_MS}ms")
                isInterstitialLoading = false
                interstitialAd = null
                interstitialLoadedAtMs = 0L
                _isInterstitialAdLoaded.value = false
                _interstitialAdState.value = if (_isOnline.value) AdLoadState.FAILED else AdLoadState.OFFLINE
            }
        }
        interstitialTimeoutRunnable = timeout
        postDelayedOnMain(AdConstants.AD_LOAD_TIMEOUT_MS, timeout)
    }

    private fun cancelInterstitialTimeout() {
        interstitialTimeoutRunnable?.let { removeMainCallbacks(it) }
        interstitialTimeoutRunnable = null
    }

    private fun scheduleInterstitialReload(appContext: Context) {
        if (_isAdFreeUser.value || !_isOnline.value || interstitialRetryCount >= MAX_PRELOAD_RETRIES) {
            return
        }
        interstitialRetryCount++
        val delayMs = RETRY_DELAY_MS * interstitialRetryCount
        postDelayedOnMain(
            delayMs,
            Runnable {
                if (!_isAdFreeUser.value && interstitialAd == null && !isInterstitialLoading && _isOnline.value) {
                    Log.d(TAG, "Reloading interstitial ad after load failure (attempt $interstitialRetryCount)")
                    preloadInterstitialAd(appContext)
                }
            }
        )
    }

    fun showInterstitialAdIfEligible(
        activity: Activity,
        challengeLevel: Int,
        onDismissed: () -> Unit
    ) {
        val now = System.currentTimeMillis()
        if (!isInterstitialEligible(challengeLevel, now)) {
            Log.d(
                TAG,
                "Interstitial skipped (adFree=${_isAdFreeUser.value}, level=$challengeLevel, cooldown=${now - lastInterstitialShownAtMs}ms)"
            )
            onDismissed()
            return
        }
        showInterstitialAd(activity, onDismissed)
    }

    fun showInterstitialAd(
        activity: Activity,
        onDismissed: () -> Unit
    ) {
        if (_isAdFreeUser.value || !isActivitySafeForUi(activity) || isInterstitialShowing) {
            onDismissed()
            return
        }
        val appContext = activity.applicationContext
        if (!refreshNetworkStatus(appContext)) {
            isInterstitialLoading = false
            _interstitialAdState.value = AdLoadState.OFFLINE
            onDismissed()
            return
        }

        if (interstitialAd != null && isCacheExpired(interstitialLoadedAtMs)) {
            Log.d(TAG, "Cached interstitial ad expired before show, reloading")
            interstitialAd = null
            interstitialLoadedAtMs = 0L
            _isInterstitialAdLoaded.value = false
        }

        val currentAd = interstitialAd
        if (currentAd != null) {
            val finished = AtomicBoolean(false)
            isInterstitialShowing = true
            currentAd.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdShowedFullScreenContent() {
                    Log.d(TAG, "Interstitial ad showed full-screen content")
                    SoundManager.setFullScreenAdShowing(appContext, true)
                }

                override fun onAdImpression() {
                    Log.d(TAG, "Interstitial ad impression logged")
                }

                override fun onAdDismissedFullScreenContent() {
                    Log.d(TAG, "Interstitial ad dismissed")
                    SoundManager.setFullScreenAdShowing(appContext, false)
                    isInterstitialShowing = false
                    isInterstitialLoading = false
                    lastInterstitialShownAtMs = System.currentTimeMillis()
                    interstitialAd = null
                    interstitialLoadedAtMs = 0L
                    interstitialRetryCount = 0
                    _isInterstitialAdLoaded.value = false
                    _interstitialAdState.value = AdLoadState.IDLE
                    if (finished.compareAndSet(false, true)) {
                        onDismissed()
                    }
                    preloadInterstitialAd(appContext)
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    Log.e(
                        TAG,
                        "Interstitial ad failed to show (code=${adError.code}, domain=${adError.domain}): ${adError.message}"
                    )
                    SoundManager.setFullScreenAdShowing(appContext, false)
                    isInterstitialShowing = false
                    isInterstitialLoading = false
                    interstitialAd = null
                    interstitialLoadedAtMs = 0L
                    interstitialRetryCount = 0
                    _isInterstitialAdLoaded.value = false
                    _interstitialAdState.value = AdLoadState.FAILED
                    if (finished.compareAndSet(false, true)) {
                        onDismissed()
                    }
                    preloadInterstitialAd(appContext)
                }
            }
            try {
                SoundManager.setFullScreenAdShowing(appContext, true)
                currentAd.show(activity)
            } catch (e: Throwable) {
                Log.e(TAG, "Exception showing interstitial ad", e)
                SoundManager.setFullScreenAdShowing(appContext, false)
                isInterstitialShowing = false
                isInterstitialLoading = false
                interstitialAd = null
                interstitialLoadedAtMs = 0L
                _isInterstitialAdLoaded.value = false
                _interstitialAdState.value = AdLoadState.FAILED
                if (finished.compareAndSet(false, true)) {
                    onDismissed()
                }
                preloadInterstitialAd(appContext)
            }
        } else {
            interstitialRetryCount = 0
            preloadInterstitialAd(appContext)
            onDismissed()
        }
    }

    fun refreshNetworkStatus(context: Context): Boolean {
        val online = isNetworkAvailable(context)
        _isOnline.value = online
        if (!online) {
            isRewardedLoading = false
            isInterstitialLoading = false
            if (rewardedAd == null) _rewardedAdState.value = AdLoadState.OFFLINE
            if (interstitialAd == null) _interstitialAdState.value = AdLoadState.OFFLINE
        }
        return online
    }

    private fun isNetworkAvailable(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return false
            val capabilities = cm.getNetworkCapabilities(network) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Throwable) {
            true
        }
    }

    private fun registerNetworkMonitor(context: Context) {
        if (isNetworkCallbackRegistered) return
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(
                request,
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        _isOnline.value = true
                        rewardedRetryCount = 0
                        interstitialRetryCount = 0
                        refreshExpiredAdsIfNeeded(context)
                    }

                    override fun onLost(network: Network) {
                        val stillOnline = isNetworkAvailable(context)
                        _isOnline.value = stillOnline
                        if (!stillOnline) {
                            isRewardedLoading = false
                            isInterstitialLoading = false
                            if (rewardedAd == null) _rewardedAdState.value = AdLoadState.OFFLINE
                            if (interstitialAd == null) _interstitialAdState.value = AdLoadState.OFFLINE
                        }
                    }
                }
            )
            isNetworkCallbackRegistered = true
        } catch (e: Throwable) {
            Log.w(TAG, "NetworkCallback registration skipped: ${e.message}")
        }
    }

    private fun postDelayedOnMain(delayMs: Long, runnable: Runnable) {
        try {
            Handler(Looper.getMainLooper()).postDelayed(runnable, delayMs)
        } catch (e: Throwable) {
            Log.w(TAG, "Unable to schedule delayed task on main looper: ${e.message}")
        }
    }

    private fun removeMainCallbacks(runnable: Runnable) {
        try {
            Handler(Looper.getMainLooper()).removeCallbacks(runnable)
        } catch (_: Throwable) {
            // Safe no-op on non-Android JVM tests
        }
    }

    internal fun resetForTesting() {
        cancelUmpTimeout()
        cancelMobileAdsInitTimeout()
        cancelRewardedTimeout()
        cancelInterstitialTimeout()
        isInitialized = false
        isInitializingMobileAds.set(false)
        isUmpRequestInFlight = false
        hasCompletedUmp = false
        isRewardedShowing = false
        isInterstitialShowing = false
        rewardedAd = null
        interstitialAd = null
        pendingRewardedShow = null
        rewardedLoadedAtMs = 0L
        interstitialLoadedAtMs = 0L
        lastInterstitialShownAtMs = 0L
        rewardedRetryCount = 0
        interstitialRetryCount = 0
        rewardedLoadGeneration = 0L
        interstitialLoadGeneration = 0L
        _isRewardedAdLoaded.value = false
        _isInterstitialAdLoaded.value = false
        _rewardedAdState.value = AdLoadState.IDLE
        _interstitialAdState.value = AdLoadState.IDLE
        _isOnline.value = true
        _isAdFreeUser.value = false
        _canRequestAds.value = false
        _isPrivacyOptionsRequired.value = false
        isRewardedLoading = false
        isInterstitialLoading = false
    }

    internal fun markInterstitialShownAtForTesting(timestampMs: Long) {
        lastInterstitialShownAtMs = timestampMs
    }
}

/**
 * Safely extracts Activity from Compose Context.
 */
fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
