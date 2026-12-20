package com.example.nlp

import com.example.ui.DashboardData
import com.example.data.Project
import com.example.data.WorkItem
import com.example.data.WorkPriority
import com.example.data.WorkStatus
import com.example.data.toShared
import com.example.shared.NlpParsedTask
import com.example.shared.OfflineNlpTaskParser
import com.example.shared.PublicAliasGenerator
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkspaceFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

enum class ChatRole { USER, ASSISTANT }

data class ScheduleChatDraftTask(
    val id: String = UUID.randomUUID().toString(),
    val parsed: NlpParsedTask,
    val approved: Boolean = false,
    val dismissed: Boolean = false
)

data class ScheduleChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: ChatRole,
    val text: String,
    val usedOnDeviceAi: Boolean = false,
    val drafts: List<ScheduleChatDraftTask> = emptyList()
)

/**
 * Hybrid experimental scheduling chat engine:
 * - Always answers daily reports, upcoming schedule Q&A, and prioritization locally with zero latency
 *   and zero cloud egress.
 * - Honors protected-project public aliases everywhere so private task titles never leak into chat.
 * - When on-device AICore (`FeatureStatus.AVAILABLE`) is ready, enhances multi-task extraction
 *   and draft phrasing locally via [AiCoreTaskEnhancer].
 */
object LocalScheduleChatEngine {

    fun buildSuggestionChips(
        data: DashboardData,
        nowMillis: Long,
        unlockedProjectIds: Set<String>
    ): List<String> {
        val open = data.workItems.filter { it.statusEnum != WorkStatus.DONE }
        val overdueCount = open.count { SharedWorkspaceFilter.isWorkItemOverdue(it.toShared(), nowMillis) }
        val dueTodayCount = open.count {
            it.scheduledStartMillis > 0L && SharedTimeFormatting.isSameDay(it.scheduledStartMillis, nowMillis)
        }
        val chips = mutableListOf<String>()
        if (overdueCount > 0) {
            chips += "What's overdue?"
        }
        chips += if (dueTodayCount > 0) "Daily report" else "What's coming up?"
        chips += "What should I focus on first?"
        if (open.any { it.statusEnum == WorkStatus.PAUSED }) {
            chips += "Show paused work"
        }
        val unlockedFirstProj = data.projects.firstOrNull {
            !it.archived && !PublicAliasGenerator.isProjectLocked(it.toShared(), unlockedProjectIds)
        }
        if (unlockedFirstProj != null) {
            chips += "Add task to ${unlockedFirstProj.name} tomorrow"
        } else {
            chips += "Plan 2 study tasks tomorrow"
        }
        return chips.take(4)
    }

    fun visibleTitle(
        item: WorkItem,
        data: DashboardData,
        unlockedProjectIds: Set<String>
    ): String = PublicAliasGenerator.displayTitle(
        item = item.toShared(),
        project = data.projectFor(item.projectId)?.toShared(),
        unlockedProjectIds = unlockedProjectIds
    )

    suspend fun respond(
        userPrompt: String,
        data: DashboardData,
        nowMillis: Long,
        unlockedProjectIds: Set<String>,
        aiCoreAvailable: Boolean
    ): ScheduleChatMessage {
        val trimmed = userPrompt.trim()
        val lower = trimmed.lowercase(Locale.US)

        // 1. Deterministic report / query paths (instant, guaranteed accurate on every phone)
        if (isReportOrQuery(lower)) {
            val reply = buildLocalAnswer(lower, data, nowMillis, unlockedProjectIds)
            return ScheduleChatMessage(
                role = ChatRole.ASSISTANT,
                text = reply,
                usedOnDeviceAi = false
            )
        }

        // 2. Task creation / multi-task breakdown extraction
        val rawSegments = splitTaskSegments(trimmed)
        val drafts = mutableListOf<ScheduleChatDraftTask>()
        var usedAi = false
        for (segment in rawSegments.take(4)) {
            val cleaned = cleanLeadVerb(segment)
            if (cleaned.length < 2) continue
            val offline = OfflineNlpTaskParser.parse(
                input = cleaned,
                projects = data.projects.map { it.toShared() },
                nowMillis = nowMillis
            )
            val finalParsed = if (aiCoreAvailable && cleaned.length >= 6) {
                val enhanced = withContext(Dispatchers.IO) {
                    AiCoreTaskEnhancer.enhanceWithAiCoreOutcome(
                        rawInput = cleaned,
                        projects = data.projects,
                        offlineResult = offline,
                        nowMillis = nowMillis,
                        enabled = true
                    )
                }
                if (enhanced.state == AiCoreEnhancementState.ENHANCED) {
                    usedAi = true
                    enhanced.parsedTask
                } else {
                    offline
                }
            } else {
                offline
            }
            if (finalParsed.title.isNotBlank()) {
                drafts += ScheduleChatDraftTask(parsed = finalParsed)
            }
        }

        if (drafts.isNotEmpty()) {
            val lead = if (drafts.size == 1) {
                "Draft ready. Review, edit, or approve it below."
            } else {
                "Prepared ${drafts.size} task drafts. Approve the ones you want to keep."
            }
            return ScheduleChatMessage(
                role = ChatRole.ASSISTANT,
                text = lead,
                usedOnDeviceAi = usedAi,
                drafts = drafts
            )
        }

        return ScheduleChatMessage(
            role = ChatRole.ASSISTANT,
            text = buildLocalAnswer(lower, data, nowMillis, unlockedProjectIds),
            usedOnDeviceAi = false
        )
    }

    internal fun buildLocalAnswer(
        lowerPrompt: String,
        data: DashboardData,
        nowMillis: Long,
        unlockedProjectIds: Set<String>
    ): String {
        val open = data.workItems.filter { it.statusEnum != WorkStatus.DONE }
        val doneToday = data.workItems.filter { it.statusEnum == WorkStatus.DONE }
        val overdue = open.filter { SharedWorkspaceFilter.isWorkItemOverdue(it.toShared(), nowMillis) }
        val todayItems = open.filter {
            it.scheduledStartMillis > 0L && SharedTimeFormatting.isSameDay(it.scheduledStartMillis, nowMillis)
        }
        val paused = open.filter { it.statusEnum == WorkStatus.PAUSED }
        val tomorrowMillis = nowMillis + 86_400_000L
        val tomorrowItems = open.filter {
            it.scheduledStartMillis > 0L && SharedTimeFormatting.isSameDay(it.scheduledStartMillis, tomorrowMillis)
        }

        fun formatTitles(items: List<WorkItem>, limit: Int = 4): String {
            return items.take(limit).joinToString("\n") { item ->
                val title = visibleTitle(item, data, unlockedProjectIds)
                val mins = "${item.effectiveWorkPeriods}×${item.effectiveWorkMinutes}m"
                "• $title ($mins)"
            }
        }

        return when {
            "overdue" in lowerPrompt || "late" in lowerPrompt -> {
                if (overdue.isEmpty()) "Nothing is overdue right now."
                else "Overdue (${overdue.size}):\n${formatTitles(overdue)}"
            }
            "paused" in lowerPrompt -> {
                if (paused.isEmpty()) "You have no paused sessions right now."
                else "Paused work (${paused.size}):\n${formatTitles(paused)}"
            }
            "tomorrow" in lowerPrompt -> {
                if (tomorrowItems.isEmpty()) "Nothing scheduled for tomorrow yet."
                else "Tomorrow (${tomorrowItems.size}):\n${formatTitles(tomorrowItems)}"
            }
            "first" in lowerPrompt || "focus" in lowerPrompt || "priority" in lowerPrompt -> {
                val best = overdue.firstOrNull()
                    ?: todayItems.maxByOrNull {
                        when (it.priorityEnum) {
                            WorkPriority.HIGH -> 3
                            WorkPriority.MEDIUM -> 2
                            WorkPriority.LOW -> 1
                        }
                    }
                    ?: open.firstOrNull()
                if (best == null) {
                    "Your list is clear. Add a task whenever you're ready."
                } else {
                    val title = visibleTitle(best, data, unlockedProjectIds)
                    val reason = when {
                        overdue.any { it.id == best.id } -> "it's overdue"
                        best.priorityEnum == WorkPriority.HIGH -> "it's high priority"
                        best.statusEnum == WorkStatus.PAUSED -> "it's already in progress"
                        else -> "it's next on your schedule"
                    }
                    "Start with \"$title\" — $reason (${best.effectiveWorkPeriods}×${best.effectiveWorkMinutes}m)."
                }
            }
            else -> {
                val totalMinutes = todayItems.sumOf { it.totalWorkMinutes }
                buildString {
                    append("Daily report: ${todayItems.size} today")
                    if (totalMinutes > 0L) append(" (~${totalMinutes}m)")
                    append(", ${overdue.size} overdue, ${doneToday.size} completed.")
                    if (todayItems.isNotEmpty()) {
                        append("\n\nToday:\n")
                        append(formatTitles(todayItems))
                    } else if (tomorrowItems.isNotEmpty()) {
                        append("\n\nNext up tomorrow:\n")
                        append(formatTitles(tomorrowItems))
                    }
                }
            }
        }
    }

    private fun isReportOrQuery(lower: String): Boolean {
        val startsLikeQuery = lower.startsWith("what") || lower.startsWith("show") ||
            lower.startsWith("list") || lower.startsWith("how") || lower.startsWith("when") ||
            lower.startsWith("summary") || lower.startsWith("daily") || lower.startsWith("report")
        val asksSchedule = "overdue" in lower || "paused" in lower || "daily report" in lower ||
            "coming up" in lower || "focus on first" in lower || "what's" in lower
        return (startsLikeQuery && !lower.startsWith("add ") && !lower.startsWith("create ") && !lower.startsWith("plan ")) ||
            asksSchedule
    }

    private fun splitTaskSegments(text: String): List<String> {
        val stripped = text.replace(Regex("^(please\\s+)?(add|create|schedule|plan)\\s+(tasks?:?\\s*)?", RegexOption.IGNORE_CASE), "")
        return stripped
            .split(Regex("(?:\\s*;\\s*|\\n+|\\s+and\\s+(?=\\w))", RegexOption.IGNORE_CASE))
            .map { it.trim().trimEnd('.') }
            .filter { it.isNotBlank() }
    }

    private fun cleanLeadVerb(segment: String): String =
        segment.replace(Regex("^(task|item)\\s+to\\s+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("^(to\\s+)", RegexOption.IGNORE_CASE), "")
            .trim()
}
