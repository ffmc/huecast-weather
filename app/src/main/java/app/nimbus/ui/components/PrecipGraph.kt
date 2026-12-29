package app.nimbus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import app.nimbus.domain.Summary
import app.nimbus.domain.WeatherBundle
import app.nimbus.ui.theme.Nimbus
import app.nimbus.ui.theme.NimbusType
import app.nimbus.ui.theme.Tokens
import app.nimbus.domain.Intensity
import app.nimbus.domain.smoothSegments
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.ln

/** Maps mm/h onto 0..1 with a log curve so light rain is visible but heavy rain still fits. */
private fun level(mmPerHour: Double): Float = (ln(1 + mmPerHour) / ln(1 + 16.0)).toFloat().coerceIn(0f, 1f)

/** Minute-by-minute precipitation for the next hour. */
@Composable
fun NextHourCard(bundle: WeatherBundle, now: Long, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val series = remember(bundle.fetchedAt, now / 60) { Summary.minuteSeries(bundle.minutely, now) }
    NimbusCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Next hour", Modifier.weight(1f))
            IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = Nimbus.colors.textSecondary, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(Tokens.Space.xs))
        Text(Summary.nextHour(bundle, now), style = MaterialTheme.typography.titleMedium, color = Nimbus.colors.text)
        Spacer(Modifier.height(Tokens.Space.sm))
        PrecipGraph(series, Modifier.fillMaxWidth().height(84.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)))
    }
}

@Composable
fun PrecipGraph(series: List<Double>, modifier: Modifier = Modifier) {
    val c = Nimbus.colors
    val measurer = rememberTextMeasurer()
    val labelStyle = NimbusType.axis.copy(color = c.textSecondary)
    val nowStyle = NimbusType.smallStrong.copy(color = c.text)
    Canvas(modifier) {
        val gap = Tokens.Chart.labelGap.dp.toPx()
        val names = listOf("Heavy" to Intensity.HEAVY, "Moderate" to Intensity.MODERATE, "Light" to 0.5)
            .map { (name, v) -> measurer.measure(name, labelStyle) to v }
        // Guide names on the left, the chart to their right.
        val left = names.maxOf { it.first.size.width } + Tokens.Space.sm.toPx()
        val chartW = size.width - left
        val chartH = size.height - measurer.measure("Now", nowStyle).size.height - gap

        translate(left = left) {
            names.forEach { (t, v) ->
                val y = chartH * (1 - level(v))
                guide(y, c.border, chartW)
                drawText(t, topLeft = Offset(-left, y - t.size.height / 2))
            }

            // Area under the intensity curve.
            val points = series.indices.map { Offset(chartW * it / (series.size - 1), chartH * (1 - level(series[it]))) }
            val area = Path().apply {
                moveTo(points[0].x, points[0].y)
                smoothSegments(points.map { it.x }, points.map { it.y }).forEach { cubicTo(it.x1, it.y1, it.x2, it.y2, it.x, it.y) }
                lineTo(chartW, chartH)
                lineTo(0f, chartH)
                close()
            }
            drawPath(area, Brush.verticalGradient(listOf(c.rain.copy(alpha = 0.55f), c.rain.copy(alpha = 0.08f)), 0f, chartH))
            smoothLine(points, SolidColor(c.rain))
            baseline(chartH, c.border, chartW)

            // Time axis.
            var end = -gap
            listOf(0, 10, 20, 30, 40, 50, 60).forEach { m ->
                val t = measurer.measure(if (m == 0) "Now" else "${m}m", if (m == 0) nowStyle else labelStyle)
                val x = (chartW * m / 60 - t.size.width / 2).coerceIn(0f, chartW - t.size.width)
                if (x < end + gap) return@forEach
                end = x + t.size.width
                drawText(t, topLeft = Offset(x, chartH + gap))
            }
        }
    }
}
