package com.example.wear.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.example.shared.SharedProject
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedWorkItem
import com.example.wear.data.WatchProjectIcon
import com.example.wear.data.WatchSpotlightBeamStyle
import com.example.wear.ui.icons.WatchSyncAndEditorIcons
import com.example.wear.ui.theme.WatchJetBrainsMonoFamily
import com.example.wear.ui.theme.rememberWatchHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal data class WatchSpotlightBeamUniforms(
    val beamIntensity: Float,
    val beamWidth: Float,
    val falloffRate: Float,
    val scrimStrength: Float,
    val styleMix: Float
)

internal fun watchSpotlightBeamUniformsFor(style: WatchSpotlightBeamStyle): WatchSpotlightBeamUniforms =
    when (style) {
        WatchSpotlightBeamStyle.BLINDING -> WatchSpotlightBeamUniforms(
            beamIntensity = 1.06f,
            beamWidth = 0.34f,
            falloffRate = 1.12f,
            scrimStrength = 0.94f,
            styleMix = 0.0f
        )
        WatchSpotlightBeamStyle.SOFT -> WatchSpotlightBeamUniforms(
            beamIntensity = 0.72f,
            beamWidth = 0.44f,
            falloffRate = 1.02f,
            scrimStrength = 0.78f,
            styleMix = 1.0f
        )
    }

private const val WATCH_PRISMATIC_SPOTLIGHT_AGSL = """
    uniform float2 iResolution;
    uniform float iTime;
    uniform float iReveal;
    uniform float beamIntensity;
    uniform float beamWidth;
    uniform float falloffRate;
    uniform float styleMix;

    float hash21(float2 p) {
        p = fract(p * float2(123.34, 456.21));
        p += dot(p, p + 45.32);
        return fract(p.x * p.y);
    }

    float shaft(float2 uv, float2 origin, float angle, float halfWidth, float soft, float phase) {
        float2 d = uv - origin;
        float dist = length(d);
        float2 dir = float2(cos(angle), sin(angle));
        float along = dot(d, dir);
        float perp = abs(dot(d, float2(-dir.y, dir.x)));
        float spread = max(0.06, along * halfWidth);
        float beam = smoothstep(spread + soft, spread * mix(0.24, 0.06, styleMix), perp);
        float forward = smoothstep(-0.02, 0.14, along);
        float falloff = exp(-dist * falloffRate);
        float streakAmp = mix(0.20, 0.09, styleMix);
        float rayNoise = (1.0 - streakAmp) + streakAmp * sin(atan(d.y, d.x) * 20.0 + phase + iTime * mix(2.1, 1.1, styleMix));
        return beam * forward * falloff * rayNoise;
    }

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(iResolution, float2(1.0));
        float aspect = iResolution.x / max(iResolution.y, 1.0);
        float2 p = float2((uv.x - 0.5) * aspect + 0.5, uv.y);

        float2 origin = float2(0.14, 0.02);
        float sway = sin(iTime * mix(1.45, 0.72, styleMix)) * mix(0.055, 0.025, styleMix);
        float baseAngle = 0.88 + sway;
        float softEdge = mix(0.12, 0.24, styleMix);

        float sWarm = shaft(p, origin, baseAngle - mix(0.14, 0.18, styleMix), beamWidth, softEdge, 0.3);
        float sMid  = shaft(p, origin, baseAngle, beamWidth * 1.12, softEdge * 1.06, 1.7);
        float sCool = shaft(p, origin, baseAngle + mix(0.15, 0.18, styleMix), beamWidth * 1.02, softEdge, 3.1);

        // Blinding palette (vivid prismatic cone).
        float3 bGold = float3(0.98, 0.92, 0.34);
        float3 bRose = float3(1.00, 0.30, 0.68);
        float3 bCyan = float3(0.28, 0.86, 1.00);

        // Soft Samsung Health-inspired palette (calm champagne, blush peach, airy sky).
        float3 sChampagne = float3(0.98, 0.91, 0.78);
        float3 sPeach = float3(0.96, 0.76, 0.84);
        float3 sSky = float3(0.68, 0.88, 0.98);

        float3 colWarm = mix(bGold, sChampagne, styleMix);
        float3 colMid  = mix(bRose, sPeach, styleMix);
        float3 colCool = mix(bCyan, sSky, styleMix);

        float3 beamCol = colWarm * sWarm * mix(0.86, 0.64, styleMix)
            + colMid * sMid * mix(0.80, 0.58, styleMix)
            + colCool * sCool * mix(0.88, 0.66, styleMix);

        // Soft top-left origin flare so both modes show their luminous corner anchor.
        float srcDist = length(p - origin);
        float flare = exp(-srcDist * srcDist * mix(16.0, 7.5, styleMix));
        beamCol += float3(1.0, 0.98, 0.94) * flare * mix(0.75, 0.48, styleMix);

        float distCenter = length(p - float2(0.5, 0.50));
        float halo = exp(-distCenter * distCenter * mix(7.8, 4.8, styleMix)) * mix(0.60, 0.36, styleMix);
        beamCol += mix(float3(1.0, 0.97, 0.92), colMid * 0.5 + colCool * 0.5, mix(0.20, 0.55, styleMix)) * halo;

        float motes = 0.0;
        for (int i = 0; i < 12; i++) {
            float fi = float(i);
            float2 seed = float2(fi * 1.37, fi * 2.91);
            float mx = fract(hash21(seed) + iTime * (0.04 + 0.02 * hash21(seed + 4.1)));
            float my = fract(hash21(seed + 9.2) - iTime * (0.03 + 0.02 * hash21(seed + 1.3)));
            float2 mp = float2((mx - 0.5) * aspect + 0.5, my);
            float md = length(p - mp);
            float twinkle = 0.45 + 0.55 * sin(iTime * mix(5.0, 2.8, styleMix) + fi * 2.3);
            motes += smoothstep(0.024, 0.004, md) * twinkle;
        }
        float coneMask = clamp(sWarm + sMid + sCool + halo, 0.0, 1.0);
        beamCol += float3(1.0, 0.98, 0.90) * motes * coneMask * mix(0.88, 0.62, styleMix);

        beamCol *= beamIntensity;

        // Round OLED edge vignette
        float vig = smoothstep(0.56, 0.36, length(p - float2(0.5, 0.5)));
        beamCol *= (mix(0.45, 0.54, styleMix) + mix(0.55, 0.46, styleMix) * vig);

        float dither = (hash21(fragCoord + iTime * 19.0) - 0.5) / 255.0;
        float3 finalCol = clamp((beamCol + dither) * iReveal, 0.0, 1.0);
        float a = clamp((max(finalCol.r, max(finalCol.g, finalCol.b)) * mix(0.92, 0.80, styleMix) + mix(0.14, 0.08, styleMix)) * iReveal, 0.0, 1.0);
        return half4(half3(finalCol * a), half(a));
    }
"""

internal const val WATCH_SPOTLIGHT_HOLD_TOTAL_MS = 3450L
internal const val WATCH_SPOTLIGHT_REDUCED_TOTAL_MS = 520L
internal const val WATCH_SPOTLIGHT_EXIT_CARD_MS = 600
internal const val WATCH_SPOTLIGHT_EXIT_STAGE_MS = 760
internal const val WATCH_SPOTLIGHT_EXIT_REDUCED_MS = 240

@Composable
internal fun WatchRandomTaskSpotlightOverlay(
    item: SharedWorkItem,
    project: SharedProject?,
    candidates: List<SharedWorkItem>,
    nowMillis: Long,
    reducedMotion: Boolean,
    beamStyle: WatchSpotlightBeamStyle = WatchSpotlightBeamStyle.BLINDING,
    onFinish: (SharedWorkItem) -> Unit
) {
    val haptics = rememberWatchHaptics()
    val uniforms = remember(beamStyle) { watchSpotlightBeamUniformsFor(beamStyle) }
    val density = LocalDensity.current.density
    val style = remember(candidates, item.id) { watchWalletCardStyleFor(candidates, item) }
    val badgeVector = project?.let { WatchProjectIcon.safeValueOf(it.iconKey).vector }
        ?: WatchSyncAndEditorIcons.Inbox
    val projectLabel = (project?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME).uppercase()
    val expiryTag = remember(item, nowMillis) { formatWatchWalletExpiryTag(item, nowMillis) }
    val cardShape = RoundedCornerShape(22.dp)

    var finished by remember { mutableStateOf(false) }
    fun completeOnce() {
        if (!finished) {
            finished = true
            onFinish(item)
        }
    }

    val stageAlpha = remember { Animatable(0f) }
    val cardScale = remember { Animatable(if (reducedMotion) 0.92f else 0.36f) }
    val cardAlpha = remember { Animatable(0f) }
    val gleamProgress = remember { Animatable(-0.6f) }
    var elapsedSec by remember { mutableFloatStateOf(0f) }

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
        val totalMs = if (reducedMotion) WATCH_SPOTLIGHT_REDUCED_TOTAL_MS else WATCH_SPOTLIGHT_HOLD_TOTAL_MS
        launch { stageAlpha.animateTo(1f, tween(if (reducedMotion) 120 else 280)) }
        delay(if (reducedMotion) 40L else 210L)
        launch { cardAlpha.animateTo(1f, tween(if (reducedMotion) 120 else 200)) }
        launch {
            if (reducedMotion) {
                cardScale.animateTo(1f, tween(140))
            } else {
                cardScale.animateTo(
                    1f,
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 270f)
                )
            }
        }
        if (!reducedMotion) {
            delay(170L)
            haptics.spotlightReveal()
            launch {
                gleamProgress.animateTo(
                    1.6f,
                    tween(620, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                )
            }
        }
        val remaining = (totalMs - if (reducedMotion) 180L else 620L).coerceAtLeast(160L)
        delay(remaining)
        val exitEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
        val cardExitMs = if (reducedMotion) WATCH_SPOTLIGHT_EXIT_REDUCED_MS else WATCH_SPOTLIGHT_EXIT_CARD_MS
        val stageExitMs = if (reducedMotion) WATCH_SPOTLIGHT_EXIT_REDUCED_MS else WATCH_SPOTLIGHT_EXIT_STAGE_MS
        if (!reducedMotion) {
            launch { cardScale.animateTo(0.90f, tween(cardExitMs + 40, easing = exitEasing)) }
        }
        launch { cardAlpha.animateTo(0f, tween(cardExitMs, easing = exitEasing)) }
        launch { stageAlpha.animateTo(0f, tween(stageExitMs, easing = exitEasing)) }
        delay(stageExitMs.toLong() + 20L)
        completeOnce()
    }

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(WATCH_PRISMATIC_SPOTLIGHT_AGSL) }.getOrNull()
        } else {
            null
        }
    }

    val tiltX = if (reducedMotion) 0f else sin(elapsedSec * 2.5f) * 8.5f
    val tiltY = if (reducedMotion) 0f else cos(elapsedSec * 1.9f + PI.toFloat() * 0.2f) * 11.5f
    val stage = stageAlpha.value

    val scrimBase = if (beamStyle == WatchSpotlightBeamStyle.SOFT) Color(0xFF0E0C14) else Color.Black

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
            .testTag("watch_random_spotlight_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (stage <= 0.005f) return@Canvas
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
                shader.setFloatUniform("iResolution", size.width, size.height)
                shader.setFloatUniform("iTime", elapsedSec)
                shader.setFloatUniform("iReveal", stage)
                shader.setFloatUniform("beamIntensity", uniforms.beamIntensity)
                shader.setFloatUniform("beamWidth", uniforms.beamWidth)
                shader.setFloatUniform("falloffRate", uniforms.falloffRate)
                shader.setFloatUniform("styleMix", uniforms.styleMix)
                drawRect(brush = ShaderBrush(shader))
            } else if (beamStyle == WatchSpotlightBeamStyle.SOFT) {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFFAF0D7).copy(alpha = 0.36f * stage),
                            Color(0xFFF5C2D6).copy(alpha = 0.26f * stage),
                            Color(0xFFADDFF9).copy(alpha = 0.24f * stage),
                            Color.Transparent
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height)
                    )
                )
            } else {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFF6E854).copy(alpha = 0.42f * stage),
                            Color(0xFFFF4DAD).copy(alpha = 0.36f * stage),
                            Color(0xFF47DBFF).copy(alpha = 0.38f * stage),
                            Color.Transparent
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height)
                    )
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .graphicsLayer {
                    val s = cardScale.value
                    scaleX = s
                    scaleY = s
                    rotationX = tiltX
                    rotationY = tiltY
                    cameraDistance = 10.5f * density
                    alpha = cardAlpha.value
                }
                .testTag("watch_random_spotlight_card"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                onClick = { completeOnce() },
                shape = cardShape,
                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.6f)),
                colors = CardDefaults.cardColors(
                    containerColor = style.background,
                    contentColor = style.ink
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .drawWithContent {
                        drawContent()
                        val gp = gleamProgress.value
                        if (gp in -0.5f..1.5f) {
                            val cx = size.width * gp
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.46f),
                                        Color.Transparent
                                    ),
                                    start = Offset(cx - size.width * 0.25f, 0f),
                                    end = Offset(cx + size.width * 0.25f, size.height)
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
                            fontSize = 36.sp,
                            color = style.ink.copy(alpha = 0.16f)
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .offset(y = 6.dp)
                            .clearAndSetSemantics {}
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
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
                                    .background(style.ink),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = badgeVector,
                                    contentDescription = null,
                                    tint = style.background,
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
                                    color = style.ink.copy(alpha = 0.8f)
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = expiryTag,
                                style = TextStyle(
                                    fontFamily = WatchJetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 8.5.sp,
                                    color = style.ink.copy(alpha = 0.72f)
                                ),
                                maxLines = 1
                            )
                        }
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = style.ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.effectiveWorkPeriods}×${item.effectiveWorkMinutes}m focus",
                            style = TextStyle(
                                fontFamily = WatchJetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 9.5.sp,
                                color = style.ink.copy(alpha = 0.76f)
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
