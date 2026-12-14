package com.example.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class OfflineNlpTaskParserTest {

    private fun mondayMorning(): Long = Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, 30, 9, 0, 0) // Monday Nov 30, 2026
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Test
    fun parsesExactStudentPromptWithDayOnlyScheduleDeadlineDurationAndProjectTag() {
        val now = mondayMorning()
        val mathProj = SharedProject(id = "p_math", name = "Math Class")

        val parsed = OfflineNlpTaskParser.parse(
            input = "Create project presentation tomorrow, due Friday, for 2 hours #mathclass",
            projects = listOf(mathProj),
            nowMillis = now
        )

        assertEquals("Create project presentation", parsed.title)
        assertEquals("p_math", parsed.matchedProjectId)
        assertEquals(null, parsed.suggestedProjectName)

        // Tomorrow = Tuesday Dec 1, 2026, day-only -> 23:59:59, scheduleHasTime = false
        assertFalse(parsed.scheduleHasTime)
        val schedCal = Calendar.getInstance().apply { timeInMillis = parsed.scheduledStartMillis }
        assertEquals(Calendar.TUESDAY, schedCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(23, schedCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(59, schedCal.get(Calendar.MINUTE))

        // Due Friday = Friday Dec 4, 2026, 23:59:59
        val dueCal = Calendar.getInstance().apply { timeInMillis = parsed.deadlineMillis }
        assertEquals(Calendar.FRIDAY, dueCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(23, dueCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(59, dueCal.get(Calendar.MINUTE))

        // 2 hours = 120 minutes -> e.g., 4x30m
        assertTrue(parsed.durationExplicit)
        assertEquals(120L, parsed.pomodoroWorkPeriods * parsed.pomodoroWorkMinutes)
    }

    @Test
    fun parsesExplicit24HourAndAmPmClockTimesAndPomodoroMultiplier() {
        val now = mondayMorning()
        val parsed = OfflineNlpTaskParser.parse(
            input = "Fix bugs in #mygameproject tomorrow 14:30 3x25m !high",
            projects = emptyList(),
            nowMillis = now
        )

        assertEquals("Fix bugs", parsed.title)
        assertEquals("mygameproject", parsed.suggestedProjectName)
        assertTrue(parsed.scheduleHasTime)
        val cal = Calendar.getInstance().apply { timeInMillis = parsed.scheduledStartMillis }
        assertEquals(14, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, cal.get(Calendar.MINUTE))
        assertEquals(3L, parsed.pomodoroWorkPeriods)
        assertEquals(25L, parsed.pomodoroWorkMinutes)
        assertEquals("HIGH", parsed.priority)
        assertTrue(parsed.priorityExplicit)
    }

    @Test
    fun parsesInboxTagAndWeeklyOrIntervalRecurrence() {
        val now = mondayMorning()
        val sampleProj = SharedProject(id = "p1", name = "Work")

        val inboxWeekly = OfflineNlpTaskParser.parse(
            input = "Standup sync #inbox every Monday and Wednesday 9:30am",
            projects = listOf(sampleProj),
            nowMillis = now
        )
        assertEquals(SharedRecurrenceEngine.INBOX_PROJECT_ID, inboxWeekly.matchedProjectId)
        assertEquals("Standup sync", inboxWeekly.title)
        assertEquals(SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS, inboxWeekly.recurrenceType)
        assertEquals(SharedRecurrenceEngine.BIT_MON or SharedRecurrenceEngine.BIT_WED, inboxWeekly.recurrenceDaysMask)
        assertTrue(inboxWeekly.scheduledStartMillis > 0L)

        val intervalTask = OfflineNlpTaskParser.parse(
            input = "Water plants every 3 days",
            projects = listOf(sampleProj),
            nowMillis = now
        )
        assertEquals("Water plants", intervalTask.title)
        assertEquals(SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS, intervalTask.recurrenceType)
        assertEquals(3L, intervalTask.recurrenceIntervalDays)
        assertTrue(intervalTask.scheduledStartMillis > 0L)
    }

    @Test
    fun parsesOrdinalDayOfThisMonth() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 9, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val parsed = OfflineNlpTaskParser.parse(
            input = "Cancel gym membership on the 18th of this month",
            projects = emptyList(),
            nowMillis = now
        )

        assertTrue(parsed.scheduledStartMillis > now)
        val cal = Calendar.getInstance().apply { timeInMillis = parsed.scheduledStartMillis }
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH))
        assertEquals(18, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun parsesUntilDeadlineAndForNRepeatLimits() {
        val now = mondayMorning() // Monday Nov 30, 2026

        // 1. "Practice for final exams every day until Tuesday" -> Daily + deadline Dec 1 (Tuesday)
        val untilExam = OfflineNlpTaskParser.parse(
            input = "Practice for final exams every day until Tuesday",
            nowMillis = now
        )
        assertEquals("Practice for final exams", untilExam.title)
        assertEquals(SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS, untilExam.recurrenceType)
        assertEquals(1L, untilExam.recurrenceIntervalDays)
        assertTrue(untilExam.deadlineMillis > now)
        val examDueCal = Calendar.getInstance().apply { timeInMillis = untilExam.deadlineMillis }
        assertEquals(Calendar.TUESDAY, examDueCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(0L, untilExam.recurrenceMaxCount)

        // 2. "Practice jumping for 10 days" -> Daily + 10 completions
        val jumping = OfflineNlpTaskParser.parse(
            input = "Practice jumping for 10 days",
            nowMillis = now
        )
        assertEquals("Practice jumping", jumping.title)
        assertEquals(SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS, jumping.recurrenceType)
        assertEquals(1L, jumping.recurrenceIntervalDays)
        assertEquals(10L, jumping.recurrenceMaxCount)
        assertEquals(0L, jumping.recurrenceEndAfterDays)

        // 3. "Eat an apple every Monday for 10 days" -> Weekly Monday + 10 Mondays
        val mondayApples = OfflineNlpTaskParser.parse(
            input = "Eat an apple every Monday for 10 days",
            nowMillis = now
        )
        assertEquals("Eat an apple", mondayApples.title)
        assertEquals(SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS, mondayApples.recurrenceType)
        assertEquals(SharedRecurrenceEngine.BIT_MON, mondayApples.recurrenceDaysMask)
        assertEquals(10L, mondayApples.recurrenceMaxCount)

        // 4. "Take medicine every 3 days for 5 doses" -> Every 3 days + 5 completions
        val medsDoses = OfflineNlpTaskParser.parse(
            input = "Take medicine every 3 days for 5 doses",
            nowMillis = now
        )
        assertEquals("Take medicine", medsDoses.title)
        assertEquals(SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS, medsDoses.recurrenceType)
        assertEquals(3L, medsDoses.recurrenceIntervalDays)
        assertEquals(5L, medsDoses.recurrenceMaxCount)
        assertEquals(0L, medsDoses.recurrenceEndAfterDays)

        // 5. "Take medicine every 3 days for 12 days" -> Every 3 days + 12-day span
        val medsDays = OfflineNlpTaskParser.parse(
            input = "Take medicine every 3 days for 12 days",
            nowMillis = now
        )
        assertEquals("Take medicine", medsDays.title)
        assertEquals(SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS, medsDays.recurrenceType)
        assertEquals(3L, medsDays.recurrenceIntervalDays)
        assertEquals(0L, medsDays.recurrenceMaxCount)
        assertEquals(12L, medsDays.recurrenceEndAfterDays)
        assertTrue(medsDays.recurrenceEndAnchorMillis > 0L)
    }

    @Test
    fun ignoresUiCompoundPhrasesLikeTodayViewAndParsesActualDateAndCursorHashtag() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 13, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val taskPulseProj = SharedProject(id = "tp", name = "TaskPulse")

        val parsed = OfflineNlpTaskParser.parse(
            input = "Add option to hide overdue items in Today view Dec 20 #taskpulse",
            projects = listOf(taskPulseProj),
            nowMillis = now
        )

        assertEquals("Add option to hide overdue items in Today view", parsed.title)
        assertEquals("tp", parsed.matchedProjectId)
        val cal = Calendar.getInstance().apply { timeInMillis = parsed.scheduledStartMillis }
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH))
        assertEquals(20, cal.get(Calendar.DAY_OF_MONTH))
        assertFalse(parsed.scheduleHasTime)

        val q1 = OfflineNlpTaskParser.detectHashtagQueryAtCursor("Fix bug #tas", 12)
        assertEquals("tas", q1?.query)
        assertEquals(8, q1?.hashIndex)
        assertEquals(12, q1?.endIndex)

        val qEmpty = OfflineNlpTaskParser.detectHashtagQueryAtCursor("Fix bug #", 9)
        assertEquals("", qEmpty?.query)
        assertEquals(8, qEmpty?.hashIndex)

        val qNone = OfflineNlpTaskParser.detectHashtagQueryAtCursor("Fix bug #task done", 18)
        assertEquals(null, qNone)
    }

    @Test
    fun parsesNextWeekAsSundayPlus7OnSundayAndUpcomingMondayOtherwise() {
        val sundayDec13 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 13, 19, 45, 0) // Sunday Dec 13, 2026
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val parsedSunday = OfflineNlpTaskParser.parse(
            input = "Plan sprint next week",
            nowMillis = sundayDec13
        )
        val sunCal = Calendar.getInstance().apply { timeInMillis = parsedSunday.scheduledStartMillis }
        assertEquals(Calendar.DECEMBER, sunCal.get(Calendar.MONTH))
        assertEquals(20, sunCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(Calendar.SUNDAY, sunCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(7, OfflineNlpTaskParser.nextWeekOffsetDays(sundayDec13))
        assertEquals(6, OfflineNlpTaskParser.nextWeekendOffsetDays(sundayDec13))

        val wedDec16 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 16, 10, 0, 0) // Wednesday Dec 16, 2026
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val parsedWed = OfflineNlpTaskParser.parse(
            input = "Submit draft next week",
            nowMillis = wedDec16
        )
        val wedCal = Calendar.getInstance().apply { timeInMillis = parsedWed.scheduledStartMillis }
        assertEquals(Calendar.DECEMBER, wedCal.get(Calendar.MONTH))
        assertEquals(21, wedCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(Calendar.MONDAY, wedCal.get(Calendar.DAY_OF_WEEK))
    }

    @Test
    fun producesAccurateHighlightSpansForInlineTokenPills() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 13, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val mathProj = SharedProject(id = "p_math", name = "Math Class")
        val input = "Finish math tomorrow due Friday !high 2x25m every day #Math_Class"

        val parsed = OfflineNlpTaskParser.parse(
            input = input,
            projects = listOf(mathProj),
            nowMillis = now
        )

        val spanByCategory = parsed.highlightSpans.associate {
            it.category to input.substring(it.start, it.endExclusive)
        }
        assertEquals("#Math_Class", spanByCategory[NlpTokenCategory.PROJECT])
        assertEquals("!high", spanByCategory[NlpTokenCategory.PRIORITY])
        assertEquals("due Friday", spanByCategory[NlpTokenCategory.DEADLINE])
        assertEquals("2x25m", spanByCategory[NlpTokenCategory.DURATION])
        assertEquals("every day", spanByCategory[NlpTokenCategory.RECURRENCE])
        assertEquals("tomorrow", spanByCategory[NlpTokenCategory.SCHEDULE])

        // Compound UI phrase "Today view" must NOT highlight as a SCHEDULE span
        val compound = OfflineNlpTaskParser.parse(
            input = "Hide overdue in Today view #Math_Class",
            projects = listOf(mathProj),
            nowMillis = now
        )
        assertFalse(compound.highlightSpans.any { it.category == NlpTokenCategory.SCHEDULE })
        assertTrue(compound.highlightSpans.any { it.category == NlpTokenCategory.PROJECT })
    }
}

