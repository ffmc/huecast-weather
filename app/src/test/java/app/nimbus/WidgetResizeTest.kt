package app.nimbus

import android.app.Application
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.glance.appwidget.GlanceAppWidget
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.nimbus.ui.preview.SampleData
import app.nimbus.ui.theme.Tokens
import app.nimbus.widget.NimbusWidget
import app.nimbus.widget.OutlookWidget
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
    class Sweep(private val name: String, private val glance: Boolean = false, private val daily: Boolean = false) {
        private val widget: GlanceAppWidget = if (glance) OutlookWidget() else NimbusWidget()
        private val bundle = if (glance) wetAndWindy() else SampleData.rainy()
        val place = bundle.place.name
        val widths = listOf(110, 140, 170, 210, 250, 290, 330, 360, 400, 450)
        val heights = listOf(64, 80, 110, 140, 170, 220, 270, 310, 360, 420, 480).filter { glance || it >= 110 }
        val scales = listOf(1f, 1.3f)
        /** Every size is drawn once and shared by the tests. */
        val shown: Map<Triple<Int, Int, Float>, Shown> by lazy {
            val sizes = widths.flatMap { w -> heights.map { w to it } }
            scales.flatMap { fs -> sizes.map { (w, h) -> Triple(w, h, fs) }.zip(widgetViews(widget, sizes, fs, daily, bundle)) }.toMap()
        }
        fun label(size: Triple<Int, Int, Float>) = "$name ${size.first}x${size.second} font ${size.third}"
    }

    private val metrics = listOf("Feels like", "High", "Low", "Wind", "Chance of rain", "Rain amount", "Humidity", "Air quality", "UV index", "Sunrise", "Sunset")
    private val glanceMetrics = listOf("Chance of rain", "Wind", "Humidity", "High", "Low")
    private val hour = Regex("""\d\d:00""")
    private val day = Regex("""(Today|Mon|Tue|Wed|Thu|Fri|Sat|Sun)( \d+)?""")
    private val glance = sweep.heights.first() < 110

    /** Checks every size and reports all that break at once. */
    private fun everySize(check: (Shown) -> List<String>) = assertEquals("", sweep.shown.flatMap { (size, s) -> check(s).map { "${sweep.label(size)}: $it" } }.joinToString("\n"))

    private fun Shown.temperature(): TextView? = texts.firstOrNull { it.text.toString() == "13°" || it.text.toString() == "14°" }
    private fun Shown.weatherIcon(): ImageView? = iconViews.firstOrNull { it.contentDescription == "Overcast" }

    @Test fun placeAndTemperatureAreAlwaysShown() = everySize { s ->
        listOfNotNull(
            "no temperature".takeIf { s.temperature() == null || s.weatherIcon() == null },
            "no place".takeIf { !glance && s.texts.none { it.text.toString() == sweep.place } },
            "no headline".takeIf { glance && s.texts.none { it.text.startsWith("Rain") } },
        )
    }

    private val parts = metrics + listOf("Chance of rain by hour", "Wind by hour", "Chance of rain by day", "Wind by day", "Rain and gusts for the next 12 hours")

    private fun Shown.contents(): Set<String> = icons.filter { it in parts }.toSet() + texts.map { it.text.toString() }.mapNotNull { t ->
        when {
            hour.matches(t) || t == sweep.place -> t
            day.matches(t) -> t.substringBefore(' ')
            t.startsWith("feels") -> "feels"
            t.startsWith("Gusts") -> "second line"
            else -> null
        }
    }

    private fun grown(size: Triple<Int, Int, Float>): List<Triple<Int, Int, Float>> {
        val (w, h, fs) = size
        return listOfNotNull(
            sweep.widths.firstOrNull { it > w }?.let { Triple(it, h, fs) },
            sweep.heights.firstOrNull { it > h }?.let { Triple(w, it, fs) },
            Triple(w, h, 1f).takeIf { fs > 1f },
        )
    }

    @Test fun growingNeverRemovesAnything() = assertEquals("", sweep.shown.flatMap { (size, s) ->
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

    private fun Shown.dayRows(): List<ViewGroup> = texts.filter { day.matches(it.text) }.map { it.parent as ViewGroup }.filter { it.degrees() > 0 }
    private fun ViewGroup.degrees() = (0 until childCount).map { getChildAt(it) }.filterIsInstance<TextView>().count { it.text.endsWith("°") }
    private fun Shown.iconsIn(row: ViewGroup) = iconViews.filter { icon -> generateSequence(icon.parent) { it.parent }.any { it === row } }.map { it.contentDescription.toString() }

    @Test fun dayListsHaveTwoCompleteRows() = everySize { s ->
        listOfNotNull("only one day".takeIf { s.texts.count { day.matches(it.text) } == 1 }) +
            s.dayRows().filter { it.degrees() != 2 || s.iconsIn(it).isEmpty() }.map { "incomplete day" }
    }

    @Test fun dayRowsShowOnlyTheChanceOfRain() = everySize { s ->
        s.dayRows().flatMap { row ->
            s.texts.filter { t -> generateSequence(t.parent) { it.parent }.any { it === row } }.map { it.text.toString() }
                .filterNot { day.matches(it) || it.endsWith("°") || Regex("""\d+%""").matches(it) }.map { "\"$it\" in a day row" } +
                s.iconsIn(row).filter { "Wind" in it || "amount" in it }.map { "$it in a day row" }
        }.distinct()
    }
}

private val hourly = WidgetResizeTest.Sweep("Hourly")
private val daily = WidgetResizeTest.Sweep("Daily", daily = true)
private val glance = WidgetResizeTest.Sweep("Glance", glance = true)

class HourlyWidgetResizeTest : WidgetResizeTest(hourly) {
    @Test fun barFillsTheDayRow() {
        val s = widgetViews(NimbusWidget(), 360, 380)
        val row = s.texts.first { it.text.startsWith("Today") }.parent as ViewGroup
        val bar = (0 until row.childCount).map { row.getChildAt(it) }.filterIsInstance<ImageView>().single()
        val dp = bar.width / s.root.resources.displayMetrics.density
        assertTrue("the bar is $dp dp wide", dp > 120)
    }
}
class DailyWidgetResizeTest : WidgetResizeTest(daily)
class GlanceWidgetResizeTest : WidgetResizeTest(glance)
