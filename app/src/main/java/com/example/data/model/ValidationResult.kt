package com.example.data.model

data class ValidationRuleStatus(
    val ruleDescription: String,
    val isPassed: Boolean,
    val feedback: String,
    val errorLine: Int? = null
)

data class ValidationResult(
    val isSuccess: Boolean,
    val ruleStatuses: List<ValidationRuleStatus>,
    val generalFeedback: String,
    val primaryErrorLine: Int? = null
)
