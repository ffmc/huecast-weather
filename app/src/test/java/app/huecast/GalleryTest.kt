package app.huecast

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.GradientDrawable
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidget
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.huecast.domain.HomeCard
import app.huecast.domain.UnitFormatter
import app.huecast.domain.UnitSystem
import app.huecast.domain.WeatherBundle
import app.huecast.ui.components.DailyCard
import app.huecast.ui.components.DetailSheetContent
import app.huecast.ui.components.Formats
import app.huecast.ui.components.LocalFormats
import app.huecast.ui.home.HomeScaffold
import app.huecast.ui.home.WeatherPage
import app.huecast.ui.preview.SampleData
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastTheme
import app.huecast.ui.theme.Tokens
import app.huecast.ui.theme.WeatherPalette
import app.huecast.widget.DailyWidget
import app.huecast.widget.HuecastWidget
import app.huecast.widget.OutlookWidget
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The README pictures. docs/screenshots/refresh.sh turns them into docs/screenshots/. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h880dp-xxhdpi")
class GalleryTest {
    @get:Rule val compose = createComposeRule()

    private val formats = Formats(UnitFormatter(UnitSystem.Metric), is24h = true)

    private fun sunny(): WeatherBundle = SampleData.rainy().let { b ->
        val codes = listOf(0, 0, 1, 1, 2, 1, 0, 0)
        b.copy(
            current = b.current.copy(weatherCode = 0, humidity = 58, windSpeed = 11.0, windGust = 19.0, uvIndex = 2.0),
            minutely = b.minutely.map { it.copy(precipitation = 0.0) },
            hourly = b.hourly.mapIndexed { i, h -> h.copy(weatherCode = codes[i % 8], precipitation = 0.0, precipProbability = 0, windSpeed = 9.0 + i % 4) },
            daily = b.daily.mapIndexed { i, d -> if (i == 0) d.copy(weatherCode = 0, precipSum = 0.0, precipProbability = 0) else d },
            alerts = emptyList(),
        )
    }

    private val evening = SampleData.NOW + 11 * 3600

    private fun clearEvening(): WeatherBundle = sunny().let { b ->
        val hours = b.hourly.drop(11)
        b.copy(
            fetchedAt = evening - 120,
            current = b.current.copy(isDay = false, temperature = hours[0].temperature, feelsLike = hours[0].feelsLike, uvIndex = 0.0),
            minutely = emptyList(),
            hourly = hours.map { it.copy(weatherCode = if (it.isDay) it.weatherCode else 0) },
            yesterdayTemp = 11.0,
        )
    }

    private fun home(name: String, bundle: WeatherBundle, dark: Boolean, now: Long = SampleData.NOW) {
        compose.setContent {
            HuecastTheme(dark) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    val sky = WeatherPalette.appSky(bundle.current.condition, bundle.current.isDay, dark)
                    HomeScaffold("Porto", isCurrent = true, pageCount = 3, page = 0, skyFrom = sky.first, skyTo = sky.second, onLocations = {}, onSettings = {}) {
                        WeatherPage(bundle, now, refreshing = false, error = null, onRefresh = {})
                    }
                }
            }
        }
        shoot(name)
    }

    private fun shoot(name: String) = compose.onRoot().captureRoboImage("screenshots/gallery/$name.png")

    @Test fun homeRainDark() = home("home_rain_dark", SampleData.rainy(), true)
    @Test fun homeRainLight() = home("home_rain_light", SampleData.rainy(), false)
    @Test fun homeSunLight() = home("home_sun_light", sunny(), false)
    @Test fun homeEveningDark() = home("home_evening_dark", clearEvening(), true, evening)

    private fun sheet(card: HomeCard) {
        compose.setContent {
            HuecastTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    Box(Modifier.background(Huecast.colors.surface).padding(Tokens.Space.xl)) { DetailSheetContent(card, SampleData.rainy(), SampleData.NOW) }
                }
            }
        }
        shoot("sheet_${card.name.lowercase()}")
    }

    @Config(qualifiers = "w400dp-h1200dp-xxhdpi")
    @Test fun sheetPrecipitation() = sheet(HomeCard.Precipitation)
    @Config(qualifiers = "w400dp-h1200dp-xxhdpi")
    @Test fun sheetSun() = sheet(HomeCard.Sun)
    @Config(qualifiers = "w400dp-h1200dp-xxhdpi")
    @Test fun sheetAirQuality() = sheet(HomeCard.AirQuality)

    @Config(qualifiers = "w400dp-h900dp-xxhdpi")
    @Test fun daily() {
        compose.setContent {
            HuecastTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    Box(Modifier.background(Huecast.colors.background).padding(16.dp)) { DailyCard(SampleData.rainy(), SampleData.NOW, tenDays = false, onTenDays = {}) }
                }
            }
        }
        shoot("daily_list")
        compose.onNodeWithContentDescription("Show as lines").performClick()
        compose.waitForIdle()
        shoot("daily_lines")
    }

    /** One widget at the [sizes] and places given in dp, on one wallpaper. */
    private fun board(name: String, widget: () -> GlanceAppWidget, bundle: WeatherBundle, dark: Boolean, sizes: List<Triple<Pair<Int, Int>, Int, Int>>, plain: Boolean = false) {
        if (dark) RuntimeEnvironment.setQualifiers("+night")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val px = { dp: Int -> (dp * context.resources.displayMetrics.density).toInt() }
        val width = sizes.maxOf { it.second + it.first.first } + 2 * MARGIN
        val height = sizes.maxOf { it.third + it.first.second } + 2 * MARGIN
        val bmp = Bitmap.createBitmap(px(width), px(height), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val colors = if (dark) intArrayOf(0xFF2A3350.toInt(), 0xFF10131C.toInt()) else intArrayOf(0xFFB9CBE4.toInt(), 0xFFE9D9C4.toInt())
        GradientDrawable(GradientDrawable.Orientation.TL_BR, colors).apply { setBounds(0, 0, bmp.width, bmp.height); draw(canvas) }
        sizes.forEach { (size, x, y) ->
            val (w, h) = size
            val frame = FrameLayout(context)
            layOut(context, runBlocking { compose(context, widget(), widgetModel(bundle, plain = plain, light = plain && !dark), w, h) }, w, h, frame)
            canvas.save()
            canvas.translate(px(MARGIN + x).toFloat(), px(MARGIN + y).toFloat())
            frame.draw(canvas)
            canvas.restore()
        }
        bmp.captureRoboImage("screenshots/gallery/$name.png")
    }

    private val growing = listOf(
        Triple(110 to 110, 0, 0), Triple(170 to 250, 0, 130),
        Triple(360 to 110, 190, 0), Triple(360 to 250, 190, 130),
        Triple(360 to 380, 570, 0),
    )
    private fun hot() = ahead(peak = 34.0, evening = 27.0).let { b ->
        b.copy(
            current = b.current.copy(weatherCode = 0, temperature = 26.0, feelsLike = 27.0, humidity = 41),
            hourly = b.hourly.mapIndexed { i, h -> h.copy(weatherCode = 0, precipProbability = 0, temperature = if (i < 3) 27.0 + i else h.temperature) },
            daily = b.daily.mapIndexed { i, d -> if (i == 0) d.copy(tempMin = 19.0, tempMax = 34.0) else d },
        )
    }

    private fun one(w: Int, h: Int) = listOf(Triple(w to h, 0, 0))

    @Test fun hourlySizes() = board("hourly_sizes", ::HuecastWidget, SampleData.rainy(), true, growing)
    @Test fun dailySizes() = board("daily_sizes", ::DailyWidget, SampleData.rainy(), true, growing)
    @Test fun glanceSizes() = board("glance_sizes", ::OutlookWidget, wetAndWindy(), true, growing)

    @Test fun hourlyDark() = board("hourly_dark", ::HuecastWidget, sunny(), true, one(360, 170), plain = true)
    @Test fun hourlyLight() = board("hourly_light", ::HuecastWidget, sunny(), false, one(360, 170), plain = true)
    @Test fun hourlySky() = board("hourly_sky", ::HuecastWidget, sunny(), false, one(360, 170))
    @Test fun glanceWarning() = board("glance_warning", ::OutlookWidget, ahead(warning = true), true, one(360, 170))
    @Test fun glanceHeat() = board("glance_heat", ::OutlookWidget, hot(), false, one(360, 170))
    @Test fun glanceCalm() = board("glance_calm", ::OutlookWidget, ahead(), false, one(360, 170))

    private companion object { const val MARGIN = 24 }
}
