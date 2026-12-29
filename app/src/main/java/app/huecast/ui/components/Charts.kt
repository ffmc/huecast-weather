package app.huecast.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.huecast.R
import app.huecast.domain.TempPalette
import app.huecast.domain.TempStrip
import app.huecast.domain.runs
import app.huecast.domain.smoothSegments
import app.huecast.ui.theme.LocalTempPalette
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastColors
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens
import app.huecast.ui.theme.WeatherPalette
import kotlin.math.roundToInt

private val METER_HEIGHT = (Tokens.Chart.meterMarkerGap * 2).dp
private val BAND_GAP = 3.dp

fun DrawScope.smoothLine(points: List<Offset>, brush: Brush) {
    if (points.isEmpty()) return
    val path = Path().apply {
        moveTo(points[0].x, points[0].y)
        smoothSegments(points.map { it.x }, points.map { it.y }).forEach { cubicTo(it.x1, it.y1, it.x2, it.y2, it.x, it.y) }
    }
    drawPath(path, brush, style = Stroke(Tokens.Chart.line.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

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

/** Rounded at the top and flat on the [baseline]. */
fun DrawScope.rainBar(centerX: Float, baseline: Float, height: Float, width: Float, color: Color) {
    val w = minOf(width, Tokens.Chart.barMaxWidth.dp.toPx())
    val r = CornerRadius(minOf(Tokens.Chart.barRadius.dp.toPx(), w / 2, height))
    drawPath(
        Path().apply {
            addRoundRect(
                RoundRect(
                    centerX - w / 2, baseline - height, centerX + w / 2, baseline, topLeftCornerRadius = r, topRightCornerRadius = r,
                ),
            )
        },
        color,
    )
}

private fun DrawScope.track(brush: Brush, x: Float, width: Float) {
    val h = Tokens.Chart.meter.dp.toPx()
    drawRoundRect(brush, Offset(x, (size.height - h) / 2), Size(width, h), CornerRadius(h / 2))
}

private fun DrawScope.marker(x: Float, c: HuecastColors) {
    val r = Tokens.Chart.meterMarker.dp.toPx()
    val at = Offset(x.coerceIn(r, size.width - r), size.height / 2)
    drawCircle(c.surface, Tokens.Chart.meterMarkerGap.dp.toPx(), at)
    drawCircle(c.text, r, at)
}

class Band(val label: String, val from: Double, val color: Color)

/** Coloured bands with a marker on [value]. [edges] labels each band with where it starts instead of its name. */
@Composable
fun LevelMeter(bands: List<Band>, value: Double, edges: Boolean = false) {
    val c = Huecast.colors
    val current = bands.indexOfLast { value >= it.from }.coerceAtLeast(0)
    val start = bands[current].from
    val end = bands.getOrNull(current + 1)?.from ?: (start * 1.5 + 1)
    val within = ((value - start) / (end - start)).coerceIn(0.0, 1.0).toFloat()
    Column(verticalArrangement = Arrangement.spacedBy(Tokens.Space.xs)) {
        Canvas(Modifier.fillMaxWidth().height(METER_HEIGHT)) {
            val gap = BAND_GAP.toPx()
            val w = (size.width - gap * (bands.size - 1)) / bands.size
            bands.forEachIndexed { i, b -> track(Brush.linearGradient(listOf(b.color, b.color)), i * (w + gap), w) }
            marker(current * (w + gap) + within * w, c)
        }
        val measurer = rememberTextMeasurer()
        val labels = bands.map { if (edges) it.from.roundToInt().toString() else it.label }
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
                            textAlign = if (edges) TextAlign.Start else TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
            } else {
                // Not every name fits complete, so only the current one is shown, under its band.
                val left = current * (cell + gap) + if (edges) 0f else (cell - widths[current]) / 2
                val x = left.coerceIn(0f, (constraints.maxWidth - widths[current]).coerceAtLeast(0).toFloat())
                Text(labels[current], Modifier.offset { IntOffset(x.roundToInt(), 0) }, style = HuecastType.axis, color = c.text, maxLines = 1)
            }
        }
    }
}

/** One day's temperatures in four blocks of six hours, with a line below the wet hours. [now] is how much of the day has passed. */
@Composable
fun TemperatureStrip(strip: TempStrip, now: Float?, modifier: Modifier = Modifier) {
    val c = Huecast.colors
    val palette = LocalTempPalette.current
    val gap = Tokens.Space.xxs
    val line = Tokens.Chart.line.dp
    Canvas(modifier.height(Tokens.Chart.strip.dp + (gap + line) * 2)) {
        val h = Tokens.Chart.strip.dp.toPx()
        val top = (size.height - h) / 2
        val hour = size.width / 24
        val end = CornerRadius(h / 2)
        val inner = CornerRadius(Tokens.Chart.stripInnerRadius.dp.toPx())
        val blocks = Path().apply {
            val half = Tokens.Chart.stripGap.dp.toPx() / 2
            for (i in 0..3) {
                val left = if (i == 0) end else inner
                val right = if (i == 3) end else inner
                addRoundRect(
                    RoundRect(
                        i * 6 * hour + if (i > 0) half else 0f, top, (i + 1) * 6 * hour - if (i < 3) half else 0f, top + h,
                        topLeftCornerRadius = left, topRightCornerRadius = right, bottomRightCornerRadius = right, bottomLeftCornerRadius = left,
                    ),
                )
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
                c.rain, Offset(it.first * hour, top + h + gap.toPx()), Size((it.last - it.first + 1) * hour, thick), CornerRadius(thick / 2),
            )
        }
        if (now != null) marker(now * size.width, c)
    }
}

private const val FADE_HOURS = 3f

/** The strip's colours every half hour, dimmed before [now]. */
internal fun stripStops(temps: List<Double?>, now: Float?, palette: TempPalette): Array<Pair<Float, Color>> =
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
    R.drawable.ic_part_night to "Night",
    R.drawable.ic_part_morning to "Morning",
    R.drawable.ic_part_afternoon to "Afternoon",
    R.drawable.ic_part_evening to "Evening",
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

/** One value filling a track; [mark] is a second value on the same scale, such as gusts. */
@Composable
fun FillMeter(fraction: Float, color: Color, mark: Float? = null) {
    val c = Huecast.colors
    Canvas(Modifier.fillMaxWidth().height(METER_HEIGHT)) {
        track(Brush.linearGradient(listOf(c.border, c.border)), 0f, size.width)
        if (fraction > 0f) track(Brush.linearGradient(listOf(color, color)), 0f, maxOf(size.width * fraction.coerceAtMost(1f), Tokens.Chart.meter.dp.toPx()))
        if (mark != null) marker(size.width * mark.coerceIn(0f, 1f), c)
    }
}
