package com.example.data.model

data class MultipleChoiceOption(
    val text: String,
    val correct: Boolean
)

data class Challenge(
    val id: String,
    val temple: String, // "html", "css", "javascript", "react", "node"
    val level: Int = 1,
    val tier: String = "beginner", // "beginner", "intermediate", "advanced", "capstone"
    val type: String = "build_from_scratch", // "multiple_choice", "multiple-choice", "build_from_scratch", "fix_error", "fill_blank", "debugging"
    val title: String = "",
    val question: String = "",
    val description: String = "",
    val options: List<MultipleChoiceOption> = emptyList(),
    val initialCode: String = "",
    val correctCode: String = "",
    val answer: String = "",
    val requirements: List<String> = emptyList(),
    val validationRules: List<String> = emptyList(),
    val hint: String = "",
    val explanation: String = "",
    val errorType: String? = null,
    val successMessage: String = "Challenge completed successfully!",
    val xpReward: Int = 100,
    val difficulty: String = "beginner",
    val tags: List<String> = emptyList(),
    val badge: String? = null
) {
    val displayPrompt: String
        get() = when {
            question.isNotBlank() -> question
            description.isNotBlank() -> description
            else -> title
        }

    val isMultipleChoice: Boolean
        get() = type == "multiple_choice" || type == "multiple-choice" || options.isNotEmpty()

    val isCapstone: Boolean
        get() = tier == "capstone" || level >= 90 || id.contains("capstone") || id.contains("cap")
}
