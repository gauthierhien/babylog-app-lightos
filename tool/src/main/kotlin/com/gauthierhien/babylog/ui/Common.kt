package com.gauthierhien.babylog.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.ui.LightScrollBarPosition
import com.thelightphone.sdk.ui.LightScrollView
import com.thelightphone.sdk.ui.LightTextField
import com.thelightphone.sdk.ui.LightTextFieldUnderlineStyle
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp
import java.time.ZonedDateTime
import kotlinx.coroutines.delay

/** The current time, refreshed on each new minute while a screen shows it (spec 9, energy). */
@Composable
fun rememberMinuteClock(): ZonedDateTime {
    val now by produceState(ZonedDateTime.now()) {
        while (true) {
            delay(60_000 - System.currentTimeMillis() % 60_000)
            value = ZonedDateTime.now()
        }
    }
    return now
}

@Composable
fun BabylogScaffold(content: @Composable ColumnScope.() -> Unit) {
    val themeColors by LightThemeController.colors.collectAsState()
    LightTheme(colors = themeColors) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(LightThemeTokens.colors.background),
            content = content,
        )
    }
}

/**
 * Scroll view with the same margin left and right, wide enough for the LightOS scrollbar
 * (same as Countdowns).
 */
@Composable
fun BabylogScrollView(
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    LightScrollView(
        modifier = modifier.fillMaxWidth().padding(start = SCROLL_MARGIN_UNITS.gridUnitsAsDp()),
        scrollBarPosition = LightScrollBarPosition.Inside,
        scrollState = scrollState,
    ) {
        val end = if (scrollState.maxValue > 0) (SCROLLBAR_CENTER_UNITS + SCROLL_MARGIN_UNITS).gridUnitsAsDp() + SCROLLBAR_THUMB_HALF
        else SCROLL_MARGIN_UNITS.gridUnitsAsDp()
        Column(Modifier.fillMaxWidth().padding(end = end), content = content)
    }
}

private const val SCROLL_MARGIN_UNITS = 1.3f

/** Space left under the last row of a scrolled page, so it never ends flush with the bottom bar. */
const val SCROLL_END_UNITS = 2.5f
private const val SCROLLBAR_CENTER_UNITS = 1f
private val SCROLLBAR_THUMB_HALF = 2.5.dp

/** "Label:" above its value, underlined across the width; tap opens [onClick] (entry sheet, Settings). */
@Composable
fun ValueField(label: String, value: String, placeholder: String = "", onClick: (() -> Unit)?) {
    LightTextField(
        label = "$label:",
        value = value,
        placeholder = placeholder,
        underlineStyleOverrides = FULL_UNDERLINE,
        onClick = onClick ?: {},
    )
}

private val FULL_UNDERLINE = LightTextFieldUnderlineStyle(widthFraction = 1f)

/**
 * Horizontal swipe, no animation (LightOS): a drag wider than a fifth of the width calls
 * [onSwipeLeft] (finger to the left: next) or [onSwipeRight] (previous) once it ends. Vertical
 * drags are left to the scroll view.
 */
fun Modifier.horizontalSwipe(onSwipeLeft: () -> Unit, onSwipeRight: () -> Unit): Modifier =
    pointerInput(onSwipeLeft, onSwipeRight) {
        var dx = 0f
        detectHorizontalDragGestures(
            onDragStart = { dx = 0f },
            onDragEnd = {
                val threshold = size.width / 5f
                when {
                    dx <= -threshold -> onSwipeLeft()
                    dx >= threshold -> onSwipeRight()
                }
            },
            onDragCancel = { dx = 0f },
            onHorizontalDrag = { change, amount ->
                dx += amount
                change.consume()
            },
        )
    }
