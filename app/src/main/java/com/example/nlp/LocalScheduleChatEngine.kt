package com.example.nlp

import com.example.data.WorkItem
import com.example.data.WorkPriority
import com.example.data.WorkStatus
import com.example.data.toShared
import com.example.shared.NlpParsedTask
import com.example.shared.OfflineNlpTaskParser
import com.example.shared.PublicAliasGenerator
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkspaceFilter
import com.example.ui.DashboardData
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
    val fallbackNote: String? = null,
    val drafts: List<ScheduleChatDraftTask> = emptyList()
)

/**
 * Hybrid experimental scheduling chat engine:
 * - When on-device AICore (Gemini Nano) is available, routes multi-turn conversation, intent
 *   detection (`chat | report | query | create_tasks`), and task drafting through
 *   [AiCoreTaskEnhancer.chatWithAiCore] using strictly alias-masked workspace context.
 * - On devices without AICore (or if Gemini Nano errors/times out), handles greetings/small talk
 *   conversationally, answers schedule reports accurately, and only drafts tasks when explicit
 *   task-creation intent is present — never turning casual phrases like "Hello" into tasks.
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

    internal fun buildMaskedWorkspaceContext(
        data: DashboardData,
        nowMillis: Long,
        unlockedProjectIds: Set<String>
    ): String {
        val open = data.workItems.filter { it.statusEnum != WorkStatus.DONE }
        val doneCount = data.workItems.count { it.statusEnum == WorkStatus.DONE }
        val overdue = open.filter { SharedWorkspaceFilter.isWorkItemOverdue(it.toShared(), nowMillis) }
        val todayItems = open.filter {
            it.scheduledStartMillis > 0L && SharedTimeFormatting.isSameDay(it.scheduledStartMillis, nowMillis)
        }
        val tomorrowMillis = nowMillis + 86_400_000L
        val tomorrowItems = open.filter {
            it.scheduledStartMillis > 0L && SharedTimeFormatting.isSameDay(it.scheduledStartMillis, tomorrowMillis)
        }
        val paused = open.filter { it.statusEnum == WorkStatus.PAUSED }
        val unlockedProjects = data.projects
            .filter { !it.archived && !PublicAliasGenerator.isProjectLocked(it.toShared(), unlockedProjectIds) }
            .take(10)
            .map { it.name }

        fun summarizeList(label: String, items: List<WorkItem>, limit: Int): String {
            if (items.isEmpty()) return "$label (0): none"
            val rows = items.take(limit).joinToString("; ") { item ->
                val title = visibleTitle(item, data, unlockedProjectIds)
                val mins = "${item.effectiveWorkPeriods}x${item.effectiveWorkMinutes}m"
                "$title [$mins, ${item.priority}]"
            }
            return "$label (${items.size}): $rows"
        }

        val todayMinutes = todayItems.sumOf { it.totalWorkMinutes }
        return buildString {
            appendLine("Counts: ${open.size} open, ${todayItems.size} today (~${todayMinutes}m), ${overdue.size} overdue, ${tomorrowItems.size} tomorrow, ${paused.size} paused, $doneCount completed.")
            appendLine(summarizeList("Overdue", overdue, 5))
            appendLine(summarizeList("Today", todayItems, 6))
            appendLine(summarizeList("Tomorrow", tomorrowItems, 5))
            appendLine(summarizeList("Paused", paused, 4))
            if (unlockedProjects.isNotEmpty()) {
                appendLine("Projects: ${unlockedProjects.joinToString(", ")}")
            }
        }.trim()
    }

    suspend fun respond(
        userPrompt: String,
        data: DashboardData,
        nowMillis: Long,
        unlockedProjectIds: Set<String>,
        aiCoreAvailable: Boolean,
        history: List<ScheduleChatMessage> = emptyList()
    ): ScheduleChatMessage {
        val trimmed = userPrompt.trim()
        val lower = trimmed.lowercase(Locale.US)
        var fallbackNote: String? = null

        // 1. Primary path: Conversational on-device Gemini Nano (AICore) with masked schedule context.
        if (aiCoreAvailable && trimmed.isNotEmpty()) {
            val context = buildMaskedWorkspaceContext(data, nowMillis, unlockedProjectIds)
            val turns = history.takeLast(6).map {
                AiCoreChatTurn(isUser = it.role == ChatRole.USER, text = it.text)
            }
            val aiResult = AiCoreTaskEnhancer.chatWithAiCore(
                userPrompt = trimmed,
                maskedScheduleContext = context,
                recentHistory = turns,
                nowMillis = nowMillis
            )
            if (aiResult.usedAiCore) {
                if (aiResult.intent == "create_tasks" && aiResult.taskInputs.isNotEmpty()) {
                    val drafts = parseTaskCandidates(aiResult.taskInputs, data, nowMillis)
                    if (drafts.isNotEmpty()) {
                        return ScheduleChatMessage(
                            role = ChatRole.ASSISTANT,
                            text = aiResult.replyText.ifBlank {
                                if (drafts.size == 1) "Draft ready. Review, edit, or approve it below."
                                else "Prepared ${drafts.size} task drafts below."
                            },
                            usedOnDeviceAi = true,
                            drafts = drafts
                        )
                    }
                }
                if (aiResult.replyText.isNotBlank()) {
                    return ScheduleChatMessage(
                        role = ChatRole.ASSISTANT,
                        text = aiResult.replyText,
                        usedOnDeviceAi = true
                    )
                }
            } else {
                fallbackNote = aiResult.fallbackReason
            }
        }

        // 2. Smart Local Fallback: greetings/small talk -> conversational reply (never create tasks!)
        if (isGreetingOrSmallTalk(lower)) {
            return ScheduleChatMessage(
                role = ChatRole.ASSISTANT,
                text = buildConversationalFallback(lower, data, nowMillis, unlockedProjectIds),
                usedOnDeviceAi = false,
                fallbackNote = fallbackNote
            )
        }

        // 3. Deterministic schedule report / query path
        if (isReportOrQuery(lower)) {
            return ScheduleChatMessage(
                role = ChatRole.ASSISTANT,
                text = buildLocalAnswer(lower, data, nowMillis, unlockedProjectIds),
                usedOnDeviceAi = false,
                fallbackNote = fallbackNote
            )
        }

        // 4. Only create task drafts locally when the user expresses clear task intent
        if (hasExplicitTaskIntent(lower)) {
            val rawSegments = splitTaskSegments(trimmed)
            val drafts = parseTaskCandidates(rawSegments, data, nowMillis)
            if (drafts.isNotEmpty()) {
                val lead = if (drafts.size == 1) {
                    "Draft ready. Review, edit, or approve it below."
                } else {
                    "Prepared ${drafts.size} task drafts. Approve the ones you want to keep."
                }
                return ScheduleChatMessage(
                    role = ChatRole.ASSISTANT,
                    text = lead,
                    usedOnDeviceAi = false,
                    fallbackNote = fallbackNote,
                    drafts = drafts
                )
            }
        }

        // 5. Ambiguous / casual non-task message -> helpful guidance instead of bogus task draft
        return ScheduleChatMessage(
            role = ChatRole.ASSISTANT,
            text = "I can summarize your schedule, check overdue or paused work, or draft tasks when you say something like \"Add write slides tomorrow 3pm\".",
            usedOnDeviceAi = false,
            fallbackNote = fallbackNote
        )
    }

    private fun parseTaskCandidates(
        segments: List<String>,
        data: DashboardData,
        nowMillis: Long
    ): List<ScheduleChatDraftTask> {
        val sharedProjects = data.projects.map { it.toShared() }
        return segments.take(4).mapNotNull { segment ->
            val cleaned = cleanLeadVerb(segment)
            if (cleaned.length < 2) return@mapNotNull null
            val parsed = OfflineNlpTaskParser.parse(
                input = cleaned,
                projects = sharedProjects,
                nowMillis = nowMillis
            )
            if (parsed.title.isNotBlank()) ScheduleChatDraftTask(parsed = parsed) else null
        }
    }

    internal fun buildConversationalFallback(
        lowerPrompt: String,
        data: DashboardData,
        nowMillis: Long,
        unlockedProjectIds: Set<String>
    ): String {
        val open = data.workItems.filter { it.statusEnum != WorkStatus.DONE }
        val overdueCount = open.count { SharedWorkspaceFilter.isWorkItemOverdue(it.toShared(), nowMillis) }
        val todayCount = open.count {
            it.scheduledStartMillis > 0L && SharedTimeFormatting.isSameDay(it.scheduledStartMillis, nowMillis)
        }
        return when {
            lowerPrompt.contains("thank") || lowerPrompt == "ty" || lowerPrompt == "thx" ->
                "Anytime. Ask whenever you want a quick schedule check or new task draft."
            lowerPrompt.contains("bye") || lowerPrompt.contains("see ya") || lowerPrompt.contains("good night") ->
                "See you later. Your tasks are right here when you're ready."
            lowerPrompt.contains("how are you") || lowerPrompt.contains("what's up") || lowerPrompt == "sup" ->
                "Ready to help. You currently have $todayCount today and $overdueCount overdue."
            lowerPrompt.contains("help") || lowerPrompt.contains("what can you do") || lowerPrompt.contains("who are you") ->
                "Ask for a daily report, what's overdue or paused, what to focus on first, or say \"Add <task> tomorrow 2pm\" to draft a task."
            else -> {
                val summary = when {
                    todayCount == 0 && overdueCount == 0 -> "Your queue looks clear right now."
                    overdueCount > 0 -> "You have $todayCount scheduled today and $overdueCount overdue."
                    else -> "You have $todayCount task${if (todayCount == 1) "" else "s"} scheduled today."
                }
                "Hey! $summary Ask for a daily report, pick what to focus on first, or tell me a task to add."
            }
        }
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

    internal fun isGreetingOrSmallTalk(lower: String): Boolean {
        val normalized = lower.replace(Regex("[^a-z0-9'\\s]"), "").trim()
        if (normalized.isEmpty()) return true
        val exact = setOf(
            "hi", "hey", "hello", "yo", "sup", "hola", "heya", "greetings",
            "good morning", "good afternoon", "good evening", "good night",
            "thanks", "thank you", "thx", "ty", "cheers",
            "ok", "okay", "cool", "nice", "great", "awesome", "got it",
            "bye", "goodbye", "see ya", "later",
            "help", "what can you do", "who are you", "how are you", "what's up", "whats up"
        )
        if (normalized in exact) return true
        return Regex("^(hi|hey|hello|yo|good morning|good afternoon|good evening)\\b").containsMatchIn(normalized) &&
            !hasExplicitTaskIntent(lower) &&
            !isReportOrQuery(lower) &&
            normalized.split(Regex("\\s+")).size <= 5
    }

    internal fun isReportOrQuery(lower: String): Boolean {
        val startsLikeQuery = lower.startsWith("what") || lower.startsWith("show") ||
            lower.startsWith("list") || lower.startsWith("how") || lower.startsWith("when") ||
            lower.startsWith("summary") || lower.startsWith("daily") || lower.startsWith("report")
        val asksSchedule = "overdue" in lower || "paused" in lower || "daily report" in lower ||
            "coming up" in lower || "focus on first" in lower || "what's" in lower
        return (startsLikeQuery && !lower.startsWith("add ") && !lower.startsWith("create ") && !lower.startsWith("plan ")) ||
            asksSchedule
    }

    internal fun hasExplicitTaskIntent(lower: String): Boolean {
        val leadVerb = Regex(
            "^(please\\s+)?(add|create|schedule|plan|remind\\s+me|make\\s+(a\\s+)?task|new\\s+task|task:|todo:|put\\b|set\\s+a\\s+reminder|i\\s+need\\s+to|need\\s+to|don't\\s+forget\\s+to)\\b"
        )
        if (leadVerb.containsMatchIn(lower)) return true
        val schedulingSignals = Regex(
            "(#\\w+|\\btomorrow\\b|\\btoday\\b|\\btonight\\b|\\bnext\\s+week\\b|\\b(mon|tue|wed|thu|fri|sat|sun)(day)?\\b|\\bat\\s+\\d{1,2}(:\\d{2})?\\s*(am|pm)?\\b|\\b\\d+\\s*(m|min|mins|minute|minutes|h|hr|hrs|hour|hours)\\b|\\b(high|low|medium)\\s+priority\\b|\\bdue\\s+(by|on|tomorrow|today|next)\\b)"
        )
        return schedulingSignals.containsMatchIn(lower) && lower.split(Regex("\\s+")).size >= 2
    }

    private fun splitTaskSegments(text: String): List<String> {
        val stripped = text.replace(
            Regex("^(please\\s+)?(add|create|schedule|plan|remind\\s+me\\s+to|make\\s+(a\\s+)?task\\s+(to\\s+)?|i\\s+need\\s+to|need\\s+to|don't\\s+forget\\s+to)\\s+(tasks?:?\\s*)?", RegexOption.IGNORE_CASE),
            ""
        )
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
