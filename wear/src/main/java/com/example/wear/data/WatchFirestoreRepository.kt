package com.example.wear.data

import android.content.Context
import android.util.Log
import com.example.shared.PublicAliasGenerator
import com.example.shared.ScopedEditValidationResult
import com.example.shared.SharedPomodoroSlot
import com.example.shared.SharedProject
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedWorkItem
import com.example.wear.R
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

class WatchFirestoreRepository(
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
            ?: throw IllegalStateException("Google Sign-In required for direct cloud sync.")

    fun observeProjects(userId: String): Flow<List<SharedProject>> = flow {
        require(userId.isNotBlank())
        emitAll(
            db.collection("users").document(userId).collection("projects")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreProjectDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .map { it.toShared() }
                        .sortedByDescending { it.createdAtMillis }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "observeProjects error: ${error.message}")
                    throw error
                }
        )
    }

    fun observeWorkItems(userId: String): Flow<List<SharedWorkItem>> = flow {
        require(userId.isNotBlank())
        emitAll(
            db.collection("users").document(userId).collection("workItems")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreWorkItemDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toShared() }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "observeWorkItems error: ${error.message}")
                    throw error
                }
        )
    }

    suspend fun fetchProjectsOnce(userId: String): List<SharedProject> {
        val snap = db.collection("users").document(userId).collection("projects").get().await()
        return snap.toObjects(FirestoreProjectDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .map { it.toShared() }
            .sortedByDescending { it.createdAtMillis }
    }

    suspend fun fetchWorkItemsOnce(userId: String): List<SharedWorkItem> {
        val snap = db.collection("users").document(userId).collection("workItems").get().await()
        return snap.toObjects(FirestoreWorkItemDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .map { it.toShared() }
    }

    suspend fun createProject(
        name: String,
        description: String,
        colorKey: String,
        iconKey: String,
        deadlineMillis: Long,
        autoDeleteOnComplete: Boolean = false,
        protectedProject: Boolean = false,
        explicitDocId: String? = null
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val trimmedName = name.trim().take(60)
        require(trimmedName.isNotEmpty()) { "Project name cannot be empty." }
        val projectsCol = db.collection("users").document(uid).collection("projects")
        val docRef = if (!explicitDocId.isNullOrBlank()) projectsCol.document(explicitDocId) else projectsCol.document()
        docRef.set(
            mapOf(
                "userId" to uid,
                "name" to trimmedName,
                "description" to description.trim().take(300),
                "colorKey" to WatchProjectColor.safeValueOf(colorKey).name,
                "iconKey" to WatchProjectIcon.safeValueOf(iconKey).name,
                "deadlineMillis" to deadlineMillis.coerceAtLeast(0L),
                "archived" to false,
                "autoDeleteOnComplete" to autoDeleteOnComplete,
                "protectedProject" to protectedProject,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        docRef.id
    }

    suspend fun updateProject(
        projectId: String,
        name: String,
        description: String,
        colorKey: String,
        iconKey: String,
        deadlineMillis: Long,
        autoDeleteOnComplete: Boolean = false,
        protectedProject: Boolean = false
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val trimmedName = name.trim().take(60)
        require(projectId.isNotBlank() && trimmedName.isNotEmpty())
        db.collection("users").document(uid).collection("projects").document(projectId)
            .update(
                mapOf(
                    "name" to trimmedName,
                    "description" to description.trim().take(300),
                    "colorKey" to WatchProjectColor.safeValueOf(colorKey).name,
                    "iconKey" to WatchProjectIcon.safeValueOf(iconKey).name,
                    "deadlineMillis" to deadlineMillis.coerceAtLeast(0L),
                    "autoDeleteOnComplete" to autoDeleteOnComplete,
                    "protectedProject" to protectedProject,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Unit
    }

    suspend fun setProjectArchived(projectId: String, archived: Boolean): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(projectId.isNotBlank())
        db.collection("users").document(uid).collection("projects").document(projectId)
            .update(
                mapOf(
                    "archived" to archived,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Unit
    }

    suspend fun deleteProjectAndWorkItems(projectId: String, childItemIds: List<String>): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(projectId.isNotBlank())
        val userRef = db.collection("users").document(uid)
        val batch = db.batch()
        childItemIds.filter { it.isNotBlank() }.forEach { childId ->
            batch.delete(userRef.collection("workItems").document(childId))
        }
        batch.delete(userRef.collection("projects").document(projectId))
        batch.commit().await()
        Unit
    }

    suspend fun createWorkItem(
        projectId: String,
        title: String,
        notes: String,
        priorityKey: String,
        scheduledStartMillis: Long,
        scheduleHasTime: Boolean = true,
        pomodoroWorkMinutes: Long,
        pomodoroBreakMinutes: Long,
        pomodoroWorkPeriods: Long,
        pomodoroBreakCount: Long,
        deadlineMillis: Long,
        deadlineHasTime: Boolean = false,
        recurrenceType: String = SharedRecurrenceEngine.RECURRENCE_NONE,
        recurrenceDaysMask: Long = 0L,
        recurrenceIntervalDays: Long = 1L,
        recurrenceMaxCount: Long = 0L,
        recurrenceEndAfterDays: Long = 0L,
        recurrenceEndAnchorMillis: Long = 0L,
        cardFinishOverride: String = "",
        explicitDocId: String? = null
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val cleanProjectId = projectId.trim()
        val trimmedTitle = title.trim().take(100)
        require(trimmedTitle.isNotEmpty())

        val safePeriods = pomodoroWorkPeriods.coerceIn(1L, 12L)
        val safeWorkMins = pomodoroWorkMinutes.coerceIn(1L, 120L)
        val safeBreakMins = pomodoroBreakMinutes.coerceIn(1L, 60L)
        val safeBreaks = pomodoroBreakCount.coerceIn(0L, safePeriods)
        val safeDuration = (safePeriods * safeWorkMins).coerceIn(1L, 1440L)

        val cleanRecMask = SharedRecurrenceEngine.sanitizeMask(recurrenceDaysMask)
        val rawRecType = SharedRecurrenceEngine.sanitizeType(recurrenceType)
        val safeRecType = if (rawRecType == SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS && cleanRecMask == 0L) {
            SharedRecurrenceEngine.RECURRENCE_NONE
        } else {
            rawRecType
        }
        val safeRecInterval = SharedRecurrenceEngine.sanitizeInterval(recurrenceIntervalDays)
        val isRecActive = SharedRecurrenceEngine.isRecurring(safeRecType, cleanRecMask, safeRecInterval)
        val safeMaxCount = if (isRecActive) SharedRecurrenceEngine.sanitizeMaxCount(recurrenceMaxCount) else 0L
        val safeEndAfterDays = if (isRecActive) SharedRecurrenceEngine.sanitizeEndAfterDays(recurrenceEndAfterDays) else 0L
        val safeAnchorMillis = if (isRecActive && safeEndAfterDays > 0L) {
            SharedRecurrenceEngine.resolveEndAnchorMillis(
                explicitAnchorMillis = recurrenceEndAnchorMillis,
                scheduledStartMillis = scheduledStartMillis,
                nowMillis = System.currentTimeMillis()
            )
        } else 0L

        val itemsCol = db.collection("users").document(uid).collection("workItems")
        val docRef = if (!explicitDocId.isNullOrBlank()) itemsCol.document(explicitDocId) else itemsCol.document()
        val generatedPublicName = PublicAliasGenerator.generate(docRef.id)
        docRef.set(
            mapOf(
                "userId" to uid,
                "projectId" to cleanProjectId,
                "title" to trimmedTitle,
                "notes" to notes.trim().take(500),
                "priority" to WatchWorkPriority.safeValueOf(priorityKey).name,
                "status" to WatchWorkStatus.TODO.name,
                "scheduledStartMillis" to scheduledStartMillis.coerceAtLeast(0L),
                "scheduleHasTime" to scheduleHasTime,
                "projectedDurationMinutes" to safeDuration,
                "deadlineMillis" to deadlineMillis.coerceAtLeast(0L),
                "deadlineHasTime" to deadlineHasTime,
                "progressPercent" to 0L,
                "elapsedSeconds" to 0L,
                "sessionStartedAtMillis" to 0L,
                "pomodoroWorkMinutes" to safeWorkMins,
                "pomodoroBreakMinutes" to safeBreakMins,
                "pomodoroWorkPeriods" to safePeriods,
                "pomodoroBreakCount" to safeBreaks,
                "pomodoroPhase" to "WORK",
                "currentPeriodIndex" to 1L,
                "phaseElapsedSeconds" to 0L,
                "recurrenceType" to safeRecType,
                "recurrenceDaysMask" to cleanRecMask,
                "recurrenceIntervalDays" to safeRecInterval,
                "recurrenceMaxCount" to safeMaxCount,
                "recurrenceCompletedCount" to 0L,
                "recurrenceEndAfterDays" to safeEndAfterDays,
                "recurrenceEndAnchorMillis" to safeAnchorMillis,
                "recurrenceSeriesFinished" to false,
                "publicName" to generatedPublicName,
                "cardFinishOverride" to (com.example.shared.SharedCardMaterial.fromOverrideOrNull(cardFinishOverride)?.name ?: ""),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        docRef.id
    }

    suspend fun updateWorkItemDetails(
        existingItem: SharedWorkItem,
        projectId: String,
        title: String,
        notes: String,
        priorityKey: String,
        scheduledStartMillis: Long,
        scheduleHasTime: Boolean = true,
        pomodoroWorkMinutes: Long,
        pomodoroBreakMinutes: Long,
        pomodoroWorkPeriods: Long,
        pomodoroBreakCount: Long,
        deadlineMillis: Long,
        deadlineHasTime: Boolean = false,
        recurrenceType: String = existingItem.recurrenceType,
        recurrenceDaysMask: Long = existingItem.recurrenceDaysMask,
        recurrenceIntervalDays: Long = existingItem.recurrenceIntervalDays,
        recurrenceMaxCount: Long = existingItem.recurrenceMaxCount,
        recurrenceEndAfterDays: Long = existingItem.recurrenceEndAfterDays,
        recurrenceEndAnchorMillis: Long = existingItem.recurrenceEndAnchorMillis,
        cardFinishOverride: String = existingItem.cardFinishOverride
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanProjectId = projectId.trim()
        val trimmedTitle = title.trim().take(100)
        require(existingItem.id.isNotBlank() && trimmedTitle.isNotEmpty())

        val safePeriods = pomodoroWorkPeriods.coerceIn(1L, 12L)
        val safeWorkMins = pomodoroWorkMinutes.coerceIn(1L, 120L)
        val safeBreakMins = pomodoroBreakMinutes.coerceIn(1L, 60L)
        val safeBreaks = pomodoroBreakCount.coerceIn(0L, safePeriods)
        val safeDuration = (safePeriods * safeWorkMins).coerceIn(1L, 1440L)

        val clampedIndex = existingItem.currentPeriodIndex.coerceIn(1L, safePeriods)
        val clampedPhase = if (safeBreaks == 0L && existingItem.pomodoroPhase == "BREAK") "WORK" else existingItem.pomodoroPhase

        val cleanRecMask = SharedRecurrenceEngine.sanitizeMask(recurrenceDaysMask)
        val rawRecType = SharedRecurrenceEngine.sanitizeType(recurrenceType)
        val safeRecType = if (rawRecType == SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS && cleanRecMask == 0L) {
            SharedRecurrenceEngine.RECURRENCE_NONE
        } else {
            rawRecType
        }
        val safeRecInterval = SharedRecurrenceEngine.sanitizeInterval(recurrenceIntervalDays)
        val isRecActive = SharedRecurrenceEngine.isRecurring(safeRecType, cleanRecMask, safeRecInterval)
        val safeMaxCount = if (isRecActive) SharedRecurrenceEngine.sanitizeMaxCount(recurrenceMaxCount) else 0L
        val safeEndAfterDays = if (isRecActive) SharedRecurrenceEngine.sanitizeEndAfterDays(recurrenceEndAfterDays) else 0L
        val safeAnchorMillis = if (isRecActive && safeEndAfterDays > 0L) {
            val seedAnchor = if (existingItem.recurrenceEndAfterDays == safeEndAfterDays && recurrenceEndAnchorMillis > 0L) {
                recurrenceEndAnchorMillis
            } else 0L
            SharedRecurrenceEngine.resolveEndAnchorMillis(
                explicitAnchorMillis = seedAnchor,
                scheduledStartMillis = scheduledStartMillis,
                nowMillis = System.currentTimeMillis()
            )
        } else 0L
        val safeCompletedCount = if (isRecActive) {
            SharedRecurrenceEngine.sanitizeCompletedCount(existingItem.recurrenceCompletedCount)
        } else 0L

        db.collection("users").document(uid).collection("workItems").document(existingItem.id)
            .update(
                mapOf(
                    "projectId" to cleanProjectId,
                    "title" to trimmedTitle,
                    "notes" to notes.trim().take(500),
                    "priority" to WatchWorkPriority.safeValueOf(priorityKey).name,
                    "scheduledStartMillis" to scheduledStartMillis.coerceAtLeast(0L),
                    "scheduleHasTime" to scheduleHasTime,
                    "projectedDurationMinutes" to safeDuration,
                    "deadlineMillis" to deadlineMillis.coerceAtLeast(0L),
                    "deadlineHasTime" to deadlineHasTime,
                    "pomodoroWorkMinutes" to safeWorkMins,
                    "pomodoroBreakMinutes" to safeBreakMins,
                    "pomodoroWorkPeriods" to safePeriods,
                    "pomodoroBreakCount" to safeBreaks,
                    "pomodoroPhase" to clampedPhase,
                    "currentPeriodIndex" to clampedIndex,
                    "phaseElapsedSeconds" to existingItem.phaseElapsedSeconds.coerceIn(0L, 86_400L),
                    "recurrenceType" to safeRecType,
                    "recurrenceDaysMask" to cleanRecMask,
                    "recurrenceIntervalDays" to safeRecInterval,
                    "recurrenceMaxCount" to safeMaxCount,
                    "recurrenceCompletedCount" to safeCompletedCount,
                    "recurrenceEndAfterDays" to safeEndAfterDays,
                    "recurrenceEndAnchorMillis" to safeAnchorMillis,
                    "recurrenceSeriesFinished" to false,
                    "cardFinishOverride" to (com.example.shared.SharedCardMaterial.fromOverrideOrNull(cardFinishOverride)?.name ?: ""),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Unit
    }

    suspend fun updateTaskScheduleAndFocus(
        existingItem: SharedWorkItem,
        valid: ScopedEditValidationResult.Valid
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(existingItem.id.isNotBlank()) { "Work item ID is required." }
        require(existingItem.status != WatchWorkStatus.DONE.name) { "Completed tasks cannot be edited." }

        val clampedIndex = existingItem.currentPeriodIndex.coerceIn(1L, valid.pomodoroWorkPeriods)
        val clampedPhase = if (valid.pomodoroBreakCount == 0L && existingItem.pomodoroPhase == "BREAK") {
            "WORK"
        } else {
            existingItem.pomodoroPhase
        }

        db.collection("users").document(uid).collection("workItems").document(existingItem.id)
            .update(
                mapOf(
                    "scheduledStartMillis" to valid.scheduledStartMillis.coerceAtLeast(0L),
                    "scheduleHasTime" to valid.scheduleHasTime,
                    "deadlineMillis" to valid.deadlineMillis.coerceAtLeast(0L),
                    "deadlineHasTime" to valid.deadlineHasTime,
                    "pomodoroWorkMinutes" to valid.pomodoroWorkMinutes,
                    "pomodoroBreakMinutes" to valid.pomodoroBreakMinutes,
                    "pomodoroWorkPeriods" to valid.pomodoroWorkPeriods,
                    "pomodoroBreakCount" to valid.pomodoroBreakCount,
                    "projectedDurationMinutes" to valid.projectedDurationMinutes,
                    "pomodoroPhase" to clampedPhase,
                    "currentPeriodIndex" to clampedIndex,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Unit
    }

    suspend fun startWorkSession(
        targetItem: SharedWorkItem,
        currentlyRunningItem: SharedWorkItem?,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(targetItem.id.isNotBlank())
        val collection = db.collection("users").document(uid).collection("workItems")
        val batch = db.batch()

        if (currentlyRunningItem != null && currentlyRunningItem.id != targetItem.id && currentlyRunningItem.id.isNotBlank()) {
            // Shared transition rule — identical to the phone repository's behavior.
            batch.update(
                collection.document(currentlyRunningItem.id),
                currentlyRunningItem.pausedAt(nowMillis).toFirestoreFields() +
                    ("updatedAt" to FieldValue.serverTimestamp())
            )
        }

        batch.update(
            collection.document(targetItem.id),
            targetItem.startedAt(nowMillis).toFirestoreFields() +
                ("updatedAt" to FieldValue.serverTimestamp())
        )
        batch.commit().await()
        Unit
    }

    suspend fun pauseWorkSession(
        item: SharedWorkItem,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(item.id.isNotBlank())
        db.collection("users").document(uid).collection("workItems").document(item.id)
            .update(
                item.pausedAt(nowMillis).toFirestoreFields() +
                    ("updatedAt" to FieldValue.serverTimestamp())
            ).await()
        Unit
    }

    suspend fun advancePomodoroPhase(
        item: SharedWorkItem,
        autoContinue: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<SharedPomodoroSlot?> = runCatching {
        val uid = requireUserId()
        require(item.id.isNotBlank())
        val docRef = db.collection("users").document(uid).collection("workItems").document(item.id)

        db.runTransaction { tx ->
            val currentDoc = tx.get(docRef).toObject(FirestoreWorkItemDoc::class.java)?.toShared() ?: item
            if (currentDoc.pomodoroPhase != item.pomodoroPhase ||
                currentDoc.currentPeriodIndex != item.currentPeriodIndex ||
                currentDoc.status == WatchWorkStatus.DONE.name
            ) {
                return@runTransaction null
            }

            val nextSlot = currentDoc.computePomodoroSnapshot(nowMillis).nextSlot
            val keepRunning = autoContinue || currentDoc.status == WatchWorkStatus.IN_PROGRESS.name
            // Shared transition rule — same clamping and terminal-slot handling as phone.
            tx.update(
                docRef,
                currentDoc.advancedAt(nowMillis, nextSlot, keepRunning).toFirestoreFields() +
                    ("updatedAt" to FieldValue.serverTimestamp())
            )
            nextSlot
        }.await()
    }

    suspend fun rewindPomodoroPhase(
        item: SharedWorkItem,
        autoContinue: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<SharedPomodoroSlot?> = runCatching {
        val uid = requireUserId()
        require(item.id.isNotBlank())
        val docRef = db.collection("users").document(uid).collection("workItems").document(item.id)

        db.runTransaction { tx ->
            val currentDoc = tx.get(docRef).toObject(FirestoreWorkItemDoc::class.java)?.toShared() ?: item
            if (currentDoc.pomodoroPhase != item.pomodoroPhase ||
                currentDoc.currentPeriodIndex != item.currentPeriodIndex ||
                currentDoc.status == WatchWorkStatus.DONE.name
            ) {
                return@runTransaction null
            }

            val previousSlot = currentDoc.computePomodoroSnapshot(nowMillis).previousSlot
                ?: return@runTransaction null
            val keepRunning = autoContinue || currentDoc.status == WatchWorkStatus.IN_PROGRESS.name
            tx.update(
                docRef,
                currentDoc.rewoundAt(nowMillis, previousSlot, keepRunning).toFirestoreFields() +
                    ("updatedAt" to FieldValue.serverTimestamp())
            )
            previousSlot
        }.await()
    }

    suspend fun completeWorkSession(
        item: SharedWorkItem,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<Boolean> = runCatching {
        val uid = requireUserId()
        require(item.id.isNotBlank())
        val (update, rolledOver) = item.rolledOverOrCompletedAt(nowMillis)
        db.collection("users").document(uid).collection("workItems").document(item.id)
            .update(
                update.toFirestoreFields() +
                    ("updatedAt" to FieldValue.serverTimestamp())
            ).await()
        rolledOver
    }

    suspend fun reopenWorkItem(item: SharedWorkItem): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(item.id.isNotBlank())
        db.collection("users").document(uid).collection("workItems").document(item.id)
            .update(
                item.reopenedAt().toFirestoreFields() +
                    ("updatedAt" to FieldValue.serverTimestamp())
            ).await()
        Unit
    }

    suspend fun resetWorkSession(item: SharedWorkItem): Result<Unit> = reopenWorkItem(item)

    suspend fun rescheduleWorkItemDate(
        item: SharedWorkItem,
        scheduledStartMillis: Long,
        scheduleHasTime: Boolean = item.scheduleHasTime
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(item.id.isNotBlank())
        db.collection("users").document(uid).collection("workItems").document(item.id)
            .update(
                mapOf(
                    "scheduledStartMillis" to scheduledStartMillis.coerceAtLeast(0L),
                    "scheduleHasTime" to scheduleHasTime,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Unit
    }

    suspend fun postponeWorkItem(item: SharedWorkItem, plusMillis: Long = 86_400_000L): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(item.id.isNotBlank())
        val baseStart = if (item.scheduledStartMillis > 0L) item.scheduledStartMillis else System.currentTimeMillis()
        val newStart = baseStart + plusMillis
        db.collection("users").document(uid).collection("workItems").document(item.id)
            .update(
                mapOf(
                    "scheduledStartMillis" to newStart.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Unit
    }

    suspend fun duplicateWorkItem(item: SharedWorkItem): Result<String> {
        val copyTitle = if (item.title.length + 7 <= 100) "${item.title} (Copy)" else item.title.take(93) + " (Copy)"
        val freshAnchor = if (item.recurrenceEndAfterDays > 0L) {
            SharedRecurrenceEngine.resolveEndAnchorMillis(0L, item.scheduledStartMillis, System.currentTimeMillis())
        } else 0L
        return createWorkItem(
            projectId = item.projectId,
            title = copyTitle,
            notes = item.notes,
            priorityKey = item.priority,
            scheduledStartMillis = item.scheduledStartMillis,
            scheduleHasTime = item.scheduleHasTime,
            pomodoroWorkMinutes = item.effectiveWorkMinutes,
            pomodoroBreakMinutes = item.effectiveBreakMinutes,
            pomodoroWorkPeriods = item.effectiveWorkPeriods,
            pomodoroBreakCount = item.effectiveBreakCount,
            deadlineMillis = item.deadlineMillis,
            deadlineHasTime = item.deadlineHasTime,
            recurrenceType = item.recurrenceType,
            recurrenceDaysMask = item.recurrenceDaysMask,
            recurrenceIntervalDays = item.recurrenceIntervalDays,
            recurrenceMaxCount = item.recurrenceMaxCount,
            recurrenceEndAfterDays = item.recurrenceEndAfterDays,
            recurrenceEndAnchorMillis = freshAnchor,
            cardFinishOverride = item.cardFinishOverride
        )
    }

    suspend fun updateProgressPercent(item: SharedWorkItem, newPercent: Long): Result<Boolean> = runCatching {
        val uid = requireUserId()
        require(item.id.isNotBlank())
        val (update, rolledOver) = item.progressUpdatedAt(System.currentTimeMillis(), newPercent)
        db.collection("users").document(uid).collection("workItems").document(item.id)
            .update(
                update.toFirestoreFields() +
                    ("updatedAt" to FieldValue.serverTimestamp())
            ).await()
        rolledOver
    }

    suspend fun deleteWorkItem(workItemId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(workItemId.isNotBlank())
        db.collection("users").document(uid).collection("workItems").document(workItemId)
            .delete().await()
        Unit
    }

    private companion object {
        const val TAG = "WatchFirestoreRepo"
    }
}
