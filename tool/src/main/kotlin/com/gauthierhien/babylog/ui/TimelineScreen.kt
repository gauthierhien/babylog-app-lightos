package com.gauthierhien.babylog.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.gauthierhien.babylog.Babylog
import com.gauthierhien.babylog.logic.Fields
import com.gauthierhien.babylog.logic.Format
import com.gauthierhien.babylog.logic.Status
import com.gauthierhien.babylog.logic.Timeline
import com.gauthierhien.babylog.logic.TimelineItem
import com.gauthierhien.babylog.model.Event
import com.gauthierhien.babylog.model.EventType
import com.gauthierhien.babylog.model.Settings
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class TimelineViewModel(val app: Babylog) : LightViewModel<Unit>() {
    private val _day = MutableStateFlow(LocalDate.now())
    val day = _day.asStateFlow()

    fun show(day: LocalDate) {
        _day.value = minOf(day, LocalDate.now())
    }
}

/** Main view: one day of entries, newest first (spec 4, Timeline). */
@InitialScreen
class TimelineScreen(sealedActivity: SealedLightActivity) :
    LightScreen<Unit, TimelineViewModel>(sealedActivity) {

    override val viewModelClass = TimelineViewModel::class.java
    override fun createViewModel() = TimelineViewModel(Babylog.get(lightContext.fileShare))

    private val actions get() = viewModel.app.actions

    private fun openEntry(id: String) {
        navigateTo({ EntryScreen(it, id) })
    }

    private fun openTrends() {
        navigateTo(::TrendsScreen)
    }

    private fun openLog() {
        navigateTo(::LogScreen) { id -> if (id != null) openEntry(id) }
    }

    @Composable
    override fun Content() {
        val day by viewModel.day.collectAsState()
        val events by viewModel.app.repo.events.collectAsState()
        val settings by viewModel.app.repo.settings.collectAsState()
        val now = rememberMinuteClock()
        val today = now.toLocalDate()
        val zone = ZoneId.systemDefault()

        LaunchedEffect(day) {
            val m = YearMonth.from(day)
            viewModel.app.repo.ensureLoaded(m, m.minusMonths(1), YearMonth.from(today))
        }

        val items = Timeline.day(events, day, zone, now)
        val ongoing = events.filter { it.isOngoing }.sortedByDescending { it.startTime }
        val latest = ongoing.firstOrNull()

        BabylogScaffold {
            LightTopBar(
                leftButton = LightBarButton.LightIcon(
                    icon = LightIcons.BACK,
                    contentDescription = "Previous day",
                    onClick = { viewModel.show(day.minusDays(1)) },
                ),
                center = LightTopBarCenter.Text(Format.day(day, today), onClick = { viewModel.show(today) }),
                rightButton = if (day < today) {
                    LightBarButton.LightIcon(
                        icon = LightIcons.ARROW_RIGHT,
                        contentDescription = "Next day",
                        onClick = { viewModel.show(day.plusDays(1)) },
                    )
                } else null,
            )

            if (day == today) StatusHeader(events, ongoing, now)

            BabylogScrollView(Modifier.weight(1f)) {
                if (items.isEmpty()) {
                    LightText(
                        text = if (day == today) "No entries today. Tap LOG to add one." else "No entries.",
                        variant = LightTextVariant.Copy,
                        lighten = true,
                        modifier = Modifier.padding(top = 1f.gridUnitsAsDp()),
                    )
                }
                items.forEach { item ->
                    when (item) {
                        is TimelineItem.Row -> EntryRow(item, settings, now)
                        is TimelineItem.Separator -> LightText(
                            text = item.text,
                            variant = LightTextVariant.Fine,
                            lighten = true,
                            align = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 0.3f.gridUnitsAsDp()),
                        )
                    }
                }
            }

            LightBottomBar(
                items = listOf(
                    latest?.let { e ->
                        LightBarButton.Text(text = "STOP", onClick = { actions.stop(e, ZonedDateTime.now()) })
                    },
                    LightBarButton.Text(text = "LOG", onClick = ::openLog),
                    // STATS keeps the right slot, except during a breastfeed that needs SWITCH there.
                    latest?.takeIf { it.kind == EventType.BREASTFEEDING }?.let { e ->
                        LightBarButton.Text(text = "SWITCH", onClick = { actions.switchSide(e, ZonedDateTime.now()) })
                    } ?: LightBarButton.Text(text = "STATS", onClick = ::openTrends),
                ),
            )
        }
    }

    /** "Asleep 25 min" or "Awake 1h10" (rule 9), then any entry in progress that is not sleep. */
    @Composable
    private fun StatusHeader(events: List<Event>, ongoing: List<Event>, now: ZonedDateTime) {
        val nowI = now.toInstant()
        val status = Timeline.status(events, nowI)
        val nap = ongoing.firstOrNull { it.kind == EventType.NAP }
        val text = when (status) {
            is Status.Asleep -> {
                val d = Duration.between(status.since, nowI)
                if (status.nap && d >= Duration.ofHours(6)) "Still napping? ${Format.duration(d)}" else "Asleep ${Format.duration(d)}"
            }
            is Status.Awake -> "Awake ${Format.duration(Duration.between(status.since, nowI))}"
            is Status.NightWaking -> "Night waking ${Format.duration(Duration.between(status.since, nowI))}"
            null -> null
        }
        val sleepEntry = nap ?: ongoing.firstOrNull { it.kind == EventType.NIGHT_WAKING }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 1.3f.gridUnitsAsDp(), vertical = 0.5f.gridUnitsAsDp()),
            verticalArrangement = Arrangement.spacedBy(0.3f.gridUnitsAsDp()),
        ) {
            if (text != null) {
                LightText(
                    text = text,
                    variant = LightTextVariant.Subtitle,
                    maxLines = 1,
                    modifier = if (sleepEntry != null) Modifier.lightClickable { openEntry(sleepEntry.id) } else Modifier,
                )
            }
            ongoing.filter { it.kind == EventType.BREASTFEEDING }.forEach { e ->
                val d = e.duration(now.toOffsetDateTime()) ?: Duration.ZERO
                val label = if (d >= Duration.ofMinutes(90)) "Still feeding? ${Format.duration(d)}"
                else listOfNotNull("Breastfeeding", e.side?.short, Format.duration(d)).joinToString(" · ")
                LightText(
                    text = label,
                    variant = LightTextVariant.Copy,
                    maxLines = 1,
                    modifier = Modifier.lightClickable { openEntry(e.id) },
                )
            }
        }
    }

    @Composable
    private fun EntryRow(row: TimelineItem.Row, settings: Settings, now: ZonedDateTime) {
        val e = row.event
        val zone = now.zone
        val start = e.startIn(zone)
        val end = e.endIn(zone)
        val type = e.kind
        val label = when {
            type == EventType.NOTE -> Format.firstLine(e.note).ifEmpty { "Note" }
            type != null -> type.label
            else -> e.type
        }
        val timing = when {
            type?.hasDuration != true -> null
            end == null -> "in progress"
            row.untilTomorrow -> "to ${Format.time(end)} tomorrow"
            else -> "to ${Format.time(end)}"
        }
        val summary = listOfNotNull(
            "from yesterday".takeIf { row.fromYesterday },
            timing,
            (if (type == EventType.NOTE) null else Fields.summary(e, settings, now.toOffsetDateTime())).takeUnless { it.isNullOrEmpty() },
        ).joinToString(" · ")
        val duration = e.duration(now.toOffsetDateTime())?.let(Format::duration)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .lightClickable { openEntry(e.id) }
                .padding(vertical = 0.5f.gridUnitsAsDp()),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(0.8f.gridUnitsAsDp()),
        ) {
            LightText(
                text = Format.time(start),
                variant = LightTextVariant.Copy,
                monospace = true,
                lighten = row.fromYesterday,
                modifier = Modifier.width(4.6f.gridUnitsAsDp()),
            )
            Column(Modifier.weight(1f)) {
                LightText(text = label, variant = LightTextVariant.Copy, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (summary.isNotEmpty()) {
                    LightText(text = summary, variant = LightTextVariant.Fine, lighten = true, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (duration != null) LightText(text = duration, variant = LightTextVariant.Copy, maxLines = 1)
        }
    }
}
