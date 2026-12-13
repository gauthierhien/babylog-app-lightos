package com.gauthierhien.babylog.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import com.gauthierhien.babylog.logic.NumberEntry
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightIcon
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Month grid laid out like the LightOS Calendar tool: weeks start on Sunday, blanks before the 1st. */
object MonthGrid {
    val weekdayInitials = listOf("S", "M", "T", "W", "T", "F", "S")

    fun weeks(month: YearMonth): List<List<LocalDate?>> {
        val first = month.atDay(1)
        val leading = first.dayOfWeek.value % 7 // Sunday = 0
        val cells = List(leading) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
        return cells.chunked(7).map { week -> week + List(7 - week.size) { null } }
    }
}

/**
 * Digits typed on the Calendar-style keypad. Like Calendar, digits come in from the right
 * (":1", ":12", "1:25", "12:56") and the time is valid from three digits on.
 */
data class TimeEntry(val digits: String = "") {
    val time: LocalTime?
        get() {
            if (digits.length < 3) return null
            val h = digits.dropLast(2).toInt()
            val m = digits.takeLast(2).toInt()
            return if (h < 24 && m < 60) LocalTime.of(h, m) else null
        }

    fun type(d: Int): TimeEntry =
        if (digits.length >= 4 || d !in 0..9) this else copy(digits = digits + d)

    fun erase() = copy(digits = digits.dropLast(1))

    fun display(): String = if (digits.length <= 2) ":$digits" else "${digits.dropLast(2)}:${digits.takeLast(2)}"
}

class DatePickerViewModel(selected: LocalDate) : LightViewModel<LocalDate?>() {
    val selected = selected
    private val _month = MutableStateFlow(YearMonth.from(selected))
    val month = _month.asStateFlow()
    fun shift(by: Long) {
        _month.value = _month.value.plusMonths(by)
    }
}

/** Full-screen month grid. Returns the tapped day, or null when closed. */
class DatePickerScreen(sealedActivity: SealedLightActivity, private val initial: LocalDate) :
    LightScreen<LocalDate?, DatePickerViewModel>(sealedActivity) {

    override val viewModelClass = DatePickerViewModel::class.java
    override fun createViewModel() = DatePickerViewModel(initial)

    @Composable
    override fun Content() {
        val month by viewModel.month.collectAsState()
        val today = LocalDate.now()
        BabylogScaffold {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 0.5f.gridUnitsAsDp(), vertical = 0.5f.gridUnitsAsDp()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LightIcon(
                    icon = LightIcons.BACK,
                    contentDescription = "Previous month",
                    modifier = Modifier.lightClickable { viewModel.shift(-1) },
                )
                LightText(
                    text = month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)),
                    variant = LightTextVariant.Detail,
                    align = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                LightIcon(
                    icon = LightIcons.BACK,
                    contentDescription = "Next month",
                    modifier = Modifier
                        .graphicsLayer { scaleX = -1f }
                        .lightClickable { viewModel.shift(1) },
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 0.75f.gridUnitsAsDp(), vertical = 1f.gridUnitsAsDp()),
                verticalArrangement = Arrangement.spacedBy(1f.gridUnitsAsDp()),
            ) {
                Row(Modifier.fillMaxWidth()) {
                    MonthGrid.weekdayInitials.forEach {
                        LightText(text = it, variant = LightTextVariant.Copy, align = TextAlign.Center, modifier = Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(0.2f.gridUnitsAsDp()))
                MonthGrid.weeks(month).forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                if (day != null) {
                                    LightText(
                                        text = day.dayOfMonth.toString(),
                                        variant = LightTextVariant.Copy,
                                        align = TextAlign.Center,
                                        // Calendar underlines today; here the underline marks the chosen day.
                                        underline = day == viewModel.selected,
                                        // No entry can be in the future: later days are greyed and inert.
                                        lighten = day.isAfter(today),
                                        modifier = if (day.isAfter(today)) Modifier else Modifier.lightClickable { goBack(day) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            LightBottomBar(
                items = listOf(LightBarButton.LightIcon(icon = LightIcons.CLOSE, contentDescription = "Close", onClick = { goBack(null) })),
            )
        }
    }
}

class TimePickerViewModel : LightViewModel<LocalTime?>() {
    private val _entry = MutableStateFlow(TimeEntry())
    val entry = _entry.asStateFlow()
    fun type(d: Int) {
        _entry.value = _entry.value.type(d)
    }
    fun erase() {
        _entry.value = _entry.value.erase()
    }
}

/**
 * Keypad modelled on the Calendar "Start Time" screen. The time is returned as soon as four
 * digits are in; the cross erases a digit, or closes when nothing is typed.
 */
class TimePickerScreen(sealedActivity: SealedLightActivity, private val title: String) :
    LightScreen<LocalTime?, TimePickerViewModel>(sealedActivity) {

    override val viewModelClass = TimePickerViewModel::class.java
    override fun createViewModel() = TimePickerViewModel()

    @Composable
    override fun Content() {
        val entry by viewModel.entry.collectAsState()

        BabylogScaffold {
            LightTopBar(center = LightTopBarCenter.Text(title))
            LightText(
                text = entry.display(),
                variant = LightTextVariant.Title,
                align = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.fillMaxWidth(),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 3f.gridUnitsAsDp(), vertical = 0.5f.gridUnitsAsDp()),
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9), listOf(SAVE, 0, ERASE)).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { key -> Key(key, entry) }
                    }
                }
            }
        }
    }

    @Composable
    private fun androidx.compose.foundation.layout.RowScope.Key(key: Int, entry: TimeEntry) {
        val time = entry.time
        val onClick: (() -> Unit)? = when {
            key == SAVE -> time?.let { { goBack(it) } }
            key == ERASE -> if (entry.digits.isEmpty()) ({ goBack(null) }) else ({ viewModel.erase() })
            else -> ({ viewModel.type(key) })
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .then(if (onClick != null) Modifier.lightClickable(onClick = onClick) else Modifier)
                .padding(vertical = 0.5f.gridUnitsAsDp()),
            contentAlignment = Alignment.Center,
        ) {
            when (key) {
                SAVE -> if (time != null) LightText(text = "SET", variant = LightTextVariant.Button, align = TextAlign.Center)
                ERASE -> LightIcon(
                    icon = if (entry.digits.isEmpty()) LightIcons.CLOSE else LightIcons.BACK,
                    contentDescription = if (entry.digits.isEmpty()) "Close" else "Erase",
                )
                else -> LightText(text = key.toString(), variant = LightTextVariant.Heading, align = TextAlign.Center)
            }
        }
    }

    private companion object {
        const val SAVE = -2
        const val ERASE = -1
    }
}


class NumberPadViewModel(initial: NumberEntry) : LightViewModel<Double?>() {
    private val _entry = MutableStateFlow(initial)
    val entry = _entry.asStateFlow()
    fun type(key: Char) {
        _entry.value = _entry.value.type(key)
    }
    fun erase() {
        _entry.value = _entry.value.erase()
    }
}

/**
 * Number pad for a quantity, copied from the amount screen of the Subscriptions tool: big
 * number, unit in grey below, 1 to 9, point, 0 and erase, CLOSE and SET in the bar. It starts
 * empty with the current value as a grey placeholder; SET stays off until the value is in
 * range. Returns the value in [unit], or null when closed.
 */
class NumberPadScreen(
    sealedActivity: SealedLightActivity,
    private val title: String,
    private val unit: String,
    private val placeholder: String?,
    private val fractionDigits: Int,
    private val min: Double,
    private val max: Double,
) : LightScreen<Double?, NumberPadViewModel>(sealedActivity) {

    override val viewModelClass = NumberPadViewModel::class.java
    override fun createViewModel() = NumberPadViewModel(NumberEntry(fractionDigits = fractionDigits, min = min, max = max))

    @Composable
    override fun Content() {
        val entry by viewModel.entry.collectAsState()
        val outOfRange = entry.text.isNotEmpty() && !entry.inRange
        BabylogScaffold {
            LightTopBar(center = LightTopBarCenter.Text(title))
            LightText(
                text = entry.text.ifEmpty { placeholder ?: "0" },
                variant = LightTextVariant.Title,
                align = TextAlign.Center,
                lighten = entry.text.isEmpty(),
                maxLines = 1,
                modifier = Modifier.fillMaxWidth(),
            )
            LightText(
                text = if (outOfRange) "${NumberEntry.show(min, fractionDigits)} to ${NumberEntry.show(max, fractionDigits)} $unit" else unit,
                variant = LightTextVariant.Fine,
                align = TextAlign.Center,
                lighten = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 3f.gridUnitsAsDp(), vertical = 0.5f.gridUnitsAsDp()),
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                listOf("123", "456", "789", ".0<").forEach { row ->
                    Row(Modifier.fillMaxWidth()) { row.forEach { key -> PadKey(key) } }
                }
            }
            LightBottomBar(
                items = listOf(
                    LightBarButton.LightIcon(icon = LightIcons.CLOSE, contentDescription = "Close", onClick = { goBack(null) }),
                    null,
                    LightBarButton.Text(text = "SET", enabled = entry.inRange, onClick = { if (entry.inRange) goBack(entry.value) }),
                ),
            )
        }
    }

    @Composable
    private fun androidx.compose.foundation.layout.RowScope.PadKey(key: Char) {
        val shown = key != '.' || fractionDigits > 0
        Box(
            modifier = Modifier
                .weight(1f)
                .then(
                    when {
                        !shown -> Modifier
                        key == '<' -> Modifier.lightClickable { viewModel.erase() }
                        else -> Modifier.lightClickable { viewModel.type(key) }
                    },
                )
                .padding(vertical = 0.5f.gridUnitsAsDp()),
            contentAlignment = Alignment.Center,
        ) {
            when {
                !shown -> Unit
                key == '<' -> LightIcon(icon = LightIcons.BACK, contentDescription = "Erase")
                else -> LightText(text = key.toString(), variant = LightTextVariant.Heading, align = TextAlign.Center)
            }
        }
    }
}
