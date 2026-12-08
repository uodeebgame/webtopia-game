package com.example.data.repository

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.billing.BillingCatalog
import com.example.billing.BillingManager
import com.example.data.cloud.CloudAuthManager
import com.example.data.cloud.CloudProgressRepository
import com.example.data.cloud.CloudSyncStatus
import com.example.data.cloud.CloudUserProgress
import com.example.data.model.Currency
import com.example.data.model.GameDifficulty
import com.example.data.model.GameSettings
import com.example.data.model.PlayerProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "webtopia_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler(
        produceNewData = { emptyPreferences() }
    )
)

class UserPreferencesRepository(private val context: Context) {

    companion object {
        private const val TAG = "UserPrefsRepo"
        private val _syncStatus = MutableStateFlow<CloudSyncStatus>(CloudSyncStatus.SignedOut)
        val syncStatus: StateFlow<CloudSyncStatus> = _syncStatus.asStateFlow()

        fun calculateLevelForXp(xp: Int): Int = when {
            xp >= 5500 -> 5
            xp >= 3500 -> 4
            xp >= 2200 -> 3
            xp >= 1200 -> 2
            else -> 1
        }

        fun mergeLocalAndRemote(local: PlayerProfile, remote: CloudUserProgress): PlayerProfile {
            val mergedXp = maxOf(local.xp, remote.xp.toInt().coerceAtLeast(0))
            val mergedLevel = maxOf(
                local.level,
                remote.level.toInt().coerceAtLeast(1),
                calculateLevelForXp(mergedXp)
            )
            val mergedCompleted = local.completedLevels + remote.completedLevels
            val mergedBadges = local.unlockedBadges + remote.unlockedBadges
            val mergedPurchased = BillingCatalog.expandOwnedEntitlements(
                local.purchasedItemIds + remote.purchasedItemIds
            )
            val mergedMasterTrainer = mergedPurchased.contains(BillingCatalog.PRODUCT_MASTER_TRAINER) || local.isMasterTrainer
            val mergedAdFree = mergedMasterTrainer ||
                mergedPurchased.contains(BillingCatalog.PRODUCT_REMOVE_ADS) ||
                local.isAdFree

            val preferredSkin = when {
                local.equippedSkinId != "skin_default" && mergedPurchased.contains(local.equippedSkinId) -> local.equippedSkinId
                mergedPurchased.contains(remote.equippedSkinId) && remote.equippedSkinId.isNotBlank() -> remote.equippedSkinId
                else -> "skin_default"
            }
            val preferredTheme = when {
                local.equippedThemeId != "theme_cyber" && mergedPurchased.contains(local.equippedThemeId) -> local.equippedThemeId
                mergedPurchased.contains(remote.equippedThemeId) && remote.equippedThemeId.isNotBlank() -> remote.equippedThemeId
                else -> "theme_cyber"
            }

            return PlayerProfile(
                xp = mergedXp,
                level = mergedLevel,
                completedLevels = mergedCompleted,
                unlockedBadges = mergedBadges,
                hintsUsed = maxOf(local.hintsUsed, remote.hintsUsed.toInt().coerceAtLeast(0)),
                totalAttempts = maxOf(local.totalAttempts, remote.totalAttempts.toInt().coerceAtLeast(0)),
                flawlessCompletions = maxOf(local.flawlessCompletions, remote.flawlessCompletions.toInt().coerceAtLeast(0)),
                purchasedItemIds = mergedPurchased,
                equippedSkinId = preferredSkin,
                equippedThemeId = preferredTheme,
                hintScrollsRemaining = maxOf(local.hintScrollsRemaining, remote.hintScrollsRemaining.toInt().coerceAtLeast(0)),
                isMasterTrainer = mergedMasterTrainer,
                isAdFree = mergedAdFree
            )
        }
    }

    private val cloudProgressRepo: CloudProgressRepository? by lazy {
        if (CloudAuthManager.isFirebaseAvailable(context)) {
            try {
                CloudProgressRepository(context.applicationContext)
            } catch (e: Throwable) {
                Log.w(TAG, "CloudProgressRepository unavailable: ${e.message}")
                null
            }
        } else {
            null
        }
    }

    private object Keys {
        val XP = intPreferencesKey("user_xp")
        val LEVEL = intPreferencesKey("user_level")
        val COMPLETED_LEVELS = stringSetPreferencesKey("completed_levels")
        val UNLOCKED_BADGES = stringSetPreferencesKey("unlocked_badges")
        val HINTS_USED = intPreferencesKey("hints_used")
        val TOTAL_ATTEMPTS = intPreferencesKey("total_attempts")
        val FLAWLESS_COMPLETIONS = intPreferencesKey("flawless_completions")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val DIFFICULTY = stringPreferencesKey("difficulty_mode")
        val SHOW_LINE_NUMBERS = booleanPreferencesKey("show_line_numbers")
        val CURRENCY = stringPreferencesKey("selected_currency")
        val LARGE_FONT_MODE = booleanPreferencesKey("large_font_mode")
        val HIGH_CONTRAST_MODE = booleanPreferencesKey("high_contrast_mode")
        val PURCHASED_ITEMS = stringSetPreferencesKey("purchased_items")
        val EQUIPPED_SKIN = stringPreferencesKey("equipped_skin")
        val EQUIPPED_THEME = stringPreferencesKey("equipped_theme")
        val HINTS_REMAINING = intPreferencesKey("hints_remaining")
        val IS_MASTER_TRAINER = booleanPreferencesKey("is_master_trainer")
        val IS_AD_FREE = booleanPreferencesKey("is_ad_free")
        val CONSUMED_PURCHASE_TOKENS = stringSetPreferencesKey("consumed_purchase_tokens")
    }

    val playerProfileFlow: Flow<PlayerProfile> = context.dataStore.data
        .catch { exception ->
            if (exception is CancellationException) throw exception
            Log.w(TAG, "Error reading DataStore preferences, falling back to defaults", exception)
            emit(emptyPreferences())
        }
        .map { preferences ->
            val xp = (preferences[Keys.XP] ?: 0).coerceAtLeast(0)
            val level = (preferences[Keys.LEVEL] ?: 1).coerceAtLeast(1)
            val completedLevels = preferences[Keys.COMPLETED_LEVELS] ?: emptySet()
            val unlockedBadges = preferences[Keys.UNLOCKED_BADGES] ?: emptySet()
            val hintsUsed = (preferences[Keys.HINTS_USED] ?: 0).coerceAtLeast(0)
            val totalAttempts = (preferences[Keys.TOTAL_ATTEMPTS] ?: 0).coerceAtLeast(0)
            val flawlessCompletions = (preferences[Keys.FLAWLESS_COMPLETIONS] ?: 0).coerceAtLeast(0)
            val purchasedItems = preferences[Keys.PURCHASED_ITEMS] ?: BillingCatalog.FREE_DEFAULT_ITEMS
            val equippedSkin = preferences[Keys.EQUIPPED_SKIN] ?: "skin_default"
            val equippedTheme = preferences[Keys.EQUIPPED_THEME] ?: "theme_cyber"
            val hintsRemaining = (preferences[Keys.HINTS_REMAINING] ?: 5).coerceAtLeast(0)
            val isMasterTrainer = (preferences[Keys.IS_MASTER_TRAINER] ?: false) ||
                purchasedItems.contains(BillingCatalog.PRODUCT_MASTER_TRAINER)
            val isAdFree = (preferences[Keys.IS_AD_FREE] ?: false) ||
                isMasterTrainer ||
                purchasedItems.contains(BillingCatalog.PRODUCT_REMOVE_ADS)

            PlayerProfile(
                xp = xp,
                level = level,
                completedLevels = completedLevels,
                unlockedBadges = unlockedBadges,
                hintsUsed = hintsUsed,
                totalAttempts = totalAttempts,
                flawlessCompletions = flawlessCompletions,
                purchasedItemIds = purchasedItems,
                equippedSkinId = equippedSkin,
                equippedThemeId = equippedTheme,
                hintScrollsRemaining = hintsRemaining,
                isMasterTrainer = isMasterTrainer,
                isAdFree = isAdFree
            )
        }

    val gameSettingsFlow: Flow<GameSettings> = context.dataStore.data
        .catch { exception ->
            if (exception is CancellationException) throw exception
            Log.w(TAG, "Error reading settings from DataStore, falling back to defaults", exception)
            emit(emptyPreferences())
        }
        .map { preferences ->
            val sound = preferences[Keys.SOUND_ENABLED] ?: true
            val music = preferences[Keys.MUSIC_ENABLED] ?: true
            val haptics = preferences[Keys.HAPTICS_ENABLED] ?: true
            val difficultyStr = preferences[Keys.DIFFICULTY] ?: GameDifficulty.NORMAL.name
            val difficulty = try {
                GameDifficulty.valueOf(difficultyStr)
            } catch (_: Exception) {
                GameDifficulty.NORMAL
            }
            val showLineNumbers = preferences[Keys.SHOW_LINE_NUMBERS] ?: true
            val currencyStr = preferences[Keys.CURRENCY] ?: Currency.USD.name
            val currency = try {
                Currency.valueOf(currencyStr)
            } catch (_: Exception) {
                Currency.USD
            }
            val largeFontMode = preferences[Keys.LARGE_FONT_MODE] ?: false
            val highContrastMode = preferences[Keys.HIGH_CONTRAST_MODE] ?: false

            GameSettings(
                soundEnabled = sound,
                musicEnabled = music,
                hapticsEnabled = haptics,
                difficulty = difficulty,
                showLineNumbers = showLineNumbers,
                selectedCurrency = currency,
                largeFontMode = largeFontMode,
                highContrastMode = highContrastMode
            )
        }

    private fun calculateLevelForXp(xp: Int): Int = when {
        xp >= 5500 -> 5
        xp >= 3500 -> 4
        xp >= 2200 -> 3
        xp >= 1200 -> 2
        else -> 1
    }

    private suspend fun safeEdit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        try {
            context.dataStore.edit(block)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to persist DataStore update", e)
        }
    }

    private suspend fun mirrorLocalProgressToCloudIfSignedIn() {
        val uid = CloudAuthManager.currentAccount(context)?.uid?.takeIf { it.isNotBlank() } ?: return
        val repo = cloudProgressRepo ?: return
        _syncStatus.value = CloudSyncStatus.Syncing
        val profile = playerProfileFlow.first()
        val result = repo.upsertProgress(uid, profile)
        _syncStatus.value = result.fold(
            onSuccess = { CloudSyncStatus.Synced },
            onFailure = { err -> CloudSyncStatus.Error(err.localizedMessage ?: "Cloud sync unavailable") }
        )
    }

    fun markSignedOut() {
        _syncStatus.value = CloudSyncStatus.SignedOut
    }

    suspend fun syncWithCloud(expectedUid: String): Result<Unit> {
        val repo = cloudProgressRepo
            ?: return Result.failure(IllegalStateException("Cloud sync unavailable"))
        _syncStatus.value = CloudSyncStatus.Syncing
        val fetchResult = repo.fetchRemoteProgress(expectedUid)
        if (fetchResult.isFailure) {
            val err = fetchResult.exceptionOrNull() ?: IllegalStateException("Sync failed")
            _syncStatus.value = CloudSyncStatus.Error(err.localizedMessage ?: "Could not fetch cloud save")
            return Result.failure(err)
        }

        val remote = fetchResult.getOrNull()
        val local = playerProfileFlow.first()
        val activePlayOwned = try {
            BillingManager.ownedNonConsumableIds.value
        } catch (_: Throwable) {
            emptySet()
        }
        val baseProfile = if (remote == null) {
            local
        } else {
            mergeLocalAndRemote(local, remote)
        }
        val playPreservedPurchased = BillingCatalog.expandOwnedEntitlements(
            baseProfile.purchasedItemIds + activePlayOwned
        )
        val targetProfile = baseProfile.copy(
            purchasedItemIds = playPreservedPurchased,
            isMasterTrainer = baseProfile.isMasterTrainer ||
                playPreservedPurchased.contains(BillingCatalog.PRODUCT_MASTER_TRAINER),
            isAdFree = baseProfile.effectiveAdFree ||
                playPreservedPurchased.contains(BillingCatalog.PRODUCT_REMOVE_ADS) ||
                playPreservedPurchased.contains(BillingCatalog.PRODUCT_MASTER_TRAINER)
        )
        if (remote != null || activePlayOwned.any { !local.purchasedItemIds.contains(it) }) {
            applyProfileToDataStore(targetProfile)
        }

        val pushResult = repo.upsertProgress(expectedUid, targetProfile)
        _syncStatus.value = pushResult.fold(
            onSuccess = { CloudSyncStatus.Synced },
            onFailure = { err -> CloudSyncStatus.Error(err.localizedMessage ?: "Could not upload save") }
        )
        return pushResult
    }

    private suspend fun applyProfileToDataStore(profile: PlayerProfile) {
        safeEdit { preferences ->
            preferences[Keys.XP] = profile.xp
            preferences[Keys.LEVEL] = profile.level
            preferences[Keys.COMPLETED_LEVELS] = profile.completedLevels
            preferences[Keys.UNLOCKED_BADGES] = profile.unlockedBadges
            preferences[Keys.HINTS_USED] = profile.hintsUsed
            preferences[Keys.TOTAL_ATTEMPTS] = profile.totalAttempts
            preferences[Keys.FLAWLESS_COMPLETIONS] = profile.flawlessCompletions
            preferences[Keys.PURCHASED_ITEMS] = profile.purchasedItemIds
            preferences[Keys.EQUIPPED_SKIN] = profile.equippedSkinId
            preferences[Keys.EQUIPPED_THEME] = profile.equippedThemeId
            preferences[Keys.HINTS_REMAINING] = profile.hintScrollsRemaining
            preferences[Keys.IS_MASTER_TRAINER] = profile.isMasterTrainer
            preferences[Keys.IS_AD_FREE] = profile.isAdFree
        }
    }

    suspend fun recordLevelCompleted(
        challengeId: String,
        earnedXp: Int,
        usedHint: Boolean,
        badgeEarned: String?
    ) {
        safeEdit { preferences ->
            val isMaster = preferences[Keys.IS_MASTER_TRAINER] ?: false
            val multiplier = if (isMaster) 1.5 else 1.0
            val finalXpGained = (earnedXp * multiplier).toInt().coerceAtLeast(0)

            val currentXp = (preferences[Keys.XP] ?: 0) + finalXpGained
            preferences[Keys.XP] = currentXp
            preferences[Keys.LEVEL] = calculateLevelForXp(currentXp)

            val completed = (preferences[Keys.COMPLETED_LEVELS] ?: emptySet()).toMutableSet()
            completed.add(challengeId)
            preferences[Keys.COMPLETED_LEVELS] = completed

            val badges = (preferences[Keys.UNLOCKED_BADGES] ?: emptySet()).toMutableSet()
            if (completed.isNotEmpty()) {
                badges.add("first_challenge")
            }
            if (!usedHint) {
                val flawless = (preferences[Keys.FLAWLESS_COMPLETIONS] ?: 0) + 1
                preferences[Keys.FLAWLESS_COMPLETIONS] = flawless
                if (flawless >= 1) {
                    badges.add("hint_free")
                }
            }
            if (!badgeEarned.isNullOrBlank()) {
                badges.add(badgeEarned)
            }

            val htmlSealUnlocked = completed.contains("html_cap") || completed.contains("dark-bug-siege-capstone")
            val cssSealUnlocked = completed.contains("css_cap") || completed.contains("dark-bug-corrupted-scroll-capstone")
            val jsSealUnlocked = completed.contains("js_cap") || completed.contains("dark-bug-logic-labyrinth")
            if (htmlSealUnlocked && cssSealUnlocked && jsSealUnlocked) {
                badges.add("webtopia_savior")
            }

            preferences[Keys.UNLOCKED_BADGES] = badges
        }
        mirrorLocalProgressToCloudIfSignedIn()
    }

    suspend fun incrementHintCount() {
        safeEdit { preferences ->
            val current = preferences[Keys.HINTS_USED] ?: 0
            preferences[Keys.HINTS_USED] = current + 1

            val isMaster = preferences[Keys.IS_MASTER_TRAINER] ?: false
            if (!isMaster) {
                val remaining = preferences[Keys.HINTS_REMAINING] ?: 5
                if (remaining > 0) {
                    preferences[Keys.HINTS_REMAINING] = remaining - 1
                }
            }
        }
        mirrorLocalProgressToCloudIfSignedIn()
    }

    suspend fun addHintScrolls(amount: Int) {
        safeEdit { preferences ->
            val current = preferences[Keys.HINTS_REMAINING] ?: 5
            preferences[Keys.HINTS_REMAINING] = (current + amount).coerceAtLeast(0)
        }
        mirrorLocalProgressToCloudIfSignedIn()
    }

    suspend fun addBonusXp(amount: Int) {
        safeEdit { preferences ->
            val currentXp = (preferences[Keys.XP] ?: 0) + amount.coerceAtLeast(0)
            preferences[Keys.XP] = currentXp
            preferences[Keys.LEVEL] = calculateLevelForXp(currentXp)
        }
        mirrorLocalProgressToCloudIfSignedIn()
    }

    suspend fun purchaseShopItem(itemId: String) {
        safeEdit { preferences ->
            val items = (preferences[Keys.PURCHASED_ITEMS] ?: BillingCatalog.FREE_DEFAULT_ITEMS).toMutableSet()
            if (!BillingCatalog.isConsumable(itemId)) {
                items.add(itemId)
                preferences[Keys.PURCHASED_ITEMS] = items
            }

            when {
                itemId == BillingCatalog.PRODUCT_MASTER_TRAINER -> {
                    preferences[Keys.IS_MASTER_TRAINER] = true
                    preferences[Keys.IS_AD_FREE] = true
                }
                itemId == BillingCatalog.PRODUCT_REMOVE_ADS -> {
                    preferences[Keys.IS_AD_FREE] = true
                }
                BillingCatalog.isConsumable(itemId) -> {
                    val hints = preferences[Keys.HINTS_REMAINING] ?: 5
                    preferences[Keys.HINTS_REMAINING] = hints + BillingCatalog.hintScrollsPerUnit(itemId)
                }
                itemId.startsWith("skin_") -> {
                    preferences[Keys.EQUIPPED_SKIN] = itemId
                }
                itemId.startsWith("theme_") -> {
                    preferences[Keys.EQUIPPED_THEME] = itemId
                }
            }
        }
        mirrorLocalProgressToCloudIfSignedIn()
    }

    /**
     * Grants a consumable Play purchase idempotently using [purchaseToken] so repeat
     * listener/query callbacks before Play marks consumption complete never double-grant hints.
     */
    suspend fun grantConsumablePurchase(
        productId: String,
        quantity: Int,
        purchaseToken: String
    ): Boolean {
        val perUnit = BillingCatalog.hintScrollsPerUnit(productId)
        if (perUnit <= 0) return false
        var granted = false
        safeEdit { preferences ->
            val tokens = (preferences[Keys.CONSUMED_PURCHASE_TOKENS] ?: emptySet()).toMutableSet()
            if (purchaseToken.isNotBlank() && tokens.contains(purchaseToken)) {
                return@safeEdit
            }
            if (purchaseToken.isNotBlank()) {
                if (tokens.size >= 50) {
                    tokens.remove(tokens.first())
                }
                tokens.add(purchaseToken)
                preferences[Keys.CONSUMED_PURCHASE_TOKENS] = tokens
            }
            val currentHints = preferences[Keys.HINTS_REMAINING] ?: 5
            preferences[Keys.HINTS_REMAINING] = (currentHints + perUnit * quantity.coerceAtLeast(1)).coerceAtLeast(0)
            granted = true
        }
        if (granted) {
            mirrorLocalProgressToCloudIfSignedIn()
        }
        return granted
    }

    /**
     * Synchronizes permanent entitlements in DataStore with authoritative active Google Play purchases.
     * Preserves free defaults, adds active Play unlocks, and revokes refunded/removed Play unlocks.
     */
    suspend fun syncPlayEntitlements(activeNonConsumableIds: Set<String>) {
        val expandedActive = BillingCatalog.expandOwnedEntitlements(activeNonConsumableIds)
            .intersect(BillingCatalog.NON_CONSUMABLE_PRODUCT_IDS)
        safeEdit { preferences ->
            val currentItems = (preferences[Keys.PURCHASED_ITEMS] ?: BillingCatalog.FREE_DEFAULT_ITEMS).toMutableSet()
            // Remove Play-managed non-consumables that are no longer active, keep defaults + active Play unlocks
            currentItems.removeAll(BillingCatalog.NON_CONSUMABLE_PRODUCT_IDS)
            currentItems.addAll(BillingCatalog.FREE_DEFAULT_ITEMS)
            currentItems.addAll(expandedActive)
            preferences[Keys.PURCHASED_ITEMS] = currentItems

            val masterTrainerOwned = currentItems.contains(BillingCatalog.PRODUCT_MASTER_TRAINER)
            val adFreeOwned = masterTrainerOwned || currentItems.contains(BillingCatalog.PRODUCT_REMOVE_ADS)
            preferences[Keys.IS_MASTER_TRAINER] = masterTrainerOwned
            preferences[Keys.IS_AD_FREE] = adFreeOwned

            val equippedSkin = preferences[Keys.EQUIPPED_SKIN] ?: "skin_default"
            if (!currentItems.contains(equippedSkin)) {
                preferences[Keys.EQUIPPED_SKIN] = "skin_default"
            }
            val equippedTheme = preferences[Keys.EQUIPPED_THEME] ?: "theme_cyber"
            if (!currentItems.contains(equippedTheme)) {
                preferences[Keys.EQUIPPED_THEME] = "theme_cyber"
            }
        }
        mirrorLocalProgressToCloudIfSignedIn()
    }

    suspend fun equipSkin(skinId: String) {
        safeEdit { preferences ->
            preferences[Keys.EQUIPPED_SKIN] = skinId
        }
        mirrorLocalProgressToCloudIfSignedIn()
    }

    suspend fun equipTheme(themeId: String) {
        safeEdit { preferences ->
            preferences[Keys.EQUIPPED_THEME] = themeId
        }
        mirrorLocalProgressToCloudIfSignedIn()
    }

    suspend fun setCurrency(currency: Currency) {
        safeEdit { preferences ->
            preferences[Keys.CURRENCY] = currency.name
        }
    }

    suspend fun incrementAttempts() {
        safeEdit { preferences ->
            val current = preferences[Keys.TOTAL_ATTEMPTS] ?: 0
            preferences[Keys.TOTAL_ATTEMPTS] = current + 1
        }
        mirrorLocalProgressToCloudIfSignedIn()
    }

    suspend fun updateSettings(
        soundEnabled: Boolean,
        musicEnabled: Boolean,
        difficulty: GameDifficulty,
        showLineNumbers: Boolean,
        currency: Currency,
        largeFontMode: Boolean = false,
        highContrastMode: Boolean = false,
        hapticsEnabled: Boolean = true
    ) {
        safeEdit { preferences ->
            preferences[Keys.SOUND_ENABLED] = soundEnabled
            preferences[Keys.MUSIC_ENABLED] = musicEnabled
            preferences[Keys.HAPTICS_ENABLED] = hapticsEnabled
            preferences[Keys.DIFFICULTY] = difficulty.name
            preferences[Keys.SHOW_LINE_NUMBERS] = showLineNumbers
            preferences[Keys.CURRENCY] = currency.name
            preferences[Keys.LARGE_FONT_MODE] = largeFontMode
            preferences[Keys.HIGH_CONTRAST_MODE] = highContrastMode
        }
    }

    suspend fun toggleHaptics(enabled: Boolean) {
        safeEdit { preferences ->
            preferences[Keys.HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun toggleLargeFont(enabled: Boolean) {
        safeEdit { preferences ->
            preferences[Keys.LARGE_FONT_MODE] = enabled
        }
    }

    suspend fun toggleHighContrast(enabled: Boolean) {
        safeEdit { preferences ->
            preferences[Keys.HIGH_CONTRAST_MODE] = enabled
        }
    }

    suspend fun toggleLineNumbers(enabled: Boolean) {
        safeEdit { preferences ->
            preferences[Keys.SHOW_LINE_NUMBERS] = enabled
        }
    }

    suspend fun resetAllProgress() {
        safeEdit { preferences ->
            preferences.clear()
        }
        val uid = CloudAuthManager.currentAccount(context)?.uid?.takeIf { it.isNotBlank() }
        if (uid != null) {
            cloudProgressRepo?.deleteRemoteProgress(uid)
            _syncStatus.value = CloudSyncStatus.Synced
        }
    }
}
