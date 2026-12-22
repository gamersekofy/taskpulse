package com.example.nlp

import android.os.Build
import android.util.Log
import com.example.data.Project
import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.data.toShared
import com.example.shared.NlpParseSource
import com.example.shared.NlpParsedTask
import com.example.shared.OfflineNlpTaskParser
import com.example.shared.ProjectStatsCalculator
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkspaceFilter
import com.example.shared.TodayProgressCalculator
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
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

data class AiWorkloadInsight(
    val recommendedItemId: String?,
    val recommendedTitle: String?,
    val headline: String,
    val rationale: String,
    val totalPlannedMinutes: Long,
    val usedAiCore: Boolean
)

data class AiFocusCoaching(
    val headline: String,
    val message: String,
    val usedAiCore: Boolean
)

data class AiCoreChatTurn(
    val isUser: Boolean,
    val text: String
)

data class AiCoreChatResult(
    val intent: String,
    val replyText: String,
    val taskInputs: List<String> = emptyList(),
    val usedAiCore: Boolean = false,
    val fallbackReason: String? = null
)

object AiCoreTaskEnhancer {

    private const val TAG = "AiCoreTaskEnhancer"
    private const val AICORE_TIMEOUT_MS = 8_000L
    private const val AICORE_CHAT_TIMEOUT_MS = 20_000L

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
        val androidLabel = "Android ${Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT}"

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return AiCoreDiagnosticInfo(
                status = AiCoreSupportStatus.UNSUPPORTED_ANDROID,
                headline = "On-device AI unavailable",
                summary = "This Android version doesn't support on-device AI. Task parsing still works offline.",
                deviceModel = deviceModel,
                androidVersionLabel = androidLabel
            )
        }

        val featureStatus = withContext(Dispatchers.IO) {
            withTimeoutOrNull(4_000L) {
                try {
                    Generation.getClient().checkStatus()
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    Log.d(TAG, "On-device AI status check failed: ${t.message}")
                    null
                }
            }
        }

        val mapped = mapFeatureStatus(featureStatus)
        return when (mapped) {
            AiCoreSupportStatus.AVAILABLE -> AiCoreDiagnosticInfo(
                status = mapped,
                headline = "On-device AI ready",
                summary = "Installed and ready for suggestions and task cleanup.",
                deviceModel = deviceModel,
                androidVersionLabel = androidLabel
            )
            AiCoreSupportStatus.DOWNLOADABLE -> AiCoreDiagnosticInfo(
                status = mapped,
                headline = "Model available",
                summary = "Supported on this device once the system downloads the model.",
                deviceModel = deviceModel,
                androidVersionLabel = androidLabel
            )
            AiCoreSupportStatus.DOWNLOADING -> AiCoreDiagnosticInfo(
                status = mapped,
                headline = "Downloading model",
                summary = "The on-device AI model is downloading in the background.",
                deviceModel = deviceModel,
                androidVersionLabel = androidLabel
            )
            else -> AiCoreDiagnosticInfo(
                status = mapped,
                headline = "On-device AI unavailable",
                summary = "Not supported on this device. Task parsing still works offline.",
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
        private suspend fun safeTokenLimit(model: GenerativeModel): Int =
            runCatching { model.getTokenLimit() }.getOrDefault(DEFAULT_TOKEN_LIMIT).coerceAtLeast(512)

        private suspend fun fitsTokenBudget(
            model: GenerativeModel,
            prompt: String,
            outputTokens: Int,
            tokenLimit: Int
        ): Boolean {
            val inputTokens = runCatching {
                val probeReq = generateContentRequest(TextPart(prompt)) {}
                model.countTokens(probeReq).totalTokens
            }.getOrElse {
                estimateTokenCount(prompt)
            }
            return inputTokens + outputTokens <= tokenLimit
        }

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
                val projectNames = projects.take(12).joinToString(", ") { it.name.take(32) }
                val prompt = buildString {
                    appendLine("Convert the user task note into raw JSON only (no markdown, no explanation).")
                    appendLine("If the user changes their mind, keep ONLY the final intended task.")
                    appendLine("Resolve relative dates against Now as yyyy-MM-dd. Keep title crisp (3-8 words).")
                    appendLine("Keys: title, project, priority (LOW|MEDIUM|HIGH), scheduleDate, scheduleTime (HH:mm), deadlineDate, deadlineTime (HH:mm), durationMinutes (int), recurrenceType (NONE|WEEKLY_DAYS|INTERVAL_DAYS), recurrenceDays (MON..SUN[]), recurrenceIntervalDays (int), recurrenceMaxCount (int), recurrenceEndAfterDays (int).")
                    append("Now: ").appendLine(nowStr)
                    if (projectNames.isNotBlank()) {
                        append("Projects: ").appendLine(projectNames)
                    }
                    append("Input: ").append(rawInput.take(600))
                }
                val tokenLimit = safeTokenLimit(model)
                val targetOut = SAFE_QUICK_ADD_OUTPUT_TOKENS
                val effectivePrompt = if (fitsTokenBudget(model, prompt, targetOut, tokenLimit)) {
                    prompt
                } else {
                    trimPromptToCharBudget(prompt, ((tokenLimit - targetOut).coerceAtLeast(180) * 3))
                }
                val req = generateContentRequest(TextPart(effectivePrompt)) {
                    temperature = 0.1f
                    maxOutputTokens = targetOut
                }
                val text = runCatching {
                    model.generateContent(req).candidates.firstOrNull()?.text
                }.getOrElse { firstErr ->
                    if (firstErr is CancellationException) throw firstErr
                    Log.w(TAG, "AICore Quick Add attempt 1 failed: ${describeAiCoreError(firstErr)}", firstErr)
                    val compactReq = generateContentRequest(TextPart(effectivePrompt.take(700))) {
                        temperature = 0.2f
                        maxOutputTokens = RETRY_OUTPUT_TOKENS
                    }
                    model.generateContent(compactReq).candidates.firstOrNull()?.text
                }
                if (text.isNullOrBlank()) {
                    null to AiCoreEnhancementState.NO_CHANGES
                } else {
                    text to AiCoreEnhancementState.NO_CHANGES
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(TAG, "AICore Quick Add failed: ${describeAiCoreError(t)}", t)
                null to AiCoreEnhancementState.UNAVAILABLE
            }
        }

        suspend fun promptRawJson(prompt: String, maxTokens: Int = 220): String? {
            return try {
                val model = Generation.getClient()
                if (model.checkStatus() != FeatureStatus.AVAILABLE) return null
                val clampedTokens = maxTokens.coerceIn(64, SAFE_CHAT_OUTPUT_TOKENS)
                val req = generateContentRequest(TextPart(prompt)) {
                    temperature = 0.2f
                    maxOutputTokens = clampedTokens
                }
                model.generateContent(req).candidates.firstOrNull()?.text?.takeIf { it.isNotBlank() }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.d(TAG, "AICore insight skipped/unavailable: ${describeAiCoreError(t)}")
                null
            }
        }

        suspend fun promptChatJson(
            prompt: String,
            compactPrompt: String,
            maxTokens: Int = SAFE_CHAT_OUTPUT_TOKENS
        ): Pair<String?, String?> {
            return try {
                val model = Generation.getClient()
                val status = model.checkStatus()
                if (status != FeatureStatus.AVAILABLE) {
                    val label = when (status) {
                        FeatureStatus.DOWNLOADABLE -> "Model not downloaded yet"
                        FeatureStatus.DOWNLOADING -> "Model still downloading"
                        else -> "On-device AI unavailable"
                    }
                    Log.d(TAG, "AICore chat skipped: status=$status ($label)")
                    return null to label
                }
                val tokenLimit = safeTokenLimit(model)
                val primaryOutTokens = maxTokens.coerceIn(96, SAFE_CHAT_OUTPUT_TOKENS)
                val usePrimary = fitsTokenBudget(model, prompt, primaryOutTokens, tokenLimit)
                val firstPrompt = if (usePrimary) prompt else compactPrompt
                val firstOutTokens = if (usePrimary) primaryOutTokens else RETRY_OUTPUT_TOKENS
                val req = generateContentRequest(TextPart(firstPrompt)) {
                    temperature = 0.25f
                    maxOutputTokens = firstOutTokens
                }
                val firstAttempt = runCatching {
                    model.generateContent(req).candidates.firstOrNull()?.text?.takeIf { it.isNotBlank() }
                }
                val firstText = firstAttempt.getOrNull()
                if (firstText != null) {
                    return firstText to null
                }
                val firstError = firstAttempt.exceptionOrNull()
                if (firstError is CancellationException) throw firstError
                if (firstError != null) {
                    Log.w(TAG, "AICore chat attempt 1 failed: ${describeAiCoreError(firstError)}", firstError)
                }

                // Retry once with the shorter prompt and conservative token cap (matching working Today coach).
                val retryReq = generateContentRequest(TextPart(compactPrompt)) {
                    temperature = 0.2f
                    maxOutputTokens = RETRY_OUTPUT_TOKENS
                }
                val retryText = model.generateContent(retryReq)
                    .candidates.firstOrNull()?.text?.takeIf { it.isNotBlank() }
                if (retryText == null) {
                    val detail = firstError?.let { describeAiCoreError(it) } ?: "AI returned an empty reply"
                    Log.w(TAG, "AICore chat retry returned empty text (firstErr=$detail)")
                    null to detail
                } else {
                    retryText to null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val reason = describeAiCoreError(t)
                Log.w(TAG, "AICore chat failed: $reason", t)
                null to reason
            }
        }
    }

    suspend fun isAiCoreAvailableOnDevice(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return withContext(Dispatchers.IO) {
            withTimeoutOrNull(1500L) {
                try {
                    Generation.getClient().checkStatus() == FeatureStatus.AVAILABLE
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    false
                }
            } ?: false
        }
    }

    internal data class TodayScopedCandidates(
        val rankedItems: List<WorkItem>,
        val overdueIds: Set<String>
    )

    internal fun selectTodayScopedCandidates(
        workItems: List<WorkItem>,
        nowMillis: Long,
        hideOverdue: Boolean = false
    ): TodayScopedCandidates {
        val sharedItems = workItems.map { it.toShared() }
        val agenda = SharedWorkspaceFilter.buildTodayAgenda(
            activeWorkItems = sharedItems,
            nowMillis = nowMillis
        )
        val todayOpenIds = agenda.todayItems.map { it.id }.toSet()
        val overdueOpenIds = if (hideOverdue) emptySet() else agenda.overdueItems.map { it.id }.toSet()
        val relevant = workItems.filter {
            it.statusEnum != WorkStatus.DONE && (it.id in todayOpenIds || it.id in overdueOpenIds)
        }
        val ranked = relevant.sortedWith(
            compareByDescending<WorkItem> { it.statusEnum == WorkStatus.IN_PROGRESS }
                .thenByDescending { it.statusEnum == WorkStatus.PAUSED }
                .thenByDescending { it.priority == "HIGH" }
                .thenByDescending { it.id in overdueOpenIds }
                .thenBy { if (it.deadlineMillis > 0L) it.deadlineMillis else Long.MAX_VALUE }
                .thenBy { if (it.scheduledStartMillis > 0L) it.scheduledStartMillis else Long.MAX_VALUE }
        )
        return TodayScopedCandidates(rankedItems = ranked, overdueIds = overdueOpenIds)
    }

    fun buildLocalWorkloadInsight(
        workItems: List<WorkItem>,
        projects: List<Project>,
        nowMillis: Long,
        hideOverdue: Boolean = false
    ): AiWorkloadInsight {
        val scoped = selectTodayScopedCandidates(
            workItems = workItems,
            nowMillis = nowMillis,
            hideOverdue = hideOverdue
        )
        val ranked = scoped.rankedItems
        val overdueOpenIds = scoped.overdueIds

        val totalMins = ranked.sumOf { item ->
            item.remainingPomodoroMinutes(nowMillis).coerceAtLeast(1L)
        }

        val top = ranked.firstOrNull()
        val second = ranked.getOrNull(1)
        if (top == null) {
            return AiWorkloadInsight(
                recommendedItemId = null,
                recommendedTitle = null,
                headline = "All clear today",
                rationale = if (hideOverdue) {
                    "Nothing scheduled today."
                } else {
                    "Nothing left on today's schedule."
                },
                totalPlannedMinutes = 0L,
                usedAiCore = false
            )
        }
        val projName = projects.firstOrNull { it.id == top.projectId }?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME
        val compactDur = SharedTimeFormatting.formatMinutesCompact(totalMins.coerceAtLeast(top.effectiveWorkMinutes.toLong()))
        val headline = when {
            top.statusEnum == WorkStatus.IN_PROGRESS -> "Finish \"${top.title}\" next"
            top.statusEnum == WorkStatus.PAUSED -> "Resume \"${top.title}\""
            ranked.size == 1 -> "1 task left today ($compactDur)"
            else -> "${ranked.size} left today • $compactDur"
        }
        val overduePrefix = if (top.id in overdueOpenIds) "overdue • " else ""
        val rationale = if (second != null) {
            "Start with \"${top.title}\" ($overduePrefix$projName), then \"${second.title}\"."
        } else {
            val remainingMins = top.remainingPomodoroMinutes(nowMillis).coerceAtLeast(top.effectiveWorkMinutes.toLong())
            "Start \"${top.title}\" in $projName (${top.effectiveWorkPeriods}×${top.effectiveWorkMinutes}m, ${remainingMins}m focus left)."
        }
        return AiWorkloadInsight(
            recommendedItemId = top.id,
            recommendedTitle = top.title,
            headline = headline,
            rationale = rationale,
            totalPlannedMinutes = totalMins,
            usedAiCore = false
        )
    }

    suspend fun generateWorkloadInsight(
        workItems: List<WorkItem>,
        projects: List<Project>,
        nowMillis: Long,
        hideOverdue: Boolean = false,
        aiEnabled: Boolean = true
    ): AiWorkloadInsight {
        val local = buildLocalWorkloadInsight(workItems, projects, nowMillis, hideOverdue)
        if (!aiEnabled || local.recommendedItemId == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return local
        }
        val scoped = selectTodayScopedCandidates(
            workItems = workItems,
            nowMillis = nowMillis,
            hideOverdue = hideOverdue
        )
        val candidates = scoped.rankedItems.take(6)
        if (candidates.isEmpty()) return local

        val sharedItems = workItems.map { it.toShared() }
        val progress = TodayProgressCalculator.compute(sharedItems, nowMillis)
        val nowStr = SimpleDateFormat("yyyy-MM-dd HH:mm (EEEE)", Locale.US).format(nowMillis)
        val projectNames = projects.associate { it.id to it.name }
        val taskLines = candidates.joinToString("\n") { item ->
            val proj = projectNames[item.projectId] ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME
            val minsLeft = item.remainingPomodoroMinutes(nowMillis).coerceAtLeast(item.effectiveWorkMinutes.toLong())
            val snap = item.computePomodoroSnapshot(nowMillis)
            val due = if (item.deadlineMillis > 0L) {
                SharedTimeFormatting.formatDateTime(item.deadlineMillis, hasTime = item.deadlineHasTime)
            } else {
                "none"
            }
            val deadlineDelta = formatTimeUntilDeadline(item.deadlineMillis, nowMillis)
            val scopeTag = if (item.id in scoped.overdueIds) "OVERDUE" else "TODAY"
            val cadence = if (item.isRecurring) item.recurrenceSummary() else "once"
            "- id=${item.id} | title=${item.title} | proj=$proj | scope=$scopeTag | status=${item.status} | prio=${item.priority} | period=${snap.currentPeriodIndex}/${snap.totalWorkPeriods} | workTimerMinutesLeft=$minsLeft | deadline=$due | timeUntilDeadline=$deadlineDelta | repeat=$cadence"
        }
        val prompt = """
            You are TaskPulse's practical daily planner. Only consider the TODAY/OVERDUE tasks listed below (never invent other tasks).
            Choose recommendedId and suggest what to tackle next using exact task titles, projects, deadlines, or focus timer length.
            CRITICAL: workTimerMinutesLeft is the planned focus session timer length — NOT how long until the deadline.
            NEVER claim a task is due in workTimerMinutesLeft minutes or say "X minutes left before the deadline" unless timeUntilDeadline is actually that short. Always read timeUntilDeadline for deadline urgency.
            NEVER use vague boilerplate like "high-priority, time-sensitive task" or "needs immediate attention". Be concrete and brief.
            Output ONLY raw JSON: {"recommendedId":"id","headline":"3-6 words","rationale":"1 crisp sentence under 24 words"}
            Now: $nowStr
            Today progress: ${progress.doneCount}/${progress.totalCount} done, ${progress.focusedTodayMinutes}m focused today, ${progress.plannedMinutesLeft}m focus time left.
            Today candidates:
            $taskLines
        """.trimIndent()

        val rawJson = withContext(Dispatchers.IO) {
            withTimeoutOrNull(AICORE_TIMEOUT_MS) {
                AiCoreClientHelper.promptRawJson(prompt, maxTokens = 180)
            }
        } ?: return local

        return parseWorkloadInsightJson(rawJson, candidates, local, nowMillis)
    }

    internal fun formatTimeUntilDeadline(deadlineMillis: Long, nowMillis: Long): String {
        if (deadlineMillis <= 0L) return "none"
        val diffMinutes = (deadlineMillis - nowMillis) / 60_000L
        if (diffMinutes < 0L) return "overdue by ${formatDeltaMinutes(-diffMinutes)}"
        if (diffMinutes < 1L) return "due now"
        return "in ${formatDeltaMinutes(diffMinutes)}"
    }

    private fun formatDeltaMinutes(totalMinutes: Long): String {
        val days = totalMinutes / (24L * 60L)
        if (days >= 1L) return "$days ${if (days == 1L) "day" else "days"}"
        val hours = totalMinutes / 60L
        if (hours >= 1L) return "$hours ${if (hours == 1L) "hour" else "hours"}"
        return "$totalMinutes ${if (totalMinutes == 1L) "minute" else "minutes"}"
    }

    internal fun conflatesTimerWithDeadline(
        text: String,
        workTimerMinutesLeft: Long,
        deadlineMillis: Long,
        nowMillis: Long
    ): Boolean {
        if (deadlineMillis <= 0L || workTimerMinutesLeft <= 0L) return false
        val actualMinutesUntilDeadline = (deadlineMillis - nowMillis) / 60_000L
        if (actualMinutesUntilDeadline <= workTimerMinutesLeft + 60L) return false
        val lower = text.lowercase(Locale.US)
        val mentionsDeadline = lower.contains("deadline") ||
            Regex("""\bdue\s+in\b""").containsMatchIn(lower) ||
            Regex("""\bbefore\s+(the\s+)?due\b""").containsMatchIn(lower) ||
            Regex("""\buntil\s+(the\s+)?(deadline|due)\b""").containsMatchIn(lower)
        if (!mentionsDeadline) return false
        val minuteRegex = Regex("""\b$workTimerMinutesLeft\s*(min|mins|minute|minutes|m)\b""")
        if (minuteRegex.containsMatchIn(lower)) return true
        if (workTimerMinutesLeft >= 60L && workTimerMinutesLeft % 60L == 0L) {
            val hrs = workTimerMinutesLeft / 60L
            val hourRegex = Regex("""\b$hrs\s*(hr|hrs|hour|hours|h)\b""")
            if (hourRegex.containsMatchIn(lower)) return true
        }
        return false
    }

    private fun itemConflatesTimerWithDeadline(text: String, item: WorkItem?, nowMillis: Long): Boolean {
        if (item == null || item.deadlineMillis <= 0L) return false
        val totalRemaining = item.remainingPomodoroMinutes(nowMillis)
        val phaseRemaining = ((item.computePomodoroSnapshot(nowMillis).phaseRemainingSeconds + 59L) / 60L)
        val blockMins = item.effectiveWorkMinutes.toLong()
        return conflatesTimerWithDeadline(text, totalRemaining, item.deadlineMillis, nowMillis) ||
            conflatesTimerWithDeadline(text, phaseRemaining, item.deadlineMillis, nowMillis) ||
            conflatesTimerWithDeadline(text, blockMins, item.deadlineMillis, nowMillis)
    }

    internal fun parseWorkloadInsightJson(
        rawJson: String,
        candidates: List<WorkItem>,
        fallback: AiWorkloadInsight,
        nowMillis: Long = System.currentTimeMillis()
    ): AiWorkloadInsight {
        val cleaned = rawJson
            .replace("```json", "", ignoreCase = true)
            .replace("```", "")
            .substringAfter("{", "")
            .let { if (it.isEmpty()) return fallback else "{${it.substringBeforeLast("}", "")}}" }
        val obj = try {
            JSONObject(cleaned)
        } catch (_: Exception) {
            return fallback
        }
        val recId = obj.optString("recommendedId", "").trim()
        val matched = candidates.firstOrNull { it.id == recId }
        val headline = obj.optString("headline", "").trim().takeIf { it.isNotBlank() && !it.equals("null", true) }
            ?: fallback.headline
        val rationale = obj.optString("rationale", "").trim().takeIf { it.isNotBlank() && !it.equals("null", true) }
            ?: return fallback
        val targetItem = matched ?: candidates.firstOrNull { it.id == fallback.recommendedItemId }
        if (itemConflatesTimerWithDeadline(rationale, targetItem, nowMillis) ||
            itemConflatesTimerWithDeadline(headline, targetItem, nowMillis)
        ) {
            return fallback
        }
        return fallback.copy(
            recommendedItemId = matched?.id ?: fallback.recommendedItemId,
            recommendedTitle = matched?.title ?: fallback.recommendedTitle,
            headline = headline,
            rationale = rationale,
            usedAiCore = true
        )
    }

    fun buildLocalFocusCoaching(
        activeOrTopItem: WorkItem?,
        openTodayCount: Int,
        overdueCount: Int,
        completedTodayCount: Int,
        projectName: String? = null,
        focusedTodayMinutes: Long = 0L,
        nowMillis: Long = System.currentTimeMillis()
    ): AiFocusCoaching {
        val snap = activeOrTopItem?.computePomodoroSnapshot(nowMillis)
        val projectTag = projectName?.takeIf { it.isNotBlank() }
        val headline = when {
            activeOrTopItem?.statusEnum == WorkStatus.IN_PROGRESS && snap?.currentPhase?.name == "BREAK" ->
                "Recharge before period ${(snap.currentPeriodIndex + 1).coerceAtMost(snap.totalWorkPeriods)}"
            activeOrTopItem?.statusEnum == WorkStatus.IN_PROGRESS ->
                "Period ${snap?.currentPeriodIndex ?: 1} of ${snap?.totalWorkPeriods ?: 2}"
            activeOrTopItem?.statusEnum == WorkStatus.PAUSED ->
                "Pick up \"${activeOrTopItem.title}\""
            completedTodayCount >= 3 ->
                "$completedTodayCount done • Keep rolling"
            overdueCount > 0 ->
                "Clear overdue pressure"
            openTodayCount == 0 ->
                "Quiet focus queue"
            else ->
                "Ready for ${projectTag ?: "first block"}"
        }
        val message = when {
            activeOrTopItem?.statusEnum == WorkStatus.IN_PROGRESS && snap != null -> {
                val minsLeft = ((snap.phaseRemainingSeconds + 59L) / 60L).coerceAtLeast(1L)
                val ctx = projectTag?.let { " in $it" } ?: ""
                "Stay with \"${activeOrTopItem.title}\"$ctx — ${minsLeft}m left in this block."
            }
            activeOrTopItem?.statusEnum == WorkStatus.PAUSED -> {
                val minsLeft = activeOrTopItem.remainingPomodoroMinutes(nowMillis).coerceAtLeast(1L)
                "Resume \"${activeOrTopItem.title}\" with ${minsLeft}m remaining to keep today moving."
            }
            activeOrTopItem != null && overdueCount > 0 ->
                "Knocking out \"${activeOrTopItem.title}\" clears your urgent queue ($overdueCount overdue)."
            activeOrTopItem != null -> {
                val ctx = projectTag?.let { " ($it)" } ?: ""
                val streak = if (focusedTodayMinutes > 0L) " • ${focusedTodayMinutes}m logged today" else ""
                "One ${activeOrTopItem.effectiveWorkMinutes}m block on \"${activeOrTopItem.title}\"$ctx gets it rolling$streak."
            }
            else ->
                "Add a task to start focusing."
        }
        return AiFocusCoaching(
            headline = headline,
            message = message,
            usedAiCore = false
        )
    }

    suspend fun generateFocusCoaching(
        activeOrTopItem: WorkItem?,
        openTodayCount: Int,
        overdueCount: Int,
        completedTodayCount: Int,
        aiEnabled: Boolean = true,
        projectName: String? = null,
        focusedTodayMinutes: Long = 0L,
        nowMillis: Long = System.currentTimeMillis()
    ): AiFocusCoaching {
        val local = buildLocalFocusCoaching(
            activeOrTopItem = activeOrTopItem,
            openTodayCount = openTodayCount,
            overdueCount = overdueCount,
            completedTodayCount = completedTodayCount,
            projectName = projectName,
            focusedTodayMinutes = focusedTodayMinutes,
            nowMillis = nowMillis
        )
        if (!aiEnabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return local
        val snap = activeOrTopItem?.computePomodoroSnapshot(nowMillis)
        val projLabel = projectName?.takeIf { it.isNotBlank() } ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME
        val taskDesc = activeOrTopItem?.let {
            val minsLeft = it.remainingPomodoroMinutes(nowMillis)
            val dueStr = if (it.deadlineMillis > 0L) SharedTimeFormatting.formatDateTime(it.deadlineMillis, it.deadlineHasTime) else "none"
            val dueDelta = formatTimeUntilDeadline(it.deadlineMillis, nowMillis)
            "Focused task: '${it.title}' (project=$projLabel, status=${it.status}, phase=${snap?.currentPhase}, period=${snap?.currentPeriodIndex}/${snap?.totalWorkPeriods}, block=${it.effectiveWorkMinutes}m, workTimerMinutesLeft=$minsLeft, deadline=$dueStr, timeUntilDeadline=$dueDelta)."
        } ?: "No task currently selected."
        val prompt = """
            Give one grounded, specific focus nudge based on the user's real progress. Avoid generic clichés and emojis.
            CRITICAL: workTimerMinutesLeft is the planned focus session length — NOT time until the deadline. Use timeUntilDeadline for deadline urgency.
            Output ONLY raw JSON: {"headline":"2-5 words","message":"1 crisp sentence under 20 words"}
            $taskDesc
            Daily context: $openTodayCount open today, $overdueCount overdue, $completedTodayCount completed today, ${focusedTodayMinutes}m focused today.
        """.trimIndent()

        val rawJson = withContext(Dispatchers.IO) {
            withTimeoutOrNull(AICORE_TIMEOUT_MS) {
                AiCoreClientHelper.promptRawJson(prompt, maxTokens = 120)
            }
        } ?: return local

        return parseFocusCoachingJson(rawJson, local, activeOrTopItem, nowMillis)
    }

    internal fun parseFocusCoachingJson(
        rawJson: String,
        fallback: AiFocusCoaching,
        activeOrTopItem: WorkItem? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): AiFocusCoaching {
        val cleaned = rawJson
            .replace("```json", "", ignoreCase = true)
            .replace("```", "")
            .substringAfter("{", "")
            .let { if (it.isEmpty()) return fallback else "{${it.substringBeforeLast("}", "")}}" }
        val obj = try {
            JSONObject(cleaned)
        } catch (_: Exception) {
            return fallback
        }
        val headline = obj.optString("headline", "").trim().takeIf { it.isNotBlank() && !it.equals("null", true) }
            ?: fallback.headline
        val message = obj.optString("message", "").trim().takeIf { it.isNotBlank() && !it.equals("null", true) }
            ?: return fallback
        if (itemConflatesTimerWithDeadline(message, activeOrTopItem, nowMillis) ||
            itemConflatesTimerWithDeadline(headline, activeOrTopItem, nowMillis)
        ) {
            return fallback
        }
        return AiFocusCoaching(
            headline = headline,
            message = message,
            usedAiCore = true
        )
    }

    suspend fun chatWithAiCore(
        userPrompt: String,
        maskedScheduleContext: String,
        recentHistory: List<AiCoreChatTurn>,
        nowMillis: Long = System.currentTimeMillis()
    ): AiCoreChatResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return AiCoreChatResult(
                intent = "chat",
                replyText = "",
                usedAiCore = false,
                fallbackReason = "Android version unsupported"
            )
        }
        val prompt = buildChatPrompt(
            userPrompt = userPrompt,
            maskedScheduleContext = trimContextForBudget(maskedScheduleContext, MAX_CHAT_CONTEXT_CHARS),
            recentHistory = trimHistoryForBudget(recentHistory, MAX_CHAT_HISTORY_TURNS, MAX_CHAT_HISTORY_CHARS),
            nowMillis = nowMillis
        )
        val compactPrompt = buildCompactChatPrompt(
            userPrompt = userPrompt,
            maskedScheduleContext = trimContextForBudget(maskedScheduleContext, COMPACT_CHAT_CONTEXT_CHARS),
            nowMillis = nowMillis
        )
        val outcome = withContext(Dispatchers.IO) {
            withTimeoutOrNull(AICORE_CHAT_TIMEOUT_MS) {
                AiCoreClientHelper.promptChatJson(
                    prompt = prompt,
                    compactPrompt = compactPrompt,
                    maxTokens = SAFE_CHAT_OUTPUT_TOKENS
                )
            }
        } ?: return AiCoreChatResult(
            intent = "chat",
            replyText = "",
            usedAiCore = false,
            fallbackReason = "On-device AI timed out"
        )

        val (rawText, errorReason) = outcome
        if (rawText.isNullOrBlank()) {
            return AiCoreChatResult(
                intent = "chat",
                replyText = "",
                usedAiCore = false,
                fallbackReason = errorReason ?: "On-device AI unavailable"
            )
        }

        val parsed = parseChatJson(rawText)
        return parsed ?: AiCoreChatResult(
            intent = "chat",
            replyText = "",
            usedAiCore = false,
            fallbackReason = "Could not parse AI reply"
        )
    }

    internal const val DEFAULT_TOKEN_LIMIT = 2048
    internal const val SAFE_CHAT_OUTPUT_TOKENS = 256
    internal const val SAFE_QUICK_ADD_OUTPUT_TOKENS = 240
    internal const val RETRY_OUTPUT_TOKENS = 180
    internal const val MAX_CHAT_CONTEXT_CHARS = 1200
    internal const val COMPACT_CHAT_CONTEXT_CHARS = 480
    internal const val MAX_CHAT_HISTORY_TURNS = 4
    internal const val MAX_CHAT_HISTORY_CHARS = 600

    internal fun estimateTokenCount(text: String): Int = (text.length + 3) / 4

    internal fun trimContextForBudget(context: String, maxChars: Int): String {
        val clean = context.trim()
        if (clean.length <= maxChars) return clean
        val lines = clean.lines()
        val sb = StringBuilder()
        for (line in lines) {
            if (sb.length + line.length + 1 > maxChars) break
            if (sb.isNotEmpty()) sb.append('\n')
            sb.append(line)
        }
        return sb.toString().ifBlank { clean.take(maxChars) }
    }

    internal fun trimHistoryForBudget(
        history: List<AiCoreChatTurn>,
        maxTurns: Int,
        maxTotalChars: Int
    ): List<AiCoreChatTurn> {
        val kept = ArrayDeque<AiCoreChatTurn>()
        var total = 0
        for (turn in history.takeLast(maxTurns).asReversed()) {
            val trimmedText = turn.text.replace('\n', ' ').take(180)
            if (kept.isNotEmpty() && total + trimmedText.length > maxTotalChars) break
            kept.addFirst(turn.copy(text = trimmedText))
            total += trimmedText.length
        }
        return kept.toList()
    }

    private fun trimPromptToCharBudget(prompt: String, maxChars: Int): String {
        if (prompt.length <= maxChars) return prompt
        return prompt.take(maxChars)
    }

    internal fun describeAiCoreError(t: Throwable): String {
        if (t is GenAiException) {
            val code = t.errorCode
            val msg = t.message?.trim().orEmpty()
            return when {
                msg.contains("token", ignoreCase = true) ||
                    msg.contains("length", ignoreCase = true) ||
                    msg.contains("limit", ignoreCase = true) -> "Message too long for on-device AI"
                msg.contains("busy", ignoreCase = true) ||
                    msg.contains("background", ignoreCase = true) -> "On-device AI busy — try again"
                msg.isNotBlank() -> "AI error ($code): ${msg.take(48)}"
                else -> "AI error (code $code)"
            }
        }
        val cleanMsg = t.message?.trim()?.replace('\n', ' ').orEmpty()
        return if (cleanMsg.isNotBlank()) {
            "${t.javaClass.simpleName}: ${cleanMsg.take(48)}"
        } else {
            "On-device AI error (${t.javaClass.simpleName})"
        }
    }

    internal fun buildCompactChatPrompt(
        userPrompt: String,
        maskedScheduleContext: String,
        nowMillis: Long
    ): String {
        val nowStr = SimpleDateFormat("yyyy-MM-dd HH:mm (EEE)", Locale.US).format(nowMillis)
        return buildString {
            appendLine("You are TaskPulse Planner, a warm on-device assistant.")
            appendLine("Reply ONLY as JSON: {\"intent\":\"chat|report|query|create_tasks\",\"reply\":\"...\",\"tasks\":[]}")
            appendLine("Greetings/small talk -> intent \"chat\" with tasks:[]. Only use \"create_tasks\" when asked to add/schedule tasks.")
            append("Now: ").appendLine(nowStr)
            if (maskedScheduleContext.isNotBlank()) {
                appendLine("Tasks: ${maskedScheduleContext.replace("\n", "; ")}")
            }
            append("User: ").append(userPrompt.take(400))
        }
    }

    internal fun buildChatPrompt(
        userPrompt: String,
        maskedScheduleContext: String,
        recentHistory: List<AiCoreChatTurn>,
        nowMillis: Long
    ): String {
        val nowStr = SimpleDateFormat("yyyy-MM-dd HH:mm (EEEE)", Locale.US).format(nowMillis)
        val historyBlock = recentHistory.joinToString("\n") { turn ->
            val speaker = if (turn.isUser) "User" else "Assistant"
            "$speaker: ${turn.text.replace('\n', ' ').take(180)}"
        }
        return buildString {
            appendLine("You are TaskPulse Planner, a warm, concise, smart on-device productivity assistant.")
            appendLine("Rules:")
            appendLine("1. Classify the user's message into intent: \"chat\", \"report\", \"query\", or \"create_tasks\".")
            appendLine("2. Casual greetings (e.g. 'Hello', 'Hi', 'Thanks'), small talk, or general questions MUST use intent \"chat\" with tasks: []. Never turn greetings into tasks.")
            appendLine("3. Schedule questions and daily summaries MUST use intent \"report\" or \"query\" with tasks: [], strictly grounded in Schedule Context below. Never invent tasks that are not listed.")
            appendLine("4. Use intent \"create_tasks\" ONLY when the user explicitly asks to add, create, schedule, plan, or remind them about actionable tasks. Put short task phrases (keeping date/time/duration/project cues) in tasks.")
            appendLine("5. Locked private projects are already masked with neutral aliases in Schedule Context — repeat those exact aliases as-is.")
            appendLine("6. Keep reply concise, helpful, and natural (1-4 short sentences or crisp bullets). No emojis.")
            appendLine("7. Output ONLY valid raw JSON (no markdown fences): {\"intent\":\"chat|report|query|create_tasks\",\"reply\":\"...\",\"tasks\":[]}")
            append("Now: ").appendLine(nowStr)
            appendLine("Schedule Context:")
            appendLine(maskedScheduleContext.ifBlank { "No open tasks." })
            if (historyBlock.isNotBlank()) {
                appendLine("Recent conversation:")
                appendLine(historyBlock)
            }
            append("User: ").append(userPrompt.take(500))
        }
    }

    internal fun parseChatJson(rawText: String): AiCoreChatResult? {
        val stripped = rawText
            .replace("```json", "", ignoreCase = true)
            .replace("```", "")
            .trim()
        if (stripped.isBlank()) return null

        val firstBrace = stripped.indexOf('{')
        val lastBrace = stripped.lastIndexOf('}')
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            val jsonCandidate = stripped.substring(firstBrace, lastBrace + 1)
            val parsed = try {
                val obj = JSONObject(jsonCandidate)
                val rawIntent = obj.optString("intent", "chat").trim().lowercase(Locale.US)
                val normalizedIntent = when (rawIntent) {
                    "create_tasks", "create_task", "add_task", "add_tasks", "tasks", "task" -> "create_tasks"
                    "report", "summary", "daily_report" -> "report"
                    "query", "schedule_query", "question" -> "query"
                    else -> "chat"
                }
                val reply = obj.optString("reply", "").trim()
                    .takeUnless { it.equals("null", ignoreCase = true) }
                    .orEmpty()
                val tasksArr = obj.optJSONArray("tasks")
                val tasks = buildList {
                    if (tasksArr != null) {
                        for (i in 0 until tasksArr.length()) {
                            val t = tasksArr.optString(i, "").trim()
                            if (t.isNotBlank() && !t.equals("null", ignoreCase = true)) {
                                add(t)
                            }
                        }
                    }
                }.take(4)
                val effectiveIntent = if (normalizedIntent == "create_tasks" && tasks.isEmpty()) "chat" else normalizedIntent
                val effectiveReply = reply.ifBlank {
                    when {
                        effectiveIntent == "create_tasks" && tasks.size == 1 -> "I prepared a task draft below. Review or approve it when ready."
                        effectiveIntent == "create_tasks" -> "I prepared ${tasks.size} task drafts below."
                        else -> ""
                    }
                }
                if (effectiveReply.isBlank() && tasks.isEmpty()) {
                    null
                } else {
                    AiCoreChatResult(
                        intent = effectiveIntent,
                        replyText = effectiveReply,
                        taskInputs = if (effectiveIntent == "create_tasks") tasks else emptyList(),
                        usedAiCore = true
                    )
                }
            } catch (_: Exception) {
                null
            }
            if (parsed != null) return parsed
        }

        // If Gemini Nano answered conversationally in plain text without JSON, preserve it safely as chat (zero spurious tasks).
        if (!stripped.startsWith("{") && !stripped.startsWith("[") && stripped.length >= 2) {
            return AiCoreChatResult(
                intent = "chat",
                replyText = stripped.take(600),
                taskInputs = emptyList(),
                usedAiCore = true
            )
        }
        return null
    }
}
