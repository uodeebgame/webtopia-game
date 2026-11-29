package com.example.data.repository

import android.content.Context
import com.example.data.model.Badge
import com.example.data.model.Challenge
import com.example.data.model.MultipleChoiceOption
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader

class ChallengeRepository(private val context: Context) {

    private var cachedChallenges: List<Challenge>? = null
    private var cachedBadges: List<Badge>? = null

    fun getAllChallenges(): List<Challenge> {
        cachedChallenges?.let { return it }

        val list = mutableListOf<Challenge>()
        list.addAll(loadChallengesFromAsset("challenges/html_challenges.json", "html"))
        list.addAll(loadChallengesFromAsset("challenges/css_challenges.json", "css"))
        list.addAll(loadChallengesFromAsset("challenges/javascript_challenges.json", "javascript"))

        if (list.isEmpty()) {
            list.addAll(getFallbackChallenges())
        }

        cachedChallenges = list
        return list
    }

    fun getChallengesForTemple(templeId: String): List<Challenge> {
        val normalizedTemple = if (templeId.equals("js", ignoreCase = true)) "javascript" else templeId
        return getAllChallenges().filter {
            it.temple.equals(normalizedTemple, ignoreCase = true) ||
            (templeId.equals("js", ignoreCase = true) && it.temple.equals("js", ignoreCase = true))
        }
    }

    fun getChallengeById(challengeId: String): Challenge? {
        return getAllChallenges().find { it.id == challengeId }
    }

    fun getAllBadges(): List<Badge> {
        cachedBadges?.let { return it }
        val badges = mutableListOf<Badge>()
        try {
            val jsonString = readAssetFile("badges.json")
            if (jsonString != null) {
                val jsonArray = JSONArray(jsonString)
                for (i in 0 until jsonArray.length()) {
                    try {
                        val obj = jsonArray.getJSONObject(i)
                        badges.add(
                            Badge(
                                id = obj.getString("id"),
                                name = obj.getString("name"),
                                description = obj.getString("description"),
                                icon = obj.getString("icon")
                            )
                        )
                    } catch (_: Exception) {
                        // Skip malformed badge entry safely
                    }
                }
            }
        } catch (_: Exception) {
            badges.addAll(getFallbackBadges())
        }
        if (badges.isEmpty()) {
            badges.addAll(getFallbackBadges())
        }
        cachedBadges = badges
        return badges
    }

    private fun loadChallengesFromAsset(fileName: String, defaultTemple: String): List<Challenge> {
        val result = mutableListOf<Challenge>()
        try {
            val jsonStr = readAssetFile(fileName) ?: return emptyList()
            val jsonArray = JSONArray(jsonStr)
            for (i in 0 until jsonArray.length()) {
                try {
                    val obj = jsonArray.getJSONObject(i)

                    val rules = parseStringList(obj, "validationRules")
                    val requirements = parseStringList(obj, "requirements")
                    val tags = parseStringList(obj, "tags")

                    val options = mutableListOf<MultipleChoiceOption>()
                    if (obj.has("options")) {
                        val optsArray = obj.getJSONArray("options")
                        for (k in 0 until optsArray.length()) {
                            val optObj = optsArray.getJSONObject(k)
                            options.add(
                                MultipleChoiceOption(
                                    text = optObj.getString("text"),
                                    correct = optObj.optBoolean("correct", false)
                                )
                            )
                        }
                    }

                    val xpReward = when {
                        obj.has("xp") -> obj.getInt("xp")
                        obj.has("xpReward") -> obj.getInt("xpReward")
                        else -> 100
                    }

                    val difficulty = obj.optString("difficulty", "beginner")

                    val level = obj.optInt("level", when (difficulty) {
                        "capstone" -> 4
                        "advanced" -> 3
                        "intermediate" -> 2
                        else -> 1
                    })

                    val tier = obj.optString("tier", when {
                        obj.optString("id").contains("cap") -> "capstone"
                        difficulty.isNotBlank() -> difficulty
                        level >= 3 -> "advanced"
                        level == 2 -> "intermediate"
                        else -> "beginner"
                    })

                    val type = obj.optString("type", when {
                        options.isNotEmpty() -> "multiple_choice"
                        obj.has("answer") && obj.optString("answer").isNotBlank() -> "fill_blank"
                        obj.has("errorType") -> "fix_error"
                        else -> "build_from_scratch"
                    })

                    val title = obj.optString("title", "").ifBlank {
                        when {
                            tags.isNotEmpty() -> tags.joinToString(" ") { t -> t.replaceFirstChar { it.uppercase() } }
                            else -> "Challenge ${i + 1}"
                        }
                    }

                    result.add(
                        Challenge(
                            id = obj.getString("id"),
                            temple = obj.optString("temple", defaultTemple),
                            level = level,
                            tier = tier,
                            type = type,
                            title = title,
                            question = obj.optString("question", ""),
                            description = obj.optString("description", ""),
                            options = options,
                            initialCode = obj.optString("initialCode", ""),
                            correctCode = obj.optString("correctCode", ""),
                            answer = obj.optString("answer", ""),
                            requirements = requirements,
                            validationRules = rules,
                            hint = obj.optString("hint", ""),
                            explanation = obj.optString("explanation", ""),
                            errorType = if (obj.has("errorType")) obj.getString("errorType") else null,
                            successMessage = obj.optString("successMessage", "Seal restored successfully!"),
                            xpReward = xpReward,
                            difficulty = difficulty,
                            tags = tags,
                            badge = if (obj.has("badge")) obj.getString("badge") else null
                        )
                    )
                } catch (_: Exception) {
                    // Skip malformed challenge entry safely
                }
            }
        } catch (_: Exception) {
            // Error ignored
        }
        return result
    }

    private fun parseStringList(obj: JSONObject, key: String): List<String> {
        val list = mutableListOf<String>()
        if (obj.has(key)) {
            val array = obj.getJSONArray(key)
            for (j in 0 until array.length()) {
                list.add(array.getString(j))
            }
        }
        return list
    }

    private fun readAssetFile(fileName: String): String? {
        return try {
            context.assets.open(fileName).use { inputStream ->
                BufferedReader(InputStreamReader(inputStream)).use { reader ->
                    reader.readText()
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun getFallbackBadges(): List<Badge> {
        return listOf(
            Badge("first_challenge", "Initiate Coder", "Completed your very first coding challenge in Webtopia.", "military_tech"),
            Badge("hint_free", "Pure Instinct", "Solved a challenge flawlessly without peeking at hints.", "psychology"),
            Badge("html_master", "HTML Master Ninja", "Banished the Dark Bug from the Structure Shrine (HTML Temple).", "account_balance"),
            Badge("css_master", "CSS Style Sensei", "Restored chromatic and visual harmony to the Style Sanctuary.", "palette"),
            Badge("js_master", "JavaScript Code Legend", "Tamed asynchronous chaos and mastered the Logic Labyrinth.", "bolt"),
            Badge("webtopia_savior", "Webtopia Savior", "Conquered all 3 temples and restored permanent balance to the realm!", "workspace_premium")
        )
    }

    private fun getFallbackChallenges(): List<Challenge> {
        return listOf(
            Challenge(
                id = "html_1",
                temple = "html",
                level = 1,
                title = "The Broken Bridge",
                description = "The bridge to the temple is broken! Reconstruct it by assembling the correct HTML elements.",
                initialCode = "<body>\n  <!-- Add the missing elements below -->\n  \n</body>",
                hint = "Start with a <header> for the bridge entrance, then add <p> elements for the path, and <ul> with <li> items.",
                validationRules = listOf("Contains <header>", "Contains <p>", "Contains <ul>", "Contains <li>"),
                successMessage = "The bridge is restored! The Dark Bug retreats... for now.",
                xpReward = 100
            )
        )
    }
}
