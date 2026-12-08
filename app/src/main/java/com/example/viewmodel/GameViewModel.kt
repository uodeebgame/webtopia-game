package com.example.viewmodel

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.billing.BillingCatalog
import com.example.billing.BillingConnectionState
import com.example.billing.BillingDiagnostic
import com.example.billing.BillingManager
import com.example.billing.BillingUiEvent
import com.example.billing.ShopDisplayPrice
import com.example.data.cloud.CloudAccountInfo
import com.example.data.cloud.CloudAuthManager
import com.example.data.cloud.CloudSyncStatus
import com.example.data.model.Badge
import com.example.data.model.Challenge
import com.example.data.model.Currency
import com.example.data.model.GameDifficulty
import com.example.data.model.GameSettings
import com.example.data.model.PlayerProfile
import com.example.data.model.ShopCategory
import com.example.data.model.ShopItem
import com.example.data.model.TempleType
import com.example.data.repository.ChallengeRepository
import com.example.data.repository.ShopCatalog
import com.example.data.repository.UserPreferencesRepository
import com.example.ui.util.SoundManager
import com.example.ui.util.SoundType
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val safeHandler = CoroutineExceptionHandler { _, throwable ->
        android.util.Log.e("GameViewModel", "Unhandled coroutine error", throwable)
    }

    private val userPrefsRepo = UserPreferencesRepository(application.applicationContext)
    val challengeRepo = ChallengeRepository(application.applicationContext)

    val playerProfile: StateFlow<PlayerProfile> = userPrefsRepo.playerProfileFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = PlayerProfile()
        )

    val gameSettings: StateFlow<GameSettings> = userPrefsRepo.gameSettingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = GameSettings()
        )

    val billingConnectionState: StateFlow<BillingConnectionState> = BillingManager.connectionState
    val billingDiagnostic: StateFlow<BillingDiagnostic> = BillingManager.diagnosticState
    val liveOwnedPlayProductIds: StateFlow<Set<String>> = BillingManager.ownedNonConsumableIds
    val storeProductPrices: StateFlow<Map<String, String>> = BillingManager.productPrices
    val pendingProductIds: StateFlow<Set<String>> = BillingManager.pendingProductIds
    val activePurchasingProductId: StateFlow<String?> = BillingManager.activePurchasingProductId
    val isRestoringPurchases: StateFlow<Boolean> = BillingManager.isRestoringPurchases
    val billingEvents: SharedFlow<BillingUiEvent> = BillingManager.events

    val cloudAccount: StateFlow<CloudAccountInfo?> = CloudAuthManager.authAccountFlow(application.applicationContext)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = CloudAuthManager.currentAccount(application.applicationContext)
        )
    val cloudSyncStatus: StateFlow<CloudSyncStatus> = UserPreferencesRepository.syncStatus

    init {
        try {
            BillingManager.initialize(application.applicationContext, userPrefsRepo)
        } catch (e: Throwable) {
            android.util.Log.w("GameViewModel", "BillingManager init fallback: ${e.message}")
        }
        viewModelScope.launch(safeHandler) {
            gameSettings.collect { settings ->
                SoundManager.setMusicEnabled(getApplication(), settings.musicEnabled)
            }
        }
        viewModelScope.launch(safeHandler) {
            playerProfile.collect { profile ->
                com.example.ads.AdManager.setAdFreeUser(profile.effectiveAdFree)
            }
        }
        viewModelScope.launch(safeHandler) {
            cloudAccount.collect { account ->
                if (account != null) {
                    userPrefsRepo.syncWithCloud(account.uid)
                } else {
                    userPrefsRepo.markSignedOut()
                }
            }
        }
        viewModelScope.launch(safeHandler) {
            BillingManager.events.collect { event ->
                if (event is BillingUiEvent.PurchaseSuccess) {
                    playSfx(SoundType.PURCHASE_SUCCESS)
                    if (BillingCatalog.grantsAdFree(event.productId)) {
                        com.example.ads.AdManager.setAdFreeUser(true)
                    }
                }
            }
        }
    }

    val allBadges: List<Badge> by lazy {
        challengeRepo.getAllBadges()
    }

    val shopCatalogItems: List<ShopItem>
        get() = ShopCatalog.items

    fun isTempleUnlocked(templeType: TempleType): Boolean {
        val completed = playerProfile.value.completedLevels
        return when (templeType) {
            TempleType.HTML -> true // Always unlocked initially
            TempleType.CSS -> completed.contains("html_cap") ||
                completed.contains("dark-bug-siege-capstone") ||
                completed.any { it.startsWith("html_") && completed.size >= 3 }
            TempleType.JAVASCRIPT -> completed.contains("css_cap") ||
                completed.contains("dark-bug-corrupted-scroll-capstone") ||
                completed.any { it.startsWith("css_") && completed.size >= 6 }
        }
    }

    fun isLevelUnlocked(challenge: Challenge): Boolean {
        val completed = playerProfile.value.completedLevels
        val templeChallenges = challengeRepo.getChallengesForTemple(challenge.temple)

        // First level of unlocked temple is always unlocked
        val firstInTemple = templeChallenges.firstOrNull()?.id
        if (challenge.id == firstInTemple) {
            val templeType = TempleType.fromId(challenge.temple)
            return isTempleUnlocked(templeType)
        }

        // Capstone unlock condition: must have completed at least 3 levels in this temple
        if (challenge.isCapstone) {
            val nonCapstones = templeChallenges.filter { !it.isCapstone }.map { it.id }
            val completedInTemple = nonCapstones.count { completed.contains(it) }
            return completedInTemple >= 3 || nonCapstones.all { completed.contains(it) }
        }

        // Sequential progression or first in tier
        val index = templeChallenges.indexOfFirst { it.id == challenge.id }
        if (index <= 0) return true
        val prev = templeChallenges[index - 1]
        return completed.contains(prev.id) || completed.size >= index
    }

    fun getTempleProgress(templeType: TempleType): Float {
        val templeChallenges = challengeRepo.getChallengesForTemple(templeType.id)
        if (templeChallenges.isEmpty()) return 0f
        val completedCount = templeChallenges.count { playerProfile.value.completedLevels.contains(it.id) }
        return completedCount.toFloat() / templeChallenges.size
    }

    fun getTotalProgress(): Float {
        val all = challengeRepo.getAllChallenges()
        if (all.isEmpty()) return 0f
        val completedCount = all.count { playerProfile.value.completedLevels.contains(it.id) }
        return completedCount.toFloat() / all.size
    }

    fun toggleSound() {
        val current = gameSettings.value
        viewModelScope.launch(safeHandler) {
            userPrefsRepo.updateSettings(
                soundEnabled = !current.soundEnabled,
                musicEnabled = current.musicEnabled,
                difficulty = current.difficulty,
                showLineNumbers = current.showLineNumbers,
                currency = current.selectedCurrency,
                largeFontMode = current.largeFontMode,
                highContrastMode = current.highContrastMode,
                hapticsEnabled = current.hapticsEnabled
            )
        }
    }

    fun toggleMusic() {
        val current = gameSettings.value
        val newMusicState = !current.musicEnabled
        SoundManager.setMusicEnabled(getApplication(), newMusicState)
        viewModelScope.launch(safeHandler) {
            userPrefsRepo.updateSettings(
                soundEnabled = current.soundEnabled,
                musicEnabled = newMusicState,
                difficulty = current.difficulty,
                showLineNumbers = current.showLineNumbers,
                currency = current.selectedCurrency,
                largeFontMode = current.largeFontMode,
                highContrastMode = current.highContrastMode,
                hapticsEnabled = current.hapticsEnabled
            )
        }
    }

    fun toggleHaptics() {
        val current = gameSettings.value
        val newHapticsState = !current.hapticsEnabled
        viewModelScope.launch(safeHandler) {
            userPrefsRepo.toggleHaptics(newHapticsState)
            playSfx(SoundType.BUTTON_CLICK)
        }
    }

    fun setDifficulty(difficulty: GameDifficulty) {
        val current = gameSettings.value
        viewModelScope.launch(safeHandler) {
            userPrefsRepo.updateSettings(
                soundEnabled = current.soundEnabled,
                musicEnabled = current.musicEnabled,
                difficulty = difficulty,
                showLineNumbers = current.showLineNumbers,
                currency = current.selectedCurrency,
                largeFontMode = current.largeFontMode,
                highContrastMode = current.highContrastMode,
                hapticsEnabled = current.hapticsEnabled
            )
        }
    }

    fun toggleLargeFont(enabled: Boolean) {
        viewModelScope.launch(safeHandler) {
            userPrefsRepo.toggleLargeFont(enabled)
            playSfx(SoundType.BUTTON_CLICK)
        }
    }

    fun toggleHighContrast(enabled: Boolean) {
        viewModelScope.launch(safeHandler) {
            userPrefsRepo.toggleHighContrast(enabled)
            playSfx(SoundType.BUTTON_CLICK)
        }
    }

    fun toggleLineNumbers(enabled: Boolean) {
        viewModelScope.launch(safeHandler) {
            userPrefsRepo.toggleLineNumbers(enabled)
            playSfx(SoundType.BUTTON_CLICK)
        }
    }

    fun setCurrency(currency: Currency) {
        viewModelScope.launch(safeHandler) {
            userPrefsRepo.setCurrency(currency)
        }
    }

    fun isShopItemOwned(item: ShopItem): Boolean {
        val profile = playerProfile.value
        return BillingCatalog.isItemOwned(
            itemId = item.id,
            profilePurchasedIds = profile.purchasedItemIds,
            livePlayOwnedIds = liveOwnedPlayProductIds.value,
            isMasterTrainer = profile.isMasterTrainer,
            isAdFree = profile.effectiveAdFree
        )
    }

    fun launchBillingPurchase(activity: Activity, item: ShopItem) {
        if (isShopItemOwned(item)) {
            when (item.category) {
                ShopCategory.KAI_SKIN -> equipSkin(item.id)
                ShopCategory.EDITOR_THEME -> equipTheme(item.id)
                else -> playSfx(SoundType.BUTTON_CLICK)
            }
            return
        }
        playSfx(SoundType.BUTTON_CLICK)
        BillingManager.launchPurchaseFlow(
            activity = activity,
            productId = item.id,
            knownOwnedIds = playerProfile.value.purchasedItemIds
        )
    }

    fun restorePurchases() {
        playSfx(SoundType.BUTTON_CLICK)
        BillingManager.restorePurchases(isUserInitiated = true)
    }

    fun retryBillingConnection() {
        playSfx(SoundType.BUTTON_CLICK)
        BillingManager.reconnectAndRefresh()
    }

    fun clearShopTransientState() {
        BillingManager.clearTransientPurchaseState()
    }

    fun refreshStoreCatalog() {
        BillingManager.initialize(getApplication(), userPrefsRepo)
    }

    fun getDisplayPrice(
        item: ShopItem,
        storePrices: Map<String, String>,
        isInspectionMode: Boolean
    ): ShopDisplayPrice {
        return if (isInspectionMode) {
            BillingCatalog.formatDisplayPrice(
                item = item,
                storePrices = storePrices,
                fallbackCurrency = gameSettings.value.selectedCurrency,
                isInspectionMode = true,
                isOfflineOrUnavailable = false
            )
        } else {
            BillingManager.getDisplayPrice(
                item = item,
                fallbackCurrency = gameSettings.value.selectedCurrency,
                isInspectionMode = false
            )
        }
    }

    fun purchaseShopItem(item: ShopItem) {
        viewModelScope.launch(safeHandler) {
            userPrefsRepo.purchaseShopItem(item.id)
            if (BillingCatalog.grantsAdFree(item.id)) {
                com.example.ads.AdManager.setAdFreeUser(true)
            }
            playSfx(SoundType.PURCHASE_SUCCESS)
        }
    }

    fun equipSkin(skinId: String) {
        viewModelScope.launch(safeHandler) {
            userPrefsRepo.equipSkin(skinId)
            playSfx(SoundType.BUTTON_CLICK)
        }
    }

    fun equipTheme(themeId: String) {
        viewModelScope.launch(safeHandler) {
            userPrefsRepo.equipTheme(themeId)
            playSfx(SoundType.BUTTON_CLICK)
        }
    }

    fun addHintScrolls(amount: Int) {
        viewModelScope.launch(safeHandler) {
            userPrefsRepo.addHintScrolls(amount)
        }
    }

    fun addBonusXp(amount: Int) {
        viewModelScope.launch(safeHandler) {
            userPrefsRepo.addBonusXp(amount)
            playSfx(SoundType.SUCCESS_FANFARE)
        }
    }

    fun resetAllProgress() {
        viewModelScope.launch(safeHandler) {
            userPrefsRepo.resetAllProgress()
        }
    }

    fun syncCloudNow(uidOverride: String? = null) {
        val uid = uidOverride ?: cloudAccount.value?.uid ?: return
        viewModelScope.launch(safeHandler) {
            userPrefsRepo.syncWithCloud(uid)
        }
    }

    fun playSfx(type: SoundType) {
        SoundManager.playSound(type, gameSettings.value.soundEnabled)
    }
}
