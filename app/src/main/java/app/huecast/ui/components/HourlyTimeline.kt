package app.huecast.ui.components

import app.huecast.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalDensity
import app.huecast.ui.icons.rememberIconPainter
import app.huecast.domain.lineYs
import app.huecast.domain.UnitSystem
import app.huecast.domain.RainScale
import app.huecast.domain.Intensity
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.huecast.domain.UnitFormatter
import app.huecast.domain.WeatherBundle
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult
import app.huecast.ui.theme.LocalTempPalette
import app.huecast.ui.theme.WeatherPalette

private val COLUMN = 64.dp
private val GUIDE_START = 12.dp
private val CURVE_HEIGHT = 26.dp
private val LANE = 42.dp

/** A chart value on a patch of the card, so that no guide runs through it. */
internal fun DrawScope.chartNumber(text: TextLayoutResult, topLeft: Offset, surface: Color) {
    val side = Tokens.Space.xxs.toPx()
    drawRect(surface, topLeft + Offset(-side, side), Size(text.size.width + side * 2, text.size.height - side * 2))
    drawText(text, topLeft = topLeft)
}

/**
 * 24-hour timeline: a weather icon per hour, a smooth temperature curve, rain bars on a fixed
 * scale, chance of precipitation, wind and the hour, in one horizontally scrolling canvas.
 */
@Composable
fun HourlyCard(bundle: WeatherBundle, now: Long, modifier: Modifier = Modifier) {
    val upcoming = bundle.copy(hourly = bundle.hourly.filter { it.time + 3600 > now })
    if (upcoming.hourly.isEmpty()) return
    HuecastCard(modifier.fillMaxWidth(), padding = 0.dp) {
        Spacer(Modifier.height(Tokens.Space.lg))
        SectionLabel("Next 24 hours", Modifier.padding(horizontal = Tokens.Space.lg))
        Spacer(Modifier.height(Tokens.Space.sm))
        HourlyTimeline(upcoming)
        Spacer(Modifier.height(Tokens.Space.md))
    }
}

@Composable
fun HourlyTimeline(bundle: WeatherBundle, modifier: Modifier = Modifier) {
    val c = Huecast.colors
    val f = LocalFormats.current
    val time = f.time(bundle)
    val hours = bundle.hourly.take(24)
    if (hours.isEmpty()) return
    val palette = LocalTempPalette.current
    val measurer = rememberTextMeasurer()
    val icons = rememberIconPainter()
    val tempStyle = HuecastType.label.copy(color = c.text)
    val popStyle = HuecastType.small.copy(color = c.rain)
    val popLowStyle = popStyle.copy(color = c.textSecondary)
    val windStyle = HuecastType.small.copy(color = c.textSecondary)
    val amountStyle = popStyle
    val hourStyle = HuecastType.axis.copy(color = c.textSecondary)
    val dayStyle = HuecastType.smallStrong.copy(color = c.text)

    val temps = hours.map { f.units.tempValue(it.temperature) }
    val minRange = if (f.units.system == UnitSystem.Imperial) 9.0 else 5.0
    val density = LocalDensity.current
    val column = COLUMN * density.fontScale.coerceAtLeast(1f)
    val tempHeight = with(density) { measurer.measure("0", tempStyle).size.height.toDp() }
    val line = with(density) { measurer.measure("0", dayStyle).size.height.toDp() }
    val gap = Tokens.Chart.labelGap.dp
    val dotGap = Tokens.Chart.dotGap.dp
    val iconSize = Tokens.Size.weatherIconSm
    val curveTop = Tokens.Space.xs * 2 + iconSize + tempHeight + dotGap
    val split = curveTop + CURVE_HEIGHT / (1 - Tokens.Chart.lineRoom)
    // Without rain in the whole day there is no chart, and the rows move up.
    val wet = hours.any { it.precipitation > 0 }
    val laneBase = if (wet) split + gap + line + gap + LANE else split
    val popY = laneBase + 6.dp
    val windY = popY + line + Tokens.Space.xxs
    val timeY = windY + line + 10.dp
    val height = timeY + line + Tokens.Space.sm
    val popIcon = painterResource(R.drawable.ic_rain)
    val windIcon = painterResource(R.drawable.ic_wind)
    val guideStyle = HuecastType.axis.copy(color = c.textSecondary)
    val guides = listOf(Intensity.MODERATE to "Moderate", Intensity.HEAVY to "Heavy")

    val labelWidth = if (wet) with(density) { guides.maxOf { measurer.measure(it.second, guideStyle).size.width }.toDp() } else Tokens.Size.iconSm
    val guideWidth = labelWidth + GUIDE_START + Tokens.Space.md

    Row(modifier) {
        // Outside the scrolling canvas, so the scale stays readable at any hour.
        Canvas(Modifier.width(guideWidth).height(height)) {
            if (wet) guides.forEach { (mm, name) ->
                val t = measurer.measure(name, guideStyle)
                val y = laneBase.toPx() - RainScale.fraction(mm, RainScale.HOUR_MAX) * LANE.toPx()
                drawText(t, topLeft = Offset(size.width - t.size.width - 8.dp.toPx(), y - t.size.height / 2))
            }
            val icon = 14.dp.toPx()
            listOf(Triple(popIcon, popY, c.rain), Triple(windIcon, windY, c.textSecondary)).forEach { (painter, y, tint) ->
                translate(size.width - icon - 8.dp.toPx(), y.toPx() + 1.dp.toPx()) {
                    with(painter) { draw(Size(icon, icon), colorFilter = ColorFilter.tint(tint)) }
                }
            }
        }
        Box(Modifier.horizontalScroll(rememberScrollState())) {
            Canvas(Modifier.width(column * hours.size + 12.dp).height(height)) {
                val pad = 6.dp.toPx()
                val col = column.toPx()
                translate(left = pad) {
                    val totalW = col * hours.size
                    val icon = iconSize.toPx()

                    hours.forEachIndexed { i, h ->
                        translate(i * col + (col - icon) / 2, Tokens.Space.xs.toPx()) {
                            drawIntoCanvas { icons.draw(it.nativeCanvas, icon, icon, h.condition, h.isDay) }
                        }
                    }

                    // Temperature curve.
                    val ys = lineYs(listOf(temps.map { it.toDouble() }), curveTop.toPx(), (curveTop + CURVE_HEIGHT).toPx(), minRange)[0]
                    val pts = ys.mapIndexed { i, y -> Offset(i * col + col / 2, y) }
                    val gradient = Brush.horizontalGradient(
                        hours.map { WeatherPalette.temperature(it.temperature, palette) }.let { if (it.size == 1) it + it else it },
                        startX = 0f, endX = totalW,
                    )
                    smoothLine(pts, gradient)
                    pts.forEachIndexed { i, p ->
                        chartDot(p, WeatherPalette.temperature(hours[i].temperature, palette), c.surface)
                        val t = measurer.measure("${temps[i]}°", tempStyle)
                        drawText(t, topLeft = Offset(p.x - t.size.width / 2 + 2.dp.toPx(), p.y - t.size.height - dotGap.toPx()))
                    }

                    if (wet) {
                        // Rain amount bars on a fixed scale, each wet hour labelled.
                        baseline(split.toPx(), c.border, totalW)
                        val base = laneBase.toPx()
                        baseline(base, c.border, totalW)
                        guides.forEach { (mm, _) -> guide(base - RainScale.fraction(mm, RainScale.HOUR_MAX) * LANE.toPx(), c.border, totalW) }
                        val label = (line + gap).toPx()
                        hours.forEachIndexed { i, h ->
                            if (h.precipitation <= 0) return@forEachIndexed
                            val bh = RainScale.barHeight(h.precipitation, RainScale.HOUR_MAX, LANE.toPx() + label, 1.dp.toPx(), label)
                            val cx = i * col + col / 2
                            rainBar(cx, base, bh, Tokens.Chart.barMaxWidth.dp.toPx(), c.rain)
                            val t = measurer.measure(f.units.precip(h.precipitation).substringBefore(' '), amountStyle)
                            chartNumber(t, Offset(cx - t.size.width / 2, base - bh - gap.toPx() - t.size.height), c.surface)
                        }
                    }

                    baseline(timeY.toPx() - 5.dp.toPx(), c.border, totalW)

                    // Hour labels (day name at midnight), chance of precipitation and wind.
                    hours.forEachIndexed { i, h ->
                        val cx = i * col + col / 2
                        val pop = measurer.measure("${h.precipProbability}%", if (h.precipProbability >= 20) popStyle else popLowStyle)
                        drawText(pop, topLeft = Offset(cx - pop.size.width / 2, popY.toPx()))
                        val wind = measurer.measure("${UnitFormatter.arrow(h.windDirection)} ${f.units.wind(h.windSpeed)}", windStyle)
                        drawText(wind, topLeft = Offset(cx - wind.size.width / 2, windY.toPx()))
                        val midnight = time.hourOfDay(h.time) == 0
                        val label = when {
                            i == 0 -> "Now"
                            midnight -> time.weekday(h.time)
                            else -> time.hour(h.time)
                        }
                        val t = measurer.measure(label, if (midnight || i == 0) dayStyle else hourStyle)
                        drawText(t, topLeft = Offset(cx - t.size.width / 2, timeY.toPx()))
                        if (midnight && i > 0) {
                            drawLine(
                                c.border, Offset(i * col, iconSize.toPx()), Offset(i * col, height.toPx() - Tokens.Space.xs.toPx()),
                                Tokens.Chart.rule.dp.toPx(),
                            )
                        }
                    }
                }
            }
        }
    }
}
