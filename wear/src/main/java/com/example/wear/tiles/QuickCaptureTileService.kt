package com.example.wear.tiles

import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material3.ButtonDefaults
import androidx.wear.protolayout.material3.MaterialScope
import androidx.wear.protolayout.material3.Typography
import androidx.wear.protolayout.material3.button
import androidx.wear.protolayout.material3.icon
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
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

        val layout = primaryLayout(
            titleSlot = {
                text(
                    text = LayoutString("TaskPulse Capture"),
                    typography = Typography.TITLE_SMALL,
                    color = colorScheme.primary,
                    maxLines = 1
                )
            },
            mainSlot = {
                LayoutElementBuilders.Column.Builder()
                    .setWidth(DimensionBuilders.expand())
                    .addContent(
                        button(
                            onClick = quickAddClickable,
                            width = DimensionBuilders.expand(),
                            colors = with(ButtonDefaults) { filledButtonColors() },
                            iconContent = {
                                icon(
                                    resource = WatchSurfaceUpdater.imageRes(R.drawable.ic_tile_sparkle),
                                    protoLayoutResourceId = "ic_tile_sparkle",
                                    width = 20f.dp,
                                    height = 20f.dp
                                )
                            },
                            labelContent = {
                                text(
                                    text = LayoutString("Quick Add"),
                                    typography = Typography.LABEL_LARGE,
                                    maxLines = 1
                                )
                            },
                            secondaryLabelContent = {
                                text(
                                    text = LayoutString("Speak or type task"),
                                    typography = Typography.BODY_SMALL,
                                    maxLines = 1
                                )
                            }
                        )
                    )
                    .addContent(
                        LayoutElementBuilders.Spacer.Builder()
                            .setHeight(DimensionBuilders.dp(6f))
                            .build()
                    )
                    .addContent(
                        button(
                            onClick = newItemClickable,
                            width = DimensionBuilders.expand(),
                            colors = with(ButtonDefaults) { filledTonalButtonColors() },
                            iconContent = {
                                icon(
                                    resource = WatchSurfaceUpdater.imageRes(R.drawable.ic_tile_add),
                                    protoLayoutResourceId = "ic_tile_add",
                                    width = 20f.dp,
                                    height = 20f.dp
                                )
                            },
                            labelContent = {
                                text(
                                    text = LayoutString("New Work Item"),
                                    typography = Typography.LABEL_MEDIUM,
                                    maxLines = 1
                                )
                            }
                        )
                    )
                    .build()
            }
        )

        return TileBuilders.Tile.Builder()
            .setResourcesVersion("quick_capture_1")
            .setFreshnessIntervalMillis(0L)
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout))
            .build()
    }
}
