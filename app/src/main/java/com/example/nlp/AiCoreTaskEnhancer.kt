package com.example.nlp

import android.os.Build
import android.util.Log
import com.example.data.Project
import com.example.data.toShared
import com.example.shared.NlpParseSource
import com.example.shared.NlpParsedTask
import com.example.shared.OfflineNlpTaskParser
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class AiCoreSupportStatus {
    AVAILABLE,
    DOWNLOADABLE,
    DOWNLOADING,
    UNAVAILABLE,
    UNSUPPORTED_ANDROID
}

data class AiCoreDiagnosticInfo(
    val status: AiCoreSupportStatus,
    val headline: String,
    val summary: String,
    val deviceModel: String,
    val androidVersionLabel: String
)

enum class AiCoreEnhancementState {
    ENHANCED,
    NO_CHANGES,
    UNAVAILABLE,
    TIMED_OUT
}

data class AiCoreEnhanceOutcome(
    val parsedTask: NlpParsedTask,
    val state: AiCoreEnhancementState
)

object AiCoreTaskEnhancer {

    private const val TAG = "AiCoreTaskEnhancer"
    private const val AICORE_TIMEOUT_MS = 8_000L

    fun parseInstant(
        input: String,
        projects: List<Project>,
        nowMillis: Long = System.currentTimeMillis()
    ): NlpParsedTask = OfflineNlpTaskParser.parse(
        input = input,
        projects = projects.map { it.toShared() },
        nowMillis = nowMillis
    )

    suspend fun checkAiCoreSupport(): AiCoreDiagnosticInfo {
        val deviceModel = listOfNotNull(
            Build.MANUFACTURER?.takeIf { it.isNotBlank() },
            Build.MODEL?.takeIf { it.isNotBlank() }
        ).joinToString(" ").ifBlank { "Android Device" }
        val androidLabel = "Android ${Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT} (API ${Build.VERSION.SDK_INT})"

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return AiCoreDiagnosticInfo(
                status = AiCoreSupportStatus.UNSUPPORTED_ANDROID,
                headline = "Offline Engine Active",
                summary = "Android 8.0+ is required for AICore probing. Instant on-device parsing works everywhere.",
                deviceModel = deviceModel,
                androidVersionLabel = androidLabel
            )
        }

        val featureStatus = withContext(Dispatchers.IO) {
            withTimeoutOrNull(2500L) {
                try {
                    Generation.getClient().checkStatus()
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    Log.d(TAG, "AICore status check failed: ${t.message}")
                    null
                }
            }
        }

        val mapped = mapFeatureStatus(featureStatus)
        return when (mapped) {
            AiCoreSupportStatus.AVAILABLE -> AiCoreDiagnosticInfo(
                status = mapped,
                headline = "Android AICore Ready",
                summary = "Gemini Nano is installed and available on this device for phrasing refinement.",
                deviceModel = deviceModel,
                androidVersionLabel = androidLabel
            )
            AiCoreSupportStatus.DOWNLOADABLE -> AiCoreDiagnosticInfo(
                status = mapped,
                headline = "AICore Model Downloadable",
                summary = "This device supports Gemini Nano, and the system model can be downloaded by AICore.",
                deviceModel = deviceModel,
                androidVersionLabel = androidLabel
            )
            AiCoreSupportStatus.DOWNLOADING -> AiCoreDiagnosticInfo(
                status = mapped,
                headline = "AICore Model Downloading",
                summary = "Android AICore is currently downloading the on-device language model in the background.",
                deviceModel = deviceModel,
                androidVersionLabel = androidLabel
            )
            else -> AiCoreDiagnosticInfo(
                status = mapped,
                headline = "AICore Not Detected",
                summary = "On-device AICore is unavailable on this hardware. TaskPulse uses the fast local rule engine seamlessly.",
                deviceModel = deviceModel,
                androidVersionLabel = androidLabel
            )
        }
    }

    internal fun mapFeatureStatus(featureStatus: Int?): AiCoreSupportStatus = when (featureStatus) {
        FeatureStatus.AVAILABLE -> AiCoreSupportStatus.AVAILABLE
        FeatureStatus.DOWNLOADABLE -> AiCoreSupportStatus.DOWNLOADABLE
        FeatureStatus.DOWNLOADING -> AiCoreSupportStatus.DOWNLOADING
        else -> AiCoreSupportStatus.UNAVAILABLE
    }

    /**
     * Enhances an [offlineResult] with on-device Android AICore (ML Kit GenAI Prompt API) when supported
     * and ready on the device, returning both the merged task and an [AiCoreEnhancementState] so UI
     * can display subtle AI status feedback.
     */
    suspend fun enhanceWithAiCoreOutcome(
        rawInput: String,
        projects: List<Project>,
        offlineResult: NlpParsedTask,
        nowMillis: Long = System.currentTimeMillis(),
        enabled: Boolean = true
    ): AiCoreEnhanceOutcome {
        if (!enabled) return AiCoreEnhanceOutcome(offlineResult, AiCoreEnhancementState.UNAVAILABLE)
        val trimmed = rawInput.trim()
        if (trimmed.length < 6 || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return AiCoreEnhanceOutcome(offlineResult, AiCoreEnhancementState.UNAVAILABLE)
        }

        val outcome = withContext(Dispatchers.IO) {
            withTimeoutOrNull(AICORE_TIMEOUT_MS) {
                AiCoreClientHelper.extractTaskJson(trimmed, projects, nowMillis)
            } ?: (null to AiCoreEnhancementState.TIMED_OUT)
        }

        val jsonReply = outcome.first
        if (jsonReply == null) {
            return AiCoreEnhanceOutcome(offlineResult, outcome.second)
        }

        val merged = mergeAiJson(jsonReply, offlineResult, projects)
        val state = if (merged.source == NlpParseSource.AICORE) {
            AiCoreEnhancementState.ENHANCED
        } else {
            AiCoreEnhancementState.NO_CHANGES
        }
        return AiCoreEnhanceOutcome(merged, state)
    }

    /** Backwards-compatible convenience wrapper returning just the merged [NlpParsedTask]. */
    suspend fun enhanceWithAiCore(
        rawInput: String,
        projects: List<Project>,
        offlineResult: NlpParsedTask,
        nowMillis: Long = System.currentTimeMillis(),
        enabled: Boolean = true
    ): NlpParsedTask = enhanceWithAiCoreOutcome(
        rawInput = rawInput,
        projects = projects,
        offlineResult = offlineResult,
        nowMillis = nowMillis,
        enabled = enabled
    ).parsedTask

    internal fun mergeAiJson(
        rawJson: String,
        offline: NlpParsedTask,
        projects: List<Project>
    ): NlpParsedTask {
        val cleanedJson = rawJson
            .replace("```json", "", ignoreCase = true)
            .replace("```", "")
            .substringAfter("{", "")
            .let { if (it.isEmpty()) return offline else "{${it.substringBeforeLast("}", "")}}" }

        val obj = try {
            JSONObject(cleanedJson)
        } catch (_: Exception) {
            return offline
        }

        var changed = false

        val aiTitle = obj.optString("title", "").trim()
        val resolvedTitle = if (
            aiTitle.isNotBlank() &&
            !aiTitle.equals("null", ignoreCase = true) &&
            !aiTitle.contains("#") &&
            !aiTitle.equals(offline.title, ignoreCase = false)
        ) {
            changed = true
            aiTitle
        } else {
            offline.title
        }

        var matchedProjectId = offline.matchedProjectId
        var suggestedProjectName = offline.suggestedProjectName
        if (matchedProjectId == null && suggestedProjectName == null) {
            val aiProject = obj.optString("project", "").trim().removePrefix("#").trim()
            if (aiProject.isNotBlank() && !aiProject.equals("null", ignoreCase = true)) {
                if (aiProject.equals(SharedRecurrenceEngine.INBOX_DISPLAY_NAME, ignoreCase = true)) {
                    matchedProjectId = SharedRecurrenceEngine.INBOX_PROJECT_ID
                } else {
                    val match = OfflineNlpTaskParser.matchProject(aiProject, projects.map { it.toShared() })
                    if (match != null) {
                        matchedProjectId = match.id
                    } else {
                        suggestedProjectName = aiProject
                    }
                }
                changed = true
            }
        }

        var priority = offline.priority
        var priorityExplicit = offline.priorityExplicit
        if (!priorityExplicit) {
            when (obj.optString("priority", "").uppercase(Locale.US)) {
                "HIGH", "URGENT" -> {
                    priority = "HIGH"
                    priorityExplicit = true
                    changed = true
                }
                "LOW" -> {
                    priority = "LOW"
                    priorityExplicit = true
                    changed = true
                }
            }
        }

        var scheduledStartMillis = offline.scheduledStartMillis
        var scheduleHasTime = offline.scheduleHasTime
        val schedDate = obj.optString("scheduleDate", "").trim()
        val schedTime = obj.optString("scheduleTime", "").trim()
        val parsedSched = parseIsoDateTime(schedDate, schedTime, defaultEndOfDay = true)
        if (parsedSched != null && (scheduledStartMillis <= 0L || parsedSched.first != scheduledStartMillis)) {
            scheduledStartMillis = parsedSched.first
            scheduleHasTime = parsedSched.second
            changed = true
        }

        var deadlineMillis = offline.deadlineMillis
        var deadlineHasTime = offline.deadlineHasTime
        val dueDate = obj.optString("deadlineDate", "").trim()
        val dueTime = obj.optString("deadlineTime", "").trim()
        val parsedDue = parseIsoDateTime(dueDate, dueTime, defaultEndOfDay = true)
        if (parsedDue != null && (deadlineMillis <= 0L || parsedDue.first != deadlineMillis)) {
            deadlineMillis = parsedDue.first
            deadlineHasTime = parsedDue.second
            changed = true
        }

        var workPeriods = offline.pomodoroWorkPeriods
        var workMinutes = offline.pomodoroWorkMinutes
        var breakCount = offline.pomodoroBreakCount
        var durationExplicit = offline.durationExplicit
        if (!durationExplicit) {
            val aiMinutes = obj.optInt("durationMinutes", 0).toLong()
            if (aiMinutes in 5L..720L) {
                val (p, m) = OfflineNlpTaskParser.mapTotalMinutesToPomodoro(aiMinutes)
                workPeriods = p
                workMinutes = m
                breakCount = (p - 1L).coerceAtLeast(0L)
                durationExplicit = true
                changed = true
            }
        }

        var recurrenceType = offline.recurrenceType
        var recurrenceDaysMask = offline.recurrenceDaysMask
        var recurrenceIntervalDays = offline.recurrenceIntervalDays
        if (!SharedRecurrenceEngine.isRecurring(recurrenceType, recurrenceDaysMask, recurrenceIntervalDays)) {
            val aiRecType = obj.optString("recurrenceType", "NONE").uppercase(Locale.US)
            when (aiRecType) {
                SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS -> {
                    val daysArr = obj.optJSONArray("recurrenceDays")
                    var mask = 0L
                    if (daysArr != null) {
                        for (i in 0 until daysArr.length()) {
                            val token = daysArr.optString(i, "").trim().uppercase(Locale.US)
                            mask = mask or when {
                                token.startsWith("MON") -> SharedRecurrenceEngine.BIT_MON
                                token.startsWith("TUE") -> SharedRecurrenceEngine.BIT_TUE
                                token.startsWith("WED") -> SharedRecurrenceEngine.BIT_WED
                                token.startsWith("THU") -> SharedRecurrenceEngine.BIT_THU
                                token.startsWith("FRI") -> SharedRecurrenceEngine.BIT_FRI
                                token.startsWith("SAT") -> SharedRecurrenceEngine.BIT_SAT
                                token.startsWith("SUN") -> SharedRecurrenceEngine.BIT_SUN
                                else -> 0L
                            }
                        }
                    }
                    if (mask != 0L) {
                        recurrenceType = SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS
                        recurrenceDaysMask = mask
                        changed = true
                    }
                }
                SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS -> {
                    val interval = obj.optInt("recurrenceIntervalDays", 0).toLong()
                    if (interval in 1L..365L) {
                        recurrenceType = SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS
                        recurrenceIntervalDays = interval
                        changed = true
                    }
                }
            }
        }

        var recurrenceMaxCount = offline.recurrenceMaxCount
        var recurrenceEndAfterDays = offline.recurrenceEndAfterDays
        var recurrenceEndAnchorMillis = offline.recurrenceEndAnchorMillis
        if (recurrenceMaxCount == 0L && recurrenceEndAfterDays == 0L) {
            val aiMaxCount = obj.optInt("recurrenceMaxCount", 0).toLong()
            val aiEndDays = obj.optInt("recurrenceEndAfterDays", 0).toLong()
            if (aiMaxCount in 1L..SharedRecurrenceEngine.MAX_REPEAT_COUNT) {
                recurrenceMaxCount = aiMaxCount
                if (!SharedRecurrenceEngine.isRecurring(recurrenceType, recurrenceDaysMask, recurrenceIntervalDays)) {
                    recurrenceType = SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS
                    recurrenceIntervalDays = 1L
                }
                changed = true
            }
            if (aiEndDays in 1L..SharedRecurrenceEngine.MAX_END_AFTER_DAYS) {
                recurrenceEndAfterDays = aiEndDays
                if (!SharedRecurrenceEngine.isRecurring(recurrenceType, recurrenceDaysMask, recurrenceIntervalDays)) {
                    recurrenceType = SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS
                    recurrenceIntervalDays = 1L
                }
                recurrenceEndAnchorMillis = SharedRecurrenceEngine.resolveEndAnchorMillis(
                    explicitAnchorMillis = 0L,
                    scheduledStartMillis = scheduledStartMillis,
                    nowMillis = System.currentTimeMillis()
                )
                changed = true
            }
        }

        if (!changed) return offline

        return offline.copy(
            title = resolvedTitle,
            matchedProjectId = matchedProjectId,
            suggestedProjectName = suggestedProjectName,
            priority = priority,
            priorityExplicit = priorityExplicit,
            scheduledStartMillis = scheduledStartMillis,
            scheduleHasTime = scheduleHasTime,
            deadlineMillis = deadlineMillis,
            deadlineHasTime = deadlineHasTime,
            pomodoroWorkPeriods = workPeriods,
            pomodoroWorkMinutes = workMinutes,
            pomodoroBreakCount = breakCount,
            durationExplicit = durationExplicit,
            recurrenceType = recurrenceType,
            recurrenceDaysMask = recurrenceDaysMask,
            recurrenceIntervalDays = recurrenceIntervalDays,
            recurrenceMaxCount = recurrenceMaxCount,
            recurrenceEndAfterDays = recurrenceEndAfterDays,
            recurrenceEndAnchorMillis = recurrenceEndAnchorMillis,
            source = NlpParseSource.AICORE
        )
    }

    private fun parseIsoDateTime(
        dateStr: String,
        timeStr: String,
        defaultEndOfDay: Boolean
    ): Pair<Long, Boolean>? {
        if (dateStr.isBlank() || dateStr.equals("null", ignoreCase = true)) return null
        val dateMatch = Regex("""^(\d{4})-(\d{2})-(\d{2})$""").matchEntire(dateStr) ?: return null
        val year = dateMatch.groupValues[1].toInt()
        val month = dateMatch.groupValues[2].toInt() - 1
        val day = dateMatch.groupValues[3].toInt()

        val timeMatch = if (timeStr.isNotBlank() && !timeStr.equals("null", ignoreCase = true)) {
            Regex("""^([01]?\d|2[0-3]):([0-5]\d)$""").matchEntire(timeStr)
        } else null

        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            if (timeMatch != null) {
                set(Calendar.HOUR_OF_DAY, timeMatch.groupValues[1].toInt())
                set(Calendar.MINUTE, timeMatch.groupValues[2].toInt())
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            } else if (defaultEndOfDay) {
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 0)
            } else {
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }
        return if (timeMatch == null && defaultEndOfDay) {
            SharedTimeFormatting.endOfDayForMillis(cal.timeInMillis) to false
        } else {
            cal.timeInMillis to (timeMatch != null)
        }
    }

    private object AiCoreClientHelper {
        suspend fun extractTaskJson(
            rawInput: String,
            projects: List<Project>,
            nowMillis: Long
        ): Pair<String?, AiCoreEnhancementState> {
            return try {
                val model = Generation.getClient()
                val status = model.checkStatus()
                if (status != FeatureStatus.AVAILABLE) {
                    return null to AiCoreEnhancementState.UNAVAILABLE
                }
                val nowStr = SimpleDateFormat("yyyy-MM-dd HH:mm (EEEE)", Locale.US).format(nowMillis)
                val projectNames = projects.take(15).joinToString(", ") { it.name }
                val prompt = buildString {
                    appendLine("You convert messy/conversational user task notes into a clean JSON object.")
                    appendLine("Rules:")
                    appendLine("1. If the user corrects or changes their mind (e.g. 'actually wait... instead'), discard the canceled plan and keep ONLY the final intended action.")
                    appendLine("2. Resolve relative dates and date math against Now (e.g. '18th of this month, two days before that' -> compute exact yyyy-MM-dd).")
                    appendLine("3. Write a crisp, short imperative 'title' (3-8 words) without dates/projects.")
                    appendLine("4. Output ONLY raw JSON, no markdown, no explanation.")
                    appendLine("Keys: title (string), project (string|null), priority (LOW|MEDIUM|HIGH), scheduleDate (yyyy-MM-dd|null), scheduleTime (HH:mm|null), deadlineDate (yyyy-MM-dd|null, also for 'until <date>'), deadlineTime (HH:mm|null), durationMinutes (int|null), recurrenceType (NONE|WEEKLY_DAYS|INTERVAL_DAYS), recurrenceDays (string[] MON..SUN), recurrenceIntervalDays (int|null), recurrenceMaxCount (int|null, e.g. 'for 10 days/times'), recurrenceEndAfterDays (int|null, day span for 'every N days for X days').")
                    append("Now: ").appendLine(nowStr)
                    if (projectNames.isNotBlank()) {
                        append("Existing projects: ").appendLine(projectNames)
                    }
                    append("Input: ").append(rawInput)
                }
                val req = generateContentRequest(TextPart(prompt)) {
                    temperature = 0.1f
                    maxOutputTokens = 320
                }
                val resp = model.generateContent(req)
                val text = resp.candidates.firstOrNull()?.text
                if (text.isNullOrBlank()) {
                    null to AiCoreEnhancementState.NO_CHANGES
                } else {
                    text to AiCoreEnhancementState.NO_CHANGES
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.d(TAG, "AICore prompt skipped/unavailable: ${t.message}")
                null to AiCoreEnhancementState.UNAVAILABLE
            }
        }
    }
}
