package com.gauthierhien.babylog.logic

import com.gauthierhien.babylog.model.Event
import com.gauthierhien.babylog.model.EventType
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

sealed interface TimelineItem {
    /** One entry. [fromYesterday] / [untilTomorrow] mark a range that crosses midnight (rule 5). */
    data class Row(
        val event: Event,
        val fromYesterday: Boolean,
        val untilTomorrow: Boolean,
    ) : TimelineItem

    /** "Awake 2h14" below the nap or bedtime that ended an awake period, "Slept 10h12" below a wake-up. */
    data class Separator(val text: String) : TimelineItem
}

/** A stretch of sleep: a nap, or a night from bedtime to the next wake-up. */
data class Sleep(
    val start: Instant,
    /** Null while it lasts. */
    val end: Instant?,
    val startedBy: Event,
    val endedBy: Event?,
    val isNight: Boolean,
    /** Night wakings inside a night, taken off its length (rule 6). */
    val wakings: Duration = Duration.ZERO,
) {
    fun length(now: Instant): Duration = Duration.between(start, end ?: now).minus(wakings).let { if (it.isNegative) Duration.ZERO else it }
}

sealed interface Status {
    data class Asleep(val since: Instant, val nap: Boolean) : Status
    data class Awake(val since: Instant) : Status
    data class NightWaking(val since: Instant) : Status
}

object Timeline {

    /** Sleeps among [events] (sorted by start), oldest first. */
    fun sleeps(events: List<Event>, now: Instant): List<Sleep> {
        val result = mutableListOf<Sleep>()
        events.forEachIndexed { i, e ->
            when (e.kind) {
                EventType.NAP -> result += Sleep(e.startTime.toInstant(), e.endTime?.toInstant(), e, null, isNight = false)
                EventType.BEDTIME -> {
                    val later = events.subList(i + 1, events.size)
                    val wake = later.firstOrNull { it.kind == EventType.WAKE }
                    // A later bedtime before any wake-up means this one was a mistake or a nap at night:
                    // the night is the latest bedtime.
                    val nextBedtime = later.firstOrNull { it.kind == EventType.BEDTIME }
                    if (nextBedtime != null && (wake == null || nextBedtime.startTime < wake.startTime)) return@forEachIndexed
                    val end = wake?.startTime?.toInstant()
                    val wakings = later
                        .filter { it.kind == EventType.NIGHT_WAKING && (end == null || it.startTime.toInstant() < end) }
                        .fold(Duration.ZERO) { acc, w ->
                            val ws = w.startTime.toInstant()
                            val we = minOf(w.endTime?.toInstant() ?: now, end ?: now)
                            if (we > ws) acc.plus(Duration.between(ws, we)) else acc
                        }
                    result += Sleep(e.startTime.toInstant(), end, e, wake, isNight = true, wakings = wakings)
                }
                else -> Unit
            }
        }
        return result.sortedBy { it.start }
    }

    /** Header of today's timeline (rule 9). Null when no sleep was logged in the last 24 hours. */
    fun status(events: List<Event>, now: Instant): Status? {
        events.lastOrNull { it.kind == EventType.NIGHT_WAKING && it.isOngoing }?.let {
            return Status.NightWaking(it.startTime.toInstant())
        }
        val sleeps = sleeps(events, now)
        val last = sleeps.lastOrNull() ?: return null
        if (last.end == null) {
            if (!last.isNight) return Status.Asleep(last.start, nap = true)
            // Asleep again since the last night waking ended.
            val backAsleep = events
                .filter { it.kind == EventType.NIGHT_WAKING && it.startTime.toInstant() >= last.start }
                .mapNotNull { it.endTime?.toInstant() }
                .maxOrNull()
            return Status.Asleep(maxOf(last.start, backAsleep ?: last.start), nap = false)
        }
        if (Duration.between(last.end, now) > Duration.ofHours(24)) return null
        return Status.Awake(last.end)
    }

    /**
     * Rows of [day], newest first, with awake and sleep separators. [events] should cover the
     * day before too, so ranges and nights that began yesterday are known.
     */
    fun day(events: List<Event>, day: LocalDate, zone: ZoneId, now: ZonedDateTime): List<TimelineItem> {
        val dayStart = day.atStartOfDay(zone).toInstant()
        val dayEnd = day.plusDays(1).atStartOfDay(zone).toInstant()
        val nowI = now.toInstant()

        val shown = events.filter { e ->
            val s = e.startTime.toInstant()
            val end = e.endTime?.toInstant() ?: if (e.isOngoing) nowI else s
            (s >= dayStart && s < dayEnd) || (s < dayStart && end > dayStart)
        }.sortedWith(compareByDescending<Event> { it.startTime.toInstant() }.thenByDescending { it.updatedAt })

        val sleeps = sleeps(events, nowI)
        // Awake period that ended when each sleep began, keyed by the entry that began it.
        val awakeBefore = HashMap<String, Duration>()
        sleeps.zipWithNext().forEach { (a, b) ->
            val aEnd = a.end ?: return@forEach
            val gap = Duration.between(aEnd, b.start)
            if (!gap.isNegative && !gap.isZero && gap < Duration.ofHours(24)) awakeBefore[b.startedBy.id] = gap
        }
        val nightEndedBy = sleeps.filter { it.isNight && it.endedBy != null }.associateBy { it.endedBy!!.id }

        val items = mutableListOf<TimelineItem>()
        shown.forEach { e ->
            val s = e.startTime.toInstant()
            val end = e.endTime?.toInstant()
            items += TimelineItem.Row(
                event = e,
                fromYesterday = s < dayStart,
                untilTomorrow = end != null && end > dayEnd,
            )
            if (s >= dayStart) {
                awakeBefore[e.id]?.let { items += TimelineItem.Separator("Awake ${Format.duration(it)}") }
                nightEndedBy[e.id]?.let { items += TimelineItem.Separator("Slept ${Format.duration(it.length(nowI))}") }
            }
        }
        return items
    }
}
