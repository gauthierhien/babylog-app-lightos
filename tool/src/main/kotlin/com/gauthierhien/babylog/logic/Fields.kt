package com.gauthierhien.babylog.logic

import com.gauthierhien.babylog.model.Details
import com.gauthierhien.babylog.model.Event
import com.gauthierhien.babylog.model.EventType
import com.gauthierhien.babylog.model.Settings
import com.gauthierhien.babylog.model.Side
import com.gauthierhien.babylog.model.TemperatureUnit
import com.gauthierhien.babylog.model.VolumeUnit
import com.gauthierhien.babylog.model.WeightUnit
import java.time.OffsetDateTime
import kotlin.math.roundToInt

data class Option(val key: String, val label: String)

/** One editable detail line of the entry sheet (spec 5.2). */
sealed interface Field {
    val label: String

    /** Picked from a short list on its own screen. */
    data class Choice(
        override val label: String,
        val options: List<Option>,
        val get: (Details) -> String?,
        val set: (Details, String?) -> Details,
    ) : Field

    /** A number changed with - and +. */
    data class Quantity(
        override val label: String,
        val get: (Details) -> Double?,
        val set: (Details, Double?) -> Details,
        /** Value used on the first tap when nothing is set yet. */
        val start: Double,
        val step: Double,
        val min: Double,
        val max: Double,
        val display: (Double) -> String,
    ) : Field

    /** Free text typed with the LightOS keyboard; [suggestions] are recent values. */
    data class Text(
        override val label: String,
        val get: (Details) -> String?,
        val set: (Details, String?) -> Details,
        val suggestions: (Settings) -> List<String> = { emptyList() },
    ) : Field
}

object Fields {
    private fun opts(vararg pairs: Pair<String, String>) = pairs.map { Option(it.first, it.second) }

    val MOOD = opts("good" to "Good", "neutral" to "Neutral", "bad" to "Bad")
    val HOW = opts("natural" to "On their own", "woken" to "Woken up")
    val PLACE = opts(
        "bed" to "Bed", "arms" to "Arms", "carrier" to "Carrier", "stroller" to "Stroller",
        "car" to "Car", "breast" to "Breast", "bottle" to "Bottle", "nearby" to "Nearby",
    )
    val FALL_ASLEEP = opts("quick" to "Quickly", "long" to "Took long", "upset" to "Upset")
    val MILK = opts("formula" to "Formula", "breast" to "Breast milk", "other" to "Other")
    val PUMP_SIDE = opts("left" to "Left", "right" to "Right", "both" to "Both")
    val AMOUNT = opts("little" to "A little", "some" to "Some", "lots" to "A lot")
    val CONTENT = opts("wet" to "Wet", "dirty" to "Dirty", "mixed" to "Mixed", "dry" to "Dry")

    fun label(options: List<Option>, key: String?): String? = options.firstOrNull { it.key == key }?.label

    private fun volume(label: String, unit: VolumeUnit) = Field.Quantity(
        label = label,
        get = { it.ml?.toDouble() },
        set = { d, v -> d.copy(ml = v?.roundToInt()) },
        start = 90.0,
        step = if (unit == VolumeUnit.OZ) Format.ML_PER_OZ / 2 else 10.0,
        min = 0.0,
        max = 500.0,
        display = { Format.volume(it.roundToInt(), unit) },
    )

    fun of(type: EventType, settings: Settings): List<Field> = when (type) {
        EventType.WAKE -> listOf(
            Field.Choice("Mood", MOOD, { it.mood }, { d, v -> d.copy(mood = v) }),
            Field.Choice("How", HOW, { it.how }, { d, v -> d.copy(how = v) }),
        )
        EventType.BEDTIME -> listOf(Field.Choice("Mood", MOOD, { it.mood }, { d, v -> d.copy(mood = v) }))
        EventType.NAP -> listOf(
            Field.Choice("Place", PLACE, { it.place }, { d, v -> d.copy(place = v) }),
            Field.Choice("Fell asleep", FALL_ASLEEP, { it.fallAsleep }, { d, v -> d.copy(fallAsleep = v) }),
        )
        EventType.NIGHT_WAKING -> listOf(Field.Text("Reason", { it.reason }, { d, v -> d.copy(reason = v) }))
        EventType.BOTTLE -> listOf(
            volume("Amount", settings.volumeUnit),
            Field.Choice("Milk", MILK, { it.milk }, { d, v -> d.copy(milk = v) }),
        )
        EventType.BREASTFEEDING -> emptyList()
        EventType.PUMPING -> listOf(
            volume("Total", settings.volumeUnit),
            Field.Choice("Side", PUMP_SIDE, { it.side }, { d, v -> d.copy(side = v) }),
        )
        EventType.SOLIDS -> listOf(
            Field.Text("Food", { it.food }, { d, v -> d.copy(food = v) }, { it.recentFoods }),
            Field.Choice("Amount", AMOUNT, { it.amount }, { d, v -> d.copy(amount = v) }),
        )
        EventType.DIAPER -> listOf(Field.Choice("Content", CONTENT, { it.content }, { d, v -> d.copy(content = v) }))
        EventType.TEMPERATURE -> listOf(
            Field.Quantity(
                label = "Temperature",
                get = { it.celsius },
                set = { d, v -> d.copy(celsius = v?.let { c -> (c * 10).roundToInt() / 10.0 }) },
                start = 37.0,
                step = 0.1,
                min = 34.0,
                max = 43.0,
                display = { Format.temperature(it, settings.temperatureUnit) },
            ),
        )
        EventType.MEDICATION -> listOf(
            Field.Text("Name", { it.name }, { d, v -> d.copy(name = v) }, { it.recentMedications }),
            Field.Text("Dose", { it.dose }, { d, v -> d.copy(dose = v) }),
        )
        EventType.WEIGHT -> listOf(
            Field.Quantity(
                label = "Weight",
                get = { it.grams?.toDouble() },
                set = { d, v -> d.copy(grams = v?.roundToInt()) },
                start = 3500.0,
                step = if (settings.weightUnit == WeightUnit.LB) Format.G_PER_OZ else 10.0,
                min = 500.0,
                max = 25000.0,
                display = { Format.weight(it.roundToInt(), settings.weightUnit) },
            ),
        )
        EventType.NOTE -> emptyList()
    }

    /** The detail line of a timeline row, e.g. "120 ml · Formula". */
    fun summary(event: Event, settings: Settings, now: OffsetDateTime): String {
        val d = event.details
        val parts: List<String?> = when (event.kind) {
            EventType.WAKE -> listOf(label(MOOD, d.mood), label(HOW, d.how))
            EventType.BEDTIME -> listOf(label(MOOD, d.mood))
            EventType.NAP -> listOf(label(PLACE, d.place), label(FALL_ASLEEP, d.fallAsleep))
            EventType.NIGHT_WAKING -> listOf(d.reason)
            EventType.BOTTLE -> listOf(d.ml?.let { Format.volume(it, settings.volumeUnit) }, label(MILK, d.milk))
            EventType.BREASTFEEDING -> listOf(sides(event, now))
            EventType.PUMPING -> listOf(d.ml?.let { Format.volume(it, settings.volumeUnit) }, label(PUMP_SIDE, d.side))
            EventType.SOLIDS -> listOf(d.food, label(AMOUNT, d.amount))
            EventType.DIAPER -> listOf(label(CONTENT, d.content))
            EventType.TEMPERATURE -> listOf(d.celsius?.let { Format.temperature(it, settings.temperatureUnit) })
            EventType.MEDICATION -> listOf(d.name, d.dose)
            EventType.WEIGHT -> listOf(d.grams?.let { Format.weight(it, settings.weightUnit) })
            EventType.NOTE, null -> emptyList()
        }
        val note = Format.firstLine(event.note).takeIf { it.isNotEmpty() }
        return (parts + note).filterNot { it.isNullOrBlank() }.joinToString(" · ")
    }

    /** "L 6 min · R 4 min", in the order they were fed. */
    fun sides(event: Event, now: OffsetDateTime): String? {
        val segments = event.details.segments.orEmpty()
        if (segments.isEmpty()) return null
        val merged = LinkedHashMap<String, Long>()
        segments.forEach { merged[it.side] = (merged[it.side] ?: 0) + it.minutes(now) }
        return merged.entries.joinToString(" · ") { (side, min) -> "${Side.of(side)?.short ?: side} $min min" }
    }
}
