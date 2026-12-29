package app.huecast

import android.app.Application
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.glance.appwidget.GlanceAppWidget
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.huecast.domain.WeatherBundle
import app.huecast.ui.preview.SampleData
import app.huecast.ui.theme.Tokens
import app.huecast.widget.HuecastWidget
import app.huecast.widget.OutlookWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A widget is the same widget at every size: larger only adds, smaller only takes away. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h880dp-xhdpi")
abstract class WidgetResizeTest(private val sweep: Sweep) {
    class Sweep(private val name: String, private val daily: Boolean = false, private val bundle: WeatherBundle = SampleData.rainy(), val word: String? = null, val shorter: String? = word, val swapped: Boolean = false) {
        /** Huecast Glance is swept once per kind of headline, each with its one-word form, and a [shorter] one for where even that is too wide. */
        val glance = word != null
        private val widget: GlanceAppWidget = if (glance) OutlookWidget() else HuecastWidget()
        val lines = widgetModel(bundle).outlook.lines.map { line -> listOf(line.lead, line.short).map { "$it ${line.rest}".trim() } }
        val place = bundle.place.name
        val widths = listOf(110, 140, 170, 210, 250, 290, 320, 330, 346, 360, 400, 450)
        val heights = listOf(60, 64, 80, 110, 140, 170, 220, 270, 310, 360, 380, 420, 480).filter { glance || it >= 110 }
        val scales = listOf(1f, 1.3f, 1.5f, 1.8f, 2f)
        /** Every size is drawn once and shared by the tests. Only the latest sweep is kept, because each takes gigabytes. */
        val shown: Map<Triple<Int, Int, Float>, Shown> get() = latest?.takeIf { it.first === this }?.second ?: run {
            latest = null
            val sizes = widths.flatMap { w -> heights.map { w to it } }
            scales.flatMap { fs -> sizes.map { (w, h) -> Triple(w, h, fs) }.zip(widgetViews(widget, sizes, fs, daily, bundle, swapped)) }.toMap().also { latest = this to it }
        }
        fun label(size: Triple<Int, Int, Float>) = "$name ${size.first}x${size.second} font ${size.third}"
    }

    private companion object {
        var latest: Pair<Sweep, Map<Triple<Int, Int, Float>, Shown>>? = null
    }

    private val metrics = listOf("Feels like", "High", "Low", "Wind", "Chance of rain", "Rain amount", "Humidity", "Air quality", "UV index", "Sunrise", "Sunset")
    private val glanceMetrics = listOf("Chance of rain", "Wind", "Humidity", "High", "Low")
    private val hour = Regex("""\d\d:00""")
    private val day = Regex("""(Today|Mon|Tue|Wed|Thu|Fri|Sat|Sun)( \d+)?""")
    private val glance = sweep.glance

    /** Checks every size and reports all that break at once. */
    private fun everySize(check: (Shown) -> List<String>) = assertEquals("", sweep.shown.flatMap { (size, s) -> check(s).map { "${sweep.label(size)}: $it" } }.joinToString("\n"))

    private fun TextView.words() = text.toString().replace("\u2060", "")
    private fun Shown.temperature(): TextView? = texts.firstOrNull { it.text.toString() == "13°" || it.text.toString() == "14°" }
    private fun Shown.weatherIcon(): ImageView? = iconViews.firstOrNull { it.contentDescription == "Overcast" }

    @Test fun placeAndTemperatureAreAlwaysShown() = everySize { s ->
        listOfNotNull(
            "no temperature".takeIf { s.temperature() == null || s.weatherIcon() == null },
            "no place".takeIf { !glance && s.texts.none { it.text.toString() == sweep.place } },
            "no headline".takeIf { glance && s.texts.none { it.words() in sweep.lines[0] || it.words() == sweep.word || it.words() == sweep.shorter } },
        )
    }

    private val parts = metrics + listOf("Chance of rain by hour", "Wind by hour", "Chance of rain by day", "Wind by day", "Humidity by day", "Rain and gusts for the next 12 hours", "Temperature for the next 12 hours")

    /** The hours of the chart, in their long or short form. */
    protected fun Shown.hours(): List<String> = texts.filter { t -> hour.matches(t.text) || Regex("\\d\\d").matches(t.text) && iconViews.none { it.parent === t.parent } }.map { it.text.take(2).toString() }

    private fun Shown.contents(): Set<String> = icons.filter { it in parts }.toSet() + hours() + texts.map { it.words() }.mapNotNull { t ->
        when {
            t == sweep.place -> t
            day.matches(t) -> t.substringBefore(' ')
            t.startsWith("feels") -> "feels"
            glance && t in sweep.lines[0] -> "whole headline"
            glance && t != sweep.word && t != sweep.shorter && t.substringBefore(' ') == sweep.lines[1][0].substringBefore(' ') -> "second line"
            else -> null
        }
    }

    private fun grown(size: Triple<Int, Int, Float>): List<Triple<Int, Int, Float>> {
        val (w, h, fs) = size
        return listOfNotNull(
            sweep.widths.firstOrNull { it > w }?.let { Triple(it, h, fs) },
            sweep.heights.firstOrNull { it > h }?.let { Triple(w, it, fs) },
            sweep.scales.lastOrNull { it < fs }?.let { Triple(w, h, it) },
        )
    }

    // A swapped widget returns to its own chart when it leaves the medium size.
    @Test fun growingNeverRemovesAnything() = assertEquals("", if (sweep.swapped) "" else sweep.shown.flatMap { (size, s) ->
        grown(size).mapNotNull { next -> (s.contents() - sweep.shown.getValue(next).contents()).takeIf { it.isNotEmpty() }?.let { "${sweep.label(size)} to ${sweep.label(next)} loses $it" } }
    }.joinToString("\n"))

    @Test fun growingNeverShrinksTheTemperature() = assertEquals("", sweep.shown.flatMap { (size, s) ->
        grown(size).filter { it.third == size.third }.mapNotNull { next ->
            val before = s.temperature()?.textSize ?: return@mapNotNull null
            val after = sweep.shown.getValue(next).temperature()?.textSize ?: return@mapNotNull null
            "${sweep.label(size)} to ${sweep.label(next)}: $before to $after px".takeIf { after < before }
        }
    }.joinToString("\n"))

    @Test fun iconIsRightOfTheTemperature() = everySize { s ->
        val t = s.bounds(s.temperature() ?: return@everySize listOf("no temperature"))
        val icon = s.bounds(s.weatherIcon() ?: return@everySize listOf("no icon"))
        val gap = icon.left - t.right
        listOfNotNull(
            "icon is $gap px from the temperature".takeIf { gap !in 0..24 },
            "icon is not level with the temperature".takeIf { icon.centerY() !in t.top..t.bottom },
        )
    }

    @Test fun metricsKeepTheirOrderAndUnit() = everySize { s ->
        val order = if (glance) glanceMetrics else metrics
        val found = s.icons.filter { it in order }
        val units = mapOf("Wind" to "km/h", "Rain amount" to "mm", "Chance of rain" to "%", "Humidity" to "%", "High" to "°", "Low" to "°", "Feels like" to "°", "Air quality" to "18 · Good")
        listOfNotNull("order is $found".takeIf { found != order.filter { it in found } }) +
            s.iconViews.mapNotNull { icon -> units[icon.contentDescription]?.let { unit -> "${icon.contentDescription} without $unit".takeIf { unit !in s.beside(icon) } } }
    }

    @Test fun textSizesAreTokenSteps() = everySize { s ->
        val w = Tokens.Widget
        val steps = w.temperatureSizes + w.headlineSizes + listOf(w.valueSize, w.metricSize, w.smallSize, w.axisSize)
        val allowed = steps.map(s::px)
        s.texts.filter { t -> allowed.none { kotlin.math.abs(it - t.textSize) < 0.6f } }.map { "\"${it.text}\" is ${it.textSize} px" } +
            listOfNotNull("temperature is not a temperature step".takeIf { s.temperature()?.let { t -> allowed.take(4).none { kotlin.math.abs(it - t.textSize) < 0.6f } } == true })
    }

    /** What is really drawn of a text, without the empty space of its line. */
    private fun ink(t: TextView): Rect {
        val last = t.layout.lineCount - 1
        val text = t.text.toString()
        val r = Rect().also { t.paint.getTextBounds(text, 0, text.length, it) }
        val x = t.totalPaddingLeft + t.layout.getLineLeft(0).toInt()
        val y = t.totalPaddingTop
        return Rect(x, y + t.layout.getLineBaseline(0) + r.top, x + (0..last).maxOf { t.layout.getLineMax(it) }.toInt(), y + t.layout.getLineBaseline(last) + r.bottom)
    }

    @Test fun noTextIsCutOff() = everySize { s ->
        s.texts.filter { it.text.isNotEmpty() }.mapNotNull { t ->
            val layout = t.layout
            val last = layout.lineCount - 1
            val problem = if ((0..last).any { layout.getEllipsisCount(it) > 0 } || layout.getLineEnd(last) < t.text.length) {
                "is shortened".takeIf { t.text.toString() != sweep.place }
            } else {
                val r = ink(t)
                generateSequence<View>(t) { v -> (v.parent as? View).takeIf { v !== s.root } }.firstNotNullOfOrNull { v ->
                    val out = r.left < 0 || r.top < 0 || r.right > v.width + 1 || r.bottom > v.height
                    val message = "$r leaves its ${v.width}x${v.height} ${v.javaClass.simpleName}"
                    r.offset(v.left, v.top)
                    message.takeIf { out }
                }
            }
            problem?.let { "\"${t.text}\" $it" }
        } + s.iconViews.filter { !Rect(0, 0, s.root.width, s.root.height).contains(s.bounds(it)) }.map { "${it.contentDescription} leaves the widget at ${s.bounds(it)}" }
    }

    @Test fun textsDoNotOverlap() = everySize { s ->
        val drawn = s.texts.filter { it.text.isNotEmpty() }.map { t -> t.text to ink(t).apply { s.bounds(t).let { offset(it.left, it.top) } } }
        drawn.flatMapIndexed { i, (text, a) -> drawn.drop(i + 1).filter { (_, b) -> Rect.intersects(a, b) }.map { (other, b) -> "\"$text\" at $a overlaps \"$other\" at $b" } }
    }

    private fun Shown.dayRows(): List<ViewGroup> = texts.filter { day.matches(it.text) }.map { it.parent as ViewGroup }.filter { it.degrees() > 0 }
    private fun ViewGroup.degrees() = (0 until childCount).map { getChildAt(it) }.filterIsInstance<TextView>().count { it.text.endsWith("°") }
    private fun Shown.iconsIn(row: ViewGroup) = iconViews.filter { icon -> generateSequence(icon.parent) { it.parent }.any { it === row } }.map { it.contentDescription.toString() }

    @Test fun dayListsHaveTwoCompleteRows() = everySize { s ->
        listOfNotNull("only one day".takeIf { s.texts.count { day.matches(it.text) } == 1 }) +
            s.dayRows().filter { it.degrees() != 2 || s.iconsIn(it).isEmpty() }.map { "incomplete day" }
    }

    private fun Shown.dp(px: Int) = px / root.resources.displayMetrics.density

    @Test fun dayRowsKeepTheirOrderAndFillTheWidth() = everySize { s ->
        val rows = s.dayRows()
        val columns = rows.map { row -> s.iconViews.filter { icon -> generateSequence(icon.parent) { it.parent }.any { it === row } }.drop(1) }
        val problems = rows.flatMapIndexed { i, row ->
            val names = columns[i].map { it.contentDescription.toString() }
            val texts = s.texts.filter { t -> generateSequence(t.parent) { it.parent }.any { it === row } }
            val bar = (0 until row.childCount).map { row.getChildAt(it) }.filterIsInstance<ImageView>().singleOrNull()
            val (low, high) = texts.takeLast(2)
            listOfNotNull(
                "shows $names".takeIf { names != listOf("Chance of rain by day", "Wind by day", "Humidity by day").take(names.size) },
                "shows a rain amount".takeIf { texts.any { "mm" in it.text } },
                "low and high are ${s.dp(s.bounds(high).left + ink(high).left - s.bounds(low).left - ink(low).right)} dp apart".takeIf { s.dp(s.bounds(high).left + ink(high).left - s.bounds(low).left - ink(low).right) < 8 },
                "chance without a bar".takeIf { bar == null && names.isNotEmpty() },
                bar?.let {
                    val drawn = s.dp(it.width - it.paddingLeft - it.paddingRight)
                    "bar is $drawn dp".takeIf { names.size > 1 && drawn < 72 }
                },
                bar?.let {
                    val left = s.dp(s.bounds(it).left + it.paddingLeft - s.bounds(low).left - ink(low).right)
                    val right = s.dp(s.bounds(high).left + ink(high).left - s.bounds(it).right + it.paddingRight)
                    "bar has $left and $right dp beside it".takeIf { left > 10 || right > 10 }
                },
                "low is ${s.dp(s.bounds(low).left - s.bounds(texts[texts.size - 3]).right)} dp from the column before it".takeIf { names.isNotEmpty() && s.dp(s.bounds(low).left - s.bounds(texts[texts.size - 3]).right) > 24 },
            )
        }
        problems.distinct() + listOfNotNull("columns do not line up".takeIf { columns.map { c -> c.map { s.bounds(it).left } }.distinct().size > 1 })
    }

    @Test fun metricRowsAreEvenlySpaced() = everySize { s ->
        val limit = 30 * s.fontScale + 1
        // The second icon of a line belongs to the row of the first.
        val pairs = mapOf("Low" to "High", "Rain amount" to "Chance of rain", "Sunset" to "Sunrise")
        val rows = s.iconViews.filter { it.contentDescription in metrics }.filter { icon -> s.iconViews.none { it.contentDescription == pairs[icon.contentDescription] && it.parent.parent === icon.parent } }
        rows.map(s::bounds).groupBy { it.left / 8 }.values.flatMap { column ->
            column.map { it.centerY() }.sorted().zipWithNext { a, b -> s.dp(b - a) }.filter { it > limit }.map { "rows are $it dp apart" }
        }.distinct()
    }

    @Test fun chartNumbersStayClearOfTheWeatherIcons() {
        if (!glance) assertTrue(sweep.shown.values.count { it.iconGaps.isNotEmpty() } > 100)
        everySize { s -> s.iconGaps.filter { !it.value }.map { "numbers touch the icons in a chart ${it.key} dp high" } }
    }

    private val chartRows = listOf("Chance of rain by hour", "Wind by hour", "Chance of rain by day")

    /** The icons left of a chart that has today's metrics beside it. */
    private fun Shown.gutter(): List<ImageView> = iconViews.filter { icon -> icon.contentDescription in chartRows && dayRows().none { row -> generateSequence(icon.parent) { it.parent }.any { it === row } } }
        .filter { icon -> iconViews.any { it.contentDescription in metrics && bounds(it).bottom > bounds(icon).top } }

    @Test fun lastRowIsLevelWithTheChart() = everySize { s ->
        val last = s.gutter().maxOfOrNull { s.bounds(it).centerY() } ?: return@everySize emptyList()
        val metric = s.iconViews.filter { it.contentDescription in metrics }.maxOf { s.bounds(it).centerY() }
        listOfNotNull("last row is ${s.dp(metric - last)} dp from the chart's".takeIf { kotlin.math.abs(s.dp(metric - last)) > 3 })
    }

    @Test fun metricsStayClearOfTheChart() = everySize { s ->
        val chart = s.gutter().minOfOrNull { s.bounds(it).left } ?: return@everySize emptyList()
        s.iconViews.filter { it.contentDescription in metrics }.flatMap(s::textsBeside).distinct()
            .map { s.dp(chart - s.bounds(it).left - ink(it).right) to it.text }.filter { it.first < 8 }.map { "\"${it.second}\" is ${it.first} dp from the chart" }
    }
}

private val hourly = WidgetResizeTest.Sweep("Hourly")
private val daily = WidgetResizeTest.Sweep("Daily", daily = true)
private val dailyWet = WidgetResizeTest.Sweep("Daily wet", daily = true, bundle = SampleData.rainy().let { b -> b.copy(daily = b.daily.map { it.copy(precipSum = 12.0, precipProbability = 90) }) })
private val hourlySwapped = WidgetResizeTest.Sweep("Hourly swapped", swapped = true)
private val dailySwapped = WidgetResizeTest.Sweep("Daily swapped", daily = true, swapped = true)
private val rain = WidgetResizeTest.Sweep("Glance rain", bundle = wetAndWindy(), word = "Rain")
private val warning = WidgetResizeTest.Sweep("Glance warning", bundle = ahead(gust = 80.0, warning = true), word = "Warning", shorter = "Alert")
private val gusts = WidgetResizeTest.Sweep("Glance gusts", bundle = ahead(gust = 55.0), word = "Gusts")
private val heat = WidgetResizeTest.Sweep("Glance heat", bundle = ahead(peak = 34.0, evening = 30.0), word = "Heat")
private val drop = WidgetResizeTest.Sweep("Glance drop", bundle = ahead(evening = 9.0), word = "Colder")
private val calm = WidgetResizeTest.Sweep("Glance calm", bundle = ahead(), word = "Dry")

class HourlyWidgetResizeTest : WidgetResizeTest(hourly) {
    @Test fun hoursStayFrom330Wide() = assertEquals("", hourly.shown.filter { (size, s) -> size.first >= 330 && size.second >= 170 && s.hours().size < 2 }.keys.joinToString("\n", transform = hourly::label))

    @Test fun largeHasDayRowsAtTheLargestFont() = assertTrue("Mon" in hourly.shown.getValue(Triple(360, 380, 2f)).texts.map { it.text.toString() })

    @Test fun windAndHumidityJoinTheDayRows() {
        assertTrue("Wind by day" in widgetViews(HuecastWidget(), 360, 380).icons)
        assertTrue("Humidity by day" in widgetViews(HuecastWidget(), 450, 380).icons)
    }

    @Test fun humidityNeedsEveryDay() {
        val bundle = SampleData.rainy().let { b -> b.copy(daily = b.daily.mapIndexed { i, d -> if (i == 2) d.copy(humidity = null) else d }) }
        val icons = widgetViews(HuecastWidget(), listOf(450 to 380), 1f, false, bundle).single().icons
        assertTrue("Wind by day" in icons && "Humidity by day" !in icons)
    }
}
class DailyWidgetResizeTest : WidgetResizeTest(daily)
class HourlySwappedWidgetResizeTest : WidgetResizeTest(hourlySwapped)
class DailySwappedWidgetResizeTest : WidgetResizeTest(dailySwapped)
class DailyWetWidgetResizeTest : WidgetResizeTest(dailyWet)
class GlanceRainWidgetResizeTest : WidgetResizeTest(rain)
class GlanceWarningWidgetResizeTest : WidgetResizeTest(warning) {
    @Test fun alertOnlyWhereWarningDoesNotFit() {
        fun word(w: Int, h: Int, fs: Float) = warning.shown.getValue(Triple(w, h, fs)).texts.map { it.text.toString() }.single { it == "Warning" || it == "Alert" }
        assertEquals(listOf("Warning", "Warning", "Alert", "Alert", "Warning"), listOf(word(110, 64, 1.3f), word(110, 64, 1.5f), word(110, 64, 1.8f), word(110, 80, 2f), word(140, 64, 2f)))
    }
}
class GlanceGustsWidgetResizeTest : WidgetResizeTest(gusts)
class GlanceHeatWidgetResizeTest : WidgetResizeTest(heat)
class GlanceDropWidgetResizeTest : WidgetResizeTest(drop)
class GlanceCalmWidgetResizeTest : WidgetResizeTest(calm)

/** A steep drop, so the first number is at the top of the chart and the last at the bottom. */
class HourlyDropWidgetResizeTest : WidgetResizeTest(drop) {
    private companion object {
        val drop = Sweep("Hourly, steep drop", bundle = SampleData.rainy().run { copy(hourly = hourly.map { h -> h.copy(temperature = 30.0 - 6 * ((h.time - SampleData.NOW) / 3600).coerceIn(0, 5)) }) })
    }
}
