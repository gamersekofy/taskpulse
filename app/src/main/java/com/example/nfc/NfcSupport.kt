package com.example.nfc

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.os.Build
import android.provider.Settings
import android.view.Surface
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import com.example.data.NfcTagActionType
import com.example.data.NfcTagRecord
import com.example.settings.NfcRippleOrigin
import java.io.IOException
import java.util.UUID

@Immutable
data class NfcHardwareStatus(
    val hasHardware: Boolean = false,
    val isEnabled: Boolean = false,
    val antennaInfoSupported: Boolean = false,
    val rawCoilPortraitUv: Offset? = null,
    val rawCoilPortraitUvs: List<Offset> = emptyList()
) {
    /**
     * All discovered NFC coil positions in portrait normalized UV space, preserving compatibility
     * with older callers that only populate [rawCoilPortraitUv].
     */
    val effectiveCoilPortraitUvs: List<Offset>
        get() = when {
            rawCoilPortraitUvs.isNotEmpty() -> rawCoilPortraitUvs
            rawCoilPortraitUv != null -> listOf(rawCoilPortraitUv)
            else -> emptyList()
        }

    companion object {
        val Unsupported = NfcHardwareStatus()
    }
}

@Immutable
data class NfcPayload(
    val action: NfcTagActionType,
    val targetId: String = "",
    val tagId: String = ""
)

enum class NfcGuidanceZone {
    BOTTOM,
    TOP,
    CENTER
}

@Immutable
data class NfcGuidancePlacement(
    val zone: NfcGuidanceZone,
    /** Normalized vertical center (0..1) used when [zone] is [NfcGuidanceZone.CENTER]. */
    val centerBiasY: Float = 0.5f,
    /** True when a coil lies close to the top bar so the action/close controls tuck into the card. */
    val dockHeaderInCard: Boolean = false
)

/**
 * Checks whether the device physically declares NFC hardware and exposes a default NfcAdapter.
 */
fun hasNfcHardware(context: Context): Boolean = runCatching {
    val appContext = context.applicationContext
    val hasFeature = appContext.packageManager?.hasSystemFeature(PackageManager.FEATURE_NFC) == true
    hasFeature && NfcAdapter.getDefaultAdapter(appContext) != null
}.getOrDefault(false)

/**
 * Reads live NFC adapter enabled state and all Android 14+ NfcAntennaInfo coil coordinates.
 * Call again on ON_RESUME so toggling NFC in system settings is reflected immediately.
 */
fun queryNfcHardwareStatus(context: Context): NfcHardwareStatus {
    val appContext = context.applicationContext
    val hasFeature = runCatching {
        appContext.packageManager?.hasSystemFeature(PackageManager.FEATURE_NFC) == true
    }.getOrDefault(false)
    if (!hasFeature) return NfcHardwareStatus.Unsupported

    val adapter = runCatching { NfcAdapter.getDefaultAdapter(appContext) }.getOrNull()
        ?: return NfcHardwareStatus.Unsupported

    val enabled = runCatching { adapter.isEnabled }.getOrDefault(false)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        return NfcHardwareStatus(
            hasHardware = true,
            isEnabled = enabled,
            antennaInfoSupported = false,
            rawCoilPortraitUv = null,
            rawCoilPortraitUvs = emptyList()
        )
    }

    val portraitUvs = runCatching {
        val info = adapter.nfcAntennaInfo ?: return@runCatching emptyList()
        val antennas = info.availableNfcAntennas
        if (antennas.isEmpty() || info.deviceWidth <= 0 || info.deviceHeight <= 0) {
            return@runCatching emptyList()
        }
        antennas.mapNotNull { antenna ->
            mapAntennaMmToNormalizedUv(
                locationXMm = antenna.locationX,
                locationYMm = antenna.locationY,
                deviceWidthMm = info.deviceWidth,
                deviceHeightMm = info.deviceHeight,
                displayRotation = Surface.ROTATION_0
            )
        }.distinctBy {
            // Collapse virtually identical HAL entries reported by some OEMs.
            (it.x * 100f).toInt() to (it.y * 100f).toInt()
        }
    }.getOrDefault(emptyList())

    return NfcHardwareStatus(
        hasHardware = true,
        isEnabled = enabled,
        antennaInfoSupported = portraitUvs.isNotEmpty(),
        rawCoilPortraitUv = portraitUvs.firstOrNull(),
        rawCoilPortraitUvs = portraitUvs
    )
}

/**
 * Converts Android 14+ NfcAntennaInfo coordinates (millimeters, origin (0, 0) at bottom-left
 * in upright portrait) into normalized Compose UV coordinates ((0, 0) top-left, (1, 1) bottom-right),
 * rotated for the current [displayRotation] and safely clamped inside the viewport.
 */
fun mapAntennaMmToNormalizedUv(
    locationXMm: Int,
    locationYMm: Int,
    deviceWidthMm: Int,
    deviceHeightMm: Int,
    displayRotation: Int
): Offset? {
    if (deviceWidthMm <= 0 || deviceHeightMm <= 0) return null
    val px = (locationXMm.toFloat() / deviceWidthMm.toFloat()).coerceIn(0.06f, 0.94f)
    val py = (1f - (locationYMm.toFloat() / deviceHeightMm.toFloat())).coerceIn(0.04f, 0.96f)
    return rotatePortraitUv(Offset(px, py), displayRotation)
}

fun rotatePortraitUv(portraitUv: Offset, displayRotation: Int): Offset {
    val px = portraitUv.x.coerceIn(0.04f, 0.96f)
    val py = portraitUv.y.coerceIn(0.04f, 0.96f)
    return when (displayRotation) {
        Surface.ROTATION_90 -> Offset(py, 1f - px)
        Surface.ROTATION_180 -> Offset(1f - px, 1f - py)
        Surface.ROTATION_270 -> Offset(1f - py, px)
        else -> Offset(px, py)
    }
}

/**
 * Resolves all normalized ripple origins for the user's preferred style, safely falling back
 * to the top-center edge (0.5, 0.0) when NFC coil coordinates are unavailable.
 */
fun resolveNfcRippleOrigins(
    preference: NfcRippleOrigin,
    status: NfcHardwareStatus,
    displayRotation: Int
): List<Offset> {
    if (preference == NfcRippleOrigin.NFC_COIL) {
        val portraitUvs = status.effectiveCoilPortraitUvs
        if (portraitUvs.isNotEmpty()) {
            return portraitUvs.map { rotatePortraitUv(it, displayRotation) }
        }
    }
    return listOf(TOP_EDGE_ORIGIN)
}

/**
 * Resolves the primary normalized ripple origin UV for single-origin callers.
 */
fun resolveNfcRippleOrigin(
    preference: NfcRippleOrigin,
    status: NfcHardwareStatus,
    displayRotation: Int
): Offset = resolveNfcRippleOrigins(preference, status, displayRotation).first()

/**
 * Computes the clearest unobstructed vertical region for the NFC write guidance card and action
 * bar so controls never collide with any discovered coil beacon or outline guide (single or dual).
 */
fun computeNfcGuidancePlacement(
    coilOriginsUv: List<Offset>,
    cardHeightFraction: Float = 0.28f,
    topChromeFraction: Float = 0.12f,
    beaconPaddingFraction: Float = 0.09f
): NfcGuidancePlacement {
    if (coilOriginsUv.isEmpty()) {
        return NfcGuidancePlacement(zone = NfcGuidanceZone.BOTTOM, centerBiasY = 0.5f, dockHeaderInCard = false)
    }
    val sortedY = coilOriginsUv
        .map { it.y.coerceIn(0.06f, 0.90f) }
        .sorted()
    val minCoilY = sortedY.first()
    val maxCoilY = sortedY.last()

    val topClear = (minCoilY - beaconPaddingFraction).coerceAtLeast(0f)
    val bottomClear = (1f - (maxCoilY + beaconPaddingFraction)).coerceAtLeast(0f)
    val dockHeaderInCard = minCoilY < (topChromeFraction + beaconPaddingFraction)

    var bestInteriorGap = 0f
    var bestInteriorCenter = 0.5f
    for (i in 0 until sortedY.lastIndex) {
        val start = (sortedY[i] + beaconPaddingFraction).coerceIn(0f, 1f)
        val end = (sortedY[i + 1] - beaconPaddingFraction).coerceIn(0f, 1f)
        val gap = (end - start).coerceAtLeast(0f)
        if (gap > bestInteriorGap) {
            bestInteriorGap = gap
            bestInteriorCenter = (start + end) * 0.5f
        }
    }

    val comfortableHeight = cardHeightFraction.coerceIn(0.18f, 0.55f) + 0.02f
    val zone = when {
        bottomClear >= comfortableHeight -> NfcGuidanceZone.BOTTOM
        topClear >= comfortableHeight && !dockHeaderInCard -> NfcGuidanceZone.TOP
        bestInteriorGap >= comfortableHeight -> NfcGuidanceZone.CENTER
        topClear >= comfortableHeight -> NfcGuidanceZone.TOP
        bestInteriorGap > bottomClear && bestInteriorGap > topClear -> NfcGuidanceZone.CENTER
        topClear > bottomClear -> NfcGuidanceZone.TOP
        else -> NfcGuidanceZone.BOTTOM
    }
    return NfcGuidancePlacement(
        zone = zone,
        centerBiasY = bestInteriorCenter.coerceIn(0.25f, 0.75f),
        dockHeaderInCard = dockHeaderInCard
    )
}

/**
 * Finds an existing saved NFC rule that matches the scanned tag's TaskPulse ID, excluding the
 * rule currently being edited so rewriting the same card doesn't trigger a false duplicate warning.
 */
fun findMatchingNfcRule(
    existingTags: List<NfcTagRecord>,
    existingPayload: NfcPayload?,
    editingTagId: String?
): NfcTagRecord? {
    val existingId = existingPayload?.tagId?.trim().orEmpty()
    if (existingId.isEmpty()) return null
    return existingTags.firstOrNull { it.id == existingId && it.id != editingTagId }
}

val TOP_EDGE_ORIGIN = Offset(0.5f, 0.0f)

fun queryDisplayRotation(context: Context): Int = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        context.display?.rotation ?: Surface.ROTATION_0
    } else {
        @Suppress("DEPRECATION")
        val wm = context.getSystemService(android.view.WindowManager::class.java)
        @Suppress("DEPRECATION")
        wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
    }
}.getOrDefault(Surface.ROTATION_0)

fun openNfcSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_NFC_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

fun extractTagFromIntent(intent: Intent?): Tag? {
    if (intent == null) return null
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
    } else {
        @Suppress("DEPRECATION")
        intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
    }
}

object NfcUriCodec {
    const val SCHEME = "taskpulse"
    const val HOST = "nfc"
    private const val PARAM_ACTION = "action"
    private const val PARAM_TARGET_ID = "targetId"
    private const val PARAM_TAG_ID = "tagId"
    private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

    fun generateTagId(): String = "nfc_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    fun encode(payload: NfcPayload): Uri {
        val builder = Uri.Builder()
            .scheme(SCHEME)
            .authority(HOST)
            .appendQueryParameter(PARAM_ACTION, payload.action.name)
        val target = payload.targetId.trim()
        if (payload.action.requiresTarget && target.isNotEmpty()) {
            builder.appendQueryParameter(PARAM_TARGET_ID, target)
        }
        val tag = payload.tagId.trim()
        if (tag.isNotEmpty()) {
            builder.appendQueryParameter(PARAM_TAG_ID, tag)
        }
        return builder.build()
    }

    fun decode(uri: Uri?): NfcPayload? {
        if (uri == null) return null
        if (uri.scheme != SCHEME || uri.host != HOST) return null
        val rawAction = uri.getQueryParameter(PARAM_ACTION)?.trim().orEmpty()
        val action = NfcTagActionType.entries.firstOrNull { it.name == rawAction } ?: return null
        val targetId = uri.getQueryParameter(PARAM_TARGET_ID)?.trim().orEmpty()
        if (action.requiresTarget && !VALID_ID_REGEX.matches(targetId)) return null
        val tagId = uri.getQueryParameter(PARAM_TAG_ID)?.trim().orEmpty()
            .takeIf { it.isEmpty() || VALID_ID_REGEX.matches(it) }
            ?: ""
        return NfcPayload(
            action = action,
            targetId = if (action.requiresTarget) targetId else "",
            tagId = tagId
        )
    }

    fun buildNdefMessage(context: Context, payload: NfcPayload): NdefMessage {
        val uriRecord = NdefRecord.createUri(encode(payload))
        val aarRecord = NdefRecord.createApplicationRecord(context.packageName)
        return NdefMessage(arrayOf(uriRecord, aarRecord))
    }

    fun readPayloadFromIntent(intent: Intent?): NfcPayload? {
        if (intent == null) return null
        val action = intent.action
        if (action != NfcAdapter.ACTION_NDEF_DISCOVERED &&
            action != NfcAdapter.ACTION_TAG_DISCOVERED &&
            action != NfcAdapter.ACTION_TECH_DISCOVERED &&
            action != Intent.ACTION_VIEW
        ) {
            return null
        }

        decode(intent.data)?.let { return it }

        val rawMessages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, NdefMessage::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES)
                ?.mapNotNull { it as? NdefMessage }
                ?.toTypedArray()
        }
        rawMessages?.forEach { msg ->
            msg.records.forEach { record ->
                decode(record.toUri())?.let { return it }
            }
        }
        return null
    }

    /**
     * Reads any existing TaskPulse NDEF payload currently programmed on [tag] without throwing.
     * Prefers cached NDEF data to avoid unnecessary RF disconnects before writing.
     */
    fun readExistingPayloadFromTag(tag: Tag): NfcPayload? = runCatching {
        val ndef = Ndef.get(tag) ?: return@runCatching null
        val cached = ndef.cachedNdefMessage
        if (cached != null) {
            cached.records.forEach { record ->
                decode(record.toUri())?.let { return@runCatching it }
            }
            return@runCatching null
        }
        ndef.connect()
        try {
            val msg = ndef.ndefMessage ?: return@runCatching null
            msg.records.forEach { record ->
                decode(record.toUri())?.let { return@runCatching it }
            }
            null
        } finally {
            runCatching { ndef.close() }
        }
    }.getOrNull()

    fun writePayloadToTag(tag: Tag, message: NdefMessage): Result<Unit> = runCatching {
        val payloadSize = message.toByteArray().size
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            ndef.connect()
            try {
                if (!ndef.isWritable) {
                    throw IOException("This NFC tag is read-only and can't be written.")
                }
                if (ndef.maxSize < payloadSize) {
                    throw IOException("This NFC tag is too small (${ndef.maxSize} bytes; needs $payloadSize bytes).")
                }
                ndef.writeNdefMessage(message)
            } finally {
                runCatching { ndef.close() }
            }
        } else {
            val formatable = NdefFormatable.get(tag)
                ?: throw IOException("This NFC tag doesn't support NDEF.")
            formatable.connect()
            try {
                formatable.format(message)
            } finally {
                runCatching { formatable.close() }
            }
        }
    }.recoverCatching { error ->
        val friendly = when {
            error.message?.contains("read-only", ignoreCase = true) == true -> error.message!!
            error.message?.contains("too small", ignoreCase = true) == true -> error.message!!
            error.message?.contains("NDEF", ignoreCase = true) == true -> error.message!!
            else -> "Moved away too fast or write failed. Hold the tag steady and try again."
        }
        throw IOException(friendly, error)
    }
}
