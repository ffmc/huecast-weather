package app.huecast.widget

import app.huecast.ui.components.windWords
import app.huecast.ui.components.boltWidth
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import app.huecast.R
import app.huecast.domain.Condition
import app.huecast.domain.ColorSet
import app.huecast.domain.runs
import app.huecast.domain.tempStrip
import app.huecast.ui.components.BlockPainter
import app.huecast.ui.components.BoardColors
import app.huecast.ui.components.Cell
import app.huecast.ui.components.DAY_PARTS
import app.huecast.ui.components.GAP
import app.huecast.ui.components.LARGE_TEXT
import app.huecast.ui.components.SPACE
import app.huecast.ui.components.STRONG
import app.huecast.ui.components.Sky
import app.huecast.ui.components.WET
import app.huecast.ui.components.dayCell
import app.huecast.ui.components.rainSoon
import app.huecast.ui.components.sky
import app.huecast.ui.components.windStep
import app.huecast.ui.theme.Tokens
import kotlin.math.ceil

private val PAD_X = Tokens.Widget.paddingHorizontal.toFloat()
private val PAD_Y = Tokens.Widget.paddingVertical.toFloat()

/** Draws the widget at [w] by [h] dp: this moment, then the hours, the days or both. */
internal class BoardDrawing(
    context: Context,
    canvas: Canvas,
    private val light: Boolean,
    private val fs: TextScale,
    private val w: Float,
    private val h: Float,
) : BlockPainter(context, canvas, fs.dp(Tokens.Widget.axisSize)) {
    private val small = fs.dp(Tokens.Widget.smallSize)
    private val metric = fs.dp(Tokens.Widget.metricSize)
    /** One launcher row: the text moves to the left and only the essentials stay. */
    private val short = h < 120 * fs.rows
    /** Too narrow for the forecast beside this moment, so it goes below. */
    val stacked = !short && w < 230 * fs.rows
    /** The least height of a day's row. */
    private val leastDay get() = maxOf(Tokens.Space.xl.value, metric * 1.28f)
    /** Tall enough for the hours above three days. */
    val both = !stacked && !short && h >= 125 * fs.rows + Tokens.Space.xxl.value + 3 * leastDay
    /** The height of the block with the condition. */
    private val word = fs.dp(Tokens.Board.word.toInt())
    private val padY = if (short) Tokens.Space.sm.value else PAD_Y
    /** Too narrow for even one hour: only this moment. */
    val alone = !stacked && w - PAD_X * 2 - fs.dp(62) - Tokens.Space.md.value < width("00:00", axis)
    private val leftWidth = if (alone) w - PAD_X * 2 else if (short) fs.dp(62) else fs.dp(98)
    /** The least height of the lines with sky, rain and wind. */
    private val leastLines = metric * 1.22f * 3
    private val topEnd = if (!both) h - padY else {
        val full = padY + metric * 2.55f + fs.dp(Tokens.Widget.temperatureSizes[0]) * .86f + SPACE + leastLines + 1
        // The lines beside the hours get their room, as long as three days still fit below.
        maxOf((h * .53f).coerceIn(125 * fs.rows, 190 * fs.rows), minOf(full, h - PAD_Y - Tokens.Space.sm.value - SPACE - leastDay * 3))
    }
    /** Where this moment ends when the forecast is below it: room for a readable temperature, but the forecast keeps its rows. */
    private val stackedBlocks = minOf(padY + metric * 2.65f + fs.dp(30) + GAP, h - padY - SPACE * 2 - axis * 1.25f - tall - ceil(metric * 1.35f) - GAP * 2)
        .coerceAtLeast(padY + word + SPACE + row)
    val forecastLeft = PAD_X + leftWidth + Tokens.Space.md.value
    val forecastTop = stackedBlocks + SPACE * 2

    private lateinit var m: WidgetModel

    /** Returns what the widget says, for screen readers. */
    fun draw(model: WidgetModel?, days: Boolean): String {
        c = BoardColors(light, model?.palette ?: ColorSet.Standard)
        rect(0f, 0f, w, h, Tokens.Board.corner, c.background)
        if (model == null) return message("Open Huecast to set up", w, h, metric, PAD_X)
        m = model
        units = model.units
        val said = current()
        val x = if (stacked) PAD_X else forecastLeft
        val top = if (stacked) forecastTop else padY
        val space = w - PAD_X - x
        if (!alone) columns(fitting(if (days && !both) dayCells() else hourCells(), space), x, top, space, topEnd, if (short) axis else metric)
        if (both) {
            val line = topEnd + Tokens.Space.sm.value
            rect(PAD_X, line, w - PAD_X * 2, Tokens.Chart.rule, 0f, c.quiet)
            dayRows(PAD_X, line + SPACE, w - PAD_X * 2, h - padY)
        }
        return said
    }

    // ---- this moment ----

    private fun current(): String {
        val hour = m.hours.firstOrNull()
        val now = m.bundle.current
        val speed = if (m.stale) hour?.windSpeed ?: now.windSpeed else now.windSpeed
        val direction = if (m.stale) hour?.windDirection ?: now.windDirection else now.windDirection
        val amount = if (m.stale) hour?.precipitation ?: 0.0 else now.precipitation
        // The umbrella agrees with the sky, even when the amount rounds to nothing.
        val falling = if (m.condition.isPrecip) maxOf(amount, WET) else amount
        val snowing = (if (falling >= WET) m.condition else m.hours.drop(1).take(24).firstOrNull { it.precipitation >= WET }?.condition)?.isSnow == true
        val rain = rainSoon(falling, m.condition, m.hours.drop(1), m.now, m.time)
        val soon = rain.drop(1)
        val gust = if (m.stale) hour?.windGust ?: 0.0 else now.windGust
        val step = windStep(speed, gust)
        val kind = sky(m.condition)
        val said = if (kind == Sky.Clear) "Clear" else m.condition.label

        val words = windWords(speed, gust)
        val mark = if (snowing) R.drawable.ic_hazard_snow else R.drawable.ic_rain
        fun condition(x: Float, y: Float, width: Float) {
            val back = if (falling >= WET) cellBlock(Cell("", kind, m.isDay, 0, falling, 0.0, 0, 0.0, null, snow = snowing), x, y, width, word) else skyBlock(x, y, width, word, kind, m.isDay)
            val gap = if (falling >= WET) 0f else word * (1 - kind.level)
            if (kind == Sky.Cloudy) inside(listOf(said), x, y + gap, width, word - gap, c.on(back))
            else inside(listOf(said), x, y, width, if (kind == Sky.Partly && gap > 0) gap else word, c.on(back))
        }

        // A shorter word before smaller text.
        fun fit(names: List<String>, room: Float) =
            listOf(metric, axis).firstNotNullOfOrNull { size -> names.firstOrNull { width(it, size) <= room }?.let { it to size } }

        // Sky, rain and wind, each on a line with its sign. Where the longest sky does not fit beside one, it is in a block.
        fun lines(x: Float, width: Float, top: Float, bottom: Float): Boolean {
            val lead = metric * 1.6f
            val from = x + lead + SPACE
            val inBlock = from + width(Condition.PartlyCloudy.label, axis) > x + width
            if (bottom - top < if (inBlock) word + SPACE + metric * 2.5f else leastLines) return false
            val each = if (inBlock) metric * 1.25f else ((bottom - top) / 3).coerceAtMost(metric * 1.7f)
            fun line(i: Int) = bottom - each * (2.5f - i)
            fun name(names: List<String>, at: Float, i: Int) = fit(names, x + width - at)?.let { (name, size) -> label(name, at, line(i), size, c.ink) }
            val sign = metric * 1.1f
            if (inBlock) condition(x, bottom - each * 2 - SPACE - word, width) else {
                weatherBlock(Cell("", kind, m.isDay, 0, falling, 0.0, 0, 0.0, null, snow = snowing), x, line(0) - sign / 2, lead, sign)
                name(if (m.condition == Condition.Thunderstorm) listOf(said, "Thunder") else listOf(said), from, 0)
            }
            icon(mark, x + lead / 2, line(1), metric * 1.3f, c.secondary)
            // Without its hour only where it does not fit in the small size either.
            name(soon.filter { width(it, axis) <= x + width - from }.take(1), from, 1)
            val arrows = maxOf(windWidth(step), lead)
            wind(step, direction, x, line(2) - each / 2, arrows, each)
            name(words, x + arrows + SPACE, 2)
            return true
        }

        // Without room for that, rain and wind share a line.
        fun blocks(x: Float, width: Float, top: Float, bottom: Float) {
            if (lines(x, width, top, bottom)) return
            val line = bottom - row / 2
            val size = axis * 1.35f
            val from = x + size + SPACE
            val fitting = soon.firstOrNull { from + width(it, axis) + SPACE + windWidth(step) * .6f <= x + width }
            // Strong wind never leaves: the hour of the rain does, as the forecast has it, or the whole sign when it stays dry.
            val next = fitting ?: if (step >= STRONG) "" else soon.last()
            val sign = next.isNotEmpty() || soon.last() != "Dry"
            if (sign) icon(mark, x + size / 2, line, size, c.secondary)
            label(next, from, line, axis, c.ink)
            val end = if (sign) from + width(next, axis) + SPACE else x
            val free = x + width - end
            if (free >= windWidth(step) * .6f) minOf(free, windWidth(step)).let { wind(step, direction, x + width - it, bottom - row, it, row) }
            if (bottom - row - SPACE - word < top) return
            condition(x, bottom - row - SPACE - word, width)
        }

        val place = if (short) axis else metric
        val textWidth = if (stacked) (w - PAD_X * 2) * .46f else leftWidth
        label(clip(m.bundle.place.name, place, textWidth), PAD_X, padY + place * .6f, place, c.secondary, true)
        val placeEnd = padY + place * 1.25f
        val feels = m.feelsLike
        val feelsRow = if (feels == null) 0f else metric * 1.3f
        val sizes = Tokens.Widget.temperatureSizes.map { fs.dp(it) }
        // The largest temperature that leaves room for everything under it.
        val under = if (short) row + GAP else if (stacked) feelsRow else feelsRow + SPACE + leastLines
        val end = if (stacked) stackedBlocks else topEnd
        val big = sizes.firstOrNull { placeEnd + it * .86f + under <= end && width(degrees(m.temperature), it, true) <= textWidth }
            ?: minOf(sizes.last(), (end - under - placeEnd) / .86f)
        label(degrees(m.temperature), PAD_X, placeEnd + big * .43f, big, c.temperatureText(m.temperature, big >= fs.dp(LARGE_TEXT)), true)
        val bigEnd = placeEnd + big * .86f
        if (feels != null && !short) {
            val lead = "Feels "
            label(lead, PAD_X, bigEnd + feelsRow / 2, small, c.secondary)
            label(degrees(feels), PAD_X + width(lead, small), bigEnd + feelsRow / 2, metric, c.temperatureText(feels), true)
        }
        when {
            short -> blocks(PAD_X, leftWidth, end - row, end)
            stacked -> (PAD_X + textWidth + SPACE).let { blocks(it, w - PAD_X - it, padY, stackedBlocks) }
            else -> blocks(PAD_X, leftWidth, bigEnd + feelsRow + SPACE, end)
        }
        return "${m.bundle.place.name}, ${degrees(m.temperature)}, $said, ${words.first().lowercase()}, ${m.units.wind(speed)}, ${rain.first()}"
    }

    // ---- hours or days, as columns ----

    private fun hourCells() = m.hours.drop(1).take(COLUMNS).map {
        Cell(m.time.hour(it.time), sky(it.condition), it.isDay, it.precipProbability, it.precipitation, it.windSpeed, it.windDirection, it.temperature, null, step = windStep(it.windSpeed, it.windGust), snow = it.condition.isSnow)
    }

    private fun fitting(cells: List<Cell>, w: Float): List<Cell> {
        val widest = cells.maxOfOrNull { width(it.name, axis) } ?: return cells
        return cells.take(((w + GAP) / (widest + SPACE * 2 + GAP)).toInt().coerceAtLeast(1))
    }

    private fun dayCells() = m.days.drop(1).take(COLUMNS).map { it.point }.map { day ->
        val wettest = m.bundle.stripHours.filter { it.time >= day.date && it.time < day.date + 86_400 }.maxOfOrNull { it.precipitation } ?: 0.0
        Cell(
            m.time.weekday(day.date + 12 * 3600), sky(day.condition), true, day.precipProbability, wettest,
            day.windMax, day.windDirection, day.tempMax, day.tempMin, step = windStep(day.windMax, day.gustMax), snow = day.snow,
        )
    }

    // ---- days, as rows below the hours ----

    private fun dayRows(x0: Float, y0: Float, w: Float, end: Float) {
        val head = if (fs.rows <= LARGE && end - y0 - Tokens.Space.lg.value >= leastDay * 3) Tokens.Space.lg.value else 0f
        val room = end - y0 - head
        // Three days first, then one more only once every row has a comfortable height.
        val days = m.days.drop(1).take((room / (28 * fs.rows)).toInt().coerceIn(3, 7)).map { it.point }
        if (days.isEmpty()) return
        val high = room / days.size
        val gap = Tokens.Space.sm.value
        val noon = days.map { it.date + 12 * 3600 }

        val names = noon.map { m.time.weekday(it) }
        val dates = noon.map { "${m.time.dayOfMonth(it)}" }
        val nameW = names.maxOf { width(it, metric, true) }
        val dateW = dates.maxOf { width(it, axis) } + SPACE
        val lowW = days.maxOf { width(degrees(it.tempMin), metric, true) }
        val highW = days.maxOf { width(degrees(it.tempMax), metric, true) }
        val cells = days.mapIndexed { i, day -> dayCell(day, m.bundle.stripHours, names[i], m.units) }
        val skyW = width("100%", axis, true) + SPACE * 2 + if (cells.any { it.wet && it.snow }) boltWidth(axis) else 0f
        val free = w - nameW - skyW - lowW - highW - gap * 4
        val dated = free - dateW >= STRIP_PARTS
        val strip = free - if (dated) dateW else 0f
        val skyX = x0 + nameW + (if (dated) dateW else 0f) + gap
        val stripX = x0 + w - highW - gap - strip

        if (head > 0 && strip >= STRIP_PARTS) DAY_PARTS.forEachIndexed { k, (icon, _) ->
            icon(icon, stripX + strip * (k + .5f) / 4, y0 + head / 2, Tokens.Space.md.value, c.secondary)
        }
        days.forEachIndexed { i, day ->
            val y = y0 + head + high * (i + .5f)
            if (i > 0) rect(x0, y - high / 2, w, Tokens.Chart.rule, 0f, c.quiet)
            label(names[i], x0, y, metric, c.ink, true)
            if (dated) label(dates[i], x0 + nameW + SPACE, y, axis, c.secondary)
            // Strong wind has its arrows below the block, which gets lower to make room, as in the app.
            val arrows = if (cells[i].step >= STRONG) minOf(axis, high - GAP - axis * 1.15f) else 0f
            val block = if (arrows > 0) minOf(row, high - GAP - arrows) else minOf(tall, high - SPACE)
            val top = y - (block + arrows) / 2
            weatherBlock(cells[i], skyX, top, skyW, block)
            if (arrows > 0) {
                val wide = minOf(skyW, cells[i].step * arrows * 1.25f)
                wind(cells[i].step, day.windDirection, skyX + (skyW - wide) / 2, top + block + GAP / 2, wide, arrows)
            }
            label(degrees(day.tempMin), stripX - gap, y, metric, c.temperatureText(day.tempMin), true, Paint.Align.RIGHT)
            label(degrees(day.tempMax), x0 + w, y, metric, c.temperatureText(day.tempMax), true, Paint.Align.RIGHT)
            if (strip > SPACE * 4) strip(day.date, stripX, y, strip)
        }
    }

    /** The app's temperature strip. */
    private fun strip(start: Long, x: Float, y: Float, w: Float) {
        val hours = m.bundle.stripHours.filter { it.time >= start && it.time < start + 86_400 }
        val data = tempStrip(start, hours)
        val temps = data.softened()
        val top = y - Tokens.Board.track / 2
        val part = (w - GAP * 3) / 4
        fun at(hour: Int) = x + (hour / 6) * (part + GAP) + (hour % 6) * part / 6
        for (k in 0..3) {
            val from = at(k * 6)
            val shape = block(from, top, part, Tokens.Board.track)
            val stops = (k * 6 until k * 6 + 6).mapNotNull { hour -> temps[hour]?.let { at(hour) + part / 12 to c.temperature(it) } }
            if (stops.isEmpty()) {
                fill(shape, c.quiet)
                continue
            }
            fill.color = c.ink
            fill.shader = gradient(from, from + part, stops)
            canvas.drawPath(shape, fill)
            fill.shader = null
            val wet = data.rain.flatMap { run -> run.filter { it / 6 == k }.runs() }
            for (run in wet) {
                val under = hours.filter { ((it.time - start) / 3600).toInt() in run }
                val color = if (under.all { it.snow }) c.snowEdge else c.rain(under.maxOf { it.precipitation })
                rect(at(run.first), top - GAP - Tokens.Chart.line, part / 6 * run.count(), Tokens.Chart.line, GAP / 2, color)
            }
        }
    }
}

/** The most hours or days shown as columns. */
private const val COLUMNS = 5

/** The narrowest temperature strip with the icons of the parts of the day above it. */
private const val STRIP_PARTS = 48f
