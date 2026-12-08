package com.example.billing

import com.example.data.model.Currency
import com.example.data.model.ShopItem

/**
 * Product catalog and Play Billing SKU classification for Webtopia (com.egyphs.webtopia).
 */
object BillingCatalog {
    const val PRODUCT_DLC_REACT = "dlc_react"
    const val PRODUCT_DLC_NODE = "dlc_node"
    const val PRODUCT_DLC_DARKBUG_ULTIMATE = "dlc_darkbug_ultimate"

    const val PRODUCT_SKIN_GOLDEN = "skin_golden"
    const val PRODUCT_SKIN_GLITCH = "skin_glitch"
    const val PRODUCT_SKIN_NEON = "skin_neon"

    const val PRODUCT_THEME_MATRIX = "theme_matrix"
    const val PRODUCT_THEME_TERMINAL = "theme_terminal"
    const val PRODUCT_THEME_GOLD = "theme_gold"

    const val PRODUCT_REMOVE_ADS = "remove_ads"
    const val PRODUCT_MASTER_TRAINER = "bundle_master_trainer"
    const val PRODUCT_HINTS_10 = "bundle_hints_10"

    val FREE_DEFAULT_ITEMS: Set<String> = setOf("skin_default", "theme_cyber")

    val BUNDLE_INCLUDED_ITEMS: Map<String, Set<String>> = mapOf(
        PRODUCT_MASTER_TRAINER to setOf(PRODUCT_REMOVE_ADS)
    )

    val NON_CONSUMABLE_PRODUCT_IDS: Set<String> = setOf(
        PRODUCT_DLC_REACT,
        PRODUCT_DLC_NODE,
        PRODUCT_DLC_DARKBUG_ULTIMATE,
        PRODUCT_SKIN_GOLDEN,
        PRODUCT_SKIN_GLITCH,
        PRODUCT_SKIN_NEON,
        PRODUCT_THEME_MATRIX,
        PRODUCT_THEME_TERMINAL,
        PRODUCT_THEME_GOLD,
        PRODUCT_REMOVE_ADS,
        PRODUCT_MASTER_TRAINER
    )

    val CONSUMABLE_PRODUCT_IDS: Set<String> = setOf(
        PRODUCT_HINTS_10
    )

    val ALL_INAPP_PRODUCT_IDS: List<String> = (NON_CONSUMABLE_PRODUCT_IDS + CONSUMABLE_PRODUCT_IDS).toList()

    val AD_FREE_PRODUCT_IDS: Set<String> = setOf(
        PRODUCT_REMOVE_ADS,
        PRODUCT_MASTER_TRAINER
    )

    fun isConsumable(productId: String): Boolean = CONSUMABLE_PRODUCT_IDS.contains(productId)

    fun isNonConsumable(productId: String): Boolean = NON_CONSUMABLE_PRODUCT_IDS.contains(productId)

    fun isKnownProduct(productId: String): Boolean =
        isConsumable(productId) || isNonConsumable(productId)

    fun grantsAdFree(productId: String): Boolean = AD_FREE_PRODUCT_IDS.contains(productId)

    fun expandOwnedEntitlements(baseOwnedIds: Set<String>): Set<String> {
        val expanded = (baseOwnedIds + FREE_DEFAULT_ITEMS).toMutableSet()
        baseOwnedIds.forEach { ownedId ->
            BUNDLE_INCLUDED_ITEMS[ownedId]?.let { expanded.addAll(it) }
        }
        return expanded
    }

    fun isItemOwned(
        itemId: String,
        profilePurchasedIds: Set<String>,
        livePlayOwnedIds: Set<String> = emptySet(),
        isMasterTrainer: Boolean = false,
        isAdFree: Boolean = false
    ): Boolean {
        if (isConsumable(itemId)) return false
        if (FREE_DEFAULT_ITEMS.contains(itemId)) return true
        val combined = buildSet {
            addAll(profilePurchasedIds)
            addAll(livePlayOwnedIds)
            if (isMasterTrainer) add(PRODUCT_MASTER_TRAINER)
            if (isAdFree) add(PRODUCT_REMOVE_ADS)
        }
        return expandOwnedEntitlements(combined).contains(itemId)
    }

    fun hintScrollsPerUnit(productId: String): Int = when (productId) {
        PRODUCT_HINTS_10 -> 10
        else -> 0
    }

    fun formatDisplayPrice(
        item: ShopItem,
        storePrices: Map<String, String>,
        fallbackCurrency: Currency,
        isInspectionMode: Boolean,
        isOfflineOrUnavailable: Boolean
    ): ShopDisplayPrice {
        if (item.basePriceUsd <= 0.0 || FREE_DEFAULT_ITEMS.contains(item.id)) {
            return ShopDisplayPrice(text = "FREE", isStorePrice = false, isFallback = false)
        }
        val storeFormatted = storePrices[item.id]
        if (!storeFormatted.isNullOrBlank()) {
            return ShopDisplayPrice(text = storeFormatted, isStorePrice = true, isFallback = false)
        }
        val fallback = fallbackCurrency.formatPrice(item.basePriceUsd)
        return ShopDisplayPrice(
            text = fallback,
            isStorePrice = false,
            isFallback = true
        )
    }
}

data class ShopDisplayPrice(
    val text: String,
    val isStorePrice: Boolean,
    val isFallback: Boolean
)
