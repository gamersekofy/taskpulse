package com.example.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Project
import com.example.data.WorkItem
import com.example.settings.SpotlightBeamStyle
import com.example.shared.SharedRecurrenceEngine
import com.example.ui.theme.MonoBadgeStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Shared uniform contract driving both spotlight beam styles:
 * - [SpotlightBeamStyle.BLINDING]: narrow high-intensity core with brief HDR entry pulse.
 * - [SpotlightBeamStyle.SOFT]: wider, calm Samsung Health-inspired pastel/warm gradient cone
 *   with minimal blowout and delicate HDR rim/mote accents.
 */
@Immutable
data class SpotlightBeamUniforms(
    val beamIntensity: Float,
    val beamWidth: Float,
    val coreSharpness: Float,
    val peakHdrHeadroom: Float,
    val settledHdrHeadroom: Float,
    val scrimStrength: Float,
    val styleMix: Float
)

fun spotlightBeamUniformsFor(style: SpotlightBeamStyle): SpotlightBeamUniforms = when (style) {
    SpotlightBeamStyle.BLINDING -> SpotlightBeamUniforms(
        beamIntensity = 1.24f,
        beamWidth = 0.21f,
        coreSharpness = 1.38f,
        peakHdrHeadroom = 3.85f,
        settledHdrHeadroom = 2.55f,
        scrimStrength = 0.90f,
        styleMix = 0.0f
    )
    SpotlightBeamStyle.SOFT -> SpotlightBeamUniforms(
        beamIntensity = 0.68f,
        beamWidth = 0.36f,
        coreSharpness = 0.42f,
        peakHdrHeadroom = 1.50f,
        settledHdrHeadroom = 1.32f,
        scrimStrength = 0.72f,
        styleMix = 1.0f
    )
}

/**
 * Pure aspect-aware spotlight geometry shared between AGSL uniforms, HDR Gainmap sprites,
 * and unit tests so both beam styles stay pinned to the exact top-left display corner
 * with balanced width and intensity across portrait, landscape phones, and tablets.
 */
@Immutable
internal data class SpotlightGeometry(
    val originUvX: Float,
    val originUvY: Float,
    val originAspectX: Float,
    val originAspectY: Float,
    val effectiveBeamWidth: Float,
    val landscapeFactor: Float,
    val falloffScale: Float
)

internal fun computeSpotlightGeometry(
    width: Float,
    height: Float,
    beamStyle: SpotlightBeamStyle
): SpotlightGeometry {
    val safeW = width.coerceAtLeast(1f)
    val safeH = height.coerceAtLeast(1f)
    val aspect = safeW / safeH
    val landscapeFactor = smoothstepFloat(0.90f, 1.85f, aspect)
    // Exact top-left corner anchor; portrait Soft tucks flush to (0, 0) matching the AGSL shader.
    val styleMix = if (beamStyle == SpotlightBeamStyle.SOFT) 1.0f else 0.0f
    val portraitSoft = styleMix * (1.0f - landscapeFactor)
    val originUvX = 0.0f
    val originUvY = lerpFloat(0.01f, 0.0f, portraitSoft)
    val originAspectX = 0.5f - aspect * 0.5f
    val originAspectY = originUvY
    val baseWidth = spotlightBeamUniformsFor(beamStyle).beamWidth
    val widthMultiplier = if (beamStyle == SpotlightBeamStyle.BLINDING) {
        lerpFloat(1.0f, (aspect * 0.90f).coerceIn(1.0f, 1.82f), landscapeFactor)
    } else {
        lerpFloat(1.0f, (aspect * 0.72f).coerceIn(1.0f, 1.48f), landscapeFactor)
    }
    val distToCenter = hypot(0.5f - originAspectX, 0.52f - originAspectY).coerceAtLeast(0.50f)
    // Normalize attenuation relative to portrait reference span (~0.58) so landscape stays vivid.
    val falloffScale = (0.58f / distToCenter).coerceIn(0.45f, 1.15f)
    return SpotlightGeometry(
        originUvX = originUvX,
        originUvY = originUvY,
        originAspectX = originAspectX,
        originAspectY = originAspectY,
        effectiveBeamWidth = baseWidth * widthMultiplier,
        landscapeFactor = landscapeFactor,
        falloffScale = falloffScale
    )
}

private fun smoothstepFloat(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/**
 * Brief entry pulse peaking near 0.28s and settling smoothly so the compositor avoids clamping or
 * aggressively dimming the centered SDR task card during the hold phase.
 */
internal fun computeSpotlightEntryPulse(elapsedSec: Float, reducedMotion: Boolean): Float {
    if (reducedMotion || elapsedSec <= 0f) return 0f
    val rise = (elapsedSec / 0.22f).coerceIn(0f, 1f)
    val decay = exp(-((elapsedSec - 0.22f).coerceAtLeast(0f)) * 2.4f)
    return (rise * rise * (3f - 2f * rise) * decay).coerceIn(0f, 1f)
}

private const val DUAL_STYLE_SPOTLIGHT_AGSL = """
    uniform float2 iResolution;
    uniform float iTime;
    uniform float iReveal;
    uniform float beamIntensity;
    uniform float beamWidth;
    uniform float coreSharpness;
    uniform float hdrHeadroom;
    uniform float scrimStrength;
    uniform float styleMix;
    uniform float entryPulse;

    float hash21(float2 p) {
        p = fract(p * float2(127.1, 311.7));
        p += dot(p, p + 34.53);
        return fract(p.x * p.y);
    }

    float shaft(float2 p, float2 origin, float angle, float halfWidth, float soft, float phase, float falloffRate, float forwardEnd) {
        float2 d = p - origin;
        float dist = length(d);
        float2 dir = float2(cos(angle), sin(angle));
        float along = dot(d, dir);
        float perp = abs(dot(d, float2(-dir.y, dir.x)));
        float spread = max(0.042, along * halfWidth);
        float beam = smoothstep(spread + soft, spread * mix(0.16, 0.04, styleMix), perp);
        float forward = smoothstep(-0.02, forwardEnd, along);
        float falloff = exp(-dist * falloffRate);
        float ang = atan(d.y, d.x);
        float streakAmp = mix(0.18, 0.09, styleMix);
        float rays = (1.0 - streakAmp * 1.45)
            + streakAmp * sin(ang * 24.0 + phase + iTime * mix(2.2, 1.15, styleMix))
            + (streakAmp * 0.62) * sin(ang * 43.0 - phase * 1.4 + iTime * mix(3.1, 1.65, styleMix));
        return beam * forward * falloff * rays;
    }

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(iResolution, float2(1.0));
        float aspect = iResolution.x / max(iResolution.y, 1.0);
        float2 p = float2((uv.x - 0.5) * aspect + 0.5, uv.y);

        float landscapeFactor = smoothstep(0.90, 1.85, aspect);
        // Portrait Soft alone tucks its luminous peak flush into the exact (0, 0) corner.
        float portraitSoft = styleMix * (1.0 - landscapeFactor);
        float2 origin = float2(0.5 - aspect * 0.50, mix(0.01, 0.0, portraitSoft));
        float forwardEnd = mix(0.14, 0.035, portraitSoft);
        float widthScale = mix(
            mix(1.0, clamp(aspect * 0.90, 1.0, 1.82), landscapeFactor),
            mix(1.0, clamp(aspect * 0.72, 1.0, 1.48), landscapeFactor),
            styleMix
        );
        float effWidth = beamWidth * widthScale;

        float sway = sin(iTime * mix(1.30, 0.72, styleMix)) * mix(0.042, 0.024, styleMix);
        float2 toCenter = float2(0.5, 0.52) - origin;
        float distToCenter = max(length(toCenter), 0.50);
        float falloffScale = clamp(0.58 / distToCenter, 0.45, 1.15);
        float baseAngle = atan(toCenter.y, toCenter.x) + sway;

        float softEdge = mix(0.11, 0.25, styleMix) * mix(1.0, 1.38, landscapeFactor);
        float falloffRate = mix(0.94, 1.08, styleMix) * falloffScale;
        float sep = mix(0.125, 0.165, styleMix) * mix(1.0, 1.24, landscapeFactor);

        float sWarm = shaft(p, origin, baseAngle - sep, effWidth * 1.04, softEdge, 0.4, falloffRate, forwardEnd);
        float sMid  = shaft(p, origin, baseAngle - 0.01, effWidth * 1.18, softEdge * 1.08, 1.9, falloffRate, forwardEnd);
        float sCool = shaft(p, origin, baseAngle + sep, effWidth * 1.08, softEdge, 3.3, falloffRate, forwardEnd);

        // Tight central luminous streak scaled smoothly in landscape so blinding never looks thin.
        float coreScale = mix(1.0, 1.48, landscapeFactor);
        float coreW = max(0.048, effWidth * mix(0.50, 0.80, styleMix) * coreScale / max(coreSharpness, 0.35));
        float sCore = shaft(p, origin, baseAngle, coreW, mix(0.055, 0.20, styleMix) * mix(1.0, 1.35, landscapeFactor), 0.0, mix(0.84, 1.18, styleMix) * falloffScale, forwardEnd);

        // Blinding palette (vivid prismatic flare + blazing white core).
        float3 bGold = float3(0.98, 0.95, 0.42);
        float3 bRose = float3(1.00, 0.36, 0.72);
        float3 bCyan = float3(0.36, 0.88, 1.00);
        float3 bViolet = float3(0.66, 0.48, 1.00);

        // Soft Samsung Health-inspired palette (calm warm champagne, blush peach, airy sky).
        float3 sChampagne = float3(0.98, 0.91, 0.78);
        float3 sPeach = float3(0.96, 0.76, 0.84);
        float3 sSky = float3(0.68, 0.88, 0.98);
        float3 sLavender = float3(0.78, 0.76, 0.96);

        float3 cWarm = mix(bGold, sChampagne, styleMix);
        float3 cMid  = mix(bRose, sPeach, styleMix);
        float3 cCool = mix(mix(bCyan, bViolet, smoothstep(0.2, 1.0, uv.y)),
                           mix(sSky, sLavender, smoothstep(0.2, 1.0, uv.y)), styleMix);

        float3 beamCol = cWarm * sWarm * mix(0.84, 0.62, styleMix)
            + cMid * sMid * mix(0.78, 0.58, styleMix)
            + cCool * sCool * mix(0.88, 0.64, styleMix);

        float coreBoost = mix(0.98 + entryPulse * 0.55, 0.24 + entryPulse * 0.12, styleMix);
        beamCol += float3(1.0, 0.99, 0.96) * sCore * coreBoost;

        // Soft radial halo directly behind the centered card.
        float2 dc = p - float2(0.5, 0.50);
        float halo = exp(-(dc.x * dc.x * mix(3.4, 2.2, styleMix) + dc.y * dc.y * mix(5.2, 3.0, styleMix)));
        beamCol += mix(float3(1.0, 0.98, 0.94), cMid * 0.5 + cCool * 0.5, mix(0.22, 0.58, styleMix)) *
            halo * mix(0.62, 0.36, styleMix);

        // Luminous source flare anchored directly at the visible top-left corner origin.
        float srcDist = length(p - origin);
        float flareTightness = mix(mix(24.0, 14.0, landscapeFactor), mix(24.0, 6.2, landscapeFactor), styleMix);
        float flare = exp(-srcDist * srcDist * flareTightness);
        float flareAmp = mix(1.10 + entryPulse * 0.45, mix(0.58, 0.78, landscapeFactor), styleMix);
        beamCol += float3(1.0, 0.99, 0.96) * flare * flareAmp;

        // 20 drifting twinkling dust motes caught inside the cone.
        float motes = 0.0;
        for (int i = 0; i < 20; i++) {
            float fi = float(i);
            float2 seed = float2(fi * 1.37 + 0.5, fi * 2.91 + 1.1);
            float mx = fract(hash21(seed) + iTime * (0.026 + 0.018 * hash21(seed + 4.1)));
            float my = fract(hash21(seed + 9.2) - iTime * (0.020 + 0.015 * hash21(seed + 1.3)));
            float2 mp = float2((mx - 0.5) * aspect + 0.5, my);
            float md = length(p - mp);
            float rad = 0.007 + 0.010 * hash21(seed + 6.7);
            float twinkle = 0.36 + 0.64 * sin(iTime * (3.6 + 2.2 * hash21(seed + 2.0)) + fi * 2.1);
            motes += smoothstep(rad, rad * 0.16, md) * twinkle;
        }
        float coneMask = clamp((sWarm + sMid + sCool) * 0.85 + halo * 0.75, 0.0, 1.0);
        beamCol += float3(1.0, 0.98, 0.94) * motes * coneMask * mix(0.95, 0.78, styleMix);

        beamCol *= beamIntensity;

        // Radial/edge vignette for strong contrast around the cone.
        float2 edge = (uv - 0.5) * 2.0;
        float vig = clamp(dot(edge, edge) * 0.52, 0.0, 1.0);
        float3 scrimCol = mix(float3(0.02, 0.02, 0.04), float3(0.06, 0.05, 0.09), styleMix);
        float3 composed = mix(beamCol, scrimCol, vig * scrimStrength * mix(0.55, 0.48, styleMix));

        float hdrGain = max(1.0, hdrHeadroom);
        float dither = (hash21(fragCoord + iTime * 23.0) - 0.5) / 255.0;
        // Soft-clamp for SDR readability while allowing slight extended values when hdrHeadroom > 1.
        float3 sdr = clamp((composed + dither) * iReveal, 0.0, hdrGain);
        float lum = max(composed.r, max(composed.g, composed.b));
        float a = clamp((lum * mix(0.94, 0.78, styleMix) + mix(0.10, 0.06, styleMix) + vig * 0.24 * scrimStrength) * iReveal, 0.0, 1.0);
        return half4(half3(sdr * a), half(a));
    }
"""

internal const val SPOTLIGHT_HOLD_TOTAL_MS = 3450L
internal const val SPOTLIGHT_REDUCED_TOTAL_MS = 520L
internal const val SPOTLIGHT_EXIT_CARD_MS = 600
internal const val SPOTLIGHT_EXIT_STAGE_MS = 760
internal const val SPOTLIGHT_EXIT_REDUCED_MS = 240
internal const val SPOTLIGHT_MAX_CARD_WIDTH_DP = 420

@Composable
fun RandomTaskSpotlightOverlay(
    item: WorkItem,
    project: Project?,
    candidates: List<WorkItem>,
    nowMillis: Long,
    reducedMotion: Boolean,
    beamStyle: SpotlightBeamStyle = SpotlightBeamStyle.BLINDING,
    onFinish: (WorkItem) -> Unit
) {
    val haptics = rememberExpressiveHaptics()
    val hdrController = LocalHdrWindowController.current
    val density = LocalDensity.current.density
    val style = remember(candidates, item.id) { walletCardStyleFor(candidates, item) }
    val uniforms = remember(beamStyle) { spotlightBeamUniformsFor(beamStyle) }
    val badgeVector = project?.icon?.vector ?: Icons.Rounded.Inbox
    val projectLabel = (project?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME).uppercase()
    val expiryTag = remember(item, nowMillis) { formatWalletExpiryTag(item, nowMillis) }
    val cardShape = RoundedCornerShape(30.dp)

    var finished by remember { mutableStateOf(false) }
    fun completeOnce() {
        if (!finished) {
            finished = true
            onFinish(item)
        }
    }

    BackHandler { completeOnce() }
    RegisterWindowEscapeHandler(onDismiss = { completeOnce() })

    val stageAlpha = remember { Animatable(0f) }
    val cardScale = remember { Animatable(if (reducedMotion) 0.92f else 0.34f) }
    val cardAlpha = remember { Animatable(0f) }
    val gleamProgress = remember { Animatable(-0.6f) }
    var elapsedSec by remember { mutableFloatStateOf(0f) }
    var inEntryPulse by remember { mutableStateOf(!reducedMotion) }

    LaunchedEffect(item.id, reducedMotion) {
        launch {
            val startNanos = withFrameNanos { it }
            while (!finished) {
                withFrameNanos { now ->
                    elapsedSec = ((now - startNanos) / 1_000_000_000f).coerceAtLeast(0f)
                }
            }
        }
        if (reducedMotion) haptics.select() else haptics.spotlightSwell()
        val totalMs = if (reducedMotion) SPOTLIGHT_REDUCED_TOTAL_MS else SPOTLIGHT_HOLD_TOTAL_MS
        launch { stageAlpha.animateTo(1f, tween(if (reducedMotion) 120 else 300)) }
        delay(if (reducedMotion) 40L else 220L)
        launch { cardAlpha.animateTo(1f, tween(if (reducedMotion) 120 else 210)) }
        launch {
            if (reducedMotion) {
                cardScale.animateTo(1f, tween(140))
            } else {
                cardScale.animateTo(
                    1f,
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 260f)
                )
            }
        }
        if (!reducedMotion) {
            delay(180L)
            haptics.spotlightReveal()
            launch {
                gleamProgress.animateTo(
                    1.6f,
                    tween(640, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                )
            }
            launch {
                delay(420L)
                inEntryPulse = false
            }
        }
        val remaining = (totalMs - if (reducedMotion) 180L else 640L).coerceAtLeast(160L)
        delay(remaining)
        val exitEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
        val cardExitMs = if (reducedMotion) SPOTLIGHT_EXIT_REDUCED_MS else SPOTLIGHT_EXIT_CARD_MS
        val stageExitMs = if (reducedMotion) SPOTLIGHT_EXIT_REDUCED_MS else SPOTLIGHT_EXIT_STAGE_MS
        if (!reducedMotion) {
            launch { cardScale.animateTo(0.90f, tween(cardExitMs + 40, easing = exitEasing)) }
        }
        launch { cardAlpha.animateTo(0f, tween(cardExitMs, easing = exitEasing)) }
        launch { stageAlpha.animateTo(0f, tween(stageExitMs, easing = exitEasing)) }
        delay(stageExitMs.toLong() + 20L)
        completeOnce()
    }

    val stage = stageAlpha.value
    val requestedHeadroom = if (inEntryPulse) uniforms.peakHdrHeadroom else uniforms.settledHdrHeadroom
    HdrHeadroomEffect(
        tokenId = "random_task_spotlight",
        active = !finished && stage > 0.02f && !reducedMotion,
        desiredHeadroom = requestedHeadroom
    )

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(DUAL_STYLE_SPOTLIGHT_AGSL) }.getOrNull()
        } else {
            null
        }
    }
    val hdrStreakBitmap = remember(beamStyle) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HdrGainmapSprites.createBeamStreak(maxRatio = uniforms.peakHdrHeadroom.coerceAtLeast(1.8f))
        } else null
    }
    val hdrFlareBitmap = remember(beamStyle) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HdrGainmapSprites.createRadialBloom(maxRatio = uniforms.peakHdrHeadroom.coerceAtLeast(1.8f))
        } else null
    }
    val additivePaint = remember { HdrGainmapSprites.newAdditivePaint() }

    val tiltX = if (reducedMotion) 0f else sin(elapsedSec * 2.4f) * 6.5f
    val tiltY = if (reducedMotion) 0f else cos(elapsedSec * 1.85f + PI.toFloat() * 0.2f) * 9.5f
    val entryPulse = computeSpotlightEntryPulse(elapsedSec, reducedMotion)
    val scrimBase = if (beamStyle == SpotlightBeamStyle.SOFT) Color(0xFF0E0C14) else Color(0xFF06060A)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scrimBase.copy(alpha = uniforms.scrimStrength * stage))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { completeOnce() }
            )
            .semantics { contentDescription = "Selected random task ${item.title}. Tap to continue." }
            .testTag("random_task_spotlight_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (stage <= 0.005f) return@Canvas
            val activeHeadroom = if (hdrController.isHdrActive) hdrController.appliedHeadroom else 1f
            drawSpotlightBeamLayer(
                shader = shader,
                uniforms = uniforms,
                beamStyle = beamStyle,
                elapsedSec = elapsedSec,
                reveal = stage,
                entryPulse = entryPulse,
                hdrHeadroom = activeHeadroom
            )

            // Guaranteed Android 14+ HDR peak emission via Gainmap-backed additive sprites.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && hdrController.isHdrActive) {
                val geo = computeSpotlightGeometry(size.width, size.height, beamStyle)
                val ox = geo.originUvX * size.width
                val oy = geo.originUvY * size.height
                val sway = sin(elapsedSec * if (beamStyle == SpotlightBeamStyle.SOFT) 0.72f else 1.30f) *
                    if (beamStyle == SpotlightBeamStyle.SOFT) 0.024f else 0.042f
                val baseAngleRad = atan2(size.height * 0.52f - oy, size.width * 0.5f - ox) + sway
                val diag = hypot(size.width, size.height)
                val native = drawContext.canvas.nativeCanvas
                if (beamStyle == SpotlightBeamStyle.BLINDING) {
                    hdrStreakBitmap?.let { streak ->
                        val streakAlpha = ((0.64f + entryPulse * 0.36f) * stage).coerceIn(0f, 1f)
                        additivePaint.alpha = (streakAlpha * 255f).toInt()
                        val streakHalfH = diag * (0.16f + 0.08f * geo.landscapeFactor)
                        native.save()
                        native.translate(ox, oy)
                        native.rotate(Math.toDegrees(baseAngleRad.toDouble()).toFloat())
                        val dst = android.graphics.RectF(-diag * 0.04f, -streakHalfH, diag * 1.18f, streakHalfH)
                        native.drawBitmap(streak, null, dst, additivePaint)
                        native.restore()
                    }
                    hdrFlareBitmap?.let { flare ->
                        val flareR = diag * (0.24f + 0.04f * geo.landscapeFactor)
                        HdrGainmapSprites.drawCentered(
                            canvas = native,
                            bitmap = flare,
                            paint = additivePaint,
                            cx = ox,
                            cy = oy,
                            radiusX = flareR,
                            radiusY = flareR,
                            alpha = (0.82f + entryPulse * 0.18f) * stage
                        )
                    }
                } else {
                    // Soft style: restrict subtle HDR exclusively to delicate corner specular rim & 5 drifting motes.
                    hdrFlareBitmap?.let { flare ->
                        val softOriginY = lerpFloat(0f, oy, geo.landscapeFactor)
                        val rimR = diag * lerpFloat(0.105f, 0.22f, geo.landscapeFactor)
                        HdrGainmapSprites.drawCentered(
                            canvas = native,
                            bitmap = flare,
                            paint = additivePaint,
                            cx = ox,
                            cy = softOriginY,
                            radiusX = rimR,
                            radiusY = rimR,
                            alpha = (0.34f + 0.14f * geo.landscapeFactor + entryPulse * 0.10f) * stage
                        )
                        for (i in 0 until 5) {
                            val fi = i.toFloat()
                            val mx = ((0.18f + fi * 0.15f + elapsedSec * (0.022f + fi * 0.004f)) % 0.85f) * size.width
                            val my = ((0.22f + (fi * 0.19f) % 0.6f) + sin(elapsedSec * (1.2f + fi * 0.3f)) * 0.03f) * size.height
                            val twinkle = (0.4f + 0.6f * sin(elapsedSec * (2.6f + fi) + fi * 1.7f)).coerceIn(0f, 1f)
                            val r = diag * (0.012f + (i % 2) * 0.006f)
                            HdrGainmapSprites.drawCentered(
                                canvas = native,
                                bitmap = flare,
                                paint = additivePaint,
                                cx = mx,
                                cy = my,
                                radiusX = r,
                                radiusY = r,
                                alpha = 0.42f * twinkle * stage
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .windowInsetsPadding(
                    WindowInsets.navigationBars
                        .union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Horizontal)
                )
                .padding(horizontal = 28.dp)
                .widthIn(max = SPOTLIGHT_MAX_CARD_WIDTH_DP.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    val s = cardScale.value
                    scaleX = s
                    scaleY = s
                    rotationX = tiltX
                    rotationY = tiltY
                    cameraDistance = 16f * density
                    alpha = cardAlpha.value
                }
                .testTag("random_task_spotlight_card"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = cardShape,
                color = style.background,
                contentColor = style.ink,
                shadowElevation = 20.dp,
                border = BorderStroke(
                    1.5.dp,
                    Color.White.copy(alpha = if (beamStyle == SpotlightBeamStyle.SOFT) 0.48f else 0.72f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .drawWithContent {
                        drawContent()
                        val gp = gleamProgress.value
                        if (gp in -0.5f..1.5f) {
                            val cx = size.width * gp
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = if (beamStyle == SpotlightBeamStyle.SOFT) 0.34f else 0.52f),
                                        Color.Transparent
                                    ),
                                    start = Offset(cx - size.width * 0.24f, 0f),
                                    end = Offset(cx + size.width * 0.24f, size.height)
                                )
                            )
                        }
                    }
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
                            fontSize = style.expandedFontSizeSp.sp,
                            letterSpacing = style.expandedLetterSpacingSp.sp,
                            color = style.ink.copy(alpha = 0.16f)
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(start = 16.dp)
                            .offset(y = (style.titleOffsetYDp + 8f).dp)
                            .clearAndSetSemantics {}
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(style.badgeShape)
                                    .background(style.ink),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = badgeVector,
                                    contentDescription = null,
                                    tint = style.background,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = projectLabel,
                                style = MonoBadgeStyle.copy(
                                    color = style.ink.copy(alpha = 0.84f),
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = style.ink.copy(alpha = 0.12f),
                                contentColor = style.ink
                            ) {
                                Text(
                                    text = expiryTag,
                                    style = MonoBadgeStyle.copy(
                                        color = style.ink,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = style.ink,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = "${item.effectiveWorkPeriods}×${item.effectiveWorkMinutes}m focus • ${item.effectiveBreakMinutes}m break",
                            style = MonoBadgeStyle.copy(
                                color = style.ink.copy(alpha = 0.78f),
                                fontWeight = FontWeight.SemiBold
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawSpotlightBeamLayer(
    shader: RuntimeShader?,
    uniforms: SpotlightBeamUniforms,
    beamStyle: SpotlightBeamStyle,
    elapsedSec: Float,
    reveal: Float,
    entryPulse: Float,
    hdrHeadroom: Float
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
        shader.setFloatUniform("iResolution", size.width, size.height)
        shader.setFloatUniform("iTime", elapsedSec)
        shader.setFloatUniform("iReveal", reveal)
        shader.setFloatUniform("beamIntensity", uniforms.beamIntensity)
        shader.setFloatUniform("beamWidth", uniforms.beamWidth)
        shader.setFloatUniform("coreSharpness", uniforms.coreSharpness)
        shader.setFloatUniform("hdrHeadroom", hdrHeadroom)
        shader.setFloatUniform("scrimStrength", uniforms.scrimStrength)
        shader.setFloatUniform("styleMix", uniforms.styleMix)
        shader.setFloatUniform("entryPulse", entryPulse)
        drawRect(brush = ShaderBrush(shader))
    } else if (beamStyle == SpotlightBeamStyle.SOFT) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFAF0D7).copy(alpha = 0.34f * reveal),
                    Color(0xFFF5C2D6).copy(alpha = 0.24f * reveal),
                    Color(0xFFADDFF9).copy(alpha = 0.24f * reveal),
                    Color.Transparent
                ),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height * 0.92f)
            )
        )
    } else {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFFFFFF).copy(alpha = 0.56f * reveal),
                    Color(0xFFF5F04C).copy(alpha = 0.42f * reveal),
                    Color(0xFFFF47AD).copy(alpha = 0.36f * reveal),
                    Color(0xFF47DBFF).copy(alpha = 0.38f * reveal),
                    Color.Transparent
                ),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height * 0.92f)
            )
        )
    }
}

/**
 * Compact live visual preview for Appearance settings illustrating Blinding vs. Soft spotlight
 * beam styles using the exact same shader/uniforms contract.
 */
@Composable
fun SpotlightBeamPreviewCard(
    style: SpotlightBeamStyle,
    selected: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uniforms = remember(style) { spotlightBeamUniformsFor(style) }
    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(DUAL_STYLE_SPOTLIGHT_AGSL) }.getOrNull()
        } else null
    }
    val timeSec = if (reducedMotion) {
        1.2f
    } else {
        val transition = rememberInfiniteTransition(label = "spotlight_preview_${style.name}")
        val t by transition.animateFloat(
            initialValue = 0f,
            targetValue = 6.283f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "spotlight_preview_t"
        )
        t
    }
    val cardShape = RoundedCornerShape(18.dp)
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        shape = cardShape,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        onClick = onClick,
        modifier = modifier.testTag("spotlight_style_option_${style.name.lowercase()}")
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
                    .background(if (style == SpotlightBeamStyle.SOFT) Color(0xFF14111C) else Color(0xFF07070B)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawSpotlightBeamLayer(
                        shader = shader,
                        uniforms = uniforms,
                        beamStyle = style,
                        elapsedSec = timeSec,
                        reveal = 1f,
                        entryPulse = 0.15f,
                        hdrHeadroom = 1f
                    )
                }
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(
                        1.dp,
                        Color.White.copy(alpha = if (style == SpotlightBeamStyle.SOFT) 0.45f else 0.85f)
                    ),
                    modifier = Modifier.size(width = 48.dp, height = 28.dp)
                ) {}
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = style.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (style == SpotlightBeamStyle.BLINDING) "Bright & crisp" else "Calm & pastel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
