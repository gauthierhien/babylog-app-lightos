package com.gauthierhien.babylog.logic

import java.util.Locale

/**
 * Digits typed on the number pad (adapted from AmountEntry in the Subscriptions tool): at most
 * one decimal point, no more decimals than [fractionDigits], at most 5 digits before the point.
 * [value] is in the unit shown on the pad; [inRange] says whether SET can accept it.
 */
data class NumberEntry(val text: String = "", val fractionDigits: Int = 0, val min: Double = 0.0, val max: Double = Double.MAX_VALUE) {
    fun type(key: Char): NumberEntry {
        val point = text.indexOf('.')
        return when {
            key == '.' -> when {
                fractionDigits == 0 || point >= 0 -> this
                text.isEmpty() -> copy(text = "0.")
                else -> copy(text = "$text.")
            }
            !key.isDigit() -> this
            point >= 0 && text.length - point - 1 >= fractionDigits -> this
            point < 0 && text.length >= 5 -> this
            text == "0" -> copy(text = key.toString())
            else -> copy(text = text + key)
        }
    }

    fun erase() = copy(text = text.dropLast(1))

    val value: Double? get() = text.toDoubleOrNull()?.takeIf { it > 0 }

    val inRange: Boolean get() = value?.let { it in min..max } == true

    companion object {
        /** A value as the pad would show it: "37.5", "120", "5.24". Trailing zeros dropped. */
        fun show(v: Double, fractionDigits: Int): String =
            "%.${fractionDigits}f".format(Locale.US, v).let { if ('.' in it) it.trimEnd('0').trimEnd('.') else it }
    }
}
