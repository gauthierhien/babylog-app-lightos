package com.gauthierhien.babylog.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.gauthierhien.babylog.Babylog
import com.gauthierhien.babylog.logic.Draft
import com.gauthierhien.babylog.logic.Field
import com.gauthierhien.babylog.logic.Fields
import com.gauthierhien.babylog.logic.Format
import com.gauthierhien.babylog.logic.Option
import com.gauthierhien.babylog.model.EventType
import com.gauthierhien.babylog.model.Settings
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextField
import com.thelightphone.sdk.ui.LightTextFieldUnderlineStyle
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

private val FULL_UNDERLINE = LightTextFieldUnderlineStyle(widthFraction = 1f)
private const val TYPE_NEW = "\u0001new"

class EntryViewModel(val app: Babylog, id: String) : LightViewModel<Unit>() {
    private val _draft = MutableStateFlow(app.repo.find(id)?.let { Draft.of(it, ZoneId.systemDefault()) })
    val draft = _draft.asStateFlow()

    fun update(transform: (Draft) -> Draft) {
        _draft.value = _draft.value?.let(transform)
    }
}

/**
 * The sheet of one entry (spec 3.3, 4): times, details and note, all editable after the fact.
 * Nothing is written until DONE (or STOP); DELETE asks on a screen of its own.
 */
class EntryScreen(sealedActivity: SealedLightActivity, private val id: String) :
    LightScreen<Unit, EntryViewModel>(sealedActivity) {

    override val viewModelClass = EntryViewModel::class.java
    override fun createViewModel() = EntryViewModel(Babylog.get(lightContext.fileShare), id)

    private val actions get() = viewModel.app.actions

    @Composable
    override fun Content() {
        val draft by viewModel.draft.collectAsState()
        val settings by viewModel.app.repo.settings.collectAsState()
        val now = rememberMinuteClock()
        val d = draft

        BabylogScaffold {
            if (d == null) {
                LightTopBar(center = LightTopBarCenter.Text("Entry"))
                LightText(text = "This entry no longer exists.", variant = LightTextVariant.Copy, modifier = Modifier.padding(1f.gridUnitsAsDp()))
                return@BabylogScaffold
            }
            val type = d.type
            val problem = d.problem(now)

            LightTopBar(center = LightTopBarCenter.Text(type?.label ?: d.original.type))

            BabylogScrollView(Modifier.weight(1f)) {
                Column(verticalArrangement = Arrangement.spacedBy(0.4f.gridUnitsAsDp())) {
                    if (type == EventType.NOTE) NoteField(d, primary = true)
                    TimeFields(d, now)
                    if (type == EventType.BREASTFEEDING) {
                        Fields.sides(d.toEvent(), now.toOffsetDateTime())?.let { ValueField("Sides", it, onClick = null) }
                    }
                    if (type != null) Fields.of(type, settings).forEach { DetailField(it, d, settings) }
                    if (type != EventType.NOTE) NoteField(d, primary = false)
                    if (problem != null) {
                        LightText(
                            text = problem,
                            variant = LightTextVariant.Copy,
                            align = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 1f.gridUnitsAsDp()),
                        )
                    }
                }
            }

            LightBottomBar(
                items = listOf(
                    LightBarButton.Text(text = "DELETE", onClick = { confirmDelete(d) }),
                    if (d.isOngoing) LightBarButton.Text(text = "STOP", onClick = { stop(d) }) else null,
                    LightBarButton.Text(text = "DONE", enabled = problem == null, onClick = { done(d) }),
                ),
            )
        }
    }

    private fun done(d: Draft) {
        val now = ZonedDateTime.now()
        if (d.problem(now) != null) return
        actions.save(d.toEvent(), now)
        goBack()
    }

    private fun stop(d: Draft) {
        val now = ZonedDateTime.now()
        val ended = d.ended(now)
        if (ended.problem(now) != null) return
        actions.save(ended.toEvent(), now)
        goBack()
    }

    private fun confirmDelete(d: Draft) {
        val noun = d.type?.noun ?: "entry"
        navigateTo({ DeleteScreen(it, "Delete this $noun?") }) { yes ->
            if (yes == true) {
                actions.delete(d.original)
                goBack()
            }
        }
    }

    @Composable
    private fun TimeFields(d: Draft, now: ZonedDateTime) {
        val today = now.toLocalDate()
        val hasEnd = d.type?.hasDuration == true
        ValueField(if (hasEnd) "Start" else "Time", Format.time(d.start)) {
            navigateTo({ TimePickerScreen(it, if (hasEnd) "Start" else "Time") }) { t ->
                if (t != null) viewModel.update { it.withStartTime(t, ZonedDateTime.now()) }
            }
        }
        ValueField("Day", Format.dayOf(d.start, today)) {
            navigateTo({ DatePickerScreen(it, d.start.toLocalDate()) }) { date ->
                if (date != null) viewModel.update { it.withStartDate(date) }
            }
        }
        if (hasEnd) {
            val end = d.end
            val value = when {
                end == null -> "Now"
                end.toLocalDate() != d.start.toLocalDate() -> "${Format.time(end)} ${Format.dayOf(end, today)}"
                else -> Format.time(end)
            }
            ValueField("End", value) {
                navigateTo({ TimePickerScreen(it, "End") }) { t ->
                    if (t != null) viewModel.update { it.withEndTime(t) }
                }
            }
            if (end != null) ValueField("Duration", Format.duration(java.time.Duration.between(d.start, end)), onClick = null)
        }
    }

    @Composable
    private fun DetailField(field: Field, d: Draft, settings: Settings) {
        when (field) {
            is Field.Choice -> ValueField(field.label, Fields.label(field.options, field.get(d.details)) ?: "") {
                navigateTo({ ChoiceScreen(it, field.label, field.options, field.get(d.details)) }) { picked ->
                    if (picked != null) viewModel.update { it.copy(details = field.set(it.details, picked.key)) }
                }
            }
            is Field.Quantity -> QuantityField(field, d)
            is Field.Text -> ValueField(field.label, field.get(d.details).orEmpty()) {
                val recent = field.suggestions(settings)
                if (recent.isEmpty()) typeText(field, d)
                else {
                    val options = recent.map { Option(it, it) } + Option(TYPE_NEW, "Type…")
                    navigateTo({ ChoiceScreen(it, field.label, options, field.get(d.details)) }) { picked ->
                        when {
                            picked == null -> Unit
                            picked.key == TYPE_NEW -> typeText(field, d)
                            else -> viewModel.update { it.copy(details = field.set(it.details, picked.key)) }
                        }
                    }
                }
            }
        }
    }

    private fun typeText(field: Field.Text, d: Draft) {
        editText(title = field.label, text = field.get(d.details).orEmpty(), singleLine = true) { result ->
            if (result is LightTextEditResult.Submitted) {
                viewModel.update { it.copy(details = field.set(it.details, result.text.trim().ifEmpty { null })) }
            }
        }
    }

    @Composable
    private fun NoteField(d: Draft, primary: Boolean) {
        ValueField(if (primary) "Text" else "Note", d.note) {
            editText(title = "Note", text = d.note) { result ->
                if (result is LightTextEditResult.Submitted) viewModel.update { it.copy(note = result.text) }
            }
        }
    }

    /** "-" and "+" around the value; the first tap on an empty value sets a usual one. */
    @Composable
    private fun QuantityField(field: Field.Quantity, d: Draft) {
        val value = field.get(d.details)
        fun change(by: Double) = viewModel.update {
            val current = field.get(it.details)
            val next = if (current == null) field.start else (current + by).coerceIn(field.min, field.max)
            it.copy(details = field.set(it.details, next))
        }
        Column(Modifier.fillMaxWidth()) {
            LightText(text = "${field.label}:", variant = LightTextVariant.Detail, modifier = Modifier.padding(top = 1f.gridUnitsAsDp()))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                LightText(
                    text = "–",
                    variant = LightTextVariant.Heading,
                    align = TextAlign.Center,
                    modifier = Modifier.weight(1f).lightClickable { change(-field.step) }.padding(vertical = 0.4f.gridUnitsAsDp()),
                )
                LightText(
                    text = value?.let(field.display) ?: "Not set",
                    variant = LightTextVariant.Heading,
                    align = TextAlign.Center,
                    lighten = value == null,
                    modifier = Modifier.weight(2f),
                )
                LightText(
                    text = "+",
                    variant = LightTextVariant.Heading,
                    align = TextAlign.Center,
                    modifier = Modifier.weight(1f).lightClickable { change(field.step) }.padding(vertical = 0.4f.gridUnitsAsDp()),
                )
            }
        }
    }

    @Composable
    private fun ValueField(label: String, value: String, onClick: (() -> Unit)?) {
        LightTextField(
            label = "$label:",
            value = value,
            placeholder = "",
            underlineStyleOverrides = FULL_UNDERLINE,
            onClick = onClick ?: {},
        )
    }
}
