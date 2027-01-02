package app.huecast.ui.components

import app.huecast.ui.theme.LocalColorSet
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Huecast
import app.huecast.domain.StripHour
import app.huecast.domain.Outlook
import app.huecast.domain.DayPoint
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Canvas
import android.content.Context
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import app.huecast.R
import app.huecast.domain.Condition
import app.huecast.domain.HourPoint
import app.huecast.domain.ColorSet
import app.huecast.domain.Severity
import app.huecast.domain.TimeFormat
import app.huecast.domain.UnitFormatter
import app.huecast.ui.theme.DarkHuecast
import app.huecast.ui.theme.LightHuecast
import app.huecast.ui.theme.Tokens
import app.huecast.ui.theme.WeatherPalette
import kotlin.math.abs
import kotlin.math.ceil

internal const val CHANCE = Outlook.POSSIBLE
internal val WET = Tokens.Steps.rain[1].second
/** Arrows for a wind in km/h: none when calm, then one more per step, up to four from a gale. */
internal fun windStep(kmh: Double) = Tokens.Steps.wind.indexOfLast { it.second <= kmh }.coerceIn(0, 4)
/** Gusts can make a breeze count as strong wind. */
internal fun windStep(kmh: Double, gust: Double) = maxOf(windStep(kmh), if (gust >= Outlook.GUST) STRONG else 0)
/** When only the gusts are strong, the speed shown is theirs. */
/** The colour of the wind, by the same steps as its arrows: gusts count as strong. */
internal fun windColor(kmh: Double, gust: Double) = Tokens.Ramp.wind[maxOf(windStep(kmh, gust), Tokens.Steps.wind.indexOfLast { it.second <= kmh })]

internal fun shownWind(kmh: Double, gust: Double) = if (onlyGusts(kmh, gust)) gust else kmh
internal fun onlyGusts(kmh: Double, gust: Double) = windStep(kmh, gust) > windStep(kmh)

internal const val STRONG = 3

/** The wind in words, the longest first. Gusts are named when only they are strong. */
internal fun windWords(kmh: Double, gust: Double): List<String> = when (Tokens.Steps.wind.indexOfLast { it.second <= kmh }) {
    5 -> listOf("Storm")
    4 -> listOf("Gale")
    3 -> listOf("Strong wind", "Strong")
    else -> when {
        gust >= Outlook.GUST -> listOf("Strong gusts", "Gusty")
        windStep(kmh) == 2 -> listOf("Breezy")
        windStep(kmh) == 1 -> listOf("Gentle breeze", "Gentle")
        else -> listOf("Calm")
    }
}
/** The most dp a degree takes on the app's curve. */
private const val STEEPEST = 12f

/** The fewest degrees, in Celsius, that the chart's height covers. */
private const val LEAST_SPAN = 3.0
internal const val READABLE = 4.5
/** Contrast for text from [LARGE_TEXT] sp. */
internal const val READABLE_LARGE = 3.0
internal const val LARGE_TEXT = 24

internal val SPACE = Tokens.Space.xs.value
internal val GAP = Tokens.Space.xxs.value
/** The height of a line of text of size [axis]. */
internal fun textRow(axis: Float) = ceil(axis * 1.35f)
/** The height of a weather block, which can hold text of size [axis]. */
internal fun blockRow(axis: Float) = textRow(axis) + 5
/** What the thunder icon takes beside a chance: its drawing is about half as wide as its square. */
internal fun boltWidth(axis: Float) = axis * .8f
/** The size icons are drawn at before they are scaled. */
private const val DRAWN = 96
/** The steps in which the chart's fill fades. */
private const val FADE = 24

/** [level] is how much of its block is cloud, from the bottom. Below 1, the outline of the sun or moon shows the sky that is left. */
internal enum class Sky(val level: Float) { Clear(0f), Partly(1 / 3f), Cloudy(2 / 3f), Overcast(1f), Storm(1f) }

internal fun sky(condition: Condition) = when (condition) {
    Condition.Clear, Condition.MostlyClear -> Sky.Clear
    Condition.PartlyCloudy -> Sky.Partly
    Condition.Cloudy -> Sky.Cloudy
    Condition.Thunderstorm -> Sky.Storm
    else -> Sky.Overcast
}

/** The colours of the weather blocks and the temperature chart, on the widget's background or on [background]. Every text reaches [READABLE] on what is behind it. */
internal class BoardColors(
    private val light: Boolean,
    private val palette: ColorSet,
    val background: Int = if (light) Tokens.Widget.backgroundLight else Tokens.Widget.backgroundDark,
    val ink: Int = if (light) Tokens.Widget.inkLight else Tokens.Widget.inkDark,
    val secondary: Int = if (light) Tokens.Widget.inkSecondaryLight else Tokens.Widget.inkSecondaryDark,
    val quiet: Int = if (light) Tokens.Board.quietLight else Tokens.Board.quietDark,
) {
    private val app = if (light) LightHuecast else DarkHuecast
    val sun = app.sun.toArgb()
    val night = if (light) Tokens.Board.nightLight else Tokens.Board.nightDark
    val cloud = block(if (light) Tokens.Board.cloudLight else Tokens.Board.cloudDark)
    val overcast = block(if (light) Tokens.Board.overcastLight else Tokens.Board.overcastDark)

    val storm = block(if (light) Tokens.Board.stormLight else Tokens.Board.stormDark)

    val snow = if (light) Tokens.Board.snowLight else Tokens.Board.snowDark
    val snowEdge = if (light) Tokens.Board.snowEdgeLight else Tokens.Board.snowEdgeDark
    val onSnow get() = dark

    private val dark get() = app.onSun.toArgb()
    private val white get() = Tokens.Widget.inkDark
    /** Opaque, as blending can round the alpha down to 254. */
    fun mix(a: Int, b: Int, f: Float) = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(a, b, f), 255)

    /** Text on a block of [color]: the block's own hue, just dark or light enough to read. */
    fun on(color: Int): Int {
        if (color == quiet || color == background) return readable(secondary, color)
        return readable(color, color)
    }

    private fun prefersDark(back: Int) = ColorUtils.calculateContrast(dark, back) >= ColorUtils.calculateContrast(white, back)

    /** [color], darkened or lightened just until it reads on [back]. */
    private fun readable(color: Int, back: Int): Int {
        if (ColorUtils.calculateContrast(color, back) >= READABLE) return color
        val step = if (prefersDark(back)) -.01f else .01f
        val hsl = FloatArray(3).also { ColorUtils.colorToHSL(color, it) }
        while (ColorUtils.calculateContrast(ColorUtils.HSLToColor(hsl), back) < READABLE && hsl[2] in 0f..1f) hsl[2] += step
        hsl[2] = hsl[2].coerceIn(0f, 1f)
        return ColorUtils.HSLToColor(hsl)
    }

    /** [color], lightened where neither text colour would be readable on it. */
    private fun block(color: Int): Int {
        var c = color
        while (maxOf(ColorUtils.calculateContrast(dark, c), ColorUtils.calculateContrast(white, c)) < READABLE) c = mix(c, white, .02f)
        return c
    }

    fun severity(severity: Severity) = WeatherPalette.severity(severity, palette).toArgb()
    fun temperature(celsius: Double) = WeatherPalette.temperature(celsius, palette).toArgb()

    private val shade = if (light) Tokens.Board.shadeLight else Tokens.Board.shadeDark
    private val fade = 1 - (if (light) Tokens.Board.shadeEndLight else Tokens.Board.shadeEndDark) / shade

    /** The temperature chart's fill, from the line at [depth] 0 to the bottom at 1. */
    fun shade(celsius: Double, depth: Float = 0f) = mix(block(mix(background, temperature(celsius), shade)), background, fade * depth)

    /** What lies under the lows of the days. */
    fun faint(celsius: Double) = block(mix(background, temperature(celsius), if (light) Tokens.Board.faintLight else Tokens.Board.faintDark))

    /** A temperature's colour for text on the background. [large] text stays closer to the scale. */
    fun temperatureText(celsius: Double, large: Boolean = false) =
        tone(celsius, background, if (large) READABLE_LARGE else READABLE, if (large) 0f else .85f, darken = light)

    /** A number in the temperature chart: the colour of its line, readable on [back]. */
    fun chartText(celsius: Double, back: Int) = tone(celsius, back, READABLE, 0f, darken = prefersDark(back))

    /** The temperature's own colour, darkened or lightened to [contrast]. Darkened yellows turn to amber, as they would go olive. */
    private fun tone(celsius: Double, back: Int, contrast: Double, saturation: Float, darken: Boolean): Int {
        val hsl = FloatArray(3).also { ColorUtils.colorToHSL(temperature(celsius), it) }
        if (darken) {
            hsl[0] -= 13 * (1 - abs(hsl[0] - 50) / 25).coerceAtLeast(0f)
            hsl[1] = maxOf(hsl[1], saturation)
        }
        while (ColorUtils.calculateContrast(ColorUtils.HSLToColor(hsl), back) < contrast && hsl[2] in 0f..1f) hsl[2] += if (darken) -.005f else .005f
        hsl[2] = hsl[2].coerceIn(0f, 1f)
        return ColorUtils.HSLToColor(hsl)
    }

    fun falling(mm: Double, snow: Boolean) = if (snow && mm >= WET) this.snow else rain(mm)

    fun rain(mm: Double): Int {
        if (mm < WET) return quiet
        val ramp = Tokens.Ramp.rain.map { it.toArgb() }
        val at = Tokens.Steps.rain.map { it.second }
        val i = at.indexOfLast { it <= mm }
        return block(if (i == at.lastIndex) ramp[i] else mix(ramp[i], ramp[i + 1], ((mm - at[i]) / (at[i + 1] - at[i])).toFloat()))
    }
}

/** When it rains next: a sentence, then the words beside the umbrella, which get shorter. An hour of another day has its day. */
internal fun rainSoon(falling: Double, condition: Condition, coming: List<HourPoint>, now: Long, time: TimeFormat): List<String> {
    if (falling >= WET) return listOf(if (condition.isSnow) "Snowing" else "Raining", "Now")
    val next = coming.take(24).firstOrNull { it.precipitation >= WET } ?: return listOf("Dry", "Dry")
    val noun = if (next.condition.isSnow) "Snow" else "Rain"
    val hour = time.hour(next.time)
    if (time.startOfDay(next.time) == time.startOfDay(now)) return listOf("$noun at $hour", hour)
    val day = time.weekday(next.time)
    return listOf("$noun $day $hour", "$day $hour", day)
}

/** Draws the weather blocks and the temperature chart, in dp, for the app and the widget. [axis] is the size of their small text. */
internal open class BlockPainter(
    protected val context: Context,
    protected val canvas: android.graphics.Canvas,
    protected val axis: Float,
) {
    lateinit var c: BoardColors
    lateinit var units: UnitFormatter
    val row = textRow(axis)
    val tall = blockRow(axis)

    protected fun degrees(celsius: Double) = "${units.tempValue(celsius)}°"

    protected val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    protected val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)
    private val regular = ResourcesCompat.getFont(context, R.font.inter_regular)
    private val medium = ResourcesCompat.getFont(context, R.font.inter_medium)

    protected fun rect(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int) {
        fill.color = color
        canvas.drawRoundRect(x, y, x + w, y + h, r, r, fill)
    }

    protected fun block(x: Float, y: Float, w: Float, h: Float) =
        (minOf(h, Tokens.Board.word) * Tokens.Board.blockCorner).let { r -> Path().apply { addRoundRect(RectF(x, y, x + w, y + h), r, r, Path.Direction.CW) } }

    protected fun fill(path: Path, color: Int) {
        fill.color = color
        canvas.drawPath(path, fill)
    }

    /** A block of what falls, or a plain one. Snow has its edge. */
    protected fun fallBlock(x: Float, y: Float, w: Float, h: Float, color: Int) {
        if (color != c.snow) return fill(block(x, y, w, h), color)
        val line = Tokens.Chart.rule
        val shape = block(x + line / 2, y + line / 2, w - line, h - line)
        fill(shape, color)
        stroke.color = c.snowEdge
        stroke.strokeWidth = line
        canvas.drawPath(shape, stroke)
    }

    protected fun gradient(x0: Float, x1: Float, stops: List<Pair<Float, Int>>): Shader {
        val all = if (stops.size > 1) stops else stops + stops
        return LinearGradient(
            x0, 0f, x1, 0f,
            all.map { it.second }.toIntArray(),
            all.map { ((it.first - x0) / (x1 - x0)).coerceIn(0f, 1f) }.toFloatArray(),
            Shader.TileMode.CLAMP,
        )
    }

    private fun style(size: Float, strong: Boolean) {
        text.textSize = size
        text.typeface = if (strong) medium else regular
    }

    protected fun width(s: String, size: Float, strong: Boolean = false): Float {
        style(size, strong)
        return text.measureText(s)
    }

    /** Text centred vertically on [y]. */
    protected fun label(s: String, x: Float, y: Float, size: Float, color: Int, strong: Boolean = false, align: Paint.Align = Paint.Align.LEFT) {
        style(size, strong)
        text.color = color
        text.textAlign = align
        canvas.drawText(s, x, y - (text.ascent() + text.descent()) / 2, text)
    }

    /** A number on a block of [back]. */
    protected fun number(s: String, x: Float, y: Float, size: Float, back: Int) = label(s, x, y, size, c.on(back), true, Paint.Align.CENTER)

    /** One line in the middle of an empty widget of [w] by [h]. */
    protected fun message(s: String, w: Float, h: Float, size: Float, side: Float): String {
        label(s, w / 2, h / 2, minOf(size, size * (w - side * 2) / width(s, size)), c.secondary, align = Paint.Align.CENTER)
        return s
    }

    /** Blocks side by side over the whole canvas, each with the first of its words that fits. */
    fun stepBlocks(steps: List<Pair<List<String>, Int>>, w: Float, h: Float) {
        val each = (w - GAP * (steps.size - 1)) / steps.size
        steps.forEachIndexed { i, (words, color) ->
            fallBlock(i * (each + GAP), 0f, each, h, color)
            inside(words, i * (each + GAP), 0f, each, h, c.on(color))
        }
    }

    /** The first of [options] that fits in the block, centred in it, or none. */
    protected fun inside(options: List<String>, x: Float, y: Float, w: Float, h: Float, color: Int) {
        val s = options.firstOrNull { width(it, axis, true) <= w - SPACE } ?: return
        label(s, x + w / 2, y + h / 2, axis, color, true, Paint.Align.CENTER)
    }

    protected fun clip(s: String, size: Float, room: Float): String {
        if (width(s, size, true) <= room) return s
        return s.indices.reversed().map { s.take(it).trimEnd() + "…" }.firstOrNull { width(it, size, true) <= room } ?: ""
    }

    /** Draws a sky block and returns the colour behind a text in it. Partly cloudy has room for a text above its cloud, and cloudy in it. */
    protected fun skyBlock(x: Float, y: Float, w: Float, h: Float, kind: Sky, day: Boolean): Int {
        val back = when (kind) {
            Sky.Clear, Sky.Partly -> c.background
            Sky.Cloudy -> c.cloud
            Sky.Overcast -> c.overcast
            Sky.Storm -> c.storm
        }
        val open = kind.level < 1
        val edge = if (open) if (day) c.sun else c.night else back
        val line = Tokens.Chart.rule
        val shape = block(x + line / 2, y + line / 2, w - line, h - line)
        fill(shape, if (open) c.background else back)
        if (open) {
            canvas.save()
            canvas.clipRect(x, y + h * (1 - kind.level), x + w, y + h)
            fill(shape, c.cloud)
            canvas.restore()
        }
        stroke.color = edge
        stroke.strokeWidth = line
        canvas.drawPath(shape, stroke)
        return back
    }

    /** An icon centred on a point. They are drawn large and scaled down, as the canvas is in dp and their bounds are whole numbers. */
    protected fun icon(id: Int, x: Float, y: Float, size: Float, color: Int) {
        context.getDrawable(id)?.mutate()?.run {
            setTint(color)
            canvas.save()
            canvas.translate(x - size / 2, y - size / 2)
            canvas.scale(size / DRAWN, size / DRAWN)
            setBounds(0, 0, DRAWN, DRAWN)
            draw(canvas)
            canvas.restore()
        }
    }

    /** The sky of an hour or day, or the colour of its rain when that is likely. Snow keeps its overcast sky. Returns the colour behind a text in it. */
    protected fun cellBlock(cell: Cell, x: Float, y: Float, w: Float, h: Float): Int {
        if (!cell.wet) return skyBlock(x, y, w, h, cell.sky, cell.day)
        if (cell.snows) return skyBlock(x, y, w, h, Sky.Overcast, cell.day)
        return c.rain(cell.likely).also { fallBlock(x, y, w, h, it) }
    }

    /** The sky of an hour or day, or its rain or snow with the chance when it is likely. Thunder and snow have their icon before the chance. */
    fun weatherBlock(cell: Cell, x: Float, y: Float, w: Float, h: Float, amount: String? = null) {
        val snow = cell.snows
        val back = cellBlock(cell, x, y, w, h)
        val color = c.on(back)
        val chance = if (cell.wet && cell.chance > 0) "${cell.chance}%" else null
        val centre = y + h / 2
        val line = if (amount != null && chance != null) centre - row * .42f else centre
        if (cell.sky == Sky.Storm || snow) {
            val mark = if (snow) R.drawable.ic_hazard_snow else R.drawable.ic_hazard_storm
            val size = axis * 1.1f
            val bolt = boltWidth(axis)
            val both = if (chance == null) bolt else bolt + width(chance, axis, true)
            if (chance != null && both <= w - SPACE) {
                icon(mark, x + (w - both + bolt) / 2, line, size, color)
                label(chance, x + (w - both) / 2 + bolt, line, axis, color, true)
            } else if (snow && chance != null) label(chance, x + w / 2, line, axis, color, true, Paint.Align.CENTER)
            else icon(mark, x + w / 2, line, size, color)
        } else if (chance != null) number(chance, x + w / 2, line, axis, back)
        if (amount != null) label(amount, x + w / 2, if (chance != null) centre + row * .42f else centre, axis, color, align = Paint.Align.CENTER)
    }

    /** Points where the wind blows to. */
    private fun arrow(x: Float, y: Float, r: Float, direction: Int, color: Int) {
        stroke.color = color
        stroke.strokeWidth = Tokens.Chart.line * .6f
        canvas.save()
        canvas.rotate(direction + 180f, x, y)
        canvas.drawLine(x, y + r, x, y - r, stroke)
        canvas.drawLine(x - r * .7f, y - r * .3f, x, y - r, stroke)
        canvas.drawLine(x + r * .7f, y - r * .3f, x, y - r, stroke)
        canvas.restore()
    }

    /** The wind's direction, with one more arrow for each step in strength, centred in [w]. Only their number shows the strength. A ring when calm. */
    fun wind(step: Int, direction: Int, x: Float, y: Float, w: Float, h: Float, color: Int = c.secondary) {
        if (step == 0) {
            stroke.color = color
            stroke.strokeWidth = Tokens.Chart.line * .6f
            canvas.drawCircle(x + w / 2, y + h / 2, axis * .25f, stroke)
            return
        }
        val pitch = minOf(windWidth(1), w / step)
        repeat(step) { arrow(x + w / 2 + (it - (step - 1) / 2f) * pitch, y + h / 2, pitch * .38f, direction, color) }
    }

    /** The width of the arrows for [step] at their full size. */
    fun windWidth(step: Int) = axis * 1.1f * maxOf(step, 1)

    /**
     * Hours or days side by side: name, weather and temperature, down to [end]. Strong wind has its arrows below the weather, and where
     * they do not fit above the chart, the temperatures are plain blocks. With [exact], for the app,
     * they have the same [heads] as the next 24 hours.
     */
    fun columns(cells: List<Cell>, x0: Float, y0: Float, w: Float, end: Float, number: Float, exact: Boolean = false) {
        val n = cells.size
        val column = (w - GAP * (n - 1)) / n
        fun x(i: Int) = x0 + i * (column + GAP)
        fun mid(i: Int) = x(i) + column / 2

        val numberRow = ceil(number * 1.35f)
        val names = axis * 1.25f
        val weatherY = y0 + names
        val weather = (end - weatherY - numberRow - GAP).coerceIn(row, tall)
        val strong = !exact && cells.any { it.step >= STRONG }
        val windy = strong && end - weatherY - weather - row >= numberRow * 2 + SPACE * 2
        if (strong && !windy && plainColumns(cells, column, ::x, y0, end, number)) return
        val top = if (exact) heads(cells, column, ::x) + SPACE else {
            cells.forEachIndexed { i, cell ->
                label(cell.name, mid(i), y0 + axis * .55f, axis, if (cell.strong) c.ink else c.secondary, cell.strong, Paint.Align.CENTER)
                if (strong && !windy && cell.step >= STRONG) windBlock(cell, x(i), weatherY, column, weather) else weatherBlock(cell, x(i), weatherY, column, weather)
                if (windy && cell.step >= STRONG) wind(cell.step, cell.direction, x(i), weatherY + weather + GAP, column, row)
            }
            weatherY + weather + GAP + if (windy) row + GAP else 0f
        }
        val headroom = if (end - top >= numberRow + SPACE * 3) SPACE else 0f
        val first = top + headroom + Tokens.Chart.line / 2
        val lows = cells.mapNotNull { it.low }.takeIf { it.size == n && end - first >= numberRow * 2 + SPACE }
        val high = cells.maxOf { it.temperature }
        val low = lows?.min() ?: cells.minOf { it.temperature }
        val room = end - first - numberRow
        val drop = if (lows != null) room else (room * .5f).coerceAtLeast(0f)
        // By the numbers shown, so a number that changes always moves the line, and a small change stays small.
        val span = maxOf(units.tempValue(high) - units.tempValue(low), units.tempValue(LEAST_SPAN) - units.tempValue(0.0))
        fun y(t: Double) = first + drop * (units.tempValue(high) - units.tempValue(t)) / span
        // Highs keep room for their number above the lows, and lows for theirs above the end.
        val highY = cells.map { if (lows != null) minOf(y(it.temperature), end - numberRow * 2) else y(it.temperature) }
        val lowY = lows?.mapIndexed { i, it -> y(it).coerceIn(highY[i] + numberRow, end - numberRow) }

        fun curve(ys: List<Float>) = smooth(listOf(x0 to ys.first()) + ys.mapIndexed { i, it -> mid(i) to it } + (x0 + w to ys.last()))
        fun under(line: Path) = Path(line).apply {
            lineTo(x0 + w, end)
            lineTo(x0, end)
            close()
        }
        val shapes = List(n) { block(x(it), top, column, end - top) }
        val highs = curve(highY)
        val lowLine = lowY?.let(::curve)
        val space = if (lows == null && drop > SPACE) SPACE else GAP
        val highCentre = highY.map { minOf(it + space + numberRow / 2, end - numberRow / 2) }
        val all = Path().apply { shapes.forEach { addPath(it) } }
        fill.color = c.ink
        if (lowY != null && lowLine != null) cells.forEachIndexed { i, cell ->
            canvas.save()
            canvas.clipPath(shapes[i])
            // A day goes from the colour of its high to that of its low, plain behind the number.
            fill.shader = (highCentre[i] + numberRow / 2).let { LinearGradient(0f, it, 0f, maxOf(lowY[i], it + 1), c.shade(cell.temperature), c.shade(lows[i]), Shader.TileMode.CLAMP) }
            canvas.drawPath(under(highs), fill)
            fill.shader = null
            fill(under(lowLine), c.faint(lows[i]))
            canvas.restore()
        }
        canvas.save()
        canvas.clipPath(all)
        if (lowY == null) fade(highs, highY.min(), end, space + numberRow) { depth -> gradient(x0, x0 + w, cells.mapIndexed { k, it -> mid(k) to c.shade(it.temperature, depth) }) }
        stroke.strokeWidth = Tokens.Chart.line
        stroke.color = c.ink
        stroke.shader = gradient(x0, x0 + w, cells.mapIndexed { i, it -> mid(i) to c.temperature(it.temperature) })
        canvas.drawPath(highs, stroke)
        if (lowLine != null) {
            stroke.shader = gradient(x0, x0 + w, lows.mapIndexed { i, it -> mid(i) to c.temperature(it) })
            canvas.drawPath(lowLine, stroke)
        }
        stroke.shader = null
        canvas.restore()
        // Without room for the low at the bottom it goes beside the high, if it fits for every day.
        val pairs = cells.takeIf { lows == null && cells.all { it.low != null } }?.map { "${degrees(it.temperature)} ${it.low?.let(::degrees)}" }
            ?.takeIf { all -> all.all { width(it, number) <= column - SPACE } }
        cells.forEachIndexed { i, cell ->
            label(pairs?.get(i) ?: degrees(cell.temperature), mid(i), highCentre[i], number, c.chartText(cell.temperature, c.shade(cell.temperature)), align = Paint.Align.CENTER)
            if (lowY != null) label(degrees(lows[i]), mid(i), lowY[i] + GAP + numberRow / 2 - 1, number, c.chartText(lows[i], c.faint(lows[i])), align = Paint.Align.CENTER)
        }
    }

    /** [columns] with little height and strong wind: lower weather blocks, the arrows, and each temperature in a block. Draws nothing and returns false where even those do not fit. */
    private fun plainColumns(cells: List<Cell>, each: Float, x: (Int) -> Float, y0: Float, end: Float, number: Float): Boolean {
        val weatherY = y0 + axis * 1.25f
        val room = end - weatherY - axis * 1.25f - GAP * 2
        val arrows = minOf(room - row, axis)
        if (arrows < axis * .7f) return false
        val top = weatherY + row + arrows + GAP * 2
        val size = if (end - top >= number * 1.35f) number else axis
        val pairs = cells.map { cell -> degrees(cell.temperature) + (cell.low?.let { " ${degrees(it)}" } ?: "") }.takeIf { all -> all.all { width(it, size) <= each - SPACE } }
        cells.forEachIndexed { i, cell ->
            label(cell.name, x(i) + each / 2, y0 + axis * .55f, axis, if (cell.strong) c.ink else c.secondary, cell.strong, Paint.Align.CENTER)
            weatherBlock(cell, x(i), weatherY, each, row)
            if (cell.step >= STRONG) minOf(each, cell.step * arrows * 1.1f).let { wind(cell.step, cell.direction, x(i) + (each - it) / 2, weatherY + row + GAP, it, arrows) }
            val back = c.shade(cell.temperature)
            fill(block(x(i), top, each, end - top), back)
            label(pairs?.get(i) ?: degrees(cell.temperature), x(i) + each / 2, (top + end) / 2, size, c.chartText(cell.temperature, back), align = Paint.Align.CENTER)
        }
        return true
    }

    /** A weather block on the lowest widgets, with the arrows in place of the chance. Thunder and snow keep their icon. */
    private fun windBlock(cell: Cell, x: Float, y: Float, w: Float, h: Float) {
        val back = cellBlock(cell, x, y, w, h)
        val centre = y + h * if (cell.wet) .5f else when (cell.sky) { Sky.Partly -> Sky.Cloudy.level / 2; Sky.Cloudy -> 1 - Sky.Cloudy.level / 2; else -> .5f }
        val mark = if (cell.sky == Sky.Storm) R.drawable.ic_hazard_storm else if (cell.snows) R.drawable.ic_hazard_snow else null
        val bolt = if (mark == null) 0f else boltWidth(axis) + GAP
        val arrows = minOf(windWidth(cell.step), w - SPACE - bolt)
        val left = x + (w - bolt - arrows) / 2
        if (mark != null) icon(mark, left + boltWidth(axis) / 2, centre, axis, c.on(back))
        wind(cell.step, cell.direction, left + bolt, centre - h / 2, arrows, h, c.on(back))
    }

    /**
     * The name, weather and wind of each hour or day, [each] wide, from the top. A block is only taller where it has an amount,
     * and the wind stays right under its own block. Returns where the lowest one ends.
     */
    private fun heads(cells: List<Cell>, each: Float, x: (Int) -> Float): Float {
        val weatherY = axis * 1.25f
        val amounts = cells.filter { it.rain >= WET }.all { width(it.amount, axis) <= each - SPACE }
        return cells.withIndex().maxOf { (i, cell) ->
            val amount = cell.amount.takeIf { amounts && cell.rain >= WET }
            val high = if (amount != null) tall + row else tall
            label(cell.name, x(i) + each / 2, axis * .55f, axis, if (cell.strong) c.ink else c.secondary, cell.strong, Paint.Align.CENTER)
            weatherBlock(cell, x(i), weatherY, each, high, amount)
            windCell(cell, x(i), weatherY + high + GAP, each)
            weatherY + high + GAP + windRows(cell) * row
        }
    }

    /** Fills the area under [line] down to [end], plain for [plain] below the line and then fading with the distance from it. [top] is the line's highest point. */
    private fun fade(line: Path, top: Float, end: Float, plain: Float, shader: (depth: Float) -> Shader) {
        val bounds = RectF().also { @Suppress("DEPRECATION") line.computeBounds(it, true) }
        val room = end - top - plain
        fill.color = c.ink
        for (i in 0..if (room > 0) FADE else 0) {
            val down = if (i == 0) 0f else plain + room * (i - 1) / FADE
            fill.shader = shader(i / FADE.toFloat())
            canvas.drawPath(Path(line).apply {
                lineTo(bounds.right, end)
                lineTo(bounds.left, end)
                close()
                offset(0f, down)
            }, fill)
        }
        fill.shader = null
    }

    /** A smooth curve through [points] that never goes above or below them. */
    private fun smooth(points: List<Pair<Float, Float>>) = Path().apply {
        fun slope(i: Int): Float {
            if (i == 0 || i == points.lastIndex) return 0f
            val before = points[i].second - points[i - 1].second
            val after = points[i + 1].second - points[i].second
            if (before * after <= 0) return 0f
            val steepest = 3 * minOf(abs(before), abs(after))
            return ((before + after) / 2).coerceIn(-steepest, steepest)
        }
        moveTo(points[0].first, points[0].second)
        for (i in 0 until points.lastIndex) {
            val (ax, ay) = points[i]
            val (bx, by) = points[i + 1]
            val third = (bx - ax) / 3
            cubicTo(ax + third, ay + slope(i) / 3, bx - third, by - slope(i + 1) / 3, bx, by)
        }
    }

    /**
     * This moment and the hours after it on one curve that starts [past] hours ago. The temperature now stands over its
     * point in [big] size, with [under], the felt temperature and [extra] below it. Weather and wind run above. Every column is [column] wide and the
     * first starts at [x0].
     */
    fun timeline(cells: List<Cell>, past: List<Double>, x0: Float, column: Float, w: Float, h: Float, big: Float, number: Float, under: String, feels: Double, extra: String?) {
        val n = cells.size
        fun x(i: Int) = x0 + i * column
        fun mid(i: Int) = x(i) + column / 2
        val top = heads(cells, column - GAP, ::x) + SPACE * 4
        val now = degrees(cells[0].temperature)
        val nowX = mid(0)
        val left = (nowX - width(now, big) / 2).coerceAtLeast(x0 / 4)
        val bigEnd = top + big * .74f
        val line = number * 1.35f
        val clear = bigEnd + SPACE + line + SPACE * 3
        val more = extra?.let { ", $it" } ?: ""
        val bigRight = left + maxOf(width(now, big), width("$under, feels ${degrees(feels)}$more", number, true)) + SPACE

        // As steep as it can be without touching the temperature now or the blocks, up to a limit, so a mild day stays calm.
        val base = h - line - SPACE * 2
        val points = past.mapIndexed { i, t -> nowX - (past.size - i) * column to t } + cells.mapIndexed { i, it -> mid(i) to it.temperature } + (w to cells.last().temperature)
        fun limit(x: Float) = if (x - column < bigRight) clear else top + SPACE
        val low = points.minOf { it.second }
        val steep = points.filter { it.second > low }.minOfOrNull { (x, t) -> (base - limit(x)) / (t - low).toFloat() }?.coerceAtMost(STEEPEST) ?: 0f
        val lift = points.minOf { (x, t) -> base - (t - low).toFloat() * steep - limit(x) } / 2
        val curve = points.map { (x, t) -> x to base - (t - low).toFloat() * steep - lift }
        val y = curve.drop(past.size)

        val path = smooth(curve)
        // The hours that have passed fade out towards the edge.
        val faded = points.take(past.size).mapIndexed { i, (x, t) -> Triple(x, t, .6f * i / past.size) } +
            points.drop(past.size).map { (x, t) -> Triple(x, t, 1f) }
        canvas.save()
        canvas.clipRect(0f, 0f, w, h)
        fade(path, curve.minOf { it.second }, h, SPACE * 2 + line) { depth -> gradient(0f, w, faded.map { (x, t, on) -> x to c.mix(c.background, c.shade(t, depth), on) }) }
        canvas.restore()
        stroke.strokeWidth = Tokens.Chart.line
        stroke.color = c.ink
        stroke.shader = gradient(0f, w, faded.map { (x, t, on) -> x to c.mix(c.background, c.temperature(t), on) })
        canvas.drawPath(path, stroke)
        stroke.shader = null

        for (i in 1 until n) label(degrees(cells[i].temperature), mid(i), y[i].second + SPACE * 2 + line / 2, number, c.chartText(cells[i].temperature, c.shade(cells[i].temperature)), align = Paint.Align.CENTER)

        label(now, left, top + big * .37f, big, c.temperatureText(cells[0].temperature, large = true), true)
        val said = "$under, feels "
        val underY = bigEnd + SPACE + line / 2
        val underX = left + big * .04f
        label(said, underX, underY, number, c.secondary)
        val feelsX = underX + width(said, number)
        label(degrees(feels), feelsX, underY, number, c.temperatureText(feels), true)
        label(more, feelsX + width(degrees(feels), number, true), underY, number, c.secondary)
        val dot = Tokens.Chart.line * 2.2f
        rect(nowX - Tokens.Chart.rule / 2, underY + line * .7f, Tokens.Chart.rule, y[0].second - dot - underY - line * .7f, 0f, c.secondary)
        fill.color = c.background
        canvas.drawCircle(nowX, y[0].second, dot + GAP, fill)
        fill.color = c.temperature(cells[0].temperature)
        canvas.drawCircle(nowX, y[0].second, dot, fill)
    }

    /** Blocks side by side over the whole canvas. */
    fun row(w: Float, h: Float, colors: List<Int>) {
        val each = (w - GAP * (colors.size - 1)) / colors.size
        colors.forEachIndexed { i, color -> fallBlock(i * (each + GAP), 0f, each, h, color) }
    }

    /** The days without their chart while one is open: name, weather, wind, and high and low. The [selected] one is drawn in the colours [on] its tab. */
    fun dayTabs(cells: List<Cell>, w: Float, number: Float, selected: Int, on: BoardColors) {
        val column = w / cells.size
        val plain = c
        fun high(cell: Cell) = "${degrees(cell.temperature)} "
        fun low(cell: Cell) = cell.low?.let(::degrees) ?: ""
        val size = if (cells.all { width(high(it) + low(it), number) <= column - SPACE }) number else axis
        val numberRow = ceil(number * 1.35f)
        val weatherY = axis * 1.25f
        val windY = weatherY + tall + GAP
        val numbersY = windY + row
        cells.forEachIndexed { i, cell ->
            c = if (i == selected) on else plain
            val x = i * column
            val mid = x + column / 2
            label(cell.name, mid, axis * .55f, axis, if (i == selected) c.ink else c.secondary, i == selected, Paint.Align.CENTER)
            weatherBlock(cell, x + SPACE, weatherY, column - SPACE * 2, tall)
            val left = mid - width(high(cell) + low(cell), size) / 2
            label(high(cell), left, numbersY + numberRow / 2, size, c.ink)
            label(low(cell), left + width(high(cell), size), numbersY + numberRow / 2, size, c.secondary)
            wind(cell.step, cell.direction, x, windY, column, row)
        }
        c = plain
    }

    /** The wind's arrows, with the speed below them from strong wind. */
    private fun windCell(cell: Cell, x: Float, y: Float, w: Float) {
        wind(cell.step, cell.direction, x, y, w, row)
        if (cell.step >= STRONG) label(cell.speed, x + w / 2, y + row * 1.5f, axis, c.ink, true, Paint.Align.CENTER)
    }
}

/** One hour or day of the forecast. [low] is null for an hour. */
internal class Cell(
    val name: String,
    val sky: Sky,
    val day: Boolean,
    val chance: Int,
    val rain: Double,
    val wind: Double,
    val direction: Int,
    val temperature: Double,
    val low: Double?,
    val condition: String = "",
    val amount: String = "",
    val speed: String = "",
    val strong: Boolean = false,
    val step: Int = windStep(wind),
    val snow: Boolean = false,
) {
    /** A likely hour is never dry, even when the forecast amount rounds to nothing. */
    val likely = if (chance >= CHANCE) maxOf(rain, WET) else rain
    val wet = likely >= WET
    val snows = wet && snow && sky != Sky.Storm
}

/** The text rows of a wind: its arrows, and the speed of a strong one. */
private fun windRows(cell: Cell) = if (cell.step >= STRONG) 2 else 1

internal fun hourCell(h: HourPoint, name: String, units: UnitFormatter, strong: Boolean = false): Cell {
    return Cell(
        name, sky(h.condition), h.isDay, h.precipProbability, h.precipitation, h.windSpeed, h.windDirection, h.temperature, null,
        h.condition.label, h.amount(units), units.wind(shownWind(h.windSpeed, h.windGust)), strong, windStep(h.windSpeed, h.windGust), h.condition.isSnow,
    )
}

/** The rain has the colour of the day's wettest hour. */
internal fun dayCell(day: DayPoint, hours: List<StripHour>, name: String, units: UnitFormatter, strong: Boolean = false, night: Boolean = false) = Cell(
    name, sky(day.condition), !night, day.precipProbability,
    hours.filter { it.time >= day.date && it.time < day.date + 86_400 }.maxOfOrNull { it.precipitation } ?: 0.0,
    day.windMax, day.windDirection, day.tempMax, day.tempMin, day.condition.label, day.amount(units), units.wind(shownWind(day.windMax, day.gustMax)), strong,
    windStep(day.windMax, day.gustMax), day.snow,
)

/** The block colours on the app's own [background]. */
@Composable
internal fun boardColors(background: Color): BoardColors {
    val c = Huecast.colors
    val palette = LocalColorSet.current
    return remember(c, palette, background) { BoardColors(!c.isDark, palette, background.toArgb(), c.text.toArgb(), c.textSecondary.toArgb(), if (c.isDark || c.surfaceRaised == LightHuecast.surface) c.surfaceRaised.toArgb() else Tokens.Board.quietLight) }
}

/** The size of [style] in dp, with the phone's font size. */
@Composable
internal fun dp(style: TextStyle) = with(LocalDensity.current) { style.fontSize.toDp().value }

/** A canvas in dp for [BlockPainter]. [axis] is the size of the small text. */
@Composable
internal fun BlockCanvas(modifier: Modifier, colors: BoardColors, axis: Float, draw: BlockPainter.(w: Float) -> Unit) {
    val context = LocalContext.current
    val formatter = LocalFormats.current.units
    Canvas(modifier) {
        drawIntoCanvas {
            val canvas = it.nativeCanvas
            canvas.save()
            canvas.scale(density, density)
            BlockPainter(context, canvas, axis).apply { c = colors; units = formatter }.draw(size.width / density)
            canvas.restore()
        }
    }
}

/**
 * Hours or days as columns, as on the widget but with the amounts and speeds. They scroll sideways, with [scrolling] applied, only when they do not fit.
 * With one [selected] the columns are tabs without the chart, in the same places, and that one is joined to what follows. [side] is the space beside them.
 */
@Composable
internal fun ForecastColumns(cells: List<Cell>, chart: Dp, modifier: Modifier = Modifier, scrolling: Modifier = Modifier, side: Dp = Tokens.Space.lg, state: ScrollState = rememberScrollState(), selected: Int? = null, onClick: ((Int) -> Unit)? = null) {
    val colors = boardColors(Huecast.colors.surface)
    val axis = dp(HuecastType.small)
    val number = dp(HuecastType.label)
    val row = textRow(axis)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val texts = cells.flatMap { listOfNotNull(it.name, it.speed.takeIf { _ -> it.step >= STRONG }) }
    val widest = with(density) { texts.maxOf { measurer.measure(it, HuecastType.smallStrong, softWrap = false).size.width }.toDp() }
    // Room for the tallest block and wind. Where the amounts do not fit, the chart gets theirs.
    val heads = cells.maxOf { blockRow(axis) + row * (windRows(it) + if (it.rain >= WET) 1 else 0) }
    val end = axis * 1.25f + heads + GAP + chart.value * LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(modifier) {
        val fits = (maxWidth - side * 2) / cells.size >= widest + Tokens.Space.xxs * 2
        val scroll = if (fits) Modifier else scrolling.horizontalScroll(state)
        // Tabs are cut off at the sides of their panel, other columns at the sides of the card.
        Box(if (selected == null) scroll.padding(horizontal = side) else Modifier.padding(horizontal = side).then(scroll)) {
            val width = if (fits) Modifier.fillMaxWidth() else Modifier.width(maxOf(COLUMN * density.fontScale.coerceAtLeast(1f), widest + Tokens.Space.sm) * cells.size)
            if (selected == null) {
                BlockCanvas(width.height(end.dp), colors, axis) { w ->
                    columns(cells, 0f, 0f, w, end, number, exact = true)
                }
            } else {
                val on = boardColors(Huecast.colors.surfaceRaised)
                Row(Modifier.matchParentSize()) {
                    cells.indices.forEach {
                        val tab = if (it == selected) Modifier.background(Huecast.colors.surfaceRaised, RoundedCornerShape(topStart = Tokens.Radius.sm, topEnd = Tokens.Radius.sm)) else Modifier
                        Box(Modifier.weight(1f).fillMaxHeight().then(tab))
                    }
                }
                val high = axis * 1.25f + blockRow(axis) + GAP + ceil(number * 1.35f) + row
                BlockCanvas(width.padding(vertical = Tokens.Space.sm).height(high.dp), colors, axis) { w -> dayTabs(cells, w, number, selected, on) }
            }
            ColumnDescriptions(cells, Modifier.matchParentSize(), selected, onClick)
        }
    }
}

private val COLUMN = 62.dp

/** One stop for screen readers per column. */
@Composable
internal fun ColumnDescriptions(cells: List<Cell>, modifier: Modifier, selected: Int? = null, onClick: ((Int) -> Unit)? = null) {
    val units = LocalFormats.current.units
    Row(modifier) {
        cells.forEachIndexed { i, cell ->
            val low = cell.low?.let { ", low ${units.temp(it)}" } ?: ""
            val said = "${cell.name}, ${cell.condition}, ${units.temp(cell.temperature)}$low, ${cell.chance}% chance of rain, ${cell.amount}, wind ${cell.speed} from ${UnitFormatter.direction(cell.direction)}"
            val touch = if (onClick == null) Modifier else Modifier.clickable { onClick(i) }
            Box(Modifier.weight(1f).fillMaxHeight().then(touch).semantics {
                contentDescription = said
                if (selected != null) this.selected = i == selected
            })
        }
    }
}
