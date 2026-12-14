package com.example.wear.tiles

import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material3.ButtonDefaults
import androidx.wear.protolayout.material3.MaterialScope
import androidx.wear.protolayout.material3.Typography
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.material3.textButton
import androidx.wear.protolayout.modifiers.clickable
import androidx.wear.protolayout.types.LayoutString
import androidx.wear.tiles.Material3TileService
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkspaceFilter
import com.example.wear.data.WatchSyncCoordinator
import com.example.wear.data.WatchWorkPriority
import com.example.wear.data.priorityEnum
import com.example.wear.surfaces.WatchSurfaceDataSelector
import com.example.wear.surfaces.WatchSurfaceUpdater

class TodayAgendaTileService : Material3TileService() {

    override suspend fun MaterialScope.tileResponse(
        requestParams: RequestBuilders.TileRequest
    ): TileBuilders.Tile {
        val data = WatchSyncCoordinator.getInstance(applicationContext).getFreshDashboardForSurface()
        val now = System.currentTimeMillis()
        val summary = WatchSurfaceDataSelector.selectTodayAgenda(data, now)

        val openTodayClickable = protoLayoutScope.clickable(
            pendingIntent = WatchSurfaceUpdater.launchAppPendingIntent(
                context = applicationContext,
                requestCode = 7200,
                openTab = 1
            ),
            id = "open_today"
        )

        val layout = primaryLayout(
            titleSlot = {
                val pct = (summary.progressFraction * 100f).toInt()
                val header = if (summary.totalTodayCount > 0) {
                    "Today • ${summary.completedTodayCount}/${summary.totalTodayCount} ($pct%)"
                } else {
                    "Today's Plan"
                }
                text(
                    text = LayoutString(header),
                    typography = Typography.TITLE_SMALL,
                    color = colorScheme.primary,
                    maxLines = 1
                )
            },
            mainSlot = {
                val visibleItems = summary.openTodayItems.take(3)
                if (visibleItems.isEmpty()) {
                    text(
                        text = LayoutString(
                            if (summary.totalTodayCount > 0) "All today's tasks complete!"
                            else "Nothing scheduled for today"
                        ),
                        typography = Typography.BODY_MEDIUM,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                } else {
                    val col = LayoutElementBuilders.Column.Builder()
                        .setWidth(DimensionBuilders.expand())
                    visibleItems.forEachIndexed { index, item ->
                        if (index > 0) {
                            col.addContent(
                                LayoutElementBuilders.Spacer.Builder()
                                    .setHeight(DimensionBuilders.dp(3f))
                                    .build()
                            )
                        }
                        val itemClickable = protoLayoutScope.clickable(
                            pendingIntent = WatchSurfaceUpdater.launchAppPendingIntent(
                                context = applicationContext,
                                requestCode = 7210 + index,
                                openItemId = item.id
                            ),
                            id = "today_item_${item.id}"
                        )
                        val isOverdue = SharedWorkspaceFilter.isWorkItemOverdue(item, now)
                        val timeText = when {
                            isOverdue -> "Overdue"
                            item.scheduledStartMillis > 0L && item.scheduleHasTime ->
                                SharedTimeFormatting.formatTimeOnly(item.scheduledStartMillis)
                            item.deadlineMillis > 0L ->
                                SharedTimeFormatting.formatDeadlineCountdown(item.deadlineMillis, now, false).label
                            else ->
                                "${item.effectiveWorkPeriods}×${item.effectiveWorkMinutes}m"
                        }
                        val trailingColor = if (isOverdue) colorScheme.error else colorScheme.onSurfaceVariant
                        val dotColor = when {
                            isOverdue -> colorScheme.error.prop
                            item.priorityEnum() == WatchWorkPriority.HIGH -> colorScheme.error.prop
                            item.priorityEnum() == WatchWorkPriority.MEDIUM -> colorScheme.primary.prop
                            else -> colorScheme.secondary.prop
                        }
                        col.addContent(
                            compactSingleLineRow(
                                clickable = itemClickable,
                                dotColor = dotColor,
                                title = item.title,
                                trailingLabel = timeText,
                                trailingColor = trailingColor
                            )
                        )
                    }
                    col.build()
                }
            },
            bottomSlot = {
                textButton(
                    onClick = openTodayClickable,
                    width = DimensionBuilders.expand(),
                    colors = with(ButtonDefaults) { filledTonalButtonColors() },
                    labelContent = {
                        text(
                            text = LayoutString("Open Today"),
                            typography = Typography.LABEL_MEDIUM,
                            maxLines = 1
                        )
                    }
                )
            }
        )

        return TileBuilders.Tile.Builder()
            .setResourcesVersion("today_${now / 60_000L}")
            .setFreshnessIntervalMillis(900_000L)
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout))
            .build()
    }
}
