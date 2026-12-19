package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.shared.SharedOpticalShaders
import com.example.shared.SharedTaskDeletionEffect
import kotlin.math.cos
import kotlin.math.sin

/**
 * Side-by-side miniature animated preview card for selecting between
 * [SharedTaskDeletionEffect.SPARKS] and [SharedTaskDeletionEffect.EMBER_DISSOLVE].
 */
@Composable
fun TaskDeletionEffectPreviewCard(
    effect: SharedTaskDeletionEffect,
    selected: Boolean,
    enabled: Boolean,
    subtitle: String,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardColorArgb = MaterialTheme.colorScheme.secondaryContainer.toArgb()
    val accentLineArgb = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.5f).toArgb()

    val emberShader = remember(effect) {
        if (effect == SharedTaskDeletionEffect.EMBER_DISSOLVE &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            runCatching { RuntimeShader(SharedOpticalShaders.EMBER_DISSOLVE_AGSL) }.getOrNull()
        } else {
            null
        }
    }
    val emberBrush = remember(emberShader) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && emberShader != null) {
            ShaderBrush(emberShader)
        } else {
            null
        }
    }
    val previewBitmapShader = remember(effect, cardColorArgb, accentLineArgb) {
        if (effect == SharedTaskDeletionEffect.EMBER_DISSOLVE &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            val bmp = Bitmap.createBitmap(160, 88, Bitmap.Config.ARGB_8888)
            val canvas = AndroidCanvas(bmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = cardColorArgb
            canvas.drawRoundRect(RectF(28f, 20f, 132f, 68f), 16f, 16f, paint)
            paint.color = accentLineArgb
            canvas.drawRoundRect(RectF(42f, 34f, 108f, 41f), 4f, 4f, paint)
            canvas.drawRoundRect(RectF(42f, 48f, 84f, 54f), 3f, 3f, paint)
            BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        } else {
            null
        }
    }
    val previewMatrix = remember { Matrix() }

    val cycleProgress = if (reducedMotion || !enabled) {
        if (effect == SharedTaskDeletionEffect.EMBER_DISSOLVE) 0.46f else 0.42f
    } else {
        val transition = rememberInfiniteTransition(label = "deletion_preview_${effect.name}")
        val t by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "deletion_preview_t"
        )
        t
    }

    val borderColor = if (selected && enabled) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val testTag = when (effect) {
        SharedTaskDeletionEffect.SPARKS -> "deletion_effect_option_sparks"
        SharedTaskDeletionEffect.EMBER_DISSOLVE -> "deletion_effect_option_ember_dissolve"
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected && enabled) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(if (selected && enabled) 2.dp else 1.dp, borderColor),
        enabled = enabled,
        onClick = onClick,
        modifier = modifier
            .alpha(if (enabled) 1f else 0.50f)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (effect == SharedTaskDeletionEffect.EMBER_DISSOLVE) {
                            Color(0xFF140D0E)
                        } else {
                            Color(0xFF0E0E16)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                val cardTint = MaterialTheme.colorScheme.secondaryContainer
                val inkTint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.45f)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val center = Offset(w * 0.5f, h * 0.5f)
                    if (effect == SharedTaskDeletionEffect.SPARKS) {
                        val pop = (cycleProgress / 0.72f).coerceIn(0f, 1f)
                        val cardScale = (1f - pop * 0.55f).coerceAtLeast(0f)
                        val cardAlpha = (1f - pop * 1.15f).coerceIn(0f, 1f)
                        if (cardAlpha > 0.02f) {
                            val cw = w * 0.54f * cardScale
                            val ch = h * 0.46f * cardScale
                            drawRoundRect(
                                color = cardTint.copy(alpha = cardAlpha),
                                topLeft = Offset(center.x - cw * 0.5f, center.y - ch * 0.5f),
                                size = Size(cw, ch),
                                cornerRadius = CornerRadius(7.dp.toPx())
                            )
                        }
                        val sparkCount = 14
                        val sparkPalette = listOf(
                            Color(0xFFFFB454),
                            Color(0xFFFF7A59),
                            Color(0xFFFDE047),
                            Color(0xFFD0BCFF)
                        )
                        for (i in 0 until sparkCount) {
                            val angle = (i.toFloat() / sparkCount) * 6.28318f + 0.25f
                            val speed = 0.55f + (i % 3) * 0.22f
                            val dist = (w * 0.42f) * pop * speed
                            val pos = Offset(
                                x = center.x + cos(angle) * dist,
                                y = center.y + sin(angle) * dist * 0.75f
                            )
                            val sparkAlpha = (1f - pop).coerceIn(0f, 1f) * 0.92f
                            drawCircle(
                                color = sparkPalette[i % sparkPalette.size].copy(alpha = sparkAlpha),
                                radius = (2.6f + (i % 2) * 1.2f) * (1f - pop * 0.45f),
                                center = pos
                            )
                        }
                    } else {
                        val burnT = (cycleProgress * 1.15f).coerceIn(0f, 1f)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            emberShader != null &&
                            emberBrush != null &&
                            previewBitmapShader != null
                        ) {
                            previewMatrix.reset()
                            previewMatrix.setScale(w / 160f, h / 88f)
                            previewBitmapShader.setLocalMatrix(previewMatrix)
                            emberShader.setInputShader("cardContent", previewBitmapShader)
                            emberShader.setFloatUniform("iResolution", w, h)
                            emberShader.setFloatUniform("uProgress", burnT)
                            emberShader.setFloatUniform("uSeed", 2.3f)
                            emberShader.setFloatUniform("uHdrGain", 1.15f)
                            emberShader.setFloatUniform("uCardTopUv", 20f / 88f)
                            drawRect(brush = emberBrush)
                        } else {
                            // Clean fallback preview for API 24–32 or unsupported states.
                            val cw = w * 0.60f
                            val ch = h * 0.50f
                            val left = center.x - cw * 0.5f
                            val top = center.y - ch * 0.5f
                            val alpha = (1f - burnT * 0.75f).coerceIn(0f, 1f)
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        cardTint.copy(alpha = alpha),
                                        Color(0xFFFF7A1A).copy(alpha = 0.85f * alpha),
                                        Color(0xFF5A120C).copy(alpha = 0.65f * alpha)
                                    ),
                                    startX = left,
                                    endX = left + cw
                                ),
                                topLeft = Offset(left, top),
                                size = Size(cw, ch),
                                cornerRadius = CornerRadius(7.dp.toPx())
                            )
                            drawRoundRect(
                                color = inkTint.copy(alpha = alpha * 0.6f),
                                topLeft = Offset(left + 8.dp.toPx(), top + 10.dp.toPx()),
                                size = Size(cw * 0.55f, 4.dp.toPx()),
                                cornerRadius = CornerRadius(2.dp.toPx())
                            )
                        }
                        // Rising warm ember motes.
                        val emberPalette = listOf(
                            Color(0xFFFFDF80),
                            Color(0xFFFF8528),
                            Color(0xFFE63E1C)
                        )
                        for (i in 0 until 10) {
                            val phase = ((cycleProgress + i * 0.13f) % 1f)
                            val xNorm = 0.22f + ((i * 0.19f) % 0.56f) + sin(phase * 6.28f + i) * 0.03f
                            val yNorm = 0.76f - phase * 0.68f
                            val a = (sin(phase * 3.14159f) * 0.9f).coerceIn(0f, 1f)
                            drawCircle(
                                color = emberPalette[i % emberPalette.size].copy(alpha = a),
                                radius = (1.8f + (i % 3) * 0.85f),
                                center = Offset(w * xNorm, h * yNorm)
                            )
                        }
                    }
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = effect.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
