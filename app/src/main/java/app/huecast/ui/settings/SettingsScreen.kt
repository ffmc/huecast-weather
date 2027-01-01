package app.huecast.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import app.huecast.BuildConfig
import app.huecast.data.Settings
import app.huecast.data.ThemeMode
import app.huecast.domain.ForecastModel
import app.huecast.domain.HomeCard
import app.huecast.data.UpdateCheck
import app.huecast.data.UpdateState
import app.huecast.domain.Place
import app.huecast.domain.Signal
import app.huecast.domain.ColorSet
import app.huecast.domain.UnitSystem
import app.huecast.ui.components.ChoiceSheet
import app.huecast.ui.components.Segmented
import app.huecast.ui.components.SelectRow
import app.huecast.ui.components.SettingsRow
import app.huecast.ui.components.SwitchRow
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens
import app.huecast.ui.theme.WeatherPalette

private enum class Page { HomeCards, Colors, Glance, Help, News }

private enum class Sheet { Theme, Model, City, Refresh }

private val THEMES = ThemeMode.entries.map { it to it.name }
private val PREVIEW = listOf(0.0, 8.0, 14.0, 20.0, 26.0, 33.0)

private fun themeBlocks(theme: ThemeMode) = listOfNotNull(
    Tokens.Dark.background.takeIf { theme != ThemeMode.Light }, Tokens.Light.background.takeIf { theme != ThemeMode.Dark },
)
private val REFRESH = listOf(30 to "30 min", 60 to "1 hour", 120 to "2 hours")

@Composable
fun SettingsScreen(
    settings: Settings,
    onBack: () -> Unit,
    onUnits: (UnitSystem) -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onColorSet: (ColorSet) -> Unit,
    onCardOrder: (List<HomeCard>) -> Unit,
    onCardHidden: (HomeCard, Boolean) -> Unit,
    onRefresh: (Int) -> Unit,
    onAlerts: (Boolean) -> Unit,
    onForecastModel: (ForecastModel) -> Unit = {},
    onHiddenSignals: (Set<Signal>) -> Unit = {},
    savedPlaces: List<Place> = emptyList(),
    onWidgetPlace: (String?) -> Unit = {},
    update: UpdateState? = null,
    updateCheck: UpdateCheck = UpdateCheck.None,
    updateActions: UpdateActions? = null,
) {
    var page by rememberSaveable { mutableStateOf<Page?>(null) }
    var sheet by rememberSaveable { mutableStateOf<Sheet?>(null) }
    val scroll = rememberScrollState()
    val toList = { page = null }
    var checked by remember { mutableStateOf(false) }
    LaunchedEffect(update != null) {
        if (update != null && checked) scroll.animateScrollTo(0)
        checked = false
    }
    BackHandler(enabled = page != null, onBack = toList)

    when (page) {
        Page.HomeCards -> HomeCardsPage(settings.cardOrder, settings.hiddenCards, onCardOrder, onCardHidden, toList)
        Page.Glance -> SettingsFrame("Huecast Glance", toList) {
            GlanceOptions(settings.hiddenSignals, settings.units, onHiddenSignals)
        }
        Page.Colors -> ColorsPage(settings.colorSet, onColorSet, toList)
        Page.Help -> HelpPage(settings.units, toList)
        Page.News -> NewsPage(toList)
        null -> SettingsFrame("Settings", onBack, scroll) {
            val city = savedPlaces.find { it.id == settings.widgetPlaceId }?.name ?: "Current location"
            if (update != null && updateActions != null) UpdateCard(update, updateActions)
            Group("Look") {
                Rows(
                    { SettingsRow("Theme", settings.theme.name, { sheet = Sheet.Theme }, blocks = themeBlocks(settings.theme)) },
                    { SettingsRow("Colours", settings.colorSet.short, { page = Page.Colors }, blocks = PREVIEW.map { WeatherPalette.temperature(it, settings.colorSet) }) },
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
                    { SettingsRow("Refresh", REFRESH.label(settings.refreshMinutes), { sheet = Sheet.Refresh }) },
                    { SettingsRow("Huecast Glance", glanceValue(settings), { page = Page.Glance }) },
                )
            }
            Group("Help") {
                Rows(
                    { SettingsRow(HELP_TITLE, "", { page = Page.Help }) },
                    { SettingsRow("What's new", BuildConfig.VERSION_NAME, { page = Page.News }) },
                    *listOfNotNull<@Composable () -> Unit>(
                        if (update != null || updateActions == null) null
                        else ({ SettingsRow("Check for updates", updateCheck.label, { checked = true; updateActions.check() }, opens = false) }),
                    ).toTypedArray(),
                )
            }
            About { page = Page.News }
        }
    }

    val close = { sheet = null }
    when (sheet) {
        Sheet.Theme -> Choice(
            "Theme", THEMES, settings.theme, onTheme, close,
            detail = { if (it == ThemeMode.System) "Follows your phone's dark mode" else null },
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
        Sheet.Refresh -> Choice("Refresh", REFRESH, settings.refreshMinutes, onRefresh, close)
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
        Text("Version ${BuildConfig.VERSION_NAME}", style = HuecastType.small, color = Huecast.colors.textSecondary)
    }
}

/** Clear sky, rain and temperature, in the places they have in ic_launcher_foreground.xml, from 29, 30.5. */
@Composable
private fun Logo() {
    val sun = Huecast.colors.sun
    Canvas(Modifier.size(Tokens.Size.logoWidth, Tokens.Size.logoHeight)) {
        val one = size.width / 50
        fun block(x: Float, y: Float, w: Float, brush: Brush, line: Float = 0f) = drawRoundRect(
            brush, Offset(x + line / 2, y + line / 2) * one, Size(w - line, 14 - line) * one, CornerRadius((3.5f - line / 2) * one),
            style = if (line > 0) Stroke(line * one) else Fill,
        )
        block(0f, 0f, 31f, SolidColor(sun), line = 3.6f)
        block(19f, 16.5f, 31f, SolidColor(Tokens.Ramp.rain[2]))
        block(0f, 33f, 50f, Brush.horizontalGradient(Tokens.Temperature.standard.subList(2, 7).map { Color(it.second) }))
    }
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
) {
    ChoiceSheet(title, close, help) {
        options.forEach { (value, label) ->
            SelectRow(
                label, value == selected, { onSelect(value); close() }, detail(value),
            )
        }
    }
}

private fun <T> List<Pair<T, String>>.label(value: T) = firstOrNull { it.first == value }?.second.orEmpty()

private fun glanceValue(s: Settings): String {
    return when (val n = Signal.alerts.count { it !in s.hiddenSignals }) {
        0 -> "No alerts"
        1 -> "1 alert"
        else -> "$n alerts"
    }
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
