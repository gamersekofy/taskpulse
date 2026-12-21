package com.example.data

import android.content.Context
import com.example.R
import com.example.shared.ScopedEditValidationResult
import com.example.shared.SharedRecurrenceEngine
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

class TaskPulseRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeProjects(userId: String): Flow<List<Project>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/projects"
        emitAll(
            db.collection("users").document(userId).collection("projects")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Project::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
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

    fun observeWorkItems(userId: String): Flow<List<WorkItem>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/workItems"
        emitAll(
            db.collection("users").document(userId).collection("workItems")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(WorkItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun createProject(
        name: String,
        description: String,
        color: ProjectColor,
        icon: ProjectIcon,
        deadlineMillis: Long,
        autoDeleteOnComplete: Boolean = false,
        protectedProject: Boolean = false
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            val trimmedName = name.trim().take(60)
            require(trimmedName.isNotEmpty()) { "Project name cannot be empty." }
            val trimmedDesc = description.trim().take(300)
            val safeDeadline = deadlineMillis.coerceAtLeast(0L)

            val docRef = db.collection("users").document(uid).collection("projects").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to trimmedName,
                "description" to trimmedDesc,
                "colorKey" to color.name,
                "iconKey" to icon.name,
                "deadlineMillis" to safeDeadline,
                "archived" to false,
                "autoDeleteOnComplete" to autoDeleteOnComplete,
                "protectedProject" to protectedProject,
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

    suspend fun updateProject(
        projectId: String,
        name: String,
        description: String,
        color: ProjectColor,
        icon: ProjectIcon,
        deadlineMillis: Long,
        autoDeleteOnComplete: Boolean = false,
        protectedProject: Boolean = false
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Project ID is required." }
            val trimmedName = name.trim().take(60)
            require(trimmedName.isNotEmpty()) { "Project name cannot be empty." }
            val trimmedDesc = description.trim().take(300)

            val docRef = db.collection("users").document(uid).collection("projects").document(projectId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "name" to trimmedName,
                    "description" to trimmedDesc,
                    "colorKey" to color.name,
                    "iconKey" to icon.name,
                    "deadlineMillis" to deadlineMillis.coerceAtLeast(0L),
                    "autoDeleteOnComplete" to autoDeleteOnComplete,
                    "protectedProject" to protectedProject,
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

    suspend fun setProjectArchived(projectId: String, archived: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Project ID is required." }
            val docRef = db.collection("users").document(uid).collection("projects").document(projectId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "archived" to archived,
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

    suspend fun deleteProjectAndWorkItems(projectId: String, childItemIds: List<String>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Project ID is required." }
            val userRef = db.collection("users").document(uid)
            val batch = db.batch()
            childItemIds.filter { it.isNotBlank() }.forEach { itemId ->
                batch.delete(userRef.collection("workItems").document(itemId))
            }
            val projRef = userRef.collection("projects").document(projectId)
            docPath = projRef.path
            batch.delete(projRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createWorkItem(
        projectId: String,
        title: String,
        notes: String,
        priority: WorkPriority,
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
        enableDndDuringFocus: Boolean = false,
        publicName: String = "",
        cardFinishOverride: String = ""
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workItems"
        return try {
            val uid = requireUserId()
            val cleanProjectId = projectId.trim()
            val trimmedTitle = title.trim().take(100)
            require(trimmedTitle.isNotEmpty()) { "Work item title cannot be empty." }
            val trimmedNotes = notes.trim().take(500)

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

            val docRef = db.collection("users").document(uid).collection("workItems").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "projectId" to cleanProjectId,
                "title" to trimmedTitle,
                "notes" to trimmedNotes,
                "priority" to priority.name,
                "status" to WorkStatus.TODO.name,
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
                "pomodoroPhase" to PomodoroPhase.WORK.name,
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
                "enableDndDuringFocus" to enableDndDuringFocus,
                "publicName" to publicName.ifBlank {
                    com.example.shared.PublicAliasGenerator.generate(seed = "${docRef.id}_$trimmedTitle")
                }.take(40),
                "cardFinishOverride" to (com.example.shared.SharedCardMaterial.fromOverrideOrNull(cardFinishOverride)?.name ?: ""),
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

    suspend fun updateWorkItemDetails(
        existingItem: WorkItem,
        projectId: String,
        title: String,
        notes: String,
        priority: WorkPriority,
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
        enableDndDuringFocus: Boolean = existingItem.enableDndDuringFocus,
        cardFinishOverride: String = existingItem.cardFinishOverride
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workItems/${existingItem.id}"
        return try {
            val uid = requireUserId()
            require(existingItem.id.isNotBlank()) { "Work item ID is required." }
            val cleanProjectId = projectId.trim()
            val trimmedTitle = title.trim().take(100)
            require(trimmedTitle.isNotEmpty()) { "Work item title cannot be empty." }

            val safePeriods = pomodoroWorkPeriods.coerceIn(1L, 12L)
            val safeWorkMins = pomodoroWorkMinutes.coerceIn(1L, 120L)
            val safeBreakMins = pomodoroBreakMinutes.coerceIn(1L, 60L)
            val safeBreaks = pomodoroBreakCount.coerceIn(0L, safePeriods)
            val safeDuration = (safePeriods * safeWorkMins).coerceIn(1L, 1440L)

            val clampedIndex = existingItem.currentPeriodIndex.coerceIn(1L, safePeriods)
            val clampedPhase = if (safeBreaks == 0L && existingItem.phaseEnum == PomodoroPhase.BREAK) {
                PomodoroPhase.WORK.name
            } else {
                existingItem.phaseEnum.name
            }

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

            val docRef = db.collection("users").document(uid).collection("workItems").document(existingItem.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "projectId" to cleanProjectId,
                    "title" to trimmedTitle,
                    "notes" to notes.trim().take(500),
                    "priority" to priority.name,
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
                    "phaseElapsedSeconds" to existingItem.phaseElapsedSeconds.coerceIn(0L, 86400L),
                    "recurrenceType" to safeRecType,
                    "recurrenceDaysMask" to cleanRecMask,
                    "recurrenceIntervalDays" to safeRecInterval,
                    "recurrenceMaxCount" to safeMaxCount,
                    "recurrenceCompletedCount" to safeCompletedCount,
                    "recurrenceEndAfterDays" to safeEndAfterDays,
                    "recurrenceEndAnchorMillis" to safeAnchorMillis,
                    "recurrenceSeriesFinished" to false,
                    "enableDndDuringFocus" to enableDndDuringFocus,
                    "cardFinishOverride" to (com.example.shared.SharedCardMaterial.fromOverrideOrNull(cardFinishOverride)?.name ?: ""),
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

    suspend fun updateTaskScheduleAndFocus(
        existingItem: WorkItem,
        valid: ScopedEditValidationResult.Valid
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workItems/${existingItem.id}"
        return try {
            val uid = requireUserId()
            require(existingItem.id.isNotBlank()) { "Work item ID is required." }
            require(existingItem.statusEnum != WorkStatus.DONE) { "Completed tasks cannot be edited." }

            val clampedIndex = existingItem.currentPeriodIndex.coerceIn(1L, valid.pomodoroWorkPeriods)
            val clampedPhase = if (valid.pomodoroBreakCount == 0L && existingItem.phaseEnum == PomodoroPhase.BREAK) {
                PomodoroPhase.WORK.name
            } else {
                existingItem.phaseEnum.name
            }

            val docRef = db.collection("users").document(uid).collection("workItems").document(existingItem.id)
            docPath = docRef.path
            docRef.update(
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
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun postponeWorkItem(item: WorkItem, plusMillis: Long = 86_400_000L): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workItems/${item.id}"
        return try {
            val uid = requireUserId()
            require(item.id.isNotBlank()) { "Work item ID is required." }
            val baseStart = if (item.scheduledStartMillis > 0L) item.scheduledStartMillis else System.currentTimeMillis()
            val newStart = baseStart + plusMillis

            val docRef = db.collection("users").document(uid).collection("workItems").document(item.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "scheduledStartMillis" to newStart.coerceAtLeast(0L),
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

    suspend fun duplicateWorkItem(item: WorkItem): Result<String> {
        val copyTitle = if (item.title.length + 7 <= 100) "${item.title} (Copy)" else item.title.take(93) + " (Copy)"
        val freshAnchor = if (item.recurrenceEndAfterDays > 0L) {
            SharedRecurrenceEngine.resolveEndAnchorMillis(0L, item.scheduledStartMillis, System.currentTimeMillis())
        } else 0L
        return createWorkItem(
            projectId = item.projectId,
            title = copyTitle,
            notes = item.notes,
            priority = item.priorityEnum,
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
            enableDndDuringFocus = item.enableDndDuringFocus,
            cardFinishOverride = item.cardFinishOverride
        )
    }

    suspend fun startWorkSession(
        targetItem: WorkItem,
        currentlyRunningItem: WorkItem?,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workItems/${targetItem.id}"
        return try {
            val uid = requireUserId()
            require(targetItem.id.isNotBlank()) { "Work item ID is required." }
            val collection = db.collection("users").document(uid).collection("workItems")
            val batch = db.batch()

            if (currentlyRunningItem != null && currentlyRunningItem.id != targetItem.id && currentlyRunningItem.id.isNotBlank()) {
                // Pause the prior item using the same shared transition rule the watch uses.
                val pauseUpdate = currentlyRunningItem.toShared().pausedAt(nowMillis)
                batch.update(
                    collection.document(currentlyRunningItem.id),
                    pauseUpdate.toFirestoreFields() + ("updatedAt" to FieldValue.serverTimestamp())
                )
            }

            val startUpdate = targetItem.toShared().startedAt(nowMillis)
            val targetRef = collection.document(targetItem.id)
            docPath = targetRef.path
            batch.update(
                targetRef,
                startUpdate.toFirestoreFields() + ("updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun pauseWorkSession(
        item: WorkItem,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workItems/${item.id}"
        return try {
            val uid = requireUserId()
            require(item.id.isNotBlank()) { "Work item ID is required." }
            val docRef = db.collection("users").document(uid).collection("workItems").document(item.id)
            docPath = docRef.path
            docRef.update(
                item.toShared().pausedAt(nowMillis).toFirestoreFields() +
                    ("updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Advances the Pomodoro session to the next Work or Break slot in the timeline,
     * or marks the item DONE when the final slot finishes.
     */
    suspend fun advancePomodoroPhase(
        item: WorkItem,
        autoContinue: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<PomodoroSlot?> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workItems/${item.id}"
        return try {
            val uid = requireUserId()
            require(item.id.isNotBlank()) { "Work item ID is required." }
            val shared = item.toShared()
            val sharedNextSlot = shared.computePomodoroSnapshot(nowMillis).nextSlot
            val keepRunning = autoContinue || item.statusEnum == WorkStatus.IN_PROGRESS
            val update = shared.advancedAt(nowMillis, sharedNextSlot, keepRunning)
            val docRef = db.collection("users").document(uid).collection("workItems").document(item.id)
            docPath = docRef.path

            docRef.update(
                update.toFirestoreFields() + ("updatedAt" to FieldValue.serverTimestamp())
            ).await()

            // Callers expect the app-typed slot describing the phase we just moved into.
            Result.success(item.computePomodoroSnapshot(nowMillis).nextSlot)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Rewinds the Pomodoro session back one slot (including breaks), returning `null` if already on
     * the first slot (`Work 1`).
     */
    suspend fun rewindPomodoroPhase(
        item: WorkItem,
        autoContinue: Boolean = item.statusEnum == WorkStatus.IN_PROGRESS,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<PomodoroSlot?> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workItems/${item.id}"
        return try {
            val uid = requireUserId()
            require(item.id.isNotBlank()) { "Work item ID is required." }
            val shared = item.toShared()
            val sharedPrevSlot = shared.computePomodoroSnapshot(nowMillis).previousSlot
                ?: return Result.success(null)
            val keepRunning = autoContinue || item.statusEnum == WorkStatus.IN_PROGRESS
            val update = shared.rewoundAt(nowMillis, sharedPrevSlot, keepRunning)
            val docRef = db.collection("users").document(uid).collection("workItems").document(item.id)
            docPath = docRef.path

            docRef.update(
                update.toFirestoreFields() + ("updatedAt" to FieldValue.serverTimestamp())
            ).await()

            Result.success(item.computePomodoroSnapshot(nowMillis).previousSlot)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun completeWorkSession(
        item: WorkItem,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<Boolean> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workItems/${item.id}"
        return try {
            val uid = requireUserId()
            require(item.id.isNotBlank()) { "Work item ID is required." }
            val docRef = db.collection("users").document(uid).collection("workItems").document(item.id)
            docPath = docRef.path
            val (update, rolledOver) = item.toShared().rolledOverOrCompletedAt(nowMillis)
            docRef.update(
                update.toFirestoreFields() +
                    ("updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(rolledOver)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reopenWorkItem(item: WorkItem): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workItems/${item.id}"
        return try {
            val uid = requireUserId()
            require(item.id.isNotBlank()) { "Work item ID is required." }
            val docRef = db.collection("users").document(uid).collection("workItems").document(item.id)
            docPath = docRef.path
            docRef.update(
                item.toShared().reopenedAt().toFirestoreFields() +
                    ("updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resetWorkSession(item: WorkItem): Result<Unit> = reopenWorkItem(item)

    suspend fun rescheduleWorkItemDate(
        item: WorkItem,
        scheduledStartMillis: Long,
        scheduleHasTime: Boolean = item.scheduleHasTime
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workItems/${item.id}"
        return try {
            val uid = requireUserId()
            require(item.id.isNotBlank()) { "Work item ID is required." }
            val docRef = db.collection("users").document(uid).collection("workItems").document(item.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "scheduledStartMillis" to scheduledStartMillis.coerceAtLeast(0L),
                    "scheduleHasTime" to scheduleHasTime,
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

    suspend fun restoreWorkItemSnapshot(previousItem: WorkItem): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workItems/${previousItem.id}"
        return try {
            val uid = requireUserId()
            require(previousItem.id.isNotBlank()) { "Work item ID is required." }
            val docRef = db.collection("users").document(uid).collection("workItems").document(previousItem.id)
            docPath = docRef.path
            val restoredStatus = when (previousItem.statusEnum) {
                WorkStatus.IN_PROGRESS, WorkStatus.PAUSED -> WorkStatus.PAUSED.name
                else -> WorkStatus.TODO.name
            }
            val payload = buildMap<String, Any> {
                put("status", restoredStatus)
                put("progressPercent", previousItem.progressPercent.coerceIn(0L, 99L))
                put("elapsedSeconds", previousItem.elapsedSeconds.coerceIn(0L, 8_640_000L))
                put("sessionStartedAtMillis", 0L)
                put("pomodoroPhase", previousItem.phaseEnum.name)
                put("currentPeriodIndex", previousItem.currentPeriodIndex.coerceIn(1L, 12L))
                put("phaseElapsedSeconds", previousItem.phaseElapsedSeconds.coerceIn(0L, 86_400L))
                if (previousItem.isRecurring) {
                    put("scheduledStartMillis", previousItem.scheduledStartMillis.coerceAtLeast(0L))
                    put(
                        "recurrenceCompletedCount",
                        SharedRecurrenceEngine.sanitizeCompletedCount(previousItem.recurrenceCompletedCount)
                    )
                    put("recurrenceSeriesFinished", previousItem.recurrenceSeriesFinished)
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProgressPercent(item: WorkItem, newPercent: Long): Result<Boolean> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workItems/${item.id}"
        return try {
            val uid = requireUserId()
            require(item.id.isNotBlank()) { "Work item ID is required." }
            val clamped = newPercent.coerceIn(0L, 100L)
            val docRef = db.collection("users").document(uid).collection("workItems").document(item.id)
            docPath = docRef.path
            val nowMillis = System.currentTimeMillis()
            val (update, rolledOver) = item.toShared().progressUpdatedAt(nowMillis, clamped)
            docRef.update(
                update.toFirestoreFields() +
                    ("updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(rolledOver)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkItem(workItemId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workItems/$workItemId"
        return try {
            val uid = requireUserId()
            require(workItemId.isNotBlank()) { "Work item ID is required." }
            val docRef = db.collection("users").document(uid).collection("workItems").document(workItemId)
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

    suspend fun fetchProjectsOnce(userId: String): List<Project> {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val snapshot = db.collection("users").document(userId).collection("projects")
            .get()
            .await()
        return snapshot.toObjects(Project::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }

    suspend fun fetchWorkItemsOnce(userId: String): List<WorkItem> {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val snapshot = db.collection("users").document(userId).collection("workItems")
            .get()
            .await()
        return snapshot.toObjects(WorkItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    }
}
