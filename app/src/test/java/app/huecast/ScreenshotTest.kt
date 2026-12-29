package app.huecast

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onRoot
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.compose
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.huecast.domain.UnitFormatter
import app.huecast.domain.UnitSystem
import app.huecast.domain.WeatherBundle
import app.huecast.ui.components.Formats
import app.huecast.ui.components.LocalFormats
import app.huecast.ui.home.HomeScaffold
import app.huecast.ui.home.WeatherPage
import app.huecast.ui.preview.SampleData
import app.huecast.domain.HomeCard
import app.huecast.ui.components.DetailSheetContent
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastTheme
import app.huecast.ui.theme.WeatherPalette
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the main screens and the widgets with sample data.
 * Run with: ./gradlew recordRoborazziDebug   (images land in app/screenshots/)
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h880dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val formats = Formats(UnitFormatter(UnitSystem.Metric), is24h = true)

    @Composable
    private fun Home(bundle: WeatherBundle, dark: Boolean, pages: Int = 3) {
        HuecastTheme(dark) {
            CompositionLocalProvider(LocalFormats provides formats) {
                val c = Huecast.colors
                val sky = WeatherPalette.appSky(bundle.current.condition, bundle.current.isDay, c.isDark)
                HomeScaffold(
                    title = bundle.place.name,
                    isCurrent = bundle.place.isCurrentLocation,
                    pageCount = pages,
                    page = 0,
                    skyFrom = sky.first,
                    skyTo = sky.second,
                    onLocations = {},
                    onSettings = {},
                ) {
                    WeatherPage(bundle, SampleData.NOW, refreshing = false, error = null, onRefresh = {})
                }
            }
        }
    }

    private fun shoot(name: String) = compose.onRoot().captureRoboImage("screenshots/$name.png")

    @Test fun homeRainyDark() {
        compose.setContent { Home(SampleData.rainy(), dark = true) }
        shoot("home_rainy_dark")
    }

    @Test fun homeRainyLight() {
        compose.setContent { Home(SampleData.rainy(), dark = false) }
        shoot("home_rainy_light")
    }

    @Test fun homeHeavyRainDark() {
        compose.setContent { Home(heavyRain(), dark = true) }
        shoot("home_heavy_rain_dark")
    }

    @Config(qualifiers = "w400dp-h1300dp-xxhdpi")
    @Test fun homeBigFontDark() {
        RuntimeEnvironment.setFontScale(1.3f)
        compose.setContent { Home(heavyRain(), dark = true) }
        shoot("home_bigfont_dark")
    }

    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetPrecipitationHeavy() = sheet(HomeCard.Precipitation, heavyRain(), "sheet_precipitation_heavy_dark")

    /** A forecast with only [n] hours left, as after about two days offline. */
    @Config(qualifiers = "w400dp-h2900dp-xxhdpi")
    @Test fun homeOneHourLeft() {
        compose.setContent { Home(hoursLeft(1), dark = true) }
        shoot("home_one_hour_left_dark")
    }

    @Test fun homeNoHoursLeft() {
        compose.setContent { Home(hoursLeft(0), dark = true) }
        compose.onRoot().assertExists()
    }

    @Test fun sheetsWithNoHoursLeft() {
        var card by androidx.compose.runtime.mutableStateOf(HomeCard.entries.first())
        compose.setContent {
            HuecastTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) { DetailSheetContent(card, hoursLeft(0), SampleData.NOW) }
            }
        }
        HomeCard.entries.forEach { card = it; compose.waitForIdle() }
    }

    @Test fun homeHiddenCardsDark() {
        compose.setContent {
            HuecastTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    Box(Modifier.background(Huecast.colors.background)) {
                        WeatherPage(
                            SampleData.rainy(), SampleData.NOW, refreshing = false, error = null, onRefresh = {},
                            dismissedAlerts = SampleData.rainy().alerts.map { it.id }.toSet() +
                                "nexthour:${SampleData.rainy().place.id}:${SampleData.NOW / 10800}",
                        )
                    }
                }
            }
        }
        shoot("home_hidden_cards_dark")
    }

    @Test fun homeClearNightDark() {
        compose.setContent { Home(SampleData.clearNight(), dark = true) }
        shoot("home_clear_night_dark")
    }

    @Config(qualifiers = "w400dp-h2900dp-xxhdpi")
    @Test fun fullPageDark() {
        compose.setContent { Home(SampleData.rainy(), dark = true) }
        shoot("full_page_dark")
    }

    @Config(qualifiers = "w400dp-h2900dp-xxhdpi")
    @Test fun fullPageLight() {
        compose.setContent { Home(SampleData.rainy(), dark = false) }
        shoot("full_page_light")
    }

    @Config(qualifiers = "w400dp-h2900dp-xxhdpi")
    @Test fun dayDetailsDark() {
        compose.setContent { Home(SampleData.rainy(), dark = true) }
        compose.onNodeWithText("Mon").performClick()
        shoot("day_details_dark")
    }

    @Test fun homeClearDayDark() {
        val b = SampleData.rainy()
        compose.setContent { Home(b.copy(current = b.current.copy(weatherCode = 0, isDay = true)), dark = true) }
        shoot("home_clear_day_dark")
    }

    @Test fun homeClearDayLight() {
        val b = SampleData.rainy()
        compose.setContent { Home(b.copy(current = b.current.copy(weatherCode = 0, isDay = true)), dark = false) }
        shoot("home_clear_day_light")
    }

    private val warningsNow = at("2026-12-29T20:00Z")

    private fun warnings() = portoWarnings(warningsNow) + app.huecast.domain.WeatherAlert(
        "rain", "Yellow Rain Warning", description = "Precipitation sometimes HEAVY.", severity = app.huecast.domain.Severity.Moderate,
        onset = at("2026-12-30T15:00Z"), expires = at("2026-12-31T12:00Z"), source = "IPMA",
    )

    private fun signs(name: String, dark: Boolean, fontScale: Float = 1f, alerts: List<app.huecast.domain.WeatherAlert> = warnings()) {
        val b = SampleData.rainy().copy(alerts = alerts, utcOffsetSeconds = 0)
        compose.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current.density
            HuecastTheme(dark) {
                CompositionLocalProvider(
                    LocalFormats provides formats,
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density, fontScale),
                ) {
                    androidx.compose.foundation.layout.Box(Modifier.background(Huecast.colors.background)) {
                        app.huecast.ui.home.WeatherPage(
                            b, warningsNow, refreshing = false, error = null, onRefresh = {},
                            dismissedAlerts = setOf("nexthour:${b.place.id}:${warningsNow / 10800}"),
                        )
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(2000)
        shoot(name)
    }

    @Test fun signsLargeFont() = signs("signs_large_font", dark = false, fontScale = 1.8f)
    @Test fun signsEveryHazard() = signs(
        "signs_every_hazard", dark = false,
        alerts = app.huecast.domain.Hazard.entries.mapIndexed { i, h ->
            app.huecast.domain.WeatherAlert(h.name, h.label, severity = app.huecast.domain.Severity.Moderate, onset = warningsNow + i / 7 * 86400, expires = warningsNow + i / 7 * 86400 + 3600, source = "test", hazard = h)
        },
    )

    private fun warningsSheet(name: String, dark: Boolean, open: Boolean, fontScale: Float = 1f, alerts: List<app.huecast.domain.WeatherAlert> = warnings()) {
        val time = app.huecast.domain.TimeFormat(0, true)
        compose.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current.density
            HuecastTheme(dark) {
                CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density, fontScale)) {
                    androidx.compose.foundation.layout.Column(
                        Modifier.background(Huecast.colors.surface).padding(app.huecast.ui.theme.Tokens.Space.xl),
                    ) {
                        app.huecast.ui.components.AlertsSheetContent(
                            app.huecast.domain.warningTimelines(alerts, warningsNow), app.huecast.domain.Hazard.Coast.takeIf { open }, time, warningsNow,
                        )
                    }
                }
            }
        }
        shoot(name)
    }

    @Test fun warningsSheetClosedLight() = warningsSheet("warnings_sheet_light", dark = false, open = false)
    @Test fun warningsSheetOpenLight() = warningsSheet("warnings_sheet_open_light", dark = false, open = true)
    @Test fun warningsSheetClosedDark() = warningsSheet("warnings_sheet_dark", dark = true, open = false)
    @Test fun warningsSheetOpenDark() = warningsSheet("warnings_sheet_open_dark", dark = true, open = true)
    @Test fun warningsSheetOneLight() = warningsSheet("warnings_sheet_one_light", dark = false, open = true, alerts = portoWarnings(warningsNow))
    @Test fun warningsSheetLargeFont() = warningsSheet("warnings_sheet_large_font", dark = false, open = true, fontScale = 1.8f)
    @Test fun signsJoined() = signs("signs_joined", dark = true, alerts = portoWarnings(warningsNow))

    @Test fun signsDark() = signs("signs_dark", dark = true)
    @Test fun signsLight() = signs("signs_light", dark = false)

    private fun dailyList(name: String, days: (List<app.huecast.domain.StripHour>) -> List<app.huecast.domain.StripHour> = { it }) {
        val b = SampleData.rainy()
        compose.setContent {
            HuecastTheme(false) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    androidx.compose.foundation.layout.Box(Modifier.background(Huecast.colors.background).padding(16.dp)) {
                        app.huecast.ui.components.DailyCard(b.copy(stripHours = days(b.stripHours)), SampleData.NOW, tenDays = false, onTenDays = {})
                    }
                }
            }
        }
        shoot(name)
    }

    @Config(qualifiers = "w360dp-h480dp-xxhdpi")
    @Test fun dailyListNarrow() = dailyList("daily_list_narrow_light")

    @Config(qualifiers = "w412dp-h480dp-xxhdpi")
    @Test fun dailyListShortForecast() = dailyList("daily_list_short_light") { it.take(3 * 24 + 9) }

    @Config(qualifiers = "w400dp-h760dp-xxhdpi")
    @Test fun dailyLineView() {
        compose.setContent {
            HuecastTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    androidx.compose.foundation.layout.Box(Modifier.background(Huecast.colors.background).padding(16.dp)) {
                        app.huecast.ui.components.DailyCard(SampleData.rainy(), SampleData.NOW, tenDays = true, onTenDays = {})
                    }
                }
            }
        }
        shoot("daily_list_dark")
        compose.onNodeWithContentDescription("Show as lines").performClick()
        compose.waitForIdle()
        shoot("daily_line_dark")
    }

    private fun sheet(card: HomeCard, bundle: WeatherBundle = SampleData.rainy(), name: String = "sheet_${card.name.lowercase()}_dark") {
        compose.setContent {
            HuecastTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    androidx.compose.foundation.layout.Box(Modifier.background(Huecast.colors.surface).padding(horizontal = app.huecast.ui.theme.Tokens.Space.xl)) {
                        DetailSheetContent(card, bundle, SampleData.NOW)
                    }
                }
            }
        }
        shoot(name)
    }

    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetWind() = sheet(HomeCard.Wind)
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetPrecipitation() = sheet(HomeCard.Precipitation)
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetHumidity() = sheet(HomeCard.Humidity)
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetUv() = sheet(HomeCard.Uv)
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetFeelsLike() = sheet(HomeCard.FeelsLike)
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetPressure() = sheet(HomeCard.Pressure)
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetVisibility() = sheet(HomeCard.Visibility)
    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun sheetAirQuality() = sheet(HomeCard.AirQuality)
    @Config(qualifiers = "w400dp-h1000dp-xxhdpi")
    @Test fun sheetSun() = sheet(HomeCard.Sun)
    @Config(qualifiers = "w400dp-h1000dp-xxhdpi")
    @Test fun sheetMoon() = sheet(HomeCard.Moon)

    private fun settings(dark: Boolean = true) {
        compose.setContent {
            HuecastTheme(dark) {
                app.huecast.ui.settings.SettingsScreen(
                    app.huecast.data.Settings(widgetPlaceId = "porto"), {}, {}, {}, {}, {}, { _, _ -> }, {}, {},
                    savedPlaces = listOf(app.huecast.domain.Place("porto", "Porto", "Porto", country = "Portugal", latitude = 41.15, longitude = -8.61)),
                )
            }
        }
    }

    @Test fun settingsDark() {
        settings()
        shoot("settings_dark")
    }

    @Test fun settingsLight() {
        settings(dark = false)
        shoot("settings_light")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test fun settingsThemeSheetDark() {
        settings()
        compose.onNodeWithText("Theme").performClick()
        compose.waitForIdle()
        captureScreenRoboImage("screenshots/settings_theme_sheet_dark.png")
    }

    @Test fun settingsAboutDark() {
        settings()
        compose.onNodeWithText("Huecast").performScrollTo()
        shoot("settings_about_dark")
    }

    @Test fun settingsAboutLight() {
        settings(dark = false)
        compose.onNodeWithText("Huecast").performScrollTo()
        shoot("settings_about_light")
    }

    @Test fun settingsHomeCardsDark() {
        settings()
        compose.onNodeWithText("Home cards").performClick()
        shoot("settings_home_cards_dark")
    }

    @Test fun settingsGlanceDark() {
        settings()
        compose.onNodeWithText("Huecast Glance").performClick()
        shoot("settings_glance_dark")
    }

    @Test fun forecastConfigDark() {
        compose.setContent { HuecastTheme(true) { app.huecast.widget.ForecastConfig("Huecast Hourly") {} } }
        shoot("forecast_config_dark")
    }

    @Test fun outlookConfigLight() {
        compose.setContent { HuecastTheme(false) { app.huecast.widget.OutlookConfig(setOf(app.huecast.domain.Signal.Drop), app.huecast.domain.GlanceChart.Auto, UnitSystem.Metric, {}, {}) {} } }
        shoot("outlook_config_light")
    }

    @Test fun citiesDark() {
        val cities = listOf("Porto" to "Porto", "Braga" to "Braga", "Faro" to "Faro")
            .map { (name, region) -> app.huecast.domain.Place(name, name, region, country = "Portugal", latitude = 41.15, longitude = -8.61) }
        compose.setContent {
            HuecastTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    Box(Modifier.background(Huecast.colors.background).padding(16.dp)) {
                        app.huecast.ui.locations.ReorderableSaved(cities, mapOf("Porto" to SampleData.rainy()), {}, {}, {})
                    }
                }
            }
        }
        shoot("cities_dark")
    }

    private fun controls(dark: Boolean) {
        compose.setContent {
            HuecastTheme(dark) {
                androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.background(app.huecast.ui.theme.Huecast.colors.background).padding(16.dp)) {
                    app.huecast.ui.components.HuecastCard {
                        app.huecast.ui.components.SwitchRow("Severe weather alerts", true, {}, "Official warnings")
                        app.huecast.ui.components.SwitchRow("Strong gusts", false, {}, "50 km/h or more")
                        app.huecast.ui.components.SwitchRow("Not available", true, {}, "Disabled", enabled = false)
                        app.huecast.ui.components.Segmented(listOf("Metric" to 0, "Imperial" to 1), 0, {})
                        app.huecast.ui.components.Segmented(listOf("System" to 0, "Light" to 1, "Dark" to 2), 0, {}, full = true)
                        app.huecast.ui.components.IconSegmented(listOf(R.drawable.ic_view_list to "List", R.drawable.ic_view_line to "Lines"), 0, {})
                        app.huecast.ui.components.SelectRow("Best match", true, {}, "Picks the best model for your location")
                        app.huecast.ui.components.SelectRow("ECMWF", false, {}, "European centre, global, 10 days")
                        app.huecast.ui.components.SettingsRow("City", "Porto", {})
                        app.huecast.ui.components.PrimaryButton("Done", {})
                    }
                }
            }
        }
        shoot("controls_" + if (dark) "dark" else "light")
    }

    @Test fun controlsDark() = controls(true)
    @Test fun controlsLight() = controls(false)

    @Config(qualifiers = "w400dp-h2900dp-xxhdpi")
    @Test fun homeDryDark() {
        compose.setContent { Home(dry(), dark = true) }
        shoot("home_dry_dark")
    }
}

internal fun heavyRain(): WeatherBundle {
    val b = SampleData.rainy()
    val first = b.hourly.indexOfFirst { it.time + 3600 > SampleData.NOW + 60 } + 1
    val mm = listOf(0.05, 2.5, 7.6, 12.0)
    return b.copy(hourly = b.hourly.mapIndexed { i, h -> mm.getOrNull(i - first)?.let { h.copy(precipitation = it) } ?: h })
}

internal fun dry(): WeatherBundle {
    val b = SampleData.rainy()
    return b.copy(hourly = b.hourly.map { it.copy(precipitation = 0.0) })
}

internal fun hoursLeft(n: Int): WeatherBundle {
    val b = SampleData.rainy()
    return b.copy(hourly = b.hourly.filter { it.time + 3600 > SampleData.NOW + 60 }.take(n))
}
