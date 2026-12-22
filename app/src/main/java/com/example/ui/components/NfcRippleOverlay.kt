package com.example.ui.components

import android.graphics.RenderEffect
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
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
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
    val originUv: Offset,
    val originUvs: List<Offset> = listOf(originUv)
) {
    val effectiveOriginUvs: List<Offset>
        get() = originUvs.ifEmpty { listOf(originUv) }
}

private val RippleExpandEasing = CubicBezierEasing(0.14f, 0.80f, 0.24f, 1.0f)

/**
 * AirDrop / NameDrop-inspired luminous prismatic shockwave erupting from [iOrigin]
 * (either top-center edge or the Android 14+ NfcAntennaInfo coil position).
 * Uses a thick, lingering glass wavefront with aspect-corrected chromatic dispersion
 * and subtle organic shimmer warp (no film grain), designed to sit cleanly over
 * [nfcRippleContentRefraction] so distorted live UI shines directly through the wave.
 */
private const val NFC_PRISMATIC_RIPPLE_AGSL = """
    uniform float2 iResolution;
    uniform float2 iOrigin0;
    uniform float2 iOrigin1;
    uniform float2 iOrigin2;
    uniform float2 iOrigin3;
    uniform int iOriginCount;
    uniform float iProgress;
    uniform float iReducedMotion;
    uniform float iMaxRadius;
    uniform float iRefRadius;

    half4 evalWave(float2 fragCoord, float2 res, float minDim, float2 originUv, float t, float inv, float maxR, float refR) {
        float2 originPx = originUv * res;
        float2 delta = (fragCoord - originPx) / minDim;
        float dist = length(delta);
        float angle = atan(delta.y, delta.x);

        if (iReducedMotion > 0.5) {
            float softR = mix(0.08, 0.65, t) * maxR;
            float ring = exp(-pow((dist - softR) / 0.16, 2.0)) * sin(t * 3.14159265);
            float3 col = float3(0.92, 0.88, 1.0);
            float a = clamp(ring * 0.55, 0.0, 0.62);
            return half4(col, a);
        }

        float waveRadius = t * maxR * 1.16;
        float travelT = clamp(waveRadius / (refR * 1.16), 0.0, 1.0);
        float travelInv = 1.0 - travelT;
        float warp = sin(angle * 6.0 + travelT * 5.0) * 0.016 * (1.0 - 0.38 * travelT)
                   + cos(angle * 3.0 - travelT * 3.8) * 0.012 * travelInv;
        float d = dist - (waveRadius + warp);

        float bandW = mix(0.135, 0.265, travelT);
        float disp = mix(0.046, 0.088, travelT);
        float rBand = exp(-pow((d + disp * 0.88) / (bandW * 0.78), 2.0));
        float gBand = exp(-pow(d / (bandW * 0.70), 2.0));
        float bBand = exp(-pow((d - disp * 1.08) / (bandW * 0.84), 2.0));

        float3 prism = float3(
            rBand * 1.04 + gBand * 0.36 + bBand * 0.14,
            rBand * 0.34 + gBand * 0.98 + bBand * 0.46,
            rBand * 0.60 + gBand * 0.52 + bBand * 1.10
        );

        float trail = exp(-pow((d + bandW * 0.92) / (bandW * 1.05), 2.0)) * 0.62;
        float3 trailCol = float3(1.0, 0.58, 0.84);

        float ridge = exp(-pow(d / (bandW * 0.34), 2.0)) * 1.04;
        float3 whiteLav = float3(0.99, 0.97, 1.0);

        float echoGap = 0.16 * refR * 0.98;
        float echoR = max(0.0, waveRadius * 0.845 - echoGap);
        float echo = exp(-pow((dist - echoR) / (bandW * 0.58), 2.0)) * 0.40 * smoothstep(0.14, 0.28, travelT);

        float coreFade = pow(travelInv, 2.05) * smoothstep(0.0, 0.06, travelT);
        float coreR = mix(0.14, 0.42, travelT);
        float core = exp(-pow(dist / coreR, 2.0)) * coreFade * 1.08;
        float coreHalo = exp(-pow(dist / (coreR * 1.90), 2.0)) * coreFade * 0.46;

        float fadeOut = smoothstep(0.0, 0.04, travelT) * mix(pow(inv, 0.92), 1.0, 0.18 * (1.0 - t));
        float3 rgb = (prism * 0.78 + trail * trailCol + ridge * whiteLav + echo * float3(0.74, 0.88, 1.0)) * fadeOut
                   + core * float3(1.0, 0.985, 1.0)
                   + coreHalo * float3(0.96, 0.74, 0.98);

        float alpha = clamp(
            (max(max(rBand, gBand), bBand) * 0.54 + ridge * 0.46 + trail * 0.30 + echo * 0.38) * fadeOut
            + core * 0.78
            + coreHalo * 0.36,
            0.0,
            0.84
        );
        return half4(clamp(rgb, 0.0, 1.0), alpha);
    }

    half4 main(float2 fragCoord) {
        float2 res = max(iResolution, float2(1.0, 1.0));
        float minDim = min(res.x, res.y);
        float t = clamp(iProgress, 0.0, 1.0);
        float inv = 1.0 - t;
        float maxR = max(iMaxRadius, 0.8);
        float refR = max(iRefRadius, 0.8);

        half4 acc = evalWave(fragCoord, res, minDim, iOrigin0, t, inv, maxR, refR);
        if (iOriginCount > 1) {
            half4 w1 = evalWave(fragCoord, res, minDim, iOrigin1, t, inv, maxR, refR);
            acc.rgb = max(acc.rgb, w1.rgb);
            acc.a = clamp(acc.a + w1.a * (1.0 - acc.a), 0.0, 0.88);
        }
        if (iOriginCount > 2) {
            half4 w2 = evalWave(fragCoord, res, minDim, iOrigin2, t, inv, maxR, refR);
            acc.rgb = max(acc.rgb, w2.rgb);
            acc.a = clamp(acc.a + w2.a * (1.0 - acc.a), 0.0, 0.88);
        }
        if (iOriginCount > 3) {
            half4 w3 = evalWave(fragCoord, res, minDim, iOrigin3, t, inv, maxR, refR);
            acc.rgb = max(acc.rgb, w3.rgb);
            acc.a = clamp(acc.a + w3.a * (1.0 - acc.a), 0.0, 0.88);
        }
        return half4(acc.rgb * acc.a, acc.a);
    }
"""

/**
 * True radial glass/liquid lens displacement applied directly to the live root UI layer
 * on Android 13+ while an NFC ripple is expanding. Detaches immediately when idle.
 */
private const val NFC_CONTENT_REFRACTION_AGSL = """
    uniform shader content;
    uniform float2 iResolution;
    uniform float2 iOrigin0;
    uniform float2 iOrigin1;
    uniform float2 iOrigin2;
    uniform float2 iOrigin3;
    uniform int iOriginCount;
    uniform float iProgress;
    uniform float iMaxRadius;
    uniform float iRefRadius;

    float3 evalDisplacement(float2 fragCoord, float2 res, float minDim, float2 originUv, float t, float inv, float maxR, float refR) {
        float2 originPx = originUv * res;
        float2 delta = (fragCoord - originPx) / minDim;
        float dist = length(delta);
        float2 dir = dist > 0.0001 ? delta / dist : float2(0.0, 1.0);
        float angle = atan(delta.y, delta.x);

        float waveRadius = t * maxR * 1.16;
        float travelT = clamp(waveRadius / (refR * 1.16), 0.0, 1.0);
        float travelInv = 1.0 - travelT;
        float warp = sin(angle * 6.0 + travelT * 5.0) * 0.016 * (1.0 - 0.38 * travelT)
                   + cos(angle * 3.0 - travelT * 3.8) * 0.012 * travelInv;
        float d = dist - (waveRadius + warp);
        float bandW = mix(0.145, 0.285, travelT);
        float envelope = exp(-pow(d / bandW, 2.0));
        float lensProfile = -sin(clamp(d / bandW, -2.2, 2.2) * 1.65) * envelope;

        float echoGap = 0.16 * refR * 0.98;
        float echoR = max(0.0, waveRadius * 0.845 - echoGap);
        float ed = dist - echoR;
        float echoEnv = exp(-pow(ed / (bandW * 0.62), 2.0)) * smoothstep(0.12, 0.28, travelT);
        float echoProfile = -sin(clamp(ed / (bandW * 0.62), -2.2, 2.2) * 1.55) * echoEnv * 0.42;

        float strength = smoothstep(0.0, 0.04, travelT) * pow(inv, 0.78) * (0.068 * minDim);
        float2 offset = dir * (lensProfile + echoProfile) * strength;
        float caMag = envelope * pow(inv, 0.70) * (0.0095 * minDim);
        return float3(offset.x, offset.y, caMag);
    }

    half4 main(float2 fragCoord) {
        float2 res = max(iResolution, float2(1.0, 1.0));
        float minDim = min(res.x, res.y);
        float t = clamp(iProgress, 0.0, 1.0);
        float inv = 1.0 - t;
        float maxR = max(iMaxRadius, 0.8);
        float refR = max(iRefRadius, 0.8);

        float3 d0 = evalDisplacement(fragCoord, res, minDim, iOrigin0, t, inv, maxR, refR);
        float2 offset = d0.xy;
        float caMag = d0.z;
        float2 caDir = length(d0.xy) > 0.0001 ? normalize(d0.xy) : float2(0.0, 1.0);

        if (iOriginCount > 1) {
            float3 d1 = evalDisplacement(fragCoord, res, minDim, iOrigin1, t, inv, maxR, refR);
            offset += d1.xy;
            caMag = max(caMag, d1.z);
        }
        if (iOriginCount > 2) {
            float3 d2 = evalDisplacement(fragCoord, res, minDim, iOrigin2, t, inv, maxR, refR);
            offset += d2.xy;
            caMag = max(caMag, d2.z);
        }
        if (iOriginCount > 3) {
            float3 d3 = evalDisplacement(fragCoord, res, minDim, iOrigin3, t, inv, maxR, refR);
            offset += d3.xy;
            caMag = max(caMag, d3.z);
        }

        float maxShift = 0.095 * minDim;
        float shiftLen = length(offset);
        if (shiftLen > maxShift) {
            offset *= (maxShift / shiftLen);
        }
        float2 ca = caDir * caMag;
        float2 uvR = clamp(fragCoord + offset + ca, float2(0.5), res - float2(0.5));
        float2 uvG = clamp(fragCoord + offset,      float2(0.5), res - float2(0.5));
        float2 uvB = clamp(fragCoord + offset - ca, float2(0.5), res - float2(0.5));

        half4 cG = content.eval(uvG);
        half r = content.eval(uvR).r;
        half b = content.eval(uvB).b;
        return half4(r, cG.g, b, cG.a);
    }
"""

internal const val NFC_RIPPLE_DURATION_MS = 1850
internal const val NFC_RIPPLE_REDUCED_MS = 480
internal const val NFC_REFRACTION_MAX_DISPLACEMENT_RATIO = 0.068f
internal const val NFC_RIPPLE_REF_RADIUS_NORM = 1.32f

internal fun computeNfcRippleDurationMs(
    originUv: Offset,
    widthPx: Float,
    heightPx: Float,
    reducedMotion: Boolean
): Int {
    if (reducedMotion) return NFC_RIPPLE_REDUCED_MS
    if (widthPx <= 0f || heightPx <= 0f) return NFC_RIPPLE_DURATION_MS
    val minDim = minOf(widthPx, heightPx).coerceAtLeast(1f)
    val ox = originUv.x * widthPx
    val oy = originUv.y * heightPx
    val maxDistPx = maxOf(
        hypot(ox, oy),
        hypot(widthPx - ox, oy),
        hypot(ox, heightPx - oy),
        hypot(widthPx - ox, heightPx - oy)
    )
    val maxRadiusNorm = (maxDistPx / minDim).coerceAtLeast(0.8f)
    val ratio = (maxRadiusNorm / NFC_RIPPLE_REF_RADIUS_NORM).coerceIn(0.88f, 1.72f)
    return (NFC_RIPPLE_DURATION_MS * ratio).toInt()
}

/**
 * Applies a live Android 13+ AGSL radial shockwave refraction effect to the underlying app content
 * strictly while [event] is animating. Returns unchanged [this] with zero overhead when idle.
 */
@Composable
fun Modifier.nfcRippleContentRefraction(
    event: NfcRippleEvent?,
    progress: Float,
    reducedMotion: Boolean
): Modifier {
    if (event == null || reducedMotion || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return this
    }
    val shader = remember {
        runCatching { RuntimeShader(NFC_CONTENT_REFRACTION_AGSL) }.getOrNull()
    } ?: return this
    return this.graphicsLayer {
        val w = size.width
        val h = size.height
        val active = progress > 0.002f && progress < 0.996f && w > 0f && h > 0f
        if (!active) {
            renderEffect = null
            return@graphicsLayer
        }
        val origins = event.effectiveOriginUvs.take(4)
        val minDim = minOf(w, h).coerceAtLeast(1f)
        val maxDistPx = origins.maxOf { uv ->
            val ox = uv.x * w
            val oy = uv.y * h
            maxOf(
                hypot(ox, oy),
                hypot(w - ox, oy),
                hypot(ox, h - oy),
                hypot(w - ox, h - oy)
            )
        }
        shader.setFloatUniform("iResolution", w, h)
        shader.bindOrigins(origins)
        shader.setFloatUniform("iProgress", progress.coerceIn(0f, 1f))
        shader.setFloatUniform("iMaxRadius", (maxDistPx / minDim).coerceAtLeast(0.8f))
        shader.setFloatUniform("iRefRadius", NFC_RIPPLE_REF_RADIUS_NORM)
        renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
    }
}

private fun RuntimeShader.bindOrigins(origins: List<Offset>) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val clamped = origins.take(4).ifEmpty { listOf(Offset(0.5f, 0f)) }
    val o0 = clamped[0]
    val o1 = clamped.getOrElse(1) { o0 }
    val o2 = clamped.getOrElse(2) { o0 }
    val o3 = clamped.getOrElse(3) { o0 }
    setFloatUniform("iOrigin0", o0.x, o0.y)
    setFloatUniform("iOrigin1", o1.x, o1.y)
    setFloatUniform("iOrigin2", o2.x, o2.y)
    setFloatUniform("iOrigin3", o3.x, o3.y)
    setIntUniform("iOriginCount", clamped.size)
}

/**
 * Full-screen non-intercepting prismatic NFC ripple overlay with Android 14+ HDR Gainmap peak
 * bloom on the origin eruption and expanding shockwave ring.
 */
@Composable
fun NfcRippleOverlay(
    event: NfcRippleEvent?,
    reducedMotion: Boolean,
    onProgressChanged: (Float) -> Unit = {},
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

    val context = androidx.compose.ui.platform.LocalContext.current
    val durationMs = remember(event.id, event.originUv, reducedMotion, context) {
        val dm = context.resources.displayMetrics
        computeNfcRippleDurationMs(
            originUv = event.originUv,
            widthPx = dm.widthPixels.toFloat(),
            heightPx = dm.heightPixels.toFloat(),
            reducedMotion = reducedMotion
        )
    }

    LaunchedEffect(event.id, reducedMotion, durationMs) {
        if (reducedMotion) haptics.confirm() else haptics.nfcRipple()
        onProgressChanged(0f)
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMs,
                easing = if (reducedMotion) LinearEasing else RippleExpandEasing
            )
        ) {
            onProgressChanged(value)
        }
        onProgressChanged(0f)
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
        val origins = event.effectiveOriginUvs.take(4)
        val minDim = minOf(w, h).coerceAtLeast(1f)
        val maxDistPx = origins.maxOf { uv ->
            val ox = uv.x * w
            val oy = uv.y * h
            maxOf(
                hypot(ox, oy),
                hypot(w - ox, oy),
                hypot(ox, h - oy),
                hypot(w - ox, h - oy)
            )
        }
        val maxRadiusNorm = (maxDistPx / minDim).coerceAtLeast(0.8f)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null && shaderBrush != null) {
            shader.setFloatUniform("iResolution", w, h)
            shader.bindOrigins(origins)
            shader.setFloatUniform("iProgress", t)
            shader.setFloatUniform("iReducedMotion", if (reducedMotion) 1f else 0f)
            shader.setFloatUniform("iMaxRadius", maxRadiusNorm)
            shader.setFloatUniform("iRefRadius", NFC_RIPPLE_REF_RADIUS_NORM)
            drawRect(brush = shaderBrush)
        } else {
            val inv = 1f - t
            val waveR = (t * maxDistPx * 1.14f).coerceAtLeast(10f)
            origins.forEach { originUv ->
                val center = Offset(originUv.x * w, originUv.y * h)
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to Color.White.copy(alpha = (inv * inv * 0.72f).coerceIn(0f, 0.8f)),
                        0.5f to Color(0xFFE0B8FF).copy(alpha = (inv * inv * 0.42f).coerceIn(0f, 0.55f)),
                        1f to Color.Transparent,
                        center = center,
                        radius = (minDim * (0.18f + t * 0.36f)).coerceAtLeast(14f)
                    ),
                    radius = (minDim * (0.18f + t * 0.36f)).coerceAtLeast(14f),
                    center = center
                )
                drawCircle(
                    color = Color(0xFFD6E4FF).copy(alpha = (inv * 0.68f).coerceIn(0f, 0.72f)),
                    radius = waveR,
                    center = center,
                    style = Stroke(width = (minDim * 0.085f * (0.65f + t * 0.65f)).coerceAtLeast(8f))
                )
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            hdrController.isHdrActive &&
            !reducedMotion
        ) {
            val inv = 1f - t
            val coreAlpha = (inv * inv * (t / 0.06f).coerceIn(0f, 1f) * 0.88f).coerceIn(0f, 0.92f)
            val coreRadius = minDim * (0.18f + t * 0.34f)
            val ringRadius = (t * maxDistPx * 1.16f) / 0.76f
            val ringAlpha = (inv * inv * (t / 0.08f).coerceIn(0f, 1f) * 0.82f).coerceIn(0f, 0.88f)
            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                origins.forEach { originUv ->
                    val ox = originUv.x * w
                    val oy = originUv.y * h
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
