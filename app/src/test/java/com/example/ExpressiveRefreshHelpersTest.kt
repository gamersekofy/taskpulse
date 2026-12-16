package com.example

import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.liveupdates.WorkSessionNotificationHelper
import com.example.nlp.AiCoreTaskEnhancer
import com.example.nlp.AiWorkloadInsight
import com.example.ui.components.formatWalletExpiryTag
import com.example.ui.components.walletCardStyleIndex
import com.example.ui.sheets.clampHighlightHorizontalPads
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpressiveRefreshHelpersTest {

    @Test
    fun formatTimeUntilDeadline_formatsDaysHoursMinutesAndOverdue() {
        val now = 1_700_000_000_000L
        assertEquals("none", AiCoreTaskEnhancer.formatTimeUntilDeadline(0L, now))
        assertEquals("due now", AiCoreTaskEnhancer.formatTimeUntilDeadline(now + 20_000L, now))
        assertEquals("in 15 minutes", AiCoreTaskEnhancer.formatTimeUntilDeadline(now + 15L * 60_000L, now))
        assertEquals("in 5 hours", AiCoreTaskEnhancer.formatTimeUntilDeadline(now + 5L * 3_600_000L, now))
        assertEquals("in 4 days", AiCoreTaskEnhancer.formatTimeUntilDeadline(now + 4L * 86_400_000L, now))
        assertEquals("overdue by 2 hours", AiCoreTaskEnhancer.formatTimeUntilDeadline(now - 2L * 3_600_000L, now))
    }

    @Test
    fun conflatesTimerWithDeadline_catchesTimerPresentedAsDeadline() {
        val now = 1_700_000_000_000L
        val fourDaysAway = now + 4L * 86_400_000L
        val fortyMinsAway = now + 40L * 60_000L

        assertTrue(
            AiCoreTaskEnhancer.conflatesTimerWithDeadline(
                text = "You have 30 minutes left to finish before the deadline.",
                workTimerMinutesLeft = 30L,
                deadlineMillis = fourDaysAway,
                nowMillis = now
            )
        )
        assertFalse(
            AiCoreTaskEnhancer.conflatesTimerWithDeadline(
                text = "30 minutes of focus left today; deadline is in 4 days.",
                workTimerMinutesLeft = 30L,
                deadlineMillis = fortyMinsAway,
                nowMillis = now
            )
        )
        assertFalse(
            AiCoreTaskEnhancer.conflatesTimerWithDeadline(
                text = "Knock out one 30 minute focus block now.",
                workTimerMinutesLeft = 30L,
                deadlineMillis = fourDaysAway,
                nowMillis = now
            )
        )
    }

    @Test
    fun parseWorkloadInsightJson_rejectsConflatedRationaleAndFallsBack() {
        val now = 1_700_000_000_000L
        val item = WorkItem(
            id = "dc1",
            projectId = "p1",
            title = "DataCamp Extra Credit",
            status = WorkStatus.TODO.name,
            pomodoroWorkMinutes = 30L,
            pomodoroWorkPeriods = 2L,
            deadlineMillis = now + 4L * 86_400_000L
        )
        val fallback = AiWorkloadInsight(
            recommendedItemId = "dc1",
            recommendedTitle = "DataCamp Extra Credit",
            headline = "Start DataCamp",
            rationale = "Due in 4 days. One 30m block moves it forward.",
            totalPlannedMinutes = 60L,
            usedAiCore = false
        )
        val badJson = """
            {"recommendedId":"dc1","headline":"Finish DataCamp","rationale":"You have 30 minutes left before the deadline."}
        """.trimIndent()
        val parsedBad = AiCoreTaskEnhancer.parseWorkloadInsightJson(badJson, listOf(item), fallback, now)
        assertEquals(fallback, parsedBad)
        assertFalse(parsedBad.usedAiCore)

        val goodJson = """
            {"recommendedId":"dc1","headline":"Start DataCamp","rationale":"Tackle a quick session while the deadline is still 4 days away."}
        """.trimIndent()
        val parsedGood = AiCoreTaskEnhancer.parseWorkloadInsightJson(goodJson, listOf(item), fallback, now)
        assertTrue(parsedGood.usedAiCore)
        assertEquals("Start DataCamp", parsedGood.headline)
    }

    @Test
    fun clampHighlightHorizontalPads_preventsOverlapBetweenAdjacentPillsAndPlainText() {
        // Two adjacent highlighted tokens separated by a 6px space
        val (firstLeft, firstRight) = clampHighlightHorizontalPads(
            rawLeft = 100f,
            rawRight = 180f,
            prevCharRight = 94f,
            prevIsHighlighted = false,
            nextCharLeft = 186f,
            nextIsHighlighted = true,
            desiredPadPx = 6f,
            minGapPx = 2f,
            minLeftEdgePx = 0f
        )
        val (secondLeft, secondRight) = clampHighlightHorizontalPads(
            rawLeft = 186f,
            rawRight = 250f,
            prevCharRight = 180f,
            prevIsHighlighted = true,
            nextCharLeft = null,
            nextIsHighlighted = false,
            desiredPadPx = 6f,
            minGapPx = 2f,
            minLeftEdgePx = 0f
        )
        assertTrue("first pill must stay clear of previous plain text", firstLeft >= 96f)
        assertTrue("adjacent pills must retain at least minGapPx", secondLeft - firstRight >= 2f - 1e-4f)
        assertEquals(256f, secondRight, 1e-4f)
    }

    @Test
    fun liveNotificationHelpers_padChronometerTitleAndFloorTruncateSeconds() {
        assertEquals("weeee\u00A0\u2002", WorkSessionNotificationHelper.formatChronometerTitle("weeee", true))
        assertEquals("weeee\u00A0\u2002", WorkSessionNotificationHelper.formatChronometerTitle("weeee   ", true))
        assertEquals("weeee", WorkSessionNotificationHelper.formatChronometerTitle("weeee", false))

        val now = 1_000_000L
        assertEquals(289L, WorkSessionNotificationHelper.displayedCountdownSeconds(now + 289_999L, now))
        assertEquals(0L, WorkSessionNotificationHelper.displayedCountdownSeconds(now - 5_000L, now))
        assertEquals(12L, WorkSessionNotificationHelper.displayedOvertimeSeconds(now - 12_900L, now))
    }

    @Test
    fun walletCardStyleIndex_cyclesAcrossFourStyles() {
        assertEquals(0, walletCardStyleIndex(0))
        assertEquals(1, walletCardStyleIndex(1))
        assertEquals(2, walletCardStyleIndex(2))
        assertEquals(3, walletCardStyleIndex(3))
        assertEquals(0, walletCardStyleIndex(4))
        assertEquals(1, walletCardStyleIndex(5))
        assertEquals(3, walletCardStyleIndex(-1))
    }

    @Test
    fun formatWalletExpiryTag_formatsDeadlineScheduleAndPomodoroFallback() {
        val noon = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 16, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val twoDaysAgo = noon - 2L * 86_400_000L
        val threeDaysLater = noon + 3L * 86_400_000L
        val fmt = SimpleDateFormat("MM/dd", Locale.US)

        val dueLater = WorkItem(id = "1", title = "A", deadlineMillis = threeDaysLater)
        assertEquals("DUE ${fmt.format(Date(threeDaysLater))}", formatWalletExpiryTag(dueLater, noon))

        val dueToday = WorkItem(id = "2", title = "B", deadlineMillis = noon + 3_600_000L)
        assertEquals("DUE TODAY", formatWalletExpiryTag(dueToday, noon))

        val lateDeadline = WorkItem(id = "3", title = "C", deadlineMillis = twoDaysAgo)
        assertEquals("LATE ${fmt.format(Date(twoDaysAgo))}", formatWalletExpiryTag(lateDeadline, noon))

        val scheduledToday = WorkItem(id = "4", title = "D", scheduledStartMillis = noon + 1_800_000L)
        assertEquals("TODAY", formatWalletExpiryTag(scheduledToday, noon))

        val scheduledLater = WorkItem(id = "5", title = "E", scheduledStartMillis = threeDaysLater)
        assertEquals(fmt.format(Date(threeDaysLater)), formatWalletExpiryTag(scheduledLater, noon))

        val unscheduled = WorkItem(id = "6", title = "F", pomodoroWorkPeriods = 3L, pomodoroWorkMinutes = 20L)
        assertEquals("3×20M", formatWalletExpiryTag(unscheduled, noon))
    }
}
