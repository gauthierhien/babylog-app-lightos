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

        // First launch: the Welcome screen asks for the baby's details (once).
        LaunchedEffect(Unit) {
            if (viewModel.app.repo.settings.value.needsOnboarding) navigateTo(::WelcomeScreen)
        }

        LaunchedEffect(day) {
            val m = YearMonth.from(day)
            viewModel.app.repo.ensureLoaded(m, m.minusMonths(1), YearMonth.from(today))
        }

        val items = Timeline.day(events, day, zone, now)
        val ongoing = events.filter { it.isOngoing }.sortedByDescending { it.startTime }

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

            // Swipe right for the day before, left for the day after (never past today).
            BabylogScrollView(Modifier.weight(1f).horizontalSwipe(onSwipeLeft = { viewModel.show(day.plusDays(1)) }, onSwipeRight = { viewModel.show(day.minusDays(1)) })) {
                if (items.isEmpty()) {
                    LightText(
                        text = if (day == today) "No entries today. Tap + to add one." else "No entries.",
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

            // Native icon, text, icon bar: Settings, STATS, add. STOP and SWITCH sit in the status header.
            LightBottomBar(
                items = listOf(
                    LightBarButton.LightIcon(icon = LightIcons.SETTINGS, contentDescription = "Settings", onClick = { navigateTo(::SettingsScreen) }),
                    LightBarButton.Text(text = "STATS", onClick = ::openTrends),
                    LightBarButton.LightIcon(icon = LightIcons.ADD, contentDescription = "Log", onClick = ::openLog),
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
                // Right edge lines up with the durations of the list below (scrollbar room).
                .padding(start = 1.3f.gridUnitsAsDp(), end = 2.3f.gridUnitsAsDp(), top = 0.5f.gridUnitsAsDp(), bottom = 0.5f.gridUnitsAsDp()),
            verticalArrangement = Arrangement.spacedBy(0.3f.gridUnitsAsDp()),
        ) {
            if (text != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    LightText(
                        text = text,
                        variant = LightTextVariant.Subtitle,
                        maxLines = 1,
                        modifier = Modifier.weight(1f).let { m -> if (sleepEntry != null) m.lightClickable { openEntry(sleepEntry.id) } else m },
                    )
                    if (sleepEntry != null) HeaderAction("STOP") { actions.stop(sleepEntry, ZonedDateTime.now()) }
                }
            }
            ongoing.filter { it.kind == EventType.BREASTFEEDING }.forEach { e ->
                val d = e.duration(now.toOffsetDateTime()) ?: Duration.ZERO
                val label = if (d >= Duration.ofMinutes(90)) "Still feeding? ${Format.duration(d)}"
                // Short enough to fit beside SWITCH and STOP: "Feeding L · 6 min".
                else listOfNotNull("Feeding", e.side?.short).joinToString(" ") + " · " + Format.duration(d)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    LightText(
                        text = label,
                        variant = LightTextVariant.Copy,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).lightClickable { openEntry(e.id) },
                    )
                    HeaderAction("SWITCH") { actions.switchSide(e, ZonedDateTime.now()) }
                    HeaderAction("STOP") { actions.stop(e, ZonedDateTime.now()) }
                }
            }
        }
    }

    /** A bar-style text button inside the header, a full line tall so it is easy to hit. */
    @Composable
    private fun HeaderAction(text: String, onClick: () -> Unit) {
        LightText(
            text = text,
            variant = LightTextVariant.Button,
            maxLines = 1,
            modifier = Modifier.lightClickable(onClick = onClick).padding(start = 1f.gridUnitsAsDp(), top = 0.3f.gridUnitsAsDp(), bottom = 0.3f.gridUnitsAsDp()),
        )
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
