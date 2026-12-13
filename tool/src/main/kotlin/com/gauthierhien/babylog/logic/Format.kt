package com.gauthierhien.babylog.logic

import com.gauthierhien.babylog.model.TemperatureUnit
import com.gauthierhien.babylog.model.VolumeUnit
import com.gauthierhien.babylog.model.WeightUnit
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Every user-visible number and date, in US English. */
object Format {
    private val time = DateTimeFormatter.ofPattern("H:mm", Locale.US)
    private val dayShort = DateTimeFormatter.ofPattern("EEE MMM d", Locale.US)
    private val dayLong = DateTimeFormatter.ofPattern("EEE MMM d, yyyy", Locale.US)

    fun time(t: ZonedDateTime): String = time.format(t)

    /** "25 min", "1h10", "14h05". Negative durations count as zero. */
    fun duration(d: Duration): String {
        val minutes = d.toMinutes().coerceAtLeast(0)
        return if (minutes < 60) "$minutes min" else "${minutes / 60}h%02d".format(Locale.US, minutes % 60)
    }

    /** "just now", "12 min ago", "2h42 ago", "3 days ago"; null past 7 days (rule 10). */
    fun ago(d: Duration): String? {
        val minutes = d.toMinutes()
        return when {
            minutes < 0 -> null
            minutes < 1 -> "just now"
            minutes < 24 * 60 -> "${duration(d)} ago"
            minutes < 2 * 24 * 60 -> "yesterday"
            minutes <= 7 * 24 * 60 -> "${minutes / (24 * 60)} days ago"
            else -> null
        }
    }

    /** Top bar title of a timeline day. */
    fun day(day: LocalDate, today: LocalDate): String = when (day) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> if (day.year == today.year) dayShort.format(day) else dayLong.format(day)
    }

    /** Next to a time in the entry sheet: "Today", "Yesterday", "Tue Dec 9". */
    fun dayOf(t: ZonedDateTime, today: LocalDate): String = day(t.toLocalDate(), today)

    fun volume(ml: Int, unit: VolumeUnit): String = when (unit) {
        VolumeUnit.ML -> "$ml ml"
        VolumeUnit.OZ -> "%.1f oz".format(Locale.US, ml / ML_PER_OZ)
    }

    fun temperature(celsius: Double, unit: TemperatureUnit): String = when (unit) {
        TemperatureUnit.CELSIUS -> "%.1f °C".format(Locale.US, celsius)
        TemperatureUnit.FAHRENHEIT -> "%.1f °F".format(Locale.US, celsius * 9 / 5 + 32)
    }

    /** "5.24 kg" or "11 lb 9 oz". */
    fun weight(grams: Int, unit: WeightUnit): String = when (unit) {
        WeightUnit.KG -> "%.2f kg".format(Locale.US, grams / 1000.0)
        WeightUnit.LB -> {
            val oz = (grams / G_PER_OZ).roundToInt()
            "${oz / 16} lb ${oz % 16} oz"
        }
    }

    /** Short form for a chart axis: "6 kg", "13 lb". */
    fun weightAxis(kg: Double, unit: WeightUnit): String = when (unit) {
        WeightUnit.KG -> "${kg.roundToInt()} kg"
        WeightUnit.LB -> "${(kg * 1000 / G_PER_OZ / 16).roundToInt()} lb"
    }

    fun firstLine(text: String): String = text.trim().lineSequence().firstOrNull().orEmpty()

    /**
     * Age from the birth date (rule 12): "3 weeks 2 days" before 2 months, then
     * "2 months 10 days", then "1 year 3 months". Null before birth.
     */
    fun age(birth: LocalDate, today: LocalDate): String? {
        if (today.isBefore(birth)) return null
        val p = java.time.Period.between(birth, today)
        val months = p.toTotalMonths()
        fun plural(n: Long, word: String) = "$n $word" + if (n == 1L) "" else "s"
        return when {
            months < 2 -> {
                val days = java.time.temporal.ChronoUnit.DAYS.between(birth, today)
                if (days < 7) plural(days, "day")
                else listOf(plural(days / 7, "week"), plural(days % 7, "day").takeIf { days % 7 > 0 }).filterNotNull().joinToString(" ")
            }
            months < 24 -> listOf(plural(months, "month"), plural(p.days.toLong(), "day").takeIf { p.days > 0 }).filterNotNull().joinToString(" ")
            else -> listOf(plural(p.years.toLong(), "year"), plural(p.months.toLong(), "month").takeIf { p.months > 0 }).filterNotNull().joinToString(" ")
        }
    }

    private val dateLong = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

    /** "Oct 2, 2026". */
    fun date(d: LocalDate): String = dateLong.format(d)

    const val ML_PER_OZ = 29.5735
    const val G_PER_OZ = 28.349523

    fun ozToMl(oz: Double): Int = (oz * ML_PER_OZ).roundToInt()
}
