package com.example.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Locks the dashboard rollup that was previously duplicated between `:app`'s
 * `TaskPulseViewModel` and `:wear`'s `WatchSyncCoordinator`.
 */
class ProjectStatsCalculatorTest {

    private fun project(id: String, name: String = "P $id") = SharedProject(id = id, name = name)

    private fun item(
        id: String,
        projectId: String,
        status: String = "TODO",
        progressPercent: Long = 0L,
        workMinutes: Long = 25L,
        workPeriods: Long = 1L
    ) = SharedWorkItem(
        id = id,
        projectId = projectId,
        status = status,
        progressPercent = progressPercent,
        pomodoroWorkMinutes = workMinutes,
        pomodoroWorkPeriods = workPeriods,
        pomodoroBreakCount = 0L
    )

    // ---- compute -------------------------------------------------------------

    @Test
    fun emptyProjectYieldsZeroedStats() {
        val stats = ProjectStatsCalculator.compute(listOf(project("p1")), emptyList()).single()
        assertEquals(0, stats.totalCount)
        assertEquals(0, stats.doneCount)
        assertEquals(0L, stats.totalProjectedMinutes)
        assertEquals(0f, stats.completionFraction, 0f)
    }

    @Test
    fun onlyCountsItemsBelongingToEachProject() {
        val projects = listOf(project("p1"), project("p2"))
        val items = listOf(
            item("a", "p1"),
            item("b", "p1"),
            item("c", "p2")
        )
        val stats = ProjectStatsCalculator.compute(projects, items)
        assertEquals(2, stats[0].totalCount)
        assertEquals(1, stats[1].totalCount)
    }

    @Test
    fun completionFractionTreatsDoneAsOneHundredPercent() {
        val items = listOf(
            item("a", "p1", status = "DONE", progressPercent = 100L),
            item("b", "p1", status = "TODO", progressPercent = 50L)
        )
        val stats = ProjectStatsCalculator.compute(listOf(project("p1")), items).single()
        // (100 + 50) / (2 * 100) = 0.75
        assertEquals(0.75f, stats.completionFraction, 1e-6f)
        assertEquals(1, stats.doneCount)
        assertEquals(2, stats.totalCount)
    }

    @Test
    fun completionFractionIgnoresStaleProgressOnDoneItems() {
        // A DONE item with progressPercent 0 must still count as fully complete.
        val items = listOf(
            item("a", "p1", status = "DONE", progressPercent = 0L),
            item("b", "p1", status = "TODO", progressPercent = 0L)
        )
        val stats = ProjectStatsCalculator.compute(listOf(project("p1")), items).single()
        assertEquals(0.5f, stats.completionFraction, 1e-6f)
    }

    @Test
    fun progressPercentIsClampedIntoRange() {
        val items = listOf(
            item("a", "p1", progressPercent = 500L), // over 100
            item("b", "p1", status = "DONE", progressPercent = -50L) // under 0, but DONE
        )
        val stats = ProjectStatsCalculator.compute(listOf(project("p1")), items).single()
        // done -> 100, over-range clamps to 100 => 200/200 = 1.0
        assertEquals(1f, stats.completionFraction, 1e-6f)
    }

    @Test
    fun completionFractionStaysWithinZeroToOne() {
        val items = (1..5).map { item("i$it", "p1", status = "DONE", progressPercent = 100L) }
        val stats = ProjectStatsCalculator.compute(listOf(project("p1")), items).single()
        assertTrue(stats.completionFraction <= 1f)
        assertTrue(stats.completionFraction >= 0f)
    }

    @Test
    fun totalProjectedMinutesSumsWorkMinutesNotBreaks() {
        // 2 periods x 25m = 50m of work; break time is excluded from the projection.
        val items = listOf(item("a", "p1", workMinutes = 25L, workPeriods = 2L))
        val stats = ProjectStatsCalculator.compute(listOf(project("p1")), items).single()
        assertEquals(50L, stats.totalProjectedMinutes)
    }

    @Test
    fun projectsAreReturnedInInputOrder() {
        val projects = listOf(project("p1"), project("p2"), project("p3"))
        val stats = ProjectStatsCalculator.compute(projects, emptyList())
        assertEquals(listOf("p1", "p2", "p3"), stats.map { it.project.id })
    }

    // ---- selectFocus ---------------------------------------------------------

    @Test
    fun selectFocusPrefersRunningOverPaused() {
        val items = listOf(
            item("paused", "p1", status = "PAUSED"),
            item("running", "p1", status = "IN_PROGRESS")
        )
        val focus = ProjectStatsCalculator.selectFocus(items)
        assertEquals("running", focus.activeRunningItem?.id)
        assertNull("paused must not surface while something runs", focus.pausedItem)
    }

    @Test
    fun selectFocusSurfacesPausedOnlyWhenNothingRuns() {
        val items = listOf(item("paused", "p1", status = "PAUSED"), item("todo", "p1"))
        val focus = ProjectStatsCalculator.selectFocus(items)
        assertNull(focus.activeRunningItem)
        assertEquals("paused", focus.pausedItem?.id)
    }

    @Test
    fun selectFocusReturnsNothingWhenAllIdle() {
        val items = listOf(item("a", "p1"), item("b", "p1", status = "DONE"))
        val focus = ProjectStatsCalculator.selectFocus(items)
        assertNull(focus.activeRunningItem)
        assertNull(focus.pausedItem)
    }

    @Test
    fun selectFocusHandlesEmptyInput() {
        val focus = ProjectStatsCalculator.selectFocus(emptyList())
        assertNull(focus.activeRunningItem)
        assertNull(focus.pausedItem)
    }

    @Test
    fun selectFocusIsDeterministicWithMultipleRunningItems() {
        // Defensive: a cross-device race could leave two IN_PROGRESS docs.
        val items = listOf(
            item("first", "p1", status = "IN_PROGRESS"),
            item("second", "p1", status = "IN_PROGRESS")
        )
        val focus = ProjectStatsCalculator.selectFocus(items)
        assertEquals("first", focus.activeRunningItem?.id)
    }

    @Test
    fun selectFocusPicksMostRecentlyUpdatedPausedItem() {
        val olderOverduePaused = item("aoc2", "p1", status = "PAUSED").copy(updatedAtMillis = 1_000L)
        val newlyPausedToday = item("finals", "p1", status = "PAUSED").copy(updatedAtMillis = 9_000L)
        val focus = ProjectStatsCalculator.selectFocus(listOf(olderOverduePaused, newlyPausedToday))
        assertNull(focus.activeRunningItem)
        assertEquals("finals", focus.pausedItem?.id)
    }

    @Test
    fun selectFocusCandidatesOrdersTodayFirstUpcomingMiddleOverdueLastAndCapsAtSix() {
        val dayMs = 86_400_000L
        val now = 1_796_000_000_000L
        val items = listOf(
            item("done_today", "p1", status = "DONE").copy(deadlineMillis = now + 3_600_000L),
            item("overdue_high", "p1", status = "TODO").copy(priority = "HIGH", deadlineMillis = now - dayMs),
            item("overdue_paused", "p1", status = "PAUSED").copy(priority = "HIGH", deadlineMillis = now - 2 * dayMs),
            item("upcoming_low", "p1", status = "TODO").copy(priority = "LOW", scheduledStartMillis = now + 3 * dayMs),
            item("today_low", "p1", status = "TODO").copy(priority = "LOW", scheduledStartMillis = now + 1_800_000L),
            item("today_high", "p1", status = "TODO").copy(priority = "HIGH", deadlineMillis = now + 3_600_000L),
            item("today_med", "p1", status = "TODO").copy(priority = "MEDIUM", scheduledStartMillis = now + 2_400_000L),
            item("upcoming_med", "p1", status = "TODO").copy(priority = "MEDIUM", deadlineMillis = now + 4 * dayMs)
        )

        val candidates = ProjectStatsCalculator.selectFocusCandidates(
            workItems = items,
            nowMillis = now,
            maxCount = 6
        )

        assertEquals(6, candidates.size)
        assertTrue(candidates.none { it.id == "done_today" })
        // First 3 must be the Due/Scheduled Today items (HIGH -> MEDIUM -> LOW)
        assertEquals(listOf("today_high", "today_med", "today_low"), candidates.take(3).map { it.id })
        // Next must be non-overdue upcoming items, and overdue paused/open item sits last
        assertTrue(candidates[3].id in setOf("upcoming_med", "upcoming_low"))
        assertTrue(candidates.last().id.startsWith("overdue_"))
    }
}
