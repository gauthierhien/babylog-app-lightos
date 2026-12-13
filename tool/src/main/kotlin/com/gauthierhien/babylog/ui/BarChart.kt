package com.gauthierhien.babylog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import com.gauthierhien.babylog.logic.Chart
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil

/**
 * One bar per day, no frame (spec 4, Trends). Grey levels only: the first part of a bar is
 * filled, a second stacked part is outlined, today's bar is lighter (it is not in the average),
 * and the average is a dotted line that shows on bars and on the background alike.
 */
@Composable
fun BarChart(chart: Chart, modifier: Modifier = Modifier) {
    val content = LightThemeTokens.colors.content
    val background = LightThemeTokens.colors.background
    val top = scaleTop(maxOf(chart.bars.maxOfOrNull { it.total } ?: 0.0, chart.average ?: 0.0) * chart.scale) / chart.scale
    Column(modifier.fillMaxWidth()) {
        LightText(text = chart.title, variant = LightTextVariant.Fine, lighten = true)
        Box(Modifier.fillMaxWidth().padding(top = 0.4f.gridUnitsAsDp())) {
            LightText(text = chart.axis(top), variant = LightTextVariant.Superfine, lighten = true)
        }
        Canvas(Modifier.fillMaxWidth().height(CHART_HEIGHT_UNITS.gridUnitsAsDp()).padding(top = 0.3f.gridUnitsAsDp())) {
            val n = chart.bars.size.coerceAtLeast(1)
            val slot = size.width / n
            val barWidth = slot * if (n > 10) 0.7f else 0.55f
            val stroke = (barWidth / 8f).coerceIn(2f, 5f)
            fun y(v: Double) = (size.height - v / top * size.height).toFloat()

            chart.bars.forEachIndexed { i, bar ->
                val left = i * slot + (slot - barWidth) / 2
                var base = 0.0
                bar.parts.forEachIndexed { p, value ->
                    if (value <= 0) return@forEachIndexed
                    val yTop = y(base + value)
                    val yBottom = y(base)
                    val color = if (bar.isToday) content.copy(alpha = 0.45f) else content
                    if (p == 0) {
                        drawRect(color, Offset(left, yTop), Size(barWidth, yBottom - yTop))
                    } else {
                        val inset = stroke / 2
                        drawRect(
                            color,
                            Offset(left + inset, yTop + inset),
                            Size(barWidth - stroke, (yBottom - yTop - stroke).coerceAtLeast(0f)),
                            style = Stroke(stroke),
                        )
                    }
                    base += value
                }
            }
            // Baseline, so empty days still read as days.
            drawLine(content.copy(alpha = 0.45f), Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 2f)

            chart.average?.takeIf { it > 0 }?.let { avg ->
                val ay = y(avg)
                val dash = 14f
                drawLine(background, Offset(0f, ay), Offset(size.width, ay), strokeWidth = 4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash), dash))
                drawLine(content, Offset(0f, ay), Offset(size.width, ay), strokeWidth = 4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash), 0f))
            }
        }
        DayLabels(chart)
        val legend = if (chart.legend.size >= 2) "Filled: ${chart.legend[0].lowercase()} · Outlined: ${chart.legend[1].lowercase()} · Dotted: average"
        else "Dotted line: average"
        LightText(text = legend, variant = LightTextVariant.Superfine, lighten = true, modifier = Modifier.padding(top = 0.4f.gridUnitsAsDp()))
    }
}

/** Weekday initials under a week; first day and "Today" under a month. */
@Composable
private fun DayLabels(chart: Chart) {
    val bars = chart.bars
    if (bars.isEmpty()) return
    if (bars.size <= 10) {
        Row(Modifier.fillMaxWidth().padding(top = 0.2f.gridUnitsAsDp())) {
            bars.forEach { bar ->
                LightText(
                    text = bar.date.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, Locale.US),
                    variant = LightTextVariant.Fine,
                    align = TextAlign.Center,
                    underline = bar.isToday,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    } else {
        Row(Modifier.fillMaxWidth().padding(top = 0.2f.gridUnitsAsDp()), horizontalArrangement = Arrangement.SpaceBetween) {
            LightText(text = MONTH_DAY.format(bars.first().date), variant = LightTextVariant.Fine)
            LightText(text = "Today", variant = LightTextVariant.Fine, underline = true)
        }
    }
}

/** A round top for the scale: 1, 2 or 5 times a power of ten, at least the largest value. */
internal fun scaleTop(max: Double): Double {
    if (max <= 0) return 1.0
    var magnitude = 1.0
    while (magnitude * 10 <= max) magnitude *= 10
    while (magnitude > max) magnitude /= 10
    val steps = listOf(1.0, 1.5, 2.0, 2.5, 3.0, 4.0, 5.0, 6.0, 8.0, 10.0)
    return steps.map { it * magnitude }.first { it >= max }.let { if (it < 1 && max >= 1) ceil(max) else it }
}

private const val CHART_HEIGHT_UNITS = 7f
private val MONTH_DAY = DateTimeFormatter.ofPattern("MMM d", Locale.US)
