package com.example.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.Project
import com.example.data.WorkItem
import com.example.shared.SharedRecurrenceEngine
import com.example.ui.theme.MonoBadgeStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val PRISMATIC_SPOTLIGHT_AGSL = """
    uniform float2 iResolution;
    uniform float iTime;
    uniform float iReveal;

    float hash21(float2 p) {
        p = fract(p * float2(127.1, 311.7));
        p += dot(p, p + 34.53);
        return fract(p.x * p.y);
    }

    float shaft(float2 p, float2 origin, float angle, float halfWidth, float soft, float phase) {
        float2 d = p - origin;
        float dist = length(d);
        float2 dir = float2(cos(angle), sin(angle));
        float along = dot(d, dir);
        float perp = abs(dot(d, float2(-dir.y, dir.x)));
        float spread = max(0.055, along * halfWidth);
        float beam = smoothstep(spread + soft, spread * 0.22, perp);
        float forward = smoothstep(-0.02, 0.14, along);
        float falloff = exp(-dist * 1.02);
        float ang = atan(d.y, d.x);
        float rays = 0.72
            + 0.17 * sin(ang * 24.0 + phase + iTime * 2.2)
            + 0.11 * sin(ang * 41.0 - phase * 1.4 + iTime * 3.1);
        return beam * forward * falloff * rays;
    }

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(iResolution, float2(1.0));
        float aspect = iResolution.x / max(iResolution.y, 1.0);
        float2 p = float2((uv.x - 0.5) * aspect + 0.5, uv.y);

        float2 origin = float2(0.5 - aspect * 0.42, -0.10);
        float sway = sin(iTime * 1.35) * 0.048;
        float2 toCenter = normalize(float2(0.5, 0.52) - origin);
        float baseAngle = atan(toCenter.y, toCenter.x) + sway;

        float sGold = shaft(p, origin, baseAngle - 0.135, 0.24, 0.12, 0.4);
        float sRose = shaft(p, origin, baseAngle - 0.015, 0.28, 0.13, 1.9);
        float sCyan = shaft(p, origin, baseAngle + 0.120, 0.25, 0.12, 3.3);
        float sCore = shaft(p, origin, baseAngle,         0.15, 0.09, 0.0);

        float3 colGold = float3(0.96, 0.94, 0.30);
        float3 colRose = float3(1.00, 0.28, 0.68);
        float3 colCyan = float3(0.28, 0.86, 1.00);
        float3 colViolet = float3(0.62, 0.42, 1.00);

        float3 beamCol = colGold * sGold * 0.88
            + colRose * sRose * 0.82
            + mix(colCyan, colViolet, smoothstep(0.2, 1.0, uv.y)) * sCyan * 0.92
            + float3(1.0, 0.98, 0.93) * sCore * 0.34;

        // Luminous volumetric bloom directly behind the centered card
        float2 dc = p - float2(0.5, 0.50);
        float halo = exp(-(dc.x * dc.x * 3.8 + dc.y * dc.y * 5.6)) * 0.58;
        beamCol += mix(float3(1.0, 0.97, 0.90), colRose * 0.5 + colCyan * 0.5, 0.24) * halo;

        // Warm source flare at top-left projector corner
        float srcDist = length(p - origin);
        beamCol += float3(1.0, 0.99, 0.95) * exp(-srcDist * srcDist * 28.0) * 0.85;

        // 20 drifting twinkling dust motes caught inside the cone
        float motes = 0.0;
        for (int i = 0; i < 20; i++) {
            float fi = float(i);
            float2 seed = float2(fi * 1.37 + 0.5, fi * 2.91 + 1.1);
            float mx = fract(hash21(seed) + iTime * (0.032 + 0.022 * hash21(seed + 4.1)));
            float my = fract(hash21(seed + 9.2) - iTime * (0.025 + 0.018 * hash21(seed + 1.3)));
            float2 mp = float2((mx - 0.5) * aspect + 0.5, my);
            float md = length(p - mp);
            float rad = 0.008 + 0.011 * hash21(seed + 6.7);
            float twinkle = 0.38 + 0.62 * sin(iTime * (4.0 + 2.5 * hash21(seed + 2.0)) + fi * 2.1);
            motes += smoothstep(rad, rad * 0.18, md) * twinkle;
        }
        float coneMask = clamp((sGold + sRose + sCyan) * 0.9 + halo * 0.8, 0.0, 1.0);
        beamCol += float3(1.0, 0.98, 0.92) * motes * coneMask * 0.95;

        float dither = (hash21(fragCoord + iTime * 23.0) - 0.5) / 255.0;
        float3 finalCol = clamp((beamCol + dither) * iReveal, 0.0, 1.0);
        float a = clamp((max(finalCol.r, max(finalCol.g, finalCol.b)) * 0.94 + 0.08) * iReveal, 0.0, 1.0);
        return half4(half3(finalCol * a), half(a));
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
    onFinish: (WorkItem) -> Unit
) {
    val haptics = rememberExpressiveHaptics()
    val density = LocalDensity.current.density
    val style = remember(candidates, item.id) { walletCardStyleFor(candidates, item) }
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

    LaunchedEffect(item.id, reducedMotion) {
        launch {
            val startNanos = withFrameNanos { it }
            while (!finished) {
                withFrameNanos { now ->
                    elapsedSec = ((now - startNanos) / 1_000_000_000f).coerceAtLeast(0f)
                }
            }
        }
        haptics.select()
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
            haptics.confirm()
            launch {
                gleamProgress.animateTo(
                    1.6f,
                    tween(640, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                )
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

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(PRISMATIC_SPOTLIGHT_AGSL) }.getOrNull()
        } else {
            null
        }
    }

    val tiltX = if (reducedMotion) 0f else sin(elapsedSec * 2.4f) * 6.5f
    val tiltY = if (reducedMotion) 0f else cos(elapsedSec * 1.85f + PI.toFloat() * 0.2f) * 9.5f
    val stage = stageAlpha.value

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07070B).copy(alpha = 0.88f * stage))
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
                shader.setFloatUniform("iResolution", size.width, size.height)
                shader.setFloatUniform("iTime", elapsedSec)
                shader.setFloatUniform("iReveal", stage)
                drawRect(brush = ShaderBrush(shader))
            } else {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFF5F04C).copy(alpha = 0.42f * stage),
                            Color(0xFFFF47AD).copy(alpha = 0.36f * stage),
                            Color(0xFF47DBFF).copy(alpha = 0.40f * stage),
                            Color.Transparent
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height * 0.92f)
                    )
                )
            }
        }

        Column(
            modifier = Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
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
                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.65f)),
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
                                        Color.White.copy(alpha = 0.48f),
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
