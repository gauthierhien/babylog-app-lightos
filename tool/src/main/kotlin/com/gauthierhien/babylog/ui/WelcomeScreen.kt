package com.gauthierhien.babylog.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.gauthierhien.babylog.Babylog
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.gridUnitsAsDp

class WelcomeViewModel(val app: Babylog) : LightViewModel<Unit>()

/**
 * First launch: the same fields as Settings, over the timeline. SKIP and DONE both mark the
 * tool as set up, so it never shows again; everything stays editable in Settings.
 */
class WelcomeScreen(sealedActivity: SealedLightActivity) : LightScreen<Unit, WelcomeViewModel>(sealedActivity) {

    override val viewModelClass = WelcomeViewModel::class.java
    override fun createViewModel() = WelcomeViewModel(Babylog.get(lightContext.fileShare))

    private val repo get() = viewModel.app.repo

    private fun finish() {
        repo.updateSettings { it.copy(onboarded = true) }
        goBack()
    }

    @Composable
    override fun Content() {
        val settings by repo.settings.collectAsState()
        val today = rememberMinuteClock().toLocalDate()

        BabylogScaffold {
            BabylogScrollView(Modifier.weight(1f)) {
                Column(
                    modifier = Modifier.padding(top = 1f.gridUnitsAsDp(), bottom = SCROLL_END_UNITS.gridUnitsAsDp()),
                    verticalArrangement = Arrangement.spacedBy(0.4f.gridUnitsAsDp()),
                ) {
                    LightText(text = "Welcome to Baby Log", variant = LightTextVariant.Heading)
                    LightText(
                        text = "A few details to set up the timeline and growth curves. You can change them later in Settings.",
                        variant = LightTextVariant.Copy,
                        lighten = true,
                        modifier = Modifier.padding(bottom = 0.6f.gridUnitsAsDp()),
                    )
                    BabyFields(repo, settings, today)
                }
            }
            LightBottomBar(
                items = listOf(
                    LightBarButton.Text(text = "SKIP", onClick = ::finish),
                    null,
                    LightBarButton.Text(text = "DONE", onClick = ::finish),
                ),
            )
        }
    }
}
