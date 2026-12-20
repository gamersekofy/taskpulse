package com.example.widget

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.glance.appwidget.updateAll
import com.example.data.PomodoroPhase
import com.example.data.Project
import com.example.data.ProjectColor
import com.example.data.TaskPulseRepository
import com.example.data.WorkItem
import com.example.data.WorkPriority
import com.example.data.WorkStatus
import com.example.data.toShared
import com.example.settings.AppPreferencesStore
import com.example.shared.PublicAliasGenerator
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkspaceFilter
import com.example.shared.TodayProgressCalculator
import com.example.system.FocusTimerTileService
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.widgetSnapshotDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "taskpulse_widget_snapshot"
)

data class WidgetFocusItemSnapshot(
    val id: String,
    val title: String,
    val projectName: String,
    val projectColorKey: String,
    val status: String,
    val phase: String,
    val currentPeriodIndex: Long,
    val totalWorkPeriods: Long,
    val totalBreakCount: Long,
    val phaseDurationSeconds: Long,
    val phaseElapsedSeconds: Long,
    val elapsedSeconds: Long,
    val sessionStartedAtMillis: Long,
    val scheduledStartMillis: Long = 0L,
    val scheduleHasTime: Boolean = true,
    val deadlineMillis: Long,
    val overallFraction: Float,
    val totalMinutes: Long,
    val hasNextSlot: Boolean,
    val scheduleDayKey: String = "",
    val scheduleDayLabel: String = "",
    val scheduleDayIsOverdue: Boolean = false,
    val priorityKey: String = WorkPriority.MEDIUM.name
) {
    val isRunning: Boolean
        get() = status == WorkStatus.IN_PROGRESS.name && sessionStartedAtMillis > 0L

    val isPaused: Boolean
        get() = status == WorkStatus.PAUSED.name

    val isDone: Boolean
        get() = status == WorkStatus.DONE.name

    val isBreak: Boolean
        get() = phase == PomodoroPhase.BREAK.name

    val projectColor: ProjectColor
        get() = ProjectColor.safeValueOf(projectColorKey)

    val priority: WorkPriority
        get() = WorkPriority.safeValueOf(priorityKey)

    fun livePhaseRemainingSeconds(nowMillis: Long): Long {
        val delta = if (isRunning) ((nowMillis - sessionStartedAtMillis) / 1000L).coerceAtLeast(0L) else 0L
        val elapsed = (phaseElapsedSeconds.coerceAtLeast(0L) + delta).coerceAtMost(86400L)
        return (phaseDurationSeconds - elapsed).coerceAtLeast(0L)
    }

    fun liveOvertimeSeconds(nowMillis: Long): Long {
        val delta = if (isRunning) ((nowMillis - sessionStartedAtMillis) / 1000L).coerceAtLeast(0L) else 0L
        val elapsed = (phaseElapsedSeconds.coerceAtLeast(0L) + delta).coerceAtMost(86400L)
        return (elapsed - phaseDurationSeconds).coerceAtLeast(0L)
    }

    fun livePhaseFraction(nowMillis: Long): Float {
        if (phaseDurationSeconds <= 0L) return 0f
        val delta = if (isRunning) ((nowMillis - sessionStartedAtMillis) / 1000L).coerceAtLeast(0L) else 0L
        val elapsed = (phaseElapsedSeconds.coerceAtLeast(0L) + delta).coerceAtMost(86400L)
        return (elapsed.toFloat() / phaseDurationSeconds.toFloat()).coerceIn(0f, 1f)
    }
}

data class TaskPulseWidgetState(
    val isSignedIn: Boolean = false,
    val userName: String = "",
    val heroItem: WidgetFocusItemSnapshot? = null,
    val upNextItems: List<WidgetFocusItemSnapshot> = emptyList(),
    val activeCount: Int = 0,
    val doneCount: Int = 0,
    val todayDoneCount: Int = 0,
    val todayTotalCount: Int = 0,
    val todayPlannedMinutes: Long = 0L,
    val todayAgendaItems: List<WidgetFocusItemSnapshot> = emptyList(),
    val inboxItems: List<WidgetFocusItemSnapshot> = emptyList(),
    val scheduleItems: List<WidgetFocusItemSnapshot> = emptyList(),
    val urgentDeadlineItems: List<WidgetFocusItemSnapshot> = emptyList(),
    val hideOverdueInToday: Boolean = false,
    val keepOverdueOnOriginalDate: Boolean = false,
    val updatedAtMillis: Long = 0L
)

object WidgetSnapshotCodec {

    fun buildState(
        isSignedIn: Boolean,
        userName: String,
        projects: List<Project>,
        workItems: List<WorkItem>,
        nowMillis: Long = System.currentTimeMillis(),
        hideOverdueInToday: Boolean = false,
        keepOverdueOnOriginalDate: Boolean = false
    ): TaskPulseWidgetState {
        if (!isSignedIn) {
            return TaskPulseWidgetState(isSignedIn = false, updatedAtMillis = nowMillis)
        }
        val partition = SharedWorkspaceFilter.partition(
            projects = projects.map { it.toShared() },
            workItems = workItems.map { it.toShared() }
        )
        val activeProjectIds = partition.activeProjects.map { it.id }.toSet()
        val archivedProjectIds = partition.archivedProjects.map { it.id }.toSet()
        val activeProjects = projects.filter { !it.archived && it.id in activeProjectIds }
        val activeWorkItems = workItems.filter { it.projectId.isBlank() || it.projectId !in archivedProjectIds }

        val projectMap = activeProjects.associateBy { it.id }
        val itemMap = activeWorkItems.associateBy { it.id }

        val active = activeWorkItems.firstOrNull { it.statusEnum == WorkStatus.IN_PROGRESS }
        val paused = if (active == null) {
            activeWorkItems.firstOrNull { it.statusEnum == WorkStatus.PAUSED }
        } else null
        val sortedPlanned = activeWorkItems
            .filter { it.statusEnum != WorkStatus.DONE && it.id != active?.id && it.id != paused?.id }
            .sortedWith(
                compareBy<WorkItem>(
                    { if (it.scheduledStartMillis > 0L) it.scheduledStartMillis else Long.MAX_VALUE },
                    { if (it.deadlineMillis > 0L) it.deadlineMillis else Long.MAX_VALUE }
                )
            )

        val heroSource = active ?: paused ?: sortedPlanned.firstOrNull()
        val heroSnapshot = heroSource?.let { toItemSnapshot(it, projectMap[it.projectId], nowMillis) }
        val remainingUpNext = sortedPlanned
            .filter { it.id != heroSource?.id }
            .take(4)
            .map { toItemSnapshot(it, projectMap[it.projectId], nowMillis) }

        val sharedActive = partition.activeWorkItems
        val todaySummary = TodayProgressCalculator.compute(
            workItems = sharedActive,
            nowMillis = nowMillis
        )
        val todayAgenda = SharedWorkspaceFilter.buildTodayAgenda(
            activeWorkItems = sharedActive,
            nowMillis = nowMillis
        )
        val orderedTodayShared = if (hideOverdueInToday) {
            todayAgenda.todayItems
        } else {
            todayAgenda.overdueItems + todayAgenda.todayItems
        }
        val todayAgendaSnapshots = orderedTodayShared
            .take(20)
            .mapNotNull { shared ->
                val full = itemMap[shared.id] ?: return@mapNotNull null
                toItemSnapshot(full, projectMap[full.projectId], nowMillis)
            }

        val inboxSnapshots = activeWorkItems
            .filter { it.projectId.isBlank() && it.statusEnum != WorkStatus.DONE }
            .sortedWith(
                compareBy<WorkItem>(
                    {
                        when (it.priorityEnum) {
                            WorkPriority.HIGH -> 0
                            WorkPriority.MEDIUM -> 1
                            WorkPriority.LOW -> 2
                        }
                    },
                    { if (it.scheduledStartMillis > 0L) it.scheduledStartMillis else Long.MAX_VALUE },
                    { if (it.deadlineMillis > 0L) it.deadlineMillis else Long.MAX_VALUE },
                    { -(it.createdAt?.toDate()?.time ?: 0L) }
                )
            )
            .take(20)
            .map { toItemSnapshot(it, null, nowMillis) }

        val scheduleTimeline = SharedWorkspaceFilter.buildContinuousScheduleTimeline(
            activeWorkItems = sharedActive,
            nowMillis = nowMillis,
            horizonDays = 60,
            keepOverdueOnOriginalDate = keepOverdueOnOriginalDate
        )
        val scheduleSnapshots = buildList {
            val seenIds = hashSetOf<String>()
            fun appendBucket(
                sharedId: String,
                dayKey: String,
                dayLabel: String,
                isOverdue: Boolean
            ) {
                if (size >= 25 || !seenIds.add(sharedId)) return
                val full = itemMap[sharedId] ?: return
                add(
                    toItemSnapshot(full, projectMap[full.projectId], nowMillis).copy(
                        scheduleDayKey = dayKey,
                        scheduleDayLabel = dayLabel,
                        scheduleDayIsOverdue = isOverdue
                    )
                )
            }
            if (!keepOverdueOnOriginalDate && !hideOverdueInToday) {
                for (overdue in todayAgenda.overdueItems) {
                    appendBucket(overdue.id, "overdue", "Overdue", true)
                }
            }
            for (day in scheduleTimeline.days) {
                if (day.items.isEmpty()) continue
                if (hideOverdueInToday && day.dayOffset < 0) continue
                val key = "day_${day.dayStartMillis}"
                val label = formatScheduleDayLabel(day.dayOffset, day.dayStartMillis)
                val isOverdue = day.dayOffset < 0
                for (item in day.items) {
                    appendBucket(item.id, key, label, isOverdue)
                }
                if (size >= 25) break
            }
            for (item in scheduleTimeline.beyondHorizonItems) {
                appendBucket(item.id, "later", "Later", false)
            }
            for (item in scheduleTimeline.unscheduledBacklog) {
                appendBucket(item.id, "unscheduled", "Unscheduled", false)
            }
        }

        val urgentDeadlines = workItems
            .filter { it.statusEnum != WorkStatus.DONE && it.deadlineMillis > 0L }
            .sortedBy { it.deadlineMillis }
            .take(6)
            .map { toItemSnapshot(it, projectMap[it.projectId], nowMillis) }

        val activeCount = workItems.count { it.statusEnum != WorkStatus.DONE }
        val doneCount = workItems.count { it.statusEnum == WorkStatus.DONE }

        return TaskPulseWidgetState(
            isSignedIn = true,
            userName = userName,
            heroItem = heroSnapshot,
            upNextItems = remainingUpNext,
            activeCount = activeCount,
            doneCount = doneCount,
            todayDoneCount = todaySummary.doneCount,
            todayTotalCount = todaySummary.totalCount,
            todayPlannedMinutes = todaySummary.plannedMinutesLeft,
            todayAgendaItems = todayAgendaSnapshots,
            inboxItems = inboxSnapshots,
            scheduleItems = scheduleSnapshots,
            urgentDeadlineItems = urgentDeadlines,
            hideOverdueInToday = hideOverdueInToday,
            keepOverdueOnOriginalDate = keepOverdueOnOriginalDate,
            updatedAtMillis = nowMillis
        )
    }

    internal fun formatScheduleDayLabel(dayOffset: Int, dayStartMillis: Long): String {
        val shortDate = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(dayStartMillis))
        return when (dayOffset) {
            -1 -> "Yesterday • $shortDate"
            0 -> "Today • $shortDate"
            1 -> "Tomorrow • $shortDate"
            else -> shortDate
        }
    }

    internal fun fallbackScheduleDayBucket(
        scheduledStartMillis: Long,
        nowMillis: Long
    ): Triple<String, String, Boolean> {
        if (scheduledStartMillis <= 0L) return Triple("unscheduled", "Unscheduled", false)
        val startOfToday = SharedTimeFormatting.startOfDayOffsetMillis(0, nowMillis)
        val itemDayStart = SharedTimeFormatting.startOfDayOffsetMillis(0, scheduledStartMillis)
        val dayOffset = ((itemDayStart - startOfToday) / 86_400_000L).toInt()
        return Triple(
            "day_$itemDayStart",
            formatScheduleDayLabel(dayOffset, itemDayStart),
            dayOffset < 0
        )
    }

    fun toItemSnapshot(
        item: WorkItem,
        project: Project?,
        nowMillis: Long
    ): WidgetFocusItemSnapshot {
        val snap = item.computePomodoroSnapshot(nowMillis)
        val safeTitle = PublicAliasGenerator.displayTitle(
            item = item.toShared(),
            project = project?.toShared(),
            unlockedProjectIds = emptySet()
        )
        return WidgetFocusItemSnapshot(
            id = item.id,
            title = safeTitle,
            projectName = if (project?.protectedProject == true) "Protected" else project?.name?.ifBlank { "Inbox" } ?: "Inbox",
            projectColorKey = project?.colorKey ?: ProjectColor.CORAL.name,
            status = item.statusEnum.name,
            phase = snap.currentPhase.name,
            currentPeriodIndex = snap.currentPeriodIndex,
            totalWorkPeriods = snap.totalWorkPeriods,
            totalBreakCount = snap.totalBreakCount,
            phaseDurationSeconds = snap.phaseDurationSeconds,
            phaseElapsedSeconds = item.phaseElapsedSeconds.coerceAtLeast(0L),
            elapsedSeconds = item.elapsedSeconds.coerceAtLeast(0L),
            sessionStartedAtMillis = item.sessionStartedAtMillis.coerceAtLeast(0L),
            scheduledStartMillis = item.scheduledStartMillis.coerceAtLeast(0L),
            scheduleHasTime = item.scheduleHasTime,
            deadlineMillis = item.deadlineMillis.coerceAtLeast(0L),
            overallFraction = item.liveProgressFraction(nowMillis),
            totalMinutes = item.totalPomodoroMinutes,
            hasNextSlot = snap.nextSlot != null,
            priorityKey = item.priorityEnum.name
        )
    }

    fun encode(state: TaskPulseWidgetState): String {
        val root = JSONObject().apply {
            put("isSignedIn", state.isSignedIn)
            put("userName", state.userName)
            put("activeCount", state.activeCount)
            put("doneCount", state.doneCount)
            put("todayDoneCount", state.todayDoneCount)
            put("todayTotalCount", state.todayTotalCount)
            put("todayPlannedMinutes", state.todayPlannedMinutes)
            put("hideOverdueInToday", state.hideOverdueInToday)
            put("keepOverdueOnOriginalDate", state.keepOverdueOnOriginalDate)
            put("updatedAtMillis", state.updatedAtMillis)
            if (state.heroItem != null) {
                put("heroItem", encodeItem(state.heroItem))
            }
            put("upNextItems", JSONArray().apply {
                state.upNextItems.forEach { put(encodeItem(it)) }
            })
            put("todayAgendaItems", JSONArray().apply {
                state.todayAgendaItems.forEach { put(encodeItem(it)) }
            })
            put("inboxItems", JSONArray().apply {
                state.inboxItems.forEach { put(encodeItem(it)) }
            })
            put("scheduleItems", JSONArray().apply {
                state.scheduleItems.forEach { put(encodeItem(it)) }
            })
            put("urgentDeadlineItems", JSONArray().apply {
                state.urgentDeadlineItems.forEach { put(encodeItem(it)) }
            })
        }
        return root.toString()
    }

    fun decode(raw: String?): TaskPulseWidgetState {
        if (raw.isNullOrBlank()) return TaskPulseWidgetState()
        return try {
            val root = JSONObject(raw)
            val heroObj = root.optJSONObject("heroItem")
            TaskPulseWidgetState(
                isSignedIn = root.optBoolean("isSignedIn", false),
                userName = root.optString("userName", ""),
                heroItem = heroObj?.let(::decodeItem),
                upNextItems = decodeItemArray(root.optJSONArray("upNextItems")),
                activeCount = root.optInt("activeCount", 0),
                doneCount = root.optInt("doneCount", 0),
                todayDoneCount = root.optInt("todayDoneCount", 0),
                todayTotalCount = root.optInt("todayTotalCount", 0),
                todayPlannedMinutes = root.optLong("todayPlannedMinutes", 0L),
                todayAgendaItems = decodeItemArray(root.optJSONArray("todayAgendaItems")),
                inboxItems = decodeItemArray(root.optJSONArray("inboxItems")),
                scheduleItems = decodeItemArray(root.optJSONArray("scheduleItems")),
                urgentDeadlineItems = decodeItemArray(root.optJSONArray("urgentDeadlineItems")),
                hideOverdueInToday = root.optBoolean("hideOverdueInToday", false),
                keepOverdueOnOriginalDate = root.optBoolean("keepOverdueOnOriginalDate", false),
                updatedAtMillis = root.optLong("updatedAtMillis", 0L)
            )
        } catch (e: Exception) {
            Log.w("WidgetSnapshotCodec", "Failed to decode widget snapshot; falling back to empty state", e)
            TaskPulseWidgetState()
        }
    }

    private fun decodeItemArray(arr: JSONArray?): List<WidgetFocusItemSnapshot> = buildList {
        if (arr != null) {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(decodeItem(it)) }
            }
        }
    }

    private fun encodeItem(item: WidgetFocusItemSnapshot): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("title", item.title)
        put("projectName", item.projectName)
        put("projectColorKey", item.projectColorKey)
        put("status", item.status)
        put("phase", item.phase)
        put("currentPeriodIndex", item.currentPeriodIndex)
        put("totalWorkPeriods", item.totalWorkPeriods)
        put("totalBreakCount", item.totalBreakCount)
        put("phaseDurationSeconds", item.phaseDurationSeconds)
        put("phaseElapsedSeconds", item.phaseElapsedSeconds)
        put("elapsedSeconds", item.elapsedSeconds)
        put("sessionStartedAtMillis", item.sessionStartedAtMillis)
        put("scheduledStartMillis", item.scheduledStartMillis)
        put("scheduleHasTime", item.scheduleHasTime)
        put("deadlineMillis", item.deadlineMillis)
        put("overallFraction", item.overallFraction.toDouble())
        put("totalMinutes", item.totalMinutes)
        put("hasNextSlot", item.hasNextSlot)
        if (item.scheduleDayKey.isNotEmpty()) put("scheduleDayKey", item.scheduleDayKey)
        if (item.scheduleDayLabel.isNotEmpty()) put("scheduleDayLabel", item.scheduleDayLabel)
        if (item.scheduleDayIsOverdue) put("scheduleDayIsOverdue", true)
        if (item.priorityKey != WorkPriority.MEDIUM.name) put("priorityKey", item.priorityKey)
    }

    private fun decodeItem(obj: JSONObject): WidgetFocusItemSnapshot = WidgetFocusItemSnapshot(
        id = obj.optString("id", ""),
        title = obj.optString("title", ""),
        projectName = obj.optString("projectName", "Inbox"),
        projectColorKey = obj.optString("projectColorKey", ProjectColor.CORAL.name),
        status = obj.optString("status", WorkStatus.TODO.name),
        phase = obj.optString("phase", PomodoroPhase.WORK.name),
        currentPeriodIndex = obj.optLong("currentPeriodIndex", 1L),
        totalWorkPeriods = obj.optLong("totalWorkPeriods", 1L),
        totalBreakCount = obj.optLong("totalBreakCount", 0L),
        phaseDurationSeconds = obj.optLong("phaseDurationSeconds", 1500L),
        phaseElapsedSeconds = obj.optLong("phaseElapsedSeconds", 0L),
        elapsedSeconds = obj.optLong("elapsedSeconds", 0L),
        sessionStartedAtMillis = obj.optLong("sessionStartedAtMillis", 0L),
        scheduledStartMillis = obj.optLong("scheduledStartMillis", 0L),
        scheduleHasTime = obj.optBoolean("scheduleHasTime", true),
        deadlineMillis = obj.optLong("deadlineMillis", 0L),
        overallFraction = obj.optDouble("overallFraction", 0.0).toFloat().coerceIn(0f, 1f),
        totalMinutes = obj.optLong("totalMinutes", 25L),
        hasNextSlot = obj.optBoolean("hasNextSlot", false),
        scheduleDayKey = obj.optString("scheduleDayKey", ""),
        scheduleDayLabel = obj.optString("scheduleDayLabel", ""),
        scheduleDayIsOverdue = obj.optBoolean("scheduleDayIsOverdue", false),
        priorityKey = obj.optString("priorityKey", WorkPriority.MEDIUM.name)
    )
}

object WidgetSnapshotStore {
    private const val TAG = "WidgetSnapshotStore"
    private val KEY_SNAPSHOT_JSON = stringPreferencesKey("snapshot_json")

    fun observeState(context: Context): Flow<TaskPulseWidgetState> =
        context.applicationContext.widgetSnapshotDataStore.data.map { prefs ->
            WidgetSnapshotCodec.decode(prefs[KEY_SNAPSHOT_JSON])
        }

    suspend fun readState(context: Context): TaskPulseWidgetState {
        val prefs = context.applicationContext.widgetSnapshotDataStore.data.first()
        return WidgetSnapshotCodec.decode(prefs[KEY_SNAPSHOT_JSON])
    }

    suspend fun syncFromDashboard(
        context: Context,
        userName: String,
        projects: List<Project>,
        workItems: List<WorkItem>,
        hideOverdueInToday: Boolean = false,
        keepOverdueOnOriginalDate: Boolean = false
    ) {
        val appContext = context.applicationContext
        val state = WidgetSnapshotCodec.buildState(
            isSignedIn = true,
            userName = userName,
            projects = projects,
            workItems = workItems,
            hideOverdueInToday = hideOverdueInToday,
            keepOverdueOnOriginalDate = keepOverdueOnOriginalDate
        )
        writeAndRefreshIfChanged(appContext, state)
    }

    suspend fun syncFromActiveService(
        context: Context,
        activeItem: WorkItem,
        projectName: String
    ) {
        val appContext = context.applicationContext
        val existing = readState(appContext)
        val projectColorKey = existing.heroItem?.takeIf { it.id == activeItem.id }?.projectColorKey
            ?: existing.upNextItems.firstOrNull { it.id == activeItem.id }?.projectColorKey
            ?: existing.todayAgendaItems.firstOrNull { it.id == activeItem.id }?.projectColorKey
            ?: existing.inboxItems.firstOrNull { it.id == activeItem.id }?.projectColorKey
            ?: existing.scheduleItems.firstOrNull { it.id == activeItem.id }?.projectColorKey
            ?: ProjectColor.CORAL.name
        val now = System.currentTimeMillis()
        val snap = activeItem.computePomodoroSnapshot(now)
        val updatedHero = WidgetFocusItemSnapshot(
            id = activeItem.id,
            title = activeItem.title,
            projectName = projectName.ifBlank { "Inbox" },
            projectColorKey = projectColorKey,
            status = activeItem.statusEnum.name,
            phase = snap.currentPhase.name,
            currentPeriodIndex = snap.currentPeriodIndex,
            totalWorkPeriods = snap.totalWorkPeriods,
            totalBreakCount = snap.totalBreakCount,
            phaseDurationSeconds = snap.phaseDurationSeconds,
            phaseElapsedSeconds = activeItem.phaseElapsedSeconds.coerceAtLeast(0L),
            elapsedSeconds = activeItem.elapsedSeconds.coerceAtLeast(0L),
            sessionStartedAtMillis = activeItem.sessionStartedAtMillis.coerceAtLeast(0L),
            scheduledStartMillis = activeItem.scheduledStartMillis.coerceAtLeast(0L),
            scheduleHasTime = activeItem.scheduleHasTime,
            deadlineMillis = activeItem.deadlineMillis.coerceAtLeast(0L),
            overallFraction = activeItem.liveProgressFraction(now),
            totalMinutes = activeItem.totalPomodoroMinutes,
            hasNextSlot = snap.nextSlot != null,
            priorityKey = activeItem.priorityEnum.name
        )
        val updatedToday = existing.todayAgendaItems.map { item ->
            if (item.id == updatedHero.id) updatedHero else item
        }
        val updatedInbox = existing.inboxItems.map { item ->
            if (item.id == updatedHero.id) updatedHero else item
        }
        val updatedSchedule = existing.scheduleItems.map { item ->
            if (item.id == updatedHero.id) {
                preserveScheduleBucket(updatedHero, item)
            } else item
        }
        val updatedDeadlines = existing.urgentDeadlineItems.map { item ->
            if (item.id == updatedHero.id) updatedHero else item
        }
        val updated = existing.copy(
            isSignedIn = true,
            heroItem = updatedHero,
            upNextItems = existing.upNextItems.filterNot { it.id == updatedHero.id },
            todayAgendaItems = updatedToday,
            inboxItems = updatedInbox,
            scheduleItems = updatedSchedule,
            urgentDeadlineItems = updatedDeadlines,
            updatedAtMillis = now
        )
        writeAndRefreshIfChanged(appContext, updated)
    }

    internal fun preserveScheduleBucket(
        updated: WidgetFocusItemSnapshot,
        previous: WidgetFocusItemSnapshot
    ): WidgetFocusItemSnapshot = updated.copy(
        scheduleDayKey = previous.scheduleDayKey,
        scheduleDayLabel = previous.scheduleDayLabel,
        scheduleDayIsOverdue = previous.scheduleDayIsOverdue
    )

    suspend fun syncFromRepository(context: Context) {
        val appContext = context.applicationContext
        val user = Firebase.auth.currentUser
        if (user == null) {
            clearSignedOut(appContext)
            return
        }
        try {
            val repo = TaskPulseRepository(appContext)
            val projects = repo.fetchProjectsOnce(user.uid)
            val items = repo.fetchWorkItemsOnce(user.uid)
            val prefs = AppPreferencesStore(appContext).preferences.first()
            val displayName = user.displayName ?: user.email ?: ""
            syncFromDashboard(
                context = appContext,
                userName = displayName,
                projects = projects,
                workItems = items,
                hideOverdueInToday = prefs.hideOverdueInToday,
                keepOverdueOnOriginalDate = prefs.keepOverdueOnOriginalDate
            )
        } catch (e: Exception) {
            Log.w(TAG, "Unable to sync widget snapshot from Firestore: ${e.message}")
            updateAllWidgets(appContext)
        }
    }

    suspend fun clearSignedOut(context: Context) {
        val appContext = context.applicationContext
        writeAndRefreshIfChanged(appContext, TaskPulseWidgetState(isSignedIn = false))
    }

    suspend fun updateAllWidgets(appContext: Context) {
        runCatching { TaskPulseGlanceWidget().updateAll(appContext) }
            .onFailure { Log.w(TAG, "Failed updating Focus widget: ${it.message}") }
        runCatching { TodayAgendaGlanceWidget().updateAll(appContext) }
            .onFailure { Log.w(TAG, "Failed updating Today Agenda widget: ${it.message}") }
        runCatching { QuickCaptureGlanceWidget().updateAll(appContext) }
            .onFailure { Log.w(TAG, "Failed updating Quick Capture widget: ${it.message}") }
        runCatching { TaskListGlanceWidget().updateAll(appContext) }
            .onFailure { Log.w(TAG, "Failed updating Task List widget: ${it.message}") }
    }

    private suspend fun writeAndRefreshIfChanged(appContext: Context, state: TaskPulseWidgetState) {
        val encoded = WidgetSnapshotCodec.encode(state)
        val current = appContext.widgetSnapshotDataStore.data.first()[KEY_SNAPSHOT_JSON]
        if (current == encoded) return
        appContext.widgetSnapshotDataStore.edit { prefs ->
            prefs[KEY_SNAPSHOT_JSON] = encoded
        }
        updateAllWidgets(appContext)
        FocusTimerTileService.requestUpdate(appContext)
    }
}
