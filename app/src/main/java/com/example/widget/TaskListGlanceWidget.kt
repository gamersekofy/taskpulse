package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.PreviewSizeMode
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity as actionStartActivityIntent
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.MainActivity
import com.example.R
import com.example.data.PomodoroPhase
import com.example.data.ProjectColor
import com.example.data.WorkPriority
import com.example.data.WorkStatus
import com.example.shared.SharedWorkspaceFilter
import com.example.ui.TimeFormatting

class TaskListWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TaskListGlanceWidget()
}

class TaskListGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(RESPONSIVE_BUCKETS)
    override val previewSizeMode: PreviewSizeMode = SizeMode.Responsive(RESPONSIVE_BUCKETS)

    override suspend fun onDelete(context: Context, glanceId: GlanceId) {
        super.onDelete(context, glanceId)
        runCatching {
            val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                TaskListWidgetPrefsStore.clearFilter(context, appWidgetId)
            }
        }
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initialState = WidgetSnapshotStore.readState(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }
            .getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        val initialFilter = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            TaskListWidgetPrefsStore.readFilter(context, appWidgetId)
        } else {
            TaskListWidgetFilter.TODAY
        }

        provideContent {
            val state by WidgetSnapshotStore.observeState(context).collectAsState(initial = initialState)
            val filter by if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                TaskListWidgetPrefsStore.observeFilter(context, appWidgetId).collectAsState(initial = initialFilter)
            } else {
                androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(TaskListWidgetFilter.TODAY) }
            }
            GlanceTheme(colors = TaskPulseWidgetColors.activeThemeColors()) {
                TaskListWidgetRoot(
                    state = state,
                    filter = filter,
                    appWidgetId = appWidgetId,
                    isPreview = false
                )
            }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val now = System.currentTimeMillis()
        val items = listOf(
            WidgetFocusItemSnapshot(
                id = "tasklist_preview_1",
                title = "Practice Math Final",
                projectName = "Final Exams",
                projectColorKey = ProjectColor.INDIGO.name,
                status = WorkStatus.TODO.name,
                phase = PomodoroPhase.WORK.name,
                currentPeriodIndex = 1L,
                totalWorkPeriods = 2L,
                totalBreakCount = 1L,
                phaseDurationSeconds = 1500L,
                phaseElapsedSeconds = 0L,
                elapsedSeconds = 0L,
                sessionStartedAtMillis = 0L,
                scheduledStartMillis = now + 3_600_000L,
                scheduleHasTime = true,
                deadlineMillis = now + 21_600_000L,
                overallFraction = 0f,
                totalMinutes = 55L,
                hasNextSlot = true,
                priorityKey = WorkPriority.HIGH.name
            ),
            WidgetFocusItemSnapshot(
                id = "tasklist_preview_2",
                title = "DataCamp Extra Credit",
                projectName = "Final Exams",
                projectColorKey = ProjectColor.CORAL.name,
                status = WorkStatus.TODO.name,
                phase = PomodoroPhase.WORK.name,
                currentPeriodIndex = 1L,
                totalWorkPeriods = 2L,
                totalBreakCount = 1L,
                phaseDurationSeconds = 1500L,
                phaseElapsedSeconds = 0L,
                elapsedSeconds = 0L,
                sessionStartedAtMillis = 0L,
                scheduledStartMillis = now,
                scheduleHasTime = false,
                deadlineMillis = now + 86_400_000L,
                overallFraction = 0f,
                totalMinutes = 55L,
                hasNextSlot = true,
                priorityKey = WorkPriority.MEDIUM.name
            )
        )
        val previewState = TaskPulseWidgetState(
            isSignedIn = true,
            todayAgendaItems = items,
            inboxItems = items,
            scheduleItems = items,
            updatedAtMillis = now
        )
        provideContent {
            GlanceTheme(colors = TaskPulseWidgetColors.activeThemeColors()) {
                TaskListWidgetRoot(
                    state = previewState,
                    filter = TaskListWidgetFilter.TODAY,
                    appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID,
                    isPreview = true,
                    previewWidgetCategory = widgetCategory
                )
            }
        }
    }

    companion object {
        private val COMPACT_SIZE = DpSize(180.dp, 130.dp)
        private val MEDIUM_SIZE = DpSize(240.dp, 160.dp)
        private val LARGE_SIZE = DpSize(280.dp, 240.dp)
        private val RESPONSIVE_BUCKETS = setOf(
            WidgetLockOptionsParser.TINY_LOCK_SIZE,
            WidgetLockOptionsParser.SMALL_LOCK_SIZE,
            COMPACT_SIZE,
            MEDIUM_SIZE,
            LARGE_SIZE
        )
    }
}

@Composable
private fun TaskListWidgetRoot(
    state: TaskPulseWidgetState,
    filter: TaskListWidgetFilter,
    appWidgetId: Int,
    isPreview: Boolean,
    previewWidgetCategory: Int? = null
) {
    val surfaceConfig = rememberWidgetSurfaceConfig(previewWidgetCategory)
    if (surfaceConfig.bucket != WidgetLayoutBucket.HOME_REGULAR) {
        TaskListLockWidgetContent(
            state = state,
            filter = filter,
            config = surfaceConfig
        )
        return
    }

    val palette = rememberExpressiveWidgetPalette()
    val size = LocalSize.current
    val isCompact = size.width < 220.dp
    val context = LocalContext.current
    val is24Hour = TimeFormatting.is24Hour(context)
    val nowMillis = System.currentTimeMillis()

    val rawItems = when (filter) {
        TaskListWidgetFilter.INBOX -> state.inboxItems
        TaskListWidgetFilter.TODAY -> if (state.hideOverdueInToday) {
            state.todayAgendaItems.filterNot {
                SharedWorkspaceFilter.isWorkItemOverdue(
                    status = it.status,
                    scheduledStartMillis = it.scheduledStartMillis,
                    deadlineMillis = it.deadlineMillis,
                    nowMillis = nowMillis
                )
            }
        } else {
            state.todayAgendaItems
        }
        TaskListWidgetFilter.SCHEDULE -> state.scheduleItems
    }
    val visibleItems = rawItems.filterNot { it.isDone }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.canvas)
            .cornerRadius(R.dimen.widget_corner_radius)
            .padding(horizontal = if (isCompact) 12.dp else 14.dp, vertical = 12.dp)
    ) {
        if (!state.isSignedIn) {
            SignedOutWidgetContent(
                isCompact = isCompact,
                subtitle = "Sign in to view your tasks"
            )
            return@Box
        }

        val configIntent = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            Intent(context, TaskListWidgetConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        } else null
        val quickCaptureIntent = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_QUICK_CAPTURE
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val filterIconRes = when (filter) {
            TaskListWidgetFilter.INBOX -> R.drawable.ic_widget_bolt
            TaskListWidgetFilter.TODAY -> R.drawable.ic_widget_check
            TaskListWidgetFilter.SCHEDULE -> R.drawable.ic_widget_calendar
        }
        val countBadge = when {
            isCompact && visibleItems.isNotEmpty() -> "${visibleItems.size}"
            isCompact -> null
            visibleItems.isNotEmpty() -> "${visibleItems.size} open"
            else -> "Clear"
        }

        Column(modifier = GlanceModifier.fillMaxSize()) {
            ExpressiveWidgetHeader(
                title = filter.title,
                iconRes = filterIconRes,
                palette = palette,
                badgeText = countBadge,
                showRefresh = !isPreview && !isCompact,
                refreshContentDescription = "Refresh task list",
                leadingAction = if (!isPreview && configIntent != null) {
                    {
                        ExpressiveIconCircle(
                            iconRes = R.drawable.ic_widget_tune,
                            contentDescription = "Choose widget view",
                            onClick = actionStartActivityIntent(configIntent),
                            backgroundColor = palette.iconButtonSurface,
                            iconColor = palette.onSurfaceVariant,
                            visualSize = 28.dp,
                            iconSize = 15.dp
                        )
                    }
                } else null,
                trailingAction = {
                    ExpressiveQuickAddButton(
                        palette = palette,
                        onClick = if (!isPreview) actionStartActivityIntent(quickCaptureIntent) else null,
                        size = 32.dp,
                        cornerRadius = 11.dp
                    )
                }
            )

            Spacer(modifier = GlanceModifier.height(10.dp))
            if (visibleItems.isEmpty()) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .background(palette.emptyCardSurface)
                        .cornerRadius(22.dp)
                        .clickable(actionStartActivity<MainActivity>())
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = filter.emptyHint,
                        style = TextStyle(
                            color = palette.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 2
                    )
                }
            } else if (filter == TaskListWidgetFilter.SCHEDULE) {
                val scheduleRows = buildTaskListScheduleRows(visibleItems, nowMillis)
                LazyColumn(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                ) {
                    items(
                        items = scheduleRows,
                        itemId = { row -> row.stableId }
                    ) { row ->
                        when (row) {
                            is TaskListScheduleRow.DayHeader -> {
                                TaskListScheduleDayHeader(
                                    label = row.label,
                                    isOverdue = row.isOverdue,
                                    isFirst = row.isFirst,
                                    palette = palette
                                )
                            }
                            is TaskListScheduleRow.TaskItem -> {
                                TaskListWidgetRow(
                                    item = row.item,
                                    filter = filter,
                                    isCompact = isCompact,
                                    nowMillis = nowMillis,
                                    is24Hour = is24Hour,
                                    palette = palette
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                ) {
                    items(
                        items = visibleItems,
                        itemId = { item -> item.id.hashCode().toLong() }
                    ) { item ->
                        TaskListWidgetRow(
                            item = item,
                            filter = filter,
                            isCompact = isCompact,
                            nowMillis = nowMillis,
                            is24Hour = is24Hour,
                            palette = palette
                        )
                    }
                }
            }
        }
    }
}

internal sealed interface TaskListScheduleRow {
    val stableId: Long

    data class DayHeader(
        val key: String,
        val label: String,
        val isOverdue: Boolean,
        val isFirst: Boolean,
        override val stableId: Long
    ) : TaskListScheduleRow

    data class TaskItem(
        val item: WidgetFocusItemSnapshot,
        override val stableId: Long
    ) : TaskListScheduleRow
}

internal fun buildTaskListScheduleRows(
    items: List<WidgetFocusItemSnapshot>,
    nowMillis: Long
): List<TaskListScheduleRow> = buildList {
    var lastKey: String? = null
    for (item in items) {
        val (key, label, isOverdue) = if (item.scheduleDayKey.isNotEmpty() && item.scheduleDayLabel.isNotEmpty()) {
            Triple(item.scheduleDayKey, item.scheduleDayLabel, item.scheduleDayIsOverdue)
        } else {
            WidgetSnapshotCodec.fallbackScheduleDayBucket(item.scheduledStartMillis, nowMillis)
        }
        if (key != lastKey) {
            val headerId = ("hdr_$key").hashCode().toLong() xor 0x5A5A5A5AL
            add(
                TaskListScheduleRow.DayHeader(
                    key = key,
                    label = label,
                    isOverdue = isOverdue,
                    isFirst = lastKey == null,
                    stableId = if (headerId == Long.MIN_VALUE) -1L else headerId
                )
            )
            lastKey = key
        }
        val itemId = item.id.hashCode().toLong()
        add(
            TaskListScheduleRow.TaskItem(
                item = item,
                stableId = if (itemId == Long.MIN_VALUE) 1L else itemId
            )
        )
    }
}

@Composable
private fun TaskListScheduleDayHeader(
    label: String,
    isOverdue: Boolean,
    isFirst: Boolean,
    palette: ExpressiveWidgetPalette
) {
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        if (!isFirst) {
            Spacer(modifier = GlanceModifier.height(6.dp))
        }
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isOverdue) {
                Box(
                    modifier = GlanceModifier
                        .size(6.dp)
                        .background(palette.error)
                        .cornerRadius(100.dp)
                ) {}
                Spacer(modifier = GlanceModifier.width(5.dp))
            }
            Text(
                text = label,
                style = TextStyle(
                    color = if (isOverdue) palette.error else palette.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }
        Spacer(modifier = GlanceModifier.height(3.dp))
    }
}

@Composable
private fun TaskListWidgetRow(
    item: WidgetFocusItemSnapshot,
    filter: TaskListWidgetFilter,
    isCompact: Boolean,
    nowMillis: Long,
    is24Hour: Boolean,
    palette: ExpressiveWidgetPalette
) {
    val isOverdue = SharedWorkspaceFilter.isWorkItemOverdue(
        status = item.status,
        scheduledStartMillis = item.scheduledStartMillis,
        deadlineMillis = item.deadlineMillis,
        nowMillis = nowMillis
    )
    val timeDetail = when {
        item.scheduledStartMillis > 0L -> TimeFormatting.formatScheduleWindow(
            startMillis = item.scheduledStartMillis,
            durationMinutes = item.totalMinutes,
            nowMillis = nowMillis,
            scheduleHasTime = item.scheduleHasTime,
            is24Hour = is24Hour
        )
        item.deadlineMillis > 0L -> TimeFormatting.formatDeadlineCountdown(
            deadlineMillis = item.deadlineMillis,
            nowMillis = nowMillis,
            isDone = false,
            is24Hour = is24Hour
        ).label
        else -> TimeFormatting.formatMinutesCompact(item.totalMinutes)
    }
    val subline = when {
        filter == TaskListWidgetFilter.INBOX -> timeDetail
        filter == TaskListWidgetFilter.SCHEDULE -> {
            val timePart = if (item.scheduledStartMillis > 0L && item.scheduleHasTime) {
                TimeFormatting.formatTimeOnly(item.scheduledStartMillis, is24Hour)
            } else null
            if (timePart != null) "${item.projectName} • $timePart" else item.projectName
        }
        isOverdue -> "Overdue • ${item.projectName}"
        else -> "${item.projectName} • $timeDetail"
    }

    ExpressiveTaskPillRow(
        item = item,
        subline = subline,
        isOverdue = isOverdue,
        showCompleteRing = true,
        showPlayButton = !isCompact,
        palette = palette,
        tintOverdueSurface = filter != TaskListWidgetFilter.INBOX
    )
}
