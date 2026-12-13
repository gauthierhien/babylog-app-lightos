package com.gauthierhien.babylog.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.gauthierhien.babylog.logic.Option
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

/** What the choice screen returns: the picked key, or null for "None". */
data class Picked(val key: String?)

class ChoiceViewModel : LightViewModel<Picked?>()

/** Options as a plain list; the current one is underlined, like the chosen day in the date picker. */
class ChoiceScreen(
    sealedActivity: SealedLightActivity,
    private val title: String,
    private val options: List<Option>,
    private val current: String?,
) : LightScreen<Picked?, ChoiceViewModel>(sealedActivity) {

    override val viewModelClass = ChoiceViewModel::class.java
    override fun createViewModel() = ChoiceViewModel()

    @Composable
    override fun Content() {
        BabylogScaffold {
            LightTopBar(center = LightTopBarCenter.Text(title))
            BabylogScrollView(Modifier.weight(1f)) {
                (options + Option(NONE, "None")).forEach { option ->
                    val selected = if (option.key == NONE) current == null else option.key == current
                    LightText(
                        text = option.label,
                        variant = LightTextVariant.Heading,
                        underline = selected,
                        lighten = option.key == NONE,
                        modifier = Modifier
                            .fillMaxWidth()
                            .lightClickable { goBack(Picked(option.key.takeUnless { it == NONE })) }
                            .padding(vertical = 0.6f.gridUnitsAsDp()),
                    )
                }
            }
            LightBottomBar(
                items = listOf(LightBarButton.LightIcon(icon = LightIcons.CLOSE, contentDescription = "Cancel", onClick = { goBack(null) })),
            )
        }
    }

    private companion object {
        const val NONE = "\u0000none"
    }
}

class ConfirmViewModel : LightViewModel<Boolean>()

/** Delete confirmation on a screen of its own: LightOS has no dialog. Returns true to delete. */
class DeleteScreen(sealedActivity: SealedLightActivity, private val question: String) :
    LightScreen<Boolean, ConfirmViewModel>(sealedActivity) {

    override val viewModelClass = ConfirmViewModel::class.java
    override fun createViewModel() = ConfirmViewModel()

    @Composable
    override fun Content() {
        BabylogScaffold {
            Column(Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 1f.gridUnitsAsDp()),
                    contentAlignment = Alignment.Center,
                ) {
                    LightText(text = question, variant = LightTextVariant.Copy, align = TextAlign.Center)
                }
            }
            LightBottomBar(
                items = listOf(
                    LightBarButton.Text(text = "CANCEL", onClick = { goBack(false) }),
                    null,
                    LightBarButton.Text(text = "DELETE", onClick = { goBack(true) }),
                ),
            )
        }
    }
}
