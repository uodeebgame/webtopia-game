package com.example.data.cloud

import android.content.Context
import com.egyphs.webtopia.qrcmrm.R
import com.example.data.model.PlayerProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudProgressRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val PROFILE_DOC_ID = "profile"
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeRemoteProgress(expectedUid: String): Flow<CloudUserProgress?> = flow {
        val uid = requireUserId()
        check(uid == expectedUid) { "Signed-in user changed; refusing cross-user listener." }
        val docRef = db.collection("users").document(uid)
            .collection("progress").document(PROFILE_DOC_ID)
        val path = docRef.path
        docRef.snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(
                    CloudUserProgress::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.GET, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun fetchRemoteProgress(expectedUid: String): Result<CloudUserProgress?> {
        var docPath = "users/$expectedUid/progress/$PROFILE_DOC_ID"
        return try {
            val uid = requireUserId()
            check(uid == expectedUid) { "Signed-in user changed; refusing cross-user read." }
            val docRef = db.collection("users").document(uid)
                .collection("progress").document(PROFILE_DOC_ID)
            docPath = docRef.path
            val snapshot = docRef.get().await()
            val progress = if (snapshot.exists()) {
                snapshot.toObject(
                    CloudUserProgress::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else {
                null
            }
            Result.success(progress)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertProgress(expectedUid: String, profile: PlayerProfile): Result<Unit> {
        var docPath = "users/$expectedUid/progress/$PROFILE_DOC_ID"
        return try {
            val uid = requireUserId()
            check(uid == expectedUid) { "Signed-in user changed; refusing cross-user write." }
            val docRef = db.collection("users").document(uid)
                .collection("progress").document(PROFILE_DOC_ID)
            docPath = docRef.path

            val safeCompleted = profile.completedLevels.map { it.take(128) }.filter { it.isNotEmpty() }.take(500)
            val safeBadges = profile.unlockedBadges.map { it.take(128) }.filter { it.isNotEmpty() }.take(200)
            val safePurchased = (profile.purchasedItemIds + setOf("skin_default", "theme_cyber"))
                .map { it.take(128) }
                .filter { it.isNotEmpty() }
                .take(100)
            val safeSkin = profile.equippedSkinId.ifBlank { "skin_default" }.take(64)
            val safeTheme = profile.equippedThemeId.ifBlank { "theme_cyber" }.take(64)

            val mutableFields = mapOf<String, Any>(
                "xp" to profile.xp.coerceIn(0, 10_000_000),
                "level" to profile.level.coerceIn(1, 100),
                "completedLevels" to safeCompleted,
                "unlockedBadges" to safeBadges,
                "hintsUsed" to profile.hintsUsed.coerceIn(0, 1_000_000),
                "totalAttempts" to profile.totalAttempts.coerceIn(0, 1_000_000),
                "flawlessCompletions" to profile.flawlessCompletions.coerceIn(0, 1_000_000),
                "hintScrollsRemaining" to profile.hintScrollsRemaining.coerceIn(0, 100_000),
                "equippedSkinId" to safeSkin,
                "equippedThemeId" to safeTheme,
                "purchasedItemIds" to safePurchased,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val existingSnapshot = docRef.get().await()
            if (existingSnapshot.exists()) {
                docRef.update(mutableFields).await()
            } else {
                val createPayload = mutableFields + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRemoteProgress(expectedUid: String): Result<Unit> {
        var docPath = "users/$expectedUid/progress/$PROFILE_DOC_ID"
        return try {
            val uid = requireUserId()
            check(uid == expectedUid) { "Signed-in user changed; refusing cross-user delete." }
            val docRef = db.collection("users").document(uid)
                .collection("progress").document(PROFILE_DOC_ID)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
