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
import com.example.shared.SharedDeadlineUrgency
import com.example.ui.TimeFormatting

class DeadlineRadarWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DeadlineRadarGlanceWidget()
}

class DeadlineRadarGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(RESPONSIVE_BUCKETS)
    override val previewSizeMode: PreviewSizeMode = SizeMode.Responsive(RESPONSIVE_BUCKETS)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initialState = WidgetSnapshotStore.readState(context)
        provideContent {
            val state by WidgetSnapshotStore.observeState(context).collectAsState(initial = initialState)
            GlanceTheme(colors = TaskPulseWidgetColors.activeThemeColors()) {
                DeadlineRadarWidgetRoot(state = state, isPreview = false)
            }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val now = System.currentTimeMillis()
        val items = listOf(
            WidgetFocusItemSnapshot(
                id = "deadline_preview_1",
                title = "Project Presentation",
                projectName = "Math Class",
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
                deadlineMillis = now + 7_200_000L,
                overallFraction = 0f,
                totalMinutes = 55L,
                hasNextSlot = true
            ),
            WidgetFocusItemSnapshot(
                id = "deadline_preview_2",
                title = "Problem Set #7",
                projectName = "CS 310",
                projectColorKey = ProjectColor.INDIGO.name,
                status = WorkStatus.TODO.name,
                phase = PomodoroPhase.WORK.name,
                currentPeriodIndex = 1L,
                totalWorkPeriods = 3L,
                totalBreakCount = 2L,
                phaseDurationSeconds = 1500L,
                phaseElapsedSeconds = 0L,
                elapsedSeconds = 0L,
                sessionStartedAtMillis = 0L,
                deadlineMillis = now + 172_800_000L,
                overallFraction = 0f,
                totalMinutes = 85L,
                hasNextSlot = true
            )
        )
        val previewState = TaskPulseWidgetState(
            isSignedIn = true,
            urgentDeadlineItems = items,
            updatedAtMillis = now
        )
        provideContent {
            GlanceTheme(colors = TaskPulseWidgetColors.activeThemeColors()) {
                DeadlineRadarWidgetRoot(
                    state = previewState,
                    isPreview = true,
                    previewWidgetCategory = widgetCategory
                )
            }
        }
    }

    companion object {
        private val MEDIUM_SIZE = DpSize(220.dp, 140.dp)
        private val LARGE_SIZE = DpSize(260.dp, 220.dp)
        private val RESPONSIVE_BUCKETS = setOf(
            WidgetLockOptionsParser.TINY_LOCK_SIZE,
            WidgetLockOptionsParser.SMALL_LOCK_SIZE,
            MEDIUM_SIZE,
            LARGE_SIZE
        )
    }
}

@Composable
private fun DeadlineRadarWidgetRoot(
    state: TaskPulseWidgetState,
    isPreview: Boolean,
    previewWidgetCategory: Int? = null
) {
    val surfaceConfig = rememberWidgetSurfaceConfig(previewWidgetCategory)
    if (surfaceConfig.bucket != WidgetLayoutBucket.HOME_REGULAR) {
        DeadlinesLockWidgetContent(
            state = state,
            config = surfaceConfig
        )
        return
    }

    val size = LocalSize.current
    val isCompact = size.width < 220.dp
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
                subtitle = "Sign in to monitor upcoming & overdue deadlines"
            )
            return@Box
        }

        Column(modifier = GlanceModifier.fillMaxSize()) {
            WidgetBrandRow(
                title = "Deadline Radar",
                trailingChip = if (state.urgentDeadlineItems.isNotEmpty()) {
                    "${state.urgentDeadlineItems.size} due soon"
                } else {
                    "Clear"
                },
                showRefresh = !isPreview,
                iconRes = R.drawable.ic_widget_calendar
            )

            Spacer(modifier = GlanceModifier.height(8.dp))
            if (state.urgentDeadlineItems.isEmpty()) {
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
                        text = "No active deadlines — tap to add a task",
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
                        items = state.urgentDeadlineItems,
                        itemId = { item -> item.id.hashCode().toLong() }
                    ) { item ->
                        DeadlineRadarRow(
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
private fun DeadlineRadarRow(
    item: WidgetFocusItemSnapshot,
    nowMillis: Long,
    is24Hour: Boolean
) {
    val countdown = TimeFormatting.formatDeadlineCountdown(
        deadlineMillis = item.deadlineMillis,
        nowMillis = nowMillis,
        isDone = false,
        is24Hour = is24Hour
    )
    val isUrgent = countdown.urgency == SharedDeadlineUrgency.OVERDUE ||
        countdown.urgency == SharedDeadlineUrgency.CRITICAL

    val rowBg = if (isUrgent) GlanceTheme.colors.errorContainer else GlanceTheme.colors.secondaryContainer
    val titleColor = if (isUrgent) GlanceTheme.colors.onErrorContainer else GlanceTheme.colors.onSecondaryContainer
    val subColor = if (isUrgent) GlanceTheme.colors.error else GlanceTheme.colors.onSurfaceVariant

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
                    text = "${item.projectName} • ${countdown.label}",
                    style = TextStyle(
                        color = subColor,
                        fontSize = 11.sp,
                        fontWeight = if (isUrgent) FontWeight.Bold else FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
            Spacer(modifier = GlanceModifier.width(8.dp))
            WidgetCircleIconButton(
                iconRes = if (item.isRunning) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                contentDescription = if (item.isRunning) "Pause ${item.title}" else "Focus ${item.title}",
                onClick = actionRunCallback<StartOrPauseWidgetAction>(
                    actionParametersOf(KEY_WIDGET_ITEM_ID to item.id)
                ),
                backgroundColor = if (isUrgent) GlanceTheme.colors.error else GlanceTheme.colors.primaryContainer,
                iconColor = if (isUrgent) GlanceTheme.colors.onError else GlanceTheme.colors.onPrimaryContainer,
                visualSize = 30.dp
            )
        }
        Spacer(modifier = GlanceModifier.height(6.dp))
    }
}
