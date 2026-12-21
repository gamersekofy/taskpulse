package com.example.wearsync

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.example.MainActivity
import com.example.R
import com.example.data.Project
import com.example.data.ProjectColor
import com.example.data.ProjectIcon
import com.example.data.TaskPulseRepository
import com.example.data.WorkItem
import com.example.data.WorkPriority
import com.example.data.WorkStatus
import com.example.data.toShared
import com.example.liveupdates.WorkSessionForegroundService
import com.example.liveupdates.WorkSessionNotificationHelper
import com.example.settings.AppPreferencesStore
import com.example.shared.ScopedEditValidationResult
import com.example.shared.ScopedTaskScheduleAndFocusEdit
import com.example.shared.SharedAppFunctionsSupport
import com.example.shared.WearClockPing
import com.example.shared.WearClockPong
import com.example.shared.WearCommand
import com.example.shared.WearCommandType
import com.example.shared.WearLiveTimerState
import com.example.shared.WearSyncCodec
import com.example.shared.WearSyncContract
import com.example.shared.WearSyncSnapshot
import com.example.shared.WearTimerSyncMath
import com.example.widget.WidgetSnapshotStore
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await

object PhoneWearSyncManager {
    private const val TAG = "PhoneWearSync"
    const val WATCH_AUTH_NOTIFICATION_ID = 4110
    @Volatile
    private var lastLiveTimerUpdatedAtMillis: Long = 0L

    private fun isWearableApiAvailable(context: Context): Boolean {
        val status = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
        return status == ConnectionResult.SUCCESS
    }

    suspend fun publishLiveTimerFromWorkItem(
        context: Context,
        item: WorkItem?,
        projectName: String = "",
        eventUpdatedAtMillis: Long = System.currentTimeMillis()
    ) {
        val now = System.currentTimeMillis()
        val state = if (item != null && item.statusEnum == WorkStatus.IN_PROGRESS && item.sessionStartedAtMillis > 0L) {
            WearLiveTimerState(
                itemId = item.id,
                status = item.status,
                pomodoroPhase = item.phaseEnum.name,
                currentPeriodIndex = item.currentPeriodIndex,
                elapsedSeconds = item.elapsedSeconds,
                phaseElapsedSeconds = item.phaseElapsedSeconds,
                sessionStartedAtMillis = item.sessionStartedAtMillis,
                eventUpdatedAtMillis = eventUpdatedAtMillis,
                senderWallTimeMillis = now,
                title = item.title,
                projectName = projectName,
                enableDndDuringFocus = item.enableDndDuringFocus,
                pomodoroWorkMinutes = item.effectiveWorkMinutes,
                pomodoroBreakMinutes = item.effectiveBreakMinutes,
                pomodoroWorkPeriods = item.effectiveWorkPeriods,
                pomodoroBreakCount = item.effectiveBreakCount
            )
        } else {
            WearLiveTimerState(
                itemId = item?.id.orEmpty(),
                status = item?.status ?: WorkStatus.TODO.name,
                pomodoroPhase = item?.phaseEnum?.name ?: "WORK",
                currentPeriodIndex = item?.currentPeriodIndex ?: 1L,
                elapsedSeconds = item?.elapsedSeconds ?: 0L,
                phaseElapsedSeconds = item?.phaseElapsedSeconds ?: 0L,
                sessionStartedAtMillis = 0L,
                eventUpdatedAtMillis = eventUpdatedAtMillis,
                senderWallTimeMillis = now,
                title = item?.title.orEmpty(),
                projectName = projectName
            )
        }
        publishLiveTimerState(context, state)
    }

    suspend fun publishLiveTimerState(context: Context, state: WearLiveTimerState) {
        if (!isWearableApiAvailable(context)) return
        if (state.eventUpdatedAtMillis > lastLiveTimerUpdatedAtMillis) {
            lastLiveTimerUpdatedAtMillis = state.eventUpdatedAtMillis
        }
        val appContext = context.applicationContext
        val nodes = resolveTargetNodes(appContext, null)
        if (nodes.isEmpty()) return
        val bytes = WearSyncCodec.encodeLiveTimerState(state)
        sendBytesToWatch(appContext, nodes, WearSyncContract.PATH_LIVE_TIMER, bytes)
    }

    suspend fun handleClockPing(context: Context, sourceNodeId: String, ping: WearClockPing) {
        if (!isWearableApiAvailable(context)) return
        val rx = System.currentTimeMillis()
        val pong = WearClockPong(
            clientSendMillis = ping.clientSendMillis,
            serverReceiveMillis = rx,
            serverSendMillis = System.currentTimeMillis()
        )
        val bytes = WearSyncCodec.encodeClockPong(pong)
        sendBytesToWatch(context.applicationContext, listOf(sourceNodeId), WearSyncContract.PATH_CLOCK_PONG, bytes)
    }

    suspend fun handleIncomingLiveTimerState(context: Context, state: WearLiveTimerState) {
        if (!WearTimerSyncMath.isIncomingTimerEventNewer(state.eventUpdatedAtMillis, lastLiveTimerUpdatedAtMillis)) {
            return
        }
        lastLiveTimerUpdatedAtMillis = state.eventUpdatedAtMillis
        val appContext = context.applicationContext
        val rxNow = System.currentTimeMillis()
        if (state.status == WorkStatus.IN_PROGRESS.name && state.itemId.isNotBlank() && state.sessionStartedAtMillis > 0L) {
            val remoteOffset = if (state.senderWallTimeMillis > 0L) state.senderWallTimeMillis - rxNow else 0L
            val adjustedStart = state.adjustedSessionStartMillis(remoteOffset, rxNow)
            val syntheticItem = WorkItem(
                id = state.itemId,
                userId = Firebase.auth.currentUser?.uid.orEmpty(),
                title = state.title,
                status = WorkStatus.IN_PROGRESS.name,
                projectedDurationMinutes = (state.pomodoroWorkPeriods * state.pomodoroWorkMinutes).coerceAtLeast(1L),
                elapsedSeconds = state.elapsedSeconds,
                sessionStartedAtMillis = adjustedStart,
                pomodoroWorkMinutes = state.pomodoroWorkMinutes,
                pomodoroBreakMinutes = state.pomodoroBreakMinutes,
                pomodoroWorkPeriods = state.pomodoroWorkPeriods,
                pomodoroBreakCount = state.pomodoroBreakCount,
                pomodoroPhase = state.pomodoroPhase,
                currentPeriodIndex = state.currentPeriodIndex,
                phaseElapsedSeconds = state.phaseElapsedSeconds,
                enableDndDuringFocus = state.enableDndDuringFocus
            )
            WorkSessionForegroundService.syncActiveSession(appContext, syntheticItem, state.projectName)
            WidgetSnapshotStore.syncFromActiveService(appContext, syntheticItem, state.projectName)
        } else {
            WorkSessionForegroundService.stop(appContext)
            WidgetSnapshotStore.syncFromRepository(appContext)
        }
    }

    suspend fun publishSnapshot(
        context: Context,
        userId: String,
        userName: String,
        userEmail: String,
        projects: List<Project>,
        workItems: List<WorkItem>,
        userPhotoUrl: String? = null
    ) {
        if (!isWearableApiAvailable(context)) return
        try {
            val now = System.currentTimeMillis()
            val appContext = context.applicationContext
            val prefs = runCatching { AppPreferencesStore(appContext).preferences.first() }.getOrNull()
            val resolvedPhoto = userPhotoUrl
                ?: Firebase.auth.currentUser?.photoUrl?.toString().orEmpty()
            val snapshot = WearSyncSnapshot(
                userId = userId,
                userName = userName,
                userEmail = userEmail,
                userPhotoUrl = resolvedPhoto,
                keepOverdueOnOriginalDate = prefs?.keepOverdueOnOriginalDate ?: false,
                hideOverdueInFocusSwitcher = prefs?.hideOverdueInFocusSwitcher ?: false,
                hideOverdueInToday = prefs?.hideOverdueInToday ?: false,
                settingsUpdatedAtMillis = prefs?.overdueSettingsUpdatedAtMillis ?: 0L,
                publishedAtMillis = now,
                projects = projects.map { it.toShared() },
                workItems = workItems.map { it.toShared() }
            )
            val json = WearSyncCodec.encodeSnapshot(snapshot)
            val request = PutDataMapRequest.create(WearSyncContract.PATH_SNAPSHOT).apply {
                dataMap.putString(WearSyncContract.KEY_SNAPSHOT_JSON, json)
                dataMap.putLong(WearSyncContract.KEY_PUBLISHED_AT, now)
            }.asPutDataRequest().setUrgent()

            Wearable.getDataClient(appContext).putDataItem(request).await()
        } catch (e: Exception) {
            Log.d(TAG, "Wear snapshot publish skipped/failed: ${e.message}")
        }
    }

    suspend fun clearSignedOut(context: Context) {
        publishSnapshot(
            context = context,
            userId = "",
            userName = "",
            userEmail = "",
            projects = emptyList(),
            workItems = emptyList(),
            userPhotoUrl = ""
        )
    }

    suspend fun publishFromRepository(context: Context) {
        val user = Firebase.auth.currentUser
        if (user == null) {
            clearSignedOut(context)
            return
        }
        try {
            val dbId = context.applicationContext.getString(R.string.firestore_database_id)
            val repo = TaskPulseRepository(FirebaseFirestore.getInstance(dbId))
            val projects = repo.fetchProjectsOnce(user.uid)
            val workItems = repo.fetchWorkItemsOnce(user.uid)
            publishSnapshot(
                context = context,
                userId = user.uid,
                userName = user.displayName.orEmpty(),
                userEmail = user.email.orEmpty(),
                projects = projects,
                workItems = workItems,
                userPhotoUrl = user.photoUrl?.toString().orEmpty()
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to publish Wear snapshot from repository: ${e.message}")
        }
    }

    suspend fun handleIncomingCommand(context: Context, command: WearCommand) {
        val appContext = context.applicationContext
        if (command.type == WearCommandType.UPDATE_OVERDUE_SETTINGS) {
            AppPreferencesStore(appContext).applySyncedOverdueSettings(
                keepOverdueOnOriginalDate = command.keepOverdueOnOriginalDate,
                hideOverdueInFocusSwitcher = command.hideOverdueInFocusSwitcher,
                hideOverdueInToday = command.hideOverdueInToday,
                updatedAtMillis = command.settingsUpdatedAtMillis
            )
            WidgetSnapshotStore.syncFromRepository(appContext)
            publishFromRepository(appContext)
            return
        }

        val user = Firebase.auth.currentUser ?: return
        val dbId = appContext.getString(R.string.firestore_database_id)
        val repo = TaskPulseRepository(FirebaseFirestore.getInstance(dbId))

        if (command.type == WearCommandType.REQUEST_SYNC) {
            publishFromRepository(appContext)
            return
        }

        val items = runCatching { repo.fetchWorkItemsOnce(user.uid) }.getOrDefault(emptyList())
        val projects = runCatching { repo.fetchProjectsOnce(user.uid) }.getOrDefault(emptyList())
        val runningItem = items.firstOrNull { it.statusEnum == WorkStatus.IN_PROGRESS }
        val targetItem = items.firstOrNull { it.id == command.itemId }

        when (command.type) {
            WearCommandType.START_SESSION -> {
                if (targetItem != null) {
                    val now = System.currentTimeMillis()
                    repo.startWorkSession(targetItem, runningItem, now)
                    val started = targetItem.copy(
                        status = WorkStatus.IN_PROGRESS.name,
                        sessionStartedAtMillis = now
                    )
                    val projName = projects.firstOrNull { it.id == started.projectId }?.name.orEmpty()
                    WorkSessionForegroundService.syncActiveSession(appContext, started, projName)
                    WidgetSnapshotStore.syncFromActiveService(appContext, started, projName)
                    publishLiveTimerFromWorkItem(appContext, started, projName, now)
                }
            }
            WearCommandType.PAUSE_SESSION -> {
                if (targetItem != null) {
                    val now = System.currentTimeMillis()
                    repo.pauseWorkSession(targetItem, now)
                    WorkSessionForegroundService.stop(appContext)
                    WidgetSnapshotStore.syncFromRepository(appContext)
                    publishLiveTimerFromWorkItem(appContext, targetItem.copy(status = WorkStatus.PAUSED.name, sessionStartedAtMillis = 0L), "", now)
                }
            }
            WearCommandType.ADVANCE_PHASE -> {
                if (targetItem != null) {
                    val phaseMatches = command.expectedPhase.isBlank() ||
                        (targetItem.phaseEnum.name == command.expectedPhase &&
                            (command.expectedPeriodIndex <= 0L || targetItem.currentPeriodIndex == command.expectedPeriodIndex))
                    if (phaseMatches) {
                        val now = System.currentTimeMillis()
                        val res = repo.advancePomodoroPhase(
                            item = targetItem,
                            autoContinue = targetItem.statusEnum == WorkStatus.IN_PROGRESS,
                            nowMillis = now
                        )
                        val nextSlot = res.getOrNull()
                        if (nextSlot == null || targetItem.statusEnum != WorkStatus.IN_PROGRESS) {
                            WorkSessionForegroundService.stop(appContext)
                            WidgetSnapshotStore.syncFromRepository(appContext)
                            publishLiveTimerFromWorkItem(appContext, null, "", now)
                        } else {
                            val nextItem = targetItem.copy(
                                elapsedSeconds = targetItem.liveElapsedSeconds(now),
                                pomodoroPhase = if (nextSlot.isBreak) com.example.data.PomodoroPhase.BREAK.name else com.example.data.PomodoroPhase.WORK.name,
                                currentPeriodIndex = nextSlot.index.toLong(),
                                phaseElapsedSeconds = 0L,
                                sessionStartedAtMillis = now
                            )
                            val projName = projects.firstOrNull { it.id == nextItem.projectId }?.name.orEmpty()
                            WorkSessionForegroundService.syncActiveSession(appContext, nextItem, projName)
                            WidgetSnapshotStore.syncFromActiveService(appContext, nextItem, projName)
                            publishLiveTimerFromWorkItem(appContext, nextItem, projName, now)
                        }
                    }
                }
            }
            WearCommandType.REWIND_PHASE -> {
                if (targetItem != null) {
                    val phaseMatches = command.expectedPhase.isBlank() ||
                        (targetItem.phaseEnum.name == command.expectedPhase &&
                            (command.expectedPeriodIndex <= 0L || targetItem.currentPeriodIndex == command.expectedPeriodIndex))
                    if (phaseMatches) {
                        val now = System.currentTimeMillis()
                        val prevSlot = repo.rewindPomodoroPhase(
                            item = targetItem,
                            autoContinue = targetItem.statusEnum == WorkStatus.IN_PROGRESS,
                            nowMillis = now
                        ).getOrNull()
                        if (prevSlot != null && targetItem.statusEnum == WorkStatus.IN_PROGRESS) {
                            val prevItem = targetItem.copy(
                                elapsedSeconds = targetItem.liveElapsedSeconds(now),
                                pomodoroPhase = if (prevSlot.isBreak) com.example.data.PomodoroPhase.BREAK.name else com.example.data.PomodoroPhase.WORK.name,
                                currentPeriodIndex = prevSlot.index.toLong(),
                                phaseElapsedSeconds = 0L,
                                sessionStartedAtMillis = now
                            )
                            val projName = projects.firstOrNull { it.id == prevItem.projectId }?.name.orEmpty()
                            WorkSessionForegroundService.syncActiveSession(appContext, prevItem, projName)
                            WidgetSnapshotStore.syncFromActiveService(appContext, prevItem, projName)
                            publishLiveTimerFromWorkItem(appContext, prevItem, projName, now)
                        }
                    }
                }
            }
            WearCommandType.COMPLETE_SESSION -> {
                if (targetItem != null) {
                    val now = System.currentTimeMillis()
                    repo.completeWorkSession(targetItem, now)
                    WorkSessionForegroundService.stop(appContext)
                    WidgetSnapshotStore.syncFromRepository(appContext)
                    publishLiveTimerFromWorkItem(appContext, null, "", now)
                }
            }
            WearCommandType.RESET_SESSION -> {
                if (targetItem != null) {
                    val now = System.currentTimeMillis()
                    repo.resetWorkSession(targetItem)
                    if (targetItem.statusEnum == WorkStatus.IN_PROGRESS) {
                        WorkSessionForegroundService.stop(appContext)
                        publishLiveTimerFromWorkItem(appContext, null, "", now)
                    }
                    WidgetSnapshotStore.syncFromRepository(appContext)
                }
            }
            WearCommandType.REOPEN_ITEM -> {
                if (targetItem != null) {
                    repo.reopenWorkItem(targetItem)
                }
            }
            WearCommandType.POSTPONE_ITEM -> {
                if (targetItem != null) {
                    repo.postponeWorkItem(targetItem)
                }
            }
            WearCommandType.DUPLICATE_ITEM -> {
                if (targetItem != null) {
                    repo.duplicateWorkItem(targetItem)
                }
            }
            WearCommandType.DELETE_ITEM -> {
                if (command.itemId.isNotBlank()) {
                    repo.deleteWorkItem(command.itemId)
                }
            }
            WearCommandType.UPDATE_PROGRESS -> {
                if (targetItem != null) {
                    repo.updateProgressPercent(targetItem, command.progressPercent)
                }
            }
            WearCommandType.CREATE_PROJECT -> {
                repo.createProject(
                    name = command.name,
                    description = command.description,
                    color = ProjectColor.safeValueOf(command.colorKey),
                    icon = ProjectIcon.safeValueOf(command.iconKey),
                    deadlineMillis = command.deadlineMillis,
                    autoDeleteOnComplete = command.autoDeleteOnComplete,
                    protectedProject = command.protectedProject
                )
            }
            WearCommandType.UPDATE_PROJECT -> {
                if (command.projectId.isNotBlank()) {
                    repo.updateProject(
                        projectId = command.projectId,
                        name = command.name,
                        description = command.description,
                        color = ProjectColor.safeValueOf(command.colorKey),
                        icon = ProjectIcon.safeValueOf(command.iconKey),
                        deadlineMillis = command.deadlineMillis,
                        autoDeleteOnComplete = command.autoDeleteOnComplete,
                        protectedProject = command.protectedProject
                    )
                }
            }
            WearCommandType.DELETE_PROJECT -> {
                if (command.projectId.isNotBlank()) {
                    val childIds = items.filter { it.projectId == command.projectId }.map { it.id }
                    repo.deleteProjectAndWorkItems(command.projectId, childIds)
                }
            }
            WearCommandType.CREATE_WORK_ITEM -> {
                repo.createWorkItem(
                    projectId = command.projectId,
                    title = command.title,
                    notes = command.notes,
                    priority = WorkPriority.safeValueOf(command.priority),
                    scheduledStartMillis = command.scheduledStartMillis,
                    scheduleHasTime = command.scheduleHasTime,
                    pomodoroWorkMinutes = command.pomodoroWorkMinutes,
                    pomodoroBreakMinutes = command.pomodoroBreakMinutes,
                    pomodoroWorkPeriods = command.pomodoroWorkPeriods,
                    pomodoroBreakCount = command.pomodoroBreakCount,
                    deadlineMillis = command.deadlineMillis,
                    deadlineHasTime = command.deadlineHasTime,
                    recurrenceType = command.recurrenceType,
                    recurrenceDaysMask = command.recurrenceDaysMask,
                    recurrenceIntervalDays = command.recurrenceIntervalDays,
                    recurrenceMaxCount = command.recurrenceMaxCount,
                    recurrenceEndAfterDays = command.recurrenceEndAfterDays,
                    recurrenceEndAnchorMillis = command.recurrenceEndAnchorMillis,
                    cardFinishOverride = command.cardFinishOverride
                )
            }
            WearCommandType.UPDATE_WORK_ITEM -> {
                if (targetItem != null) {
                    repo.updateWorkItemDetails(
                        existingItem = targetItem,
                        projectId = command.projectId,
                        title = command.title,
                        notes = command.notes,
                        priority = WorkPriority.safeValueOf(command.priority),
                        scheduledStartMillis = command.scheduledStartMillis,
                        scheduleHasTime = command.scheduleHasTime,
                        pomodoroWorkMinutes = command.pomodoroWorkMinutes,
                        pomodoroBreakMinutes = command.pomodoroBreakMinutes,
                        pomodoroWorkPeriods = command.pomodoroWorkPeriods,
                        pomodoroBreakCount = command.pomodoroBreakCount,
                        deadlineMillis = command.deadlineMillis,
                        deadlineHasTime = command.deadlineHasTime,
                        recurrenceType = command.recurrenceType,
                        recurrenceDaysMask = command.recurrenceDaysMask,
                        recurrenceIntervalDays = command.recurrenceIntervalDays,
                        recurrenceMaxCount = command.recurrenceMaxCount,
                        recurrenceEndAfterDays = command.recurrenceEndAfterDays,
                        recurrenceEndAnchorMillis = command.recurrenceEndAnchorMillis,
                        cardFinishOverride = command.cardFinishOverride
                    )
                }
            }
            WearCommandType.UPDATE_TASK_SCHEDULE_AND_FOCUS -> {
                if (targetItem != null) {
                    val validation = SharedAppFunctionsSupport.validateScopedEdit(
                        existing = targetItem.toShared(),
                        edit = ScopedTaskScheduleAndFocusEdit(
                            scheduledStartMillis = command.scheduledStartMillis,
                            scheduleHasTime = command.scheduleHasTime,
                            deadlineMillis = command.deadlineMillis,
                            deadlineHasTime = command.deadlineHasTime,
                            pomodoroWorkMinutes = command.pomodoroWorkMinutes,
                            pomodoroBreakMinutes = command.pomodoroBreakMinutes,
                            pomodoroWorkPeriods = command.pomodoroWorkPeriods,
                            pomodoroBreakCount = command.pomodoroBreakCount
                        )
                    )
                    if (validation is ScopedEditValidationResult.Valid) {
                        repo.updateTaskScheduleAndFocus(targetItem, validation)
                    }
                }
            }
            WearCommandType.SET_PROJECT_ARCHIVED -> {
                if (command.projectId.isNotBlank()) {
                    repo.setProjectArchived(command.projectId, command.archived)
                }
            }
            WearCommandType.UPDATE_OVERDUE_SETTINGS,
            WearCommandType.REQUEST_SYNC -> Unit
        }

        publishFromRepository(appContext)
    }

    suspend fun handleWatchAuthRequest(context: Context, sourceNodeId: String) {
        val appContext = context.applicationContext
        val clientIdRes = appContext.resources.getIdentifier(
            "default_web_client_id",
            "string",
            appContext.packageName
        )
        val clientId = if (clientIdRes != 0) {
            runCatching { appContext.getString(clientIdRes) }.getOrDefault("")
        } else {
            ""
        }
        if (clientId.isBlank()) {
            sendAuthErrorToWatch(appContext, sourceNodeId, "Phone Google Sign-In config missing")
            return
        }

        // 1. Try silent Credential Manager token retrieval first (hands-free when previously authorized).
        val silentToken = runCatching {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val cred = CredentialManager.create(appContext).getCredential(appContext, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                googleCred.idToken to googleCred.id
            } else {
                null
            }
        }.getOrNull()

        if (silentToken != null && silentToken.first.isNotBlank()) {
            val email = Firebase.auth.currentUser?.email.orEmpty().ifBlank { silentToken.second }
            sendAuthTokenToWatch(appContext, sourceNodeId, silentToken.first, email)
            return
        }

        // 2. Interactive confirmation needed: bring up phone MainActivity / show local approval notification.
        val promptIntent = Intent(appContext, MainActivity::class.java).apply {
            action = MainActivity.ACTION_WEAR_AUTH_PROMPT
            putExtra(MainActivity.EXTRA_WATCH_NODE_ID, sourceNodeId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        runCatching { appContext.startActivity(promptIntent) }

        if (WorkSessionNotificationHelper.hasNotificationPermission(appContext)) {
            WorkSessionNotificationHelper.ensureChannel(appContext)
            val pendingIntent = PendingIntent.getActivity(
                appContext,
                WATCH_AUTH_NOTIFICATION_ID,
                promptIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notif = NotificationCompat.Builder(appContext, WorkSessionNotificationHelper.ALERT_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_pulse)
                .setContentTitle("Approve Watch Sign-In")
                .setContentText("Tap to sign in to TaskPulse on your watch.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setLocalOnly(true)
                .setContentIntent(pendingIntent)
                .build()
            appContext.getSystemService(NotificationManager::class.java)
                ?.notify(WATCH_AUTH_NOTIFICATION_ID, notif)
        }
    }

    suspend fun sendAuthTokenToWatch(
        context: Context,
        targetNodeId: String?,
        idToken: String,
        email: String
    ): Boolean {
        if (!isWearableApiAvailable(context) || idToken.isBlank()) return false
        val appContext = context.applicationContext
        val nodes = resolveTargetNodes(appContext, targetNodeId)
        if (nodes.isEmpty()) return false
        val bytes = WearSyncCodec.encodeAuthTokenPayload(idToken, email).toByteArray(Charsets.UTF_8)
        return sendBytesToWatch(appContext, nodes, WearSyncContract.PATH_AUTH_TOKEN, bytes)
    }

    suspend fun sendAuthErrorToWatch(
        context: Context,
        targetNodeId: String?,
        errorMessage: String
    ) {
        if (!isWearableApiAvailable(context)) return
        val appContext = context.applicationContext
        val nodes = resolveTargetNodes(appContext, targetNodeId)
        if (nodes.isEmpty()) return
        val bytes = errorMessage.toByteArray(Charsets.UTF_8)
        sendBytesToWatch(appContext, nodes, WearSyncContract.PATH_AUTH_ERROR, bytes)
    }

    private suspend fun resolveTargetNodes(context: Context, preferredNodeId: String?): List<String> {
        if (!preferredNodeId.isNullOrBlank()) return listOf(preferredNodeId)
        return runCatching {
            val info = Wearable.getCapabilityClient(context)
                .getCapability(WearSyncContract.CAPABILITY_WEAR_APP, CapabilityClient.FILTER_REACHABLE)
                .await()
            val capNodes = info.nodes.map { it.id }
            capNodes.ifEmpty {
                Wearable.getNodeClient(context).connectedNodes.await().map { it.id }
            }
        }.getOrDefault(emptyList())
    }

    private suspend fun sendBytesToWatch(
        context: Context,
        nodeIds: List<String>,
        path: String,
        bytes: ByteArray
    ): Boolean {
        val client = Wearable.getMessageClient(context)
        var anyOk = false
        for (nodeId in nodeIds) {
            runCatching { client.sendMessage(nodeId, path, bytes).await() }
                .onSuccess { anyOk = true }
                .onFailure { Log.w(TAG, "Failed sending $path to $nodeId: ${it.message}") }
        }
        return anyOk
    }
}
