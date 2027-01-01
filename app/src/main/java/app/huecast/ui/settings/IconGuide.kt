package app.huecast.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.huecast.domain.Hazard
import app.huecast.domain.POLLEN_LEVELS
import app.huecast.domain.Severity
import app.huecast.domain.label
import app.huecast.domain.europeanAqiLabel
import app.huecast.domain.uvLabel
import app.huecast.ui.components.hazardIcon
import app.huecast.domain.ColorSet
import app.huecast.ui.theme.LocalColorSet
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens
import app.huecast.ui.theme.WeatherPalette

// Hazards on one line share an icon.
internal val GUIDE_HAZARDS = listOf(
    listOf(Hazard.Rain) to "Rain",
    listOf(Hazard.Wind) to "Wind",
    listOf(Hazard.Storm) to "Storm",
    listOf(Hazard.Coast) to "Coast",
    listOf(Hazard.Flood) to "Flood",
    listOf(Hazard.Snow) to "Snow",
    listOf(Hazard.Ice) to "Ice",
    listOf(Hazard.Cold) to "Cold",
    listOf(Hazard.Heat) to "Heat",
    listOf(Hazard.Fog) to "Fog",
    listOf(Hazard.Air) to "Air, such as dust and smoke",
    listOf(Hazard.Fire) to "Fire",
    listOf(Hazard.Other) to "Any other warning",
)

private fun levels(set: ColorSet) = with(set.levels) {
    listOf("Good" to good, "Fair" to fair, "Moderate" to moderate, "High" to high, "Very high" to veryHigh, "Extreme" to extreme)
}

/** What UV, air quality and pollen call the level drawn in [color], from the scales the app uses. */
private fun levelNames(color: Color, set: ColorSet): String = listOf(
    "UV" to (0..12).filter { WeatherPalette.uv(it.toDouble(), set) == color }.map { uvLabel(it.toDouble()) },
    "Air quality" to (0..120).filter { WeatherPalette.aqi(it, set) == color }.map { europeanAqiLabel(it) },
    "Pollen" to POLLEN_LEVELS.indices.filter { WeatherPalette.pollen(it, set) == color }.map { POLLEN_LEVELS[it] },
).filter { it.second.isNotEmpty() }.joinToString(", ") { (scale, names) -> "$scale: ${names.distinct().joinToString(" or ").lowercase()}" }

@Composable
internal fun WarningsGuide(onBack: () -> Unit) = SettingsFrame("Warnings", onBack) {
    GuideGroup("Icons") {
        GUIDE_HAZARDS.forEach { (hazards, name) -> GuideRow(name) { Symbol(hazardIcon(hazards.first())) } }
    }
    GuideGroup("Colours") {
        listOf(Severity.Extreme, Severity.Severe, Severity.Moderate, Severity.Minor, Severity.Unknown).forEach {
            GuideRow(it.label, if (it == Severity.Unknown) "No level given" else null) { Swatch(WeatherPalette.severity(it, LocalColorSet.current)) }
        }
    }
}

@Composable
internal fun LevelsGuide(onBack: () -> Unit) = SettingsFrame("UV, air quality and pollen", onBack) {
    GuideGroup("Colours") {
        val set = LocalColorSet.current
        levels(set).forEach { (name, color) -> GuideRow(name, levelNames(color, set)) { Swatch(color) } }
    }
}

@Composable
private fun GuideGroup(title: String, content: @Composable () -> Unit) =
    Group(title) { Column(Modifier.padding(vertical = Tokens.Space.sm)) { content() } }

@Composable
private fun GuideRow(name: String, detail: String? = null, mark: @Composable () -> Unit) {
    val c = Huecast.colors
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = Tokens.Space.sm),
        horizontalArrangement = Arrangement.spacedBy(Tokens.Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(Tokens.Size.sign), contentAlignment = Alignment.Center) { mark() }
        Column(Modifier.weight(1f)) {
            Text(name, style = HuecastType.body, color = c.text)
            if (detail != null) Text(detail, style = HuecastType.small, color = c.textSecondary)
        }
    }
}

@Composable
internal fun Symbol(painter: Painter) =
    Icon(painter, contentDescription = null, tint = Huecast.colors.textSecondary, modifier = Modifier.size(Tokens.Size.iconLg))

@Composable
internal fun Swatch(color: Color) =
    Box(Modifier.size(Tokens.Size.mark).clip(CircleShape).background(color).border(1.dp, Huecast.colors.border, CircleShape))
