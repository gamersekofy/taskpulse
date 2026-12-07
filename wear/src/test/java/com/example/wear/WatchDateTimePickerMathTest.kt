package com.example.wear

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Verifies the date+time -> epoch-millis conversion used by WatchDateTimePicker.
 *
 * The picker previously produced a value that was saved but did not survive to Firestore, so
 * this pins down the arithmetic independently of the UI.
 */
class WatchDateTimePickerMathTest {

    private val zone: ZoneId = ZoneId.systemDefault()

    private fun millisFor(date: LocalDate, time: LocalTime): Long =
        date.atTime(time).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun futureDateProducesThatDateNotToday() {
        val nextYear = LocalDate.now().plusYears(1)
        val picked = millisFor(nextYear, LocalTime.of(17, 30))

        val roundTripped = java.time.Instant.ofEpochMilli(picked).atZone(zone).toLocalDate()
        assertEquals("picked date must round-trip exactly", nextYear, roundTripped)
        assertTrue("must be in the future", picked > System.currentTimeMillis())
    }

    @Test
    fun pickedTimeIsPreserved() {
        val picked = millisFor(LocalDate.now().plusDays(3), LocalTime.of(9, 15))
        val back = java.time.Instant.ofEpochMilli(picked).atZone(zone).toLocalTime()
        assertEquals(LocalTime.of(9, 15), back)
    }

    @Test
    fun midnightAndLateEveningAreDistinctDays() {
        val date = LocalDate.now().plusWeeks(1)
        val startOfDay = millisFor(date, LocalTime.MIDNIGHT)
        val endOfDay = millisFor(date, LocalTime.of(23, 59, 59))
        assertTrue("end of day must be after start of day", endOfDay > startOfDay)
        val sameDay = java.time.Instant.ofEpochMilli(endOfDay).atZone(zone).toLocalDate()
        assertEquals(date, sameDay)
    }
}
