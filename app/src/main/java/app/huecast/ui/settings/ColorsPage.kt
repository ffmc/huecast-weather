package app.huecast.ui.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import app.huecast.domain.ColorSet
import app.huecast.ui.components.BlockCanvas
import app.huecast.ui.components.HuecastCard
import app.huecast.ui.components.SelectRow
import app.huecast.ui.components.blockRow
import app.huecast.ui.components.boardColors
import app.huecast.ui.components.dp
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.components.LocalFormats
import app.huecast.ui.theme.Tokens
import app.huecast.ui.theme.WeatherPalette

private val DEGREES = listOf(-15.0, -5.0, 4.0, 10.0, 15.0, 20.0, 26.0, 31.0, 36.0)

@Composable
internal fun ColorsPage(selected: ColorSet, onSelect: (ColorSet) -> Unit, onBack: () -> Unit) = SettingsFrame("Colours", onBack) {
    val units = LocalFormats.current.units
    Column(verticalArrangement = Arrangement.spacedBy(Tokens.Space.md)) {
        ColorSet.entries.forEach { set ->
            val on = set == selected
            HuecastCard(
                Modifier.fillMaxWidth().then(if (on) Modifier.border(2.dp, Huecast.colors.sun, RoundedCornerShape(Tokens.Radius.card)) else Modifier), padding = 0.dp,
            ) {
                Column(Modifier.padding(horizontal = Tokens.Space.lg).padding(bottom = Tokens.Space.lg), verticalArrangement = Arrangement.spacedBy(Tokens.Space.sm)) {
                    SelectRow(set.label, on, { onSelect(set) }, if (set == ColorSet.ColorBlind) "Blue to orange, without green beside red" else null)
                    Steps("Temperature", DEGREES.map { listOf(units.temp(it)) to WeatherPalette.temperature(it, set) })
                    Steps("UV, air quality, pollen and warnings", with(set.levels) {
                        listOf(
                            listOf("Good") to good, listOf("Fair") to fair, listOf("Moderate", "Mod.") to moderate,
                            listOf("High") to high, listOf("Very high", "V. high") to veryHigh, listOf("Extreme", "Extr.") to extreme,
                        )
                    })
                    Steps("Rain", Tokens.Steps.rain.named(Tokens.Ramp.rain))
                    Steps("Wind", Tokens.Steps.wind.named(Tokens.Ramp.wind))
                }
            }
        }
    }
    Text("The app and the widgets use the same colours. Rain and wind are the same in both.", style = HuecastType.small, color = Huecast.colors.textSecondary)
}

/** The steps with their colours, without the first, which is none or calm. */
private fun List<Pair<String, Double>>.named(ramp: List<Color>) = zip(ramp) { (name, _), color -> listOf(name, name.take(3) + ".") to color }.drop(1)

@Composable
private fun Steps(title: String, steps: List<Pair<List<String>, Color>>) = Column(verticalArrangement = Arrangement.spacedBy(Tokens.Space.xs)) {
    Text(title, style = HuecastType.small, color = Huecast.colors.textSecondary)
    val axis = dp(HuecastType.small)
    val high = blockRow(axis)
    BlockCanvas(Modifier.fillMaxWidth().height(high.dp), boardColors(Huecast.colors.surface), axis) { w ->
        stepBlocks(steps.map { (words, color) -> words to color.toArgb() }, w, high)
    }
}
