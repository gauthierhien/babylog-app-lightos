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
import com.gauthierhien.babylog.logic.NumberEntry
import com.gauthierhien.babylog.logic.Option
import com.gauthierhien.babylog.model.EventType
import com.gauthierhien.babylog.model.Settings
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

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
 * Nothing is written until SAVE (or Stop now); the close icon drops the edits. DELETE asks on a screen of its own.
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
                    // Like Calendar's Edit Event: close drops the edits not saved yet.
                    LightBarButton.LightIcon(icon = LightIcons.CLOSE, contentDescription = "Cancel", onClick = { goBack() }),
                    LightBarButton.Text(text = "SAVE", enabled = problem == null, onClick = { save(d) }),
                ),
            )
        }
    }

    private fun save(d: Draft) {
        val now = ZonedDateTime.now()
        if (d.problem(now) != null) return
        actions.save(d.toEvent(), now)
        goBack()
    }

    /** Saves the edits, then ends it now like STOP in the timeline header (even in its first minute). */
    private fun stop(d: Draft) {
        val now = ZonedDateTime.now()
        if (d.problem(now) != null) return
        val edited = d.toEvent()
        actions.save(edited, now)
        actions.stop(edited, now)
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
            if (end == null && d.isOngoing) {
                // Ends it now and saves, like STOP in the timeline header.
                LightText(
                    text = "Stop now",
                    variant = LightTextVariant.Copy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .lightClickable { stop(d) }
                        .padding(vertical = 0.6f.gridUnitsAsDp()),
                )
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
            is Field.Quantity -> {
                val value = field.get(d.details)
                ValueField(field.label, value?.let(field.display).orEmpty()) {
                    val placeholder = value?.let { NumberEntry.show(field.toShown(it), field.fractionDigits) }
                    navigateTo({ NumberPadScreen(it, field.label, field.unit, placeholder, field.fractionDigits, field.shownMin, field.shownMax) }) { typed ->
                        if (typed != null) viewModel.update { it.copy(details = field.set(it.details, field.fromShown(typed))) }
                    }
                }
            }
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
}
