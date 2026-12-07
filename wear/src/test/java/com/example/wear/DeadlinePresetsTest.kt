package com.example.wear

import com.example.shared.SharedTimeFormatting
import com.example.wear.ui.DeadlinePresets
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The "Custom" chip previously hardcoded `selected = false`, so a custom deadline never
 * highlighted. These tests pin the corrected behaviour.
 */
class DeadlinePresetsTest {

    private val now = 1_752_000_000_000L // arbitrary fixed instant

    private fun presets(): List<Long> = listOf(
        0L,
        SharedTimeFormatting.endOfDayOffsetMillis(3, now),
        SharedTimeFormatting.endOfDayOffsetMillis(7, now),
        SharedTimeFormatting.endOfDayOffsetMillis(14, now),
        DeadlinePresets.CUSTOM
    )

    @Test
    fun noDeadlineSelectsNoneOnly() {
        val sel = DeadlinePresets.selection(presets(), deadlineMillis = 0L)
        assertEquals(listOf(true, false, false, false, false), sel)
    }

    @Test
    fun matchingPresetDaySelectsThatPreset() {
        val targets = presets()
        val sel = DeadlinePresets.selection(targets, deadlineMillis = targets[2])
        assertEquals(listOf(false, false, true, false, false), sel)
    }

    @Test
    fun customDateSelectsTheCustomChip() {
        val farFuture = SharedTimeFormatting.endOfDayOffsetMillis(200, now)
        val sel = DeadlinePresets.selection(presets(), deadlineMillis = farFuture)
        assertEquals(listOf(false, false, false, false, true), sel)
    }

    @Test
    fun customDateFarInTheFutureIsStillCustom() {
        // Regression guard for the reported bug: a project due next year showed "today".
        val nextYear = SharedTimeFormatting.endOfDayOffsetMillis(400, now)
        val sel = DeadlinePresets.selection(presets(), deadlineMillis = nextYear)
        assertEquals("Custom chip must be selected", true, sel.last())
        assertEquals("no preset may be selected", 1, sel.count { it })
    }

    @Test
    fun exactlyOneChipIsSelectedWhenDeadlineIsSet() {
        val targets = presets()
        listOf(
            targets[1],
            targets[2],
            targets[3],
            SharedTimeFormatting.endOfDayOffsetMillis(99, now)
        ).forEach { deadline ->
            val sel = DeadlinePresets.selection(targets, deadline)
            assertEquals(
                "exactly one chip selected for deadline=$deadline (got $sel)",
                1,
                sel.count { it }
            )
        }
    }

    @Test
    fun exactlyOneChipIsSelectedWhenNoDeadline() {
        val sel = DeadlinePresets.selection(presets(), 0L)
        assertEquals(1, sel.count { it })
    }

    @Test
    fun sameLengthAsTargets() {
        val targets = presets()
        assertEquals(targets.size, DeadlinePresets.selection(targets, 123L).size)
    }
}
