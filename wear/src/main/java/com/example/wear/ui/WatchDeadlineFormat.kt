package com.example.wear.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Deadline labels for the watch editors.
 *
 * [com.example.shared.SharedTimeFormatting.formatDateTime] intentionally omits the year, which
 * makes a deadline set for next year indistinguishable from one set this year. The editors need
 * the year so a custom pick is unambiguous.
 */
object WatchDeadlineFormat {

    /** e.g. `Sun, Dec 7, 2025`. */
    fun fullDate(millis: Long): String {
        if (millis <= 0L) return "Not set"
        return SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault()).format(Date(millis))
    }

    /** e.g. `Sun, Dec 7, 2025 • 5:30 PM`. */
    fun fullDateTime(millis: Long, is24Hour: Boolean = false): String {
        if (millis <= 0L) return "Not set"
        val timePattern = if (is24Hour) "HH:mm" else "h:mm a"
        val time = SimpleDateFormat(timePattern, Locale.getDefault()).format(Date(millis))
        return "${fullDate(millis)} • $time"
    }
}
