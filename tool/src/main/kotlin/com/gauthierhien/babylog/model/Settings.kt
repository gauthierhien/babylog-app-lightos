package com.gauthierhien.babylog.model

import kotlinx.serialization.Serializable

enum class VolumeUnit(val key: String) { ML("ml"), OZ("oz") }
enum class TemperatureUnit(val key: String) { CELSIUS("c"), FAHRENHEIT("f") }
enum class WeightUnit(val key: String) { KG("kg"), LB("lb") }

/** Picks the WHO reference curve (weight-for-age differs for boys and girls). */
enum class Sex(val key: String, val label: String) {
    BOY("boy", "Boy"), GIRL("girl", "Girl");

    companion object {
        fun of(key: String?): Sex? = entries.firstOrNull { it.key == key }
    }
}

/** settings.json: the baby, display units, and the last values used per type (rule 11). */
@Serializable
data class Settings(
    val version: Int = 1,
    val name: String = "",
    /** ISO date, e.g. 2026-10-02. */
    val birthDate: String? = null,
    val volume: String = VolumeUnit.ML.key,
    val temperature: String = TemperatureUnit.CELSIUS.key,
    val weight: String = WeightUnit.KG.key,
    /** "boy" or "girl"; null until set. */
    val sex: String? = null,
    /** Last details saved per type key. */
    val lastDetails: Map<String, Details> = emptyMap(),
    /** Most recent first, at most [RECENT_MAX]. */
    val recentFoods: List<String> = emptyList(),
    val recentMedications: List<String> = emptyList(),
    /** The Welcome screen was completed or skipped. */
    val onboarded: Boolean = false,
) {
    /**
     * The Welcome screen shows on the first launch only. Installs from before it existed that
     * already have a name or a birth date count as set up.
     */
    val needsOnboarding: Boolean get() = !onboarded && name.isBlank() && birthDate == null

    val volumeUnit: VolumeUnit get() = VolumeUnit.entries.firstOrNull { it.key == volume } ?: VolumeUnit.ML
    val temperatureUnit: TemperatureUnit get() = TemperatureUnit.entries.firstOrNull { it.key == temperature } ?: TemperatureUnit.CELSIUS
    val weightUnit: WeightUnit get() = WeightUnit.entries.firstOrNull { it.key == weight } ?: WeightUnit.KG
    val babySex: Sex? get() = Sex.of(sex)
    val birth: java.time.LocalDate? get() = birthDate?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }

    fun defaultsFor(type: EventType): Details = lastDetails[type.key]?.asDefaults() ?: Details.EMPTY

    /** Remembers what was just saved, for the next entry of the same type. */
    fun remember(event: Event): Settings {
        val type = event.kind ?: return this
        if (type == EventType.NOTE) return this
        val kept = event.details.asDefaults().let {
            // Breastfeeding remembers the side it ended on, so the next one starts on the other.
            if (type == EventType.BREASTFEEDING) it.copy(side = event.side?.key ?: it.side) else it
        }
        return copy(
            lastDetails = lastDetails + (type.key to kept),
            recentFoods = recentFoods.pushed(event.details.food.takeIf { type == EventType.SOLIDS }),
            recentMedications = recentMedications.pushed(event.details.name.takeIf { type == EventType.MEDICATION }),
        )
    }

    companion object {
        const val RECENT_MAX = 6
    }
}

private fun List<String>.pushed(value: String?): List<String> {
    val v = value?.trim().orEmpty()
    if (v.isEmpty()) return this
    return (listOf(v) + filterNot { it.equals(v, ignoreCase = true) }).take(Settings.RECENT_MAX)
}
