package app.nimbus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.nimbus.domain.smoothSegments
import app.nimbus.ui.theme.LocalTempPalette
import app.nimbus.ui.theme.Nimbus
import app.nimbus.ui.theme.NimbusColors
import app.nimbus.ui.theme.NimbusType
import app.nimbus.ui.theme.Tokens
import app.nimbus.ui.theme.WeatherPalette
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

private fun DrawScope.marker(x: Float, c: NimbusColors) {
    val r = Tokens.Chart.meterMarker.dp.toPx()
    val at = Offset(x.coerceIn(r, size.width - r), size.height / 2)
    drawCircle(c.surface, Tokens.Chart.meterMarkerGap.dp.toPx(), at)
    drawCircle(c.text, r, at)
}

class Band(val label: String, val from: Double, val color: Color)

/** Coloured bands with a marker on [value]. [edges] labels each band with where it starts instead of its name. */
@Composable
fun LevelMeter(bands: List<Band>, value: Double, edges: Boolean = false) {
    val c = Nimbus.colors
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
            val widths = labels.map { measurer.measure(it, NimbusType.axis).size.width }
            val gap = with(LocalDensity.current) { BAND_GAP.toPx() }
            val cell = (constraints.maxWidth - gap * (bands.size - 1)) / bands.size
            if (widths.max() <= cell) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BAND_GAP)) {
                    labels.forEachIndexed { i, label ->
                        Text(
                            label,
                            modifier = Modifier.weight(1f),
                            style = NimbusType.axis,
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
                Text(labels[current], Modifier.offset { IntOffset(x.roundToInt(), 0) }, style = NimbusType.axis, color = c.text, maxLines = 1)
            }
        }
    }
}

/** A day's low and high on the week's range, coloured by temperature. */
@Composable
fun RangeMeter(min: Double, max: Double, lo: Double, hi: Double, current: Double?, modifier: Modifier = Modifier) {
    val c = Nimbus.colors
    val palette = LocalTempPalette.current
    Canvas(modifier.height(METER_HEIGHT)) {
        val h = Tokens.Chart.meter.dp.toPx()
        val span = (hi - lo).coerceAtLeast(1.0)
        fun x(t: Double) = ((t - lo) / span * size.width).toFloat()
        track(Brush.linearGradient(listOf(c.border, c.border)), 0f, size.width)
        val width = maxOf(x(max) - x(min), h)
        val from = x(min).coerceAtMost(size.width - width)
        track(
            Brush.horizontalGradient(listOf(WeatherPalette.temperature(min, palette), WeatherPalette.temperature(max, palette)), from, from + width),
            from, width,
        )
        if (current != null) marker(x(current.coerceIn(min, max)), c)
    }
}

/** One value filling a track; [mark] is a second value on the same scale, such as gusts. */
@Composable
fun FillMeter(fraction: Float, color: Color, mark: Float? = null) {
    val c = Nimbus.colors
    Canvas(Modifier.fillMaxWidth().height(METER_HEIGHT)) {
        track(Brush.linearGradient(listOf(c.border, c.border)), 0f, size.width)
        if (fraction > 0f) track(Brush.linearGradient(listOf(color, color)), 0f, maxOf(size.width * fraction.coerceAtMost(1f), Tokens.Chart.meter.dp.toPx()))
        if (mark != null) marker(size.width * mark.coerceIn(0f, 1f), c)
    }
}
