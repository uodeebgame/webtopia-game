package com.example.data.model

enum class GameDifficulty(val displayName: String, val hintPenaltyPercent: Int) {
    EASY("Apprentice (10% hint penalty)", 10),
    NORMAL("Shinobi (20% hint penalty)", 20),
    HARD("Master Ninja (40% hint penalty)", 40)
}

data class GameSettings(
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val difficulty: GameDifficulty = GameDifficulty.NORMAL,
    val autoFormatCode: Boolean = true,
    val showLineNumbers: Boolean = true,
    val selectedCurrency: Currency = Currency.USD,
    val largeFontMode: Boolean = false,
    val highContrastMode: Boolean = false
)
