package com.example.wear.tiles

import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material3.ButtonDefaults
import androidx.wear.protolayout.material3.CardDefaults
import androidx.wear.protolayout.material3.MaterialScope
import androidx.wear.protolayout.material3.Typography
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.material3.textButton
import androidx.wear.protolayout.material3.titleCard
import androidx.wear.protolayout.modifiers.clickable
import androidx.wear.protolayout.types.LayoutString
import androidx.wear.tiles.Material3TileService
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import com.example.shared.SharedTimeFormatting
import com.example.wear.data.WatchSyncCoordinator
import com.example.wear.surfaces.WatchSurfaceDataSelector
import com.example.wear.surfaces.WatchSurfaceUpdater

class TodayAgendaTileService : Material3TileService() {

    override suspend fun MaterialScope.tileResponse(
        requestParams: RequestBuilders.TileRequest
    ): TileBuilders.Tile {
        val data = WatchSyncCoordinator.getInstance(applicationContext).getFreshDashboardForSurface()
        val now = System.currentTimeMillis()
        val summary = WatchSurfaceDataSelector.selectTodayAgenda(data, now)

        val openScheduleClickable = protoLayoutScope.clickable(
            pendingIntent = WatchSurfaceUpdater.launchAppPendingIntent(
                context = applicationContext,
                requestCode = 7200,
                openTab = 2
            ),
            id = "open_schedule"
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
                val visibleItems = summary.openTodayItems.take(2)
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
                                    .setHeight(DimensionBuilders.dp(6f))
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
                        val timeText = when {
                            item.scheduledStartMillis > 0L && item.scheduleHasTime ->
                                SharedTimeFormatting.formatTimeOnly(item.scheduledStartMillis)
                            item.deadlineMillis > 0L ->
                                SharedTimeFormatting.formatDeadlineCountdown(item.deadlineMillis, now, false).label
                            else ->
                                "${item.effectiveWorkPeriods}×${item.effectiveWorkMinutes}m"
                        }
                        col.addContent(
                            titleCard(
                                onClick = itemClickable,
                                colors = with(CardDefaults) { filledTonalCardColors() },
                                title = {
                                    text(
                                        text = LayoutString(item.title),
                                        typography = Typography.LABEL_MEDIUM,
                                        color = colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                },
                                content = {
                                    text(
                                        text = LayoutString("${data.projectNameFor(item.projectId)} • $timeText"),
                                        typography = Typography.BODY_SMALL,
                                        color = colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            )
                        )
                    }
                    col.build()
                }
            },
            bottomSlot = {
                textButton(
                    onClick = openScheduleClickable,
                    width = DimensionBuilders.expand(),
                    colors = with(ButtonDefaults) { filledTonalButtonColors() },
                    labelContent = {
                        text(
                            text = LayoutString("Open Schedule"),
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
