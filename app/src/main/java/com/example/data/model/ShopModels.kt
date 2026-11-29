package com.example.data.model

enum class ShopCategory(val displayName: String) {
    MASTERY_MODULE("Mastery DLC"),
    KAI_SKIN("Shinobi Skins"),
    EDITOR_THEME("Scroll Themes"),
    CONVENIENCE("Convenience & Boosts")
}

enum class Currency(
    val code: String,
    val symbol: String,
    val multiplier: Double,
    val formatPattern: String
) {
    USD("USD", "$", 1.0, "$%.2f"),
    EGP("EGP", "EGP", 49.0, "%.0f EGP"),
    SAR("SAR", "SAR", 3.75, "%.2f SAR"),
    AED("AED", "AED", 3.67, "%.2f AED");

    fun formatPrice(baseUsd: Double): String {
        val converted = baseUsd * multiplier
        return String.format(formatPattern, converted)
    }
}

data class ShopItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val category: ShopCategory,
    val basePriceUsd: Double,
    val iconName: String,
    val badgeTag: String? = null,
    val accentColorHex: String = "#D4AF37",
    val isOwned: Boolean = false,
    val isEquipped: Boolean = false
)

data class KaiSkin(
    val id: String,
    val name: String,
    val title: String,
    val description: String,
    val accentColor: Long,
    val auraColor: Long
)

data class EditorThemeConfig(
    val id: String,
    val name: String,
    val description: String,
    val bgHex: Long,
    val surfaceHex: Long,
    val textHex: Long,
    val keywordHex: Long,
    val accentHex: Long,
    val lineNumHex: Long
)
