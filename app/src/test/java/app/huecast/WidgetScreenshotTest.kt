package app.huecast

import android.app.Application
import android.content.Context
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.huecast.domain.TimeFormat
import app.huecast.domain.UnitFormatter
import app.huecast.domain.UnitSystem
import app.huecast.domain.WeatherBundle
import app.huecast.ui.preview.SampleData
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.Tokens
import app.huecast.widget.DailyWidget
import app.huecast.widget.HuecastWidget
import app.huecast.widget.OutlookWidget
import app.huecast.widget.WidgetModel
import com.github.takahirom.roborazzi.captureRoboImage
import java.util.Locale
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Wraps a Huecast widget so it renders a fixed model instead of loading data. */
private class Fixed(private val inner: GlanceAppWidget, private val model: WidgetModel, private val swapped: Boolean) : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent { if (inner is OutlookWidget) inner.Frame(model) else (inner as HuecastWidget).Frame(model, swapped) }
    }
}

/** What one widget shows at one size. */
class Shown(val root: View, val fontScale: Float) {
    private val views: List<View> = root.tree()
    val texts: List<TextView> = views.filterIsInstance<TextView>()
    val iconViews: List<ImageView> = views.filterIsInstance<ImageView>().filter { it.contentDescription != null }
    val icons: List<String> = iconViews.map { it.contentDescription.toString() }
    /** By chart height: whether a band just below the weather icons, whichever of their two sizes is drawn, is empty. Read now, because a sweep drops the drawings. */
    val iconGaps: Map<Int, Boolean> = iconViews.filter { ", " in it.contentDescription }.associate { view ->
        val chart = (view.drawable as BitmapDrawable).bitmap
        val pixels = IntArray(chart.width * chart.height).also { chart.getPixels(it, 0, chart.width, 0, 0, chart.width, chart.height) }
        chart.height / 3 to Tokens.Widget.weatherIcons.drop(1).any { icon ->
            val from = (1 + icon) * 3 + 1
            (from until from + 4 * 3).all { y -> y < chart.height && (0 until chart.width).all { pixels[y * chart.width + it] ushr 24 < 24 } }
        }
    }
    private val display = DisplayMetrics().apply { setTo(root.resources.displayMetrics) }

    /** A text size in px, at the font size this was drawn with. */
    fun px(sp: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp.toFloat(), display)

    /** Position in the widget, in px. */
    fun bounds(v: View) = Rect(0, 0, v.width, v.height).also { (root as ViewGroup).offsetDescendantRectToMyCoords(v, it) }

    /** The texts in the smallest group around [icon] that has any. */
    fun textsBeside(icon: ImageView): List<TextView> =
        generateSequence(icon.parent as? View) { it.parent as? View }.map { it.tree().filterIsInstance<TextView>() }.first { it.isNotEmpty() }
    fun beside(icon: ImageView): String = textsBeside(icon).joinToString(" ") { it.text }
}

private fun View.tree(): List<View> = listOf(this) + if (this is ViewGroup) (0 until childCount).flatMap { getChildAt(it).tree() } else emptyList()

@OptIn(ExperimentalGlanceRemoteViewsApi::class)
internal suspend fun compose(context: Context, inner: GlanceAppWidget, model: WidgetModel, w: Int, h: Int, swapped: Boolean = false): RemoteViews =
    Fixed(inner, model, swapped).compose(context, size = DpSize(w.dp, h.dp))

/** Puts [views] in [frame] at the widget's exact size. */
internal fun layOut(context: Context, views: RemoteViews, w: Int, h: Int, frame: FrameLayout): View {
    val density = context.resources.displayMetrics.density
    val child = views.apply(context, frame)
    frame.addView(child, FrameLayout.LayoutParams((w * density).toInt(), (h * density).toInt()))
    val spec = { px: Int -> View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY) }
    val fw = (w * density).toInt() + frame.paddingLeft + frame.paddingRight
    val fh = (h * density).toInt() + frame.paddingTop + frame.paddingBottom
    frame.measure(spec(fw), spec(fh))
    frame.layout(0, 0, fw, fh)
    return child
}

internal fun widgetModel(bundle: WeatherBundle, system: UnitSystem = UnitSystem.Metric, palette: app.huecast.domain.TempPalette = app.huecast.domain.TempPalette.Current, iconSet: app.huecast.domain.IconSet = app.huecast.domain.IconSet.Soft, plain: Boolean = false, light: Boolean = false, chart: app.huecast.domain.GlanceChart = app.huecast.domain.GlanceChart.Auto) = WidgetModel(
    bundle, SampleData.NOW + 60, UnitFormatter(system),
    TimeFormat(bundle.utcOffsetSeconds, true, Locale.UK), palette, iconSet, plain, light, glanceChart = chart,
)

fun widgetViews(widget: GlanceAppWidget, w: Int, h: Int, fontScale: Float = 1f, daily: Boolean = false): Shown =
    widgetViews(widget, listOf(w to h), fontScale, daily, SampleData.rainy()).single()

/** Many sizes at once, because Glance waits 200 ms before each drawing. */
internal fun widgetViews(widget: GlanceAppWidget, sizes: List<Pair<Int, Int>>, fontScale: Float, daily: Boolean, bundle: WeatherBundle, swapped: Boolean = false): List<Shown> {
    RuntimeEnvironment.setFontScale(fontScale)
    val context = ApplicationProvider.getApplicationContext<Context>()
    val model = widgetModel(bundle)
    return sizes.chunked(40).flatMap { some ->
        // The bitmaps are outside the Java heap, so nothing else makes it collect them.
        System.gc()
        runBlocking { some.map { (w, h) -> async { compose(context, if (daily) DailyWidget() else widget, model, w, h, swapped) } }.awaitAll() }.zip(some) { views, (w, h) ->
            Shown(layOut(context, views, w, h, FrameLayout(context)), fontScale).also { shown ->
                // A sweep keeps hundreds of these, so the drawings must go.
                shown.root.tree().filterIsInstance<ImageView>().forEach { it.setImageDrawable(null) }
            }
        }
    }
}

/** Overcast morning with rain, gusts, heat, a drop or a warning ahead, as asked. */
internal fun ahead(rain: Boolean = false, gust: Double = 34.0, peak: Double = 18.0, evening: Double = 13.0, warning: Boolean = false): WeatherBundle {
    val b = SampleData.rainy()
    val mm = mapOf(2 to 0.6, 3 to 0.9, 4 to 0.5, 5 to 0.3, 6 to 0.1)
    return b.copy(
        current = b.current.copy(windGust = 34.0),
        minutely = b.minutely.map { it.copy(precipitation = 0.0) },
        hourly = b.hourly.mapIndexed { i, h ->
            val wet = if (rain) mm[i] ?: 0.0 else 0.0
            h.copy(
                precipitation = wet, precipProbability = if (wet > 0) 85 else 10, weatherCode = if (wet > 0) 61 else 3,
                temperature = if (i in 3..7) peak else if (i > 7) evening else 14.0,
                windGust = if (i in 4..7) gust - (i - 5) * (i - 5) else minOf(gust, 34.0) - i % 4,
            )
        },
        alerts = if (warning) listOf(b.alerts.first().copy(event = "Orange wind warning", severity = app.huecast.domain.Severity.Severe, onset = SampleData.NOW + 2 * 3600, expires = SampleData.NOW + 20 * 3600)) else emptyList(),
    )
}

internal fun wetAndWindy() = ahead(rain = true, gust = 55.0)

/** Renders the widgets with sample data, next to the screens of [ScreenshotTest]. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h880dp-xxhdpi")
class WidgetScreenshotTest {
    internal fun widget(name: String, inner: GlanceAppWidget, w: Int, h: Int, dark: Boolean, palette: app.huecast.domain.TempPalette = app.huecast.domain.TempPalette.Current, daily: Boolean = false, fontScale: Float = 1f, bundle: WeatherBundle = SampleData.rainy(), system: UnitSystem = UnitSystem.Metric, iconSet: app.huecast.domain.IconSet = app.huecast.domain.IconSet.Soft, plain: Boolean = false, chart: app.huecast.domain.GlanceChart = app.huecast.domain.GlanceChart.Auto, swapped: Boolean = false) {
        RuntimeEnvironment.setFontScale(fontScale)
        if (dark) RuntimeEnvironment.setQualifiers("+night")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val model = widgetModel(bundle, system, palette, iconSet, plain, plain && !dark, chart)
        val density = context.resources.displayMetrics.density
        val pad = (20 * density).toInt()
        val frame = FrameLayout(context).apply {
            // A soft "wallpaper" so the widget's rounded card reads as it would on a home screen.
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                if (dark) intArrayOf(0xFF1D2433.toInt(), 0xFF0B0E14.toInt()) else intArrayOf(0xFFB9CBE4.toInt(), 0xFFE9D9C4.toInt()),
            )
            setPadding(pad, pad, pad, pad)
        }
        layOut(context, runBlocking { compose(context, if (daily) DailyWidget() else inner, model, w, h, swapped) }, w, h, frame)
        val bmp = android.graphics.Bitmap.createBitmap(frame.width, frame.height, android.graphics.Bitmap.Config.ARGB_8888)
        frame.draw(android.graphics.Canvas(bmp))
        bmp.captureRoboImage("screenshots/$name.png")
    }

    @Test fun widgetSwappedDark() = widget("widget_swapped_dark", HuecastWidget(), 360, 170, true, swapped = true)
    @Test fun widgetDailySwappedDark() = widget("widget_daily_swapped_dark", HuecastWidget(), 360, 170, true, daily = true, swapped = true)
    @Test fun widgetPlainDark() = widget("widget_plain_dark", HuecastWidget(), 360, 170, true, plain = true)
    @Test fun widgetPlainLight() = widget("widget_plain_light", HuecastWidget(), 360, 170, false, plain = true)
    @Test fun widgetPlainLightLarge() = widget("widget_plain_light_large", HuecastWidget(), 360, 380, false, plain = true)
    @Test fun widgetHeavyRainDark() = widget("widget_heavy_rain_dark", HuecastWidget(), 360, 170, true, bundle = heavyRain())
    @Test fun widgetNarrowMediumDark() = widget("widget_narrow_medium_dark", HuecastWidget(), 260, 170, true)
    @Test fun widgetOutlineDark() = widget("widget_outline_dark", HuecastWidget(), 360, 170, true, iconSet = app.huecast.domain.IconSet.Outline)
    @Test fun widgetVividDark() = widget("widget_vivid_dark", HuecastWidget(), 360, 170, true, iconSet = app.huecast.domain.IconSet.Vivid, daily = true)
    @Test fun widgetMonoDark() = widget("widget_mono_dark", HuecastWidget(), 360, 170, true, iconSet = app.huecast.domain.IconSet.Mono, daily = true)
    @Test fun widgetDryDark() = widget("widget_dry_dark", HuecastWidget(), 360, 170, true, bundle = dry())

    private fun drop() = dry().let { b -> b.copy(hourly = b.hourly.map { h -> h.copy(temperature = listOf(13.0, 11.0, 9.0, 9.0, 8.0, 7.0)[((h.time - SampleData.NOW) / 3600).coerceIn(0, 5).toInt()]) }) }
    @Test fun widgetDropDark() = widget("widget_drop_dark", HuecastWidget(), 437, 190, true, bundle = drop())
    @Test fun widgetDropCompactDark() = widget("widget_drop_compact_dark", HuecastWidget(), 360, 140, true, bundle = drop())
    @Test fun widgetImperialDark() = widget("widget_imperial_dark", HuecastWidget(), 360, 170, true, system = UnitSystem.Imperial)
    @Test fun widgetCompactDailyDark() = widget("widget_compact_daily_dark", HuecastWidget(), 330, 110, true, daily = true)
    @Test fun widgetMediumSunsetDark() = widget("widget_medium_sunset_dark", HuecastWidget(), 360, 170, true, app.huecast.domain.TempPalette.Sunset)
    @Test fun widgetSmallLight() = widget("widget_small_light", HuecastWidget(), 170, 170, false)
    @Test fun widgetSmallDark() = widget("widget_small_dark", HuecastWidget(), 170, 170, true)
    @Test fun widgetTallDark() = widget("widget_tall_dark", HuecastWidget(), 170, 380, true)
    @Test fun widgetCompactDark() = widget("widget_compact_dark", HuecastWidget(), 330, 110, true)
    @Test fun widgetCompactLowDark() = widget("widget_compact_low_dark", HuecastWidget(), 330, 90, true)
    @Test fun widgetMediumLight() = widget("widget_medium_light", HuecastWidget(), 360, 170, false)
    @Test fun widgetMediumDailyDark() = widget("widget_medium_daily_dark", HuecastWidget(), 360, 170, true, daily = true)
    @Test fun dailyLargeDark() = widget("widget_daily_large_dark", HuecastWidget(), 360, 360, true, daily = true)
    @Test fun dailyLarge220() = widget("widget_daily_220_dark", HuecastWidget(), 360, 220, true, daily = true)
    @Test fun dailyLarge270() = widget("widget_daily_270_dark", HuecastWidget(), 360, 270, true, daily = true)
    @Test fun dailyLarge310() = widget("widget_daily_310_light", HuecastWidget(), 360, 310, false, daily = true, plain = true)
    @Test fun dailyLarge400() = widget("widget_daily_400_dark", HuecastWidget(), 360, 400, true, daily = true)
    @Test fun dailyLarge400Dry() = widget("widget_daily_400_dry_dark", HuecastWidget(), 360, 400, true, daily = true, bundle = dry().let { b -> b.copy(daily = b.daily.map { it.copy(precipSum = 0.0, precipProbability = 0) }) })
    private fun wetDays() = heavyRain().let { b -> b.copy(daily = b.daily.mapIndexed { i, d -> d.copy(precipSum = listOf(12.0, 3.4, 0.4, 28.0, 14.0, 0.0, 9.0)[i % 7], precipProbability = listOf(90, 60, 30, 100, 90, 5, 70)[i % 7]) }) }
    @Test fun dailyLarge400Wet() = widget("widget_daily_400_wet_light", HuecastWidget(), 374, 420, false, daily = true, plain = true, bundle = wetDays())
    @Test fun dailyLarge290ClearWet() = widget("widget_daily_290_clear_wet_dark", HuecastWidget(), 360, 290, true, daily = true, bundle = wetDays().let { b -> b.copy(current = b.current.copy(weatherCode = 0)) })
    @Test fun dailyLarge290PlainWet() = widget("widget_daily_290_plain_wet_dark", HuecastWidget(), 360, 290, true, daily = true, plain = true, bundle = wetDays())
    @Test fun dailyLarge290Wet() = widget("widget_daily_290_wet_dark", HuecastWidget(), 360, 290, true, daily = true, bundle = wetDays())
    @Test fun dailyLargeBigFont() = widget("widget_daily_large_bigfont_dark", HuecastWidget(), 360, 480, true, daily = true, fontScale = 1.3f)
    @Test fun dailyLarge270BigFont() = widget("widget_daily_270_bigfont_dark", HuecastWidget(), 360, 270, true, daily = true, fontScale = 1.3f)
    @Test fun dailySmallDark() = widget("widget_daily_small_dark", HuecastWidget(), 170, 170, true, daily = true)
    @Test fun dailyTallDark() = widget("widget_daily_tall_dark", HuecastWidget(), 170, 380, true, daily = true)
    @Test fun dailyBigFontDark() = widget("widget_daily_bigfont_dark", HuecastWidget(), 360, 170, true, daily = true, fontScale = 1.3f)
    @Test fun dailyImperialDark() = widget("widget_daily_imperial_dark", HuecastWidget(), 360, 170, true, daily = true, system = UnitSystem.Imperial)
    @Test fun dailyPlainLight() = widget("widget_daily_plain_light", HuecastWidget(), 360, 170, false, daily = true, plain = true)
    @Test fun widgetTinyDark() = widget("widget_tiny_dark", HuecastWidget(), 110, 110, true)
    @Test fun widgetNarrowWideDark() = widget("widget_narrow_wide_dark", HuecastWidget(), 250, 120, true)
    @Test fun widgetNarrowTallDark() = widget("widget_narrow_tall_dark", HuecastWidget(), 120, 250, true)
    @Test fun widgetMediumBigFontDark() = widget("widget_medium_bigfont_dark", HuecastWidget(), 360, 170, true, fontScale = 1.3f)
    @Test fun widgetCompactBigFontDark() = widget("widget_compact_bigfont_dark", HuecastWidget(), 330, 110, true, fontScale = 1.3f)
    @Test fun widgetSmallBigFontDark() = widget("widget_small_bigfont_dark", HuecastWidget(), 170, 170, true, fontScale = 1.3f)
    @Test fun widgetPhoneDark() = widget("widget_phone_dark", HuecastWidget(), 374, 163, true)
    @Test fun widgetMediumDark() = widget("widget_medium_dark", HuecastWidget(), 360, 170, true)
    @Test fun widgetWideTallDark() = widget("widget_wide_tall_dark", HuecastWidget(), 360, 250, true)
    @Test fun widgetLargeLight() = widget("widget_large_light", HuecastWidget(), 360, 380, false)
    @Test fun widgetLargeBigFontDark() = widget("widget_large_bigfont_dark", HuecastWidget(), 360, 480, true, fontScale = 1.3f)
    @Test fun widgetLargeImperialDark() = widget("widget_large_imperial_dark", HuecastWidget(), 360, 480, true, system = UnitSystem.Imperial)
    @Test fun widgetLargeNarrowDark() = widget("widget_large_narrow_dark", HuecastWidget(), 290, 380, true)
    @Test fun widgetLargeDark() = widget("widget_large_dark", HuecastWidget(), 360, 380, true)

    private fun outlook(name: String, w: Int, h: Int, dark: Boolean, bundle: WeatherBundle, fontScale: Float = 1f, system: UnitSystem = UnitSystem.Metric, chart: app.huecast.domain.GlanceChart = app.huecast.domain.GlanceChart.Auto) =
        widget("outlook_$name", OutlookWidget(), w, h, dark, bundle = bundle, fontScale = fontScale, system = system, chart = chart)

    @Test fun outlookMediumRainDark() = outlook("medium_rain_dark", 360, 170, true, wetAndWindy())
    @Test fun outlookMediumRainLight() = outlook("medium_rain_light", 360, 170, false, wetAndWindy())
    @Test fun outlookMediumGustsDark() = outlook("medium_gusts_dark", 360, 170, true, ahead(gust = 55.0))
    @Test fun outlookMediumGustsLight() = outlook("medium_gusts_light", 360, 170, false, ahead(gust = 55.0))
    @Test fun outlookMediumHeatDark() = outlook("medium_heat_dark", 360, 170, true, ahead(peak = 34.0, evening = 30.0))
    @Test fun outlookMediumHeatLight() = outlook("medium_heat_light", 360, 170, false, ahead(peak = 34.0, evening = 30.0))
    @Test fun outlookMediumDropDark() = outlook("medium_drop_dark", 360, 170, true, ahead(evening = 9.0))
    @Test fun outlookMediumDropLight() = outlook("medium_drop_light", 360, 170, false, ahead(evening = 9.0))
    @Test fun outlookMediumWarningDark() = outlook("medium_warning_dark", 360, 170, true, ahead(gust = 80.0, warning = true))
    @Test fun outlookMediumWarningLight() = outlook("medium_warning_light", 360, 170, false, ahead(gust = 80.0, warning = true))
    @Test fun outlookMediumCalmDark() = outlook("medium_calm_dark", 360, 170, true, ahead())
    @Test fun outlookMediumCalmLight() = outlook("medium_calm_light", 360, 170, false, ahead())
    @Test fun outlookMediumMarkDark() = outlook("medium_mark_dark", 360, 170, true, ahead(warning = true).let { b -> b.copy(alerts = b.alerts.map { it.copy(onset = SampleData.NOW - 7200) }) })
    @Test fun outlookWideHighLowDark() = outlook("wide_highlow_dark", 450, 170, true, wetAndWindy())
    @Test fun outlookWideHighLowLight() = outlook("wide_highlow_light", 420, 170, false, ahead())
    @Test fun outlookSmallRainDark() = outlook("small_rain_dark", 170, 170, true, wetAndWindy())
    @Test fun outlookSmallGustsLight() = outlook("small_gusts_light", 170, 170, false, ahead(gust = 55.0))
    @Test fun outlookSmallWarningDark() = outlook("small_warning_dark", 170, 170, true, ahead(warning = true))
    @Test fun outlookTinyRainDark() = outlook("tiny_rain_dark", 110, 110, true, wetAndWindy())
    @Test fun outlookTallRainDark() = outlook("tall_rain_dark", 170, 360, true, wetAndWindy())
    @Test fun outlookStripRainDark() = outlook("strip_rain_dark", 360, 80, true, wetAndWindy())
    @Test fun outlookStripGustsLight() = outlook("strip_gusts_light", 360, 80, false, ahead(gust = 55.0))
    @Test fun outlookStripWarningDark() = outlook("strip_warning_dark", 360, 80, true, ahead(warning = true))
    @Test fun outlookStripCalmDark() = outlook("strip_calm_dark", 360, 80, true, ahead())
    @Test fun outlookStripNarrowDark() = outlook("strip_narrow_dark", 250, 64, true, wetAndWindy())
    @Test fun outlookCellDark() = outlook("cell_dark", 170, 64, true, wetAndWindy())
    @Test fun outlookCellGustsBigFontLight() = outlook("cell_bigfont_light", 160, 64, false, ahead(gust = 55.0), fontScale = 1.3f)
    @Test fun outlookThreeWideDark() = outlook("three_wide_dark", 264, 170, true, wetAndWindy())
    @Test fun outlookLargeRainDark() = outlook("large_rain_dark", 360, 360, true, wetAndWindy())
    @Test fun outlookLargeRainLight() = outlook("large_rain_light", 360, 360, false, wetAndWindy())
    @Test fun outlookLargeDropDark() = outlook("large_drop_dark", 360, 360, true, ahead(rain = true, gust = 55.0, evening = 9.0))
    @Test fun outlookLargeCalmLight() = outlook("large_calm_light", 360, 360, false, ahead())
    /** A dry day that warms up to [peak] in the afternoon. */
    private fun warm(peak: Double): WeatherBundle = ahead().let { b ->
        b.copy(hourly = b.hourly.mapIndexed { i, h -> h.copy(temperature = peak - (i - 6) * (i - 6) * 0.3) }, current = b.current.copy(temperature = peak - 10.8, feelsLike = peak - 11))
    }
    @Test fun outlookLargeHeatLight() = outlook("large_heat_light", 360, 360, false, warm(34.0))
    @Test fun outlookLargeWarmDark() = outlook("large_warm_dark", 360, 360, true, warm(24.0))
    @Test fun outlookLargeRainTempsDark() = outlook("large_rain_temps_dark", 360, 360, true, wetAndWindy(), chart = app.huecast.domain.GlanceChart.Temperature)
    @Test fun outlookLargeDryRainChart() = outlook("large_dry_rainchart_dark", 360, 360, true, ahead(), chart = app.huecast.domain.GlanceChart.Rain)
    @Test fun outlookLargeBigFontDark() = outlook("large_bigfont_dark", 360, 360, true, wetAndWindy(), fontScale = 1.3f)
    @Test fun outlookLargeImperialDark() = outlook("large_imperial_dark", 360, 360, true, wetAndWindy(), system = UnitSystem.Imperial)
    @Test fun outlookThreeMarkDark() = outlook("three_mark_dark", 264, 170, true, ahead(warning = true).let { b -> b.copy(alerts = b.alerts.map { it.copy(onset = SampleData.NOW - 7200) }) })
    @Test fun outlookMediumBigFontDark() = outlook("medium_bigfont_dark", 360, 170, true, wetAndWindy(), fontScale = 1.3f)
    @Test fun outlookSmallBigFontDark() = outlook("small_bigfont_dark", 170, 170, true, wetAndWindy(), fontScale = 1.3f)
    @Test fun outlookStripBigFontDark() = outlook("strip_bigfont_dark", 360, 80, true, wetAndWindy(), fontScale = 1.3f)
    @Test fun outlookImperialDark() = outlook("medium_imperial_dark", 360, 170, true, wetAndWindy(), system = UnitSystem.Imperial)

    @Test fun widgetTwoHoursLeft() = widget("widget_two_hours_left_dark", HuecastWidget(), 360, 170, true, bundle = hoursLeft(2))
}
