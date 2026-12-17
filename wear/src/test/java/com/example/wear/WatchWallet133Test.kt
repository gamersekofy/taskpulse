package com.example.wear

import com.example.shared.SharedWorkItem
import com.example.wear.ui.components.WatchWalletCardStyles
import com.example.wear.ui.components.formatWatchWalletExpiryTag
import com.example.wear.ui.components.watchWalletCardStyleIndex
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class WatchWallet133Test {

    @Test
    fun watchWalletCardStyleIndex_cyclesAcrossFourStylesIncludingNegatives() {
        assertEquals(4, WatchWalletCardStyles.size)
        assertEquals(3, watchWalletCardStyleIndex(-1))
        assertEquals(0, watchWalletCardStyleIndex(0))
        assertEquals(1, watchWalletCardStyleIndex(1))
        assertEquals(2, watchWalletCardStyleIndex(2))
        assertEquals(3, watchWalletCardStyleIndex(3))
        assertEquals(0, watchWalletCardStyleIndex(4))
        assertEquals(1, watchWalletCardStyleIndex(5))
    }

    @Test
    fun formatWatchWalletExpiryTag_formatsDeadlineScheduleAndUnscheduledStates() {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.of(2026, 12, 16)
        val nowMillis = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val endOfTodayMillis = today.atTime(23, 59, 59).atZone(zone).toInstant().toEpochMilli()
        val yesterdayMillis = today.minusDays(1).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val inThreeDaysMillis = today.plusDays(3).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val inTwoDaysMillis = today.plusDays(2).atTime(15, 0).atZone(zone).toInstant().toEpochMilli()

        val unscheduled = SharedWorkItem(
            id = "u1",
            title = "Unscheduled",
            pomodoroWorkPeriods = 2L,
            pomodoroWorkMinutes = 25L
        )
        assertEquals("2×25M", formatWatchWalletExpiryTag(unscheduled, nowMillis))

        val dueToday = unscheduled.copy(id = "d1", deadlineMillis = endOfTodayMillis)
        assertEquals("DUE TODAY", formatWatchWalletExpiryTag(dueToday, nowMillis))

        val overdue = unscheduled.copy(id = "d2", deadlineMillis = yesterdayMillis)
        assertEquals("LATE 12/15", formatWatchWalletExpiryTag(overdue, nowMillis))

        val futureDeadline = unscheduled.copy(id = "d3", deadlineMillis = inThreeDaysMillis)
        assertEquals("DUE 12/19", formatWatchWalletExpiryTag(futureDeadline, nowMillis))

        val scheduledToday = unscheduled.copy(id = "s1", scheduledStartMillis = nowMillis)
        assertEquals("TODAY", formatWatchWalletExpiryTag(scheduledToday, nowMillis))

        val scheduledFuture = unscheduled.copy(id = "s2", scheduledStartMillis = inTwoDaysMillis)
        assertEquals("12/18", formatWatchWalletExpiryTag(scheduledFuture, nowMillis))
    }
}
