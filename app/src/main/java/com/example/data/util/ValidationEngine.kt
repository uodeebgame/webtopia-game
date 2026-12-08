package com.example.data.util

import com.example.data.model.Challenge
import com.example.data.model.ValidationResult
import com.example.data.model.ValidationRuleStatus

data class LiveCheckSummary(
    val isEmpty: Boolean,
    val passedCount: Int,
    val totalCount: Int,
    val isReady: Boolean
)

object ValidationEngine {

    private fun normalizeSmartQuotes(input: String): String {
        if (input.isEmpty()) return input
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '\u201C', '\u201D', '\u201E', '\u00AB', '\u00BB', '\u2033' -> sb.append('"')
                '\u2018', '\u2019', '\u201A', '\u2032' -> sb.append('\'')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun getLiveCheckSummary(userCode: String, challenge: Challenge): LiveCheckSummary {
        val total = challenge.validationRules.size.coerceAtLeast(1)
        if (userCode.trim().isEmpty()) {
            return LiveCheckSummary(
                isEmpty = true,
                passedCount = 0,
                totalCount = total,
                isReady = false
            )
        }
        val result = validateCode(userCode, challenge)
        val passed = result.ruleStatuses.count { it.isPassed }
        val statusCount = result.ruleStatuses.size.coerceAtLeast(1)
        return LiveCheckSummary(
            isEmpty = false,
            passedCount = passed,
            totalCount = statusCount,
            isReady = result.isSuccess
        )
    }

    fun validateMultipleChoice(challenge: Challenge, selectedIndex: Int): ValidationResult {
        if (selectedIndex < 0 || selectedIndex >= challenge.options.size) {
            return ValidationResult(
                isSuccess = false,
                ruleStatuses = listOf(
                    ValidationRuleStatus(
                        ruleDescription = "Select an option",
                        isPassed = false,
                        feedback = "Please select an answer before submitting."
                    )
                ),
                generalFeedback = "Choose your path before unleashing your technique."
            )
        }

        val chosen = challenge.options[selectedIndex]
        val isCorrect = chosen.correct

        val statuses = listOf(
            ValidationRuleStatus(
                ruleDescription = "Answer correctness",
                isPassed = isCorrect,
                feedback = if (isCorrect) "Correct! ${challenge.explanation}" else "Incorrect choice. ${challenge.hint}"
            )
        )

        return ValidationResult(
            isSuccess = isCorrect,
            ruleStatuses = statuses,
            generalFeedback = if (isCorrect) {
                "Knowledge aligned! ${challenge.explanation.ifBlank { challenge.successMessage }}"
            } else {
                "Not quite right. Check the hint and try again."
            }
        )
    }

    fun validateCode(userCode: String, challenge: Challenge): ValidationResult {
        val sanitizedCode = normalizeSmartQuotes(userCode)
        val trimmedCode = sanitizedCode.trim()
        if (trimmedCode.isEmpty()) {
            val emptyRules = if (challenge.validationRules.isNotEmpty()) {
                challenge.validationRules.map {
                    ValidationRuleStatus(it, false, "Editor is empty.", errorLine = 1)
                }
            } else {
                listOf(ValidationRuleStatus("Solution required", false, "Editor is empty.", errorLine = 1))
            }
            return ValidationResult(
                isSuccess = false,
                ruleStatuses = emptyRules,
                generalFeedback = "Your code scroll is empty. Start typing on line 1.",
                primaryErrorLine = 1
            )
        }

        val statuses = mutableListOf<ValidationRuleStatus>()
        var allPassed = true

        // If specific validationRules are present, test them
        if (challenge.validationRules.isNotEmpty()) {
            var index = 0
            while (index < challenge.validationRules.size) {
                val rule = challenge.validationRules[index]
                val nextRule = if (index + 1 < challenge.validationRules.size) challenge.validationRules[index + 1] else null

                if (nextRule != null && nextRule.startsWith("OR ")) {
                    val token1 = rule.removePrefix("Contains ").trim()
                    val token2 = nextRule.removePrefix("OR Contains ").trim()
                    val pass1 = codeContainsToken(sanitizedCode, token1)
                    val pass2 = codeContainsToken(sanitizedCode, token2)
                    val passEither = pass1 || pass2
                    val errLine = if (passEither) null else findSuggestedFixLine(sanitizedCode, token1, challenge)

                    statuses.add(
                        ValidationRuleStatus(
                            ruleDescription = "$rule OR $nextRule",
                            isPassed = passEither,
                            feedback = if (passEither) "Applied required structure." else "Use '$token1' or '$token2'.",
                            errorLine = errLine
                        )
                    )
                    if (!passEither) allPassed = false
                    index += 2
                    continue
                }

                val status = evaluateSingleRule(sanitizedCode, rule, challenge)
                statuses.add(status)
                if (!status.isPassed) {
                    allPassed = false
                }
                index++
            }
        } else if (challenge.answer.isNotBlank()) {
            val pass = codeContainsToken(sanitizedCode, challenge.answer)
            val errLine = if (pass) null else findSuggestedFixLine(sanitizedCode, challenge.answer, challenge)
            statuses.add(
                ValidationRuleStatus(
                    ruleDescription = "Contains answer token",
                    isPassed = pass,
                    feedback = if (pass) "Expected expression present." else "Missing expression: ${challenge.answer}",
                    errorLine = errLine
                )
            )
            allPassed = pass
        } else if (challenge.correctCode.isNotBlank()) {
            val normUser = normalizeCode(sanitizedCode)
            val normCorrect = normalizeCode(challenge.correctCode)
            val pass = normUser.contains(normCorrect) || isFuzzyMatch(normUser, normCorrect)
            val errLine = if (pass) null else findFirstDiffLine(sanitizedCode, challenge.correctCode)
            statuses.add(
                ValidationRuleStatus(
                    ruleDescription = "Matches required code structure",
                    isPassed = pass,
                    feedback = if (pass) "Code logic satisfied." else "Check syntax on line ${errLine ?: 1}.",
                    errorLine = errLine
                )
            )
            allPassed = pass
        } else {
            statuses.add(
                ValidationRuleStatus(
                    ruleDescription = "Valid submission",
                    isPassed = true,
                    feedback = "Code submitted."
                )
            )
            allPassed = true
        }

        val primaryLine = if (allPassed) {
            null
        } else {
            statuses.firstOrNull { !it.isPassed && it.errorLine != null }?.errorLine
        }

        val feedback = if (allPassed) {
            if (challenge.successMessage.isNotBlank()) challenge.successMessage
            else "Excellent work, Ninja! The ancient digital seals resonate with your solution."
        } else {
            val failedCount = statuses.count { !it.isPassed }
            val lineHint = if (primaryLine != null) " Inspect line $primaryLine." else ""
            "$failedCount requirement${if (failedCount == 1) "" else "s"} remaining.$lineHint"
        }

        return ValidationResult(
            isSuccess = allPassed,
            ruleStatuses = statuses,
            generalFeedback = feedback,
            primaryErrorLine = primaryLine
        )
    }

    private fun evaluateSingleRule(code: String, rule: String, challenge: Challenge): ValidationRuleStatus {
        return when {
            rule.startsWith("Contains ") -> {
                val token = rule.removePrefix("Contains ").trim()
                val passed = codeContainsToken(code, token)
                val errLine = if (passed) null else findSuggestedFixLine(code, token, challenge)
                ValidationRuleStatus(
                    ruleDescription = rule,
                    isPassed = passed,
                    feedback = if (passed) "Found: $token" else "Missing: $token",
                    errorLine = errLine
                )
            }
            rule.startsWith("Does not contain ") -> {
                val token = rule.removePrefix("Does not contain ").trim()
                val hasForbidden = codeContainsToken(code, token)
                val errLine = if (hasForbidden) findTokenLine(code, token) ?: 1 else null
                ValidationRuleStatus(
                    ruleDescription = rule,
                    isPassed = !hasForbidden,
                    feedback = if (!hasForbidden) "Forbidden fragment omitted." else "Remove: $token",
                    errorLine = errLine
                )
            }
            rule == "<nav> appears before <footer>" -> {
                val navIndex = code.indexOf("<nav", ignoreCase = true)
                val footerIndex = code.indexOf("<footer", ignoreCase = true)
                val passed = navIndex != -1 && footerIndex != -1 && navIndex < footerIndex
                val errLine = when {
                    passed -> null
                    navIndex == -1 -> findSuggestedFixLine(code, "<nav", challenge)
                    footerIndex == -1 -> findSuggestedFixLine(code, "<footer", challenge)
                    else -> lineNumberAt(code, navIndex)
                }
                ValidationRuleStatus(
                    ruleDescription = rule,
                    isPassed = passed,
                    feedback = if (passed) "<nav> precedes <footer>." else "Place <nav> before <footer>.",
                    errorLine = errLine
                )
            }
            rule == "Proper nesting" -> {
                val nestingIssue = findHtmlNestingError(code)
                val passed = nestingIssue == null
                ValidationRuleStatus(
                    ruleDescription = rule,
                    isPassed = passed,
                    feedback = if (passed) "Tags properly nested." else (nestingIssue?.message ?: "Tag nesting error."),
                    errorLine = nestingIssue?.line
                )
            }
            else -> {
                val token = rule.trim()
                val passed = codeContainsToken(code, token)
                val errLine = if (passed) null else findSuggestedFixLine(code, token, challenge)
                ValidationRuleStatus(
                    ruleDescription = rule,
                    isPassed = passed,
                    feedback = if (passed) "Satisfied: $rule" else "Missing: $rule",
                    errorLine = errLine
                )
            }
        }
    }

    private fun codeContainsToken(code: String, token: String): Boolean {
        val normalizedCode = normalizeCode(code)
        val normalizedToken = normalizeCode(token)
        if (normalizedCode.contains(normalizedToken)) return true

        val quoteNormCode = normalizedCode.replace('\'', '"')
        val quoteNormToken = normalizedToken.replace('\'', '"')
        return quoteNormCode.contains(quoteNormToken)
    }

    private fun normalizeCode(code: String): String {
        return normalizeSmartQuotes(code)
            .replace("\\r\\n".toRegex(), "\n")
            .replace("\\s+".toRegex(), " ")
            .replace("\\s*([=,;{}():>+~])\\s*".toRegex(), "$1")
            .trim()
            .lowercase()
    }

    private fun isFuzzyMatch(user: String, target: String): Boolean {
        val targetTokens = target.split(" ").filter { it.length > 2 }
        if (targetTokens.isEmpty()) return true
        val matchedTokens = targetTokens.count { user.contains(it) }
        return (matchedTokens.toDouble() / targetTokens.size) >= 0.8
    }

    private data class NestingError(val line: Int, val message: String)

    private fun findHtmlNestingError(code: String): NestingError? {
        val tagPattern = Regex("""</?([a-zA-Z0-9]+)(\s+[^>]*)?>""")
        val selfClosing = setOf("img", "br", "hr", "input", "meta", "link", "!doctype")
        val stack = mutableListOf<Pair<String, Int>>()

        for (match in tagPattern.findAll(code)) {
            val fullMatch = match.value
            val tagName = match.groupValues[1].lowercase()
            val line = lineNumberAt(code, match.range.first)

            if (selfClosing.contains(tagName) || fullMatch.endsWith("/>")) {
                continue
            }

            if (fullMatch.startsWith("</")) {
                if (stack.isEmpty()) {
                    return NestingError(line, "Unexpected closing </$tagName>.")
                }
                val (lastOpen, _) = stack.removeAt(stack.size - 1)
                if (lastOpen != tagName) {
                    return NestingError(line, "Expected </$lastOpen> before </$tagName>.")
                }
            } else {
                stack.add(tagName to line)
            }
        }
        if (stack.isNotEmpty()) {
            val (unclosedTag, openLine) = stack.last()
            return NestingError(openLine, "Unclosed <$unclosedTag> tag.")
        }
        return null
    }

    private fun lineNumberAt(text: String, charIndex: Int): Int {
        val safeIndex = charIndex.coerceIn(0, text.length)
        var line = 1
        for (i in 0 until safeIndex) {
            if (text[i] == '\n') line++
        }
        return line
    }

    private fun findTokenLine(code: String, token: String): Int? {
        val normToken = normalizeCode(token).replace('\'', '"')
        if (normToken.isEmpty()) return null
        val lines = code.lines()
        lines.forEachIndexed { idx, lineText ->
            val normLine = normalizeCode(lineText).replace('\'', '"')
            if (normLine.contains(normToken)) {
                return idx + 1
            }
        }
        return null
    }

    private fun findSuggestedFixLine(code: String, token: String, challenge: Challenge): Int {
        val lines = code.lines()
        if (lines.isEmpty()) return 1

        // 1. Placeholder blank or TODO/comment line
        val placeholderIdx = lines.indexOfFirst {
            it.contains("___") || it.contains("TODO", ignoreCase = true)
        }
        if (placeholderIdx != -1) return placeholderIdx + 1

        // 2. Partial stem match (e.g. tag prefix or CSS property before ':')
        val stem = token
            .trim()
            .removePrefix("<")
            .removeSuffix(">")
            .substringBefore(":")
            .substringBefore("(")
            .substringBefore("=")
            .trim()
            .lowercase()
        if (stem.length >= 2) {
            val partialIdx = lines.indexOfFirst { it.lowercase().contains(stem) }
            if (partialIdx != -1) return partialIdx + 1
        }

        // 3. First differing line against correctCode if available
        if (challenge.correctCode.isNotBlank()) {
            return findFirstDiffLine(code, challenge.correctCode)
        }

        // 4. First empty line inside a block or last non-blank line
        val innerBlankIdx = lines.indexOfFirst { it.isBlank() }
        if (innerBlankIdx != -1) return innerBlankIdx + 1

        return lines.size.coerceAtLeast(1)
    }

    private fun findFirstDiffLine(userCode: String, correctCode: String): Int {
        val userLines = userCode.lines()
        val correctLines = correctCode.lines()
        val maxCheck = minOf(userLines.size, correctLines.size)
        for (i in 0 until maxCheck) {
            if (normalizeCode(userLines[i]) != normalizeCode(correctLines[i])) {
                return i + 1
            }
        }
        return (userLines.size.coerceAtLeast(1))
    }
}
