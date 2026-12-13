package com.gauthierhien.babylog.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.gauthierhien.babylog.Babylog
import com.gauthierhien.babylog.logic.Field
import com.gauthierhien.babylog.logic.Fields
import com.gauthierhien.babylog.logic.NumberEntry
import com.gauthierhien.babylog.logic.Format
import com.gauthierhien.babylog.model.EventType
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
import java.time.YearMonth
import java.time.ZonedDateTime
import kotlin.math.roundToInt

class LogViewModel(val app: Babylog) : LightViewModel<String?>()

/**
 * The 12 entry types, each with the time since the last one (spec 3.1, rule 10). Returns the id
 * of the entry whose sheet the timeline should open next, or null to just go back.
 */
class LogScreen(sealedActivity: SealedLightActivity) : LightScreen<String?, LogViewModel>(sealedActivity) {

    override val viewModelClass = LogViewModel::class.java
    override fun createViewModel() = LogViewModel(Babylog.get(lightContext.fileShare))

    private val actions get() = viewModel.app.actions

    private fun pick(type: EventType) {
        val now = ZonedDateTime.now()
        when {
            type == EventType.NOTE -> editText(title = "Note", text = "") { result ->
                if (result is LightTextEditResult.Submitted) actions.logNote(result.text, ZonedDateTime.now())
                goBack(null)
            }
            // The weight is typed first; its sheet then opens to set the time of a weigh-in at the doctor's.
            type == EventType.WEIGHT -> {
                val field = Fields.of(EventType.WEIGHT, actions.settings()).filterIsInstance<Field.Quantity>().first()
                val latest = actions.last(EventType.WEIGHT, now)?.details?.grams
                val placeholder = latest?.let { NumberEntry.show(field.toShown(it.toDouble()), field.fractionDigits) }
                navigateTo({ NumberPadScreen(it, field.label, field.unit, placeholder, field.fractionDigits, field.shownMin, field.shownMax) }) { typed ->
                    goBack(typed?.let { actions.logWeight(field.fromShown(it).roundToInt(), ZonedDateTime.now()).id })
                }
            }
            // Already running: open it rather than starting a second one (rule 1).
            type.hasDuration && actions.ongoing(type) != null -> goBack(actions.ongoing(type)!!.id)
            // Starts now; the timeline shows it at the top with STOP.
            type.hasDuration -> {
                actions.log(type, now)
                goBack(null)
            }
            // Logged now with the last details, then its sheet opens to adjust them.
            else -> goBack(actions.log(type, now).id)
        }
    }

    @Composable
    override fun Content() {
        // Recomposes when entries change, so the "ago" lines stay right.
        viewModel.app.repo.events.collectAsState().value
        val now = rememberMinuteClock()
        LaunchedEffect(Unit) {
            val m = YearMonth.from(now)
            viewModel.app.repo.ensureLoaded(m, m.minusMonths(1))
        }

        BabylogScaffold {
            LightTopBar(center = LightTopBarCenter.Text("Log"))
            BabylogScrollView(Modifier.weight(1f)) {
                EventType.entries.forEach { type ->
                    val running = type.hasDuration && actions.ongoing(type) != null
                    val hint = if (running) "in progress" else actions.since(type, now)?.let(Format::ago)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .lightClickable { pick(type) }
                            .padding(vertical = 0.45f.gridUnitsAsDp()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(1f.gridUnitsAsDp()),
                    ) {
                        LightText(text = type.label, variant = LightTextVariant.Heading, maxLines = 1, modifier = Modifier.weight(1f))
                        if (hint != null) LightText(text = hint, variant = LightTextVariant.Fine, lighten = true, maxLines = 1)
                    }
                }
            }
            LightBottomBar(
                items = listOf(LightBarButton.LightIcon(icon = LightIcons.CLOSE, contentDescription = "Close", onClick = { goBack(null) })),
            )
        }
    }
}
