package com.gauthierhien.babylog.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.gauthierhien.babylog.Babylog
import com.gauthierhien.babylog.model.Settings
import com.gauthierhien.babylog.store.EventRepository
import com.gauthierhien.babylog.logic.Format
import com.gauthierhien.babylog.logic.Option
import com.gauthierhien.babylog.model.Sex
import com.gauthierhien.babylog.model.TemperatureUnit
import com.gauthierhien.babylog.model.WeightUnit
import com.gauthierhien.babylog.model.VolumeUnit
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import java.time.LocalDate

class SettingsViewModel(val app: Babylog) : LightViewModel<Unit>()

/**
 * Name, birth date (age, rule 12), units and About (spec 4). Units only change what the
 * screens show: entries stay in ml and °C.
 */
class SettingsScreen(sealedActivity: SealedLightActivity) : LightScreen<Unit, SettingsViewModel>(sealedActivity) {

    override val viewModelClass = SettingsViewModel::class.java
    override fun createViewModel() = SettingsViewModel(Babylog.get(lightContext.fileShare))

    private val repo get() = viewModel.app.repo

    @Composable
    override fun Content() {
        val settings by repo.settings.collectAsState()
        val damaged by repo.damaged.collectAsState()
        val today = rememberMinuteClock().toLocalDate()

        BabylogScaffold {
            LightTopBar(
                leftButton = LightBarButton.LightIcon(LightIcons.BACK, contentDescription = "Back", onClick = { goBack() }),
                center = LightTopBarCenter.Text("Settings"),
            )
            BabylogScrollView(Modifier.weight(1f)) {
                Column(
                    modifier = Modifier.padding(bottom = SCROLL_END_UNITS.gridUnitsAsDp()),
                    verticalArrangement = Arrangement.spacedBy(0.4f.gridUnitsAsDp()),
                ) {
                    BabyFields(repo, settings, today)
                    ValueField("About", "Version ${Babylog.VERSION}") { navigateTo(::AboutScreen) }
                    if (damaged.isNotEmpty()) {
                        LightText(
                            text = "A damaged file was set aside: ${damaged.joinToString { it.substringAfterLast('/') }}. " +
                                "Other months are fine.",
                            variant = LightTextVariant.Fine,
                            lighten = true,
                            modifier = Modifier.fillMaxWidth().padding(top = 1f.gridUnitsAsDp()),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The baby and the units: shared by Settings and the Welcome screen of the first launch.
 * Units only change what the screens show: entries stay in ml, °C and grams.
 */
@Composable
fun LightScreen<*, *>.BabyFields(repo: EventRepository, settings: Settings, today: LocalDate) {
    val birth = settings.birth
    ValueField("Name", settings.name, placeholder = "Add name") {
        editText(title = "Name", text = settings.name, singleLine = true) { result ->
            if (result is LightTextEditResult.Submitted) repo.updateSettings { it.copy(name = result.text.trim()) }
        }
    }
    ValueField("Birth date", birth?.let(Format::date).orEmpty(), placeholder = "Set date") {
        navigateTo({ DatePickerScreen(it, birth ?: today) }) { date ->
            if (date != null) repo.updateSettings { it.copy(birthDate = date.toString()) }
        }
    }
    birth?.let { Format.age(it, today) }?.let { ValueField("Age", it, onClick = null) }
    ValueField("Sex", settings.babySex?.label.orEmpty(), placeholder = "Choose") {
        val options = Sex.entries.map { Option(it.key, it.label) }
        navigateTo({ ChoiceScreen(it, "Sex", options, settings.sex) }) { picked ->
            if (picked != null) repo.updateSettings { it.copy(sex = picked.key) }
        }
    }
    ValueField("Volume", if (settings.volumeUnit == VolumeUnit.ML) "ml" else "oz") {
        repo.updateSettings {
            it.copy(volume = if (it.volumeUnit == VolumeUnit.ML) VolumeUnit.OZ.key else VolumeUnit.ML.key)
        }
    }
    ValueField("Temperature", if (settings.temperatureUnit == TemperatureUnit.CELSIUS) "°C" else "°F") {
        repo.updateSettings {
            it.copy(
                temperature = if (it.temperatureUnit == TemperatureUnit.CELSIUS) TemperatureUnit.FAHRENHEIT.key
                else TemperatureUnit.CELSIUS.key,
            )
        }
    }
    ValueField("Weight", if (settings.weightUnit == WeightUnit.KG) "kg" else "lb") {
        repo.updateSettings {
            it.copy(weight = if (it.weightUnit == WeightUnit.KG) WeightUnit.LB.key else WeightUnit.KG.key)
        }
    }
}

class AboutViewModel : LightViewModel<Unit>()

/** Version, source code and privacy (spec 4 and 9). */
class AboutScreen(sealedActivity: SealedLightActivity) : LightScreen<Unit, AboutViewModel>(sealedActivity) {

    override val viewModelClass = AboutViewModel::class.java
    override fun createViewModel() = AboutViewModel()

    @Composable
    override fun Content() {
        BabylogScaffold {
            LightTopBar(
                leftButton = LightBarButton.LightIcon(LightIcons.BACK, contentDescription = "Back", onClick = { goBack() }),
                center = LightTopBarCenter.Text("About"),
            )
            BabylogScrollView(Modifier.weight(1f)) {
                Column(
                    modifier = Modifier.padding(top = 0.6f.gridUnitsAsDp()),
                    verticalArrangement = Arrangement.spacedBy(1f.gridUnitsAsDp()),
                ) {
                    LightText(text = "Baby Log ${Babylog.VERSION}", variant = LightTextVariant.Heading)
                    LightText(
                        text = "A quiet log of naps, nights, feeds and diapers, with a timeline of the day and trends over a week or a month.",
                        variant = LightTextVariant.Copy,
                    )
                    LightText(
                        text = "Growth curves: WHO Child Growth Standards (2006), weight-for-age, birth to 24 months.",
                        variant = LightTextVariant.Copy,
                    )
                    LightText(
                        text = "No data leaves this phone. Entries are stored in the Baby Log folder of the Tool Manager " +
                            "and in your LightOS backups. No account, no tracking, no network.",
                        variant = LightTextVariant.Copy,
                    )
                    Column {
                        LightText(text = "Source code", variant = LightTextVariant.Fine, lighten = true)
                        LightText(text = Babylog.SOURCE, variant = LightTextVariant.Copy)
                    }
                }
            }
        }
    }
}
