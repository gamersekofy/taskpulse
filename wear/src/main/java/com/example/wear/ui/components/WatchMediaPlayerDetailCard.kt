package com.example.wear.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.ripple
import com.example.shared.ProjectStatsCalculator
import com.example.shared.SharedProject
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedWorkItem
import com.example.wear.data.WatchProjectIcon
import com.example.wear.data.WatchWorkStatus
import com.example.wear.data.snapshot
import com.example.wear.data.statusEnum
import com.example.wear.ui.icons.WatchSyncAndEditorIcons
import com.example.wear.ui.icons.WatchTimerAndNotificationIcons
import com.example.wear.ui.rememberNow
import com.example.wear.ui.theme.WatchJetBrainsMonoFamily

/**
 * Opt-in wallet-tinted media-player summary card for Wear OS work-item details. Pairs the full
 * wrapping task title and frosted Pomodoro tray with bouncy Prev / Play-Pause / Next transport
 * controls.
 */
@Composable
internal fun WatchMediaPlayerDetailCard(
    item: SharedWorkItem,
    project: SharedProject?,
    isReadOnly: Boolean,
    transformation: SurfaceTransformation,
    onStartOrPause: () -> Unit,
    onRewindPhase: (() -> Unit)?,
    onAdvancePhase: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val status = item.statusEnum()
    val isRunning = status == WatchWorkStatus.IN_PROGRESS
    val isDone = status == WatchWorkStatus.DONE
    val snap = remember(item) { item.snapshot(0L) }
    val isBreak = (isRunning || status == WatchWorkStatus.PAUSED) && snap.currentPhase == "BREAK"

    val style = remember(item.id) { WatchWalletCardStyles[watchWalletCardStyleIndex(item.id.hashCode())] }
    val cardBg = if (isBreak) lerp(style.background, WatchWalletBreakTint, 0.34f) else style.background
    val cardInk = style.ink
    val cardShape = RoundedCornerShape(24.dp)
    val badgeVector = project?.let { WatchProjectIcon.safeValueOf(it.iconKey).vector }
        ?: WatchSyncAndEditorIcons.Inbox
    val projectLabel = (project?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME).uppercase()
    val nowForTag by rememberNow(periodMillis = 60_000L)
    val expiryTag = remember(item.id, item.deadlineMillis, item.scheduledStartMillis, nowForTag / 60_000L) {
        formatWatchWalletExpiryTag(item, nowForTag)
    }

    val titleSizeSp = when {
        item.title.length <= 32 -> 15.sp
        item.title.length <= 64 -> 13.5.sp
        else -> 12.5.sp
    }

    Card(
        onClick = { if (!isReadOnly) onEdit() },
        enabled = !isReadOnly,
        shape = cardShape,
        transformation = transformation,
        border = BorderStroke(1.dp, cardInk.copy(alpha = 0.14f)),
        colors = CardDefaults.cardColors(containerColor = cardBg, contentColor = cardInk),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .fillMaxWidth()
            .watchCardTilt3d(maxDegrees = 3.0f, shape = cardShape)
            .testTag("watch_media_player_detail_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
        ) {
            Text(
                text = item.title,
                style = TextStyle(
                    fontFamily = style.fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = (style.watermarkSizeSp * 1.1f).sp,
                    color = cardInk.copy(alpha = 0.065f)
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 10.dp, bottom = 46.dp)
                    .offset(y = style.watermarkOffsetYDp.dp)
                    .clearAndSetSemantics {}
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 11.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(style.badgeShape)
                            .background(cardInk),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = badgeVector,
                            contentDescription = null,
                            tint = cardBg,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text(
                        text = projectLabel,
                        style = TextStyle(
                            fontFamily = WatchJetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            letterSpacing = 0.5.sp,
                            color = cardInk.copy(alpha = 0.80f)
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (isDone) "DONE" else expiryTag,
                        style = TextStyle(
                            fontFamily = WatchJetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 8.5.sp,
                            color = cardInk.copy(alpha = 0.72f)
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = titleSizeSp,
                        lineHeight = (titleSizeSp.value + 3f).sp
                    ),
                    color = cardInk,
                    maxLines = Int.MAX_VALUE
                )

                if (item.notes.isNotBlank()) {
                    Text(
                        text = item.notes,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = cardInk.copy(alpha = 0.76f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                WatchWalletLiveCountdownBlock(
                    item = item,
                    isRunning = isRunning,
                    cardInk = cardInk
                )

                if (!isReadOnly && !isDone) {
                    val canRewind = snap.previousSlot != null && onRewindPhase != null
                    val playInteraction = remember { MutableInteractionSource() }
                    val playPressed by playInteraction.collectIsPressedAsState()
                    val playScale by animateFloatAsState(
                        targetValue = if (playPressed) 0.92f else 1f,
                        animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium),
                        label = "watch_mp_play_scale"
                    )
                    val playCorner by animateFloatAsState(
                        targetValue = if (playPressed) 14f else 22f,
                        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
                        label = "watch_mp_play_corner"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WatchWalletCircleAction(
                            icon = WatchTimerAndNotificationIcons.SkipPrevious,
                            contentDescription = "Previous period",
                            containerColor = cardInk.copy(alpha = 0.14f),
                            contentColor = cardInk,
                            enabled = canRewind,
                            onClick = { onRewindPhase?.invoke() },
                            testTag = "watch_media_prev_button"
                        )

                        val actionLabel = ProjectStatsCalculator.mediaPlayerPrimaryLabel(
                            isRunning = isRunning,
                            isPaused = status == WatchWorkStatus.PAUSED
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable(
                                    interactionSource = playInteraction,
                                    indication = ripple(bounded = false),
                                    role = Role.Button,
                                    onClick = onStartOrPause
                                )
                                .semantics {
                                    contentDescription = actionLabel
                                }
                                .testTag("watch_media_play_pause_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .graphicsLayer {
                                        scaleX = playScale
                                        scaleY = playScale
                                    }
                                    .clip(RoundedCornerShape(playCorner.dp))
                                    .background(cardInk)
                                    .padding(horizontal = 6.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isRunning) WatchTimerAndNotificationIcons.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = cardBg,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = actionLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = cardBg,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Visible
                                )
                            }
                        }

                        WatchWalletCircleAction(
                            icon = WatchTimerAndNotificationIcons.SkipNext,
                            contentDescription = "Next period",
                            containerColor = cardInk.copy(alpha = 0.14f),
                            contentColor = cardInk,
                            onClick = onAdvancePhase,
                            testTag = "watch_media_next_button"
                        )
                    }
                }
            }
        }
    }
}
