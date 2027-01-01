package app.huecast.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.toArgb
import app.huecast.R
import app.huecast.domain.OutlookHour
import app.huecast.domain.OutlookLine
import app.huecast.domain.Signal
import app.huecast.domain.ColorSet
import app.huecast.ui.components.BlockPainter
import app.huecast.ui.components.BoardColors
import app.huecast.ui.components.GAP
import app.huecast.ui.components.LARGE_TEXT
import app.huecast.ui.components.SPACE
import app.huecast.ui.components.WET
import app.huecast.ui.components.dayCell
import app.huecast.ui.components.hazardMark
import app.huecast.ui.components.windStep
import app.huecast.ui.theme.Tokens

private val PAD_X = Tokens.Widget.paddingHorizontal.toFloat()

/** Draws the widget at [w] by [h] dp: the temperature now, and a lane of 12 hours for each thing that is coming. */
internal class GlanceDrawing(
    context: Context,
    canvas: Canvas,
    private val light: Boolean,
    private val fs: TextScale,
    private val w: Float,
    private val h: Float,
) : BlockPainter(context, canvas, fs.dp(Tokens.Widget.axisSize)) {
    private val metric = fs.dp(Tokens.Widget.metricSize)
    private val wide = w >= 230 * fs.rows
    /** One launcher row: the temperature moves beside the lane. */
    private val short = h < 120 * fs.rows
    private val padY = if (short) Tokens.Space.sm.value else Tokens.Widget.paddingVertical.toFloat()
    private val bottom = h - padY
    private val hoursRow = axis * 1.25f

    private lateinit var m: WidgetModel
    /** The days shown. */
    private var columns = 0

    /** How many lanes or, on a quiet day, rows of blocks the widget had room for. */
    var lanes = 0
        private set

    /** Returns what the widget says, for screen readers. */
    fun draw(model: WidgetModel?): String {
        c = BoardColors(light, model?.palette ?: ColorSet.Standard)
        rect(0f, 0f, w, h, Tokens.Board.corner, c.background)
        if (model == null) return message("Open Huecast to set up", w, h, metric, PAD_X)
        m = model
        units = model.units
        val place = m.bundle.place.name
        val sizes = Tokens.Widget.temperatureSizes.map { fs.dp(it) }
        val now = degrees(m.temperature)
        val value = fs.dp(Tokens.Widget.valueSize)
        fun temperature(y: Float, size: Float) = label(now, PAD_X, y, size, c.temperatureText(m.temperature, size >= fs.dp(LARGE_TEXT)), true)

        if (short && !wide) {
            val big = minOf(sizes.last(), h - padY * 2 - Tokens.Board.track - SPACE)
            val middle = padY + big / 2
            temperature(middle, big)
            val from = PAD_X + width(now, big, true) + SPACE * 2
            words(m.outlook.lines.first(), from, middle, w - PAD_X - from, value, right = true)
            lanes(PAD_X, padY + big + SPACE, w - PAD_X * 2, null)
        } else if (short) {
            val left = fs.dp(62)
            label(clip(place, axis, left), PAD_X, padY + axis * .6f, axis, c.secondary, true)
            val under = padY + axis * 1.25f
            val big = minOf(sizes[2], (bottom - under) / .86f)
            temperature(under + (bottom - under) / 2, big)
            mark(PAD_X + width(now, big, true) + SPACE, under + (bottom - under) / 2, lanes(PAD_X + left + Tokens.Space.md.value, padY, w - PAD_X * 2 - left - Tokens.Space.md.value, value))
        } else {
            val roomy = h >= 230 * fs.rows
            val big = sizes.drop(if (roomy) 0 else if (wide) 2 else 1).let { all -> all.firstOrNull { width(now, it, true) <= w - PAD_X * 2 } ?: all.last() }
            val above = if (wide) 0f else metric * 1.25f
            val right = PAD_X + width(now, big, true) + SPACE * 2
            if (wide) label(clip(place, metric, w - PAD_X - right - metric * 2), w - PAD_X, padY + metric * .6f, metric, c.secondary, true, Paint.Align.RIGHT)
            else label(clip(place, metric, w - PAD_X * 2), PAD_X, padY + metric * .6f, metric, c.secondary, true)
            val middle = padY + above + big * .43f
            temperature(middle, big)
            mark(right - SPACE, middle, lanes(PAD_X, padY + above + big * .86f + SPACE, w - PAD_X * 2, if (wide) fs.dp(Tokens.Widget.headlineSize) else value))
        }
        val days = m.outlook.week.take(columns).map { "${it.name} ${if (it.wet) "${it.point.precipProbability}% rain" else it.point.condition.label} ${degrees(it.point.tempMax)}" }
        return (listOf(place, now) + m.outlook.lines.take(lanes).flatMap { listOfNotNull(it.words.first(), it.note) } + days).joinToString(", ")
    }

    /** A warning in force that no lane shows has its sign beside the temperature. */
    private fun mark(x: Float, y: Float, shown: Int) {
        m.outlook.lines.drop(shown).firstOrNull { it.signal == Signal.Warning && it.start <= m.now }?.let { sign(it, x, y, metric * 1.3f) }
    }

    /** One lane below another down to the end of the widget, with the hours under the last. Without a [size] only the blocks. Returns how many fit. */
    private fun lanes(x: Float, top: Float, width: Float, size: Float?): Int {
        if (m.outlook.week.isNotEmpty()) return 1.also { week(x, top, width, size) }
        val lines = m.outlook.lines
        val text = if (size == null) 0f else size * 1.35f + GAP
        val least = text + Tokens.Board.track
        val timed = bottom - top >= least + hoursRow + GAP
        val end = bottom - if (timed) hoursRow + GAP else 0f
        val space = Tokens.Space.sm.value
        if (m.outlook.hours.isEmpty()) {
            if (size != null) words(lines.first(), x, top + text / 2, width, size)
            return 1.also { lanes = it }
        }
        // One launcher row has one lane, so growing out of it never takes one away.
        val n = (minOf(lines.size, if (short) 1 else MOST) downTo 1).firstOrNull { it * least + (it - 1) * space <= end - top } ?: 1
        val track = ((end - top - (n - 1) * space) / n - text).coerceIn(Tokens.Board.track / 2, if (n == 1 && lines.first().signal in TEMPERATURES) ALONE else minOf(TALLEST / n, column(width) * 3))
        // Room that the blocks do not need goes between the lanes, and then above them.
        val gap = if (n == 1) 0f else ((end - top - n * (text + track)) / (n - 1)).coerceIn(space, Tokens.Space.xl.value)
        val first = end - n * (text + track) - (n - 1) * gap
        lines.take(n).forEachIndexed { i, line ->
            val y = first + i * (text + track + gap)
            if (size != null) words(line, x, y + (text - GAP) / 2, width, size)
            blocks(line, x, y + text, width, track)
        }
        if (timed) times(x, bottom - hoursRow / 2, width)
        lanes = n
        return n
    }

    /** A quiet day: the words, the next days and, with room, the hours of today. What does not fit leaves from the end. */
    private fun week(x: Float, top: Float, width: Float, size: Float?) {
        val text = if (size == null) 0f else size * 1.35f + GAP
        val room = bottom - top - text
        val named = room >= hoursRow + Tokens.Board.track
        val names = if (named) hoursRow else 0f
        val both = !short && room >= names + tall * 2 + GAP
        val today = (size ?: 0f) * 1.35f + GAP
        val rest = room - names - tall * 2 - GAP - Tokens.Space.lg.value - today - STEPS_LEAST - GAP - hoursRow
        val hours = both && size != null && rest >= 0
        val spare = if (hours) rest else room - names - tall * if (both) 2 else 1
        val each = if (both || spare >= 0) minOf(Tokens.Board.word.toFloat().coerceAtLeast(tall), tall + maxOf(spare, 0f) / 2) else minOf(room - names, tall)
        val blocks = names + each + if (both) each + GAP else 0f
        val steps = if (hours) minOf(TALLEST, STEPS_LEAST + rest - (each - tall) * 2) else 0f
        val below = if (hours) Tokens.Space.lg.value + today + steps + GAP + hoursRow else 0f
        var y = bottom - below - blocks

        val least = m.outlook.week.maxOf { maxOf(width(it.name, axis), if (it.wet) width("${it.point.precipProbability}%", axis, true) + GAP else 0f) }
        columns = ((width + GAP) / (least + GAP)).toInt().coerceIn(1, m.outlook.week.size)
        val column = (width - GAP * (columns - 1)) / columns
        if (size != null) words(m.outlook.lines.first(), x, y - text + (text - GAP) / 2, width, size)
        m.outlook.week.take(columns).forEachIndexed { i, day ->
            val left = x + i * (column + GAP)
            if (named) label(day.name, left + column / 2, y + axis * .6f, axis, if (i == 0) c.ink else c.secondary, align = Paint.Align.CENTER)
            val cell = dayCell(day.point, day.strip, day.name, m.units, night = day.night)
            if (each >= row) weatherBlock(cell, left, y + names, column, each)
            else if (cell.wet) fallBlock(left, y + names, column, each, c.falling(cell.likely, cell.snow))
            else skyBlock(left, y + names, column, each, cell.sky, cell.day)
            if (both) {
                val color = c.temperature(day.point.tempMax)
                fallBlock(left, y + names + each + GAP, column, each, color)
                number(degrees(day.point.tempMax), left + column / 2, y + names + each * 1.5f + GAP, axis, color)
            }
        }
        if (hours) {
            y = bottom - below + Tokens.Space.lg.value
            val (said, font) = fitting(listOf("Next 12 hours", "12 hours", "12 h"), width, size!!)
            label(said, x, y + (today - GAP) / 2, font, c.ink, true)
            steps(x, y + today, width, steps)
            times(x, bottom - hoursRow / 2, width)
        }
        lanes = 1 + (if (both) 1 else 0) + if (hours) 1 else 0
    }

    private fun column(width: Float) = (width - GAP * 11) / 12

    private fun blocks(line: OutlookLine, x: Float, y: Float, width: Float, height: Float) {
        if (line.signal in TEMPERATURES) return steps(x, y, width, height)
        val each = column(width)
        m.outlook.hours.forEachIndexed { i, hour -> fallBlock(x + i * (each + GAP), y, each, height, color(line, hour)) }
    }

    /** The temperature of each hour as the height of its block, with a number on the highest, the lowest and now where they fit. */
    private fun steps(x: Float, y: Float, width: Float, height: Float) {
        val each = column(width)
        val hours = m.outlook.hours.map { it.temperature }
        val numbers = height >= STEPS_LEAST
        val high = height - if (numbers) row else 0f
        val least = minOf(Tokens.Board.track.toFloat(), high * .4f)
        val span = maxOf(hours.max() - hours.min(), SPAN)
        val from = (hours.max() + hours.min() - span) / 2
        val tops = hours.map { y + height - least - (high - least) * ((it - from) / span).toFloat() }
        hours.forEachIndexed { i, it -> fallBlock(x + i * (each + GAP), tops[i], each, y + height - tops[i], c.temperature(it)) }
        if (!numbers) return
        val taken = mutableListOf<ClosedFloatingPointRange<Float>>()
        for (i in listOf(hours.indexOf(hours.max()), hours.lastIndexOf(hours.min()), 0).distinct()) {
            val said = degrees(hours[i])
            val wide = width(said, axis, true)
            val left = (x + i * (each + GAP) + (each - wide) / 2).coerceIn(x, x + width - wide)
            if (taken.any { left < it.endInclusive + SPACE * 2 && left + wide > it.start - SPACE * 2 }) continue
            taken += left..left + wide
            val under = hours.indices.filter { x + it * (each + GAP) < left + wide && x + it * (each + GAP) + each > left }.minOf { tops[it] }
            label(said, left, under - row / 2, axis, c.temperatureText(hours[i]), true)
        }
    }

    private fun color(line: OutlookLine, hour: OutlookHour): Int {
        val during = hour.end > maxOf(line.start, m.now) && hour.start < line.end
        return when (line.signal) {
            Signal.Warning -> if (during) c.severity(line.severity) else c.quiet
            Signal.Rain -> if (during || hour.likely) c.falling(maxOf(hour.rain, WET), hour.snow) else c.quiet
            Signal.Gusts -> if (hour.gust >= app.huecast.domain.Outlook.GUST) Tokens.Ramp.wind[maxOf(STRONG_LEVEL, Tokens.Steps.wind.indexOfLast { it.second <= hour.wind })].toArgb() else c.quiet
            else -> c.quiet
        }
    }

    /** "Now", then as many times as fit, each at the start of its block. */
    private fun times(x: Float, y: Float, width: Float) {
        val pitch = column(width) + GAP
        val hours = m.outlook.hours
        val names = hours.mapIndexed { i, it -> if (i == 0) "Now" else m.time.hour(it.start) }
        val widest = names.maxOf { width(it, axis) }
        val step = listOf(3, 4, 6).firstOrNull { widest + SPACE * 2 <= it * pitch } ?: 12
        for (i in hours.indices step step) if (i * pitch + width(names[i], axis) <= width) label(names[i], x + i * pitch, y, axis, if (i == 0) c.ink else c.secondary)
    }

    /** The sign, the longest words that fit and, when they are the first, the note at the end. */
    private fun words(line: OutlookLine, x: Float, y: Float, room: Float, size: Float, right: Boolean = false) {
        val lead = signWidth(line, size).let { if (it > 0) it + SPACE * 1.5f else 0f }
        val small = fs.dp(Tokens.Widget.smallSize)
        val note = line.note?.takeIf { !right && lead + width(line.words.first(), size, true) + SPACE * 2 + width(it, small) <= room }
        val (said, font) = fitting(line.words, room - lead, size)
        val from = if (right) x + room - lead - width(said, font, true) else x
        if (lead <= room) sign(line, from, y, size)
        label(said, from + lead, y, font, c.ink, true)
        if (note != null) label(note, x + room, y, small, c.secondary, align = Paint.Align.RIGHT)
    }

    /** The longest of [words] that fits, and its size. A shorter word comes before smaller text. */
    private fun fitting(words: List<String>, room: Float, size: Float) =
        listOf(size, fs.dp(Tokens.Widget.smallSize), axis).firstNotNullOfOrNull { s -> words.firstOrNull { width(it, s, true) <= room }?.let { it to s } } ?: ("" to size)

    private fun arrows(line: OutlookLine) = m.outlook.hours.filter { it.gust >= app.huecast.domain.Outlook.GUST && it.end > line.start }.maxByOrNull { it.gust }

    private fun signWidth(line: OutlookLine, size: Float) = when {
        line.signal == Signal.Gusts -> windWidth(arrows(line)?.let { windStep(it.wind, it.gust) } ?: 1)
        line.signal == Signal.Calm && !line.dry -> 0f
        else -> size * 1.3f
    }

    private val OutlookLine.dry get() = m.outlook.week.isNotEmpty()

    private fun sign(line: OutlookLine, x: Float, y: Float, size: Float) {
        val width = signWidth(line, size)
        when (line.signal) {
            Signal.Warning -> {
                val back = c.severity(line.severity)
                fill(block(x, y - width / 2, width, width), back)
                icon(hazardMark(line.hazard), x + width / 2, y, width * .75f, c.onSnow)
            }
            Signal.Gusts -> arrows(line)?.let { wind(windStep(it.wind, it.gust), it.direction, x, y - row / 2, width, row) }
            Signal.Rain -> icon(if (line.snow) R.drawable.ic_hazard_snow else R.drawable.ic_rain, x + width / 2, y, width, c.secondary)
            Signal.Heat -> icon(R.drawable.ic_high, x + width / 2, y, width, c.secondary)
            Signal.Drop -> icon(R.drawable.ic_low, x + width / 2, y, width, c.secondary)
            Signal.Calm -> if (line.dry) icon(R.drawable.ic_rain, x + width / 2, y, width, c.secondary)
        }
    }
}

private val TEMPERATURES = listOf(Signal.Heat, Signal.Drop, Signal.Calm)

/** The lowest lane of temperature steps with numbers. */
private const val STEPS_LEAST = 34f

/** The fewest degrees the steps cover. */
private const val SPAN = 8.0

/** The most things shown at once. */
private const val MOST = 3

/** The height all lanes share; blocks stop growing at their part of it, or at three times their width. */
private const val TALLEST = 120f

/** The height of a temperature lane without others. */
private const val ALONE = 200f

/** Where strong wind starts in the wind colours. */
private const val STRONG_LEVEL = 3
