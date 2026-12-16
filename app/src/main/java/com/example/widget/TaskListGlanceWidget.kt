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
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.PreviewSizeMode
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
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
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.MainActivity
import com.example.R
import com.example.data.PomodoroPhase
import com.example.data.ProjectColor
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
                hasNextSlot = true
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
                hasNextSlot = true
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
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(R.dimen.widget_corner_radius)
            .padding(14.dp)
    ) {
        if (!state.isSignedIn) {
            SignedOutWidgetContent(
                isCompact = isCompact,
                subtitle = "Sign in to view your tasks"
            )
            return@Box
        }

        Column(modifier = GlanceModifier.fillMaxSize()) {
            TaskListHeaderRow(
                filter = filter,
                count = visibleItems.size,
                appWidgetId = appWidgetId,
                isCompact = isCompact,
                showControls = !isPreview
            )

            Spacer(modifier = GlanceModifier.height(8.dp))
            if (visibleItems.isEmpty()) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .background(GlanceTheme.colors.secondaryContainer)
                        .cornerRadius(16.dp)
                        .clickable(actionStartActivity<MainActivity>())
                        .padding(12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = filter.emptyHint,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSecondaryContainer,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 2
                    )
                }
            } else {
                if (filter == TaskListWidgetFilter.SCHEDULE) {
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
                                        isFirst = row.isFirst
                                    )
                                }
                                is TaskListScheduleRow.TaskItem -> {
                                    TaskListWidgetRow(
                                        item = row.item,
                                        filter = filter,
                                        isCompact = isCompact,
                                        nowMillis = nowMillis,
                                        is24Hour = is24Hour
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
                                is24Hour = is24Hour
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskListHeaderRow(
    filter: TaskListWidgetFilter,
    count: Int,
    appWidgetId: Int,
    isCompact: Boolean,
    showControls: Boolean
) {
    val context = LocalContext.current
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

    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = GlanceModifier
                .defaultWeight()
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .size(24.dp)
                    .background(GlanceTheme.colors.primaryContainer)
                    .cornerRadius(100.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(
                        when (filter) {
                            TaskListWidgetFilter.INBOX -> R.drawable.ic_widget_bolt
                            TaskListWidgetFilter.TODAY -> R.drawable.ic_widget_check
                            TaskListWidgetFilter.SCHEDULE -> R.drawable.ic_widget_calendar
                        }
                    ),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimaryContainer),
                    modifier = GlanceModifier.size(15.dp)
                )
            }
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = filter.title,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            if (!isCompact) {
                Spacer(modifier = GlanceModifier.width(8.dp))
                Text(
                    text = if (count > 0) "$count open" else "Clear",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
        }

        if (showControls && configIntent != null) {
            WidgetCircleIconButton(
                iconRes = R.drawable.ic_widget_tune,
                contentDescription = "Choose widget view",
                onClick = actionStartActivityIntent(configIntent),
                backgroundColor = GlanceTheme.colors.surfaceVariant,
                iconColor = GlanceTheme.colors.onSurfaceVariant,
                visualSize = 28.dp
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
        }
        if (showControls && !isCompact) {
            WidgetCircleIconButton(
                iconRes = R.drawable.ic_widget_refresh,
                contentDescription = "Refresh task list",
                onClick = actionRunCallback<RefreshWidgetAction>(),
                backgroundColor = GlanceTheme.colors.surfaceVariant,
                iconColor = GlanceTheme.colors.onSurfaceVariant,
                visualSize = 28.dp
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
        }
        Box(
            modifier = GlanceModifier
                .size(34.dp)
                .background(GlanceTheme.colors.primary)
                .cornerRadius(12.dp)
                .semantics { this.contentDescription = "Quick add task" }
                .then(
                    if (showControls) {
                        GlanceModifier.clickable(actionStartActivityIntent(quickCaptureIntent))
                    } else {
                        GlanceModifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_add),
                contentDescription = null,
                colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary),
                modifier = GlanceModifier.size(18.dp)
            )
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
    isFirst: Boolean
) {
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        if (!isFirst) {
            Spacer(modifier = GlanceModifier.height(6.dp))
        }
        Text(
            text = label,
            style = TextStyle(
                color = if (isOverdue) GlanceTheme.colors.error else GlanceTheme.colors.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1,
            modifier = GlanceModifier.padding(horizontal = 4.dp, vertical = 2.dp)
        )
        Spacer(modifier = GlanceModifier.height(2.dp))
    }
}

@Composable
private fun TaskListWidgetRow(
    item: WidgetFocusItemSnapshot,
    filter: TaskListWidgetFilter,
    isCompact: Boolean,
    nowMillis: Long,
    is24Hour: Boolean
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

    val rowBg = if (isOverdue && filter != TaskListWidgetFilter.INBOX) {
        GlanceTheme.colors.errorContainer
    } else {
        GlanceTheme.colors.secondaryContainer
    }
    val titleColor = if (isOverdue && filter != TaskListWidgetFilter.INBOX) {
        GlanceTheme.colors.onErrorContainer
    } else {
        GlanceTheme.colors.onSecondaryContainer
    }
    val subColor = if (isOverdue && filter != TaskListWidgetFilter.INBOX) {
        GlanceTheme.colors.error
    } else {
        GlanceTheme.colors.onSurfaceVariant
    }

    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(rowBg)
                .cornerRadius(14.dp)
                .clickable(actionStartActivity<MainActivity>())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .size(28.dp)
                    .background(GlanceTheme.colors.surface)
                    .cornerRadius(14.dp)
                    .semantics {
                        this.contentDescription = "Complete ${item.title}"
                    }
                    .clickable(
                        actionRunCallback<CompleteItemWidgetAction>(
                            actionParametersOf(KEY_WIDGET_ITEM_ID to item.id)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_check),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                    modifier = GlanceModifier.size(15.dp)
                )
            }

            Spacer(modifier = GlanceModifier.width(8.dp))

            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = item.title,
                    style = TextStyle(
                        color = titleColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Text(
                    text = subline,
                    style = TextStyle(
                        color = subColor,
                        fontSize = 11.sp,
                        fontWeight = if (isOverdue) FontWeight.Bold else FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }

            if (!isCompact) {
                Spacer(modifier = GlanceModifier.width(6.dp))
                WidgetCircleIconButton(
                    iconRes = if (item.isRunning) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                    contentDescription = if (item.isRunning) "Pause ${item.title}" else "Focus ${item.title}",
                    onClick = actionRunCallback<StartOrPauseWidgetAction>(
                        actionParametersOf(KEY_WIDGET_ITEM_ID to item.id)
                    ),
                    backgroundColor = GlanceTheme.colors.primaryContainer,
                    iconColor = GlanceTheme.colors.onPrimaryContainer,
                    visualSize = 28.dp
                )
            }
        }
        Spacer(modifier = GlanceModifier.height(6.dp))
    }
}
