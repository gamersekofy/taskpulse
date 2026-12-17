package com.example.wear.tiles

import androidx.wear.protolayout.ColorBuilders
import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material3.ButtonDefaults
import androidx.wear.protolayout.material3.MaterialScope
import androidx.wear.protolayout.material3.PrimaryLayoutMargins
import androidx.wear.protolayout.material3.Typography
import androidx.wear.protolayout.material3.icon
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.material3.textEdgeButton
import androidx.wear.protolayout.modifiers.clickable
import androidx.wear.protolayout.types.LayoutString
import androidx.wear.protolayout.types.dp
import androidx.wear.tiles.Material3TileService
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import com.example.shared.SharedTimeFormatting
import com.example.wear.R
import com.example.wear.data.WatchSyncCoordinator
import com.example.wear.surfaces.TodayAgendaSummary
import com.example.wear.surfaces.WatchSurfaceDataSelector
import com.example.wear.surfaces.WatchSurfaceUpdater

class TodayAgendaTileService : Material3TileService() {

    override suspend fun MaterialScope.tileResponse(
        requestParams: RequestBuilders.TileRequest
    ): TileBuilders.Tile {
        val data = WatchSyncCoordinator.getInstance(applicationContext).getFreshDashboardForSurface()
        val now = System.currentTimeMillis()
        val isLarge = deviceConfiguration.screenHeightDp >= 225f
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
                text(
                    text = LayoutString("Today"),
                    typography = Typography.TITLE_SMALL,
                    color = colorScheme.onSurface,
                    maxLines = 1
                )
            },
            mainSlot = {
                todayProgressHeroCard(
                    clickable = openTodayClickable,
                    summary = summary,
                    isLarge = isLarge
                )
            },
            bottomSlot = {
                textEdgeButton(
                    onClick = openTodayClickable,
                    colors = with(ButtonDefaults) { filledTonalButtonColors() },
                    labelContent = {
                        text(
                            text = LayoutString("Open"),
                            typography = Typography.LABEL_MEDIUM,
                            maxLines = 1
                        )
                    }
                )
            },
            margins = PrimaryLayoutMargins.MIN_PRIMARY_LAYOUT_MARGIN
        )

        return TileBuilders.Tile.Builder()
            .setResourcesVersion(RESOURCES_VERSION)
            .setFreshnessIntervalMillis(900_000L)
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout))
            .build()
    }

    private fun MaterialScope.todayProgressHeroCard(
        clickable: ModifiersBuilders.Clickable,
        summary: TodayAgendaSummary,
        isLarge: Boolean
    ): LayoutElementBuilders.LayoutElement {
        val hasTasks = summary.totalTodayCount > 0
        val cardHeight = if (isLarge) 120f else 100f
        val arcSize = if (isLarge) 80f else 66f
        val arcThickness = if (isLarge) 8f else 7f
        val centerCircleSize = if (isLarge) 36f else 28f
        val checkIconSize = if (isLarge) 18f else 15f

        val containerColor = if (hasTasks) colorScheme.primaryContainer.prop else colorScheme.surfaceContainer.prop
        val primaryTextColor = if (hasTasks) colorScheme.onPrimaryContainer else colorScheme.onSurface
        val secondaryTextColor = if (hasTasks) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant
        val trackBaseArgb = if (hasTasks) colorScheme.onPrimaryContainer.prop.argb else colorScheme.onSurfaceVariant.prop.argb
        val trackColor = ColorBuilders.argb((trackBaseArgb and 0x00FFFFFF) or 0x3D000000)

        val arcBox = LayoutElementBuilders.Box.Builder()
            .setWidth(DimensionBuilders.dp(arcSize))
            .setHeight(DimensionBuilders.dp(arcSize))
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .addContent(
                LayoutElementBuilders.Arc.Builder()
                    .setAnchorAngle(DimensionBuilders.degrees(0f))
                    .setAnchorType(LayoutElementBuilders.ARC_ANCHOR_CENTER)
                    .addContent(
                        LayoutElementBuilders.ArcLine.Builder()
                            .setLength(DimensionBuilders.degrees(ARC_SWEEP_DEGREES))
                            .setThickness(DimensionBuilders.dp(arcThickness))
                            .setColor(trackColor)
                            .setStrokeCap(
                                LayoutElementBuilders.StrokeCapProp.Builder()
                                    .setValue(LayoutElementBuilders.STROKE_CAP_ROUND)
                                    .build()
                            )
                            .build()
                    )
                    .build()
            )

        if (summary.progressFraction > 0f) {
            val sweep = (ARC_SWEEP_DEGREES * summary.progressFraction).coerceIn(14f, ARC_SWEEP_DEGREES)
            arcBox.addContent(
                LayoutElementBuilders.Arc.Builder()
                    .setAnchorAngle(DimensionBuilders.degrees(-ARC_SWEEP_DEGREES / 2f))
                    .setAnchorType(LayoutElementBuilders.ARC_ANCHOR_START)
                    .addContent(
                        LayoutElementBuilders.ArcLine.Builder()
                            .setLength(DimensionBuilders.degrees(sweep))
                            .setThickness(DimensionBuilders.dp(arcThickness))
                            .setColor(colorScheme.primary.prop)
                            .setStrokeCap(
                                LayoutElementBuilders.StrokeCapProp.Builder()
                                    .setValue(LayoutElementBuilders.STROKE_CAP_ROUND)
                                    .build()
                            )
                            .build()
                    )
                    .build()
            )
        }

        arcBox.addContent(
            LayoutElementBuilders.Box.Builder()
                .setWidth(DimensionBuilders.dp(centerCircleSize))
                .setHeight(DimensionBuilders.dp(centerCircleSize))
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .setModifiers(
                    ModifiersBuilders.Modifiers.Builder()
                        .setBackground(
                            ModifiersBuilders.Background.Builder()
                                .setColor(colorScheme.primary.prop)
                                .setCorner(
                                    ModifiersBuilders.Corner.Builder()
                                        .setRadius(DimensionBuilders.dp(centerCircleSize / 2f))
                                        .build()
                                )
                                .build()
                        )
                        .build()
                )
                .addContent(
                    icon(
                        resource = WatchSurfaceUpdater.imageRes(R.drawable.ic_tile_check),
                        protoLayoutResourceId = "ic_tile_check",
                        width = checkIconSize.dp,
                        height = checkIconSize.dp,
                        tintColor = colorScheme.onPrimary
                    )
                )
                .build()
        )

        val statsCol = LayoutElementBuilders.Column.Builder()
            .setWidth(DimensionBuilders.weight(1f))
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_START)

        if (hasTasks) {
            val noun = if (summary.totalTodayCount == 1) "task" else "tasks"
            statsCol.addContent(
                text(
                    text = LayoutString("${summary.completedTodayCount}"),
                    typography = if (isLarge) Typography.DISPLAY_MEDIUM else Typography.DISPLAY_SMALL,
                    color = primaryTextColor,
                    maxLines = 1
                )
            )
            statsCol.addContent(
                text(
                    text = LayoutString("of ${summary.totalTodayCount} $noun"),
                    typography = if (isLarge) Typography.BODY_MEDIUM else Typography.BODY_SMALL,
                    color = secondaryTextColor,
                    maxLines = 1
                )
            )
            if (summary.plannedMinutesLeft > 0L) {
                statsCol.addContent(
                    text(
                        text = LayoutString("${SharedTimeFormatting.formatMinutesCompact(summary.plannedMinutesLeft)} left"),
                        typography = Typography.BODY_SMALL,
                        color = secondaryTextColor,
                        maxLines = 1
                    )
                )
            }
        } else {
            statsCol.addContent(
                text(
                    text = LayoutString("All clear"),
                    typography = Typography.TITLE_MEDIUM,
                    color = primaryTextColor,
                    maxLines = 1
                )
            )
            statsCol.addContent(
                text(
                    text = LayoutString("Nothing due"),
                    typography = Typography.BODY_SMALL,
                    color = secondaryTextColor,
                    maxLines = 1
                )
            )
        }

        val row = LayoutElementBuilders.Row.Builder()
            .setWidth(DimensionBuilders.expand())
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .addContent(arcBox.build())
            .addContent(
                LayoutElementBuilders.Spacer.Builder()
                    .setWidth(DimensionBuilders.dp(if (isLarge) 14f else 11f))
                    .build()
            )
            .addContent(statsCol.build())
            .build()

        return LayoutElementBuilders.Box.Builder()
            .setWidth(DimensionBuilders.expand())
            .setHeight(DimensionBuilders.dp(cardHeight))
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_START)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setClickable(clickable)
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(containerColor)
                            .setCorner(
                                ModifiersBuilders.Corner.Builder()
                                    .setRadius(DimensionBuilders.dp(cardHeight / 2f))
                                    .build()
                            )
                            .build()
                    )
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setStart(DimensionBuilders.dp(if (isLarge) 18f else 14f))
                            .setEnd(DimensionBuilders.dp(if (isLarge) 18f else 14f))
                            .build()
                    )
                    .build()
            )
            .addContent(row)
            .build()
    }

    private companion object {
        const val RESOURCES_VERSION = "today_v5"
        const val ARC_SWEEP_DEGREES = 270f
    }
}
