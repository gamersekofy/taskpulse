package com.example.wear.surfaces

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkItem
import com.example.shared.SharedWorkspaceFilter
import com.example.shared.TodayProgressCalculator
import com.example.wear.WatchMainActivity
import com.example.wear.complications.FocusComplicationService
import com.example.wear.complications.NextDeadlineComplicationService
import com.example.wear.complications.TodayProgressComplicationService
import com.example.wear.data.WatchDashboardData
import com.example.wear.data.WatchWorkPriority
import com.example.wear.data.WatchWorkStatus
import com.example.wear.data.priorityEnum
import com.example.wear.data.statusEnum
import com.example.wear.tiles.QuickCaptureTileService
import com.example.wear.tiles.ScheduleTileService
import com.example.wear.tiles.TodayAgendaTileService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TodayAgendaSummary(
    val activeItem: SharedWorkItem?,
    val openTodayItems: List<SharedWorkItem>,
    val completedTodayCount: Int,
    val totalTodayCount: Int,
    val plannedMinutesLeft: Long = 0L
) {
    val progressFraction: Float
        get() = if (totalTodayCount <= 0) 0f else (completedTodayCount.toFloat() / totalTodayCount.toFloat()).coerceIn(0f, 1f)
}

data class SchedulePreviewEntry(
    val item: SharedWorkItem,
    val dayLabel: String,
    val isOverdueDay: Boolean
)

object WatchSurfaceDataSelector {

    fun selectFocusTarget(data: WatchDashboardData): SharedWorkItem? {
        data.activeRunningItem?.let { return it }
        data.pausedItem?.let { return it }
        return data.workItems
            .filter { it.statusEnum() != WatchWorkStatus.DONE }
            .sortedWith(
                compareBy<SharedWorkItem> {
                    when (it.priorityEnum()) {
                        WatchWorkPriority.HIGH -> 0
                        WatchWorkPriority.MEDIUM -> 1
                        WatchWorkPriority.LOW -> 2
                    }
                }.thenBy { if (it.deadlineMillis > 0L) it.deadlineMillis else Long.MAX_VALUE }
            )
            .firstOrNull()
    }

    fun selectTodayAgenda(data: WatchDashboardData, nowMillis: Long): TodayAgendaSummary {
        val progress = TodayProgressCalculator.compute(
            workItems = data.workItems,
            nowMillis = nowMillis
        )
        val agenda = SharedWorkspaceFilter.buildTodayAgenda(
            activeWorkItems = data.workItems,
            nowMillis = nowMillis
        )
        val openTodayItems = if (data.hideOverdueInToday) {
            agenda.todayItems
        } else {
            agenda.overdueItems + agenda.todayItems
        }

        return TodayAgendaSummary(
            activeItem = data.activeRunningItem,
            openTodayItems = openTodayItems,
            completedTodayCount = progress.doneCount,
            totalTodayCount = progress.totalCount,
            plannedMinutesLeft = progress.plannedMinutesLeft
        )
    }

    fun selectSchedulePreview(
        data: WatchDashboardData,
        nowMillis: Long = System.currentTimeMillis(),
        maxItems: Int = 3
    ): List<SchedulePreviewEntry> {
        if (maxItems <= 0) return emptyList()
        val timeline = SharedWorkspaceFilter.buildContinuousScheduleTimeline(
            activeWorkItems = data.workItems,
            nowMillis = nowMillis,
            horizonDays = 60,
            keepOverdueOnOriginalDate = data.keepOverdueOnOriginalDate
        )
        val result = ArrayList<SchedulePreviewEntry>(maxItems)
        val dateFormat = SimpleDateFormat("MMM d", Locale.getDefault())

        for (day in timeline.days) {
            if (day.items.isEmpty()) continue
            val dayLabel = when (day.dayOffset) {
                -1 -> "Yesterday"
                0 -> "Today"
                1 -> "Tomorrow"
                else -> dateFormat.format(Date(day.dayStartMillis))
            }
            for (item in day.items) {
                result += SchedulePreviewEntry(
                    item = item,
                    dayLabel = dayLabel,
                    isOverdueDay = day.dayOffset < 0 || SharedWorkspaceFilter.isWorkItemOverdue(item, nowMillis)
                )
                if (result.size >= maxItems) return result
            }
        }

        for (item in timeline.beyondHorizonItems) {
            result += SchedulePreviewEntry(
                item = item,
                dayLabel = "Later",
                isOverdueDay = false
            )
            if (result.size >= maxItems) return result
        }

        for (item in timeline.unscheduledBacklog) {
            result += SchedulePreviewEntry(
                item = item,
                dayLabel = "Anytime",
                isOverdueDay = false
            )
            if (result.size >= maxItems) return result
        }

        return result
    }

    fun selectDeadlineRadar(data: WatchDashboardData, maxItems: Int = 3): List<SharedWorkItem> {
        return data.workItems
            .filter { it.statusEnum() != WatchWorkStatus.DONE && it.deadlineMillis > 0L }
            .sortedBy { it.deadlineMillis }
            .take(maxItems)
    }
}

object WatchSurfaceUpdater {
    const val ACTION_QUICK_CAPTURE = "com.example.wear.action.QUICK_CAPTURE"
    const val ACTION_NEW_WORK_ITEM = "com.example.wear.action.NEW_WORK_ITEM"
    const val EXTRA_OPEN_ITEM_ID = "open_item_id"
    const val EXTRA_OPEN_TAB = "open_tab"

    fun requestAllUpdates(context: Context) {
        val appContext = context.applicationContext
        runCatching {
            val updater = TileService.getUpdater(appContext)
            updater.requestUpdate(TodayAgendaTileService::class.java)
            updater.requestUpdate(ScheduleTileService::class.java)
            updater.requestUpdate(QuickCaptureTileService::class.java)
        }
        val complicationClasses = listOf(
            FocusComplicationService::class.java,
            TodayProgressComplicationService::class.java,
            NextDeadlineComplicationService::class.java
        )
        for (cls in complicationClasses) {
            runCatching {
                ComplicationDataSourceUpdateRequester
                    .create(appContext, ComponentName(appContext, cls))
                    .requestUpdateAll()
            }
        }
    }

    fun launchAppPendingIntent(
        context: Context,
        requestCode: Int,
        action: String? = null,
        openItemId: String? = null,
        openTab: Int = -1
    ): PendingIntent {
        val intent = Intent(context, WatchMainActivity::class.java).apply {
            this.action = action
            if (!openItemId.isNullOrBlank()) {
                putExtra(EXTRA_OPEN_ITEM_ID, openItemId)
            }
            if (openTab in 0..4) {
                putExtra(EXTRA_OPEN_TAB, openTab)
            }
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun imageRes(resId: Int): ResourceBuilders.ImageResource {
        return ResourceBuilders.ImageResource.Builder()
            .setAndroidResourceByResId(
                ResourceBuilders.AndroidImageResourceByResId.Builder()
                    .setResourceId(resId)
                    .build()
            )
            .build()
    }
}
