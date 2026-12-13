package com.gauthierhien.babylog.logic

import com.gauthierhien.babylog.model.Details
import com.gauthierhien.babylog.model.Event
import com.gauthierhien.babylog.model.EventType
import com.gauthierhien.babylog.model.Segment
import com.gauthierhien.babylog.model.Settings
import com.gauthierhien.babylog.model.Side
import com.gauthierhien.babylog.store.EventRepository
import java.time.Duration
import java.time.YearMonth
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * The logging rules of spec section 6, on top of the repository. Every time given is the
 * phone's "now" or a time the user picked; callers pass it in so tests can fix the clock.
 */
class Actions(private val repo: EventRepository) {

    fun ongoing(): List<Event> = repo.events.value.filter { it.isOngoing }.sortedByDescending { it.startTime }

    fun ongoing(type: EventType): Event? = ongoing().firstOrNull { it.kind == type }

    /** Last entry of [type] at or before [now], among the months loaded. */
    fun last(type: EventType, now: ZonedDateTime): Event? =
        repo.events.value.lastOrNull { it.kind == type && !it.startTime.isAfter(now.toOffsetDateTime()) }

    /** Time since the last occurrence (rule 10): since its start, or its end for a duration entry. */
    fun since(type: EventType, now: ZonedDateTime): Duration? {
        val e = last(type, now) ?: return null
        if (e.isOngoing) return null
        return Duration.between(e.endTime ?: e.startTime, now.toOffsetDateTime())
    }

    /**
     * Logs [type] at [at] (spec 3.1). A duration entry starts and stays open; if one of that type
     * is already running it is returned unchanged (rule 1). Notes are not created here: they need
     * their text first.
     */
    fun log(type: EventType, at: ZonedDateTime, now: ZonedDateTime = at): Event {
        require(type != EventType.NOTE) { "Notes are created with their text" }
        ensureRecentMonths(now)
        if (type.hasDuration) ongoing(type)?.let { return it }

        // Rules 1 and 2: a nap, a bedtime or a night waking ends whichever of the others runs.
        val ends = when (type) {
            EventType.NAP, EventType.BEDTIME -> listOf(EventType.NIGHT_WAKING, EventType.NAP)
            EventType.NIGHT_WAKING -> listOf(EventType.NAP)
            else -> emptyList()
        }
        ends.mapNotNull { ongoing(it) }.forEach { stop(it, at, now) }

        val settings = repo.settings.value
        val details = when (type) {
            EventType.BREASTFEEDING -> {
                val side = Side.of(settings.lastDetails[type.key]?.side)?.other() ?: Side.LEFT
                Details(segments = listOf(Segment(side.key, Event.stamp(at.truncatedTo(ChronoUnit.MINUTES)))))
            }
            else -> settings.defaultsFor(type)
        }
        val event = Event.create(type, at, details, now = now)
        repo.upsert(event)
        if (!type.hasDuration) repo.updateSettings { it.remember(event) }
        return event
    }

    fun logNote(text: String, at: ZonedDateTime, now: ZonedDateTime = at): Event? {
        if (text.isBlank()) return null
        val event = Event.create(EventType.NOTE, at, note = text.trim(), now = now)
        repo.upsert(event)
        return event
    }

    /** A weigh-in is created with its weight, typed on the number pad first (like a note's text). */
    fun logWeight(grams: Int, at: ZonedDateTime, now: ZonedDateTime = at): Event {
        ensureRecentMonths(now)
        val event = Event.create(EventType.WEIGHT, at, Details(grams = grams), now = now)
        repo.upsert(event)
        return event
    }

    /** Ends an entry in progress at [at] (spec 3.2). */
    fun stop(event: Event, at: ZonedDateTime, now: ZonedDateTime = at): Event {
        if (!event.isOngoing) return event
        val end = maxOf(at.truncatedTo(ChronoUnit.MINUTES).toOffsetDateTime(), event.startTime)
        val stamp = end.toString()
        val segments = event.details.segments?.let { list ->
            list.mapIndexed { i, s -> if (i == list.lastIndex && s.end == null) s.copy(end = stamp) else s }
        }
        val stopped = event.copy(end = stamp, details = event.details.copy(segments = segments), updatedAt = Event.stamp(now))
        repo.upsert(stopped)
        repo.updateSettings { it.remember(stopped) }
        return stopped
    }

    /** Breastfeeding: closes the current side and starts the other one (spec 3.5). */
    fun switchSide(event: Event, at: ZonedDateTime, now: ZonedDateTime = at): Event {
        val segments = event.details.segments.orEmpty()
        val current = segments.lastOrNull() ?: return event
        if (!event.isOngoing) return event
        val stamp = maxOf(at.truncatedTo(ChronoUnit.MINUTES).toOffsetDateTime(), current.startTime).toString()
        val next = Side.of(current.side)?.other() ?: Side.LEFT
        val switched = event.copy(
            details = event.details.copy(segments = segments.dropLast(1) + current.copy(end = stamp) + Segment(next.key, stamp)),
            updatedAt = Event.stamp(now),
        )
        repo.upsert(switched)
        return switched
    }

    /** Saves an edited entry and remembers its details for the next one (rule 11). */
    fun save(event: Event, now: ZonedDateTime) {
        val saved = event.copy(updatedAt = Event.stamp(now))
        repo.upsert(saved)
        repo.updateSettings { it.remember(saved) }
    }

    fun delete(event: Event) = repo.delete(event.id)

    fun settings(): Settings = repo.settings.value

    private fun ensureRecentMonths(now: ZonedDateTime) {
        val m = YearMonth.from(now)
        repo.ensureLoaded(m, m.minusMonths(1))
    }
}
