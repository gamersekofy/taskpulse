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

object AiCoreTaskEnhancer {

    private const val TAG = "AiCoreTaskEnhancer"
    private const val AICORE_TIMEOUT_MS = 1800L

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
     * and ready on the device. Never blocks longer than [AICORE_TIMEOUT_MS] and gracefully falls back
     * to [offlineResult] on unsupported devices or errors.
     */
    suspend fun enhanceWithAiCore(
        rawInput: String,
        projects: List<Project>,
        offlineResult: NlpParsedTask,
        nowMillis: Long = System.currentTimeMillis(),
        enabled: Boolean = true
    ): NlpParsedTask {
        if (!enabled) return offlineResult
        val trimmed = rawInput.trim()
        if (trimmed.length < 6 || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return offlineResult
        }

        val jsonReply = withContext(Dispatchers.IO) {
            withTimeoutOrNull(AICORE_TIMEOUT_MS) {
                AiCoreClientHelper.extractTaskJson(trimmed, projects, nowMillis)
            }
        } ?: return offlineResult

        return mergeAiJson(jsonReply, offlineResult, projects)
    }

    private fun mergeAiJson(
        rawJson: String,
        offline: NlpParsedTask,
        projects: List<Project>
    ): NlpParsedTask {
        val cleanedJson = rawJson
            .substringAfter("{", "")
            .let { if (it.isEmpty()) return offline else "{${it.substringBeforeLast("}", "")}}" }

        val obj = try {
            JSONObject(cleanedJson)
        } catch (_: Exception) {
            return offline
        }

        var changed = false

        val aiTitle = obj.optString("title", "").trim().take(100)
        val resolvedTitle = if (
            aiTitle.isNotBlank() &&
            aiTitle.length < offline.title.length &&
            !aiTitle.contains("#")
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
        if (scheduledStartMillis <= 0L) {
            val schedDate = obj.optString("scheduleDate", "").trim()
            val schedTime = obj.optString("scheduleTime", "").trim()
            val parsedSched = parseIsoDateTime(schedDate, schedTime, defaultEndOfDay = true)
            if (parsedSched != null) {
                scheduledStartMillis = parsedSched.first
                scheduleHasTime = parsedSched.second
                changed = true
            }
        }

        var deadlineMillis = offline.deadlineMillis
        var deadlineHasTime = offline.deadlineHasTime
        if (deadlineMillis <= 0L) {
            val dueDate = obj.optString("deadlineDate", "").trim()
            val dueTime = obj.optString("deadlineTime", "").trim()
            val parsedDue = parseIsoDateTime(dueDate, dueTime, defaultEndOfDay = true)
            if (parsedDue != null) {
                deadlineMillis = parsedDue.first
                deadlineHasTime = parsedDue.second
                changed = true
            }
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
        ): String? {
            return try {
                val model = Generation.getClient()
                val status = model.checkStatus()
                if (status != FeatureStatus.AVAILABLE) {
                    return null
                }
                val nowStr = SimpleDateFormat("yyyy-MM-dd HH:mm (EEEE)", Locale.US).format(nowMillis)
                val projectNames = projects.take(15).joinToString(", ") { it.name }
                val prompt = buildString {
                    append("Extract task fields as strict JSON with keys: ")
                    append("title (string), project (string|null), priority (LOW|MEDIUM|HIGH), ")
                    append("scheduleDate (yyyy-MM-dd|null), scheduleTime (HH:mm|null), ")
                    append("deadlineDate (yyyy-MM-dd|null), deadlineTime (HH:mm|null), durationMinutes (int|null), ")
                    append("recurrenceType (NONE|WEEKLY_DAYS|INTERVAL_DAYS), recurrenceDays (string[] of MON..SUN), recurrenceIntervalDays (int|null).\n")
                    append("Now: ").append(nowStr).append('\n')
                    if (projectNames.isNotBlank()) {
                        append("Existing projects: ").append(projectNames).append('\n')
                    }
                    append("Input: ").append(rawInput)
                }
                val req = generateContentRequest(TextPart(prompt)) {
                    temperature = 0.1f
                    maxOutputTokens = 256
                }
                val resp = model.generateContent(req)
                resp.candidates.firstOrNull()?.text
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.d(TAG, "AICore prompt skipped/unavailable: ${t.message}")
                null
            }
        }
    }
}
