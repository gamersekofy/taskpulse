package com.example.liveupdates

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.data.PomodoroPhase
import com.example.data.TaskPulseRepository
import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.settings.AppPreferencesStore
import com.example.system.FocusTimerTileService
import com.example.wearsync.PhoneWearSyncManager
import com.example.widget.WidgetSnapshotStore
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class WorkSessionForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null
    private lateinit var repository: TaskPulseRepository
    @Volatile private var alertsEnabled: Boolean = true

    private var activeItem: WorkItem? = null
    private var activeProjectName: String = ""
    private var lastEndingSoonAlertKey: String? = null
    private var phaseTransitionInFlight: Boolean = false

    override fun onCreate() {
        super.onCreate()
        repository = TaskPulseRepository(applicationContext)
        serviceScope.launch {
            AppPreferencesStore(applicationContext).preferences.collect { prefs ->
                alertsEnabled = prefs.liveUpdateAlertsEnabled
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            WorkSessionNotificationHelper.ACTION_PAUSE_SESSION -> {
                val targetId = intent.getStringExtra(EXTRA_ITEM_ID) ?: activeItem?.id.orEmpty()
                handlePauseFromNotification(targetId)
                return START_NOT_STICKY
            }

            WorkSessionNotificationHelper.ACTION_NEXT_PHASE -> {
                val targetId = intent.getStringExtra(EXTRA_ITEM_ID) ?: activeItem?.id.orEmpty()
                handleNextPhaseFromNotification(targetId)
                return START_NOT_STICKY
            }

            WorkSessionNotificationHelper.ACTION_COMPLETE_SESSION -> {
                val targetId = intent.getStringExtra(EXTRA_ITEM_ID) ?: activeItem?.id.orEmpty()
                handleCompleteFromNotification(targetId)
                return START_NOT_STICKY
            }

            ACTION_TOGGLE_FOCUS_FROM_TILE -> {
                handleToggleFromTile()
                return START_NOT_STICKY
            }

            ACTION_STOP_SERVICE -> {
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }

            ACTION_SYNC_SESSION -> {
                val itemId = intent.getStringExtra(EXTRA_ITEM_ID).orEmpty()
                val sessionStartedAt = intent.getLongExtra(EXTRA_SESSION_STARTED_AT, 0L)
                if (itemId.isBlank() || sessionStartedAt <= 0L) {
                    stopForegroundAndSelf()
                    return START_NOT_STICKY
                }

                activeProjectName = intent.getStringExtra(EXTRA_PROJECT_NAME).orEmpty()
                val syncedItem = WorkItem(
                    id = itemId,
                    userId = Firebase.auth.currentUser?.uid.orEmpty(),
                    title = intent.getStringExtra(EXTRA_TITLE).orEmpty(),
                    status = WorkStatus.IN_PROGRESS.name,
                    projectedDurationMinutes = intent.getLongExtra(EXTRA_PROJECTED_MINUTES, 25L),
                    deadlineMillis = intent.getLongExtra(EXTRA_DEADLINE_MILLIS, 0L),
                    progressPercent = intent.getLongExtra(EXTRA_PROGRESS_PERCENT, 0L),
                    elapsedSeconds = intent.getLongExtra(EXTRA_ELAPSED_SECONDS, 0L),
                    sessionStartedAtMillis = sessionStartedAt,
                    pomodoroWorkMinutes = intent.getLongExtra(EXTRA_WORK_MINUTES, 25L),
                    pomodoroBreakMinutes = intent.getLongExtra(EXTRA_BREAK_MINUTES, 5L),
                    pomodoroWorkPeriods = intent.getLongExtra(EXTRA_WORK_PERIODS, 1L),
                    pomodoroBreakCount = intent.getLongExtra(EXTRA_BREAK_COUNT, 0L),
                    pomodoroPhase = intent.getStringExtra(EXTRA_POMODORO_PHASE) ?: PomodoroPhase.WORK.name,
                    currentPeriodIndex = intent.getLongExtra(EXTRA_PERIOD_INDEX, 1L),
                    phaseElapsedSeconds = intent.getLongExtra(EXTRA_PHASE_ELAPSED_SECONDS, 0L),
                    enableDndDuringFocus = intent.getBooleanExtra(EXTRA_ENABLE_DND, false)
                )

                activeItem = syncedItem
                phaseTransitionInFlight = false
                startForegroundWithLiveUpdate(syncedItem)
                FocusDndController.syncForSession(
                    context = applicationContext,
                    isRunning = true,
                    isWorkPhase = syncedItem.phaseEnum == PomodoroPhase.WORK,
                    enableDndForTask = syncedItem.enableDndDuringFocus
                )
                serviceScope.launch(Dispatchers.IO) {
                    WidgetSnapshotStore.syncFromActiveService(
                        context = applicationContext,
                        activeItem = syncedItem,
                        projectName = activeProjectName
                    )
                    FocusTimerTileService.requestUpdate(applicationContext)
                    PhoneWearSyncManager.publishLiveTimerFromWorkItem(
                        context = applicationContext,
                        item = syncedItem,
                        projectName = activeProjectName,
                        eventUpdatedAtMillis = System.currentTimeMillis()
                    )
                }
                startTicker()
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundWithLiveUpdate(item: WorkItem) {
        val now = System.currentTimeMillis()
        val notification = WorkSessionNotificationHelper.buildSessionNotification(
            context = this,
            item = item,
            projectName = activeProjectName,
            nowMillis = now
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    WorkSessionNotificationHelper.NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(WorkSessionNotificationHelper.NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to start foreground service for Live Update: ${e.message}")
            stopSelf()
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            val manager = getSystemService(NotificationManager::class.java)
            while (isActive) {
                delay(1000L)
                val item = activeItem ?: break
                if (item.id.isBlank() || item.sessionStartedAtMillis <= 0L) break

                val now = System.currentTimeMillis()
                val snap = item.computePomodoroSnapshot(now)

                // Send "about to end" high-priority alert once per phase
                val warningWindowSec = if (snap.phaseDurationSeconds >= 180L) 60L else 15L
                val phaseKey = "${item.id}:${snap.currentPhase.name}:${snap.currentPeriodIndex}"
                if (alertsEnabled && snap.phaseRemainingSeconds in 1L..warningWindowSec && lastEndingSoonAlertKey != phaseKey) {
                    lastEndingSoonAlertKey = phaseKey
                    WorkSessionNotificationHelper.sendEndingSoonAlert(
                        context = this@WorkSessionForegroundService,
                        itemId = item.id,
                        title = item.title,
                        isBreak = snap.currentPhase == PomodoroPhase.BREAK,
                        remainingSeconds = snap.phaseRemainingSeconds
                    )
                }

                // Auto-advance Pomodoro period when countdown reaches zero
                if (snap.phaseRemainingSeconds == 0L && !phaseTransitionInFlight) {
                    phaseTransitionInFlight = true
                    val nextSlot = snap.nextSlot
                    val expectedItem = item
                    serviceScope.launch(Dispatchers.IO) {
                        val res = repository.advancePomodoroPhase(
                            item = expectedItem,
                            autoContinue = true,
                            nowMillis = now
                        )
                        if (res.isSuccess) {
                            if (alertsEnabled) {
                                WorkSessionNotificationHelper.sendPhaseTransitionAlert(
                                    context = this@WorkSessionForegroundService,
                                    itemId = expectedItem.id,
                                    title = expectedItem.title,
                                    nextSlot = nextSlot
                                )
                            }
                            if (nextSlot == null) {
                                WidgetSnapshotStore.syncFromRepository(applicationContext)
                                PhoneWearSyncManager.publishLiveTimerFromWorkItem(applicationContext, null, "", now)
                                PhoneWearSyncManager.publishFromRepository(applicationContext)
                                stopForegroundAndSelf()
                            } else {
                                // Update local item optimistically so ticker continues cleanly
                                val nextItem = expectedItem.copy(
                                    elapsedSeconds = expectedItem.liveElapsedSeconds(now),
                                    pomodoroPhase = if (nextSlot.isBreak) PomodoroPhase.BREAK.name else PomodoroPhase.WORK.name,
                                    currentPeriodIndex = nextSlot.index.toLong(),
                                    phaseElapsedSeconds = 0L,
                                    sessionStartedAtMillis = now
                                )
                                activeItem = nextItem
                                FocusDndController.syncForSession(
                                    context = applicationContext,
                                    isRunning = true,
                                    isWorkPhase = nextItem.phaseEnum == PomodoroPhase.WORK,
                                    enableDndForTask = nextItem.enableDndDuringFocus
                                )
                                WidgetSnapshotStore.syncFromActiveService(
                                    context = applicationContext,
                                    activeItem = nextItem,
                                    projectName = activeProjectName
                                )
                                FocusTimerTileService.requestUpdate(applicationContext)
                                PhoneWearSyncManager.publishLiveTimerFromWorkItem(applicationContext, nextItem, activeProjectName, now)
                                PhoneWearSyncManager.publishFromRepository(applicationContext)
                                phaseTransitionInFlight = false
                            }
                        } else {
                            phaseTransitionInFlight = false
                        }
                    }
                    continue
                }

                val notification = WorkSessionNotificationHelper.buildSessionNotification(
                    context = this@WorkSessionForegroundService,
                    item = item,
                    projectName = activeProjectName,
                    nowMillis = now
                )
                manager?.notify(WorkSessionNotificationHelper.NOTIFICATION_ID, notification)
            }
        }
    }

    private fun handlePauseFromNotification(targetId: String) {
        tickerJob?.cancel()
        val now = System.currentTimeMillis()
        val item = activeItem?.takeIf { it.id == targetId } ?: run {
            stopForegroundAndSelf()
            return
        }
        serviceScope.launch(Dispatchers.IO) {
            repository.pauseWorkSession(item, now)
            WidgetSnapshotStore.syncFromRepository(applicationContext)
            PhoneWearSyncManager.publishLiveTimerFromWorkItem(
                applicationContext,
                item.copy(status = WorkStatus.PAUSED.name, sessionStartedAtMillis = 0L),
                activeProjectName,
                now
            )
            PhoneWearSyncManager.publishFromRepository(applicationContext)
            stopForegroundAndSelf()
        }
    }

    private fun handleNextPhaseFromNotification(targetId: String) {
        val now = System.currentTimeMillis()
        val item = activeItem?.takeIf { it.id == targetId } ?: return
        phaseTransitionInFlight = true
        serviceScope.launch(Dispatchers.IO) {
            val res = repository.advancePomodoroPhase(item, autoContinue = true, nowMillis = now)
            res.onSuccess { nextSlot ->
                if (nextSlot == null) {
                    WidgetSnapshotStore.syncFromRepository(applicationContext)
                    PhoneWearSyncManager.publishLiveTimerFromWorkItem(applicationContext, null, "", now)
                    PhoneWearSyncManager.publishFromRepository(applicationContext)
                    stopForegroundAndSelf()
                } else {
                    val nextItem = item.copy(
                        elapsedSeconds = item.liveElapsedSeconds(now),
                        pomodoroPhase = if (nextSlot.isBreak) PomodoroPhase.BREAK.name else PomodoroPhase.WORK.name,
                        currentPeriodIndex = nextSlot.index.toLong(),
                        phaseElapsedSeconds = 0L,
                        sessionStartedAtMillis = now
                    )
                    activeItem = nextItem
                    FocusDndController.syncForSession(
                        context = applicationContext,
                        isRunning = true,
                        isWorkPhase = nextItem.phaseEnum == PomodoroPhase.WORK,
                        enableDndForTask = nextItem.enableDndDuringFocus
                    )
                    WidgetSnapshotStore.syncFromActiveService(
                        context = applicationContext,
                        activeItem = nextItem,
                        projectName = activeProjectName
                    )
                    FocusTimerTileService.requestUpdate(applicationContext)
                    PhoneWearSyncManager.publishLiveTimerFromWorkItem(applicationContext, nextItem, activeProjectName, now)
                    PhoneWearSyncManager.publishFromRepository(applicationContext)
                    phaseTransitionInFlight = false
                }
            }.onFailure {
                phaseTransitionInFlight = false
            }
        }
    }

    private fun handleCompleteFromNotification(targetId: String) {
        tickerJob?.cancel()
        val now = System.currentTimeMillis()
        val item = activeItem?.takeIf { it.id == targetId } ?: run {
            stopForegroundAndSelf()
            return
        }
        serviceScope.launch(Dispatchers.IO) {
            repository.completeWorkSession(item, now)
            WidgetSnapshotStore.syncFromRepository(applicationContext)
            PhoneWearSyncManager.publishLiveTimerFromWorkItem(applicationContext, null, "", now)
            PhoneWearSyncManager.publishFromRepository(applicationContext)
            stopForegroundAndSelf()
        }
    }

    private fun startForegroundWithTransientNotice() {
        WorkSessionNotificationHelper.ensureChannel(this)
        val notification = NotificationCompat.Builder(this, WorkSessionNotificationHelper.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_pulse)
            .setContentTitle(getString(R.string.qs_tile_focus_label))
            .setContentText(getString(R.string.qs_tile_focus_updating))
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .build()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    WorkSessionNotificationHelper.NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(WorkSessionNotificationHelper.NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to enter transient foreground state for tile toggle: ${e.message}")
        }
    }

    private fun handleToggleFromTile() {
        val current = activeItem
        if (current != null && current.sessionStartedAtMillis > 0L) {
            startForegroundWithLiveUpdate(current)
            handlePauseFromNotification(current.id)
            return
        }
        startForegroundWithTransientNotice()
        serviceScope.launch(Dispatchers.IO) {
            val user = Firebase.auth.currentUser
            if (user == null) {
                WidgetSnapshotStore.clearSignedOut(applicationContext)
                serviceScope.launch { stopForegroundAndSelf() }
                return@launch
            }
            val now = System.currentTimeMillis()
            val snapshot = runCatching { WidgetSnapshotStore.readState(applicationContext) }.getOrNull()
            val projects = runCatching { repository.fetchProjectsOnce(user.uid) }.getOrDefault(emptyList())
            val items = runCatching { repository.fetchWorkItemsOnce(user.uid) }.getOrDefault(emptyList())
            val running = items.firstOrNull {
                it.statusEnum == WorkStatus.IN_PROGRESS && it.sessionStartedAtMillis > 0L
            }
            if (running != null) {
                repository.pauseWorkSession(running, now)
                WidgetSnapshotStore.syncFromRepository(applicationContext)
                PhoneWearSyncManager.publishLiveTimerFromWorkItem(
                    applicationContext,
                    running.copy(status = WorkStatus.PAUSED.name, sessionStartedAtMillis = 0L),
                    "",
                    now
                )
                PhoneWearSyncManager.publishFromRepository(applicationContext)
                serviceScope.launch { stopForegroundAndSelf() }
                return@launch
            }
            val openItems = items.filter { it.statusEnum != WorkStatus.DONE }
            val heroId = snapshot?.heroItem?.id
            val candidate = openItems.firstOrNull { it.id == heroId }
                ?: openItems.firstOrNull { it.statusEnum == WorkStatus.PAUSED }
                ?: openItems.firstOrNull()
            if (candidate == null) {
                WidgetSnapshotStore.syncFromRepository(applicationContext)
                serviceScope.launch { stopForegroundAndSelf() }
                return@launch
            }
            val res = repository.startWorkSession(candidate, null, now)
            if (res.isSuccess) {
                val started = candidate.copy(
                    status = WorkStatus.IN_PROGRESS.name,
                    sessionStartedAtMillis = now
                )
                val projectName = projects.firstOrNull { it.id == started.projectId }?.name.orEmpty()
                FocusDndController.syncForSession(
                    context = applicationContext,
                    isRunning = true,
                    isWorkPhase = started.phaseEnum == PomodoroPhase.WORK,
                    enableDndForTask = started.enableDndDuringFocus
                )
                WidgetSnapshotStore.syncFromActiveService(
                    context = applicationContext,
                    activeItem = started,
                    projectName = projectName
                )
                PhoneWearSyncManager.publishLiveTimerFromWorkItem(applicationContext, started, projectName, now)
                PhoneWearSyncManager.publishFromRepository(applicationContext)
                serviceScope.launch {
                    activeProjectName = projectName
                    activeItem = started
                    phaseTransitionInFlight = false
                    startForegroundWithLiveUpdate(started)
                    startTicker()
                }
            } else {
                serviceScope.launch { stopForegroundAndSelf() }
            }
        }
    }

    private fun stopForegroundAndSelf() {
        tickerJob?.cancel()
        activeItem = null
        FocusDndController.clear(applicationContext)
        FocusTimerTileService.requestUpdate(applicationContext)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        FocusDndController.clear(applicationContext)
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "WorkSessionFGS"
        const val ACTION_SYNC_SESSION = "com.example.liveupdates.ACTION_SYNC"
        const val ACTION_STOP_SERVICE = "com.example.liveupdates.ACTION_STOP"
        const val ACTION_TOGGLE_FOCUS_FROM_TILE = "com.example.liveupdates.ACTION_TOGGLE_FROM_TILE"

        const val EXTRA_ITEM_ID = "extra_item_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_PROJECT_NAME = "extra_project_name"
        const val EXTRA_ELAPSED_SECONDS = "extra_elapsed_seconds"
        const val EXTRA_SESSION_STARTED_AT = "extra_session_started_at"
        const val EXTRA_PROJECTED_MINUTES = "extra_projected_minutes"
        const val EXTRA_DEADLINE_MILLIS = "extra_deadline_millis"
        const val EXTRA_PROGRESS_PERCENT = "extra_progress_percent"
        const val EXTRA_WORK_MINUTES = "extra_work_minutes"
        const val EXTRA_BREAK_MINUTES = "extra_break_minutes"
        const val EXTRA_WORK_PERIODS = "extra_work_periods"
        const val EXTRA_BREAK_COUNT = "extra_break_count"
        const val EXTRA_POMODORO_PHASE = "extra_pomodoro_phase"
        const val EXTRA_PERIOD_INDEX = "extra_period_index"
        const val EXTRA_PHASE_ELAPSED_SECONDS = "extra_phase_elapsed_seconds"
        const val EXTRA_ENABLE_DND = "extra_enable_dnd"

        fun syncActiveSession(
            context: Context,
            item: WorkItem,
            projectName: String
        ) {
            FocusDndController.syncForSession(
                context = context,
                isRunning = item.sessionStartedAtMillis > 0L,
                isWorkPhase = item.phaseEnum == PomodoroPhase.WORK,
                enableDndForTask = item.enableDndDuringFocus
            )
            if (!WorkSessionNotificationHelper.hasNotificationPermission(context)) {
                return
            }
            val intent = Intent(context, WorkSessionForegroundService::class.java).apply {
                action = ACTION_SYNC_SESSION
                putExtra(EXTRA_ITEM_ID, item.id)
                putExtra(EXTRA_TITLE, item.title)
                putExtra(EXTRA_PROJECT_NAME, projectName)
                putExtra(EXTRA_ELAPSED_SECONDS, item.elapsedSeconds)
                putExtra(EXTRA_SESSION_STARTED_AT, item.sessionStartedAtMillis)
                putExtra(EXTRA_PROJECTED_MINUTES, item.projectedDurationMinutes)
                putExtra(EXTRA_DEADLINE_MILLIS, item.deadlineMillis)
                putExtra(EXTRA_PROGRESS_PERCENT, item.progressPercent)
                putExtra(EXTRA_WORK_MINUTES, item.effectiveWorkMinutes)
                putExtra(EXTRA_BREAK_MINUTES, item.effectiveBreakMinutes)
                putExtra(EXTRA_WORK_PERIODS, item.effectiveWorkPeriods)
                putExtra(EXTRA_BREAK_COUNT, item.effectiveBreakCount)
                putExtra(EXTRA_POMODORO_PHASE, item.phaseEnum.name)
                putExtra(EXTRA_PERIOD_INDEX, item.currentPeriodIndex)
                putExtra(EXTRA_PHASE_ELAPSED_SECONDS, item.phaseElapsedSeconds)
                putExtra(EXTRA_ENABLE_DND, item.enableDndDuringFocus)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun toggleFromTile(context: Context): Boolean = runCatching {
            val intent = Intent(context, WorkSessionForegroundService::class.java).apply {
                action = ACTION_TOGGLE_FOCUS_FROM_TILE
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            true
        }.onFailure {
            Log.w(TAG, "Unable to toggle session from QS tile: ${it.message}")
        }.getOrDefault(false)

        fun stop(context: Context) {
            FocusDndController.clear(context)
            FocusTimerTileService.requestUpdate(context)
            context.stopService(Intent(context, WorkSessionForegroundService::class.java))
        }
    }
}
