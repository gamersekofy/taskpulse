package com.example.wear.tiles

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
import com.example.wear.R
import com.example.wear.surfaces.WatchSurfaceUpdater

class QuickCaptureTileService : Material3TileService() {

    override suspend fun MaterialScope.tileResponse(
        requestParams: RequestBuilders.TileRequest
    ): TileBuilders.Tile {
        val isLarge = deviceConfiguration.screenHeightDp >= 225f

        val quickAddClickable = protoLayoutScope.clickable(
            pendingIntent = WatchSurfaceUpdater.launchAppPendingIntent(
                context = applicationContext,
                requestCode = 7401,
                action = WatchSurfaceUpdater.ACTION_QUICK_CAPTURE
            ),
            id = "tile_quick_capture"
        )

        val newItemClickable = protoLayoutScope.clickable(
            pendingIntent = WatchSurfaceUpdater.launchAppPendingIntent(
                context = applicationContext,
                requestCode = 7402,
                action = WatchSurfaceUpdater.ACTION_NEW_WORK_ITEM
            ),
            id = "tile_new_work_item"
        )

        val heroHeight = if (isLarge) 120f else 100f
        val plusSize = if (isLarge) 40f else 32f

        val layout = primaryLayout(
            titleSlot = {
                text(
                    text = LayoutString("Quick add"),
                    typography = Typography.TITLE_SMALL,
                    color = colorScheme.onSurface,
                    maxLines = 1
                )
            },
            mainSlot = {
                LayoutElementBuilders.Box.Builder()
                    .setWidth(DimensionBuilders.expand())
                    .setHeight(DimensionBuilders.dp(heroHeight))
                    .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                    .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                    .setModifiers(
                        ModifiersBuilders.Modifiers.Builder()
                            .setClickable(quickAddClickable)
                            .setBackground(
                                ModifiersBuilders.Background.Builder()
                                    .setColor(colorScheme.primary.prop)
                                    .setCorner(
                                        ModifiersBuilders.Corner.Builder()
                                            .setRadius(DimensionBuilders.dp(heroHeight / 2f))
                                            .build()
                                    )
                                    .build()
                            )
                            .build()
                    )
                    .addContent(
                        LayoutElementBuilders.Column.Builder()
                            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                            .addContent(
                                icon(
                                    resource = WatchSurfaceUpdater.imageRes(R.drawable.ic_tile_add),
                                    protoLayoutResourceId = "ic_tile_add",
                                    width = plusSize.dp,
                                    height = plusSize.dp,
                                    tintColor = colorScheme.onPrimary
                                )
                            )
                            .addContent(
                                LayoutElementBuilders.Spacer.Builder()
                                    .setHeight(DimensionBuilders.dp(6f))
                                    .build()
                            )
                            .addContent(
                                text(
                                    text = LayoutString("Add task"),
                                    typography = if (isLarge) Typography.TITLE_MEDIUM else Typography.TITLE_SMALL,
                                    color = colorScheme.onPrimary,
                                    maxLines = 1
                                )
                            )
                            .build()
                    )
                    .build()
            },
            bottomSlot = {
                textEdgeButton(
                    onClick = newItemClickable,
                    colors = with(ButtonDefaults) { filledTonalButtonColors() },
                    labelContent = {
                        text(
                            text = LayoutString("New"),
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
            .setFreshnessIntervalMillis(0L)
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout))
            .build()
    }

    private companion object {
        const val RESOURCES_VERSION = "quick_capture_v5"
    }
}
