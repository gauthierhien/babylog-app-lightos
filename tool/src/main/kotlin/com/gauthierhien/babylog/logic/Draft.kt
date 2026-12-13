package com.gauthierhien.babylog.logic

import com.gauthierhien.babylog.model.Details
import com.gauthierhien.babylog.model.Event
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * An entry being edited in the sheet (spec 3.3). Nothing is saved until DONE; [problem] says
 * why DONE is refused (rules 3 and 4).
 */
data class Draft(
    val original: Event,
    val start: ZonedDateTime,
    val end: ZonedDateTime?,
    val details: Details,
    val note: String,
) {
    val type get() = original.kind
    val isOngoing get() = type?.hasDuration == true && end == null

    fun problem(now: ZonedDateTime): String? {
        val limit = now.plusMinutes(1)
        return when {
            start.isAfter(limit) || (end?.isAfter(limit) == true) -> "Can't be in the future"
            end != null && !end.isAfter(start) -> "End before start"
            type == com.gauthierhien.babylog.model.EventType.NOTE && note.isBlank() -> "Note is empty"
            else -> null
        }
    }

    /**
     * New start time, same day. A time later than now means the day before, so setting 23:45
     * just after midnight lands on last night.
     */
    fun withStartTime(time: LocalTime, now: ZonedDateTime): Draft {
        var s = start.with(time).withSecond(0).withNano(0)
        if (s.isAfter(now.plusMinutes(1))) s = s.minusDays(1)
        return copy(start = s)
    }

    /** Moves the entry to another day, keeping its times and length. */
    fun withStartDate(date: LocalDate): Draft {
        val shift = java.time.Duration.between(start, start.with(date))
        return copy(start = start.plus(shift), end = end?.plus(shift))
    }

    /** New end time: on the start's day, or the next one when earlier than the start (a nap across midnight). */
    fun withEndTime(time: LocalTime): Draft {
        var e = start.with(time).withSecond(0).withNano(0)
        if (!e.isAfter(start)) e = e.plusDays(1)
        return copy(end = e)
    }

    fun ended(at: ZonedDateTime): Draft = copy(end = at.withSecond(0).withNano(0))

    /** The entry to save. Breastfeeding sides follow the new start and end. */
    fun toEvent(): Event {
        val segments = details.segments?.takeIf { it.isNotEmpty() }?.let { list ->
            val first = list.first().copy(start = Event.stamp(start))
            val fixed = listOf(first) + list.drop(1)
            if (end == null) fixed
            else fixed.mapIndexed { i, s -> if (i == fixed.lastIndex) s.copy(end = Event.stamp(end)) else s }
                .filter { s -> s.endTime == null || !s.endTime!!.isBefore(s.startTime) }
        }
        return original.copy(
            start = Event.stamp(start),
            end = end?.let(Event::stamp),
            details = details.copy(segments = segments),
            note = note.trim(),
        )
    }

    companion object {
        fun of(event: Event, zone: ZoneId) = Draft(
            original = event,
            start = event.startIn(zone),
            end = event.endIn(zone),
            details = event.details,
            note = event.note,
        )
    }
}
