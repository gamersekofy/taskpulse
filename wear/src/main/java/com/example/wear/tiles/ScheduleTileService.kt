package com.example.wear.tiles

import androidx.wear.protolayout.ColorBuilders
import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material3.ButtonDefaults
import androidx.wear.protolayout.material3.MaterialScope
import androidx.wear.protolayout.material3.Typography
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.material3.textButton
import androidx.wear.protolayout.modifiers.clickable
import androidx.wear.protolayout.types.LayoutColor
import androidx.wear.protolayout.types.LayoutString
import androidx.wear.tiles.Material3TileService
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkItem
import com.example.wear.data.WatchSyncCoordinator
import com.example.wear.data.WatchWorkPriority
import com.example.wear.data.priorityEnum
import com.example.wear.surfaces.WatchSurfaceDataSelector
import com.example.wear.surfaces.WatchSurfaceUpdater

class ScheduleTileService : Material3TileService() {

    override suspend fun MaterialScope.tileResponse(
        requestParams: RequestBuilders.TileRequest
    ): TileBuilders.Tile {
        val data = WatchSyncCoordinator.getInstance(applicationContext).getFreshDashboardForSurface()
        val now = System.currentTimeMillis()
        val entries = WatchSurfaceDataSelector.selectSchedulePreview(data, nowMillis = now, maxItems = 3)

        val openScheduleClickable = protoLayoutScope.clickable(
            pendingIntent = WatchSurfaceUpdater.launchAppPendingIntent(
                context = applicationContext,
                requestCode = 7300,
                openTab = 2
            ),
            id = "open_schedule"
        )

        val layout = primaryLayout(
            titleSlot = {
                text(
                    text = LayoutString("Schedule"),
                    typography = Typography.TITLE_SMALL,
                    color = colorScheme.primary,
                    maxLines = 1
                )
            },
            mainSlot = {
                if (entries.isEmpty()) {
                    text(
                        text = LayoutString("No upcoming items"),
                        typography = Typography.BODY_MEDIUM,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                } else {
                    val col = LayoutElementBuilders.Column.Builder()
                        .setWidth(DimensionBuilders.expand())
                    entries.forEachIndexed { index, entry ->
                        if (index > 0) {
                            col.addContent(
                                LayoutElementBuilders.Spacer.Builder()
                                    .setHeight(DimensionBuilders.dp(3f))
                                    .build()
                            )
                        }
                        val item = entry.item
                        val timeSuffix = if (item.scheduledStartMillis > 0L && item.scheduleHasTime) {
                            "${entry.dayLabel} ${SharedTimeFormatting.formatTimeOnly(item.scheduledStartMillis)}"
                        } else {
                            entry.dayLabel
                        }
                        val metaColor = if (entry.isOverdueDay) colorScheme.error else colorScheme.onSurfaceVariant
                        val dotColor = tilePriorityDotColor(item, entry.isOverdueDay)
                        val itemClickable = protoLayoutScope.clickable(
                            pendingIntent = WatchSurfaceUpdater.launchAppPendingIntent(
                                context = applicationContext,
                                requestCode = 7310 + index,
                                openItemId = item.id
                            ),
                            id = "schedule_item_${item.id}"
                        )
                        col.addContent(
                            compactSingleLineRow(
                                clickable = itemClickable,
                                dotColor = dotColor,
                                title = item.title,
                                trailingLabel = timeSuffix,
                                trailingColor = metaColor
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
            .setResourcesVersion("schedule_${now / 60_000L}")
            .setFreshnessIntervalMillis(900_000L)
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout))
            .build()
    }

    private fun MaterialScope.tilePriorityDotColor(
        item: SharedWorkItem,
        isOverdue: Boolean
    ): ColorBuilders.ColorProp = when {
        isOverdue -> colorScheme.error.prop
        item.priorityEnum() == WatchWorkPriority.HIGH -> colorScheme.error.prop
        item.priorityEnum() == WatchWorkPriority.MEDIUM -> colorScheme.primary.prop
        else -> colorScheme.secondary.prop
    }
}

internal fun MaterialScope.compactSingleLineRow(
    clickable: ModifiersBuilders.Clickable,
    dotColor: ColorBuilders.ColorProp,
    title: String,
    trailingLabel: String,
    trailingColor: LayoutColor
): LayoutElementBuilders.LayoutElement {
    val weightedTitleWidth = DimensionBuilders.weight(1f)

    val row = LayoutElementBuilders.Row.Builder()
        .setWidth(DimensionBuilders.expand())
        .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
        .addContent(
            LayoutElementBuilders.Box.Builder()
                .setWidth(DimensionBuilders.dp(6f))
                .setHeight(DimensionBuilders.dp(6f))
                .setModifiers(
                    ModifiersBuilders.Modifiers.Builder()
                        .setBackground(
                            ModifiersBuilders.Background.Builder()
                                .setColor(dotColor)
                                .setCorner(
                                    ModifiersBuilders.Corner.Builder()
                                        .setRadius(DimensionBuilders.dp(3f))
                                        .build()
                                )
                                .build()
                        )
                        .build()
                )
                .build()
        )
        .addContent(
            LayoutElementBuilders.Spacer.Builder()
                .setWidth(DimensionBuilders.dp(6f))
                .build()
        )
        .addContent(
            LayoutElementBuilders.Box.Builder()
                .setWidth(weightedTitleWidth)
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_START)
                .addContent(
                    text(
                        text = LayoutString(title),
                        typography = Typography.LABEL_MEDIUM,
                        color = colorScheme.onSurface,
                        maxLines = 1
                    )
                )
                .build()
        )
        .addContent(
            LayoutElementBuilders.Spacer.Builder()
                .setWidth(DimensionBuilders.dp(6f))
                .build()
        )
        .addContent(
            text(
                text = LayoutString(trailingLabel),
                typography = Typography.BODY_SMALL,
                color = trailingColor,
                maxLines = 1
            )
        )
        .build()

    return LayoutElementBuilders.Box.Builder()
        .setWidth(DimensionBuilders.expand())
        .setHeight(DimensionBuilders.dp(30f))
        .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_START)
        .setModifiers(
            ModifiersBuilders.Modifiers.Builder()
                .setClickable(clickable)
                .setBackground(
                    ModifiersBuilders.Background.Builder()
                        .setColor(colorScheme.surfaceContainer.prop)
                        .setCorner(
                            ModifiersBuilders.Corner.Builder()
                                .setRadius(DimensionBuilders.dp(15f))
                                .build()
                        )
                        .build()
                )
                .setPadding(
                    ModifiersBuilders.Padding.Builder()
                        .setStart(DimensionBuilders.dp(10f))
                        .setEnd(DimensionBuilders.dp(10f))
                        .setTop(DimensionBuilders.dp(2f))
                        .setBottom(DimensionBuilders.dp(2f))
                        .build()
                )
                .build()
        )
        .addContent(row)
        .build()
}
