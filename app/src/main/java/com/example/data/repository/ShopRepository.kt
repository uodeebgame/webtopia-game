package com.example.data.repository

import com.example.data.model.EditorThemeConfig
import com.example.data.model.KaiSkin
import com.example.data.model.ShopCategory
import com.example.data.model.ShopItem

object ShopCatalog {

    val items: List<ShopItem> = listOf(
        // Mastery Modules (DLC)
        ShopItem(
            id = "dlc_react",
            title = "ReactJS Temple",
            subtitle = "Mastery Module 1",
            description = "Conquer the Virtual DOM, Hooks, and Component State across 15 interactive shrines.",
            category = ShopCategory.MASTERY_MODULE,
            basePriceUsd = 4.99,
            iconName = "extension",
            badgeTag = "NEW DLC",
            accentColorHex = "#61DAFB"
        ),
        ShopItem(
            id = "dlc_node",
            title = "Node.js Backend Basics",
            subtitle = "Mastery Module 2",
            description = "Harness server-side mastery, Express routing, REST endpoints, and asynchronous event loops.",
            category = ShopCategory.MASTERY_MODULE,
            basePriceUsd = 3.99,
            iconName = "dns",
            badgeTag = "POPULAR",
            accentColorHex = "#68A063"
        ),
        ShopItem(
            id = "dlc_darkbug_ultimate",
            title = "Dark Bug's Ultimate Challenge",
            subtitle = "Extreme Trial",
            description = "Face 10 extreme-difficulty glitch puzzles crafted by the apex Dark Bug entity.",
            category = ShopCategory.MASTERY_MODULE,
            basePriceUsd = 2.99,
            iconName = "bug_report",
            badgeTag = "HARDCORE",
            accentColorHex = "#BC13FE"
        ),

        // Kai Skins
        ShopItem(
            id = "skin_default",
            title = "Cyber Shinobi",
            subtitle = "Default Attire",
            description = "Kai's signature tactical ninja attire infused with Webtopia azure energy.",
            category = ShopCategory.KAI_SKIN,
            basePriceUsd = 0.00,
            iconName = "shield",
            badgeTag = "DEFAULT",
            accentColorHex = "#38BDF8"
        ),
        ShopItem(
            id = "skin_golden",
            title = "Golden Dojo Master",
            subtitle = "Legendary Skin",
            description = "Ceremonial gilded robes radiating the sacred warmth of the Temple Sun.",
            category = ShopCategory.KAI_SKIN,
            basePriceUsd = 1.99,
            iconName = "workspace_premium",
            badgeTag = "LEGENDARY",
            accentColorHex = "#FFD700"
        ),
        ShopItem(
            id = "skin_glitch",
            title = "Dark Mode Glitch Ninja",
            subtitle = "Corrupted Aura",
            description = "A stealth suit woven directly from neutralized Dark Bug glitch particles.",
            category = ShopCategory.KAI_SKIN,
            basePriceUsd = 1.99,
            iconName = "psychology",
            badgeTag = "SPECIAL",
            accentColorHex = "#A855F7"
        ),
        ShopItem(
            id = "skin_neon",
            title = "Neon Phantom",
            subtitle = "Cyber Stealth",
            description = "Phosphor green cybernetic mesh tailored for lightning-fast keystrokes.",
            category = ShopCategory.KAI_SKIN,
            basePriceUsd = 1.49,
            iconName = "bolt",
            accentColorHex = "#10B981"
        ),

        // Scroll Themes
        ShopItem(
            id = "theme_cyber",
            title = "Cyber Synth",
            subtitle = "Default Theme",
            description = "Deep obsidian navy with cyan keywords, gold strings, and purple accents.",
            category = ShopCategory.EDITOR_THEME,
            basePriceUsd = 0.00,
            iconName = "palette",
            badgeTag = "DEFAULT",
            accentColorHex = "#38BDF8"
        ),
        ShopItem(
            id = "theme_matrix",
            title = "Matrix Neon",
            subtitle = "Phosphor Glow",
            description = "Pure black terminal canvas with radiant electric green code highlights.",
            category = ShopCategory.EDITOR_THEME,
            basePriceUsd = 0.99,
            iconName = "terminal",
            badgeTag = "RETRO",
            accentColorHex = "#22C55E"
        ),
        ShopItem(
            id = "theme_terminal",
            title = "Classic Amber Terminal",
            subtitle = "CRT Nostalgia",
            description = "Warm amber phosphor on charcoal black for vintage computing masters.",
            category = ShopCategory.EDITOR_THEME,
            basePriceUsd = 0.99,
            iconName = "code",
            accentColorHex = "#F59E0B"
        ),
        ShopItem(
            id = "theme_gold",
            title = "Solarized Temple Gold",
            subtitle = "Sacred Scroll",
            description = "Warm imperial gold and papyrus ivory tones on deep indigo.",
            category = ShopCategory.EDITOR_THEME,
            basePriceUsd = 0.99,
            iconName = "star",
            accentColorHex = "#D4AF37"
        ),

        // Convenience & Boosts
        ShopItem(
            id = "remove_ads",
            title = "Remove Ads Pass",
            subtitle = "Permanent Ad-Free Shield",
            description = "Permanently remove banner, native, and interstitial ads across all temples and screens.",
            category = ShopCategory.CONVENIENCE,
            basePriceUsd = 2.99,
            iconName = "block",
            badgeTag = "AD-FREE",
            accentColorHex = "#38BDF8"
        ),
        ShopItem(
            id = "bundle_master_trainer",
            title = "Master Trainer Pass",
            subtitle = "Ultimate Value Pack",
            description = "Permanent unlimited hint scrolls, +50% XP multiplier, and 100% ad-free experience.",
            category = ShopCategory.CONVENIENCE,
            basePriceUsd = 6.99,
            iconName = "military_tech",
            badgeTag = "BEST VALUE",
            accentColorHex = "#FFD700"
        ),
        ShopItem(
            id = "bundle_hints_10",
            title = "Sensei's Hint Scroll Pack (x10)",
            subtitle = "10 Hint Reveals",
            description = "Instant reveal scrolls to banish tricky bugs when you're stuck in any temple.",
            category = ShopCategory.CONVENIENCE,
            basePriceUsd = 0.99,
            iconName = "lightbulb",
            accentColorHex = "#FBBF24"
        )
    )

    val skins: Map<String, KaiSkin> = mapOf(
        "skin_default" to KaiSkin(
            id = "skin_default",
            name = "Cyber Shinobi",
            title = "Novice Guardian",
            description = "Classic tactical shinobi suit with Azure cyan runes.",
            accentColor = 0xFF38BDF8,
            auraColor = 0x3338BDF8
        ),
        "skin_golden" to KaiSkin(
            id = "skin_golden",
            name = "Golden Dojo Master",
            title = "Enlightened Sensei",
            description = "Sacred gilded armor reflecting ancient temple light.",
            accentColor = 0xFFFFD700,
            auraColor = 0x4DFFD700
        ),
        "skin_glitch" to KaiSkin(
            id = "skin_glitch",
            name = "Dark Mode Glitch Ninja",
            title = "Void Cleanser",
            description = "Glitch particles woven into an impenetrable cyber cloak.",
            accentColor = 0xFFA855F7,
            auraColor = 0x4DA855F7
        ),
        "skin_neon" to KaiSkin(
            id = "skin_neon",
            name = "Neon Phantom",
            title = "Shadow Phantom",
            description = "Electric emerald speed suit designed for high-velocity coding.",
            accentColor = 0xFF10B981,
            auraColor = 0x4D10B981
        )
    )

    val themes: Map<String, EditorThemeConfig> = mapOf(
        "theme_cyber" to EditorThemeConfig(
            id = "theme_cyber",
            name = "Cyber Synth",
            description = "Deep navy canvas with cyan & gold highlights.",
            bgHex = 0xFF0B132B,
            surfaceHex = 0xFF1C2541,
            textHex = 0xFFE2E8F0,
            keywordHex = 0xFF38BDF8,
            accentHex = 0xFFFFD700,
            lineNumHex = 0xFF64748B
        ),
        "theme_matrix" to EditorThemeConfig(
            id = "theme_matrix",
            name = "Matrix Neon",
            description = "Pure black terminal with phosphor green code.",
            bgHex = 0xFF050B05,
            surfaceHex = 0xFF0D1C0D,
            textHex = 0xFF86EFAC,
            keywordHex = 0xFF22C55E,
            accentHex = 0xFF4ADE80,
            lineNumHex = 0xFF15803D
        ),
        "theme_terminal" to EditorThemeConfig(
            id = "theme_terminal",
            name = "Amber Terminal",
            description = "Classic CRT amber glow on charcoal canvas.",
            bgHex = 0xFF110E08,
            surfaceHex = 0xFF231C10,
            textHex = 0xFFFDE68A,
            keywordHex = 0xFFF59E0B,
            accentHex = 0xFFD97706,
            lineNumHex = 0xFF78350F
        ),
        "theme_gold" to EditorThemeConfig(
            id = "theme_gold",
            name = "Temple Gold",
            description = "Imperial gold and papyrus tones on dark slate.",
            bgHex = 0xFF141A29,
            surfaceHex = 0xFF1E283D,
            textHex = 0xFFFFFBEB,
            keywordHex = 0xFFFFD700,
            accentHex = 0xFFE65100,
            lineNumHex = 0xFF94A3B8
        )
    )
}
