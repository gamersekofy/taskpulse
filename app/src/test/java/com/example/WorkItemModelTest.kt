package com.example

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Spa
import com.example.data.WorkItem
import com.example.data.WorkPriority
import com.example.data.toShared
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkItemModelTest {

    @Test
    fun toShared_preservesDeadlineHasTime() {
        val timedItem = WorkItem(
            id = "w1",
            title = "Timed Deadline",
            deadlineMillis = 1_796_050_000_000L,
            deadlineHasTime = true
        )
        assertTrue(timedItem.toShared().deadlineHasTime)

        val anytimeItem = WorkItem(
            id = "w2",
            title = "Anytime Deadline",
            deadlineMillis = 1_796_080_000_000L,
            deadlineHasTime = false
        )
        assertFalse(anytimeItem.toShared().deadlineHasTime)
    }

    @Test
    fun workPriority_mapsExpectedSemanticIcons() {
        assertEquals(Icons.Rounded.Spa, WorkPriority.LOW.icon)
        assertEquals(Icons.Rounded.Bolt, WorkPriority.MEDIUM.icon)
        assertEquals(Icons.Rounded.PriorityHigh, WorkPriority.HIGH.icon)
    }
}
