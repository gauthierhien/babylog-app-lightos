package com.gauthierhien.babylog

import com.gauthierhien.babylog.logic.Field
import com.gauthierhien.babylog.logic.Fields
import com.gauthierhien.babylog.logic.NumberEntry
import com.gauthierhien.babylog.model.Details
import com.gauthierhien.babylog.model.EventType
import com.gauthierhien.babylog.model.Settings
import com.gauthierhien.babylog.model.TemperatureUnit
import com.gauthierhien.babylog.model.VolumeUnit
import com.gauthierhien.babylog.model.WeightUnit
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NumberPadTest {
    private fun typed(keys: String, digits: Int, min: Double = 0.0, max: Double = 1e9) =
        keys.fold(NumberEntry(fractionDigits = digits, min = min, max = max)) { e, k -> if (k == '<') e.erase() else e.type(k) }

    private fun quantity(type: EventType, settings: Settings) = Fields.of(type, settings).filterIsInstance<Field.Quantity>().first()

    private fun near(expected: Double, actual: Double, tolerance: Double = 0.001) =
        assertTrue(abs(expected - actual) <= tolerance, "expected $expected, got $actual")

    @Test
    fun `typing a number`() {
        assertEquals("5.24", typed("5.24", 3).text)
        assertEquals(5.24, typed("5.24", 3).value)
        assertEquals("0.5", typed(".5", 1).text)
        assertEquals("7", typed("07", 0).text)
        // One point only, no more decimals than allowed, no point without decimals.
        assertEquals("37.5", typed("37.5.2", 1).text)
        assertEquals("120", typed("12.0", 0).text)
        assertEquals("12", typed("123<", 0).text)
        assertNull(typed("", 0).value)
        assertNull(typed("0", 0).value)
    }

    @Test
    fun `out of range keeps SET off`() {
        assertFalse(typed("44", 1, min = 34.0, max = 43.0).inRange)
        assertTrue(typed("38.2", 1, min = 34.0, max = 43.0).inRange)
        assertFalse(typed("", 1, min = 34.0, max = 43.0).inRange)
    }

    @Test
    fun `typed values are stored in metric`() {
        val kg = quantity(EventType.WEIGHT, Settings())
        assertEquals("kg", kg.unit)
        assertEquals(5240, kg.set(Details.EMPTY, kg.fromShown(5.24)).grams)
        val lb = quantity(EventType.WEIGHT, Settings(weight = WeightUnit.LB.key))
        assertEquals("lb", lb.unit)
        // 11.6 lb = 5262 g.
        assertEquals(5262, lb.set(Details.EMPTY, lb.fromShown(11.6)).grams)
        near(0.5 / 0.45359237, lb.shownMin)

        val oz = quantity(EventType.BOTTLE, Settings(volume = VolumeUnit.OZ.key))
        assertEquals(118, oz.set(Details.EMPTY, oz.fromShown(4.0)).ml)
        val ml = quantity(EventType.BOTTLE, Settings())
        assertEquals(0, ml.fractionDigits)
        assertEquals(150, ml.set(Details.EMPTY, ml.fromShown(150.0)).ml)

        val f = quantity(EventType.TEMPERATURE, Settings(temperature = TemperatureUnit.FAHRENHEIT.key))
        assertEquals(38.0, f.set(Details.EMPTY, f.fromShown(100.4)).celsius)
        near(93.2, f.shownMin)
        near(109.4, f.shownMax)
    }

    @Test
    fun `placeholder shows the current value as typed`() {
        val kg = quantity(EventType.WEIGHT, Settings())
        assertEquals("5.24", NumberEntry.show(kg.toShown(5240.0), kg.fractionDigits))
        assertEquals("120", NumberEntry.show(120.0, 0))
        assertEquals("37", NumberEntry.show(37.0, 1))
    }

    @Test
    fun `Welcome shows once, and not on installs already set up`() {
        assertTrue(Settings().needsOnboarding)
        assertFalse(Settings(onboarded = true).needsOnboarding)
        assertFalse(Settings(name = "Lea").needsOnboarding)
        assertFalse(Settings(birthDate = "2026-10-02").needsOnboarding)
    }
}
