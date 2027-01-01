package app.huecast.ui.components

import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Alignment
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.huecast.R
import app.huecast.domain.ColorSet
import app.huecast.domain.TempStrip
import app.huecast.domain.runs
import app.huecast.ui.theme.LocalColorSet
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastColors
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens
import app.huecast.ui.theme.WeatherPalette
import kotlin.math.roundToInt

private val BAND_GAP = Tokens.Space.xxs

fun DrawScope.chartDot(center: Offset, color: Color, surface: Color) {
    drawCircle(surface, Tokens.Chart.dotGap.dp.toPx(), center)
    drawCircle(color, Tokens.Chart.dot.dp.toPx(), center)
}

fun DrawScope.guide(y: Float, color: Color, endX: Float = size.width) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(Tokens.Chart.dashOn.dp.toPx(), Tokens.Chart.dashOff.dp.toPx()))
    drawLine(color, Offset(0f, y), Offset(endX, y), Tokens.Chart.rule.dp.toPx(), pathEffect = dash)
}

fun DrawScope.baseline(y: Float, color: Color, endX: Float = size.width) =
    drawLine(color, Offset(0f, y), Offset(endX, y), Tokens.Chart.rule.dp.toPx())

private fun DrawScope.marker(x: Float, c: HuecastColors) {
    val r = Tokens.Chart.meterMarker.dp.toPx()
    val at = Offset(x.coerceIn(r, size.width - r), size.height / 2)
    drawCircle(c.surface, Tokens.Chart.meterMarkerGap.dp.toPx(), at)
    drawCircle(c.text, r, at)
}

class Band(val label: String, val from: Double, val color: Color)

/** A plain block, or one of snow with its [edge]. */
internal fun DrawScope.fallBlock(color: Color, at: Offset, size: Size, corner: Float, edge: Color) {
    if (color != SNOW) return drawRoundRect(color, at, size, CornerRadius(corner))
    val line = Tokens.Chart.rule.dp.toPx()
    val inner = Size(size.width - line, size.height - line)
    val from = at + Offset(line / 2, line / 2)
    drawRoundRect(color, from, inner, CornerRadius(corner))
    drawRoundRect(edge, from, inner, CornerRadius(corner), style = Stroke(line))
}

internal val SNOW = Color(Tokens.Board.snowLight)

/** Blocks with only a colour, side by side. */
@Composable
internal fun Tracks(colors: List<Color>, modifier: Modifier = Modifier) {
    val edge = Color(boardColors(Huecast.colors.surface).snowEdge)
    Canvas(modifier.fillMaxWidth().height(Tokens.Board.track.dp)) {
        val gap = BAND_GAP.toPx()
        val w = (size.width - gap * (colors.size - 1)) / colors.size
        colors.forEachIndexed { i, color -> fallBlock(color, Offset(i * (w + gap), 0f), Size(w, size.height), size.height * Tokens.Board.blockCorner, edge) }
    }
}

/** A track for each level with its name below, and where it starts if [start] can write it. The current one is in the text colour. [above] is a key drawn over the tracks. */
@Composable
fun LevelMeter(bands: List<Band>, value: Double, start: ((Double) -> String)? = null, above: (@Composable () -> Unit)? = null) {
    val c = Huecast.colors
    val current = bands.indexOfLast { value >= it.from }.coerceAtLeast(0)
    Column(verticalArrangement = Arrangement.spacedBy(Tokens.Space.xs)) {
        above?.invoke()
        Tracks(bands.map { it.color })
        val measurer = rememberTextMeasurer()
        val labels = bands.map { it.label + if (start == null) "" else "\n${start(it.from)}" }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val widths = labels.map { measurer.measure(it, HuecastType.axis).size.width }
            val gap = with(LocalDensity.current) { BAND_GAP.toPx() }
            val cell = (constraints.maxWidth - gap * (bands.size - 1)) / bands.size
            if (widths.max() <= cell) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BAND_GAP)) {
                    labels.forEachIndexed { i, label ->
                        Text(
                            label,
                            modifier = Modifier.weight(1f),
                            style = HuecastType.axis,
                            color = if (i == current) c.text else c.textSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                // Not every name fits complete, so only the current one is shown, under its band.
                val left = current * (cell + gap) + (cell - widths[current]) / 2
                val x = left.coerceIn(0f, (constraints.maxWidth - widths[current]).coerceAtLeast(0).toFloat())
                Text(labels[current], Modifier.offset { IntOffset(x.roundToInt(), 0) }, style = HuecastType.axis, color = c.text, textAlign = TextAlign.Center)
            }
        }
    }
}

/** One day's temperatures in four tracks of six hours, with a line above the wet hours, in [rain]'s colour. [now] is how much of the day has passed. */
@Composable
fun TemperatureStrip(strip: TempStrip, now: Float?, modifier: Modifier = Modifier, rain: (IntRange) -> Color = { Tokens.Ramp.rain[2] }) {
    val c = Huecast.colors
    val palette = LocalColorSet.current
    val gap = Tokens.Space.xxs
    val line = Tokens.Chart.line.dp
    val high = Tokens.Board.track.dp
    Canvas(modifier.height(high + (gap + line) * 2)) {
        val h = high.toPx()
        val top = (size.height - h) / 2
        val hour = size.width / 24
        val corner = CornerRadius(h * Tokens.Board.blockCorner)
        val blocks = Path().apply {
            val half = gap.toPx() / 2
            for (i in 0..3) {
                addRoundRect(RoundRect(i * 6 * hour + if (i > 0) half else 0f, top, (i + 1) * 6 * hour - if (i < 3) half else 0f, top + h, corner))
            }
        }
        clipPath(blocks) {
            drawRect(c.border, Offset(0f, top), Size(size.width, h))
            val temps = strip.softened()
            val brush = Brush.horizontalGradient(*stripStops(temps, now, palette), startX = 0f, endX = size.width)
            temps.indices.filter { temps[it] != null }.runs().forEach {
                val at = Offset(it.first * hour, top)
                val run = Size((it.last - it.first + 1) * hour, h)
                drawRect(c.surface, at, run)
                drawRect(brush, at, run)
            }
        }
        strip.rain.forEach {
            val thick = line.toPx()
            drawRoundRect(
                rain(it), Offset(it.first * hour, top - gap.toPx() - thick), Size((it.last - it.first + 1) * hour, thick), CornerRadius(thick / 2),
            )
        }
        if (now != null) marker(now * size.width, c)
    }
}

private const val FADE_HOURS = 3f

/** The strip's colours every half hour, dimmed before [now]. */
internal fun stripStops(temps: List<Double?>, now: Float?, palette: ColorSet): Array<Pair<Float, Color>> =
    (0..48).mapNotNull { i ->
        val hour = i / 2f
        val a = temps.getOrNull((hour - 0.5f).toInt().coerceIn(0, 23))
        val b = temps.getOrNull((hour + 0.5f).toInt().coerceIn(0, 23))
        val temp = if (a != null && b != null) (a + b) / 2 else a ?: b ?: return@mapNotNull null
        val shown = if (now == null) 1f else (1 - (now * 24 - hour) / FADE_HOURS).coerceIn(0f, 1f)
        val past = Tokens.Chart.stripPastOpacity
        hour / 24 to WeatherPalette.temperature(temp, palette).copy(alpha = past + (1 - past) * shown)
    }.toTypedArray()

internal val DAY_PARTS = listOf(
    R.drawable.ic_moon to "Night",
    R.drawable.ic_sunrise to "Morning",
    R.drawable.ic_uv to "Afternoon",
    R.drawable.ic_sunset to "Evening",
)

/** An icon for each of a [TemperatureStrip]'s blocks. */
@Composable
fun DayPartIcons(modifier: Modifier = Modifier) {
    Row(modifier) {
        DAY_PARTS.forEach { (icon, name) ->
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Icon(painterResource(icon), contentDescription = name, tint = Huecast.colors.textSecondary, modifier = Modifier.size(Tokens.Size.iconSm))
            }
        }
    }
}
