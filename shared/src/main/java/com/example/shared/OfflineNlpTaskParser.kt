package com.example.shared

import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

enum class NlpParseSource {
    OFFLINE,
    AICORE
}

enum class NlpTokenCategory {
    PROJECT,
    SCHEDULE,
    DEADLINE,
    PRIORITY,
    DURATION,
    RECURRENCE
}

data class NlpHighlightSpan(
    val category: NlpTokenCategory,
    val start: Int,
    val endExclusive: Int
)

data class NlpParsedTask(
    val rawInput: String,
    val title: String,
    val matchedProjectId: String? = null,
    val suggestedProjectName: String? = null,
    val priority: String = "MEDIUM",
    val priorityExplicit: Boolean = false,
    val scheduledStartMillis: Long = 0L,
    val scheduleHasTime: Boolean = true,
    val deadlineMillis: Long = 0L,
    val deadlineHasTime: Boolean = false,
    val pomodoroWorkPeriods: Long = 2L,
    val pomodoroWorkMinutes: Long = 25L,
    val pomodoroBreakCount: Long = 1L,
    val pomodoroBreakMinutes: Long = 5L,
    val durationExplicit: Boolean = false,
    val recurrenceType: String = SharedRecurrenceEngine.RECURRENCE_NONE,
    val recurrenceDaysMask: Long = 0L,
    val recurrenceIntervalDays: Long = 1L,
    val recurrenceMaxCount: Long = 0L,
    val recurrenceEndAfterDays: Long = 0L,
    val recurrenceEndAnchorMillis: Long = 0L,
    val source: NlpParseSource = NlpParseSource.OFFLINE,
    val highlightSpans: List<NlpHighlightSpan> = emptyList()
)

object OfflineNlpTaskParser {

    private data class ParsedDateTime(
        val millis: Long,
        val hasExplicitTime: Boolean
    )

    private val MONTHS = mapOf(
        "jan" to Calendar.JANUARY, "january" to Calendar.JANUARY,
        "feb" to Calendar.FEBRUARY, "february" to Calendar.FEBRUARY,
        "mar" to Calendar.MARCH, "march" to Calendar.MARCH,
        "apr" to Calendar.APRIL, "april" to Calendar.APRIL,
        "may" to Calendar.MAY,
        "jun" to Calendar.JUNE, "june" to Calendar.JUNE,
        "jul" to Calendar.JULY, "july" to Calendar.JULY,
        "aug" to Calendar.AUGUST, "august" to Calendar.AUGUST,
        "sep" to Calendar.SEPTEMBER, "sept" to Calendar.SEPTEMBER, "september" to Calendar.SEPTEMBER,
        "oct" to Calendar.OCTOBER, "october" to Calendar.OCTOBER,
        "nov" to Calendar.NOVEMBER, "november" to Calendar.NOVEMBER,
        "dec" to Calendar.DECEMBER, "december" to Calendar.DECEMBER
    )

    private val WEEKDAYS = mapOf(
        "sun" to Calendar.SUNDAY, "sunday" to Calendar.SUNDAY,
        "mon" to Calendar.MONDAY, "monday" to Calendar.MONDAY,
        "tue" to Calendar.TUESDAY, "tues" to Calendar.TUESDAY, "tuesday" to Calendar.TUESDAY,
        "wed" to Calendar.WEDNESDAY, "wednesday" to Calendar.WEDNESDAY,
        "thu" to Calendar.THURSDAY, "thur" to Calendar.THURSDAY, "thurs" to Calendar.THURSDAY, "thursday" to Calendar.THURSDAY,
        "fri" to Calendar.FRIDAY, "friday" to Calendar.FRIDAY,
        "sat" to Calendar.SATURDAY, "saturday" to Calendar.SATURDAY
    )

    private const val DATE_EXPR_CORE =
        "(?:today|tonight|tomorrow|tmrw|this\\s+weekend|next\\s+week|in\\s+\\d+\\s+(?:day|days|week|weeks)|(?:this\\s+|next\\s+)?(?:sunday|sun|monday|mon|tuesday|tues|tue|wednesday|wed|thursday|thurs|thur|thu|friday|fri|saturday|sat)|(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t|tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\\s+\\d{1,2}(?:st|nd|rd|th)?|(?:the\\s+)?\\d{1,2}(?:st|nd|rd|th)\\s+of\\s+(?:this|next)\\s+month|the\\s+\\d{1,2}(?:st|nd|rd|th))"

    private const val TIME_EXPR_CORE =
        "(?:(?:at\\s+|@)?(?:\\d{1,2}(?::\\d{2})?\\s*(?:am|pm)|\\d{1,2}:\\d{2}|noon|midnight)|this\\s+(?:morning|afternoon|evening))"

    private val HASHTAG_REGEX = Regex("""(?:^|\s)(?:in|for|under|on)?\s*#([A-Za-z0-9_-]{1,40})\b""", RegexOption.IGNORE_CASE)
    private val PRIORITY_REGEX = Regex("""\b(?:!(?:high|urgent|med|medium|low|chill)|p[123])\b|!(?:high|urgent|med|medium|low|chill)\b""", RegexOption.IGNORE_CASE)
    private val POMO_MULTIPLIER_REGEX = Regex("""\b(\d{1,2})\s*[x×]\s*(\d{1,3})\s*(?:m|min|mins|minutes?)?\b""", RegexOption.IGNORE_CASE)
    private val POMO_COUNT_REGEX = Regex("""\b(\d{1,2})\s*(?:pomodoros?|pomos?|sessions?|blocks?)\b""", RegexOption.IGNORE_CASE)
    private val DURATION_CLAUSE_REGEX = Regex(
        """\b(?:for\s+)?(?:(\d+(?:\.\d+)?)\s*(?:hours?|hrs?|h)(?:\s*(?:and\s+)?(\d+)\s*(?:minutes?|mins?|m))?|(\d+)\s*(?:minutes?|mins?|m))\b""",
        RegexOption.IGNORE_CASE
    )
    private val DEADLINE_REGEX = Regex(
        """\b(?:due|by|deadline(?:\s+is)?|before|until)\s+(?:on\s+)?($DATE_EXPR_CORE(?:\s*(?:,|at)?\s*$TIME_EXPR_CORE)?|$TIME_EXPR_CORE(?:\s+$DATE_EXPR_CORE)?)""",
        RegexOption.IGNORE_CASE
    )
    private val SCHEDULE_NOW_REGEX = Regex("""\b(?:right\s+now|now|immediately)\b""", RegexOption.IGNORE_CASE)
    private val SCHEDULE_REL_REGEX = Regex("""\bin\s+(\d+)\s+(minutes?|mins?|m|hours?|hrs?|h)\b""", RegexOption.IGNORE_CASE)
    private val SCHEDULE_DATE_TIME_REGEX = Regex(
        """\b(?:(?:starting|from)\s+(?:on\s+)?|on\s+)?($DATE_EXPR_CORE(?:\s*(?:,|at)?\s*$TIME_EXPR_CORE)?)\b""",
        RegexOption.IGNORE_CASE
    )
    private val STANDALONE_TIME_REGEX = Regex(
        """\b(?:at\s+(\d{1,2}(?::\d{2})?\s*(?:am|pm)?|\d{1,2}:\d{2}|noon|midnight)|(\d{1,2}(?::\d{2})?\s*(?:am|pm))|(\d{1,2}:\d{2})|(this\s+(?:morning|afternoon|evening)))\b""",
        RegexOption.IGNORE_CASE
    )
    private val RECURRENCE_INTERVAL_DAYS_REGEX = Regex("""\bevery\s+(\d{1,3})\s+days?\b""", RegexOption.IGNORE_CASE)
    private val RECURRENCE_INTERVAL_WEEKS_REGEX = Regex("""\bevery\s+(\d{1,2})\s+weeks?\b""", RegexOption.IGNORE_CASE)
    private val RECURRENCE_WEEKLY_LITERAL_REGEX = Regex("""\b(?:every\s+week|weekly)\b""", RegexOption.IGNORE_CASE)
    private val RECURRENCE_WEEKDAYS_REGEX = Regex("""\b(?:every\s+weekday|on\s+weekdays|weekdays)\b""", RegexOption.IGNORE_CASE)
    private val RECURRENCE_WEEKENDS_REGEX = Regex("""\b(?:every\s+weekend|on\s+weekends|weekends)\b""", RegexOption.IGNORE_CASE)
    private val RECURRENCE_DAILY_REGEX = Regex("""\b(?:every\s+day|each\s+day|daily)\b""", RegexOption.IGNORE_CASE)
    private val RECURRENCE_EVERY_DAYS_LIST_REGEX = Regex(
        """\bevery\s+((?:sunday|sun|monday|mon|tuesday|tues|tue|wednesday|wed|thursday|thurs|thur|thu|friday|fri|saturday|sat)(?:\s*(?:,|&|and|/)\s*(?:sunday|sun|monday|mon|tuesday|tues|tue|wednesday|wed|thursday|thurs|thur|thu|friday|fri|saturday|sat))*)\b""",
        RegexOption.IGNORE_CASE
    )
    private val RECURRENCE_LIMIT_REGEX = Regex(
        """\bfor\s+(\d{1,4})\s+(days?|weeks?|times?|repeats?|doses?|occurrences?|cycles?)\b""",
        RegexOption.IGNORE_CASE
    )
    private val NON_TEMPORAL_FOLLOWING_WORD_REGEX = Regex(
        """^(?:\s+(?:view|screen|tab|page|card|list|mode|button|option|menu|panel|section|header|badge|bar|chip|widget|filter|setting|settings|layout|dialog|sheet|flyout|toggle|switch|item|items)\b|['’]s\b)""",
        RegexOption.IGNORE_CASE
    )
    private val EXPLICIT_MONTH_OR_ORDINAL_REGEX = Regex(
        """\b(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t|tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\s+\d{1,2}|\bthe\s+\d{1,2}(?:st|nd|rd|th)\b|\bin\s+\d+\s+(?:day|days|week|weeks)\b""",
        RegexOption.IGNORE_CASE
    )

    data class HashtagQueryAtCursor(
        val query: String,
        val hashIndex: Int,
        val endIndex: Int
    )

    fun detectHashtagQueryAtCursor(text: String, cursorIndex: Int): HashtagQueryAtCursor? {
        if (text.isEmpty() || cursorIndex <= 0) return null
        val safeCursor = cursorIndex.coerceIn(0, text.length)
        var idx = safeCursor - 1
        while (idx >= 0) {
            val ch = text[idx]
            if (ch == '#') {
                val boundaryOk = idx == 0 || text[idx - 1].isWhitespace()
                if (!boundaryOk) return null
                var end = safeCursor
                while (end < text.length && isValidTagChar(text[end])) {
                    end++
                }
                return HashtagQueryAtCursor(
                    query = text.substring(idx + 1, safeCursor),
                    hashIndex = idx,
                    endIndex = end
                )
            }
            if (!isValidTagChar(ch)) return null
            idx--
        }
        return null
    }

    private fun isValidTagChar(ch: Char): Boolean =
        ch.isLetterOrDigit() || ch == '_' || ch == '-'

    private fun isFollowedByNonTemporalNoun(input: String, matchEndExclusive: Int): Boolean {
        if (matchEndExclusive >= input.length) return false
        return NON_TEMPORAL_FOLLOWING_WORD_REGEX.containsMatchIn(input.substring(matchEndExclusive))
    }

    fun parse(
        input: String,
        projects: List<SharedProject> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): NlpParsedTask {
        val leadingTrim = input.indexOfFirst { !it.isWhitespace() }.let { if (it < 0) 0 else it }
        val raw = input.trim()
        if (raw.isEmpty()) {
            return NlpParsedTask(rawInput = "", title = "")
        }

        var working = raw
        val origIndexAtWorking = MutableList(working.length) { leadingTrim + it }
        val spans = mutableListOf<NlpHighlightSpan>()

        fun consumeWorkingRange(
            range: IntRange,
            category: NlpTokenCategory,
            highlightSubRange: IntRange = range
        ) {
            if (!range.isEmpty() && highlightSubRange.first in origIndexAtWorking.indices && highlightSubRange.last in origIndexAtWorking.indices) {
                var s = highlightSubRange.first
                var e = highlightSubRange.last
                while (s <= e && working[s].isWhitespace()) s++
                while (e >= s && working[e].isWhitespace()) e--
                if (s <= e) {
                    spans += NlpHighlightSpan(
                        category = category,
                        start = origIndexAtWorking[s],
                        endExclusive = origIndexAtWorking[e] + 1
                    )
                }
            }
            for (idx in range.last downTo range.first) {
                if (idx in origIndexAtWorking.indices) {
                    origIndexAtWorking.removeAt(idx)
                }
            }
            working = working.removeRange(range)
        }

        // 1. Extract #project tag (#inbox resolves explicitly to Inbox without creating a project)
        var matchedProjectId: String? = null
        var suggestedProjectName: String? = null
        val tagMatch = HASHTAG_REGEX.find(working)
        if (tagMatch != null) {
            val tagName = tagMatch.groupValues[1].trim()
            if (tagName.equals("inbox", ignoreCase = true)) {
                matchedProjectId = SharedRecurrenceEngine.INBOX_PROJECT_ID
            } else {
                val matched = matchProject(tagName, projects)
                if (matched != null) {
                    matchedProjectId = matched.id
                } else {
                    suggestedProjectName = tagName
                }
            }
            val hashPos = working.indexOf('#', tagMatch.range.first)
            val spanRange = if (hashPos in tagMatch.range) hashPos..tagMatch.range.last else tagMatch.range
            consumeWorkingRange(tagMatch.range, NlpTokenCategory.PROJECT, spanRange)
        }

        // 2. Extract priority
        var priority = "MEDIUM"
        var priorityExplicit = false
        val prioMatch = PRIORITY_REGEX.find(working)
        if (prioMatch != null) {
            val token = prioMatch.value.lowercase(Locale.US)
            priority = when {
                token.contains("high") || token.contains("urgent") || token == "p1" -> "HIGH"
                token.contains("low") || token.contains("chill") || token == "p3" -> "LOW"
                else -> "MEDIUM"
            }
            priorityExplicit = true
            consumeWorkingRange(prioMatch.range, NlpTokenCategory.PRIORITY)
        }

        // 3. Extract deadline (`due ...` / `by ...`) BEFORE generic schedule so "due Friday" doesn't get treated as schedule
        var deadlineMillis = 0L
        var deadlineHasTime = false
        val deadlineMatch = DEADLINE_REGEX.findAll(working).firstOrNull { m ->
            !isFollowedByNonTemporalNoun(working, m.range.last + 1)
        }
        if (deadlineMatch != null) {
            val expr = deadlineMatch.groupValues[1]
            val parsed = parseDateTimeExpression(expr, nowMillis, defaultDayOnlyToEndOfDay = true)
            if (parsed != null) {
                deadlineMillis = parsed.millis
                deadlineHasTime = parsed.hasExplicitTime
                consumeWorkingRange(deadlineMatch.range, NlpTokenCategory.DEADLINE)
            }
        }

        // 4. Extract Pomodoro / duration (`3x25m`, `for 2 hours`, `45m`, etc.)
        var workPeriods = 2L
        var workMinutes = 25L
        var breakCount = 1L
        var breakMinutes = 5L
        var durationExplicit = false

        val multMatch = POMO_MULTIPLIER_REGEX.find(working)
        if (multMatch != null) {
            val periods = multMatch.groupValues[1].toLongOrNull()?.coerceIn(1L, 12L)
            val mins = multMatch.groupValues[2].toLongOrNull()?.coerceIn(5L, 120L)
            if (periods != null && mins != null) {
                workPeriods = periods
                workMinutes = mins
                breakCount = (periods - 1L).coerceAtLeast(0L)
                durationExplicit = true
                consumeWorkingRange(multMatch.range, NlpTokenCategory.DURATION)
            }
        } else {
            val pomoCountMatch = POMO_COUNT_REGEX.find(working)
            if (pomoCountMatch != null) {
                val periods = pomoCountMatch.groupValues[1].toLongOrNull()?.coerceIn(1L, 12L)
                if (periods != null) {
                    workPeriods = periods
                    workMinutes = 25L
                    breakCount = (periods - 1L).coerceAtLeast(0L)
                    durationExplicit = true
                    consumeWorkingRange(pomoCountMatch.range, NlpTokenCategory.DURATION)
                }
            } else {
                // Skip duration check if preceded by "in " (e.g., "in 1 hour" is a relative start time!)
                val durMatch = DURATION_CLAUSE_REGEX.findAll(working).firstOrNull { match ->
                    val prefixStart = (match.range.first - 4).coerceAtLeast(0)
                    val prefix = working.substring(prefixStart, match.range.first).lowercase(Locale.US)
                    !prefix.endsWith("in ")
                }
                if (durMatch != null) {
                    val hoursRaw = durMatch.groupValues[1].toDoubleOrNull()
                    val extraMinsRaw = durMatch.groupValues[2].toDoubleOrNull() ?: 0.0
                    val minsOnlyRaw = durMatch.groupValues[3].toDoubleOrNull()
                    val totalMins = when {
                        hoursRaw != null -> (hoursRaw * 60.0 + extraMinsRaw).roundToInt().toLong()
                        minsOnlyRaw != null -> minsOnlyRaw.roundToInt().toLong()
                        else -> 0L
                    }.coerceIn(5L, 720L)
                    if (totalMins > 0L) {
                        val (p, m) = mapTotalMinutesToPomodoro(totalMins)
                        workPeriods = p
                        workMinutes = m
                        breakCount = (p - 1L).coerceAtLeast(0L)
                        durationExplicit = true
                        consumeWorkingRange(durMatch.range, NlpTokenCategory.DURATION)
                    }
                }
            }
        }

        // 5. Extract recurrence ("daily", "every 3 days", "weekdays", "every Mon & Thu", etc.)
        var recurrenceType = SharedRecurrenceEngine.RECURRENCE_NONE
        var recurrenceDaysMask = 0L
        var recurrenceIntervalDays = 1L

        val everyDaysListMatch = RECURRENCE_EVERY_DAYS_LIST_REGEX.find(working)
        val everyIntervalDaysMatch = RECURRENCE_INTERVAL_DAYS_REGEX.find(working)
        val everyIntervalWeeksMatch = RECURRENCE_INTERVAL_WEEKS_REGEX.find(working)
        val weekdaysMatch = RECURRENCE_WEEKDAYS_REGEX.find(working)
        val weekendsMatch = RECURRENCE_WEEKENDS_REGEX.find(working)
        val weeklyLiteralMatch = RECURRENCE_WEEKLY_LITERAL_REGEX.find(working)
        val dailyMatch = RECURRENCE_DAILY_REGEX.find(working)

        when {
            everyDaysListMatch != null -> {
                val daysListText = everyDaysListMatch.groupValues[1].lowercase(Locale.US)
                var mask = 0L
                for ((tok, calDay) in WEEKDAYS) {
                    if (Regex("""\b$tok\b""").containsMatchIn(daysListText)) {
                        mask = mask or SharedRecurrenceEngine.calendarDayToBit(calDay)
                    }
                }
                if (mask != 0L) {
                    recurrenceType = SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS
                    recurrenceDaysMask = mask
                    consumeWorkingRange(everyDaysListMatch.range, NlpTokenCategory.RECURRENCE)
                }
            }
            everyIntervalDaysMatch != null -> {
                val count = everyIntervalDaysMatch.groupValues[1].toLongOrNull()?.coerceIn(1L, 365L) ?: 1L
                recurrenceType = SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS
                recurrenceIntervalDays = count
                consumeWorkingRange(everyIntervalDaysMatch.range, NlpTokenCategory.RECURRENCE)
            }
            everyIntervalWeeksMatch != null -> {
                val weeks = everyIntervalWeeksMatch.groupValues[1].toLongOrNull()?.coerceIn(1L, 52L) ?: 1L
                recurrenceType = SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS
                recurrenceIntervalDays = (weeks * 7L).coerceIn(1L, 365L)
                consumeWorkingRange(everyIntervalWeeksMatch.range, NlpTokenCategory.RECURRENCE)
            }
            weekdaysMatch != null -> {
                recurrenceType = SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS
                recurrenceDaysMask = SharedRecurrenceEngine.WEEKDAYS_MASK
                consumeWorkingRange(weekdaysMatch.range, NlpTokenCategory.RECURRENCE)
            }
            weekendsMatch != null -> {
                recurrenceType = SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS
                recurrenceDaysMask = SharedRecurrenceEngine.WEEKENDS_MASK
                consumeWorkingRange(weekendsMatch.range, NlpTokenCategory.RECURRENCE)
            }
            weeklyLiteralMatch != null -> {
                recurrenceType = SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS
                recurrenceIntervalDays = 7L
                consumeWorkingRange(weeklyLiteralMatch.range, NlpTokenCategory.RECURRENCE)
            }
            dailyMatch != null -> {
                recurrenceType = SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS
                recurrenceIntervalDays = 1L
                consumeWorkingRange(dailyMatch.range, NlpTokenCategory.RECURRENCE)
            }
        }

        // 5b. Extract bounded recurrence limit ("for 10 days", "for 5 doses", "for 4 weeks", etc.)
        var recurrenceMaxCount = 0L
        var recurrenceEndAfterDays = 0L
        val limitMatch = RECURRENCE_LIMIT_REGEX.find(working)
        if (limitMatch != null) {
            val rawCount = limitMatch.groupValues[1].toLongOrNull() ?: 0L
            val unit = limitMatch.groupValues[2].lowercase(Locale.US)
            if (rawCount > 0L) {
                val isRecurringNow = SharedRecurrenceEngine.isRecurring(
                    recurrenceType,
                    recurrenceDaysMask,
                    recurrenceIntervalDays
                )
                when {
                    unit.startsWith("time") ||
                        unit.startsWith("repeat") ||
                        unit.startsWith("dose") ||
                        unit.startsWith("occ") ||
                        unit.startsWith("cycle") -> {
                        if (!isRecurringNow) {
                            recurrenceType = SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS
                            recurrenceIntervalDays = 1L
                        }
                        recurrenceMaxCount = rawCount.coerceIn(1L, SharedRecurrenceEngine.MAX_REPEAT_COUNT)
                    }
                    unit.startsWith("week") -> {
                        when {
                            !isRecurringNow -> {
                                recurrenceType = SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS
                                recurrenceIntervalDays = 1L
                                recurrenceMaxCount = (rawCount * 7L).coerceIn(1L, SharedRecurrenceEngine.MAX_REPEAT_COUNT)
                            }
                            recurrenceType == SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS -> {
                                val daysPerWeek = java.lang.Long.bitCount(
                                    SharedRecurrenceEngine.sanitizeMask(recurrenceDaysMask)
                                ).toLong().coerceAtLeast(1L)
                                recurrenceMaxCount = (rawCount * daysPerWeek).coerceIn(
                                    1L,
                                    SharedRecurrenceEngine.MAX_REPEAT_COUNT
                                )
                            }
                            recurrenceIntervalDays == 1L -> {
                                recurrenceMaxCount = (rawCount * 7L).coerceIn(1L, SharedRecurrenceEngine.MAX_REPEAT_COUNT)
                            }
                            else -> {
                                recurrenceEndAfterDays = (rawCount * 7L).coerceIn(
                                    1L,
                                    SharedRecurrenceEngine.MAX_END_AFTER_DAYS
                                )
                            }
                        }
                    }
                    unit.startsWith("day") -> {
                        when {
                            !isRecurringNow -> {
                                recurrenceType = SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS
                                recurrenceIntervalDays = 1L
                                recurrenceMaxCount = rawCount.coerceIn(1L, SharedRecurrenceEngine.MAX_REPEAT_COUNT)
                            }
                            recurrenceType == SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS ||
                                recurrenceIntervalDays == 1L -> {
                                recurrenceMaxCount = rawCount.coerceIn(1L, SharedRecurrenceEngine.MAX_REPEAT_COUNT)
                            }
                            else -> {
                                recurrenceEndAfterDays = rawCount.coerceIn(
                                    1L,
                                    SharedRecurrenceEngine.MAX_END_AFTER_DAYS
                                )
                            }
                        }
                    }
                }
                consumeWorkingRange(limitMatch.range, NlpTokenCategory.RECURRENCE)
            }
        }

        // 6. Extract scheduled time/day ("When I Want to Work")
        var scheduledStartMillis = 0L
        var scheduleHasTime = true

        val relMatch = SCHEDULE_REL_REGEX.find(working)
        val nowMatch = SCHEDULE_NOW_REGEX.find(working)
        val validDateCandidates = SCHEDULE_DATE_TIME_REGEX.findAll(working)
            .filter { m -> !isFollowedByNonTemporalNoun(working, m.range.last + 1) }
            .toList()
        val dateTimeMatch = validDateCandidates.firstOrNull { m ->
            EXPLICIT_MONTH_OR_ORDINAL_REGEX.containsMatchIn(m.groupValues[1])
        } ?: validDateCandidates.firstOrNull()

        when {
            nowMatch != null -> {
                scheduledStartMillis = nowMillis
                scheduleHasTime = true
                consumeWorkingRange(nowMatch.range, NlpTokenCategory.SCHEDULE)
            }
            relMatch != null -> {
                val amount = relMatch.groupValues[1].toLongOrNull() ?: 0L
                val unit = relMatch.groupValues[2].lowercase(Locale.US)
                val addMillis = if (unit.startsWith("h")) amount * 3_600_000L else amount * 60_000L
                if (addMillis > 0L) {
                    scheduledStartMillis = nowMillis + addMillis
                    scheduleHasTime = true
                    consumeWorkingRange(relMatch.range, NlpTokenCategory.SCHEDULE)
                }
            }
            dateTimeMatch != null -> {
                val expr = dateTimeMatch.groupValues[1]
                val parsed = parseDateTimeExpression(expr, nowMillis, defaultDayOnlyToEndOfDay = true)
                if (parsed != null) {
                    scheduledStartMillis = parsed.millis
                    scheduleHasTime = parsed.hasExplicitTime
                    consumeWorkingRange(dateTimeMatch.range, NlpTokenCategory.SCHEDULE)
                }
            }
            else -> {
                val timeOnlyMatch = STANDALONE_TIME_REGEX.find(working)
                if (timeOnlyMatch != null) {
                    val parsed = parseDateTimeExpression(timeOnlyMatch.value, nowMillis, defaultDayOnlyToEndOfDay = true)
                    if (parsed != null) {
                        scheduledStartMillis = if (recurrenceType == SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS) {
                            val baseDay = SharedRecurrenceEngine.initialOccurrenceMillis(
                                recurrenceType = recurrenceType,
                                recurrenceDaysMask = recurrenceDaysMask,
                                recurrenceIntervalDays = recurrenceIntervalDays,
                                nowMillis = nowMillis
                            )
                            val timeSrc = Calendar.getInstance().apply { timeInMillis = parsed.millis }
                            Calendar.getInstance().apply {
                                timeInMillis = baseDay
                                set(Calendar.HOUR_OF_DAY, timeSrc.get(Calendar.HOUR_OF_DAY))
                                set(Calendar.MINUTE, timeSrc.get(Calendar.MINUTE))
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }.timeInMillis
                        } else {
                            parsed.millis
                        }
                        scheduleHasTime = true
                        consumeWorkingRange(timeOnlyMatch.range, NlpTokenCategory.SCHEDULE)
                    }
                }
            }
        }

        // If a recurring phrase was given without an explicit start date, anchor it to the first upcoming occurrence.
        if (scheduledStartMillis <= 0L && SharedRecurrenceEngine.isRecurring(recurrenceType, recurrenceDaysMask, recurrenceIntervalDays)) {
            scheduledStartMillis = SharedRecurrenceEngine.initialOccurrenceMillis(
                recurrenceType = recurrenceType,
                recurrenceDaysMask = recurrenceDaysMask,
                recurrenceIntervalDays = recurrenceIntervalDays,
                nowMillis = nowMillis
            )
            scheduleHasTime = false
        }

        val recurrenceEndAnchorMillis = if (recurrenceEndAfterDays > 0L) {
            SharedRecurrenceEngine.resolveEndAnchorMillis(
                explicitAnchorMillis = 0L,
                scheduledStartMillis = scheduledStartMillis,
                nowMillis = nowMillis
            )
        } else {
            0L
        }

        // Clean up punctuation, double spaces, and dangling connectors
        val cleanedTitle = cleanTitle(working).ifBlank { raw }

        return NlpParsedTask(
            rawInput = raw,
            title = cleanedTitle,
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
            pomodoroBreakMinutes = breakMinutes,
            durationExplicit = durationExplicit,
            recurrenceType = recurrenceType,
            recurrenceDaysMask = recurrenceDaysMask,
            recurrenceIntervalDays = recurrenceIntervalDays,
            recurrenceMaxCount = recurrenceMaxCount,
            recurrenceEndAfterDays = recurrenceEndAfterDays,
            recurrenceEndAnchorMillis = recurrenceEndAnchorMillis,
            source = NlpParseSource.OFFLINE,
            highlightSpans = spans.sortedBy { it.start }
        )
    }

    fun nextWeekendOffsetDays(nowMillis: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        return when (dow) {
            Calendar.SATURDAY -> 7
            Calendar.SUNDAY -> 6
            else -> (Calendar.SATURDAY - dow + 7) % 7
        }
    }

    fun nextWeekOffsetDays(nowMillis: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        if (dow == Calendar.SUNDAY) {
            return 7
        }
        val toMonday = (Calendar.MONDAY - dow + 7) % 7
        return if (toMonday == 0) 7 else toMonday
    }

    fun matchProject(tagOrName: String, projects: List<SharedProject>): SharedProject? {
        val needle = tagOrName.trim().lowercase(Locale.US)
        if (needle.isEmpty()) return null
        val compactNeedle = needle.replace(Regex("[\\s_-]+"), "")
        return projects.firstOrNull { it.name.trim().equals(needle, ignoreCase = true) }
            ?: projects.firstOrNull { it.name.lowercase(Locale.US).replace(Regex("[\\s_-]+"), "") == compactNeedle }
            ?: projects.firstOrNull { it.name.lowercase(Locale.US).replace(Regex("[\\s_-]+"), "").startsWith(compactNeedle) }
    }

    fun mapTotalMinutesToPomodoro(totalMinutes: Long): Pair<Long, Long> {
        val safe = totalMinutes.coerceIn(5L, 720L)
        if (safe <= 60L) {
            return if (safe == 50L) 2L to 25L else 1L to safe
        }
        val preferredLengths = listOf(30L, 25L, 45L, 50L, 60L, 20L, 15L)
        for (len in preferredLengths) {
            if (safe % len == 0L) {
                val count = safe / len
                if (count in 1L..12L) return count to len
            }
        }
        val count = ((safe + 24L) / 25L).coerceIn(1L, 12L)
        val perSession = (safe / count).coerceIn(5L, 90L)
        return count to perSession
    }

    private fun parseDateTimeExpression(
        expr: String,
        nowMillis: Long,
        defaultDayOnlyToEndOfDay: Boolean
    ): ParsedDateTime? {
        val lower = expr.lowercase(Locale.US).trim()
        if (lower.isEmpty()) return null

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        var matchedDate = false

        when {
            lower.contains("today") -> {
                matchedDate = true
            }
            lower.contains("tonight") -> {
                matchedDate = true
                cal.set(Calendar.HOUR_OF_DAY, 20)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                return ParsedDateTime(cal.timeInMillis, hasExplicitTime = true)
            }
            lower.contains("tomorrow") || lower.contains("tmrw") -> {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                matchedDate = true
            }
            lower.contains("this weekend") -> {
                cal.add(Calendar.DAY_OF_YEAR, nextWeekendOffsetDays(nowMillis))
                matchedDate = true
            }
            lower.contains("next week") -> {
                cal.add(Calendar.DAY_OF_YEAR, nextWeekOffsetDays(nowMillis))
                matchedDate = true
            }
            Regex("""in\s+(\d+)\s+(day|days|week|weeks)""").find(lower) != null -> {
                val m = Regex("""in\s+(\d+)\s+(day|days|week|weeks)""").find(lower)!!
                val n = m.groupValues[1].toIntOrNull() ?: 1
                val isWeeks = m.groupValues[2].startsWith("w")
                cal.add(Calendar.DAY_OF_YEAR, if (isWeeks) n * 7 else n)
                matchedDate = true
            }
            else -> {
                val weekdayEntry = WEEKDAYS.entries.firstOrNull { (name, _) ->
                    Regex("""\b$name\b""").containsMatchIn(lower)
                }
                if (weekdayEntry != null) {
                    val targetDow = weekdayEntry.value
                    val currentDow = cal.get(Calendar.DAY_OF_WEEK)
                    var daysAhead = (targetDow - currentDow + 7) % 7
                    if (daysAhead == 0) daysAhead = 7
                    if (lower.contains("next ") && daysAhead < 7 && currentDow != targetDow) {
                        // "next friday" when today isn't Friday advances at least to that Friday (or week after if ambiguous; next upcoming is standard)
                    }
                    cal.add(Calendar.DAY_OF_YEAR, daysAhead)
                    matchedDate = true
                } else {
                    val monthRegex = Regex("""\b(${MONTHS.keys.joinToString("|")})\s+(\d{1,2})(?:st|nd|rd|th)?\b""")
                    val monthMatch = monthRegex.find(lower)
                    if (monthMatch != null) {
                        val month = MONTHS[monthMatch.groupValues[1]]
                        val day = monthMatch.groupValues[2].toIntOrNull()
                        if (month != null && day != null && day in 1..31) {
                            cal.set(Calendar.MONTH, month)
                            cal.set(Calendar.DAY_OF_MONTH, day)
                            if (cal.timeInMillis < nowMillis - 86_400_000L) {
                                cal.add(Calendar.YEAR, 1)
                            }
                            matchedDate = true
                        }
                    } else {
                        val ordinalMonthMatch = Regex("""\b(?:the\s+)?(\d{1,2})(?:st|nd|rd|th)(?:\s+of\s+(this|next)\s+month)?\b""")
                            .find(lower)
                        if (ordinalMonthMatch != null) {
                            val day = ordinalMonthMatch.groupValues[1].toIntOrNull()
                            val monthQualifier = ordinalMonthMatch.groupValues[2]
                            if (day != null && day in 1..31) {
                                if (monthQualifier == "next") {
                                    cal.add(Calendar.MONTH, 1)
                                }
                                val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                                cal.set(Calendar.DAY_OF_MONTH, day.coerceAtMost(maxDay))
                                if (monthQualifier.isEmpty() && cal.timeInMillis < nowMillis - 86_400_000L) {
                                    cal.add(Calendar.MONTH, 1)
                                    val nextMax = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                                    cal.set(Calendar.DAY_OF_MONTH, day.coerceAtMost(nextMax))
                                }
                                matchedDate = true
                            }
                        }
                    }
                }
            }
        }

        // Check for explicit clock time
        var hasExplicitTime = false
        val amPmMatch = Regex("""\b(\d{1,2})(?::(\d{2}))?\s*(am|pm)\b""").find(lower)
        val colon24Match = Regex("""\b([01]?\d|2[0-3]):([0-5]\d)\b""").find(lower)
        val atHourMatch = Regex("""\bat\s+(\d{1,2})\b""").find(lower)

        when {
            amPmMatch != null -> {
                var hour = amPmMatch.groupValues[1].toInt().coerceIn(1, 12)
                val minute = amPmMatch.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
                val isPm = amPmMatch.groupValues[3] == "pm"
                if (isPm && hour < 12) hour += 12
                if (!isPm && hour == 12) hour = 0
                cal.set(Calendar.HOUR_OF_DAY, hour)
                cal.set(Calendar.MINUTE, minute)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                hasExplicitTime = true
            }
            colon24Match != null -> {
                val hour = colon24Match.groupValues[1].toInt().coerceIn(0, 23)
                val minute = colon24Match.groupValues[2].toInt().coerceIn(0, 59)
                cal.set(Calendar.HOUR_OF_DAY, hour)
                cal.set(Calendar.MINUTE, minute)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                hasExplicitTime = true
            }
            lower.contains("noon") -> {
                cal.set(Calendar.HOUR_OF_DAY, 12)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                hasExplicitTime = true
            }
            lower.contains("midnight") -> {
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                hasExplicitTime = true
            }
            lower.contains("this morning") -> {
                cal.set(Calendar.HOUR_OF_DAY, 9)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                hasExplicitTime = true
            }
            lower.contains("this afternoon") -> {
                cal.set(Calendar.HOUR_OF_DAY, 14)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                hasExplicitTime = true
            }
            lower.contains("this evening") -> {
                cal.set(Calendar.HOUR_OF_DAY, 18)
                cal.set(Calendar.MINUTE, 30)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                hasExplicitTime = true
            }
            atHourMatch != null -> {
                val rawH = atHourMatch.groupValues[1].toIntOrNull()
                if (rawH != null && rawH in 0..23) {
                    cal.set(Calendar.HOUR_OF_DAY, rawH)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    hasExplicitTime = true
                }
            }
        }

        if (!matchedDate && !hasExplicitTime) return null

        if (!matchedDate && hasExplicitTime && cal.timeInMillis <= nowMillis) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }

        if (!hasExplicitTime && defaultDayOnlyToEndOfDay) {
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 0)
        }

        return ParsedDateTime(cal.timeInMillis, hasExplicitTime = hasExplicitTime)
    }

    private fun cleanTitle(raw: String): String {
        return raw
            .replace(Regex("""\s*,\s*(?:,\s*)+"""), ", ")
            .replace(Regex("""^[\s,;:-]+|[\s,;:-]+$"""), "")
            .replace(Regex("""\s+\b(?:for|at|by|on|in|due)$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
            .trimEnd(',', ';', ':')
            .trim()
    }
}
