package com.example.wear.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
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
import com.example.shared.SharedCardMaterial
import com.example.shared.SharedProject
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkItem
import com.example.shared.SharedWorkspaceFilter
import com.example.wear.data.WatchProjectIcon
import com.example.wear.ui.icons.WatchSyncAndEditorIcons
import com.example.wear.ui.theme.WatchBungeeInlineFamily
import com.example.wear.ui.theme.WatchExpressiveCloverShape
import com.example.wear.ui.theme.WatchExpressiveCookieShape
import com.example.wear.ui.theme.WatchExpressivePentagonShape
import com.example.wear.ui.theme.WatchExpressiveSunburstShape
import com.example.wear.ui.theme.WatchFrauncesDisplayFamily
import com.example.wear.ui.theme.WatchInstrumentSerifFamily
import com.example.wear.ui.theme.WatchJetBrainsMonoFamily
import com.example.wear.ui.theme.WatchPacificoScriptFamily
import com.example.wear.ui.theme.WatchWalletLimeBg
import com.example.wear.ui.theme.WatchWalletLimeInk
import com.example.wear.ui.theme.WatchWalletPeachBg
import com.example.wear.ui.theme.WatchWalletPeachInk
import com.example.wear.ui.theme.WatchWalletPeriwinkleBg
import com.example.wear.ui.theme.WatchWalletPeriwinkleInk
import com.example.wear.ui.theme.WatchWalletSkyBg
import com.example.wear.ui.theme.WatchWalletSkyInk
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
internal data class WatchWalletCardStyle(
    val background: Color,
    val ink: Color,
    val fontFamily: FontFamily,
    val badgeShape: Shape,
    val watermarkSizeSp: Float,
    val watermarkAlpha: Float,
    val watermarkOffsetYDp: Float
)

internal val WatchWalletCardStyles = listOf(
    WatchWalletCardStyle(
        background = WatchWalletLimeBg,
        ink = WatchWalletLimeInk,
        fontFamily = WatchBungeeInlineFamily,
        badgeShape = WatchExpressiveSunburstShape,
        watermarkSizeSp = 34f,
        watermarkAlpha = 0.22f,
        watermarkOffsetYDp = 4f
    ),
    WatchWalletCardStyle(
        background = WatchWalletPeriwinkleBg,
        ink = WatchWalletPeriwinkleInk,
        fontFamily = WatchPacificoScriptFamily,
        badgeShape = WatchExpressiveCloverShape,
        watermarkSizeSp = 38f,
        watermarkAlpha = 0.14f,
        watermarkOffsetYDp = 2f
    ),
    WatchWalletCardStyle(
        background = WatchWalletSkyBg,
        ink = WatchWalletSkyInk,
        fontFamily = WatchInstrumentSerifFamily,
        badgeShape = WatchExpressivePentagonShape,
        watermarkSizeSp = 40f,
        watermarkAlpha = 0.15f,
        watermarkOffsetYDp = 4f
    ),
    WatchWalletCardStyle(
        background = WatchWalletPeachBg,
        ink = WatchWalletPeachInk,
        fontFamily = WatchFrauncesDisplayFamily,
        badgeShape = WatchExpressiveCookieShape,
        watermarkSizeSp = 34f,
        watermarkAlpha = 0.14f,
        watermarkOffsetYDp = 4f
    )
)

internal fun watchWalletCardStyleIndex(position: Int): Int = ((position % 4) + 4) % 4

internal fun formatWatchWalletExpiryTag(item: SharedWorkItem, nowMillis: Long): String {
    val isOverdue = SharedWorkspaceFilter.isWorkItemOverdue(item, nowMillis)
    if (item.deadlineMillis > 0L) {
        return when {
            isOverdue -> "LATE ${formatWatchShortMonthDay(item.deadlineMillis)}"
            SharedTimeFormatting.isSameDay(item.deadlineMillis, nowMillis) -> "DUE TODAY"
            else -> "DUE ${formatWatchShortMonthDay(item.deadlineMillis)}"
        }
    }
    if (item.scheduledStartMillis > 0L) {
        return when {
            isOverdue -> "LATE ${formatWatchShortMonthDay(item.scheduledStartMillis)}"
            SharedTimeFormatting.isSameDay(item.scheduledStartMillis, nowMillis) -> "TODAY"
            else -> formatWatchShortMonthDay(item.scheduledStartMillis)
        }
    }
    return "${item.effectiveWorkPeriods}×${item.effectiveWorkMinutes}M"
}

private fun formatWatchShortMonthDay(millis: Long): String =
    SimpleDateFormat("MM/dd", Locale.US).format(Date(millis))

/**
 * Wallet-styled focus switcher card for Wear OS [androidx.wear.compose.foundation.lazy.TransformingLazyColumn].
 * Mirrors the phone wallet's 4-color cycling palette, expressive badge shapes, and cut-off display
 * typography watermarks while staying compact and crisp on round OLED screens.
 */
@Composable
internal fun WatchWalletTaskCard(
    item: SharedWorkItem,
    project: SharedProject?,
    style: WatchWalletCardStyle,
    styleIndex: Int = 0,
    rawStyleIndex: Int = styleIndex,
    foilTilt: androidx.compose.ui.geometry.Offset = androidx.compose.ui.geometry.Offset.Zero,
    tiltProvider: (() -> androidx.compose.ui.geometry.Offset)? = null,
    selected: Boolean,
    isPaused: Boolean,
    isOverdue: Boolean,
    isToday: Boolean,
    expiryTag: String,
    transformation: SurfaceTransformation,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val badgeVector = project?.let { WatchProjectIcon.safeValueOf(it.iconKey).vector }
        ?: WatchSyncAndEditorIcons.Inbox
    val projectLabel = (project?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME).uppercase()
    val cardShape = RoundedCornerShape(22.dp)
    val overdueInk = Color(0xFF9E1B1B)
    val foilEnabled = LocalWatchVisualEffectsConfig.current.iridescentFoil &&
        !LocalWatchVisualEffectsConfig.current.isAmbient
    val cardMaterial = SharedCardMaterial.resolveForItem(item.cardFinishOverride, rawStyleIndex)

    Card(
        onClick = onClick,
        shape = cardShape,
        transformation = transformation,
        border = if (selected) {
            BorderStroke(2.dp, style.ink)
        } else {
            BorderStroke(1.dp, style.ink.copy(alpha = 0.12f))
        },
        colors = CardDefaults.cardColors(
            containerColor = style.background,
            contentColor = style.ink
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .watchCardMaterialFinish(
                    material = cardMaterial,
                    tilt = foilTilt,
                    tiltProvider = tiltProvider,
                    cornerRadius = 22.dp
                )
        ) {
            val watermarkAlpha = when {
                foilEnabled && cardMaterial.hasChromaticLetters -> 0.88f
                foilEnabled && cardMaterial.hasSteelLetters -> (style.watermarkAlpha * 1.45f).coerceAtMost(0.36f)
                foilEnabled -> style.watermarkAlpha * 0.88f
                else -> style.watermarkAlpha
            }
            val watermarkBaseStyle = TextStyle(
                fontFamily = style.fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = style.watermarkSizeSp.sp,
                lineHeight = (style.watermarkSizeSp * 1.02f).sp
            )
            Text(
                text = item.title,
                style = when {
                    foilEnabled && cardMaterial.hasChromaticLetters -> watermarkBaseStyle.copy(
                        brush = buildWatchChromaticLetterBrush(
                            tilt = foilTilt,
                            widthPx = 420f,
                            heightPx = 140f
                        ),
                        alpha = watermarkAlpha
                    )
                    foilEnabled && cardMaterial.hasSteelLetters -> watermarkBaseStyle.copy(
                        brush = buildWatchSteelLetterBrush(
                            baseColor = style.ink,
                            tilt = foilTilt,
                            widthPx = 420f,
                            heightPx = 140f
                        ),
                        alpha = watermarkAlpha
                    )
                    else -> watermarkBaseStyle.copy(color = style.ink.copy(alpha = watermarkAlpha))
                },
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 10.dp, bottom = 2.dp)
                    .offset(y = style.watermarkOffsetYDp.dp)
                    .clearAndSetSemantics {}
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(style.badgeShape)
                            .background(style.ink),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = badgeVector,
                            contentDescription = null,
                            tint = style.background,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = projectLabel,
                        style = TextStyle(
                            fontFamily = WatchJetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            letterSpacing = 0.5.sp,
                            color = style.ink.copy(alpha = 0.78f)
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(style.ink),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = style.background,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    } else {
                        Text(
                            text = expiryTag,
                            style = TextStyle(
                                fontFamily = WatchJetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 9.sp,
                                letterSpacing = 0.3.sp,
                                color = if (isOverdue) overdueInk else style.ink.copy(alpha = 0.78f)
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = style.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                val statusLabel = when {
                    isPaused -> "Paused"
                    isOverdue -> "Overdue"
                    isToday -> "Due Today"
                    else -> null
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${item.effectiveWorkPeriods}×${item.effectiveWorkMinutes}m",
                        style = TextStyle(
                            fontFamily = WatchJetBrainsMonoFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.sp,
                            color = style.ink.copy(alpha = 0.74f)
                        ),
                        maxLines = 1
                    )
                    if (statusLabel != null) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (isOverdue) overdueInk.copy(alpha = 0.16f)
                                    else style.ink.copy(alpha = 0.14f)
                                )
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isOverdue) overdueInk else style.ink,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
