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
import com.example.wear.WatchMainActivity
import com.example.wear.complications.FocusComplicationService
import com.example.wear.complications.NextDeadlineComplicationService
import com.example.wear.complications.TodayProgressComplicationService
import com.example.wear.data.WatchDashboardData
import com.example.wear.data.WatchWorkPriority
import com.example.wear.data.WatchWorkStatus
import com.example.wear.data.priorityEnum
import com.example.wear.data.statusEnum
import com.example.wear.tiles.DeadlineRadarTileService
import com.example.wear.tiles.FocusTileService
import com.example.wear.tiles.QuickCaptureTileService
import com.example.wear.tiles.TodayAgendaTileService

data class TodayAgendaSummary(
    val activeItem: SharedWorkItem?,
    val openTodayItems: List<SharedWorkItem>,
    val completedTodayCount: Int,
    val totalTodayCount: Int
) {
    val progressFraction: Float
        get() = if (totalTodayCount <= 0) 0f else (completedTodayCount.toFloat() / totalTodayCount.toFloat()).coerceIn(0f, 1f)
}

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
        val todayStart = SharedTimeFormatting.startOfDayOffsetMillis(0, nowMillis)
        val tomorrowStart = SharedTimeFormatting.startOfDayOffsetMillis(1, todayStart)

        val todayItems = data.workItems.filter { item ->
            val status = item.statusEnum()
            val isTodayWindow = (item.scheduledStartMillis in todayStart until tomorrowStart) ||
                (item.deadlineMillis in todayStart until tomorrowStart)
            when (status) {
                WatchWorkStatus.IN_PROGRESS, WatchWorkStatus.PAUSED -> true
                WatchWorkStatus.DONE -> isTodayWindow || (item.updatedAtMillis in todayStart until tomorrowStart)
                WatchWorkStatus.TODO -> isTodayWindow
            }
        }

        val completedCount = todayItems.count { it.statusEnum() == WatchWorkStatus.DONE }
        val openSorted = todayItems
            .filter { it.statusEnum() != WatchWorkStatus.DONE }
            .sortedWith(
                compareBy<SharedWorkItem> {
                    when (it.statusEnum()) {
                        WatchWorkStatus.IN_PROGRESS -> 0
                        WatchWorkStatus.PAUSED -> 1
                        else -> 2
                    }
                }.thenBy {
                    if (it.scheduledStartMillis > 0L) it.scheduledStartMillis else Long.MAX_VALUE
                }.thenBy {
                    if (it.deadlineMillis > 0L) it.deadlineMillis else Long.MAX_VALUE
                }
            )

        return TodayAgendaSummary(
            activeItem = data.activeRunningItem,
            openTodayItems = openSorted,
            completedTodayCount = completedCount,
            totalTodayCount = todayItems.size
        )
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
            updater.requestUpdate(FocusTileService::class.java)
            updater.requestUpdate(TodayAgendaTileService::class.java)
            updater.requestUpdate(DeadlineRadarTileService::class.java)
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
            if (openTab in 0..2) {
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
