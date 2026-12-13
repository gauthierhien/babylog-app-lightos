package com.gauthierhien.babylog

import com.gauthierhien.babylog.logic.Category
import com.gauthierhien.babylog.logic.Format
import com.gauthierhien.babylog.logic.Growth
import com.gauthierhien.babylog.logic.Stats
import com.gauthierhien.babylog.model.Details
import com.gauthierhien.babylog.model.Event
import com.gauthierhien.babylog.model.EventType
import com.gauthierhien.babylog.model.Settings
import com.gauthierhien.babylog.model.Sex
import com.gauthierhien.babylog.model.WeightUnit
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GrowthTest {
    private fun near(expected: Double, actual: Double, tolerance: Double) =
        assertTrue(abs(expected - actual) <= tolerance, "expected $expected, got $actual")

    @Test
    fun `WHO medians and percentiles`() {
        // WHO weight-for-age medians: boys 3.3464 kg at birth, girls 3.2322 kg.
        near(3.3464, Growth.weightAt(Sex.BOY, 0.0, 0.0), 0.0001)
        near(3.2322, Growth.weightAt(Sex.GIRL, 0.0, 0.0), 0.0001)
        // WHO boys at birth: 3rd percentile 2.5 kg, 97th 4.3 kg (published tables, rounded).
        near(2.5, Growth.weightAt(Sex.BOY, 0.0, Growth.zOf(3)), 0.05)
        near(4.3, Growth.weightAt(Sex.BOY, 0.0, Growth.zOf(97)), 0.05)
        // The median is the 50th percentile, both ways.
        near(50.0, Growth.percentile(Growth.zScore(Sex.GIRL, 120.0, Growth.weightAt(Sex.GIRL, 120.0, 0.0))), 0.01)
        assertEquals("50th", Growth.ordinal(50.2))
        assertEquals("1st", Growth.ordinal(1.4))
        assertEquals("12th", Growth.ordinal(12.9))
        assertEquals("<1st", Growth.ordinal(0.3))
    }

    @Test
    fun `growth page needs birth date and sex, then places weigh-ins`() {
        val now = at("2026-12-13T12:00")
        val events = listOf(
            Event.create(EventType.WEIGHT, at("2026-10-02T10:00"), Details(grams = 3400)),
            Event.create(EventType.WEIGHT, at("2026-11-26T10:00"), Details(grams = 4900)),
            Event.create(EventType.WEIGHT, at("2026-12-10T10:00"), Details(grams = 5300)),
        )
        val noSex = Stats.page(Category.GROWTH, events, Settings(birthDate = "2026-10-02"), Stats.SHORT, PARIS, now)
        assertNull(noSex.growth)
        assertEquals("Set the baby's sex in Settings to compare weight with the WHO curves.", noSex.message)

        val page = Stats.page(Category.GROWTH, events, Settings(birthDate = "2026-10-02", sex = "girl"), Stats.SHORT, PARIS, now)
        val chart = assertNotNull(page.growth)
        assertEquals(listOf(0, 55, 69), chart.points.map { it.ageDays })
        assertEquals(Growth.PERCENTILES.toSet(), chart.curves.keys)
        val f = page.figures.associate { it.label to it.value }
        assertEquals("5.30 kg", f["Latest weight"])
        // 400 g in 14 days.
        assertEquals("+200 g", f["Gain / week"])
        assertNotNull(f["WHO percentile"])
    }

    @Test
    fun `weights in kg and lb`() {
        assertEquals("5.24 kg", Format.weight(5240, WeightUnit.KG))
        assertEquals("11 lb 9 oz", Format.weight(5244, WeightUnit.LB))
    }
}
