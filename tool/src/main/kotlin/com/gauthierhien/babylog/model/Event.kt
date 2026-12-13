package com.gauthierhien.babylog.model

import java.time.Duration
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlinx.serialization.Serializable

/** The 12 kinds of entry (spec 5.2). [key] is what is stored and never changes. */
enum class EventType(val key: String, val label: String, val hasDuration: Boolean) {
    NAP("nap", "Nap", true),
    BOTTLE("bottle", "Bottle", false),
    BREASTFEEDING("breastfeeding", "Breastfeeding", true),
    DIAPER("diaper", "Diaper", false),
    WAKE("wake", "Woke up", false),
    BEDTIME("bedtime", "Bedtime", false),
    NIGHT_WAKING("night_waking", "Night waking", true),
    PUMPING("pumping", "Pumping", false),
    SOLIDS("solids", "Solids", false),
    TEMPERATURE("temperature", "Temperature", false),
    MEDICATION("medication", "Medication", false),
    WEIGHT("weight", "Weight", false),
    NOTE("note", "Note", false);

    /** Lower-case noun for sentences such as "Delete this nap?". */
    val noun: String get() = when (this) {
        WAKE -> "wake-up"
        WEIGHT -> "weigh-in"
        else -> label.lowercase()
    }

    companion object {
        fun of(key: String): EventType? = entries.firstOrNull { it.key == key }
    }
}

enum class Side(val key: String, val short: String, val label: String) {
    LEFT("left", "L", "Left"), RIGHT("right", "R", "Right");

    fun other() = if (this == LEFT) RIGHT else LEFT

    companion object {
        fun of(key: String?): Side? = entries.firstOrNull { it.key == key }
    }
}

/** One breastfeeding side. [end] is null while it runs. */
@Serializable
data class Segment(val side: String, val start: String, val end: String? = null) {
    val startTime: OffsetDateTime get() = OffsetDateTime.parse(start)
    val endTime: OffsetDateTime? get() = end?.let(OffsetDateTime::parse)
    fun minutes(now: OffsetDateTime): Long = Duration.between(startTime, endTime ?: now).toMinutes().coerceAtLeast(0)
}

/**
 * Details by type (spec 5.2), all optional. Unused fields stay null and are not written.
 * Volumes are stored in ml and temperatures in °C; conversion happens on screen only.
 */
@Serializable
data class Details(
    val mood: String? = null,
    val how: String? = null,
    val place: String? = null,
    val fallAsleep: String? = null,
    val reason: String? = null,
    val ml: Int? = null,
    val milk: String? = null,
    val segments: List<Segment>? = null,
    val side: String? = null,
    val food: String? = null,
    val amount: String? = null,
    val content: String? = null,
    val celsius: Double? = null,
    val name: String? = null,
    val dose: String? = null,
    /** Weigh-in, in grams. */
    val grams: Int? = null,
) {
    /** What a new entry of the same type starts with: the last values, never the timing. */
    fun asDefaults(): Details = copy(segments = null)

    companion object {
        val EMPTY = Details()
    }
}

/**
 * One logged entry. Times are ISO 8601 with their UTC offset, so a night across a daylight
 * saving change or a trip keeps its real length. [end] is null for a punctual entry, or while
 * a duration entry is in progress.
 */
@Serializable
data class Event(
    val id: String,
    val type: String,
    val start: String,
    val end: String? = null,
    val details: Details = Details.EMPTY,
    val note: String = "",
    val updatedAt: String,
) {
    val kind: EventType? get() = EventType.of(type)
    val startTime: OffsetDateTime get() = OffsetDateTime.parse(start)
    val endTime: OffsetDateTime? get() = end?.let(OffsetDateTime::parse)
    val isOngoing: Boolean get() = kind?.hasDuration == true && end == null

    fun startIn(zone: ZoneId): ZonedDateTime = startTime.atZoneSameInstant(zone)
    fun endIn(zone: ZoneId): ZonedDateTime? = endTime?.atZoneSameInstant(zone)

    /** Length so far for an entry in progress. Null for punctual entries. */
    fun duration(now: OffsetDateTime): Duration? =
        if (kind?.hasDuration != true) null else Duration.between(startTime, endTime ?: now).coerceAtLeast(Duration.ZERO)

    val side: Side? get() = Side.of(details.segments?.lastOrNull()?.side)

    companion object {
        fun stamp(time: ZonedDateTime): String = time.truncatedTo(ChronoUnit.SECONDS).toOffsetDateTime().toString()

        fun create(type: EventType, at: ZonedDateTime, details: Details = Details.EMPTY, note: String = "", now: ZonedDateTime = at) =
            Event(
                id = UUID.randomUUID().toString(),
                type = type.key,
                start = stamp(at.truncatedTo(ChronoUnit.MINUTES)),
                details = details,
                note = note,
                updatedAt = stamp(now),
            )
    }
}

private fun Duration.coerceAtLeast(min: Duration) = if (this < min) min else this
