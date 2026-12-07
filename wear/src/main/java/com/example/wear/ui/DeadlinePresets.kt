package com.example.wear.ui

import com.example.shared.SharedTimeFormatting

/**
 * Resolves which deadline chip should appear selected.
 *
 * The "Custom" chip has no fixed target, so it must be selected whenever a deadline is set that
 * does *not* land on one of the preset days. Previously it was hardcoded to `false`, so it never
 * highlighted no matter what was picked, and a custom date that happened to fall on "+3d" would
 * highlight that preset instead of Custom.
 */
object DeadlinePresets {

    /** Sentinel meaning "a date chosen with the date+time picker". */
    const val CUSTOM = Long.MIN_VALUE

    /**
     * Selection flags for [targets] given the current [deadlineMillis].
     *
     * @param targets one entry per chip, in display order. Use [CUSTOM] for the Custom chip and
     *   `0L` for "None".
     * @return a list the same length as [targets] where `true` marks the selected chip.
     */
    fun selection(targets: List<Long>, deadlineMillis: Long): List<Boolean> {
        val presetMatch = targets.indexOfFirst { target ->
            target != CUSTOM && target != 0L && deadlineMillis > 0L &&
                SharedTimeFormatting.isSameDay(deadlineMillis, target)
        }
        val hasDeadline = deadlineMillis > 0L
        return targets.map { target ->
            when {
                target == CUSTOM -> hasDeadline && presetMatch < 0
                target == 0L -> !hasDeadline
                else -> presetMatch >= 0 && targets[presetMatch] == target
            }
        }
    }
}
