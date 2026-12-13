package com.gauthierhien.babylog.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.gauthierhien.babylog.Babylog
import com.gauthierhien.babylog.logic.Category
import com.gauthierhien.babylog.logic.Figure
import com.gauthierhien.babylog.logic.Format
import com.gauthierhien.babylog.logic.Growth
import com.gauthierhien.babylog.logic.HealthItem
import com.gauthierhien.babylog.logic.Page
import com.gauthierhien.babylog.logic.Stats
import com.gauthierhien.babylog.model.WeightUnit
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
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class TrendsViewModel(val app: Babylog) : LightViewModel<Unit>() {
    private val _category = MutableStateFlow(Category.SLEEP)
    val category = _category.asStateFlow()
    private val _days = MutableStateFlow(Stats.SHORT)
    val days = _days.asStateFlow()

    fun show(category: Category) { _category.value = category }
    fun togglePeriod() { _days.value = if (_days.value == Stats.SHORT) Stats.LONG else Stats.SHORT }
}

/** Trends (spec 3.6): one page per category, 7 or 30 days, key figures then bars by day. */
class TrendsScreen(sealedActivity: SealedLightActivity) : LightScreen<Unit, TrendsViewModel>(sealedActivity) {

    override val viewModelClass = TrendsViewModel::class.java
    override fun createViewModel() = TrendsViewModel(Babylog.get(lightContext.fileShare))

    @Composable
    override fun Content() {
        val category by viewModel.category.collectAsState()
        val days by viewModel.days.collectAsState()
        val events by viewModel.app.repo.events.collectAsState()
        val settings by viewModel.app.repo.settings.collectAsState()
        val now = rememberMinuteClock()
        val zone = ZoneId.systemDefault()

        LaunchedEffect(days, category, settings.birthDate) {
            val since = if (category.usesPeriod) Stats.firstDay(now.toLocalDate(), days)
            else settings.birth?.coerceAtLeast(now.toLocalDate().minusDays(Growth.MAX_AGE_DAYS + 31L)) ?: now.toLocalDate()
            val first = YearMonth.from(since)
            val months = generateSequence(first) { it.plusMonths(1) }.takeWhile { it <= YearMonth.from(now) }.toList()
            viewModel.app.repo.ensureLoaded(*months.toTypedArray())
        }
        val page = remember(category, days, events, settings, now) { Stats.page(category, events, settings, days, zone, now) }

        BabylogScaffold {
            LightTopBar(
                leftButton = LightBarButton.LightIcon(LightIcons.BACK, contentDescription = "Previous category", onClick = { viewModel.show(category.previous()) }),
                center = LightTopBarCenter.TwoLineDetail(category.label, if (category.usesPeriod) "Last $days days" else "Since birth", onClick = { viewModel.show(category.next()) }),
                rightButton = LightBarButton.LightIcon(LightIcons.ARROW_RIGHT, contentDescription = "Next category", onClick = { viewModel.show(category.next()) }),
            )

            // Swipe left for the next category, right for the previous one, like the arrows.
            BabylogScrollView(Modifier.weight(1f).horizontalSwipe(onSwipeLeft = { viewModel.show(category.next()) }, onSwipeRight = { viewModel.show(category.previous()) })) {
                // The bottom padding keeps the last figure clear of the bottom bar on every page.
                Column(
                    modifier = Modifier.padding(top = 0.6f.gridUnitsAsDp(), bottom = SCROLL_END_UNITS.gridUnitsAsDp()),
                    verticalArrangement = Arrangement.spacedBy(0.8f.gridUnitsAsDp()),
                ) {
                    if (!page.enoughData) Empty(page) else PageBody(page, settings.weightUnit)
                }
            }

            LightBottomBar(
                items = listOf(
                    LightBarButton.LightIcon(LightIcons.CLOSE, contentDescription = "Close", onClick = { goBack() }),
                    if (category.usesPeriod) LightBarButton.Text(text = if (days == Stats.SHORT) "30 DAYS" else "7 DAYS", onClick = viewModel::togglePeriod)
                    else null,
                    null,
                ),
            )
        }
    }

    @Composable
    private fun Empty(page: Page) {
        LightText(
            text = page.message ?: if (page.category == Category.HEALTH) "No temperature or medication in the last ${page.days} days."
            else "Log a few days to see trends.",
            variant = LightTextVariant.Copy,
            lighten = true,
        )
    }

    @Composable
    private fun PageBody(page: Page, weightUnit: WeightUnit) {
        val hero = page.figures.firstOrNull()
        val growth = page.growth
        if (growth != null) {
            GrowthChartView(growth, weightUnit)
            page.figures.forEach { FigureRow(it) }
        } else if (hero != null && page.chart != null) {
            Column {
                LightText(text = hero.value, variant = LightTextVariant.Subtitle, maxLines = 1)
                LightText(text = "${hero.label} on average", variant = LightTextVariant.Fine, lighten = true)
            }
            BarChart(page.chart)
            page.figures.drop(1).forEach { FigureRow(it) }
        } else {
            page.figures.forEach { FigureRow(it) }
        }
        if (page.chart != null && page.countedDays < page.days - 1) {
            LightText(
                text = "Averages over the ${page.countedDays} logged ${if (page.countedDays == 1) "day" else "days"}, today left out.",
                variant = LightTextVariant.Fine,
                lighten = true,
            )
        }
        if (page.health.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp())) {
                page.health.forEach { HealthRow(it) }
            }
        }
    }

    @Composable
    private fun FigureRow(figure: Figure) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LightText(text = figure.label, variant = LightTextVariant.Copy, lighten = true, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            LightText(text = figure.value, variant = LightTextVariant.Copy, maxLines = 1)
        }
    }

    @Composable
    private fun HealthRow(item: HealthItem) {
        val today = java.time.LocalDate.now()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                LightText(text = item.label, variant = LightTextVariant.Copy, maxLines = 1)
                if (item.detail.isNotEmpty()) LightText(text = item.detail, variant = LightTextVariant.Fine, lighten = true, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column(horizontalAlignment = Alignment.End) {
                LightText(text = Format.time(item.time), variant = LightTextVariant.Copy, monospace = true)
                LightText(text = Format.dayOf(item.time, today), variant = LightTextVariant.Fine, lighten = true)
            }
        }
    }
}
