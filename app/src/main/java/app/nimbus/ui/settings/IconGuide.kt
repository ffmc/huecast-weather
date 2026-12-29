package app.nimbus.ui.settings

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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.nimbus.R
import app.nimbus.domain.Condition
import app.nimbus.domain.Hazard
import app.nimbus.domain.Intensity
import app.nimbus.domain.Notable
import app.nimbus.domain.POLLEN_LEVELS
import app.nimbus.domain.RainScale
import app.nimbus.domain.Severity
import app.nimbus.domain.Signal
import app.nimbus.domain.TempStrip
import app.nimbus.domain.UnitFormatter
import app.nimbus.domain.UnitSystem
import app.nimbus.domain.label
import app.nimbus.domain.europeanAqiLabel
import app.nimbus.domain.uvLabel
import app.nimbus.ui.components.DayPartIcons
import app.nimbus.ui.components.TemperatureStrip
import app.nimbus.ui.components.hazardIcon
import app.nimbus.ui.components.pollenColor
import app.nimbus.ui.icons.WeatherIcon
import app.nimbus.ui.theme.LocalTempPalette
import app.nimbus.ui.theme.Nimbus
import app.nimbus.ui.theme.NimbusType
import app.nimbus.ui.theme.Tokens
import app.nimbus.ui.theme.WeatherPalette
import app.nimbus.widget.metricName
import app.nimbus.widget.toneFor

// Conditions and hazards on one line share an icon.
internal val GUIDE_CONDITIONS = Condition.entries.filter { it != Condition.Sleet }
    .associateWith { if (it == Condition.FreezingRain) "Freezing rain or sleet" else it.label }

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

private val NIGHT = listOf(Condition.Clear, Condition.MostlyClear, Condition.PartlyCloudy)

private val MEASURES = listOf(
    R.drawable.ic_feels to "The temperature with wind, sun and humidity",
    R.drawable.ic_high to "The highest temperature of the day",
    R.drawable.ic_low to "The lowest temperature of the day",
    R.drawable.ic_rain to "How likely rain or snow is",
    R.drawable.ic_precip to "How much rain or snow is expected",
    R.drawable.ic_wind to null,
    R.drawable.ic_humidity to null,
    R.drawable.ic_leaf to "European index, where lower is better",
    R.drawable.ic_uv to null,
    R.drawable.ic_sunrise to null,
    R.drawable.ic_sunset to null,
)

private val LEVELS = listOf(
    "Good" to Tokens.Level.good, "Fair" to Tokens.Level.fair, "Moderate" to Tokens.Level.moderate,
    "High" to Tokens.Level.high, "Very high" to Tokens.Level.veryHigh, "Extreme" to Tokens.Level.extreme,
)

/** What UV, air quality and pollen call the level drawn in [color], from the scales the app uses. */
private fun levelNames(color: Color): String = listOf(
    "UV" to (0..12).filter { WeatherPalette.uv(it.toDouble()) == color }.map { uvLabel(it.toDouble()) },
    "Air quality" to (0..120).filter { WeatherPalette.aqi(it) == color }.map { europeanAqiLabel(it) },
    "Pollen" to POLLEN_LEVELS.indices.filter { pollenColor(it) == color }.map { POLLEN_LEVELS[it] },
).filter { it.second.isNotEmpty() }.joinToString(", ") { (scale, names) -> "$scale: ${names.distinct().joinToString(" or ").lowercase()}" }

private val SCALE_TEMPS = listOf(-5.0, 5.0, 15.0, 25.0, 35.0)

private val SAMPLE_DAY = TempStrip(
    listOf(9, 8, 8, 7, 7, 8, 10, 12, 15, 18, 21, 23, 25, 26, 27, 26, 24, 22, 19, 17, 15, 13, 12, 11).map { it.toDouble() },
    listOf(16..19),
)

/** What each icon and colour in the app and on its widgets means. */
@Composable
internal fun IconGuidePage(system: UnitSystem, onBack: () -> Unit) {
    val c = Nimbus.colors
    val u = UnitFormatter(system)
    SettingsFrame("Icons and colours", onBack) {
        GuideGroup("Weather") {
            GUIDE_CONDITIONS.forEach { (condition, name) ->
                GuideRow(name) { Weather(condition, isDay = true) }
            }
            NIGHT.forEach { GuideRow("${it.label} at night") { Weather(it, isDay = false) } }
        }
        GuideGroup("Measures") {
            MEASURES.forEach { (icon, detail) -> GuideRow(metricName(icon), detail) { Symbol(painterResource(icon)) } }
        }
        GuideGroup("Temperature") {
            Row(Modifier.fillMaxWidth().padding(vertical = Tokens.Space.sm)) {
                SCALE_TEMPS.forEach {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Swatch(WeatherPalette.temperature(it, LocalTempPalette.current))
                        Text(u.temp(it), style = NimbusType.small, color = c.textSecondary, maxLines = 1)
                    }
                }
            }
            Note("Temperatures and their charts use these colours. Change them in Temperature colours.")
            DayPartIcons(Modifier.fillMaxWidth().padding(top = Tokens.Space.sm))
            TemperatureStrip(SAMPLE_DAY, now = 0.5f, Modifier.fillMaxWidth())
            Note(
                "Each strip is one day from midnight to midnight, in four parts: night, morning, afternoon and evening. " +
                    "The line below it marks the hours with rain. The dot is now, and earlier hours are dimmed.",
            )
        }
        GuideGroup("Rain and wind today") {
            val rain = WeatherPalette.rainSteps(c.textSecondary)
            val wind = WeatherPalette.windSteps(c.textSecondary)
            Scale("Chance of rain", rain, Notable.RAIN_CHANCE.map { "${it.toInt()}%" })
            Scale("Rain amount", rain, Notable.RAIN_AMOUNT.map { u.precip(it) })
            Scale("Wind", wind, Notable.WIND.map { u.wind(it) })
            Note("Grey is below the first value. The colour changes at each value.")
        }
        GuideGroup("Chart colours") {
            GuideRow(
                "Rain",
                "A full bar is ${u.precip(RainScale.HOUR_MAX)} per hour, or ${u.precip(RainScale.DAY_MAX)} per day. " +
                    "Rain is moderate from ${u.precip(Intensity.MODERATE)} per hour and heavy from ${u.precip(Intensity.HEAVY)}.",
            ) { Swatch(c.rain) }
            GuideRow("Wind and gusts") { Swatch(c.wind) }
            GuideRow("Humidity") { Swatch(c.humidity) }
            GuideRow("Pressure and visibility") { Swatch(c.air) }
        }
        GuideGroup("UV, air quality and pollen") {
            LEVELS.forEach { (name, color) -> GuideRow(name, levelNames(color)) { Swatch(color) } }
        }
        GuideGroup("Warnings") {
            GUIDE_HAZARDS.forEach { (hazards, name) -> GuideRow(name) { Symbol(hazardIcon(hazards.first())) } }
        }
        GuideGroup("Warning colours") {
            listOf(Severity.Extreme, Severity.Severe, Severity.Moderate, Severity.Minor, Severity.Unknown).forEach {
                GuideRow(it.label, if (it == Severity.Unknown) "No level given" else null) { Swatch(WeatherPalette.severity(it)) }
            }
        }
        GuideGroup("Widgets") {
            GuideRow("Current location", "The widget follows your phone instead of a saved city") { Symbol(painterResource(R.drawable.ic_near_me)) }
        }
        GuideGroup("Nimbus Glance background") {
            Signal.alerts.forEach { GuideRow(it.label, signalDetail(it, u)) { Swatch(Color(toneFor(it, c.isDark).back)) } }
            GuideRow("Nothing to report") { Swatch(Color(toneFor(Signal.Calm, c.isDark).back)) }
        }
    }
}

@Composable
private fun GuideGroup(title: String, content: @Composable () -> Unit) =
    Group(title) { Column(Modifier.padding(vertical = Tokens.Space.sm)) { content() } }

@Composable
private fun GuideRow(name: String, detail: String? = null, mark: @Composable () -> Unit) {
    val c = Nimbus.colors
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = Tokens.Space.sm),
        horizontalArrangement = Arrangement.spacedBy(Tokens.Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(Tokens.Size.weatherIconLg), contentAlignment = Alignment.Center) { mark() }
        Column(Modifier.weight(1f)) {
            Text(name, style = NimbusType.body, color = c.text)
            if (detail != null) Text(detail, style = NimbusType.small, color = c.textSecondary)
        }
    }
}

/** The colours of a measure from unremarkable to extreme, each with the value it starts [from]. */
@Composable
private fun Scale(name: String, colors: List<Color>, from: List<String>) {
    val c = Nimbus.colors
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = Tokens.Space.sm)) {
        Text(name, style = NimbusType.body, color = c.text)
        Row(Modifier.fillMaxWidth().padding(top = Tokens.Space.xs)) {
            colors.forEachIndexed { i, color ->
                Column(Modifier.weight(1f)) {
                    Swatch(color)
                    Text(if (i == 0) "Lower" else from[i - 1], style = NimbusType.small, color = c.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun Weather(condition: Condition, isDay: Boolean) =
    WeatherIcon(condition, isDay, Modifier.size(Tokens.Size.weatherIconLg), animated = false)

@Composable
private fun Symbol(painter: Painter) =
    Icon(painter, contentDescription = null, tint = Nimbus.colors.textSecondary, modifier = Modifier.size(Tokens.Size.iconLg))

@Composable
private fun Swatch(color: Color) =
    Box(Modifier.size(Tokens.Size.mark).clip(CircleShape).background(color).border(1.dp, Nimbus.colors.border, CircleShape))

@Composable
private fun Note(text: String) =
    Text(text, style = NimbusType.small, color = Nimbus.colors.textSecondary, modifier = Modifier.padding(vertical = Tokens.Space.sm))
