package com.example.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.settings.NfcRippleOrigin
import kotlin.math.hypot

@Immutable
data class NfcRippleEvent(
    val id: Long,
    val originUv: Offset
)

private val RippleExpandEasing = CubicBezierEasing(0.16f, 0.88f, 0.28f, 1.0f)

/**
 * AirDrop / NameDrop-inspired luminous prismatic shockwave erupting from [iOrigin]
 * (either top-center edge or the Android 14+ NfcAntennaInfo coil position).
 * Uses aspect-corrected radial distances, chromatic dispersion rings (cyan/magenta/violet),
 * subtle optical shimmer warp (no film grain), and a soft white-lavender blooming core.
 */
private const val NFC_PRISMATIC_RIPPLE_AGSL = """
    uniform float2 iResolution;
    uniform float2 iOrigin;
    uniform float iProgress;
    uniform float iReducedMotion;
    uniform float iMaxRadius;

    half4 main(float2 fragCoord) {
        float2 res = max(iResolution, float2(1.0, 1.0));
        float minDim = min(res.x, res.y);
        float2 originPx = iOrigin * res;
        float2 delta = (fragCoord - originPx) / minDim;
        float dist = length(delta);
        float angle = atan(delta.y, delta.x);

        float t = clamp(iProgress, 0.0, 1.0);
        float inv = 1.0 - t;
        float maxR = max(iMaxRadius, 0.8);

        if (iReducedMotion > 0.5) {
            float softR = mix(0.08, 0.62, t) * maxR;
            float ring = exp(-pow((dist - softR) / 0.14, 2.0)) * sin(t * 3.14159265);
            float3 col = float3(0.92, 0.88, 1.0);
            float a = clamp(ring * 0.55, 0.0, 0.62);
            return half4(col * a, a);
        }

        // Subtle organic lens warp ripple along the wavefront.
        float waveRadius = t * maxR * 1.12;
        float warp = sin(angle * 6.0 + t * 5.2) * 0.008 * (1.0 - 0.5 * t)
                   + cos(angle * 3.0 - t * 4.0) * 0.006 * inv;
        float d = dist - (waveRadius + warp);

        // Chromatic dispersion: outer cyan/blue, middle pure white-lavender, inner warm pink/magenta.
        float bandW = mix(0.075, 0.165, t);
        float disp = mix(0.028, 0.052, t);
        float rBand = exp(-pow((d + disp * 0.85) / (bandW * 0.72), 2.0));
        float gBand = exp(-pow(d / (bandW * 0.64), 2.0));
        float bBand = exp(-pow((d - disp * 1.05) / (bandW * 0.80), 2.0));

        float3 prism = float3(
            rBand * 1.02 + gBand * 0.35 + bBand * 0.12,
            rBand * 0.34 + gBand * 0.96 + bBand * 0.42,
            rBand * 0.58 + gBand * 0.48 + bBand * 1.08
        );

        // Soft warm-peach / magenta trailing lip inspired by optical glass dispersion.
        float trail = exp(-pow((d + bandW * 0.92) / (bandW * 0.95), 2.0)) * 0.48;
        float3 trailCol = float3(1.0, 0.62, 0.82);

        // Bright crystalline white-lavender leading ridge.
        float ridge = exp(-pow(d / (bandW * 0.28), 2.0)) * 0.92;
        float3 whiteLav = float3(0.99, 0.97, 1.0);

        // Secondary faint echo shimmer ring behind the primary front.
        float echoR = max(0.0, t - 0.14) * maxR * 0.96;
        float echo = exp(-pow((dist - echoR) / (bandW * 0.48), 2.0)) * 0.26 * smoothstep(0.14, 0.28, t);

        // Erupting incandescent origin bloom that settles rapidly.
        float coreFade = pow(inv, 2.35) * smoothstep(0.0, 0.06, t);
        float coreR = mix(0.10, 0.34, t);
        float core = exp(-pow(dist / coreR, 2.0)) * coreFade * 1.15;
        float coreHalo = exp(-pow(dist / (coreR * 1.85), 2.0)) * coreFade * 0.42;

        float fadeOut = smoothstep(0.0, 0.05, t) * pow(inv, 1.25);
        float3 rgb = (prism * 0.72 + trail * trailCol + ridge * whiteLav + echo * float3(0.76, 0.88, 1.0)) * fadeOut
                   + core * float3(1.0, 0.985, 1.0)
                   + coreHalo * float3(0.96, 0.76, 0.98);

        float alpha = clamp(
            (max(max(rBand, gBand), bBand) * 0.64 + ridge * 0.56 + trail * 0.32 + echo * 0.45) * fadeOut
            + core * 0.88
            + coreHalo * 0.40,
            0.0,
            0.94
        );
        rgb = clamp(rgb, 0.0, 1.0);
        return half4(rgb * alpha, alpha);
    }
"""

private const val NFC_RIPPLE_DURATION_MS = 1120
private const val NFC_RIPPLE_REDUCED_MS = 380

/**
 * Full-screen non-intercepting prismatic NFC ripple overlay with Android 14+ HDR Gainmap peak
 * bloom on the origin eruption and expanding shockwave ring.
 */
@Composable
fun NfcRippleOverlay(
    event: NfcRippleEvent?,
    reducedMotion: Boolean,
    onFinished: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    if (event == null) return

    val haptics = rememberExpressiveHaptics()
    val hdrController = LocalHdrWindowController.current
    val progress = remember(event.id) { Animatable(0f) }

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(NFC_PRISMATIC_RIPPLE_AGSL) }.getOrNull()
        } else {
            null
        }
    }
    val shaderBrush = remember(shader) { shader?.let { ShaderBrush(it) } }
    val hdrCoreBloom = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HdrGainmapSprites.createRadialBloom(
                sizePx = 144,
                maxRatio = 3.6f,
                coreColor = android.graphics.Color.WHITE,
                midColor = android.graphics.Color.argb(196, 244, 232, 255)
            )
        } else null
    }
    val hdrRingSprite = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HdrGainmapSprites.createShockwaveRing(sizePx = 192, maxRatio = 3.2f)
        } else null
    }
    val additivePaint = remember { HdrGainmapSprites.newAdditivePaint() }

    LaunchedEffect(event.id, reducedMotion) {
        if (reducedMotion) haptics.confirm() else haptics.nfcRipple()
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = if (reducedMotion) NFC_RIPPLE_REDUCED_MS else NFC_RIPPLE_DURATION_MS,
                easing = if (reducedMotion) LinearEasing else RippleExpandEasing
            )
        )
        onFinished(event.id)
    }

    val t = progress.value
    HdrHeadroomEffect(
        tokenId = "nfc_ripple_${event.id}",
        active = !reducedMotion && t < 0.96f,
        desiredHeadroom = if (t < 0.30f) 2.85f else 2.25f
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("nfc_ripple_overlay")
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val minDim = minOf(w, h).coerceAtLeast(1f)
        val ox = event.originUv.x * w
        val oy = event.originUv.y * h
        val maxDistPx = maxOf(
            hypot(ox, oy),
            hypot(w - ox, oy),
            hypot(ox, h - oy),
            hypot(w - ox, h - oy)
        )
        val maxRadiusNorm = (maxDistPx / minDim).coerceAtLeast(0.8f)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null && shaderBrush != null) {
            shader.setFloatUniform("iResolution", w, h)
            shader.setFloatUniform("iOrigin", event.originUv.x, event.originUv.y)
            shader.setFloatUniform("iProgress", t)
            shader.setFloatUniform("iReducedMotion", if (reducedMotion) 1f else 0f)
            shader.setFloatUniform("iMaxRadius", maxRadiusNorm)
            drawRect(brush = shaderBrush)
        } else {
            val inv = 1f - t
            val waveR = (t * maxDistPx * 1.08f).coerceAtLeast(8f)
            drawCircle(
                brush = Brush.radialGradient(
                    0f to Color.White.copy(alpha = (inv * inv * 0.72f).coerceIn(0f, 0.8f)),
                    0.5f to Color(0xFFE0B8FF).copy(alpha = (inv * inv * 0.36f).coerceIn(0f, 0.5f)),
                    1f to Color.Transparent,
                    center = Offset(ox, oy),
                    radius = (minDim * (0.14f + t * 0.28f)).coerceAtLeast(12f)
                ),
                radius = (minDim * (0.14f + t * 0.28f)).coerceAtLeast(12f),
                center = Offset(ox, oy)
            )
            drawCircle(
                color = Color(0xFFD6E4FF).copy(alpha = (inv * 0.68f).coerceIn(0f, 0.7f)),
                radius = waveR,
                center = Offset(ox, oy),
                style = Stroke(width = (minDim * 0.045f * (0.6f + t * 0.6f)).coerceAtLeast(4f))
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            hdrController.isHdrActive &&
            !reducedMotion
        ) {
            val inv = 1f - t
            val coreAlpha = (inv * inv * inv * (t / 0.06f).coerceIn(0f, 1f) * 0.92f).coerceIn(0f, 0.95f)
            val coreRadius = minDim * (0.14f + t * 0.26f)
            val ringRadius = (t * maxDistPx * 1.12f) / 0.78f
            val ringAlpha = (inv * inv * (t / 0.08f).coerceIn(0f, 1f) * 0.78f).coerceIn(0f, 0.85f)
            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                if (hdrCoreBloom != null && coreAlpha > 0.02f) {
                    HdrGainmapSprites.drawCentered(
                        canvas = native,
                        bitmap = hdrCoreBloom,
                        paint = additivePaint,
                        cx = ox,
                        cy = oy,
                        radiusX = coreRadius,
                        alpha = coreAlpha
                    )
                }
                if (hdrRingSprite != null && ringAlpha > 0.02f && ringRadius > 16f) {
                    HdrGainmapSprites.drawCentered(
                        canvas = native,
                        bitmap = hdrRingSprite,
                        paint = additivePaint,
                        cx = ox,
                        cy = oy,
                        radiusX = ringRadius,
                        alpha = ringAlpha
                    )
                }
            }
        }
    }
}

/**
 * Miniature animated preview card for Appearance settings letting users compare
 * Top-edge vs. NFC-coil ripple origins. Supports disabled/greyed-out states cleanly.
 */
@Composable
fun NfcRippleOriginPreviewCard(
    origin: NfcRippleOrigin,
    selected: Boolean,
    enabled: Boolean,
    coilUv: Offset?,
    reducedMotion: Boolean,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "nfc_origin_preview_${origin.name}")
    val animProgress by if (enabled && !reducedMotion) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = RippleExpandEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "nfc_origin_phase"
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0.42f) }
    }

    val effectiveOrigin = remember(origin, coilUv) {
        if (origin == NfcRippleOrigin.NFC_COIL) {
            coilUv ?: Offset(0.5f, 0.42f)
        } else {
            Offset(0.5f, 0.02f)
        }
    }

    val borderColor = when {
        !enabled -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        selected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val containerColor = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainerLow
        selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val primaryAccent = MaterialTheme.colorScheme.primary
    val tertiaryAccent = MaterialTheme.colorScheme.tertiary

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(if (selected && enabled) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .alpha(if (enabled) 1f else 0.50f)
            .semantics {
                role = Role.RadioButton
                this.selected = selected && enabled
            }
            .testTag("nfc_origin_card_${origin.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF14121C))
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Draw a sleek miniature phone silhouette inside the preview viewport.
                    val phoneH = size.height * 0.78f
                    val phoneW = phoneH * 0.56f
                    val left = (size.width - phoneW) * 0.5f
                    val top = (size.height - phoneH) * 0.5f
                    val corner = CornerRadius(10.dp.toPx())

                    drawRoundRect(
                        color = Color(0xFF221F30),
                        topLeft = Offset(left, top),
                        size = Size(phoneW, phoneH),
                        cornerRadius = corner
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.28f),
                        topLeft = Offset(left, top),
                        size = Size(phoneW, phoneH),
                        cornerRadius = corner,
                        style = Stroke(width = 1.4.dp.toPx())
                    )

                    val ox = left + effectiveOrigin.x * phoneW
                    val oy = top + effectiveOrigin.y * phoneH
                    val t = animProgress
                    val inv = 1f - t
                    val maxR = phoneH * 0.88f

                    if (enabled) {
                        val r = 6.dp.toPx() + t * maxR
                        drawCircle(
                            brush = Brush.radialGradient(
                                0f to Color.White.copy(alpha = inv * 0.85f),
                                0.45f to Color(0xFFE7B8FF).copy(alpha = inv * 0.35f),
                                1f to Color.Transparent,
                                center = Offset(ox, oy),
                                radius = (18.dp.toPx() + t * 14.dp.toPx())
                            ),
                            radius = 18.dp.toPx() + t * 14.dp.toPx(),
                            center = Offset(ox, oy)
                        )
                        drawCircle(
                            color = Color(0xFF8BE9FF).copy(alpha = inv * 0.65f),
                            radius = r + 2.5.dp.toPx(),
                            center = Offset(ox, oy),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = inv * 0.88f),
                            radius = r,
                            center = Offset(ox, oy),
                            style = Stroke(width = 2.2.dp.toPx())
                        )
                        drawCircle(
                            color = Color(0xFFFF88C6).copy(alpha = inv * 0.58f),
                            radius = (r - 2.5.dp.toPx()).coerceAtLeast(2f),
                            center = Offset(ox, oy),
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                    } else {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.20f),
                            radius = 16.dp.toPx(),
                            center = Offset(ox, oy),
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }

                    // Origin dot marker
                    drawCircle(
                        color = if (enabled) Color.White else Color.White.copy(alpha = 0.35f),
                        radius = 3.2.dp.toPx(),
                        center = Offset(ox, oy)
                    )
                    if (origin == NfcRippleOrigin.NFC_COIL && enabled) {
                        drawCircle(
                            color = tertiaryAccent.copy(alpha = 0.65f),
                            radius = 7.dp.toPx(),
                            center = Offset(ox, oy),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    } else if (origin == NfcRippleOrigin.TOP_EDGE && enabled) {
                        drawLine(
                            color = primaryAccent.copy(alpha = 0.75f),
                            start = Offset(ox - 8.dp.toPx(), top + 2.dp.toPx()),
                            end = Offset(ox + 8.dp.toPx(), top + 2.dp.toPx()),
                            strokeWidth = 2.dp.toPx()
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = origin.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (selected && enabled) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .border(
                                width = 1.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape
                            )
                    )
                }
            }

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
