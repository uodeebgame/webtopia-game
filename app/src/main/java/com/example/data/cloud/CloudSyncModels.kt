package com.example.data.cloud

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

sealed interface CloudSyncStatus {
    data object SignedOut : CloudSyncStatus
    data object Syncing : CloudSyncStatus
    data object Synced : CloudSyncStatus
    data class Error(val message: String) : CloudSyncStatus
}

data class CloudAccountInfo(
    val uid: String,
    val displayName: String?,
    val email: String?
)

@Keep
@IgnoreExtraProperties
data class CloudUserProgress(
    val userId: String = "",
    val xp: Long = 0L,
    val level: Long = 1L,
    val completedLevels: List<String> = emptyList(),
    val unlockedBadges: List<String> = emptyList(),
    val hintsUsed: Long = 0L,
    val totalAttempts: Long = 0L,
    val flawlessCompletions: Long = 0L,
    val hintScrollsRemaining: Long = 5L,
    val equippedSkinId: String = "skin_default",
    val equippedThemeId: String = "theme_cyber",
    val purchasedItemIds: List<String> = listOf("skin_default", "theme_cyber"),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        Firebase.auth.currentUser
    } catch (_: Throwable) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}
