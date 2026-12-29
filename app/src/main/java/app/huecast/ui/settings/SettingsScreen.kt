package app.huecast.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.huecast.R
import app.huecast.data.Settings
import app.huecast.data.ThemeMode
import app.huecast.domain.Condition
import app.huecast.domain.ForecastModel
import app.huecast.domain.GlanceChart
import app.huecast.domain.HomeCard
import app.huecast.domain.IconSet
import app.huecast.domain.Place
import app.huecast.domain.Signal
import app.huecast.domain.TempPalette
import app.huecast.domain.UnitSystem
import app.huecast.ui.components.ChoiceSheet
import app.huecast.ui.components.Segmented
import app.huecast.ui.components.SelectRow
import app.huecast.ui.components.SettingsRow
import app.huecast.ui.components.SwitchRow
import app.huecast.ui.icons.LocalIconSet
import app.huecast.ui.icons.WeatherIcon
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens

private enum class Page { HomeCards, Glance, IconGuide }

private enum class Sheet { Theme, Background, Palette, Icons, Model, City, WidgetBackground, Refresh, About }

private val THEMES = ThemeMode.entries.map { it to it.name }
private val BACKGROUNDS = listOf(true to "Weather", false to "Plain")
private val REFRESH = listOf(30 to "30 min", 60 to "1 hour", 120 to "2 hours")

@Composable
fun SettingsScreen(
    settings: Settings,
    onBack: () -> Unit,
    onUnits: (UnitSystem) -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onTempPalette: (TempPalette) -> Unit,
    onCardOrder: (List<HomeCard>) -> Unit,
    onCardHidden: (HomeCard, Boolean) -> Unit,
    onRefresh: (Int) -> Unit,
    onAlerts: (Boolean) -> Unit,
    onIconSet: (IconSet) -> Unit = {},
    onForecastModel: (ForecastModel) -> Unit = {},
    onWeatherBackground: (Boolean) -> Unit = {},
    onWidgetWeatherBackground: (Boolean) -> Unit = {},
    onHiddenSignals: (Set<Signal>) -> Unit = {},
    onGlanceChart: (GlanceChart) -> Unit = {},
    savedPlaces: List<Place> = emptyList(),
    onWidgetPlace: (String?) -> Unit = {},
) {
    var page by rememberSaveable { mutableStateOf<Page?>(null) }
    var sheet by rememberSaveable { mutableStateOf<Sheet?>(null) }
    val scroll = rememberScrollState()
    val toList = { page = null }
    BackHandler(enabled = page != null, onBack = toList)

    when (page) {
        Page.HomeCards -> HomeCardsPage(settings.cardOrder, settings.hiddenCards, onCardOrder, onCardHidden, toList)
        Page.Glance -> SettingsFrame("Huecast Glance", toList) {
            GlanceOptions(settings.hiddenSignals, settings.glanceChart, settings.units, onHiddenSignals, onGlanceChart)
        }
        Page.IconGuide -> IconGuidePage(settings.units, toList)
        null -> SettingsFrame("Settings", onBack, scroll) {
            val city = savedPlaces.find { it.id == settings.widgetPlaceId }?.name ?: "Current location"
            Group("App") {
                Rows(
                    { SettingsRow("Theme", settings.theme.name, { sheet = Sheet.Theme }) },
                    { SettingsRow("Background", BACKGROUNDS.label(settings.weatherBackground), { sheet = Sheet.Background }) },
                    {
                        SettingsRow("Temperature colours", settings.tempPalette.label, { sheet = Sheet.Palette }) {
                            PaletteBar(settings.tempPalette, Modifier.semantics { contentDescription = settings.tempPalette.label })
                        }
                    },
                    { SettingsRow("Weather icons", settings.iconSet.label, { sheet = Sheet.Icons }) },
                    {
                        val shown = settings.cardOrder.count { it !in settings.hiddenCards }
                        SettingsRow("Home cards", "$shown of ${settings.cardOrder.size}", { page = Page.HomeCards })
                    },
                )
            }
            Group("Forecast") {
                Rows(
                    { UnitsRow(settings.units, onUnits) },
                    { SettingsRow("Weather model", settings.forecastModel.label, { sheet = Sheet.Model }) },
                    { SwitchRow("Severe weather alerts", settings.alertNotifications, onAlerts) },
                )
            }
            Group("Widgets") {
                Rows(
                    { SettingsRow("City", city, { sheet = Sheet.City }) },
                    { SettingsRow("Background", BACKGROUNDS.label(settings.widgetWeatherBackground), { sheet = Sheet.WidgetBackground }) },
                    { SettingsRow("Refresh", REFRESH.label(settings.refreshMinutes), { sheet = Sheet.Refresh }) },
                    { SettingsRow("Huecast Glance", glanceValue(settings), { page = Page.Glance }) },
                )
            }
            Group("Help") { SettingsRow("Icons and colours", "", { page = Page.IconGuide }) }
            About { sheet = Sheet.About }
        }
    }

    val close = { sheet = null }
    when (sheet) {
        Sheet.Theme -> Choice(
            "Theme", THEMES, settings.theme, onTheme, close,
            detail = { if (it == ThemeMode.System) "Follows your phone's dark mode" else null },
        )
        Sheet.Background -> Choice(
            "Background", BACKGROUNDS, settings.weatherBackground, onWeatherBackground, close,
            help = "Weather matches the sky. Plain follows the theme.",
        )
        Sheet.Palette -> Choice(
            "Temperature colours", TempPalette.entries.map { it to it.label }, settings.tempPalette, onTempPalette, close,
            preview = { PaletteBar(it) },
        )
        Sheet.Icons -> Choice(
            "Weather icons", IconSet.entries.map { it to it.label }, settings.iconSet, onIconSet, close,
            preview = { IconPreview(it) },
        )
        Sheet.Model -> Choice(
            "Weather model", ForecastModel.entries.map { it to it.label }, settings.forecastModel, onForecastModel, close,
            detail = { it.detail },
            help = "Forecasts still come from Open-Meteo, which runs each weather model. Models with a shorter range show fewer days, and some do not provide chance of rain, UV or visibility. Air quality and alerts are not affected.",
        )
        Sheet.City -> Choice(
            "City", listOf<Pair<Place?, String>>(null to "Current location") + savedPlaces.map { it to it.name },
            savedPlaces.find { it.id == settings.widgetPlaceId }, { onWidgetPlace(it?.id) }, close,
            detail = { place ->
                if (place == null) "Your first saved city if location is off"
                else listOfNotNull(place.region, place.country).joinToString(", ").ifEmpty { null }
            },
            help = "Applies to all Huecast widgets. Add cities in the app's city list.",
        )
        Sheet.WidgetBackground -> Choice(
            "Background", BACKGROUNDS, settings.widgetWeatherBackground, onWidgetWeatherBackground, close,
            help = "Weather matches the sky. Plain follows your phone's dark mode.",
        )
        Sheet.Refresh -> Choice("Refresh", REFRESH, settings.refreshMinutes, onRefresh, close)
        Sheet.About -> ChoiceSheet(
            "Huecast 1.0", close,
            help = "Forecasts, air quality and city search by Open-Meteo.com (CC BY 4.0). " +
                "Alerts by MeteoAlarm (EUMETNET) and the US National Weather Service.",
        ) {}
        null -> {}
    }
}

@Composable
private fun About(onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = Tokens.Space.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Tokens.Space.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tokens.Space.sm)) {
            Logo()
            Text("Huecast", style = HuecastType.titleLg, color = Huecast.colors.text)
        }
        Text("Version 1.0 · About and data sources", style = HuecastType.small, color = Huecast.colors.textSecondary)
    }
}

@Composable
private fun Logo() {
    val sun = Huecast.colors.sun
    Image(
        painterResource(R.drawable.logo_line), contentDescription = null,
        modifier = Modifier.size(Tokens.Size.logoWidth, Tokens.Size.logoHeight).drawBehind {
            // The sun's place in logo_line.xml, which is 62 by 38.
            drawCircle(sun, radius = size.width * 10f / 62f, center = Offset(size.width * 38.5f / 62f, size.height * 10.4f / 38f))
        },
    )
}

/** A sheet with one row per option, closed by choosing one. */
@Composable
private fun <T> Choice(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    close: () -> Unit,
    help: String? = null,
    detail: (T) -> String? = { null },
    preview: (@Composable (T) -> Unit)? = null,
) {
    ChoiceSheet(title, close, help) {
        options.forEach { (value, label) ->
            SelectRow(
                label, value == selected, { onSelect(value); close() }, detail(value),
                preview?.let { draw -> { draw(value) } },
            )
        }
    }
}

private fun <T> List<Pair<T, String>>.label(value: T) = firstOrNull { it.first == value }?.second.orEmpty()

private fun glanceValue(s: Settings): String {
    val alerts = when (val n = Signal.alerts.count { it !in s.hiddenSignals }) {
        0 -> "No alerts"
        1 -> "1 alert"
        else -> "$n alerts"
    }
    val chart = when (s.glanceChart) {
        GlanceChart.Auto -> "auto chart"
        GlanceChart.Rain -> "rain chart"
        GlanceChart.Temperature -> "temperature chart"
    }
    return "$alerts, $chart"
}

/** The control moves below the name when both do not fit on one line. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnitsRow(units: UnitSystem, onUnits: (UnitSystem) -> Unit) {
    FlowRow(Modifier.fillMaxWidth().heightIn(min = Tokens.Size.hit), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Units", style = HuecastType.body, color = Huecast.colors.text, modifier = Modifier.align(Alignment.CenterVertically))
        Segmented(listOf("Metric" to UnitSystem.Metric, "Imperial" to UnitSystem.Imperial), units, onUnits)
    }
}

@Composable
private fun PaletteBar(palette: TempPalette, modifier: Modifier = Modifier) {
    Box(
        modifier
            .width(84.dp)
            .height(12.dp)
            .clip(CircleShape)
            .background(Brush.horizontalGradient(palette.stops.map { Color(it.second) })),
    )
}

@Composable
private fun IconPreview(set: IconSet) {
    Row {
        CompositionLocalProvider(LocalIconSet provides set) {
            listOf(Condition.Clear, Condition.PartlyCloudy, Condition.Rain, Condition.Thunderstorm).forEach {
                WeatherIcon(it, isDay = true, modifier = Modifier.size(Tokens.Size.weatherIconSm), animated = false)
            }
        }
    }
}
