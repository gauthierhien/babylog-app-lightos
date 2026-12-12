package com.gauthierhien.babylog.ui

import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PickersTest {
    @Test
    fun `December 2026 starts on Tuesday like Calendar`() {
        val weeks = MonthGrid.weeks(YearMonth.of(2026, 12))
        assertEquals(5, weeks.size)
        assertEquals(listOf(null, null), weeks[0].take(2))
        assertEquals(LocalDate.of(2026, 12, 1), weeks[0][2])
        assertEquals(LocalDate.of(2026, 12, 31), weeks[4][4])
        assertEquals(listOf(null, null), weeks[4].takeLast(2))
    }

    @Test
    fun `month starting on Sunday has no leading blank`() {
        assertEquals(LocalDate.of(2026, 11, 1), MonthGrid.weeks(YearMonth.of(2026, 11))[0][0])
    }

    @Test
    fun `keypad fills from the right like Calendar`() {
        var e = TimeEntry()
        assertEquals(":", e.display())
        e = e.type(1); assertEquals(":1", e.display()); assertNull(e.time)
        e = e.type(2); assertEquals(":12", e.display()); assertNull(e.time)
        e = e.type(5); assertEquals("1:25", e.display()); assertEquals(LocalTime.of(1, 25), e.time)
        e = e.type(6); assertEquals("12:56", e.display()); assertEquals(LocalTime.of(12, 56), e.time)
        assertEquals("1256", e.type(7).digits)
        assertEquals("1:25", e.erase().display())
    }

    @Test
    fun `invalid times cannot be saved`() {
        assertNull(TimeEntry("2500").time)
        assertNull(TimeEntry("975").time)
    }

    @Test
    fun `entry can start with a zero`() {
        val e = TimeEntry().type(0).type(9).type(3).type(0)
        assertEquals("09:30", e.display())
        assertEquals(java.time.LocalTime.of(9, 30), e.time)
    }
}

class TwoUnitsTest {
    private val now = java.time.LocalDateTime.of(2026, 12, 8, 10, 0)

}
