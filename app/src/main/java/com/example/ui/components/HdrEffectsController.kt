package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Gainmap
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.PowerManager
import android.view.Display
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow

@Immutable
data class HdrDisplayCapability(
    val isSupported: Boolean = false,
    val reportedHdrSdrRatio: Float = 1f
) {
    companion object {
        val Unsupported = HdrDisplayCapability(isSupported = false, reportedHdrSdrRatio = 1f)
    }
}

/**
 * Queries whether the host display can render extended-dynamic-range content.
 * True HDR promotion via COLOR_MODE_HDR + Gainmap requires Android 14 (API 34)+.
 */
fun queryHdrDisplayCapability(context: Context): HdrDisplayCapability {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        return HdrDisplayCapability.Unsupported
    }
    return runCatching {
        val display: Display? = context.findActivity()?.display ?: context.display
        if (display == null) {
            HdrDisplayCapability.Unsupported
        } else {
            val hdr = display.isHdr
            val ratio = if (display.isHdrSdrRatioAvailable) {
                display.hdrSdrRatio.coerceIn(1f, 8f)
            } else if (hdr) {
                2.5f
            } else {
                1f
            }
            HdrDisplayCapability(isSupported = hdr, reportedHdrSdrRatio = ratio)
        }
    }.getOrDefault(HdrDisplayCapability.Unsupported)
}

fun isBatterySaverActive(context: Context): Boolean = runCatching {
    context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
}.getOrDefault(false)

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Ref-counted, lifecycle-aware HDR window mode controller.
 * Keeps COLOR_MODE_HDR strictly scoped to active high-luminance overlays (spotlight, NFC ripple,
 * and deletion sparks) and restores COLOR_MODE_DEFAULT immediately on release, pause/stop,
 * reduced motion, battery saver, or when the user disables HDR glow effects.
 */
class HdrWindowController(
    private val capabilityProvider: () -> HdrDisplayCapability,
    private val isEnabledProvider: () -> Boolean,
    private val isReducedMotionProvider: () -> Boolean,
    private val isPowerSaveProvider: () -> Boolean,
    private val applyMode: (hdrActive: Boolean, desiredHeadroom: Float) -> Unit
) {
    private val activeTokens = LinkedHashMap<String, Float>()
    private var lifecycleActive: Boolean = true
    private var lastAppliedHdr: Boolean = false
    private var lastAppliedHeadroom: Float = 0f

    var isHdrActive: Boolean by mutableStateOf(false)
        private set

    var appliedHeadroom: Float by mutableFloatStateOf(1f)
        private set

    val activeTokenCount: Int get() = activeTokens.size

    fun acquire(tokenId: String, desiredHeadroom: Float) {
        if (tokenId.isBlank()) return
        activeTokens[tokenId] = desiredHeadroom.coerceIn(1f, MAX_ALLOWED_HEADROOM)
        reconcile()
    }

    fun release(tokenId: String) {
        if (activeTokens.remove(tokenId) != null) {
            reconcile()
        }
    }

    fun setLifecycleActive(active: Boolean) {
        if (lifecycleActive == active) return
        lifecycleActive = active
        if (!active) {
            if (lastAppliedHdr || lastAppliedHeadroom != 0f) {
                lastAppliedHdr = false
                lastAppliedHeadroom = 0f
                isHdrActive = false
                appliedHeadroom = 1f
                applyMode(false, 0f)
            }
        } else {
            reconcile()
        }
    }

    fun clearAll() {
        activeTokens.clear()
        reconcile()
    }

    fun refresh() {
        reconcile()
    }

    private fun reconcile() {
        val maxRequested = activeTokens.values.maxOrNull() ?: 1f
        val capability = capabilityProvider()
        val canPromote = lifecycleActive &&
            activeTokens.isNotEmpty() &&
            maxRequested > 1.01f &&
            isEnabledProvider() &&
            !isReducedMotionProvider() &&
            !isPowerSaveProvider() &&
            capability.isSupported

        if (!canPromote) {
            if (lastAppliedHdr || lastAppliedHeadroom != 0f) {
                lastAppliedHdr = false
                lastAppliedHeadroom = 0f
                applyMode(false, 0f)
            }
            isHdrActive = false
            appliedHeadroom = 1f
            return
        }

        // Before a window enters COLOR_MODE_HDR some displays report hdrSdrRatio == 1.0 until
        // headroom is requested; only clamp to the reported ratio once it exceeds 1.25x.
        val reportedCap = if (capability.reportedHdrSdrRatio > 1.25f) {
            capability.reportedHdrSdrRatio
        } else {
            MAX_ALLOWED_HEADROOM
        }
        val targetHeadroom = maxRequested.coerceIn(1.1f, reportedCap.coerceAtMost(MAX_ALLOWED_HEADROOM))
        val headroomChanged = kotlin.math.abs(targetHeadroom - lastAppliedHeadroom) >= 0.08f
        if (!lastAppliedHdr || headroomChanged) {
            lastAppliedHdr = true
            lastAppliedHeadroom = targetHeadroom
            applyMode(true, targetHeadroom)
        }
        isHdrActive = true
        appliedHeadroom = targetHeadroom
    }

    companion object {
        const val MAX_ALLOWED_HEADROOM = 4.2f
        val NoOp = HdrWindowController(
            capabilityProvider = { HdrDisplayCapability.Unsupported },
            isEnabledProvider = { false },
            isReducedMotionProvider = { false },
            isPowerSaveProvider = { false },
            applyMode = { _, _ -> }
        )
    }
}

val LocalHdrWindowController = staticCompositionLocalOf { HdrWindowController.NoOp }

@Composable
fun rememberHdrWindowController(
    enabled: Boolean,
    reducedMotion: Boolean
): HdrWindowController {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val enabledRef = remember { mutableStateOf(enabled) }.apply { value = enabled }
    val reducedRef = remember { mutableStateOf(reducedMotion) }.apply { value = reducedMotion }

    val controller = remember(context) {
        val activity = context.findActivity()
        val initialColorMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            activity?.window?.colorMode ?: ActivityInfo.COLOR_MODE_DEFAULT
        } else {
            ActivityInfo.COLOR_MODE_DEFAULT
        }
        HdrWindowController(
            capabilityProvider = { queryHdrDisplayCapability(context) },
            isEnabledProvider = { enabledRef.value },
            isReducedMotionProvider = { reducedRef.value },
            isPowerSaveProvider = { isBatterySaverActive(context) },
            applyMode = { hdrActive, desiredHeadroom ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val window = activity?.window ?: return@HdrWindowController
                    runCatching {
                        window.colorMode = if (hdrActive) {
                            ActivityInfo.COLOR_MODE_HDR
                        } else {
                            initialColorMode
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                            // 0f restores the framework's default SDR headroom management.
                            window.setDesiredHdrHeadroom(if (hdrActive) desiredHeadroom else 0f)
                        }
                    }
                }
            }
        )
    }

    LaunchedEffect(controller, enabled, reducedMotion) {
        controller.refresh()
    }

    DisposableEffect(controller, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> controller.setLifecycleActive(true)
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> controller.setLifecycleActive(false)
                Lifecycle.Event.ON_DESTROY -> controller.clearAll()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.clearAll()
        }
    }

    return controller
}

/**
 * Declares an active HDR request while [active] is true and releases it on exit/disposal.
 */
@Composable
fun HdrHeadroomEffect(
    tokenId: String,
    active: Boolean,
    desiredHeadroom: Float
) {
    val controller = LocalHdrWindowController.current
    LaunchedEffect(controller, tokenId, active, desiredHeadroom) {
        if (active && desiredHeadroom > 1.01f) {
            controller.acquire(tokenId, desiredHeadroom)
        } else {
            controller.release(tokenId)
        }
    }
    DisposableEffect(controller, tokenId) {
        onDispose { controller.release(tokenId) }
    }
}

/**
 * Procedural Android 14+ Gainmap-backed HDR sprites drawn directly onto the native Canvas with
 * additive blending so SurfaceFlinger reliably allocates extended dynamic range even when raw
 * Compose AGSL ShaderBrush outputs are clamped to [0, 1].
 */
object HdrGainmapSprites {

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun createRadialBloom(
        sizePx: Int = 128,
        maxRatio: Float = 3.8f,
        coreColor: Int = AndroidColor.WHITE,
        midColor: Int = AndroidColor.argb(180, 255, 248, 232)
    ): Bitmap? = runCatching {
        val s = sizePx.coerceIn(32, 256)
        val base = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = s * 0.5f
        Canvas(base).drawCircle(
            c, c, c,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    c, c, c,
                    intArrayOf(coreColor, midColor, AndroidColor.TRANSPARENT),
                    floatArrayOf(0f, 0.34f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        val gain = Bitmap.createBitmap(s, s, Bitmap.Config.ALPHA_8)
        val pixels = ByteArray(s * s)
        for (y in 0 until s) {
            val dy = (y + 0.5f - c) / c
            for (x in 0 until s) {
                val dx = (x + 0.5f - c) / c
                val r2 = dx * dx + dy * dy
                val g = exp(-r2 * 5.2f).coerceIn(0f, 1f)
                pixels[y * s + x] = (g * 255f + 0.5f).toInt().coerceIn(0, 255).toByte()
            }
        }
        gain.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(pixels))
        attachGainmap(base, gain, maxRatio)
        base
    }.getOrNull()

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun createBeamStreak(
        widthPx: Int = 192,
        heightPx: Int = 64,
        maxRatio: Float = 4.2f
    ): Bitmap? = runCatching {
        val w = widthPx.coerceIn(64, 256)
        val h = heightPx.coerceIn(32, 128)
        val base = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val gain = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8)
        val argb = IntArray(w * h)
        val alphaBytes = ByteArray(w * h)
        val cy = h * 0.5f
        for (y in 0 until h) {
            val ny = (y + 0.5f - cy) / cy
            for (x in 0 until w) {
                val nx = x.toFloat() / (w - 1).coerceAtLeast(1)
                // Taper along the beam: bright near projector origin, smoothly flaring outward.
                val halfSpread = 0.08f + nx * 0.48f
                val cross = exp(-((ny / halfSpread).pow(2f)) * 3.6f)
                val along = (1f - exp(-nx * 14f)) * exp(-nx * 2.15f)
                val intensity = (cross * along).coerceIn(0f, 1f)
                val a = (intensity * 255f + 0.5f).toInt().coerceIn(0, 255)
                val warmB = (244 + intensity * 11f).toInt().coerceIn(0, 255)
                argb[y * w + x] = AndroidColor.argb(a, 255, 252, warmB)
                val g = intensity.pow(1.45f)
                alphaBytes[y * w + x] = (g * 255f + 0.5f).toInt().coerceIn(0, 255).toByte()
            }
        }
        base.setPixels(argb, 0, w, 0, 0, w, h)
        gain.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(alphaBytes))
        attachGainmap(base, gain, maxRatio)
        base
    }.getOrNull()

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun createShockwaveRing(
        sizePx: Int = 192,
        maxRatio: Float = 3.2f
    ): Bitmap? = runCatching {
        val s = sizePx.coerceIn(64, 256)
        val base = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val gain = Bitmap.createBitmap(s, s, Bitmap.Config.ALPHA_8)
        val argb = IntArray(s * s)
        val alphaBytes = ByteArray(s * s)
        val c = s * 0.5f
        for (y in 0 until s) {
            val dy = (y + 0.5f - c) / c
            for (x in 0 until s) {
                val dx = (x + 0.5f - c) / c
                val r = hypot(dx, dy)
                val ringDist = (r - 0.78f) / 0.11f
                val band = exp(-(ringDist * ringDist) * 2.2f).coerceIn(0f, 1f)
                val a = (band * 255f + 0.5f).toInt().coerceIn(0, 255)
                // Soft luminous white-lavender HDR rim.
                val red = (248 + band * 7f).toInt().coerceIn(0, 255)
                val green = (240 + band * 15f).toInt().coerceIn(0, 255)
                argb[y * s + x] = AndroidColor.argb(a, red, green, 255)
                val g = band.pow(1.3f)
                alphaBytes[y * s + x] = (g * 255f + 0.5f).toInt().coerceIn(0, 255).toByte()
            }
        }
        base.setPixels(argb, 0, s, 0, 0, s, s)
        gain.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(alphaBytes))
        attachGainmap(base, gain, maxRatio)
        base
    }.getOrNull()

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun attachGainmap(base: Bitmap, gain: Bitmap, maxRatio: Float) {
        val safeRatio = maxRatio.coerceIn(1.2f, 6.0f)
        val gm = Gainmap(gain).apply {
            setRatioMax(safeRatio, safeRatio, safeRatio)
            setMinDisplayRatioForHdrTransition(1.0f)
            setDisplayRatioForFullHdr(safeRatio)
            setEpsilonSdr(0.01f, 0.01f, 0.01f)
            setEpsilonHdr(0.01f, 0.01f, 0.01f)
        }
        base.gainmap = gm
    }

    fun newAdditivePaint(): Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            blendMode = android.graphics.BlendMode.PLUS
        }
    }

    fun drawCentered(
        canvas: Canvas,
        bitmap: Bitmap,
        paint: Paint,
        cx: Float,
        cy: Float,
        radiusX: Float,
        radiusY: Float = radiusX,
        alpha: Float
    ) {
        val a = (alpha.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        if (a <= 1) return
        paint.alpha = a
        val rect = RectF(cx - radiusX, cy - radiusY, cx + radiusX, cy + radiusY)
        canvas.drawBitmap(bitmap, null, rect, paint)
    }
}
