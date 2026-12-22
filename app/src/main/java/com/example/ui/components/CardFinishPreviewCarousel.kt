package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shared.SharedCardMaterial
import com.example.ui.theme.WalletLimeBg
import com.example.ui.theme.WalletPeachBg
import com.example.ui.theme.WalletPeriwinkleBg
import com.example.ui.theme.WalletSkyBg

private val StaticPreviewTilt = Offset(0.18f, -0.14f)

/**
 * Horizontal snap carousel of static mini wallet card previews (`Auto` + all 8 finishes).
 * Reuses the real wallet palette, typography, and static card finish rendering without
 * registering any gyroscope or tilt sensors inside the editor sheet.
 */
@Composable
fun CardFinishPreviewCarousel(
    selectedFinishName: String,
    onSelectFinish: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val materials = SharedCardMaterial.entries
    val selectedIndex = if (selectedFinishName.isBlank()) {
        0
    } else {
        (materials.indexOfFirst { it.name == selectedFinishName }.takeIf { it >= 0 } ?: 0) + 1
    }
    val listState = rememberLazyListState()
    val snapBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    LaunchedEffect(Unit) {
        if (selectedIndex > 1) {
            listState.scrollToItem((selectedIndex - 1).coerceAtLeast(0))
        }
    }

    LazyRow(
        state = listState,
        flingBehavior = snapBehavior,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("editor_card_finish_row")
    ) {
        item(key = "finish_AUTO") {
            CardFinishPreviewTile(
                label = "Auto",
                isSelected = selectedFinishName.isBlank(),
                testTag = "editor_card_finish_AUTO",
                onClick = { onSelectFinish("") }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    WalletLimeBg,
                                    WalletPeriwinkleBg,
                                    WalletSkyBg,
                                    WalletPeachBg
                                )
                            )
                        )
                ) {
                    Text(
                        text = "AUTO",
                        style = TextStyle(
                            fontFamily = WalletCardStyles[0].fontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = Color(0xFF1F1D26).copy(alpha = 0.24f)
                        ),
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 10.dp, bottom = 6.dp)
                    )
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFF1F1D26).copy(alpha = 0.85f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .size(18.dp)
                    )
                }
            }
        }

        itemsIndexed(
            items = materials,
            key = { _, material -> "finish_${material.name}" }
        ) { index, material ->
            val style = WalletCardStyles[index % WalletCardStyles.size]
            CardFinishPreviewTile(
                label = material.label,
                isSelected = selectedFinishName == material.name,
                testTag = "editor_card_finish_${material.name}",
                onClick = { onSelectFinish(material.name) }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(style.background)
                        .cardMaterialFinish(
                            material = material,
                            enabled = true,
                            tilt = StaticPreviewTilt,
                            cornerRadius = 16.dp,
                            strength = 0.95f
                        )
                ) {
                    val sampleBase = TextStyle(
                        fontFamily = style.fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        lineHeight = 28.sp
                    )
                    val watermarkStyle = when {
                        material.hasChromaticLetters -> sampleBase.copy(
                            brush = buildChromaticLetterBrush(widthPx = 220f, heightPx = 90f),
                            alpha = 0.82f
                        )
                        material.hasSteelLetters -> sampleBase.copy(
                            brush = buildSteelLetterBrush(
                                baseColor = style.ink,
                                tilt = StaticPreviewTilt,
                                widthPx = 220f,
                                heightPx = 90f
                            ),
                            alpha = 0.42f
                        )
                        else -> sampleBase.copy(color = style.ink.copy(alpha = 0.24f))
                    }
                    Text(
                        text = "Focus",
                        style = watermarkStyle,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 10.dp, bottom = 5.dp)
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .size(16.dp)
                            .clip(style.badgeShape)
                            .background(style.ink.copy(alpha = 0.9f))
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(12.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(style.ink.copy(alpha = 0.42f))
                        )
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(style.ink.copy(alpha = 0.20f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CardFinishPreviewTile(
    label: String,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    previewContent: @Composable () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
        animationSpec = spring(),
        label = "finish_border_color"
    )
    val labelColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = spring(),
        label = "finish_label_color"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .width(122.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics {
                selected = isSelected
                contentDescription = "$label card finish"
            }
            .testTag(testTag)
            .padding(vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(
                    width = if (isSelected) 2.5.dp else 1.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(16.dp)
                )
        ) {
            previewContent()
            if (isSelected) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            ),
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}
