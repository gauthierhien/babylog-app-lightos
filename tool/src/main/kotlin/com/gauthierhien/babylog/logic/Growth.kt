package com.gauthierhien.babylog.logic

import com.gauthierhien.babylog.model.Event
import com.gauthierhien.babylog.model.EventType
import com.gauthierhien.babylog.model.Settings
import com.gauthierhien.babylog.model.Sex
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

/** One weigh-in placed on the age axis. */
data class WeighIn(val ageDays: Int, val kg: Double, val date: LocalDate)

/** The Growth page: weigh-ins since birth against the WHO weight-for-age percentiles. */
data class GrowthChart(
    val sex: Sex,
    val points: List<WeighIn>,
    /** Right end of the age axis, in days. */
    val maxAgeDays: Int,
    /** Percentile to curve, each curve a list of (age in days, kg). */
    val curves: Map<Int, List<Pair<Int, Double>>>,
)

/**
 * WHO Child Growth Standards weight-for-age (birth to 24 months), with the LMS method:
 * weight at z = M (1 + L S z)^(1/L), and z of a weight = ((w / M)^L - 1) / (L S).
 */
object Growth {
    const val MAX_AGE_DAYS = 730
    val PERCENTILES = listOf(3, 15, 50, 85, 97)

    private data class Lms(val l: Double, val m: Double, val s: Double)

    private fun table(sex: Sex) = if (sex == Sex.BOY) WhoWeightData.BOYS else WhoWeightData.GIRLS

    /** L, M, S at [ageDays], interpolated between the table's rows. */
    private fun lms(sex: Sex, ageDays: Double): Lms {
        val t = table(sex)
        val rows = t.size / 4
        val age = ageDays.coerceIn(0.0, t[(rows - 1) * 4])
        var i = 0
        while (i < rows - 2 && t[(i + 1) * 4] <= age) i++
        val a0 = t[i * 4]; val a1 = t[(i + 1) * 4]
        val f = if (a1 == a0) 0.0 else ((age - a0) / (a1 - a0)).coerceIn(0.0, 1.0)
        fun at(k: Int) = t[i * 4 + k] + f * (t[(i + 1) * 4 + k] - t[i * 4 + k])
        return Lms(at(1), at(2), at(3))
    }

    fun weightAt(sex: Sex, ageDays: Double, z: Double): Double {
        val (l, m, s) = lms(sex, ageDays)
        return if (abs(l) < 1e-9) m * exp(s * z) else m * (1 + l * s * z).pow(1 / l)
    }

    fun zScore(sex: Sex, ageDays: Double, kg: Double): Double {
        val (l, m, s) = lms(sex, ageDays)
        return if (abs(l) < 1e-9) ln(kg / m) / s else ((kg / m).pow(l) - 1) / (l * s)
    }

    /** Percentile (0 to 100) of a z-score. */
    fun percentile(z: Double): Double = 100 * normalCdf(z)

    /** z of a percentile, by bisection on the normal CDF. */
    fun zOf(percentile: Int): Double {
        var lo = -5.0; var hi = 5.0
        repeat(60) { val mid = (lo + hi) / 2; if (percentile(mid) < percentile) lo = mid else hi = mid }
        return (lo + hi) / 2
    }

    private fun normalCdf(z: Double): Double = 0.5 * (1 + erf(z / sqrt(2.0)))

    /** Abramowitz and Stegun 7.1.26, good to 1.5e-7. */
    private fun erf(x: Double): Double {
        val t = 1 / (1 + 0.3275911 * abs(x))
        val y = 1 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * exp(-x * x)
        return if (x >= 0) y else -y
    }

    /** "3rd", "42nd", "97th". Below 1 reads "<1st", above 99 reads ">99th". */
    fun ordinal(p: Double): String {
        if (p < 1) return "<1st"
        if (p > 99) return ">99th"
        val n = p.toInt().coerceIn(1, 99)
        val suffix = if (n % 100 in 11..13) "th" else when (n % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
        return "$n$suffix"
    }

    fun weighIns(events: List<Event>, birth: LocalDate, zone: ZoneId): List<WeighIn> =
        events.filter { it.kind == EventType.WEIGHT && it.details.grams != null }
            .map { e ->
                val date = e.startIn(zone).toLocalDate()
                WeighIn(ChronoUnit.DAYS.between(birth, date).toInt(), e.details.grams!! / 1000.0, date)
            }
            .filter { it.ageDays >= 0 }
            .sortedBy { it.ageDays }

    /** The Growth page, or the reason it can't be drawn. */
    fun page(events: List<Event>, settings: Settings, today: LocalDate, zone: ZoneId): Page {
        val birth = settings.birth
        val sex = settings.babySex
        val unit = settings.weightUnit
        val missing = listOfNotNull("birth date".takeIf { birth == null }, "sex".takeIf { sex == null })
        if (birth == null || sex == null) {
            return Page(Category.GROWTH, 0, 0, emptyList(), null,
                message = "Set the baby's ${missing.joinToString(" and ")} in Settings to compare weight with the WHO curves.")
        }
        val points = weighIns(events, birth, zone)
        if (points.isEmpty()) {
            return Page(Category.GROWTH, 0, 0, emptyList(), null, message = "Log a weigh-in to see the growth curve.")
        }
        val ageToday = ChronoUnit.DAYS.between(birth, today).toInt()
        // At least 3 months wide, one month past the last weigh-in or today, at most 24 months.
        val maxAge = (maxOf(ageToday, points.last().ageDays) + 30).coerceIn(91, MAX_AGE_DAYS)
        val step = maxOf(1, maxAge / 60)
        val curves = PERCENTILES.associateWith { p ->
            val z = zOf(p)
            (0..maxAge step step).map { it to weightAt(sex, it.toDouble(), z) } + (maxAge to weightAt(sex, maxAge.toDouble(), z))
        }
        val last = points.last()
        val lastP = percentile(zScore(sex, last.ageDays.toDouble(), last.kg))
        val figures = buildList {
            add(Figure("Latest weight", Format.weight((last.kg * 1000).toInt(), unit)))
            if (last.ageDays <= MAX_AGE_DAYS) add(Figure("WHO percentile", ordinal(lastP)))
            gainPerWeek(points)?.let { g ->
                val grams = (g * 1000).let { kotlin.math.round(it).toInt() }
                val text = if (unit == com.gauthierhien.babylog.model.WeightUnit.KG) "${if (grams >= 0) "+" else "−"}${abs(grams)} g"
                else "%s%.1f oz".format(java.util.Locale.US, if (grams >= 0) "+" else "−", abs(grams) / Format.G_PER_OZ)
                add(Figure("Gain / week", text))
            }
            add(Figure("Weighed", Format.day(last.date, today)))
        }
        return Page(Category.GROWTH, 0, 0, figures, null, growth = GrowthChart(sex, points, maxAge, curves))
    }

    /**
     * Weight gained per week, in kg, from the last weigh-in back to the earliest one in the
     * four weeks before it; null without two weigh-ins at least 3 days apart.
     */
    fun gainPerWeek(points: List<WeighIn>): Double? {
        val last = points.lastOrNull() ?: return null
        val from = points.firstOrNull { last.ageDays - it.ageDays in 3..28 } ?: points.dropLast(1).lastOrNull { last.ageDays - it.ageDays >= 3 } ?: return null
        val days = last.ageDays - from.ageDays
        return (last.kg - from.kg) / days * 7
    }
}
