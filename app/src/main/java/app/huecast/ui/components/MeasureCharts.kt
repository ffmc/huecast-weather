package app.huecast.ui.components

import app.huecast.domain.UnitFormatter
import app.huecast.domain.Fall
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.huecast.domain.AirHour
import app.huecast.domain.AirQuality
import app.huecast.domain.HourPoint
import app.huecast.domain.STEP_HOURS
import app.huecast.domain.TimeFormat
import app.huecast.domain.WeatherBundle
import app.huecast.domain.smoothSegments
import app.huecast.domain.steps
import app.huecast.domain.topPollen
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.LocalColorSet
import app.huecast.ui.theme.Tokens
import app.huecast.ui.theme.WeatherPalette
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.roundToInt

private val PLOT = 96.dp
private val GAP_DP = Tokens.Space.xxs
private const val GUSTS = .28f
private const val PAST = .4f

/** Everything a page's chart needs to place a column and its texts. */
private class Plot(val scope: DrawScope, private val measurer: TextMeasurer, private val style: TextStyle, val columns: Int) {
    val column = scope.size.width / columns
    val height = scope.size.height
    val gap = with(scope) { GAP_DP.toPx() }
    /** The height of a number. */
    val text = measurer.measure("0", style).size.height.toFloat()

    fun x(column: Float) = this.column * (column + .5f)
    fun hour(i: Int) = x(i.toFloat() / STEP_HOURS)

    fun number(value: String, x: Float, y: Float, color: Color) {
        val t = measurer.measure(value, style)
        scope.drawText(t, color, Offset((x - t.size.width / 2).coerceIn(0f, maxOf(0f, scope.size.width - t.size.width)), y))
    }

    /** Every number, or every second or third where they would touch. Each is centred on its column at the height from [y]. */
    fun numbers(texts: List<String?>, color: (Int) -> Color, y: (Int) -> Float) {
        val every = every(texts.maxOf { if (it == null) 0 else measurer.measure(it, style).size.width }, column)
        texts.forEachIndexed { i, s -> if (s != null && i % every == 0) number(s, x(i.toFloat()), y(i), color(i)) }
    }

    /** A curve through the [ys] of the hours, level up to both edges. */
    fun curve(ys: List<Float>): List<Offset> =
        listOf(Offset(0f, ys.first())) + ys.mapIndexed { i, y -> Offset(hour(i), y) }.filter { it.x < scope.size.width } + Offset(scope.size.width, ys.last())

    fun gradient(colors: List<Color>): Brush {
        val stops = colors.mapIndexed { i, c -> (hour(i) / scope.size.width) to c }.filter { it.first <= 1f }
        return Brush.horizontalGradient(*(if (stops.size > 1) stops else stops + stops).toTypedArray(), startX = 0f, endX = scope.size.width)
    }
}

private fun every(widest: Int, column: Float) = ceil((widest + 4) / column).toInt().coerceAtLeast(1)

private fun Path.along(points: List<Offset>) =
    smoothSegments(points.map { it.x }, points.map { it.y }).forEach { cubicTo(it.x1, it.y1, it.x2, it.y2, it.x, it.y) }

private fun line(points: List<Offset>) = Path().apply { moveTo(points[0].x, points[0].y); along(points) }

private fun under(points: List<Offset>, bottom: Float) = line(points).apply { lineTo(points.last().x, bottom); lineTo(points[0].x, bottom); close() }

private fun DrawScope.line(points: List<Offset>, brush: Brush, alpha: Float = 1f) =
    drawPath(line(points), brush, alpha, Stroke(Tokens.Chart.line.dp.toPx(), cap = StrokeCap.Round))

@Composable
private fun PlotCanvas(columns: Int, modifier: Modifier = Modifier, draw: Plot.() -> Unit) {
    val measurer = rememberTextMeasurer()
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    Canvas(modifier.fillMaxWidth().height(PLOT * scale)) { Plot(this, measurer, HuecastType.smallStrong, columns).draw() }
}

/** A row of texts, one under each column, or under every second or third where they would touch. */
@Composable
internal fun StepTexts(texts: List<String>, style: TextStyle, color: Color, strong: Int? = null) {
    val c = Huecast.colors
    val measurer = rememberTextMeasurer()
    val high = with(LocalDensity.current) { measurer.measure("0", style).size.height.toDp() }
    Canvas(Modifier.fillMaxWidth().height(high)) {
        val column = size.width / texts.size
        val all = texts.map { measurer.measure(it, style) }
        val every = every(all.maxOf { it.size.width }, column)
        val first = (strong ?: 0) % every
        all.forEachIndexed { i, t ->
            if (i % every == first) drawText(t, if (i == strong) c.text else color, Offset((column * (i + .5f) - t.size.width / 2).coerceIn(0f, maxOf(0f, size.width - t.size.width)), 0f))
        }
    }
}

/** A chart over its hours. */
@Composable
private fun Frame(labels: List<String>, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Tokens.Space.sm)) {
        content()
        StepTexts(labels, HuecastType.axis, Huecast.colors.textSecondary, labels.indexOf(NOW).takeIf { it >= 0 })
    }
}

/** A band as thick as the wind, with a pale edge as thick as the gusts, over the wind's arrows. */
@Composable
internal fun WindChart(wind: List<Double>, gusts: List<Double>, directions: List<Int>, labels: List<String>, number: (Double) -> String) = Frame(labels) {
    val c = Huecast.colors
    val each = wind.steps().map { it.first() }
    val strongest = wind.zip(gusts, ::windStep).steps().map { it.max() }
    PlotCanvas(labels.size) {
        val brush = gradient(wind.zip(gusts, ::windColor))
        // A gale fills the height, so a breeze always looks like one.
        val full = maxOf(Tokens.Steps.wind[4].second, (wind + gusts).max())
        val least = with(scope) { 1.dp.toPx() }
        fun band(values: List<Double>): Path {
            val half = values.map { maxOf((it / full).toFloat() * height / 2, least) }
            val top = curve(half.map { height / 2 - it })
            val bottom = curve(half.map { height / 2 + it }).reversed()
            return line(top).apply { lineTo(bottom[0].x, bottom[0].y); along(bottom); close() }
        }
        scope.drawPath(band(wind.zip(gusts, ::maxOf)), brush, GUSTS)
        scope.drawPath(band(wind), brush)
    }
    StepTexts(each.map(number), HuecastType.smallStrong, c.text)
    val axis = dp(HuecastType.small)
    BlockCanvas(Modifier.fillMaxWidth().height(textRow(axis).dp), boardColors(c.surface), axis) { w ->
        val column = w / labels.size
        strongest.forEachIndexed { i, step -> wind(step, directions[i * STEP_HOURS], i * column + 1, 0f, column - 2, textRow(axis)) }
    }
}

/** The rain or snow of every three hours, rain in the colour of its wettest one, with the highest chance below it. Units only when there is snow. */
@Composable
internal fun RainChart(hours: List<HourPoint>, labels: List<String>, units: UnitFormatter) = Frame(labels) {
    val c = Huecast.colors
    val colors = boardColors(c.surface)
    val falls = hours.steps().map(::Fall)
    PlotCanvas(labels.size) {
        val room = height - text - gap * 2
        val full = maxOf(Tokens.Chart.rainHourMax.toDouble(), falls.maxOf { it.amount })
        val tops = falls.mapIndexed { i, fall ->
            val least = with(scope) { Tokens.Chart.barMinHeight.dp.toPx() }
            val h = maxOf(least, (fall.amount / full).toFloat() * room)
            val r = minOf(h * Tokens.Board.blockCorner, with(scope) { (Tokens.Board.word * Tokens.Board.blockCorner).dp.toPx() })
            scope.fallBlock(Color(colors.falling(fall.most, fall.snow)), Offset(i * column + gap / 2, height - h), Size(column - gap, h), r, Color(colors.snowEdge))
            height - h
        }
        numbers(falls.map { if (it.amount > 0) it.text(units).substringBefore(' ') else null }, { c.text }) { tops[it] - text - gap }
    }
    if (falls.any { it.snow }) StepTexts(falls.map { if (it.amount > 0) it.text(units).substringAfter(' ') else "" }, HuecastType.axis, c.textSecondary)
    StepTexts(hours.steps().map { step -> "${step.maxOf { it.precipProbability }}%" }, HuecastType.axis, c.textSecondary)
}

/** The felt temperature drawn as in the forecast, under or over a dashed line for the real one. */
@Composable
internal fun FeelsChart(feels: List<Double>, actual: List<Double>, labels: List<String>, number: (Double) -> String) = Frame(labels) {
    val c = Huecast.colors
    val colors = boardColors(c.surface)
    val palette = LocalColorSet.current
    PlotCanvas(labels.size) {
        val low = (feels + actual).min()
        val range = maxOf((feels + actual).max() - low, 5.0)
        val edge = gap * 2
        val bottom = height - text - edge * 2
        fun y(t: Double) = bottom - ((t - low) / range).toFloat() * (bottom - edge)
        val points = curve(feels.map(::y))
        scope.drawPath(under(points, height), gradient(feels.map { Color(colors.shade(it)) }))
        scope.line(points, gradient(feels.map { WeatherPalette.temperature(it, palette) }))
        val dash = with(scope) { PathEffect.dashPathEffect(floatArrayOf(Tokens.Chart.dashOn.dp.toPx(), Tokens.Chart.dashOff.dp.toPx())) }
        scope.drawPath(line(curve(actual.map(::y))), c.textSecondary, style = Stroke(with(scope) { Tokens.Chart.line.dp.toPx() * .6f }, pathEffect = dash))
        val each = feels.steps().map { it.first() }
        numbers(each.map(number), { Color(colors.chartText(each[it], colors.shade(each[it]))) }) { y(each[it]) + edge }
    }
}

/** Filled like a glass, from 0 to 100%. */
@Composable
internal fun HumidityChart(values: List<Int>, labels: List<String>) = Frame(labels) {
    val c = Huecast.colors
    val colors = boardColors(c.surface)
    fun color(v: Int) = humidityBands.last { v >= it.from }.color
    PlotCanvas(labels.size) {
        val corner = CornerRadius(with(scope) { (Tokens.Board.word * Tokens.Board.blockCorner).dp.toPx() })
        val glass = Path().apply { addRoundRect(RoundRect(0f, 0f, scope.size.width, height, corner)) }
        fun y(v: Int) = height * (1 - v / 100f)
        scope.drawPath(glass, Color(colors.quiet))
        scope.clipPath(glass) { drawPath(under(curve(values.map(::y)), height), gradient(values.map(::color))) }
        val each = values.steps().map { it.first() }
        // Near the bottom a number goes above the level.
        fun inside(v: Int) = y(v) + gap * 2 + text <= height
        numbers(each.map { "$it" }, { if (inside(each[it])) Color(colors.on(color(each[it]).toArgb())) else c.text }) { i ->
            each[i].let { if (inside(it)) y(it) + gap * 2 else y(it) - text - gap }
        }
    }
}

/** One day's UV as a hill, with a line under the hours that need protection. [now] is the hour of this moment, if it is on this day. */
@Composable
internal fun UvChart(values: List<Double>, times: List<String>, now: Int?) {
    val palette = LocalColorSet.current
    val c = Huecast.colors
    val every = ceil(values.size / 8f).toInt().coerceAtLeast(1)
    val labels = times.chunked(every).map { it.first() }
    Frame(labels) {
        PlotCanvas(labels.size * every) {
            val mark = with(scope) { Tokens.Chart.line.dp.toPx() }
            val base = height - gap - mark
            val top = text + gap * 2
            val full = maxOf(6.0, values.max())
            fun y(v: Double) = base - (v / full).toFloat() * (base - top)
            // Labels start every group of hours, so the hours sit at the start of their columns too.
            fun at(i: Int) = column * (i + every / 2f)
            val points = listOf(Offset(0f, base)) + values.mapIndexed { i, v -> Offset(at(i), y(v)) }.filter { it.x < scope.size.width } + Offset(scope.size.width, base)
            val stops = values.mapIndexed { i, v -> at(i) / scope.size.width to WeatherPalette.uv(v, palette) }.filter { it.first <= 1f }
            scope.drawPath(under(points, base), Brush.horizontalGradient(*(stops + stops.last()).toTypedArray(), startX = 0f, endX = scope.size.width))
            val exposed = values.indices.filter { values[it] >= 3 }
            if (exposed.isNotEmpty()) scope.drawLine(
                c.text, Offset(at(exposed.first()), height - mark / 2), Offset(minOf(at(exposed.last() + 1), scope.size.width), height - mark / 2), mark, StrokeCap.Round,
            )
            val peak = values.indices.maxBy { values[it] }
            number("${values[peak].roundToInt()}", at(peak), y(values[peak]) - text - gap, c.text)
            if (now != null && at(now) < scope.size.width) scope.chartDot(Offset(at(now), y(values[now])), c.text, c.surface)
        }
    }
}

/** A column of tracks for every three hours, filled up to its level. */
@Composable
internal fun LevelsChart(levels: List<Int>, colors: List<Color>, labels: List<String>) = Frame(labels) {
    val quiet = Color(boardColors(Huecast.colors.surface).quiet)
    val track = Tokens.Board.track.dp
    Canvas(Modifier.fillMaxWidth().height((track + GAP_DP) * colors.size)) {
        val column = size.width / levels.size
        val gap = GAP_DP.toPx()
        val h = track.toPx()
        levels.forEachIndexed { i, level ->
            colors.indices.forEach { k ->
                drawRoundRect(
                    if (k < level) colors[level - 1] else quiet,
                    Offset(i * column + gap / 2, size.height - (k + 1) * (h + gap)), Size(column - gap, h), CornerRadius(h * Tokens.Board.blockCorner),
                )
            }
        }
    }
}

/** A block for every three hours that fills from 0 to 100 in the colour of its level. Extreme air, over 100, fills all of it. */
@Composable
internal fun AirChart(values: List<Int>, labels: List<String>) = Frame(labels) {
    val c = Huecast.colors
    val colors = boardColors(c.surface)
    val palette = LocalColorSet.current
    fun color(v: Int) = WeatherPalette.aqi(v, palette)
    PlotCanvas(labels.size) {
        val corner = CornerRadius(with(scope) { (Tokens.Board.word * Tokens.Board.blockCorner).dp.toPx() })
        fun y(v: Int) = height * (1 - v.coerceAtMost(100) / 100f)
        values.forEachIndexed { i, v ->
            val left = i * column + gap / 2
            val block = Path().apply { addRoundRect(RoundRect(left, 0f, left + column - gap, height, corner)) }
            scope.drawPath(block, Color(colors.quiet))
            scope.clipPath(block) { drawRect(color(v), Offset(left, y(v)), Size(column - gap, height - y(v))) }
        }
        // The number is in the fill, or right above a low one.
        fun inside(v: Int) = y(v) + gap * 2 + text <= height
        numbers(values.map { "$it" }, { if (inside(values[it])) Color(colors.on(color(values[it]).toArgb())) else c.text }) { i ->
            values[i].let { if (inside(it)) y(it) + gap * 2 else y(it) - text - gap }
        }
    }
}

/** A plain line, as only the direction matters. The hours before [now], a column, are faded. */
@Composable
internal fun PressureChart(values: List<Double>, now: Int, labels: List<String>, number: (Double) -> String) = Frame(labels) {
    val c = Huecast.colors
    PlotCanvas(labels.size) {
        val middle = (values.max() + values.min()) / 2
        // A change of less than 10 hPa does not look like a storm.
        val range = maxOf(values.max() - values.min(), 10.0)
        val top = text + gap * 4
        val bottom = height - gap * 4
        fun y(v: Double) = (top + bottom) / 2 - ((v - middle) / range).toFloat() * (bottom - top)
        val colors = values.indices.map { c.air.copy(alpha = if (it < now * STEP_HOURS) PAST else 1f) }
        scope.line(curve(values.map(::y)), gradient(colors))
        val each = values.steps().map { it.first() }
        scope.guide(y(each[now]), c.border)
        scope.chartDot(Offset(x(now.toFloat()), y(each[now])), c.air, c.surface)
        numbers(each.map(number), { if (it < now) c.textSecondary else c.text }) { y(each[it]) - text - gap * 4 }
    }
}

/** From [clear] at 10 km to [thick] in the thickest fog. */
private fun fog(metres: Double, clear: Color, thick: Color) =
    lerp(clear, thick, (1 - ln(1 + metres / 250) / ln(1 + 10_000.0 / 250)).toFloat().coerceIn(0f, 1f))

/** Each level in the chart's colour for where it starts. */
@Composable
internal fun visibilityBands(): List<Band> {
    val c = Huecast.colors
    val quiet = Color(boardColors(c.surface).quiet)
    return listOf("Fog" to 0.0, "Mist" to 1000.0, "Haze" to 4000.0, "Clear" to 10000.0).map { (name, from) -> Band(name, from, fog(from, quiet, c.air)) }
}

/** Blocks that fill with fog: empty from 10 km, full in the thickest fog. */
@Composable
internal fun FogChart(metres: List<Double>, labels: List<String>, number: (Double) -> String) = Frame(labels) {
    val c = Huecast.colors
    val quiet = Color(boardColors(c.surface).quiet)
    val worst = metres.steps().map { it.min() }
    PlotCanvas(labels.size) {
        val corner = CornerRadius(with(scope) { (Tokens.Board.word * Tokens.Board.blockCorner).dp.toPx() })
        worst.forEachIndexed { i, m ->
            scope.drawRoundRect(fog(m, quiet, c.air), Offset(i * column + gap / 2, 0f), Size(column - gap, height), corner)
        }
    }
    StepTexts(worst.map(number), HuecastType.smallStrong, c.text)
}

/** The hours from now on, the first with the weather of this moment. */
internal fun hoursAhead(bundle: WeatherBundle, now: Long): List<HourPoint> {
    val cur = bundle.current
    return bundle.hourly.filter { it.time + 3600 > now }.mapIndexed { i, h ->
        if (i > 0) h else h.copy(
            temperature = cur.temperature, feelsLike = cur.feelsLike, humidity = cur.humidity, windSpeed = cur.windSpeed, windGust = cur.windGust,
            windDirection = cur.windDirection, uvIndex = cur.uvIndex, pressure = cur.pressure, visibility = cur.visibility,
        )
    }
}

/** The same for air quality and pollen. */
internal fun airAhead(air: AirQuality, now: Long): List<AirHour> = air.hourly.filter { it.time + 3600 > now }.mapIndexed { i, h ->
    if (i > 0) h else h.copy(europeanAqi = air.europeanAqi ?: h.europeanAqi, pollenLevel = h.pollenLevel?.let { topPollen(air.pollen) })
}

private const val NOW = "Now"

/** The hour each step starts at, the one at [now] being "Now". */
internal fun stepLabels(times: List<Long>, time: TimeFormat, now: Int? = 0) = times.steps().mapIndexed { i, step -> if (i == now) NOW else time.hour(step[0]) }

internal fun List<Band>.at(value: Double) = last { value >= it.from || it === first() }
