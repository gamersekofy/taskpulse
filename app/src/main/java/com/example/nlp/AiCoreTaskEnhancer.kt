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

        suspend fun promptRawJson(prompt: String, maxTokens: Int = 220): String? {
            return try {
                val model = Generation.getClient()
                if (model.checkStatus() != FeatureStatus.AVAILABLE) return null
                val req = generateContentRequest(TextPart(prompt)) {
                    temperature = 0.2f
                    maxOutputTokens = maxTokens
                }
                model.generateContent(req).candidates.firstOrNull()?.text?.takeIf { it.isNotBlank() }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.d(TAG, "AICore insight skipped/unavailable: ${t.message}")
                null
            }
        }
    }

    fun buildLocalWorkloadInsight(
        workItems: List<WorkItem>,
        projects: List<Project>,
        nowMillis: Long,
        hideOverdue: Boolean = false
    ): AiWorkloadInsight {
        val sharedItems = workItems.map { it.toShared() }
        val agenda = SharedWorkspaceFilter.buildTodayAgenda(
            activeWorkItems = sharedItems,
            nowMillis = nowMillis
        )
        val todayOpenIds = agenda.todayItems.map { it.id }.toSet()
        val overdueOpenIds = if (hideOverdue) emptySet() else agenda.overdueItems.map { it.id }.toSet()
        val relevant = workItems.filter { it.statusEnum != WorkStatus.DONE && (it.id in todayOpenIds || it.id in overdueOpenIds) }
            .ifEmpty {
                val byId = workItems.associateBy { it.id }
                ProjectStatsCalculator.selectFocusCandidates(
                    workItems = sharedItems,
                    nowMillis = nowMillis,
                    maxCount = 5,
                    includeOverdue = !hideOverdue
                ).mapNotNull { byId[it.id] }
            }

        val totalMins = relevant.sumOf { item ->
            item.effectiveWorkPeriods.toLong() * item.effectiveWorkMinutes.toLong()
        }
        val ranked = relevant.sortedWith(
            compareByDescending<WorkItem> { it.statusEnum == WorkStatus.IN_PROGRESS }
                .thenByDescending { it.statusEnum == WorkStatus.PAUSED }
                .thenByDescending { it.id in overdueOpenIds }
                .thenByDescending { it.priority == "HIGH" }
                .thenBy { if (it.deadlineMillis > 0L) it.deadlineMillis else Long.MAX_VALUE }
                .thenBy { if (it.scheduledStartMillis > 0L) it.scheduledStartMillis else Long.MAX_VALUE }
        )

        val top = ranked.firstOrNull()
        val second = ranked.getOrNull(1)
        if (top == null) {
            return AiWorkloadInsight(
                recommendedItemId = null,
                recommendedTitle = null,
                headline = "Clear day ahead",
                rationale = "No open sessions queued right now. Capture a quick task to build momentum.",
                totalPlannedMinutes = 0L,
                usedAiCore = false
            )
        }
        val projName = projects.firstOrNull { it.id == top.projectId }?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME
        val compactDur = SharedTimeFormatting.formatMinutesCompact(totalMins.coerceAtLeast(top.effectiveWorkMinutes.toLong()))
        val headline = if (ranked.size == 1) {
            "1 priority task ($compactDur)"
        } else {
            "${ranked.size} queued • $compactDur total"
        }
        val rationale = if (second != null) {
            "Start with \"${top.title}\" ($projName), then move to \"${second.title}\"."
        } else {
            "Start with \"${top.title}\" in $projName (${top.effectiveWorkPeriods}×${top.effectiveWorkMinutes}m)."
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
        val candidates = workItems
            .filter { it.statusEnum != WorkStatus.DONE }
            .sortedBy { if (it.deadlineMillis > 0L) it.deadlineMillis else Long.MAX_VALUE }
            .take(6)
        if (candidates.isEmpty()) return local

        val nowStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(nowMillis)
        val projectNames = projects.associate { it.id to it.name }
        val taskLines = candidates.joinToString("\n") { item ->
            val proj = projectNames[item.projectId] ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME
            val mins = item.effectiveWorkPeriods * item.effectiveWorkMinutes
            val due = if (item.deadlineMillis > 0L) SimpleDateFormat("MMM d HH:mm", Locale.US).format(item.deadlineMillis) else "none"
            "- id=${item.id} | ${item.title} | proj=$proj | prio=${item.priority} | due=$due | est=${mins}m"
        }
        val prompt = """
            You are an on-device task coach. Pick the best task to work on next and suggest work order briefly.
            Output ONLY raw JSON: {"recommendedId":"id","headline":"3-5 words","rationale":"1 concise sentence under 18 words"}
            Now: $nowStr
            Open tasks:
            $taskLines
        """.trimIndent()

        val rawJson = withContext(Dispatchers.IO) {
            withTimeoutOrNull(AICORE_TIMEOUT_MS) {
                AiCoreClientHelper.promptRawJson(prompt, maxTokens = 160)
            }
        } ?: return local

        return parseWorkloadInsightJson(rawJson, candidates, local)
    }

    internal fun parseWorkloadInsightJson(
        rawJson: String,
        candidates: List<WorkItem>,
        fallback: AiWorkloadInsight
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
        completedTodayCount: Int
    ): AiFocusCoaching {
        val headline = when {
            activeOrTopItem?.statusEnum == WorkStatus.IN_PROGRESS -> "Stay locked in"
            completedTodayCount >= 3 -> "Strong streak"
            overdueCount > 0 -> "Tackle priority first"
            openTodayCount == 0 -> "Focus anytime"
            else -> "Ready when you are"
        }
        val message = when {
            activeOrTopItem?.statusEnum == WorkStatus.IN_PROGRESS ->
                "Stay with \"${activeOrTopItem.title}\"—one uninterrupted block builds fast momentum."
            activeOrTopItem != null && overdueCount > 0 ->
                "Start \"${activeOrTopItem.title}\" now to chip away at $overdueCount overdue item(s)."
            activeOrTopItem != null ->
                "Begin with \"${activeOrTopItem.title}\" (${activeOrTopItem.effectiveWorkMinutes}m focus block)."
            else ->
                "Add or pick a quick session to keep your daily focus streak moving."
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
        aiEnabled: Boolean = true
    ): AiFocusCoaching {
        val local = buildLocalFocusCoaching(activeOrTopItem, openTodayCount, overdueCount, completedTodayCount)
        if (!aiEnabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return local
        val taskDesc = activeOrTopItem?.let {
            "Current task: '${it.title}' (status=${it.status}, period=${it.currentPeriodIndex}/${it.effectiveWorkPeriods}, mins=${it.effectiveWorkMinutes})."
        } ?: "No task currently selected."
        val prompt = """
            Give one grounded, short focus nudge for a Pomodoro timer user. No fluff or emojis.
            Output ONLY raw JSON: {"headline":"2-4 words","message":"1 crisp sentence under 16 words"}
            $taskDesc Open today: $openTodayCount, Overdue: $overdueCount, Completed today: $completedTodayCount.
        """.trimIndent()

        val rawJson = withContext(Dispatchers.IO) {
            withTimeoutOrNull(AICORE_TIMEOUT_MS) {
                AiCoreClientHelper.promptRawJson(prompt, maxTokens = 110)
            }
        } ?: return local

        return parseFocusCoachingJson(rawJson, local)
    }

    internal fun parseFocusCoachingJson(
        rawJson: String,
        fallback: AiFocusCoaching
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
        return AiFocusCoaching(
            headline = headline,
            message = message,
            usedAiCore = true
        )
    }
}
