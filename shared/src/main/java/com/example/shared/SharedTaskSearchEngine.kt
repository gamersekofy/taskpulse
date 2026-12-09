package com.example.shared

import java.util.Locale
import kotlin.math.min

enum class SearchStatusFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    DONE("Done")
}

enum class SearchDueWindow(val label: String) {
    ALL("Any Date"),
    OVERDUE("Overdue"),
    DUE_TODAY("Due Today"),
    SCHEDULED("Scheduled"),
    UNSCHEDULED("Unscheduled"),
    HAS_DEADLINE("Has Deadline")
}

data class SharedTaskSearchFilter(
    val query: String = "",
    val status: SearchStatusFilter = SearchStatusFilter.ALL,
    val priorities: Set<String> = emptySet(),
    val projectIds: Set<String> = emptySet(),
    val dueWindow: SearchDueWindow = SearchDueWindow.ALL
) {
    val activeFilterCount: Int
        get() {
            var count = 0
            if (status != SearchStatusFilter.ALL) count++
            if (priorities.isNotEmpty()) count++
            if (projectIds.isNotEmpty()) count++
            if (dueWindow != SearchDueWindow.ALL) count++
            return count
        }

    val isDefault: Boolean
        get() = query.isBlank() && activeFilterCount == 0
}

enum class SharedTaskMatchKind {
    NONE,
    EXACT_PHRASE,
    PREFIX_TOKEN,
    SUBSTRING,
    FUZZY
}

data class SharedSearchResult(
    val item: SharedWorkItem,
    val project: SharedProject?,
    val matchKind: SharedTaskMatchKind,
    val score: Int
)

/**
 * Deterministic exact + fuzzy task search and multi-dimensional filter engine shared between
 * Phone (:app) and Wear OS (:wear).
 */
object SharedTaskSearchEngine {

    private val NON_ALNUM = Regex("[^a-z0-9\\s]+")
    private val MULTI_SPACE = Regex("\\s+")

    fun search(
        items: List<SharedWorkItem>,
        projects: List<SharedProject>,
        filter: SharedTaskSearchFilter,
        nowMillis: Long = System.currentTimeMillis()
    ): List<SharedSearchResult> {
        val projectsById = projects.associateBy { it.id }
        val normalizedQuery = normalizeText(filter.query)
        val queryTokens = if (normalizedQuery.isEmpty()) emptyList() else normalizedQuery.split(' ').filter { it.isNotEmpty() }

        val matches = ArrayList<SharedSearchResult>(items.size)
        for (item in items) {
            if (!matchesFilters(item, filter, nowMillis)) continue
            val project = projectsById[item.projectId]
            val projectDisplayName = project?.name ?: if (item.projectId.isBlank()) {
                SharedRecurrenceEngine.INBOX_DISPLAY_NAME
            } else {
                ""
            }

            if (normalizedQuery.isEmpty()) {
                matches += SharedSearchResult(
                    item = item,
                    project = project,
                    matchKind = SharedTaskMatchKind.NONE,
                    score = baselineScore(item, nowMillis)
                )
            } else {
                val queryEval = evaluateQuery(item, projectDisplayName, normalizedQuery, queryTokens)
                if (queryEval != null) {
                    matches += SharedSearchResult(
                        item = item,
                        project = project,
                        matchKind = queryEval.second,
                        score = queryEval.first + baselineBonus(item, nowMillis)
                    )
                }
            }
        }

        return matches.sortedWith(
            compareByDescending<SharedSearchResult> { it.score }
                .thenBy { it.item.status == "DONE" }
                .thenByDescending { priorityRank(it.item.priority) }
                .thenBy { if (it.item.deadlineMillis > 0L) it.item.deadlineMillis else Long.MAX_VALUE }
                .thenBy { it.item.title.lowercase(Locale.US) }
        )
    }

    private fun matchesFilters(
        item: SharedWorkItem,
        filter: SharedTaskSearchFilter,
        nowMillis: Long
    ): Boolean {
        val isDone = item.status == "DONE"
        when (filter.status) {
            SearchStatusFilter.ALL -> Unit
            SearchStatusFilter.ACTIVE -> if (isDone) return false
            SearchStatusFilter.DONE -> if (!isDone) return false
        }

        if (filter.priorities.isNotEmpty() && item.priority !in filter.priorities) {
            return false
        }

        if (filter.projectIds.isNotEmpty()) {
            val matchesInbox = SharedRecurrenceEngine.INBOX_FILTER_KEY in filter.projectIds && item.projectId.isBlank()
            val matchesProj = item.projectId.isNotBlank() && item.projectId in filter.projectIds
            if (!matchesInbox && !matchesProj) {
                return false
            }
        }

        when (filter.dueWindow) {
            SearchDueWindow.ALL -> Unit
            SearchDueWindow.OVERDUE -> {
                if (isDone || item.deadlineMillis <= 0L || item.deadlineMillis >= nowMillis) return false
            }
            SearchDueWindow.DUE_TODAY -> {
                val dueToday = item.deadlineMillis > 0L && SharedTimeFormatting.isSameDay(item.deadlineMillis, nowMillis)
                val schedToday = item.scheduledStartMillis > 0L && SharedTimeFormatting.isSameDay(item.scheduledStartMillis, nowMillis)
                if (!dueToday && !schedToday) return false
            }
            SearchDueWindow.SCHEDULED -> {
                if (item.scheduledStartMillis <= 0L) return false
            }
            SearchDueWindow.UNSCHEDULED -> {
                if (item.scheduledStartMillis > 0L) return false
            }
            SearchDueWindow.HAS_DEADLINE -> {
                if (item.deadlineMillis <= 0L) return false
            }
        }
        return true
    }

    private fun evaluateQuery(
        item: SharedWorkItem,
        projectName: String,
        normalizedQuery: String,
        queryTokens: List<String>
    ): Pair<Int, SharedTaskMatchKind>? {
        val normTitle = normalizeText(item.title)
        val normNotes = normalizeText(item.notes)
        val normProj = normalizeText(projectName)

        // 1. Exact phrase checks across fields
        if (normTitle == normalizedQuery) {
            return 10_000 to SharedTaskMatchKind.EXACT_PHRASE
        }
        if (normTitle.startsWith(normalizedQuery)) {
            return 9_000 to SharedTaskMatchKind.EXACT_PHRASE
        }
        if (normTitle.contains(normalizedQuery)) {
            return 8_200 to SharedTaskMatchKind.EXACT_PHRASE
        }
        if (normProj.isNotEmpty() && normProj.contains(normalizedQuery)) {
            return 7_600 to SharedTaskMatchKind.EXACT_PHRASE
        }
        if (normNotes.isNotEmpty() && normNotes.contains(normalizedQuery)) {
            return 7_000 to SharedTaskMatchKind.EXACT_PHRASE
        }

        // 2. Per-token evaluation across combined fields (title words weighted highest)
        val titleWords = normTitle.split(' ').filter { it.isNotEmpty() }
        val projWords = normProj.split(' ').filter { it.isNotEmpty() }
        val noteWords = normNotes.split(' ').filter { it.isNotEmpty() }

        var totalScore = 0
        var strongestKind = SharedTaskMatchKind.EXACT_PHRASE

        for (qTok in queryTokens) {
            val tokenMatch = bestTokenMatch(qTok, titleWords, projWords, noteWords, normTitle, normProj, normNotes)
                ?: return null
            totalScore += tokenMatch.first
            strongestKind = combineKind(strongestKind, tokenMatch.second)
        }

        // Fallback ordered subsequence check for single compact queries if tokens failed? Handled inside bestTokenMatch.
        return totalScore to strongestKind
    }

    private fun bestTokenMatch(
        qTok: String,
        titleWords: List<String>,
        projWords: List<String>,
        noteWords: List<String>,
        normTitle: String,
        normProj: String,
        normNotes: String
    ): Pair<Int, SharedTaskMatchKind>? {
        // Exact word match
        if (qTok in titleWords) return 2_400 to SharedTaskMatchKind.EXACT_PHRASE
        if (qTok in projWords) return 1_900 to SharedTaskMatchKind.EXACT_PHRASE
        if (qTok in noteWords) return 1_500 to SharedTaskMatchKind.EXACT_PHRASE

        // Word prefix match
        if (titleWords.any { it.startsWith(qTok) }) return 1_800 to SharedTaskMatchKind.PREFIX_TOKEN
        if (projWords.any { it.startsWith(qTok) }) return 1_450 to SharedTaskMatchKind.PREFIX_TOKEN
        if (noteWords.any { it.startsWith(qTok) }) return 1_150 to SharedTaskMatchKind.PREFIX_TOKEN

        // Substring match
        if (qTok.length >= 2) {
            if (normTitle.contains(qTok)) return 1_300 to SharedTaskMatchKind.SUBSTRING
            if (normProj.contains(qTok)) return 1_050 to SharedTaskMatchKind.SUBSTRING
            if (normNotes.contains(qTok)) return 850 to SharedTaskMatchKind.SUBSTRING
        }

        // Bounded Levenshtein fuzzy match on individual words
        val maxEdits = when {
            qTok.length >= 6 -> 2
            qTok.length >= 3 -> 1
            else -> 0
        }
        if (maxEdits > 0) {
            var bestDist = Int.MAX_VALUE
            var bestScore = 0
            for (word in titleWords) {
                val d = boundedLevenshtein(qTok, word, maxEdits)
                if (d in 1..maxEdits && d < bestDist) {
                    bestDist = d
                    bestScore = 900 - (d * 200)
                }
            }
            for (word in projWords) {
                val d = boundedLevenshtein(qTok, word, maxEdits)
                if (d in 1..maxEdits && d < bestDist) {
                    bestDist = d
                    bestScore = 700 - (d * 180)
                }
            }
            for (word in noteWords) {
                val d = boundedLevenshtein(qTok, word, maxEdits)
                if (d in 1..maxEdits && d < bestDist) {
                    bestDist = d
                    bestScore = 520 - (d * 150)
                }
            }
            if (bestDist <= maxEdits) {
                return bestScore to SharedTaskMatchKind.FUZZY
            }
        }

        // Ordered character subsequence fallback on title/project for len >= 3 (e.g. "tsk" -> "task")
        if (qTok.length >= 3) {
            if (isOrderedSubsequence(qTok, normTitle.replace(" ", ""))) {
                return 320 to SharedTaskMatchKind.FUZZY
            }
            if (normProj.isNotEmpty() && isOrderedSubsequence(qTok, normProj.replace(" ", ""))) {
                return 240 to SharedTaskMatchKind.FUZZY
            }
        }

        return null
    }

    private fun combineKind(current: SharedTaskMatchKind, next: SharedTaskMatchKind): SharedTaskMatchKind {
        // Rank match strictness: EXACT_PHRASE < PREFIX_TOKEN < SUBSTRING < FUZZY
        val order = listOf(
            SharedTaskMatchKind.EXACT_PHRASE,
            SharedTaskMatchKind.PREFIX_TOKEN,
            SharedTaskMatchKind.SUBSTRING,
            SharedTaskMatchKind.FUZZY
        )
        return if (order.indexOf(next) > order.indexOf(current)) next else current
    }

    private fun baselineScore(item: SharedWorkItem, nowMillis: Long): Int {
        var score = when (item.status) {
            "IN_PROGRESS" -> 500
            "PAUSED" -> 350
            "TODO" -> 200
            else -> 0
        }
        score += priorityRank(item.priority) * 30
        if (item.status != "DONE" && item.deadlineMillis > 0L && item.deadlineMillis < nowMillis) {
            score += 120
        }
        return score
    }

    private fun baselineBonus(item: SharedWorkItem, nowMillis: Long): Int {
        var bonus = 0
        if (item.status != "DONE") bonus += 40
        if (item.status == "IN_PROGRESS") bonus += 25
        if (item.status != "DONE" && item.deadlineMillis in 1L until nowMillis) bonus += 15
        bonus += priorityRank(item.priority) * 5
        return bonus
    }

    private fun priorityRank(priority: String): Int = when (priority) {
        "HIGH" -> 3
        "MEDIUM" -> 2
        else -> 1
    }

    internal fun normalizeText(raw: String): String =
        raw.lowercase(Locale.US)
            .replace(NON_ALNUM, " ")
            .replace(MULTI_SPACE, " ")
            .trim()

    internal fun boundedLevenshtein(a: String, b: String, maxDistance: Int): Int {
        if (kotlin.math.abs(a.length - b.length) > maxDistance) return maxDistance + 1
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            var rowMin = curr[0]
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(
                    min(prev[j] + 1, curr[j - 1] + 1),
                    prev[j - 1] + cost
                )
                if (curr[j] < rowMin) rowMin = curr[j]
            }
            if (rowMin > maxDistance) return maxDistance + 1
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }

    internal fun isOrderedSubsequence(query: String, target: String): Boolean {
        if (query.isEmpty() || query.length > target.length) return false
        var qi = 0
        var ti = 0
        while (qi < query.length && ti < target.length) {
            if (query[qi] == target[ti]) qi++
            ti++
        }
        return qi == query.length
    }
}
