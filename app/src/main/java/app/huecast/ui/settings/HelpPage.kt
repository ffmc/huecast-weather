package app.huecast.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.huecast.R
import app.huecast.domain.TempStrip
import app.huecast.domain.UnitFormatter
import app.huecast.domain.UnitSystem
import app.huecast.ui.components.BlockCanvas
import app.huecast.ui.components.Cell
import app.huecast.ui.components.HuecastCard
import app.huecast.ui.components.PrimaryButton
import app.huecast.ui.components.SettingsRow
import app.huecast.ui.components.Sky
import app.huecast.ui.components.TemperatureStrip
import app.huecast.ui.components.blockRow
import app.huecast.ui.components.boardColors
import app.huecast.ui.components.dp
import app.huecast.ui.components.textRow
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.LocalColorSet
import app.huecast.ui.theme.Tokens
import app.huecast.ui.theme.WeatherPalette

internal const val HELP_TITLE = "How to read Huecast"

private enum class More(val title: String) { Warnings("Warnings"), Levels("UV, air quality and pollen") }

private fun sample(sky: Sky, day: Boolean = true, chance: Int = 0, rain: Double = 0.0, snow: Boolean = false) =
    Cell("", sky, day, chance, rain, 0.0, 0, 0.0, null, snow = snow)

private val SKIES = listOf(
    "Clear" to sample(Sky.Clear),
    "Partly cloudy" to sample(Sky.Partly),
    "Cloudy" to sample(Sky.Cloudy),
    "Clear night" to sample(Sky.Clear, day = false),
    "Partly cloudy night" to sample(Sky.Partly, day = false),
    "Overcast, fog" to sample(Sky.Overcast),
    "Thunderstorm" to sample(Sky.Storm),
    "Storm with rain" to sample(Sky.Storm, chance = 90, rain = Tokens.Steps.rain.last().second),
)

private val FALLS = Tokens.Steps.rain.drop(1).zip(listOf(35, 65, 80, 90)) { (_, mm), chance -> sample(Sky.Overcast, chance = chance, rain = mm) } +
    sample(Sky.Overcast, chance = 70, rain = 1.0) + sample(Sky.Overcast, chance = 85, rain = 1.0, snow = true)

private val ICONS = listOf(
    R.drawable.ic_rain to "Rain",
    R.drawable.ic_humidity to "Humidity",
    R.drawable.ic_wind to "Wind",
    R.drawable.ic_feels to "Feels like",
    R.drawable.ic_high to "High",
    R.drawable.ic_low to "Low",
    R.drawable.ic_uv to "Day, UV",
    R.drawable.ic_moon to "Night",
    R.drawable.ic_sunrise to "Sunrise, morning",
    R.drawable.ic_sunset to "Sunset, evening",
    R.drawable.ic_leaf to "Air quality",
    R.drawable.ic_pin to "Current location",
)

private val SCALE_TEMPS = listOf(-5.0, 5.0, 13.0, 20.0, 26.0, 33.0)

private val SAMPLE_DAY = TempStrip(
    listOf(11, 12, 12, 13, 14, 15, 15, 16, 16, 16, 15, 15, 14, 13, 13, 12, 12, 11, 11, 11, 10, 10, 10, 10).map { it.toDouble() },
    listOf(6..12),
)

/** Explains the blocks, colours and icons, with links to the rest. */
@Composable
internal fun HelpPage(system: UnitSystem, onBack: () -> Unit) {
    var more by rememberSaveable { mutableStateOf<More?>(null) }
    val scroll = rememberScrollState()
    val toHelp = { more = null }
    BackHandler(enabled = more != null, onBack = toHelp)
    when (more) {
        More.Warnings -> WarningsGuide(toHelp)
        More.Levels -> LevelsGuide(toHelp)
        null -> SettingsFrame(HELP_TITLE, onBack, scroll) {
            Column(verticalArrangement = Arrangement.spacedBy(Tokens.Space.md)) {
                HelpCards(UnitFormatter(system))
                HuecastCard(Modifier.fillMaxWidth(), padding = 0.dp) {
                    Column(Modifier.padding(horizontal = Tokens.Space.lg)) {
                        More.entries.forEachIndexed { i, it ->
                            if (i > 0) HorizontalDivider(color = Huecast.colors.border)
                            SettingsRow(it.title, "", { more = it })
                        }
                    }
                }
            }
        }
    }
}

/** The help page on a new install, before anything else. */
@Composable
internal fun WelcomePage(system: UnitSystem, onStart: () -> Unit) {
    val c = Huecast.colors
    Column(Modifier.fillMaxSize().background(c.background).safeDrawingPadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(Tokens.Space.lg),
            verticalArrangement = Arrangement.spacedBy(Tokens.Space.md),
        ) {
            Text(HELP_TITLE, style = HuecastType.titleLg, color = c.text, modifier = Modifier.semantics { heading() })
            HelpCards(UnitFormatter(system))
            Text("You can find this page again in Settings.", style = HuecastType.body, color = c.textSecondary)
        }
        PrimaryButton("Start", onStart, Modifier.fillMaxWidth().padding(Tokens.Space.lg))
    }
}

@Composable
private fun HelpCards(u: UnitFormatter) {
    val c = Huecast.colors
    val colors = boardColors(c.surface)
    val axis = dp(HuecastType.small)
    val high = blockRow(axis)
    Text("Colour tells you the weather. Numbers are there when you need them.", style = HuecastType.body, color = c.textSecondary)
    HelpCard("Sky", "An outline is clear. The fuller the block, the more cloud: a third is partly cloudy, two thirds cloudy, and a full one overcast. The lightning is thunder. A dry day shows its usual sky by day.") {
        Samples(SKIES.map { it.first }, 3) { i ->
            BlockCanvas(Modifier.fillMaxWidth().height(high.dp), colors, axis) { w -> weatherBlock(SKIES[i].second, 0f, 0f, w, high) }
        }
    }
    HelpCard("Rain and snow", "The block turns blue when rain is likely, darker for more in an hour. Snow has a snowflake on its grey sky. The first number is the chance, and the one below it the amount.") {
        val names = Tokens.Steps.rain.drop(1).map { (name, mm) -> "$name\nfrom ${u.precip(mm).replace(".0 ", " ")}" } + "Sleet" + "Snow"
        Samples(names, 3) { i ->
            BlockCanvas(Modifier.fillMaxWidth().height(high.dp), colors, axis) { w -> weatherBlock(FALLS[i], 0f, 0f, w, high) }
        }
    }
    HelpCard("Temperature", "Each colour is a temperature, from cold to hot.") { TemperatureHelp(u) }
    HelpCard("Wind", "Arrows point where the wind blows to. More arrows, stronger wind.") {
        val steps = Tokens.Steps.wind.take(5)
        Samples(steps.mapIndexed { i, (name, kmh) -> if (i == 0) name else "$name\n${u.wind(kmh)}" }, 5) { i ->
            BlockCanvas(Modifier.fillMaxWidth().height(textRow(axis).dp), colors, axis) { w -> wind(i, 315, 0f, 0f, w, textRow(axis)) }
        }
    }
    HelpCard("Icons", null) {
        Samples(ICONS.map { it.second }, 4) { Symbol(painterResource(ICONS[it].first)) }
    }
}

@Composable
private fun HelpCard(title: String, rule: String?, content: @Composable () -> Unit) {
    val c = Huecast.colors
    HuecastCard(Modifier.fillMaxWidth()) {
        Text(title, style = HuecastType.heading, color = c.text, modifier = Modifier.semantics { heading() })
        if (rule != null) Text(rule, style = HuecastType.body, color = c.textSecondary)
        Spacer(Modifier.height(Tokens.Space.md))
        content()
    }
}

/** A [mark] above each of [names], in at most [most] columns, or fewer where a word would not fit. */
@Composable
private fun Samples(names: List<String>, most: Int, mark: @Composable (Int) -> Unit) {
    val measurer = rememberTextMeasurer()
    val widest = with(LocalDensity.current) {
        names.flatMap { it.split(' ', '\n') }.maxOf { measurer.measure(it, HuecastType.small).size.width }.toDp() + 1.dp
    }
    val gap = Tokens.Space.sm
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = ((maxWidth + gap) / (widest + gap)).toInt().coerceIn(1, most)
        Column(verticalArrangement = Arrangement.spacedBy(Tokens.Space.md)) {
            names.indices.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { i ->
                        Column(
                            Modifier.weight(1f).semantics(mergeDescendants = true) {},
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Tokens.Space.xs),
                        ) {
                            mark(i)
                            Text(names[i], style = HuecastType.small, color = Huecast.colors.textSecondary, textAlign = TextAlign.Center)
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun TemperatureHelp(u: UnitFormatter) {
    val c = Huecast.colors
    val palette = LocalColorSet.current
    val colors = boardColors(c.surface)
    val axis = dp(HuecastType.small)
    val track = Tokens.Board.track
    Box(
        Modifier.fillMaxWidth().height(track.dp)
            .background(Brush.horizontalGradient(SCALE_TEMPS.map { WeatherPalette.temperature(it, palette) }), RoundedCornerShape((track * Tokens.Board.blockCorner).dp)),
    )
    Row(Modifier.fillMaxWidth().padding(top = Tokens.Space.xs), horizontalArrangement = Arrangement.SpaceBetween) {
        SCALE_TEMPS.forEach { Text(u.temp(it), style = HuecastType.small, color = c.textSecondary) }
    }
    val temps = SAMPLE_DAY.temps.filterNotNull()
    Row(
        Modifier.fillMaxWidth().padding(vertical = Tokens.Space.md),
        horizontalArrangement = Arrangement.spacedBy(Tokens.Space.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Today", style = HuecastType.body, color = c.text)
        BlockCanvas(Modifier.width((axis * 3.4f).dp).height(blockRow(axis).dp), colors, axis) { w ->
            weatherBlock(sample(Sky.Overcast, chance = 80, rain = 2.5), 0f, 0f, w, blockRow(axis))
        }
        Text(u.temp(temps.min()), style = HuecastType.body, color = Color(colors.temperatureText(temps.min())))
        TemperatureStrip(SAMPLE_DAY, now = 0.35f, Modifier.weight(1f))
        Text(u.temp(temps.max()), style = HuecastType.body, color = Color(colors.temperatureText(temps.max())))
    }
    Legend("A day runs from morning to night, in four parts") { Symbol(painterResource(R.drawable.ic_sunrise)) }
    Legend("Now. Earlier hours are dimmed") { Box(Modifier.size(Tokens.Space.md).background(c.text, CircleShape)) }
    Legend("The hours with rain") {
        Box(Modifier.width(Tokens.Space.xl).height(Tokens.Chart.line.dp).background(Tokens.Ramp.rain[2], CircleShape))
    }
}

@Composable
private fun Legend(text: String, mark: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = Tokens.Space.xs),
        horizontalArrangement = Arrangement.spacedBy(Tokens.Space.md), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(Tokens.Size.iconLg), contentAlignment = Alignment.Center) { mark() }
        Text(text, style = HuecastType.body, color = Huecast.colors.textSecondary)
    }
}
