package com.example.data.model

data class PlayerProfile(
    val xp: Int = 0,
    val level: Int = 1,
    val completedLevels: Set<String> = emptySet(),
    val unlockedBadges: Set<String> = emptySet(),
    val hintsUsed: Int = 0,
    val totalAttempts: Int = 0,
    val flawlessCompletions: Int = 0,
    val purchasedItemIds: Set<String> = setOf("skin_default", "theme_cyber"),
    val equippedSkinId: String = "skin_default",
    val equippedThemeId: String = "theme_cyber",
    val hintScrollsRemaining: Int = 5,
    val isMasterTrainer: Boolean = false,
    val isAdFree: Boolean = false
) {
    val rankTitle: String
        get() = when {
            xp >= 5000 -> "Grand Code Master"
            xp >= 3000 -> "Shadow Sensei"
            xp >= 1800 -> "Syntax Shinobi"
            xp >= 900 -> "Web Ninjutsu Adept"
            xp >= 300 -> "Code Apprentice"
            else -> "Novice Initiate"
        }

    val currentLevelMaxXp: Int
        get() = when (level) {
            1 -> 500
            2 -> 1200
            3 -> 2200
            4 -> 3500
            else -> 5500
        }

    val hasUnlimitedHints: Boolean
        get() = isMasterTrainer

    val effectiveAdFree: Boolean
        get() = isAdFree ||
            isMasterTrainer ||
            purchasedItemIds.contains("remove_ads") ||
            purchasedItemIds.contains("bundle_master_trainer")
}
