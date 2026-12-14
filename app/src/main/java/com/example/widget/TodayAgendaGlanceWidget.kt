package com.example.widget

import android.content.Context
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
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.PreviewSizeMode
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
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
import androidx.glance.layout.width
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
import kotlin.math.roundToInt

class TodayAgendaWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayAgendaGlanceWidget()
}

class TodayAgendaGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(RESPONSIVE_BUCKETS)
    override val previewSizeMode: PreviewSizeMode = SizeMode.Responsive(RESPONSIVE_BUCKETS)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initialState = WidgetSnapshotStore.readState(context)
        provideContent {
            val state by WidgetSnapshotStore.observeState(context).collectAsState(initial = initialState)
            GlanceTheme(colors = TaskPulseWidgetColors.activeThemeColors()) {
                TodayAgendaWidgetRoot(state = state, isPreview = false)
            }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val now = System.currentTimeMillis()
        val sampleItems = listOf(
            WidgetFocusItemSnapshot(
                id = "today_preview_1",
                title = "Finish Lab Write-up",
                projectName = "Physics 201",
                projectColorKey = ProjectColor.CORAL.name,
                status = WorkStatus.IN_PROGRESS.name,
                phase = PomodoroPhase.WORK.name,
                currentPeriodIndex = 1L,
                totalWorkPeriods = 2L,
                totalBreakCount = 1L,
                phaseDurationSeconds = 1500L,
                phaseElapsedSeconds = 400L,
                elapsedSeconds = 400L,
                sessionStartedAtMillis = 0L,
                scheduledStartMillis = now + 1_800_000L,
                scheduleHasTime = true,
                deadlineMillis = now + 21_600_000L,
                overallFraction = 0.25f,
                totalMinutes = 55L,
                hasNextSlot = true
            ),
            WidgetFocusItemSnapshot(
                id = "today_preview_2",
                title = "Read Chapter 4 Notes",
                projectName = "Math Class",
                projectColorKey = ProjectColor.MINT.name,
                status = WorkStatus.TODO.name,
                phase = PomodoroPhase.WORK.name,
                currentPeriodIndex = 1L,
                totalWorkPeriods = 1L,
                totalBreakCount = 0L,
                phaseDurationSeconds = 1500L,
                phaseElapsedSeconds = 0L,
                elapsedSeconds = 0L,
                sessionStartedAtMillis = 0L,
                scheduledStartMillis = now,
                scheduleHasTime = false,
                deadlineMillis = 0L,
                overallFraction = 0f,
                totalMinutes = 25L,
                hasNextSlot = false
            )
        )
        val previewState = TaskPulseWidgetState(
            isSignedIn = true,
            todayDoneCount = 2,
            todayTotalCount = 3,
            todayPlannedMinutes = 80L,
            todayAgendaItems = sampleItems,
            updatedAtMillis = now
        )
        provideContent {
            GlanceTheme(colors = TaskPulseWidgetColors.activeThemeColors()) {
                TodayAgendaWidgetRoot(
                    state = previewState,
                    isPreview = true,
                    previewWidgetCategory = widgetCategory
                )
            }
        }
    }

    companion object {
        private val COMPACT_SIZE = DpSize(180.dp, 120.dp)
        private val MEDIUM_SIZE = DpSize(250.dp, 160.dp)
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
private fun TodayAgendaWidgetRoot(
    state: TaskPulseWidgetState,
    isPreview: Boolean,
    previewWidgetCategory: Int? = null
) {
    val surfaceConfig = rememberWidgetSurfaceConfig(previewWidgetCategory)
    if (surfaceConfig.bucket != WidgetLayoutBucket.HOME_REGULAR) {
        TodayLockWidgetContent(
            state = state,
            config = surfaceConfig
        )
        return
    }

    val size = LocalSize.current
    val isCompact = size.width < 220.dp || size.height < 145.dp
    val context = LocalContext.current
    val is24Hour = TimeFormatting.is24Hour(context)
    val nowMillis = System.currentTimeMillis()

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
                subtitle = "Sign in to track Today's progress & agenda"
            )
            return@Box
        }

        val ratio = if (state.todayTotalCount > 0) {
            (state.todayDoneCount.toFloat() / state.todayTotalCount.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val pct = (ratio * 100f).roundToInt()

        Column(modifier = GlanceModifier.fillMaxSize()) {
            WidgetBrandRow(
                title = "Today",
                trailingChip = if (state.todayTotalCount > 0) {
                    "$pct% • ${state.todayDoneCount}/${state.todayTotalCount}"
                } else {
                    "No tasks today"
                },
                showRefresh = !isPreview
            )

            Spacer(modifier = GlanceModifier.height(8.dp))
            WidgetOutlinedProgressBar(
                progress = ratio,
                accentColor = GlanceTheme.colors.tertiary,
                outlineColor = GlanceTheme.colors.tertiary,
                trackColor = GlanceTheme.colors.surface
            )

            Spacer(modifier = GlanceModifier.height(6.dp))
            Text(
                text = if (state.todayPlannedMinutes > 0L) {
                    "${TimeFormatting.formatMinutesCompact(state.todayPlannedMinutes)} planned remaining today"
                } else if (state.todayTotalCount > 0) {
                    "All of today's scheduled work complete!"
                } else {
                    "Schedule work for today or add a quick task"
                },
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )

            val visibleTodayItems = if (state.hideOverdueInToday) {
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
            Spacer(modifier = GlanceModifier.height(8.dp))
            if (visibleTodayItems.isEmpty()) {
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
                        text = "Open TaskPulse to plan Today's agenda",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSecondaryContainer,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 2
                    )
                }
            } else {
                LazyColumn(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                ) {
                    items(
                        items = visibleTodayItems,
                        itemId = { item -> item.id.hashCode().toLong() }
                    ) { item ->
                        TodayAgendaRow(
                            item = item,
                            nowMillis = nowMillis,
                            is24Hour = is24Hour
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayAgendaRow(
    item: WidgetFocusItemSnapshot,
    nowMillis: Long,
    is24Hour: Boolean
) {
    val isOverdue = !item.isDone && SharedWorkspaceFilter.isWorkItemOverdue(
        status = item.status,
        scheduledStartMillis = item.scheduledStartMillis,
        deadlineMillis = item.deadlineMillis,
        nowMillis = nowMillis
    )
    val subline = when {
        item.isDone -> "${item.projectName} • Completed"
        isOverdue -> "Overdue • ${item.projectName}"
        item.scheduledStartMillis > 0L -> "${item.projectName} • ${
            TimeFormatting.formatScheduleWindow(
                startMillis = item.scheduledStartMillis,
                durationMinutes = item.totalMinutes,
                nowMillis = nowMillis,
                scheduleHasTime = item.scheduleHasTime,
                is24Hour = is24Hour
            )
        }"
        item.deadlineMillis > 0L -> "${item.projectName} • ${
            TimeFormatting.formatDeadlineCountdown(
                deadlineMillis = item.deadlineMillis,
                nowMillis = nowMillis,
                isDone = false,
                is24Hour = is24Hour
            ).label
        }"
        else -> "${item.projectName} • ${TimeFormatting.formatMinutesCompact(item.totalMinutes)}"
    }

    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(
                    when {
                        item.isDone -> GlanceTheme.colors.surfaceVariant
                        isOverdue -> GlanceTheme.colors.errorContainer
                        else -> GlanceTheme.colors.secondaryContainer
                    }
                )
                .cornerRadius(14.dp)
                .clickable(actionStartActivity<MainActivity>())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = item.title,
                    style = TextStyle(
                        color = when {
                            item.isDone -> GlanceTheme.colors.onSurfaceVariant
                            isOverdue -> GlanceTheme.colors.onErrorContainer
                            else -> GlanceTheme.colors.onSecondaryContainer
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Text(
                    text = subline,
                    style = TextStyle(
                        color = if (isOverdue) GlanceTheme.colors.error else GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp
                    ),
                    maxLines = 1
                )
            }
            if (!item.isDone) {
                Spacer(modifier = GlanceModifier.width(6.dp))
                WidgetCircleIconButton(
                    iconRes = if (item.isRunning) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                    contentDescription = if (item.isRunning) "Pause ${item.title}" else "Start ${item.title}",
                    onClick = actionRunCallback<StartOrPauseWidgetAction>(
                        actionParametersOf(KEY_WIDGET_ITEM_ID to item.id)
                    ),
                    backgroundColor = GlanceTheme.colors.primaryContainer,
                    iconColor = GlanceTheme.colors.onPrimaryContainer,
                    visualSize = 30.dp
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
                WidgetCircleIconButton(
                    iconRes = R.drawable.ic_widget_check,
                    contentDescription = "Complete ${item.title}",
                    onClick = actionRunCallback<CompleteItemWidgetAction>(
                        actionParametersOf(KEY_WIDGET_ITEM_ID to item.id)
                    ),
                    backgroundColor = GlanceTheme.colors.tertiaryContainer,
                    iconColor = GlanceTheme.colors.onTertiaryContainer,
                    visualSize = 30.dp
                )
            }
        }
        Spacer(modifier = GlanceModifier.height(6.dp))
    }
}
