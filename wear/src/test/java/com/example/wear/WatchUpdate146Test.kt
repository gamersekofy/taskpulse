package com.example.wear

import com.example.shared.SharedTimeFormatting
import com.example.wear.data.WatchDashboardData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchUpdate146Test {

    @Test
    fun watchDashboardData_revisionDistinguishesFreshEmissions() {
        val first = WatchDashboardData(revision = 1L)
        val second = WatchDashboardData(revision = 2L)
        assertNotEquals(first, second)
    }

    @Test
    fun resolveWatchEditorInitialSchedule_prefillsTodayAnytimeOnlyForNewTodayItem() {
        val fixedNow = 1_766_390_400_000L
        val expectedToday = SharedTimeFormatting.startOfDayOffsetMillis(0, fixedNow)

        val todayNew = resolveWatchEditorInitialSchedule(
            defaultToday = true,
            hasExistingItem = false,
            hasDraft = false,
            nowMillis = fixedNow
        )
        assertEquals(expectedToday, todayNew.first)
        assertFalse(todayNew.second)

        val editingExisting = resolveWatchEditorInitialSchedule(
            defaultToday = true,
            hasExistingItem = true,
            hasDraft = false,
            nowMillis = fixedNow
        )
        assertEquals(0L, editingExisting.first)
        assertTrue(editingExisting.second)

        val fromQuickAddDraft = resolveWatchEditorInitialSchedule(
            defaultToday = true,
            hasExistingItem = false,
            hasDraft = true,
            nowMillis = fixedNow
        )
        assertEquals(0L, fromQuickAddDraft.first)
        assertTrue(fromQuickAddDraft.second)

        val globalNew = resolveWatchEditorInitialSchedule(
            defaultToday = false,
            hasExistingItem = false,
            hasDraft = false,
            nowMillis = fixedNow
        )
        assertEquals(0L, globalNew.first)
        assertTrue(globalNew.second)
    }
}
