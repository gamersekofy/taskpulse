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
import com.example.shared.SharedDeadlineUrgency
import com.example.shared.SharedTimeFormatting
import com.example.wear.data.WatchSyncCoordinator
import com.example.wear.surfaces.WatchSurfaceDataSelector
import com.example.wear.surfaces.WatchSurfaceUpdater

class DeadlineRadarTileService : Material3TileService() {

    override suspend fun MaterialScope.tileResponse(
        requestParams: RequestBuilders.TileRequest
    ): TileBuilders.Tile {
        val data = WatchSyncCoordinator.getInstance(applicationContext).getFreshDashboardForSurface()
        val now = System.currentTimeMillis()
        val radar = WatchSurfaceDataSelector.selectDeadlineRadar(data, maxItems = 2)

        val openHomeClickable = protoLayoutScope.clickable(
            pendingIntent = WatchSurfaceUpdater.launchAppPendingIntent(
                context = applicationContext,
                requestCode = 7300,
                openTab = 0
            ),
            id = "open_radar"
        )

        val layout = primaryLayout(
            titleSlot = {
                text(
                    text = LayoutString("Deadline Radar"),
                    typography = Typography.TITLE_SMALL,
                    color = colorScheme.primary,
                    maxLines = 1
                )
            },
            mainSlot = {
                if (radar.isEmpty()) {
                    text(
                        text = LayoutString("No upcoming deadlines"),
                        typography = Typography.BODY_MEDIUM,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                } else {
                    val col = LayoutElementBuilders.Column.Builder()
                        .setWidth(DimensionBuilders.expand())
                    radar.forEachIndexed { index, item ->
                        if (index > 0) {
                            col.addContent(
                                LayoutElementBuilders.Spacer.Builder()
                                    .setHeight(DimensionBuilders.dp(6f))
                                    .build()
                            )
                        }
                        val info = SharedTimeFormatting.formatDeadlineCountdown(item.deadlineMillis, now, false)
                        val urgencyColor = when (info.urgency) {
                            SharedDeadlineUrgency.OVERDUE, SharedDeadlineUrgency.CRITICAL -> colorScheme.error
                            SharedDeadlineUrgency.SOON -> colorScheme.secondary
                            else -> colorScheme.onSurfaceVariant
                        }
                        val itemClickable = protoLayoutScope.clickable(
                            pendingIntent = WatchSurfaceUpdater.launchAppPendingIntent(
                                context = applicationContext,
                                requestCode = 7310 + index,
                                openItemId = item.id
                            ),
                            id = "deadline_item_${item.id}"
                        )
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
                                        text = LayoutString("${info.label} • ${data.projectNameFor(item.projectId)}"),
                                        typography = Typography.BODY_SMALL,
                                        color = urgencyColor,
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
                    onClick = openHomeClickable,
                    width = DimensionBuilders.expand(),
                    colors = with(ButtonDefaults) { filledTonalButtonColors() },
                    labelContent = {
                        text(
                            text = LayoutString("View All"),
                            typography = Typography.LABEL_MEDIUM,
                            maxLines = 1
                        )
                    }
                )
            }
        )

        return TileBuilders.Tile.Builder()
            .setResourcesVersion("deadlines_${now / 60_000L}")
            .setFreshnessIntervalMillis(900_000L)
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout))
            .build()
    }
}
