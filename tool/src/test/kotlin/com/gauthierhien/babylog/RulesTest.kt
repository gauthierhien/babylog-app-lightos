package com.gauthierhien.babylog

import com.gauthierhien.babylog.model.Event
import com.gauthierhien.babylog.model.Details
import com.gauthierhien.babylog.logic.Actions
import com.gauthierhien.babylog.logic.Draft
import com.gauthierhien.babylog.logic.Fields
import com.gauthierhien.babylog.logic.Format
import com.gauthierhien.babylog.logic.Status
import com.gauthierhien.babylog.logic.Timeline
import com.gauthierhien.babylog.logic.TimelineItem
import com.gauthierhien.babylog.model.EventType
import com.gauthierhien.babylog.store.EventRepository
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class RulesTest {
    private val repo = EventRepository(MemoryIo()) { PARIS }
    private val actions = Actions(repo)

    @Test
    fun `a new weigh-in starts from the latest weight`() {
        assertNull(actions.log(EventType.WEIGHT, at("2026-12-01T09:00")).details.grams)
        repo.upsert(Event.create(EventType.WEIGHT, at("2026-12-06T09:00"), Details(grams = 5220)))
        assertEquals(5220, actions.log(EventType.WEIGHT, at("2026-12-13T09:00")).details.grams)
    }

    @Test
    fun `start and stop a nap`() {
        val nap = actions.log(EventType.NAP, at("2026-12-12T10:30"))
        assertTrue(nap.isOngoing)
        assertEquals(Status.Asleep(at("2026-12-12T10:30").toInstant(), nap = true), Timeline.status(repo.events.value, at("2026-12-12T10:55").toInstant()))

        val stopped = actions.stop(nap, at("2026-12-12T10:55"))
        assertEquals(Duration.ofMinutes(25), stopped.duration(stopped.endTime!!))
        assertEquals(Status.Awake(at("2026-12-12T10:55").toInstant()), Timeline.status(repo.events.value, at("2026-12-12T10:55").toInstant()))
    }

    @Test
    fun `one running entry per type, and a nap ends a night waking`() {
        val waking = actions.log(EventType.NIGHT_WAKING, at("2026-12-12T03:00"))
        assertSame(waking, actions.log(EventType.NIGHT_WAKING, at("2026-12-12T03:05")))
        actions.log(EventType.NAP, at("2026-12-12T03:20"))
        assertEquals(listOf(EventType.NAP), actions.ongoing().map { it.kind })
        assertEquals(Event_end("2026-12-12T03:20"), repo.find(waking.id)!!.end)
    }

    @Test
    fun `breastfeeding switches sides and starts next time on the other one`() {
        val feed = actions.log(EventType.BREASTFEEDING, at("2026-12-12T09:00"))
        val switched = actions.switchSide(feed, at("2026-12-12T09:06"))
        val done = actions.stop(switched, at("2026-12-12T09:10"))
        assertEquals("L 6 min · R 4 min", Fields.sides(done, done.endTime!!))

        // Ended on the right: the next one starts on the left (spec 3.5).
        val next = actions.log(EventType.BREASTFEEDING, at("2026-12-12T12:00"))
        assertEquals("left", next.details.segments!!.single().side)
        actions.stop(next, at("2026-12-12T12:10"))
        assertEquals("right", actions.log(EventType.BREASTFEEDING, at("2026-12-12T15:00")).details.segments!!.single().side)
    }

    @Test
    fun `ago counts from the end of a duration entry and stops after 7 days`() {
        val nap = actions.log(EventType.NAP, at("2026-12-12T10:00"))
        actions.stop(nap, at("2026-12-12T11:00"))
        assertEquals("2h42 ago", Format.ago(actions.since(EventType.NAP, at("2026-12-12T13:42"))!!))
        assertNull(Format.ago(Duration.ofDays(8)))
    }

    @Test
    fun `timeline shows awake and night separators and ranges from yesterday`() {
        actions.log(EventType.BEDTIME, at("2026-12-11T20:00"))
        val w = actions.log(EventType.NIGHT_WAKING, at("2026-12-12T02:00"))
        actions.stop(w, at("2026-12-12T02:30"))
        actions.log(EventType.WAKE, at("2026-12-12T07:00"))
        val nap = actions.log(EventType.NAP, at("2026-12-12T09:15"))
        actions.stop(nap, at("2026-12-12T10:30"))

        val items = Timeline.day(repo.events.value, LocalDate.of(2026, 12, 12), PARIS, at("2026-12-12T12:00"))
        val text = items.map {
            when (it) {
                is TimelineItem.Row -> it.event.type
                is TimelineItem.Separator -> it.text
            }
        }
        // Night 20:00 to 7:00 is 11 h, minus the 30 min waking.
        assertEquals(listOf("nap", "Awake 2h15", "wake", "Slept 10h30", "night_waking"), text)
    }

    @Test
    fun `a nap across midnight shows on both days`() {
        val nap = actions.log(EventType.NAP, at("2026-12-11T23:30"))
        actions.stop(nap, at("2026-12-12T00:40"))
        val today = Timeline.day(repo.events.value, LocalDate.of(2026, 12, 12), PARIS, at("2026-12-12T08:00"))
        val row = today.single() as TimelineItem.Row
        assertTrue(row.fromYesterday)
        val yesterday = Timeline.day(repo.events.value, LocalDate.of(2026, 12, 11), PARIS, at("2026-12-12T08:00"))
        assertTrue((yesterday.single() as TimelineItem.Row).untilTomorrow)
    }

    @Test
    fun `correcting a start, refusing end before start and the future`() {
        val nap = actions.log(EventType.NAP, at("2026-12-12T10:30"))
        val now = at("2026-12-12T10:50")
        var d = Draft.of(nap, PARIS).withStartTime(LocalTime.of(10, 15), now)
        assertEquals(at("2026-12-12T10:15"), d.start)
        assertNull(d.problem(now))

        d = d.withEndTime(LocalTime.of(10, 40))
        assertEquals(Duration.ofMinutes(25), Duration.between(d.start, d.end))

        // An end earlier than the start means the next day, which is in the future here.
        assertEquals("Can't be in the future", d.withEndTime(LocalTime.of(10, 0)).problem(now))
        // Rule 4, when the end is pinned on the same day.
        assertEquals("End before start", d.copy(end = at("2026-12-12T10:00")).problem(now))
        // Just after midnight, 23:45 means last night.
        val late = Draft.of(nap, PARIS).withStartTime(LocalTime.of(23, 45), at("2026-12-12T00:10"))
        assertEquals(at("2026-12-11T23:45"), late.start)
    }

    @Test
    fun `deleting removes the entry`() {
        val bottle = actions.log(EventType.BOTTLE, at("2026-12-12T08:00"))
        actions.delete(bottle)
        assertTrue(repo.events.value.isEmpty())
    }

    @Test
    fun `durations read like the spec`() {
        assertEquals("25 min", Format.duration(Duration.ofMinutes(25)))
        assertEquals("1h10", Format.duration(Duration.ofMinutes(70)))
        assertEquals("Today", Format.day(LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 12)))
        assertEquals("Fri Dec 11", Format.day(LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 14)))
    }

    private fun Event_end(local: String) = com.gauthierhien.babylog.model.Event.stamp(at(local))
}
