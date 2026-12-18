package com.example.data

import android.content.Context
import com.example.R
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
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

class NfcTagRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing NFC tags.")

    fun observeTags(userId: String): Flow<List<NfcTagRecord>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/nfcTags"
        emitAll(
            db.collection("users").document(userId).collection("nfcTags")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(NfcTagRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: it.lastTappedAtMillis }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createTag(
        tagId: String? = null,
        label: String,
        actionType: NfcTagActionType,
        targetId: String,
        targetTitleSnapshot: String
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/nfcTags"
        return try {
            val uid = requireUserId()
            val cleanLabel = label.trim().take(48)
            require(cleanLabel.isNotEmpty()) { "Tag label cannot be empty." }
            val cleanTargetId = if (actionType.requiresTarget) targetId.trim() else ""
            if (actionType.requiresTarget) {
                require(VALID_ID_REGEX.matches(cleanTargetId)) { "A valid target is required for ${actionType.label}." }
            }
            val cleanTitle = targetTitleSnapshot.trim().take(100)
            val collection = db.collection("users").document(uid).collection("nfcTags")
            val docRef = if (!tagId.isNullOrBlank() && VALID_ID_REGEX.matches(tagId)) {
                collection.document(tagId)
            } else {
                collection.document()
            }
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "label" to cleanLabel,
                "actionType" to actionType.name,
                "targetId" to cleanTargetId,
                "targetTitleSnapshot" to cleanTitle,
                "lastTappedAtMillis" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTag(
        tagId: String,
        label: String,
        actionType: NfcTagActionType,
        targetId: String,
        targetTitleSnapshot: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/nfcTags/$tagId"
        return try {
            val uid = requireUserId()
            require(VALID_ID_REGEX.matches(tagId)) { "Valid tag ID is required." }
            val cleanLabel = label.trim().take(48)
            require(cleanLabel.isNotEmpty()) { "Tag label cannot be empty." }
            val cleanTargetId = if (actionType.requiresTarget) targetId.trim() else ""
            if (actionType.requiresTarget) {
                require(VALID_ID_REGEX.matches(cleanTargetId)) { "A valid target is required for ${actionType.label}." }
            }
            val docRef = db.collection("users").document(uid).collection("nfcTags").document(tagId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "label" to cleanLabel,
                    "actionType" to actionType.name,
                    "targetId" to cleanTargetId,
                    "targetTitleSnapshot" to targetTitleSnapshot.trim().take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordTagTap(tagId: String, tappedAtMillis: Long = System.currentTimeMillis()): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/nfcTags/$tagId"
        return try {
            val uid = requireUserId()
            if (!VALID_ID_REGEX.matches(tagId)) return Result.success(Unit)
            val docRef = db.collection("users").document(uid).collection("nfcTags").document(tagId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "lastTappedAtMillis" to tappedAtMillis.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Silently ignore NOT_FOUND when scanning a tag whose cloud record was deleted.
            if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                return Result.success(Unit)
            }
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTag(tagId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/nfcTags/$tagId"
        return try {
            val uid = requireUserId()
            require(VALID_ID_REGEX.matches(tagId)) { "Valid tag ID is required." }
            val docRef = db.collection("users").document(uid).collection("nfcTags").document(tagId)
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
