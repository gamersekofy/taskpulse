package com.example.wear.tiles

import android.text.format.DateFormat
import androidx.wear.protolayout.ColorBuilders
import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material3.ButtonDefaults
import androidx.wear.protolayout.material3.MaterialScope
import androidx.wear.protolayout.material3.Typography
import androidx.wear.protolayout.material3.icon
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.material3.textEdgeButton
import androidx.wear.protolayout.modifiers.clickable
import androidx.wear.protolayout.types.LayoutColor
import androidx.wear.protolayout.types.LayoutString
import androidx.wear.protolayout.types.dp
import androidx.wear.tiles.Material3TileService
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkItem
import com.example.wear.R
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
        val is24Hour = DateFormat.is24HourFormat(applicationContext)
        val isLarge = deviceConfiguration.screenHeightDp >= 225f
        val entries = WatchSurfaceDataSelector.selectSchedulePreview(data, nowMillis = now, maxItems = 2)

        val openScheduleClickable = protoLayoutScope.clickable(
            pendingIntent = WatchSurfaceUpdater.launchAppPendingIntent(
                context = applicationContext,
                requestCode = 7300,
                openTab = 2
            ),
            id = "open_schedule"
        )

        val rowHeight = if (isLarge) 54f else 45f
        val rowGap = if (isLarge) 6f else 4f

        val layout = primaryLayout(
            titleSlot = {
                expressiveTileHeader(
                    iconResId = R.drawable.ic_tile_calendar,
                    resourceId = "ic_tile_calendar",
                    title = "Schedule",
                    isLarge = isLarge
                )
            },
            mainSlot = {
                if (entries.isEmpty()) {
                    expressiveEmptyPill(
                        clickable = openScheduleClickable,
                        title = "All clear",
                        subtitle = "No upcoming tasks",
                        height = if (isLarge) 64f else 54f
                    )
                } else {
                    val col = LayoutElementBuilders.Column.Builder()
                        .setWidth(DimensionBuilders.expand())
                    entries.forEachIndexed { index, entry ->
                        if (index > 0) {
                            col.addContent(
                                LayoutElementBuilders.Spacer.Builder()
                                    .setHeight(DimensionBuilders.dp(rowGap))
                                    .build()
                            )
                        }
                        val item = entry.item
                        val subtitle = if (item.scheduledStartMillis > 0L && item.scheduleHasTime) {
                            "${entry.dayLabel} • ${SharedTimeFormatting.formatTimeOnly(item.scheduledStartMillis, is24Hour)}"
                        } else {
                            entry.dayLabel
                        }
                        val metaColor = if (entry.isOverdueDay) colorScheme.error else colorScheme.onSurfaceVariant
                        val ringColor = tilePriorityRingColor(item, entry.isOverdueDay)
                        val itemClickable = protoLayoutScope.clickable(
                            pendingIntent = WatchSurfaceUpdater.launchAppPendingIntent(
                                context = applicationContext,
                                requestCode = 7310 + index,
                                openItemId = item.id
                            ),
                            id = "schedule_item_${item.id}"
                        )
                        col.addContent(
                            expressiveSchedulePill(
                                clickable = itemClickable,
                                ringColor = ringColor,
                                title = item.title,
                                subtitle = subtitle,
                                subtitleColor = metaColor,
                                height = rowHeight,
                                isLarge = isLarge
                            )
                        )
                    }
                    col.build()
                }
            },
            bottomSlot = {
                textEdgeButton(
                    onClick = openScheduleClickable,
                    colors = with(ButtonDefaults) { filledButtonColors() },
                    labelContent = {
                        text(
                            text = LayoutString("More"),
                            typography = Typography.LABEL_MEDIUM,
                            maxLines = 1
                        )
                    }
                )
            }
        )

        return TileBuilders.Tile.Builder()
            .setResourcesVersion(RESOURCES_VERSION)
            .setFreshnessIntervalMillis(900_000L)
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout))
            .build()
    }

    private fun MaterialScope.tilePriorityRingColor(
        item: SharedWorkItem,
        isOverdue: Boolean
    ): ColorBuilders.ColorProp = when {
        isOverdue -> colorScheme.error.prop
        item.priorityEnum() == WatchWorkPriority.HIGH -> colorScheme.error.prop
        item.priorityEnum() == WatchWorkPriority.MEDIUM -> colorScheme.primary.prop
        else -> colorScheme.primaryDim.prop
    }

    private companion object {
        const val RESOURCES_VERSION = "schedule_v2"
    }
}

internal fun MaterialScope.expressiveTileHeader(
    iconResId: Int,
    resourceId: String,
    title: String,
    isLarge: Boolean
): LayoutElementBuilders.LayoutElement {
    val badgeSize = if (isLarge) 24f else 20f
    val iconSize = if (isLarge) 14f else 12f
    val gap = if (isLarge) 3f else 2f

    return LayoutElementBuilders.Column.Builder()
        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
        .addContent(
            LayoutElementBuilders.Box.Builder()
                .setWidth(DimensionBuilders.dp(badgeSize))
                .setHeight(DimensionBuilders.dp(badgeSize))
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .setModifiers(
                    ModifiersBuilders.Modifiers.Builder()
                        .setBackground(
                            ModifiersBuilders.Background.Builder()
                                .setColor(colorScheme.primary.prop)
                                .setCorner(
                                    ModifiersBuilders.Corner.Builder()
                                        .setRadius(DimensionBuilders.dp(badgeSize / 2f))
                                        .build()
                                )
                                .build()
                        )
                        .build()
                )
                .addContent(
                    icon(
                        resource = WatchSurfaceUpdater.imageRes(iconResId),
                        protoLayoutResourceId = resourceId,
                        width = iconSize.dp,
                        height = iconSize.dp,
                        tintColor = colorScheme.onPrimary
                    )
                )
                .build()
        )
        .addContent(
            LayoutElementBuilders.Spacer.Builder()
                .setHeight(DimensionBuilders.dp(gap))
                .build()
        )
        .addContent(
            text(
                text = LayoutString(title),
                typography = Typography.TITLE_SMALL,
                color = colorScheme.onSurface,
                maxLines = 1
            )
        )
        .build()
}

private fun MaterialScope.expressiveSchedulePill(
    clickable: ModifiersBuilders.Clickable,
    ringColor: ColorBuilders.ColorProp,
    title: String,
    subtitle: String,
    subtitleColor: LayoutColor,
    height: Float,
    isLarge: Boolean
): LayoutElementBuilders.LayoutElement {
    val ringSize = if (isLarge) 22f else 18f
    val ringStroke = if (isLarge) 2.2f else 2f

    val textCol = LayoutElementBuilders.Column.Builder()
        .setWidth(DimensionBuilders.weight(1f))
        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_START)
        .addContent(
            text(
                text = LayoutString(title),
                typography = if (isLarge) Typography.LABEL_LARGE else Typography.LABEL_MEDIUM,
                color = colorScheme.onSurface,
                maxLines = 1
            )
        )
        .addContent(
            text(
                text = LayoutString(subtitle),
                typography = Typography.BODY_SMALL,
                color = subtitleColor,
                maxLines = 1
            )
        )
        .build()

    val row = LayoutElementBuilders.Row.Builder()
        .setWidth(DimensionBuilders.expand())
        .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
        .addContent(
            LayoutElementBuilders.Box.Builder()
                .setWidth(DimensionBuilders.dp(ringSize))
                .setHeight(DimensionBuilders.dp(ringSize))
                .setModifiers(
                    ModifiersBuilders.Modifiers.Builder()
                        .setBackground(
                            ModifiersBuilders.Background.Builder()
                                .setCorner(
                                    ModifiersBuilders.Corner.Builder()
                                        .setRadius(DimensionBuilders.dp(ringSize / 2f))
                                        .build()
                                )
                                .build()
                        )
                        .setBorder(
                            ModifiersBuilders.Border.Builder()
                                .setWidth(DimensionBuilders.dp(ringStroke))
                                .setColor(ringColor)
                                .build()
                        )
                        .build()
                )
                .build()
        )
        .addContent(
            LayoutElementBuilders.Spacer.Builder()
                .setWidth(DimensionBuilders.dp(if (isLarge) 10f else 8f))
                .build()
        )
        .addContent(textCol)
        .build()

    return LayoutElementBuilders.Box.Builder()
        .setWidth(DimensionBuilders.expand())
        .setHeight(DimensionBuilders.dp(height))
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
                                .setRadius(DimensionBuilders.dp(height / 2f))
                                .build()
                        )
                        .build()
                )
                .setPadding(
                    ModifiersBuilders.Padding.Builder()
                        .setStart(DimensionBuilders.dp(if (isLarge) 14f else 12f))
                        .setEnd(DimensionBuilders.dp(if (isLarge) 14f else 12f))
                        .build()
                )
                .build()
        )
        .addContent(row)
        .build()
}

private fun MaterialScope.expressiveEmptyPill(
    clickable: ModifiersBuilders.Clickable,
    title: String,
    subtitle: String,
    height: Float
): LayoutElementBuilders.LayoutElement {
    return LayoutElementBuilders.Box.Builder()
        .setWidth(DimensionBuilders.expand())
        .setHeight(DimensionBuilders.dp(height))
        .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
        .setModifiers(
            ModifiersBuilders.Modifiers.Builder()
                .setClickable(clickable)
                .setBackground(
                    ModifiersBuilders.Background.Builder()
                        .setColor(colorScheme.surfaceContainer.prop)
                        .setCorner(
                            ModifiersBuilders.Corner.Builder()
                                .setRadius(DimensionBuilders.dp(height / 2f))
                                .build()
                        )
                        .build()
                )
                .setPadding(
                    ModifiersBuilders.Padding.Builder()
                        .setStart(DimensionBuilders.dp(16f))
                        .setEnd(DimensionBuilders.dp(16f))
                        .build()
                )
                .build()
        )
        .addContent(
            LayoutElementBuilders.Column.Builder()
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                .addContent(
                    text(
                        text = LayoutString(title),
                        typography = Typography.LABEL_LARGE,
                        color = colorScheme.onSurface,
                        maxLines = 1
                    )
                )
                .addContent(
                    text(
                        text = LayoutString(subtitle),
                        typography = Typography.BODY_SMALL,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                )
                .build()
        )
        .build()
}
