package com.example.widget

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
                hasNextSlot = true,
                priorityKey = WorkPriority.HIGH.name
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
                hasNextSlot = false,
                priorityKey = WorkPriority.MEDIUM.name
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

    val palette = rememberExpressiveWidgetPalette()
    val size = LocalSize.current
    val isCompact = size.width < 220.dp || size.height < 145.dp
    val showSeparateHeader = size.height >= 195.dp
    val context = LocalContext.current
    val is24Hour = TimeFormatting.is24Hour(context)
    val nowMillis = System.currentTimeMillis()

    val quickCaptureIntent = Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_QUICK_CAPTURE
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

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
                subtitle = "Sign in to track Today's progress & agenda"
            )
            return@Box
        }

        val hasTasks = state.todayTotalCount > 0
        val ratio = if (hasTasks) {
            (state.todayDoneCount.toFloat() / state.todayTotalCount.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val pct = (ratio * 100f).roundToInt()

        if (isCompact) {
            TodayCompactHeroContent(
                doneCount = state.todayDoneCount,
                totalCount = state.todayTotalCount,
                plannedMinutes = state.todayPlannedMinutes,
                ratio = ratio,
                pct = pct,
                hasTasks = hasTasks,
                palette = palette
            )
            return@Box
        }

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

        Column(modifier = GlanceModifier.fillMaxSize()) {
            if (showSeparateHeader) {
                ExpressiveWidgetHeader(
                    title = "Today",
                    iconRes = R.drawable.ic_widget_check,
                    palette = palette,
                    badgeText = if (hasTasks) "$pct%" else "Clear",
                    showRefresh = !isPreview,
                    refreshContentDescription = "Refresh today's agenda",
                    trailingAction = {
                        ExpressiveQuickAddButton(
                            palette = palette,
                            onClick = if (!isPreview) actionStartActivityIntent(quickCaptureIntent) else null,
                            size = 30.dp,
                            cornerRadius = 10.dp
                        )
                    }
                )
                Spacer(modifier = GlanceModifier.height(8.dp))
            }

            TodayHeroProgressCard(
                doneCount = state.todayDoneCount,
                totalCount = state.todayTotalCount,
                plannedMinutes = state.todayPlannedMinutes,
                ratio = ratio,
                pct = pct,
                hasTasks = hasTasks,
                inlineControls = !showSeparateHeader,
                showInteractiveControls = !isPreview,
                quickCaptureIntent = quickCaptureIntent,
                palette = palette
            )

            Spacer(modifier = GlanceModifier.height(8.dp))
            if (visibleTodayItems.isEmpty()) {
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
                        text = if (hasTasks) {
                            "All of today's visible tasks are done!"
                        } else {
                            "Open TaskPulse to plan Today's agenda"
                        },
                        style = TextStyle(
                            color = palette.onSurfaceVariant,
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
                            is24Hour = is24Hour,
                            palette = palette
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayCompactHeroContent(
    doneCount: Int,
    totalCount: Int,
    plannedMinutes: Long,
    ratio: Float,
    pct: Int,
    hasTasks: Boolean,
    palette: ExpressiveWidgetPalette
) {
    val cardBg = if (hasTasks) palette.primaryContainer else palette.emptyCardSurface
    val primaryText = if (hasTasks) palette.onPrimaryContainer else palette.onSurface
    val secondaryText = if (hasTasks) palette.onPrimaryContainer else palette.onSurfaceVariant

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(cardBg)
            .cornerRadius(26.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ExpressiveArcGauge(
            progress = ratio,
            hasTasks = hasTasks,
            palette = palette,
            size = 54.dp,
            stroke = 6.dp
        )
        Spacer(modifier = GlanceModifier.width(10.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = "Today",
                style = TextStyle(
                    color = secondaryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            if (hasTasks) {
                Text(
                    text = "$doneCount/$totalCount",
                    style = TextStyle(
                        color = primaryText,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Text(
                    text = if (plannedMinutes > 0L) {
                        "$pct% • ${TimeFormatting.formatMinutesCompact(plannedMinutes)}"
                    } else {
                        "$pct% done"
                    },
                    style = TextStyle(
                        color = secondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            } else {
                Text(
                    text = "All clear",
                    style = TextStyle(
                        color = primaryText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Text(
                    text = "Tap to plan",
                    style = TextStyle(
                        color = secondaryText,
                        fontSize = 11.sp
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun TodayHeroProgressCard(
    doneCount: Int,
    totalCount: Int,
    plannedMinutes: Long,
    ratio: Float,
    pct: Int,
    hasTasks: Boolean,
    inlineControls: Boolean,
    showInteractiveControls: Boolean,
    quickCaptureIntent: Intent,
    palette: ExpressiveWidgetPalette
) {
    val cardBg = if (hasTasks) palette.primaryContainer else palette.emptyCardSurface
    val primaryText = if (hasTasks) palette.onPrimaryContainer else palette.onSurface
    val secondaryText = if (hasTasks) palette.onPrimaryContainer else palette.onSurfaceVariant
    val arcSize = if (inlineControls) 52.dp else 62.dp

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(cardBg)
            .cornerRadius(24.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(horizontal = 14.dp, vertical = if (inlineControls) 8.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ExpressiveArcGauge(
            progress = ratio,
            hasTasks = hasTasks,
            palette = palette,
            size = arcSize,
            stroke = if (inlineControls) 5.5.dp else 6.5.dp
        )
        Spacer(modifier = GlanceModifier.width(12.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            if (hasTasks) {
                val headline = if (inlineControls) {
                    "Today • $doneCount/$totalCount"
                } else {
                    "$doneCount/$totalCount • $pct%"
                }
                Text(
                    text = headline,
                    style = TextStyle(
                        color = primaryText,
                        fontSize = if (inlineControls) 16.sp else 19.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                val noun = if (totalCount == 1) "task" else "tasks"
                val detail = when {
                    plannedMinutes > 0L && inlineControls ->
                        "$pct% • ${TimeFormatting.formatMinutesCompact(plannedMinutes)} left"
                    plannedMinutes > 0L ->
                        "${TimeFormatting.formatMinutesCompact(plannedMinutes)} planned left"
                    else -> "All $totalCount $noun complete!"
                }
                Text(
                    text = detail,
                    style = TextStyle(
                        color = secondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            } else {
                Text(
                    text = if (inlineControls) "Today • All clear" else "All clear today",
                    style = TextStyle(
                        color = primaryText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Text(
                    text = "Schedule work or tap + to add",
                    style = TextStyle(
                        color = secondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
        }
        if (inlineControls) {
            if (showInteractiveControls) {
                Spacer(modifier = GlanceModifier.width(6.dp))
                ExpressiveIconCircle(
                    iconRes = R.drawable.ic_widget_refresh,
                    contentDescription = "Refresh today's agenda",
                    onClick = actionRunCallback<RefreshWidgetAction>(),
                    backgroundColor = palette.iconButtonSurface,
                    iconColor = primaryText,
                    visualSize = 28.dp,
                    iconSize = 15.dp
                )
            }
            Spacer(modifier = GlanceModifier.width(5.dp))
            ExpressiveQuickAddButton(
                palette = palette,
                onClick = if (showInteractiveControls) actionStartActivityIntent(quickCaptureIntent) else null,
                size = 30.dp,
                cornerRadius = 10.dp
            )
        }
    }
}

@Composable
private fun TodayAgendaRow(
    item: WidgetFocusItemSnapshot,
    nowMillis: Long,
    is24Hour: Boolean,
    palette: ExpressiveWidgetPalette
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

    ExpressiveTaskPillRow(
        item = item,
        subline = subline,
        isOverdue = isOverdue,
        showCompleteRing = true,
        showPlayButton = true,
        palette = palette
    )
}
