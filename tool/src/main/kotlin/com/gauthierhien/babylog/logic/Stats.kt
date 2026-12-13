package com.gauthierhien.babylog.logic

import com.gauthierhien.babylog.model.Event
import com.gauthierhien.babylog.model.EventType
import com.gauthierhien.babylog.model.Settings
import com.gauthierhien.babylog.model.VolumeUnit
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.roundToInt

/** The pages of the Trends screen (spec 3.6). */
enum class Category(val label: String) {
    SLEEP("Sleep"), FEEDING("Feeding"), DIAPERS("Diapers"), GROWTH("Growth"), HEALTH("Health");

    /** Growth runs from birth: the 7 / 30 days period does not apply. */
    val usesPeriod: Boolean get() = this != GROWTH

    fun next() = entries[(ordinal + 1) % entries.size]
    fun previous() = entries[(ordinal + entries.size - 1) % entries.size]
}

/** Everything counted on one calendar day (phone zone). Sleep belongs to the day it began (rules 5 to 7). */
data class DayStats(
    val date: LocalDate,
    /** At least one entry of any kind started that day (rule 13). */
    val logged: Boolean = false,
    val naps: Int = 0,
    val napTime: Duration = Duration.ZERO,
    /** The night that began that evening, wakings taken off; null without a bedtime that day. */
    val night: Duration? = null,
    val nightEnded: Boolean = false,
    val bottles: Int = 0,
    val bottleMl: Int = 0,
    val breastfeeds: Int = 0,
    val breastMinutes: Long = 0,
    val solids: Int = 0,
    val pumpMl: Int = 0,
    val diapers: Int = 0,
    val wet: Int = 0,
    val dirty: Int = 0,
    val mixed: Int = 0,
) {
    /** Rule 7: the day's naps plus the night that starts that evening. */
    val totalSleep: Duration get() = napTime.plus(night ?: Duration.ZERO)
}

/** One key figure: "Total sleep" / "13h20". */
data class Figure(val label: String, val value: String)

/** One bar per day; [parts] are stacked from the bottom (night then naps for sleep). */
data class Bar(val date: LocalDate, val parts: List<Double>, val isToday: Boolean) {
    val total: Double get() = parts.sum()
}

data class Chart(
    val title: String,
    val bars: List<Bar>,
    /** Mean of the days that count (rule 13); drawn dotted. */
    val average: Double?,
    /** Turns a value of the chart's scale into text, for the top of the axis. */
    val axis: (Double) -> String,
    /** What each stacked part means, bottom first, when there is more than one. */
    val legend: List<String> = emptyList(),
    /** Display units per stored unit, so the top of the axis is round in the unit shown (oz). */
    val scale: Double = 1.0,
)

data class HealthItem(val time: ZonedDateTime, val label: String, val detail: String)

data class Page(
    val category: Category,
    val days: Int,
    /** Days that count in averages: logged, today excluded (rule 13). */
    val countedDays: Int,
    val figures: List<Figure>,
    val chart: Chart?,
    val health: List<HealthItem> = emptyList(),
    val growth: GrowthChart? = null,
    /** Shown instead of the page when it can't be drawn yet (Growth). */
    val message: String? = null,
) {
    val enoughData: Boolean get() = when (category) {
        Category.HEALTH -> health.isNotEmpty()
        Category.GROWTH -> growth != null
        else -> countedDays > 0
    }
}

object Stats {
    const val SHORT = 7
    const val LONG = 30

    /** First day of a period of [days] ending today, both included. */
    fun firstDay(today: LocalDate, days: Int): LocalDate = today.minusDays(days - 1L)

    /** One [DayStats] per day of the period, oldest first. [events] sorted by start, covering the period. */
    fun days(events: List<Event>, today: LocalDate, days: Int, zone: ZoneId, now: Instant): List<DayStats> {
        val first = firstDay(today, days)
        val byDay = LinkedHashMap<LocalDate, DayStats>()
        var d = first
        while (!d.isAfter(today)) { byDay[d] = DayStats(d); d = d.plusDays(1) }
        fun update(date: LocalDate, f: (DayStats) -> DayStats) { byDay[date]?.let { byDay[date] = f(it) } }

        for (e in events) {
            val date = e.startIn(zone).toLocalDate()
            if (date !in byDay) continue
            update(date) { s ->
                val x = s.copy(logged = true)
                val det = e.details
                when (e.kind) {
                    EventType.BOTTLE -> x.copy(bottles = x.bottles + 1, bottleMl = x.bottleMl + (det.ml ?: 0))
                    EventType.BREASTFEEDING -> x.copy(
                        breastfeeds = x.breastfeeds + 1,
                        breastMinutes = x.breastMinutes + breastMinutes(e, now),
                    )
                    EventType.SOLIDS -> x.copy(solids = x.solids + 1)
                    EventType.PUMPING -> x.copy(pumpMl = x.pumpMl + (det.ml ?: 0))
                    EventType.DIAPER -> x.copy(
                        diapers = x.diapers + 1,
                        wet = x.wet + if (det.content == "wet") 1 else 0,
                        dirty = x.dirty + if (det.content == "dirty") 1 else 0,
                        mixed = x.mixed + if (det.content == "mixed") 1 else 0,
                    )
                    else -> x
                }
            }
        }
        for (sleep in Timeline.sleeps(events, now)) {
            val date = sleep.start.atZone(zone).toLocalDate()
            update(date) { s ->
                if (sleep.isNight) s.copy(night = (s.night ?: Duration.ZERO).plus(sleep.length(now)), nightEnded = sleep.end != null)
                else s.copy(naps = s.naps + 1, napTime = s.napTime.plus(sleep.length(now)))
            }
        }
        return byDay.values.toList()
    }

    private fun breastMinutes(e: Event, now: Instant): Long {
        val segments = e.details.segments.orEmpty()
        val nowO = now.atOffset(e.startTime.offset)
        return if (segments.isEmpty()) e.duration(nowO)?.toMinutes() ?: 0 else segments.sumOf { it.minutes(nowO) }
    }

    /** The days that count in averages (rule 13): something logged, and not today. */
    fun counted(days: List<DayStats>, today: LocalDate) = days.filter { it.logged && it.date != today }

    fun page(
        category: Category,
        events: List<Event>,
        settings: Settings,
        days: Int,
        zone: ZoneId,
        now: ZonedDateTime,
    ): Page {
        val today = now.toLocalDate()
        if (category == Category.GROWTH) return Growth.page(events, settings, today, zone)
        val nowI = now.toInstant()
        val all = days(events, today, days, zone, nowI)
        val counted = counted(all, today)
        return when (category) {
            Category.SLEEP -> sleepPage(all, counted, events, today, zone, nowI, days)
            Category.FEEDING -> feedingPage(all, counted, settings, today, days)
            Category.DIAPERS -> diaperPage(all, counted, today, days)
            Category.HEALTH -> healthPage(events, settings, today, zone, days, counted.size)
            Category.GROWTH -> error("handled above")
        }
    }

    private fun <T> List<T>.mean(f: (T) -> Double): Double? = if (isEmpty()) null else sumOf(f) / size

    private fun sleepPage(
        all: List<DayStats>,
        counted: List<DayStats>,
        events: List<Event>,
        today: LocalDate,
        zone: ZoneId,
        now: Instant,
        days: Int,
    ): Page {
        val first = firstDay(today, days)
        val inPeriod = { i: Instant -> i.atZone(zone).toLocalDate().let { !it.isBefore(first) && !it.isAfter(today) } }
        val sleeps = Timeline.sleeps(events, now).filter { it.end != null && inPeriod(it.start) }
        val countedDates = counted.map { it.date }.toSet()
        val countedSleeps = sleeps.filter { it.start.atZone(zone).toLocalDate() in countedDates }

        val total = counted.mean { it.totalSleep.toMinutes().toDouble() }
        val nights = counted.filter { it.night != null && it.nightEnded }
        val night = nights.mean { it.night!!.toMinutes().toDouble() }
        val napsPerDay = counted.mean { it.naps.toDouble() }
        val naps = countedSleeps.filterNot { it.isNight }
        val napLength = naps.mean { it.length(now).toMinutes().toDouble() }
        val longest = sleeps.maxOfOrNull { longestStretch(it, events, now) }
        val bedtimes = countedSleeps.filter { it.isNight }.map { minuteOfDay(it.start, zone, eveningFirst = true) }
        val wakes = countedSleeps.filter { it.isNight }.mapNotNull { it.end }.map { minuteOfDay(it, zone, eveningFirst = false) }

        val figures = listOfNotNull(
            total?.let { Figure("Total sleep / day", minutes(it)) },
            night?.let { Figure("Night", minutes(it)) },
            napsPerDay?.let { Figure("Naps / day", decimal(it)) },
            napLength?.let { Figure("Nap length", minutes(it)) },
            longest?.let { Figure("Longest stretch", Format.duration(it)) },
            bedtimes.takeIf { it.isNotEmpty() }?.let { Figure("Bedtime", clock(it.average())) },
            wakes.takeIf { it.isNotEmpty() }?.let { Figure("Wake-up", clock(it.average())) },
        )
        val chart = Chart(
            title = "Hours of sleep",
            bars = all.map { Bar(it.date, listOf(hours(it.night ?: Duration.ZERO), hours(it.napTime)), it.date == today) },
            average = total?.div(60),
            axis = { Format.duration(Duration.ofMinutes((it * 60).roundToInt().toLong())) },
            legend = listOf("Night", "Naps"),
        )
        return Page(Category.SLEEP, days, counted.size, figures, chart)
    }

    private fun feedingPage(all: List<DayStats>, counted: List<DayStats>, settings: Settings, today: LocalDate, days: Int): Page {
        val unit = settings.volumeUnit
        val any = { f: (DayStats) -> Int -> all.any { f(it) > 0 } }
        val figures = buildList {
            if (any { it.bottles }) {
                counted.mean { it.bottles.toDouble() }?.let { add(Figure("Bottles / day", decimal(it))) }
                counted.mean { it.bottleMl.toDouble() }?.let { add(Figure("Bottle milk / day", Format.volume(it.roundToInt(), unit))) }
            }
            if (any { it.breastfeeds }) {
                counted.mean { it.breastfeeds.toDouble() }?.let { add(Figure("Breastfeeds / day", decimal(it))) }
                counted.mean { it.breastMinutes.toDouble() }?.let { add(Figure("Breastfeeding / day", minutes(it))) }
            }
            if (any { it.solids }) counted.mean { it.solids.toDouble() }?.let { add(Figure("Solids / day", decimal(it))) }
            if (any { it.pumpMl }) counted.mean { it.pumpMl.toDouble() }?.let { add(Figure("Pumped / day", Format.volume(it.roundToInt(), unit))) }
        }
        // Bottle volume says the most when bottles are logged; otherwise count the feeds.
        val chart = if (any { it.bottleMl }) {
            Chart(
                title = "Bottle milk per day",
                bars = all.map { Bar(it.date, listOf(it.bottleMl.toDouble()), it.date == today) },
                average = counted.mean { it.bottleMl.toDouble() },
                axis = { Format.volume(it.roundToInt(), unit) },
                scale = if (unit == VolumeUnit.OZ) 1 / Format.ML_PER_OZ else 1.0,
            )
        } else {
            Chart(
                title = "Feeds per day",
                bars = all.map { Bar(it.date, listOf((it.bottles + it.breastfeeds + it.solids).toDouble()), it.date == today) },
                average = counted.mean { (it.bottles + it.breastfeeds + it.solids).toDouble() },
                axis = { it.roundToInt().toString() },
            )
        }
        return Page(Category.FEEDING, days, counted.size, figures, chart.takeIf { figures.isNotEmpty() })
    }

    private fun diaperPage(all: List<DayStats>, counted: List<DayStats>, today: LocalDate, days: Int): Page {
        val figures = if (all.none { it.diapers > 0 }) emptyList() else listOfNotNull(
            counted.mean { it.diapers.toDouble() }?.let { Figure("Diapers / day", decimal(it)) },
            counted.mean { it.wet.toDouble() }?.let { Figure("Wet", decimal(it)) },
            counted.mean { it.dirty.toDouble() }?.let { Figure("Dirty", decimal(it)) },
            counted.mean { it.mixed.toDouble() }?.let { Figure("Mixed", decimal(it)) },
        )
        val chart = Chart(
            title = "Diapers per day",
            bars = all.map { Bar(it.date, listOf(it.diapers.toDouble()), it.date == today) },
            average = counted.mean { it.diapers.toDouble() },
            axis = { it.roundToInt().toString() },
        )
        return Page(Category.DIAPERS, days, counted.size, figures, chart.takeIf { figures.isNotEmpty() })
    }

    private fun healthPage(events: List<Event>, settings: Settings, today: LocalDate, zone: ZoneId, days: Int, counted: Int): Page {
        val first = firstDay(today, days)
        val items = events
            .filter { it.kind == EventType.TEMPERATURE || it.kind == EventType.MEDICATION }
            .filter { it.startIn(zone).toLocalDate().let { d -> !d.isBefore(first) && !d.isAfter(today) } }
            .sortedByDescending { it.startTime.toInstant() }
            .map { e ->
                val detail = when (e.kind) {
                    EventType.TEMPERATURE -> e.details.celsius?.let { Format.temperature(it, settings.temperatureUnit) }
                    else -> listOfNotNull(e.details.name, e.details.dose).joinToString(" · ").ifEmpty { null }
                }
                HealthItem(e.startIn(zone), e.kind!!.label, detail.orEmpty())
            }
        val temps = events.filter {
            it.kind == EventType.TEMPERATURE && it.details.celsius != null &&
                it.startIn(zone).toLocalDate().let { d -> !d.isBefore(first) && !d.isAfter(today) }
        }
        val figures = listOfNotNull(
            temps.maxByOrNull { it.details.celsius!! }?.let { Figure("Highest temperature", Format.temperature(it.details.celsius!!, settings.temperatureUnit)) },
            items.count { it.label == EventType.MEDICATION.label }.takeIf { it > 0 }?.let { Figure("Medications", it.toString()) },
        )
        return Page(Category.HEALTH, days, counted, figures, chart = null, health = items)
    }

    /**
     * Longest time asleep without a break: a nap, or the longest part of a night between
     * its night wakings.
     */
    fun longestStretch(sleep: Sleep, events: List<Event>, now: Instant): Duration {
        val end = sleep.end ?: now
        if (!sleep.isNight) return Duration.between(sleep.start, end)
        val breaks = events
            .filter { it.kind == EventType.NIGHT_WAKING }
            .map { it.startTime.toInstant() to (it.endTime?.toInstant() ?: now) }
            .filter { (s, _) -> s >= sleep.start && s < end }
            .sortedBy { it.first }
        var best = Duration.ZERO
        var from = sleep.start
        for ((s, e) in breaks) {
            if (s > from) best = maxOf(best, Duration.between(from, s))
            if (e > from) from = e
        }
        if (end > from) best = maxOf(best, Duration.between(from, end))
        return best
    }

    /**
     * Minutes since midnight. With [eveningFirst], times before noon count after midnight
     * (24:30 for 0:30), so a bedtime average across midnight stays right.
     */
    fun minuteOfDay(i: Instant, zone: ZoneId, eveningFirst: Boolean): Int {
        val t = i.atZone(zone).toLocalTime()
        val m = t.hour * 60 + t.minute
        return if (eveningFirst && m < 12 * 60) m + 24 * 60 else m
    }

    private fun hours(d: Duration) = d.toMinutes() / 60.0

    private fun minutes(m: Double) = Format.duration(Duration.ofMinutes(m.roundToInt().toLong()))

    fun decimal(v: Double): String =
        if (v >= 10 || v == v.roundToInt().toDouble()) v.roundToInt().toString() else "%.1f".format(Locale.US, v)

    fun clock(minutes: Double): String {
        val m = minutes.roundToInt().mod(24 * 60)
        return "%d:%02d".format(Locale.US, m / 60, m % 60)
    }
}
