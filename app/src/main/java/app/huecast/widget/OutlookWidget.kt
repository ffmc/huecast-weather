package app.huecast.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.huecast.MainActivity
import app.huecast.R
import app.huecast.domain.GlanceChart
import app.huecast.domain.Outlook
import app.huecast.domain.OutlookLine
import app.huecast.domain.Signal
import app.huecast.domain.UnitSystem
import app.huecast.domain.level
import app.huecast.domain.lineBottom
import app.huecast.domain.lineYs
import app.huecast.domain.smoothSegments
import app.huecast.graph
import app.huecast.ui.icons.WeatherIconPainter
import app.huecast.ui.theme.GlanceTone
import app.huecast.ui.theme.Tokens
import kotlin.math.ceil

internal fun toneFor(signal: Signal, dark: Boolean): GlanceTone =
    Tokens.Widget.glance.getValue(signal.name.lowercase()).let { (light, night) -> if (dark) night else light }

/** Height of a rain bar in the Glance chart, where a full bar is [area] high, on the scale of the next-hour chart. */
internal fun glanceBarHeight(mm: Double, area: Float): Float = maxOf(Tokens.Chart.barMinHeight, level(mm) * area)

/** Colours, font scale and text measuring for one drawing of the widget. */
private class Draw(val m: WidgetModel, val tone: GlanceTone, dark: Boolean, val fs: TextScale) {
    fun width(text: String, size: Int, medium: Boolean = false) = ceil(textWidth(text, fs, size, medium)).toInt() + 2

    /** How many lines [text] takes in [room], or null if one of its words is too wide. */
    fun lines(text: String, size: Int, room: Int, medium: Boolean = false): Int? {
        var lines = 0
        var line = ""
        for (word in text.split(' ')) {
            if (width(word, size, medium) > room) return null
            val longer = "$line $word".trim()
            if (lines > 0 && width(longer, size, medium) <= room) line = longer else {
                line = word
                lines++
            }
        }
        return lines
    }

    /** Height of [lines] lines, with the space Android leaves above the first and below the last. */
    fun height(size: Int, lines: Int = 1) = ceil((lines * 1.172f + 0.156f) * fs.dp(size)).toInt()

    fun style(size: Int, soft: Boolean = false, medium: Boolean = false) = TextStyle(
        color = color(soft),
        fontSize = size.sp,
        fontWeight = if (medium) FontWeight.Medium else FontWeight.Normal,
    )

    fun color(soft: Boolean = false) = (if (soft) tone.soft else tone.text).let { ColorProvider(Color(it), Color(it)) }

    val shape = TempShape(m, WeatherIconPainter(WeatherIconPainter.style(m.iconSet, if (dark) WeatherIconPainter.Surface.Widget else WeatherIconPainter.Surface.Light)))
    val feels = (m.feelsLike ?: m.hours.firstOrNull()?.feelsLike)?.let { "feels ${m.units.temp(it)}" }
}

private fun OutlookLine.full() = "$lead $rest".trim()
/** Keeps "km/h" on one line. */
private fun String.unbroken() = replace("/", "\u2060/\u2060")
private fun OutlookLine.compact() = "$short $rest".trim()

/** The headline where it does not fit complete in [room]. */
private fun OutlookLine.word(d: Draw, room: Int) = when (signal) {
    Signal.Warning -> "Warning".takeIf { d.width(it, Tokens.Widget.headlineSizes.last(), medium = true) <= room } ?: "Alert"
    Signal.Gusts -> "Gusts"
    Signal.Rain -> lead
    Signal.Heat -> "Heat"
    Signal.Drop -> "Colder"
    // Rain may be coming with its alert switched off, so only a dry headline may say so.
    Signal.Calm -> if (lead == "Dry") lead else Regex("-?\\d+°").findAll(full()).joinToString("–") { it.value }.ifEmpty { "No data" }
}

/** Says what is coming in the next 12 hours; the background colour shows which kind. */
class OutlookWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val first = WidgetData.load(context, fetch = false) ?: WidgetData.load(context)
        val settings = context.graph.settings
        provideContent {
            val current by settings.settings.collectAsState(initial = null)
            val state = currentState<Preferences>()
            var model by remember { mutableStateOf(first) }
            // A running session does not call provideGlance again, so reload here.
            LaunchedEffect(current, state[REFRESH_KEY]) {
                if (current != null) WidgetData.load(context)?.let { model = it }
            }
            Frame(model)
        }
    }

    @Composable
    fun Frame(model: WidgetModel?) {
        val size = LocalSize.current
        val config = LocalContext.current.resources.configuration
        val dark = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val tone = toneFor(model?.outlook?.signal ?: Signal.Calm, dark)
        val back = SkyBackground.solid((size.width.value * 2).toInt().coerceAtLeast(2), (size.height.value * 2).toInt().coerceAtLeast(2), 48f, tone.back)
        Box(GlanceModifier.fillMaxSize().clickable(actionStartActivity<MainActivity>())) {
            Image(ImageProvider(back), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxSize())
            // Below 72 dp the usual padding would leave no room for both the temperature and the headline.
            val drawing = model?.let { Draw(it, tone, dark, textScale()) }
            val usual = ((size.height.value - 48 * config.fontScale) / 2).toInt().coerceIn(4, Tokens.Widget.paddingVertical)
            val tight = drawing != null && layeredHeight(drawing, false) > size.height.value - 2 * usual
            val padding = if (tight) ((size.height.value - layeredHeight(drawing!!, true)) / 2).toInt().coerceIn(0, usual) else usual
            Box(GlanceModifier.fillMaxSize().padding(horizontal = Tokens.Widget.paddingHorizontal.dp, vertical = padding.dp), contentAlignment = Alignment.CenterStart) {
                if (drawing == null) {
                    val ink = ColorProvider(Color(tone.text), Color(tone.text))
                    Text("Open Huecast to set up", style = TextStyle(color = ink, fontSize = Tokens.Widget.valueSize.sp), maxLines = 2)
                } else {
                    val d = drawing
                    val w = size.width.value.toInt() - 2 * Tokens.Widget.paddingHorizontal
                    val h = size.height.value.toInt() - 2 * padding
                    if (h < LeftSize.Tiny.temp(d.fs) + d.height(Tokens.Widget.headlineSizes[2]) + d.height(Tokens.Widget.valueSize)) Low(d, w, h, tight) else Stack(d, w, h)
                }
            }
        }
    }
}

@Composable
private fun Mark(d: Draw, res: Int, size: Int, label: String? = null) {
    Image(ImageProvider(res), contentDescription = label, colorFilter = ColorFilter.tint(d.color()), modifier = GlanceModifier.size(size.dp))
}

private const val WARNING = 12
private const val WARNING_GAP = 4

/** The temperature, its icon and the mark of a warning in force. */
@Composable
private fun Now(d: Draw, size: LeftSize, room: Int, modifier: GlanceModifier = GlanceModifier, tight: Boolean = false) {
    val warned = d.m.outlook.warning != null
    Row(modifier) {
        TempLine(d.m, size, room - if (warned) WARNING + WARNING_GAP else 0, d.fs, d.shape, d.color(), d.tone.text.takeIf { tight })
        if (warned) {
            Spacer(GlanceModifier.width(WARNING_GAP.dp))
            Box(GlanceModifier.height(size.temp(d.fs).dp), contentAlignment = Alignment.Center) { Mark(d, R.drawable.ic_stat_alert, WARNING, "Weather warning") }
        }
    }
}

@Composable
private fun nowWidth(d: Draw, size: LeftSize) = ceil(d.shape.width * spToDp(size.font)).toInt() + 1 + if (d.m.outlook.warning != null) WARNING + WARNING_GAP else 0

private const val BESIDE_GAP = 12

/** From the top of the temperature's text to the end of a headline right below its digits, both as [TightText] if [tight]. */
@Composable
private fun layeredHeight(d: Draw, tight: Boolean) =
    ((if (tight) d.shape.tightAbove else d.shape.above) + d.shape.digits) * spToDp(LeftSize.Tiny.font) + d.fs.dp(Tokens.Widget.headlineSizes.last()) * (if (tight) 0.96f else 1f) + 1

/** One row high: the headline beside the temperature, or below it where it is too narrow for that. */
@Composable
private fun Low(d: Draw, w: Int, h: Int, tight: Boolean) {
    val now = nowWidth(d, LeftSize.Tiny)
    val (main, second) = d.m.outlook.lines.let { it[0] to it.getOrNull(1) }
    val room = w - now - BESIDE_GAP
    val word = main.word(d, w)
    val small = Tokens.Widget.valueSize
    // Only what [Stack] still has room for, so that nothing leaves when the widget grows into it.
    val under = second?.takeIf { d.lines(main.compact(), Tokens.Widget.headlineSizes[2], w, medium = true) == 1 && d.lines(it.compact(), small, w) == 1 }?.let { l -> listOf(l.full(), l.compact(), l.short).firstOrNull { d.width(it, small) <= room } }
    val sizes = Tokens.Widget.headlineSizes.drop(1)
    fun fits(text: String, size: Int, space: Int) = d.lines(text, size, room, medium = true)?.let { it <= 3 && d.height(size, it) <= space } == true
    val withSecond = if (under == null) null else sizes.firstOrNull { fits(main.compact(), it, h - d.height(small)) }
    val beside = withSecond ?: sizes.firstOrNull { fits(main.compact(), it, h) }
    val below = listOf(main.compact(), word).firstOrNull { text ->
        d.lines(text, sizes.last(), w, medium = true)?.let { it == 1 || LeftSize.Tiny.temp(d.fs) + d.height(sizes.last(), it) <= h } == true
    }
    if (beside == null && (below != null || !fits(word, sizes.last(), h))) {
        // Layered, so that only the empty space around the two texts overlaps when they barely fit.
        Now(d, LeftSize.Tiny, w, GlanceModifier.fillMaxSize(), tight)
        Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
            val text = (below ?: word).unbroken()
            if (tight) TightText(R.layout.widget_tight_headline, text, sizes.last(), d.tone.text)
            else Text(text, style = d.style(sizes.last(), medium = true), maxLines = if (below != null) 6 else 1)
        }
        return
    }
    val size = beside ?: sizes.last()
    val text = if (beside == null) word else if (d.width(main.full(), size, medium = true) <= room) main.full() else main.compact()
    Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Now(d, LeftSize.Tiny, w)
        Spacer(GlanceModifier.width(BESIDE_GAP.dp))
        Column(GlanceModifier.defaultWeight()) {
            Text(text.unbroken(), style = d.style(size, medium = true), maxLines = 3)
            if (withSecond != null) Text(under!!, style = d.style(small, soft = true), maxLines = 1)
        }
    }
}

/** What a larger widget adds, in order; see [Plan]. */
private enum class Part { Headline16, Second, Headline19, Rain, Wind, Temperature, Humidity, HighLow, Headline24, Chart, Amount }

/** The parts of a widget of [w] by [h] dp: the longest start of [Part] that fits, so a larger widget only ever adds. */
private class Plan(private val d: Draw, private val w: Int, h: Int) {
    private val o = d.m.outlook
    private val main = o.lines[0]
    private val second = o.lines.getOrNull(1)
    private val numbers = numbers(d.m)
    private val steps = Tokens.Widget.headlineSizes
    private val small = Tokens.Widget.valueSize
    private val secondLines = second?.let { d.lines(it.compact(), small, w) }
    val parts: List<Part>
    /** Height left over, which goes to the chart and the gaps. */
    val spare: Int

    init {
        val all = Part.entries
        val n = (all.size downTo 0).firstOrNull { height(all.take(it)) <= h } ?: 0
        parts = all.take(n)
        spare = h - height(parts)
    }

    val temperature = if (Part.Temperature in parts) LeftSize.Low else LeftSize.Tiny
    val headline: Int = headline(parts)
    val headlineText = d.lines(main.compact(), headline, w, medium = true).let { lines ->
        if (lines == null || spare < 0) main.word(d, w) else if (d.lines(main.full(), headline, w, medium = true) == lines) main.full() else main.compact()
    }
    val secondText = second?.takeIf { Part.Second in parts && secondLines != null }?.let { l -> if (d.lines(l.full(), small, w) == secondLines) l.full() else l.compact() }
    val metrics = rows(parts)
    val chart = Part.Chart in parts && o.hours.size >= 4

    /** The largest step so far that takes at most two lines; the smallest may take more. */
    private fun headline(parts: List<Part>): Int =
        steps.dropWhile { it > wanted(parts) }.firstOrNull { (d.lines(main.compact(), it, w, medium = true) ?: 9) <= 2 } ?: steps.last()

    private fun wanted(parts: List<Part>) = steps[if (Part.Headline24 in parts) 0 else if (Part.Headline19 in parts) 1 else if (Part.Headline16 in parts) 2 else 3]

    /** Rows of numbers. The high and low stay together where a row has room for both. */
    private fun rows(parts: List<Part>): List<List<Number>> {
        val shown = numbers.filter { it.part in parts }.map { if (Part.Amount in parts && it.width(d) <= w) it else it.copy(extra = "") }
        val groups = shown.groupBy { it.part }.values.flatMap { if (rowWidth(d, it) <= w) listOf(it) else it.chunked(1) }
        val rows = mutableListOf<List<Number>>()
        for (group in groups) {
            val longer = rows.lastOrNull().orEmpty() + group
            if (rows.isNotEmpty() && rowWidth(d, longer) <= w) rows[rows.lastIndex] = longer else rows += group
        }
        return rows
    }

    private fun height(parts: List<Part>): Int {
        val size = headline(parts)
        val lines = d.lines(main.compact(), size, w, medium = true) ?: main.compact().count { it == ' ' } + 1
        val wanted = wanted(parts)
        return (if (Part.Temperature in parts) LeftSize.Low else LeftSize.Tiny).temp(d.fs) +
            // At a size that would take more than two lines the text is drawn smaller, but costs the same as in a wider widget.
            maxOf(d.height(size, lines), d.height(wanted, minOf(d.lines(main.compact(), wanted, w, medium = true) ?: 2, 2))) +
            (if (Part.Second in parts && second != null) d.height(small, secondLines ?: 3) else 0) +
            rows(parts).size * NUMBER_ROW.sc(d.fs) +
            if (Part.Chart in parts) MIN_GLANCE_CHART.sc(d.fs) + CHART_GAP else 0
    }
}

private const val NUMBER_ROW = 22
private const val NUMBER_GAP = 8
private const val MAX_NUMBER_GAP = 14
private const val LOW_GAP = 6
private const val MIN_GLANCE_CHART = 90
private const val MAX_GLANCE_CHART = 210
private const val CHART_GAP = 12

/** Temperature and place, the headline, the second line, the chart and the numbers, as far as they fit. */
@Composable
private fun Stack(d: Draw, w: Int, h: Int) {
    val plan = Plan(d, w, h)
    val rainChart = when (d.m.glanceChart) {
        GlanceChart.Auto -> d.m.outlook.rough
        GlanceChart.Rain -> true
        GlanceChart.Temperature -> false
    }
    Column(GlanceModifier.fillMaxSize()) {
        Header(d, w, plan.temperature)
        Spacer(GlanceModifier.defaultWeight())
        Text(plan.headlineText.unbroken(), style = d.style(plan.headline, medium = true), maxLines = 6)
        if (plan.secondText != null) Text(plan.secondText.unbroken(), style = d.style(Tokens.Widget.valueSize, soft = true), maxLines = 6)
        Spacer(GlanceModifier.defaultWeight())
        if (plan.chart) {
            val height = (MIN_GLANCE_CHART.sc(d.fs) + plan.spare).coerceAtMost(MAX_GLANCE_CHART.sc(d.fs))
            val painter = ChartPainter(d, w, height)
            Image(ImageProvider(if (rainChart) painter.rain() else painter.temperature()), contentDescription = "${if (rainChart) "Rain and gusts" else "Temperature"} for the next 12 hours", contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxWidth().height(height.dp))
            Spacer(GlanceModifier.defaultWeight())
        }
        // A number too wide for the widget keeps its row empty in the plan, because a wider widget shows it.
        Column { plan.metrics.forEach { row -> if (rowWidth(d, row) <= w) Numbers(d, row, w) } }
    }
}

/** The temperature on the left and the place on the right, then feels like and the end of a warning when there is room. */
@Composable
private fun Header(d: Draw, w: Int, largest: LeftSize) {
    val place = d.m.bundle.place
    val size = if (nowWidth(d, largest) <= w) largest else LeftSize.Tiny
    val value = Tokens.Widget.valueSize
    val note = Tokens.Widget.metricSize
    val pin = if (place.isCurrentLocation) WARNING + 5 else 0
    // Decided at the smallest temperature, so a taller widget with a larger one keeps the same things.
    var room = w - nowWidth(d, LeftSize.Low)
    val name = d.width(place.name, value, medium = true)
    val withPlace = room >= BESIDE_GAP + pin + minOf(name, 40.sc(d.fs))
    room -= BESIDE_GAP + pin + name
    val feels = d.feels?.takeIf { withPlace && d.width(it, note) + 8 <= room }
    if (feels != null) room -= d.width(feels, note) + 8
    val until = d.m.outlook.warning?.until?.let { "until $it" }?.takeIf { feels != null && d.width(it, note) + 6 <= room }
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Now(d, size, w)
        if (until != null) Text(until, style = d.style(note, soft = true), maxLines = 1, modifier = GlanceModifier.padding(start = 4.dp))
        if (feels != null) Text(feels, style = d.style(note, soft = true), maxLines = 1, modifier = GlanceModifier.padding(start = 8.dp))
        if (withPlace) {
            Spacer(GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.width(BESIDE_GAP.dp))
            if (place.isCurrentLocation) {
                Mark(d, R.drawable.ic_near_me, 12, "Current location")
                Spacer(GlanceModifier.width(5.dp))
            }
            Text(place.name, style = d.style(value, medium = true), maxLines = 1)
        }
    }
}

/** A number behind its icon; [extra] follows it in the supporting colour. */
private data class Number(val part: Part, val icon: Int, val name: String, val value: String, val unit: String = "", val extra: String = "") {
    fun width(d: Draw) = 16 + 4 + d.width(value, Tokens.Widget.valueSize, medium = true) +
        listOf(unit, extra).filter { it.isNotEmpty() }.sumOf { d.width(it, Tokens.Widget.valueSize) + 4 }
}

private fun rowWidth(d: Draw, row: List<Number>, gap: Int = NUMBER_GAP) =
    row.sumOf { it.width(d) } + row.indices.drop(1).sumOf { if (row[it].part == row[it - 1].part) LOW_GAP else gap }

/** Rain over the next 12 hours, wind and humidity now, and today's high and low. */
private fun numbers(m: WidgetModel): List<Number> {
    val o = m.outlook
    val current = m.bundle.current
    val hour = m.hours.firstOrNull()?.takeIf { m.stale }
    val amount = if (o.rainAmount > 0) m.units.precip(o.rainAmount) else if (m.units.system == UnitSystem.Imperial) "0 in" else "0 mm"
    val chance = o.rainChance?.let { "$it%" }
    val steady = m.units.windValue(hour?.windSpeed ?: current.windSpeed)
    val gust = m.units.windValue(hour?.windGust ?: current.windGust)
    return listOfNotNull(
        Number(Part.Rain, R.drawable.ic_rain, "Chance of rain", chance ?: amount, extra = if (chance != null) amount else ""),
        Number(Part.Wind, R.drawable.ic_wind, "Wind", if (gust > steady) "$steady–$gust" else "$steady", unit = m.units.windUnit),
        Number(Part.Humidity, R.drawable.ic_humidity, "Humidity", "${hour?.humidity ?: current.humidity}%"),
        m.today?.let { Number(Part.HighLow, R.drawable.ic_high, "High", m.units.temp(it.tempMax)) },
        m.today?.let { Number(Part.HighLow, R.drawable.ic_low, "Low", m.units.temp(it.tempMin)) },
    )
}

@Composable
private fun Numbers(d: Draw, row: List<Number>, w: Int) {
    val size = Tokens.Widget.valueSize
    val gap = (MAX_NUMBER_GAP downTo NUMBER_GAP).first { it == NUMBER_GAP || rowWidth(d, row, it) <= w }
    Row(GlanceModifier.fillMaxWidth().height(NUMBER_ROW.sc(d.fs).dp), verticalAlignment = Alignment.CenterVertically) {
        row.forEachIndexed { i, x ->
            // Glance caps a Row at 10 children, so each number gets its own.
            Row(GlanceModifier.padding(start = (if (i == 0) 0 else if (x.part == row[i - 1].part) LOW_GAP else gap).dp), verticalAlignment = Alignment.CenterVertically) {
                Mark(d, x.icon, 16, x.name)
                Spacer(GlanceModifier.width(4.dp))
                Text(x.value, style = d.style(size, medium = true), maxLines = 1)
                listOf(x.unit, x.extra).filter { it.isNotEmpty() }.forEach { Text(it, style = d.style(size, soft = true), maxLines = 1, modifier = GlanceModifier.padding(start = 4.dp)) }
            }
        }
    }
}

/** Draws the chart for the next 12 hours: rain bars over a line of gusts, or a line of temperatures. */
private class ChartPainter(private val d: Draw, private val widthDp: Int, private val heightDp: Int) {
    private val o = d.m.outlook
    private val hours = o.hours
    private val k = 3f
    private val bmp = Bitmap.createBitmap((widthDp * k).toInt(), (heightDp * k).toInt(), Bitmap.Config.ARGB_8888)
    private val c = Canvas(bmp).apply { scale(k, k) }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = d.fs.dp(Tokens.Widget.axisSize) }
    private val label = 13 * d.fs.rows
    private val col = widthDp / hours.size.toFloat()
    private val bottom = heightDp - label - 3
    private val faint = ColorUtils.setAlphaComponent(d.tone.text, 0x59)

    private fun x(time: Long) = (time - hours.first().start) / 3600f * col

    private fun text(s: String, x: Float, y: Float) {
        t.color = d.tone.text
        t.textAlign = Paint.Align.CENTER
        val half = t.measureText(s) / 2
        c.drawText(s, x.coerceIn(half, widthDp - half), y, t)
    }

    private fun dot(x: Float, y: Float) {
        p.style = Paint.Style.FILL
        p.color = d.tone.text
        c.drawCircle(x.coerceIn(Tokens.Chart.dot, widthDp - Tokens.Chart.dot), y, Tokens.Chart.dot, p)
    }

    /** A smooth line, thicker where [strong] says so. */
    private fun line(xs: List<Float>, ys: List<Float>, strong: (Int) -> Boolean) {
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.color = d.tone.text
        smoothSegments(xs, ys).forEachIndexed { i, s ->
            p.strokeWidth = if (strong(i) || strong(i + 1)) 4.5f else Tokens.Chart.line
            c.drawPath(Path().apply {
                moveTo(xs[i], ys[i])
                cubicTo(s.x1, s.y1, s.x2, s.y2, s.x, s.y)
            }, p)
        }
        p.style = Paint.Style.FILL
    }

    private fun hourLabels() {
        t.color = d.tone.soft
        t.textAlign = Paint.Align.LEFT
        val names = hours.map { d.m.time.hour(it.start) }
        val step = (1..hours.size).first { it * col >= names.maxOf(t::measureText) + 6 }
        for (i in hours.indices step step) if (i * col + 2 + t.measureText(names[i]) <= widthDp) c.drawText(names[i], i * col + 2, heightDp - 3f, t)
    }

    fun rain(): Bitmap {
        val top = if (o.drop != null) label else 0f
        o.drop?.let { (at, temp) ->
            val x = x(at).coerceIn(0f, widthDp.toFloat())
            text(d.m.units.temp(temp), x, label - 3)
            p.color = faint
            var y = label
            while (y < bottom) {
                c.drawRect(x - 0.5f, y, x + 0.5f, minOf(y + 3, bottom), p)
                y += 6
            }
        }
        // Without rain the wind takes the whole height.
        val wet = hours.any { it.rain > 0 }
        val lane = if (wet) (bottom - top - 6) / 2 else bottom - top
        val area = lane - label - 2
        if (wet) {
            val peak = hours.indices.maxBy { hours[it].rain }
            val base = top + lane
            hours.forEachIndexed { i, h ->
                val height = glanceBarHeight(h.rain, area)
                p.color = if (h.rain > 0) d.tone.text else faint
                val r = minOf(Tokens.Chart.barRadius, height / 2)
                c.drawRoundRect(RectF(i * col + 2, base - height, (i + 1) * col - 2, base), r, r, p)
                if (i == peak) text(d.m.units.precip(h.rain), (i + 0.5f) * col, base - height - 3)
            }
        }
        val least = hours.minOf { it.gust }
        val range = maxOf(hours.maxOf { it.gust } - least, 30.0)
        val xs = hours.indices.map { (it + 0.5f) * col }
        val ys = hours.map { bottom - 3 - ((it.gust - least) / range).toFloat() * (area - 3) }
        line(xs, ys) { hours[it].gust >= Outlook.GUST }
        val peak = hours.indices.maxBy { hours[it].gust }
        dot(xs[peak], ys[peak])
        text(d.m.units.wind(hours[peak].gust), xs[peak], ys[peak] - 7)
        hourLabels()
        return bmp
    }

    fun temperature(): Bitmap {
        val temps = o.temps.filter { it.first <= hours.last().end }
        val values = temps.map { it.second }
        val xs = temps.map { x(it.first).coerceIn(Tokens.Chart.dot, widthDp - Tokens.Chart.dot) }
        val ys = lineYs(listOf(values), label + 8, lineBottom(label + 8, bottom, label + 6), 5.0)[0]
        line(xs, ys) { false }
        val high = values.indices.maxBy { values[it] }
        val low = values.indices.minBy { values[it] }
        dot(xs[high], ys[high])
        text(d.m.units.temp(values[high]), xs[high], ys[high] - 8)
        if (d.m.units.temp(values[low]) != d.m.units.temp(values[high])) {
            dot(xs[low], ys[low])
            text(d.m.units.temp(values[low]), xs[low], ys[low] + label + 3)
        }
        hourLabels()
        return bmp
    }
}

class OutlookWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = OutlookWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetScheduler.refreshNow(context)
    }
}
