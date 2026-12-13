package com.gauthierhien.babylog

import com.gauthierhien.babylog.logic.Category
import com.gauthierhien.babylog.logic.Format
import com.gauthierhien.babylog.logic.Stats
import com.gauthierhien.babylog.logic.Timeline
import com.gauthierhien.babylog.model.Details
import com.gauthierhien.babylog.model.Event
import com.gauthierhien.babylog.model.EventType
import com.gauthierhien.babylog.model.Settings
import com.gauthierhien.babylog.model.TemperatureUnit
import com.gauthierhien.babylog.model.VolumeUnit
import java.time.Duration
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 14 days written by hand, Oct 19 to Nov 1 2026 in Paris, across the end of summer time
 * (night of Oct 24 to 25 is one hour longer). Every full day: wake-up 7:00, naps 9:30-10:30 and
 * 13:30-15:00, 4 bottles of 150 ml, 6 diapers (3 wet, 2 dirty, 1 mixed), bedtime 19:30 and a
 * night waking 1:00-1:20. Nov 1 is "today", seen at noon, with only the morning logged.
 */
class StatsTest {
    private fun ev(type: EventType, start: String, end: String? = null, details: Details = Details.EMPTY): Event =
        Event.create(type, at(start), details).copy(end = end?.let { Event.stamp(at(it)) })

    private val events: List<Event> = buildList {
        var d = LocalDate.of(2026, 10, 19)
        val last = LocalDate.of(2026, 10, 31)
        while (!d.isAfter(last)) {
            val next = d.plusDays(1)
            add(ev(EventType.WAKE, "${d}T07:00"))
            add(ev(EventType.NAP, "${d}T09:30", "${d}T10:30"))
            add(ev(EventType.NAP, "${d}T13:30", "${d}T15:00"))
            listOf("08:00", "11:30", "15:30", "18:30").forEach { add(ev(EventType.BOTTLE, "${d}T$it", details = Details(ml = 150))) }
            listOf("wet", "wet", "wet", "dirty", "dirty", "mixed").forEachIndexed { i, c ->
                add(ev(EventType.DIAPER, "${d}T%02d:15".format(8 + 2 * i), details = Details(content = c)))
            }
            add(ev(EventType.BEDTIME, "${d}T19:30"))
            add(ev(EventType.NIGHT_WAKING, "${next}T01:00", "${next}T01:20"))
            d = next
        }
        add(ev(EventType.WAKE, "2026-11-01T07:00"))
        add(ev(EventType.NAP, "2026-11-01T09:30", "2026-11-01T10:30"))
        add(ev(EventType.DIAPER, "2026-11-01T08:15", details = Details(content = "wet")))
        add(ev(EventType.TEMPERATURE, "2026-10-28T18:00", details = Details(celsius = 38.4)))
        add(ev(EventType.TEMPERATURE, "2026-10-29T08:00", details = Details(celsius = 37.6)))
        add(ev(EventType.MEDICATION, "2026-10-28T18:05", details = Details(name = "Paracetamol", dose = "2.5 ml")))
    }.sortedBy { it.startTime.toInstant() }

    private val now = at("2026-11-01T12:00")
    private val settings = Settings()

    private fun figures(category: Category, days: Int, s: Settings = settings) =
        Stats.page(category, events, s, days, PARIS, now).figures.associate { it.label to it.value }

    @Test
    fun `a night is bedtime to wake-up minus wakings, at its real length across a clock change`() {
        val days = Stats.days(events, now.toLocalDate(), Stats.LONG, PARIS, now.toInstant()).associateBy { it.date }
        assertEquals(Duration.ofMinutes(11 * 60 + 10), days.getValue(LocalDate.of(2026, 10, 23)).night)
        assertEquals(Duration.ofMinutes(12 * 60 + 10), days.getValue(LocalDate.of(2026, 10, 24)).night)
        // Rule 7: naps of the day plus the night that begins that evening.
        assertEquals(Duration.ofMinutes(13 * 60 + 40), days.getValue(LocalDate.of(2026, 10, 23)).totalSleep)
        assertFalse(days.getValue(LocalDate.of(2026, 10, 10)).logged)
    }

    @Test
    fun `week of sleep leaves today out of the averages but keeps its bar`() {
        val page = Stats.page(Category.SLEEP, events, settings, Stats.SHORT, PARIS, now)
        assertEquals(6, page.countedDays)
        assertEquals(7, page.chart!!.bars.size)
        assertTrue(page.chart!!.bars.last().isToday)
        assertEquals(1.0, page.chart!!.bars.last().total)
        val f = page.figures.associate { it.label to it.value }
        assertEquals("13h40", f["Total sleep / day"])
        assertEquals("11h10", f["Night"])
        assertEquals("2", f["Naps / day"])
        assertEquals("1h15", f["Nap length"])
        assertEquals("5h40", f["Longest stretch"])
        assertEquals("19:30", f["Bedtime"])
        assertEquals("7:00", f["Wake-up"])
    }

    @Test
    fun `days without entries are left out of a 30 day average`() {
        val page = Stats.page(Category.SLEEP, events, settings, Stats.LONG, PARIS, now)
        assertEquals(13, page.countedDays)
        val f = page.figures.associate { it.label to it.value }
        // 12 days of 13h40 and the long night of 14h40: 10720 min / 13.
        assertEquals("13h45", f["Total sleep / day"])
        // After the wakings on the night summer time ends: 1:20 to 7:00 lasts 6h40.
        assertEquals("6h40", f["Longest stretch"])
    }

    @Test
    fun `feeding and diapers per day, in the chosen unit`() {
        val feeding = figures(Category.FEEDING, Stats.SHORT)
        assertEquals("4", feeding["Bottles / day"])
        assertEquals("600 ml", feeding["Bottle milk / day"])
        assertNull(feeding["Breastfeeds / day"])
        assertEquals("20.3 oz", figures(Category.FEEDING, Stats.SHORT, settings.copy(volume = VolumeUnit.OZ.key))["Bottle milk / day"])

        val diapers = figures(Category.DIAPERS, Stats.SHORT)
        assertEquals("6", diapers["Diapers / day"])
        assertEquals("3", diapers["Wet"])
        assertEquals("2", diapers["Dirty"])
        assertEquals("1", diapers["Mixed"])
    }

    @Test
    fun `health lists temperatures and medications, newest first`() {
        val page = Stats.page(Category.HEALTH, events, settings.copy(temperature = TemperatureUnit.FAHRENHEIT.key), Stats.SHORT, PARIS, now)
        assertNull(page.chart)
        assertEquals(listOf("Temperature", "Medication", "Temperature"), page.health.map { it.label })
        assertEquals("Paracetamol · 2.5 ml", page.health[1].detail)
        assertEquals("101.1 °F", page.figures.first { it.label == "Highest temperature" }.value)
    }

    @Test
    fun `not enough data on a first day`() {
        val first = events.filter { it.startIn(PARIS).toLocalDate() == now.toLocalDate() }
        assertFalse(Stats.page(Category.SLEEP, first, settings, Stats.SHORT, PARIS, now).enoughData)
    }

    @Test
    fun `bedtimes around midnight average to midnight`() {
        val a = Stats.minuteOfDay(at("2026-10-20T23:30").toInstant(), PARIS, eveningFirst = true)
        val b = Stats.minuteOfDay(at("2026-10-21T00:30").toInstant(), PARIS, eveningFirst = true)
        assertEquals("0:00", Stats.clock((a + b) / 2.0))
    }

    @Test
    fun `longest stretch of a night stops at each waking`() {
        val night = Timeline.sleeps(events, now.toInstant()).first { it.isNight }
        assertEquals(Duration.ofMinutes(5 * 60 + 40), Stats.longestStretch(night, events, now.toInstant()))
    }

    @Test
    fun `age from the birth date`() {
        val today = LocalDate.of(2026, 12, 12)
        assertEquals("3 weeks 2 days", Format.age(LocalDate.of(2026, 11, 19), today))
        assertEquals("2 months 10 days", Format.age(LocalDate.of(2026, 10, 2), today))
        assertEquals("14 months", Format.age(LocalDate.of(2025, 10, 12), today))
        assertEquals("2 years 1 month", Format.age(LocalDate.of(2024, 11, 12), today))
        assertNull(Format.age(LocalDate.of(2026, 12, 13), today))
    }
}
