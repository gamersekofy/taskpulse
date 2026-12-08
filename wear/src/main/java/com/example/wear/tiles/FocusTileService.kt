package com.example.wear.tiles

import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material3.ButtonDefaults
import androidx.wear.protolayout.material3.MaterialScope
import androidx.wear.protolayout.material3.ProgressIndicatorColors
import androidx.wear.protolayout.material3.Typography
import androidx.wear.protolayout.material3.buttonGroup
import androidx.wear.protolayout.material3.icon
import androidx.wear.protolayout.material3.iconButton
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.segmentedCircularProgressIndicator
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.material3.textButton
import androidx.wear.protolayout.modifiers.clickable
import androidx.wear.protolayout.modifiers.loadAction
import androidx.wear.protolayout.types.LayoutString
import androidx.wear.protolayout.types.dp
import androidx.wear.tiles.Material3TileService
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import com.example.shared.SharedTimeFormatting
import com.example.wear.R
import com.example.wear.data.WatchSyncCoordinator
import com.example.wear.data.WatchWorkStatus
import com.example.wear.data.snapshot
import com.example.wear.data.statusEnum
import com.example.wear.surfaces.WatchSurfaceDataSelector
import com.example.wear.surfaces.WatchSurfaceUpdater

class FocusTileService : Material3TileService() {

    override suspend fun MaterialScope.tileResponse(
        requestParams: RequestBuilders.TileRequest
    ): TileBuilders.Tile {
        val coordinator = WatchSyncCoordinator.getInstance(applicationContext)
        var data = coordinator.getFreshDashboardForSurface()
        val clickableId = requestParams.currentState.lastClickableId

        val preTarget = WatchSurfaceDataSelector.selectFocusTarget(data)
        if (clickableId.isNotBlank() && preTarget != null) {
            when (clickableId) {
                CLICK_TOGGLE_FOCUS -> {
                    if (preTarget.statusEnum() == WatchWorkStatus.IN_PROGRESS) {
                        coordinator.pauseSessionAwait(preTarget)
                    } else {
                        coordinator.startSessionAwait(preTarget)
                    }
                    data = coordinator.getFreshDashboardForSurface()
                }
                CLICK_NEXT_PHASE -> {
                    coordinator.advancePhaseAwait(preTarget)
                    data = coordinator.getFreshDashboardForSurface()
                }
                CLICK_COMPLETE -> {
                    coordinator.completeSessionAwait(preTarget)
                    data = coordinator.getFreshDashboardForSurface()
                }
            }
        }

        val now = System.currentTimeMillis()
        val target = WatchSurfaceDataSelector.selectFocusTarget(data)
        val project = target?.let { data.projectFor(it.projectId) }

        val openAppClickable = protoLayoutScope.clickable(
            pendingIntent = WatchSurfaceUpdater.launchAppPendingIntent(
                context = applicationContext,
                requestCode = 7101,
                openItemId = target?.id,
                openTab = 0
            ),
            id = "open_focus"
        )

        val quickAddClickable = protoLayoutScope.clickable(
            pendingIntent = WatchSurfaceUpdater.launchAppPendingIntent(
                context = applicationContext,
                requestCode = 7102,
                action = WatchSurfaceUpdater.ACTION_QUICK_CAPTURE
            ),
            id = "open_quick_add"
        )

        val layout = if (target == null) {
            primaryLayout(
                titleSlot = {
                    text(
                        text = LayoutString("TaskPulse Focus"),
                        typography = Typography.TITLE_SMALL,
                        color = colorScheme.primary,
                        maxLines = 1
                    )
                },
                mainSlot = {
                    text(
                        text = LayoutString("No open tasks queued"),
                        typography = Typography.BODY_MEDIUM,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                },
                bottomSlot = {
                    textButton(
                        onClick = quickAddClickable,
                        width = DimensionBuilders.expand(),
                        colors = with(ButtonDefaults) { filledButtonColors() },
                        labelContent = {
                            text(
                                text = LayoutString("Quick Add"),
                                typography = Typography.LABEL_MEDIUM,
                                maxLines = 1
                            )
                        }
                    )
                },
                onClick = openAppClickable
            )
        } else {
            val snap = target.snapshot(now)
            val isRunning = target.statusEnum() == WatchWorkStatus.IN_PROGRESS
            val isBreak = snap.currentPhase == "BREAK"
            val timeReadout = if (snap.overtimeSeconds > 0L) {
                "+${SharedTimeFormatting.formatDurationClock(snap.overtimeSeconds)}"
            } else {
                SharedTimeFormatting.formatDurationClock(snap.phaseRemainingSeconds)
            }
            val phaseLabel = if (isBreak) {
                "Break ${snap.currentPeriodIndex}"
            } else {
                "Work ${snap.currentPeriodIndex}/${snap.totalWorkPeriods}"
            }
            val ringColor = if (isBreak) colorScheme.tertiary else colorScheme.primary

            primaryLayout(
                titleSlot = {
                    text(
                        text = LayoutString(
                            buildString {
                                if (project != null) append("${project.name} • ")
                                append(phaseLabel)
                            }
                        ),
                        typography = Typography.LABEL_MEDIUM,
                        color = ringColor,
                        maxLines = 1
                    )
                },
                mainSlot = {
                    LayoutElementBuilders.Box.Builder()
                        .setWidth(DimensionBuilders.expand())
                        .setHeight(DimensionBuilders.expand())
                        .setModifiers(
                            androidx.wear.protolayout.ModifiersBuilders.Modifiers.Builder()
                                .setClickable(openAppClickable)
                                .build()
                        )
                        .addContent(
                            segmentedCircularProgressIndicator(
                                segmentCount = snap.slots.size.coerceAtLeast(1),
                                staticProgress = snap.overallFraction.coerceIn(0f, 1f),
                                colors = ProgressIndicatorColors(
                                    indicatorColor = ringColor,
                                    trackColor = colorScheme.surfaceContainerHigh
                                )
                            )
                        )
                        .addContent(
                            LayoutElementBuilders.Column.Builder()
                                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                                .addContent(
                                    text(
                                        text = LayoutString(timeReadout),
                                        typography = Typography.NUMERAL_MEDIUM,
                                        color = colorScheme.onBackground,
                                        maxLines = 1
                                    )
                                )
                                .addContent(
                                    text(
                                        text = LayoutString(target.title),
                                        typography = Typography.BODY_SMALL,
                                        color = colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                )
                                .build()
                        )
                        .build()
                },
                bottomSlot = {
                    buttonGroup {
                        buttonGroupItem {
                            iconButton(
                                onClick = clickable(loadAction(), CLICK_TOGGLE_FOCUS),
                                colors = with(ButtonDefaults) { filledButtonColors() },
                                iconContent = {
                                    val resId = if (isRunning) R.drawable.ic_tile_pause else R.drawable.ic_tile_play
                                    val resKey = if (isRunning) "ic_tile_pause" else "ic_tile_play"
                                    icon(
                                        resource = WatchSurfaceUpdater.imageRes(resId),
                                        protoLayoutResourceId = resKey,
                                        width = 20f.dp,
                                        height = 20f.dp
                                    )
                                }
                            )
                        }
                        buttonGroupItem {
                            iconButton(
                                onClick = clickable(loadAction(), CLICK_NEXT_PHASE),
                                colors = with(ButtonDefaults) { filledTonalButtonColors() },
                                iconContent = {
                                    icon(
                                        resource = WatchSurfaceUpdater.imageRes(R.drawable.ic_tile_skip_next),
                                        protoLayoutResourceId = "ic_tile_skip_next",
                                        width = 20f.dp,
                                        height = 20f.dp
                                    )
                                }
                            )
                        }
                        buttonGroupItem {
                            iconButton(
                                onClick = clickable(loadAction(), CLICK_COMPLETE),
                                colors = with(ButtonDefaults) { filledVariantButtonColors() },
                                iconContent = {
                                    icon(
                                        resource = WatchSurfaceUpdater.imageRes(R.drawable.ic_tile_check),
                                        protoLayoutResourceId = "ic_tile_check",
                                        width = 20f.dp,
                                        height = 20f.dp
                                    )
                                }
                            )
                        }
                    }
                }
            )
        }

        val freshness = if (target?.statusEnum() == WatchWorkStatus.IN_PROGRESS) 60_000L else 0L
        return TileBuilders.Tile.Builder()
            .setResourcesVersion("focus_${now / 1_000L}")
            .setFreshnessIntervalMillis(freshness)
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout))
            .build()
    }

    private companion object {
        const val CLICK_TOGGLE_FOCUS = "toggle_focus"
        const val CLICK_NEXT_PHASE = "next_phase"
        const val CLICK_COMPLETE = "complete_item"
    }
}
