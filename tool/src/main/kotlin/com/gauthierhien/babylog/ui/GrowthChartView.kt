package com.gauthierhien.babylog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.gauthierhien.babylog.logic.Format
import com.gauthierhien.babylog.logic.GrowthChart
import com.gauthierhien.babylog.model.WeightUnit
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Weight by age since birth, over the WHO percentiles: the median as a thin line, the 3rd, 15th,
 * 85th and 97th as dashes, and the weigh-ins as a thick line with dots. Grey levels only, no frame.
 */
@Composable
fun GrowthChartView(chart: GrowthChart, unit: WeightUnit, modifier: Modifier = Modifier) {
    val content = LightThemeTokens.colors.content
    val background = LightThemeTokens.colors.background
    val allKg = chart.curves.values.flatten().map { it.second } + chart.points.map { it.kg }
    // Round the scale in the unit shown, so "18 lb" at the top really is 18 lb.
    val perKg = if (unit == WeightUnit.LB) 1000 / Format.G_PER_OZ / 16 else 1.0
    val lo = (floor(allKg.min() * perKg) / perKg).coerceAtLeast(0.0)
    val hi = ceil(allKg.max() * perKg) / perKg
    Column(modifier.fillMaxWidth()) {
        LightText(text = "Weight by age, WHO percentiles (${chart.sex.label.lowercase()}s)", variant = LightTextVariant.Fine, lighten = true)
        LightText(text = Format.weightAxis(hi, unit), variant = LightTextVariant.Superfine, lighten = true, modifier = Modifier.padding(top = 0.4f.gridUnitsAsDp()))
        Canvas(Modifier.fillMaxWidth().height(CHART_HEIGHT_UNITS.gridUnitsAsDp()).padding(vertical = 0.3f.gridUnitsAsDp())) {
            fun x(age: Int) = age.toFloat() / chart.maxAgeDays * size.width
            fun y(kg: Double) = (size.height - (kg - lo) / (hi - lo) * size.height).toFloat()
            chart.curves.forEach { (p, curve) ->
                val path = Path()
                curve.forEachIndexed { i, (age, kg) -> if (i == 0) path.moveTo(x(age), y(kg)) else path.lineTo(x(age), y(kg)) }
                val median = p == 50
                drawPath(
                    path,
                    content.copy(alpha = if (median) 0.7f else 0.45f),
                    style = Stroke(
                        width = if (median) 3f else 2f,
                        pathEffect = if (median) null else PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
                    ),
                )
            }
            drawLine(content.copy(alpha = 0.45f), Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 2f)
            val line = Path()
            chart.points.forEachIndexed { i, w -> if (i == 0) line.moveTo(x(w.ageDays), y(w.kg)) else line.lineTo(x(w.ageDays), y(w.kg)) }
            if (chart.points.size > 1) drawPath(line, content, style = Stroke(6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            chart.points.forEach { w ->
                val c = Offset(x(w.ageDays), y(w.kg))
                drawCircle(background, 13f, c)
                drawCircle(content, 9f, c)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            LightText(text = Format.weightAxis(lo, unit), variant = LightTextVariant.Superfine, lighten = true)
        }
        Row(Modifier.fillMaxWidth().padding(top = 0.2f.gridUnitsAsDp()), horizontalArrangement = Arrangement.SpaceBetween) {
            LightText(text = "Birth", variant = LightTextVariant.Fine)
            LightText(text = "${Math.round(chart.maxAgeDays / 30.4375)} months", variant = LightTextVariant.Fine)
        }
        LightText(
            text = "Dots: weigh-ins · Thin line: median · Dashes: 3rd, 15th, 85th, 97th",
            variant = LightTextVariant.Superfine,
            lighten = true,
            modifier = Modifier.padding(top = 0.4f.gridUnitsAsDp()),
        )
    }
}

private const val CHART_HEIGHT_UNITS = 9f
