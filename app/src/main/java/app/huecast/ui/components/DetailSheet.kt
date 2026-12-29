package app.huecast.ui.components

import app.huecast.domain.RainScale
import app.huecast.domain.Intensity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.huecast.domain.HomeCard
import app.huecast.domain.POLLEN_LEVELS
import app.huecast.domain.POLLEN_TYPES
import app.huecast.domain.pollenLevel
import app.huecast.domain.TimeFormat
import app.huecast.domain.lineBottom
import app.huecast.domain.UnitFormatter
import app.huecast.domain.WeatherBundle
import app.huecast.domain.europeanAqiLabel
import app.huecast.ui.theme.LocalTempPalette
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastColors
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens
import app.huecast.domain.smoothSegments
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import app.huecast.ui.theme.WeatherPalette
import kotlin.math.roundToInt

private val sheetCards = setOf(
    HomeCard.Wind, HomeCard.Humidity, HomeCard.Uv, HomeCard.FeelsLike,
    HomeCard.Precipitation, HomeCard.Pressure, HomeCard.Visibility, HomeCard.AirQuality, HomeCard.Pollen, HomeCard.Sun, HomeCard.Moon,
)

fun hasSheet(card: HomeCard) = card in sheetCards

fun hasSheet(card: HomeCard, bundle: WeatherBundle, now: Long) =
    hasSheet(card) && (card != HomeCard.AirQuality || bundle.air?.europeanAqi != null) &&
        (card == HomeCard.Sun || card == HomeCard.Moon || bundle.hourly.any { it.time + 3600 > now })

private class SheetData(
    val title: String,
    val value: String,
    val times: List<Long>,
    val values: List<Double>,
    val bars: Boolean,
    val color: (Double) -> Color,
    val format: (Double) -> String,
    val facts: List<Pair<String, String>>,
    val nowIndex: Int = 0,
    val second: List<Double>? = null,
    val bands: List<Band>? = null,
    val marker: Double? = null,
    val days: List<Pair<String, String>> = emptyList(),
    val floor: Double? = null,
    val ceiling: Double? = null,
    /** Named reference values. When present they replace the evenly spaced grid lines. */
    val guides: List<Pair<Double, String>> = emptyList(),
    val extra: (@Composable () -> Unit)? = null,
    /** Temperatures are written larger than other chart values. */
    val temperature: Boolean = false,
)

@Composable
fun DetailSheet(card: HomeCard, bundle: WeatherBundle, now: Long, onDismiss: () -> Unit) {
    DetailSheetFrame(onDismiss) { DetailSheetContent(card, bundle, now) }
}

@Composable
fun DetailSheetContent(card: HomeCard, bundle: WeatherBundle, now: Long, modifier: Modifier = Modifier) {
    if (card == HomeCard.Sun) return SunSheetContent(bundle, now, modifier)
    if (card == HomeCard.Moon) return MoonSheetContent(bundle, now, modifier)
    val f = LocalFormats.current
    val time = f.time(bundle)
    val palette = LocalTempPalette.current
    val c = Huecast.colors
    val data = remember(card, bundle, now / 60, f.units, f.is24h, palette, c) { sheetData(card, bundle, now, f.units, time, palette, c) } ?: return
    Column(modifier.fillMaxWidth()) {
        SectionLabel(data.title)
        Spacer(Modifier.height(4.dp))
        Text(data.value, style = HuecastType.display, color = c.text)
        Spacer(Modifier.height(18.dp))
        if (data.values.size >= 2) {
            HourChart(data, time)
            Spacer(Modifier.height(18.dp))
        }
        data.facts.forEachIndexed { i, (k, v) ->
            if (i > 0) HorizontalDivider(color = c.border)
            Row(Modifier.fillMaxWidth().padding(vertical = 11.dp)) {
                Text(k, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
                Text(v, style = MaterialTheme.typography.bodyMedium, color = c.text)
            }
        }
        data.extra?.let {
            Spacer(Modifier.height(10.dp))
            it()
        }
        data.bands?.let { bands ->
            Spacer(Modifier.height(14.dp))
            LevelMeter(bands, data.marker ?: 0.0)
        }
        if (data.days.isNotEmpty()) {
            Spacer(Modifier.height(Tokens.Space.xxl))
            SectionLabel("Next ${data.days.size} days")
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                data.days.forEach { (day, v) ->
                    Column(Modifier.weight(1f), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                        Text(day, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                        Spacer(Modifier.height(4.dp))
                        Text(v, style = MaterialTheme.typography.bodySmall, color = c.text, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

private val HOUR_STEP = 34.dp
private val PLOT_HEIGHT = 126.dp

@Composable
private fun HourChart(d: SheetData, time: TimeFormat) {
    val c = Huecast.colors
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelStyle = HuecastType.axis.copy(color = c.textSecondary)
    val nowStyle = HuecastType.smallStrong.copy(color = c.text)
    val valueStyle = (if (d.temperature) HuecastType.label else HuecastType.small).copy(color = c.text)
    val gap = Tokens.Chart.labelGap.dp
    val valueHeight = with(density) { measurer.measure("0", valueStyle).size.height.toDp() }
    val axisHeight = with(density) { measurer.measure("0", nowStyle).size.height.toDp() } + gap
    val height = valueHeight + Tokens.Chart.dotGap.dp + PLOT_HEIGHT + axisHeight
    // Wide enough that the numbers above neighbouring bars never touch.
    val step = if (d.bars) {
        maxOf(HOUR_STEP, with(density) { d.values.maxOf { measurer.measure(d.format(it), valueStyle).size.width }.toDp() } + gap * 2)
    } else HOUR_STEP
    val scroll = rememberScrollState()
    LaunchedEffect(d.nowIndex) {
        scroll.scrollTo(with(density) { (step * (d.nowIndex - 1).coerceAtLeast(0)).roundToPx() })
    }
    val n = d.values.size
    val top = d.ceiling ?: (d.values + d.second.orEmpty()).max()
    Row(Modifier.fillMaxWidth()) {
        if (d.guides.isNotEmpty()) {
            val labelWidth = with(density) { d.guides.maxOf { measurer.measure(it.second, labelStyle).size.width }.toDp() } + Tokens.Space.sm
            Canvas(Modifier.width(labelWidth).height(height)) {
                val base = size.height - axisHeight.toPx()
                val full = base - (valueHeight + gap).toPx()
                d.guides.forEach { (v, name) ->
                    val t = measurer.measure(name, labelStyle)
                    drawText(t, topLeft = Offset(0f, base - RainScale.fraction(v, top) * full - t.size.height / 2))
                }
            }
        }
        Box(Modifier.weight(1f).horizontalScroll(scroll)) {
            Canvas(Modifier.width(step * n).height(height)) {
                val base = size.height - axisHeight.toPx()
                val label = (valueHeight + gap).toPx()
                val dotGap = Tokens.Chart.dotGap.dp.toPx()
                // A line stays far enough from both ends for a number above its highest and below its lowest point.
                val plotTop = if (d.bars) label else valueHeight.toPx() + dotGap
                val room = valueHeight.toPx() + dotGap + Tokens.Space.xxs.toPx()
                val plotBottom = if (d.bars) base else if (d.floor != null) base - room else lineBottom(plotTop, base, room)
                val lo = d.floor ?: if (d.bars) 0.0 else (d.values + d.second.orEmpty()).min()
                val hi = if (top - lo < 1e-6) lo + 1 else top
                fun y(v: Double) = plotBottom - (plotBottom - plotTop) * ((v - lo) / (hi - lo)).coerceIn(0.0, 1.0).toFloat()
                fun x(i: Int) = step.toPx() * (i + 0.5f)

                if (d.guides.isEmpty()) listOf(0f, 0.5f, 1f).forEach { guide(plotTop + (plotBottom - plotTop) * it, c.border) }
                else d.guides.forEach { guide(base - RainScale.fraction(it.first, hi) * (base - label), c.border) }
                baseline(base, c.border)

                fun barTop(v: Double) = base - RainScale.barHeight(v, hi, base, 1.dp.toPx(), label)
                if (d.bars) {
                    d.values.forEachIndexed { i, v ->
                        if (v > 0) rainBar(x(i), base, base - barTop(v), step.toPx() * 0.5f, d.color(v))
                    }
                } else {
                    d.second?.let { s -> dashedLine(s.mapIndexed { i, v -> Offset(x(i), y(v)) }, c.textSecondary) }
                    smoothLine(d.values.mapIndexed { i, v -> Offset(x(i), y(v)) }, SolidColor(d.color(d.values[d.nowIndex.coerceIn(0, n - 1)])))
                }

                if (d.nowIndex > 0) {
                    drawLine(c.textSecondary, Offset(x(d.nowIndex), plotTop), Offset(x(d.nowIndex), base), Tokens.Chart.rule.dp.toPx(), pathEffect = dash())
                }

                fun number(i: Int, top: (Float) -> Float) {
                    val t = measurer.measure(d.format(d.values[i]), valueStyle)
                    chartNumber(t, Offset((x(i) - t.size.width / 2).coerceIn(0f, size.width - t.size.width), top(t.size.height.toFloat())), c.surface)
                }
                val maxI = d.values.indices.maxBy { d.values[it] }
                val minI = d.values.indices.minBy { d.values[it] }
                if (d.bars) {
                    // Rain carries an amount above every wet hour, other bars only the highest.
                    val marks = if (d.guides.isEmpty()) listOf(maxI) else d.values.indices.toList()
                    marks.filter { d.values[it] > 0 }.forEach { i -> number(i) { h -> barTop(d.values[i]) - gap.toPx() - h } }
                } else {
                    listOf(maxI, minI, d.nowIndex.coerceIn(0, n - 1)).distinct().forEach { chartDot(Offset(x(it), y(d.values[it])), d.color(d.values[it]), c.surface) }
                    number(maxI) { h -> y(d.values[maxI]) - dotGap - h }
                    if (minI != maxI) number(minI) { y(d.values[minI]) + dotGap }
                }

                d.times.forEachIndexed { i, ts ->
                    val hour = time.hourOfDay(ts)
                    val isNow = i == d.nowIndex
                    if ((i - d.nowIndex) % 3 == 0 || hour == 0) {
                        val text = when {
                            isNow -> "Now"
                            hour == 0 -> time.weekday(ts)
                            else -> time.hour(ts)
                        }
                        val t = measurer.measure(text, if (isNow || hour == 0) nowStyle else labelStyle)
                        drawText(t, topLeft = Offset((x(i) - t.size.width / 2).coerceAtLeast(0f), size.height - t.size.height))
                    }
                }
            }
        }
    }
}

private fun DrawScope.dash() =
    PathEffect.dashPathEffect(floatArrayOf(Tokens.Chart.dashOn.dp.toPx(), Tokens.Chart.dashOff.dp.toPx()))

private fun DrawScope.dashedLine(points: List<Offset>, color: Color) {
    val path = Path().apply {
        moveTo(points[0].x, points[0].y)
        smoothSegments(points.map { it.x }, points.map { it.y }).forEach { cubicTo(it.x1, it.y1, it.x2, it.y2, it.x, it.y) }
    }
    drawPath(path, color, style = Stroke(Tokens.Chart.line.dp.toPx(), cap = StrokeCap.Round, pathEffect = dash()))
}

private fun sheetData(card: HomeCard, bundle: WeatherBundle, now: Long, u: UnitFormatter, time: TimeFormat, palette: app.huecast.domain.TempPalette, c: HuecastColors): SheetData? {
    val cur = bundle.current
    val hours = bundle.hourly.filter { it.time + 3600 > now }.take(48)
    if (hours.isEmpty()) return null
    val next24 = hours.take(24)
    val times = hours.map { it.time }
    val today = bundle.daily.firstOrNull()
    val days = bundle.daily.filter { it.date + 86400 > now }.take(5)
    fun dayLabel(i: Int, date: Long) = if (i == 0) "Today" else time.weekday(date + 12 * 3600)
    fun peak(sel: (app.huecast.domain.HourPoint) -> Double) = next24.maxBy(sel)
    fun low(sel: (app.huecast.domain.HourPoint) -> Double) = next24.minBy(sel)
    return when (card) {
        HomeCard.Wind -> {
            val top = peak { it.windSpeed }
            SheetData(
                "Wind", "${u.windValue(cur.windSpeed)} ${u.windUnit} ${UnitFormatter.direction(cur.windDirection)}",
                times, hours.map { it.windSpeed }, false, { c.wind }, { "${u.windValue(it)}" },
                listOf(
                    "Gusts now" to u.wind(cur.windGust),
                    "Blowing from" to "${UnitFormatter.direction(cur.windDirection)} ${UnitFormatter.arrow(cur.windDirection)}",
                    "Strongest next 24h" to "${u.wind(top.windSpeed)} at ${time.clock(top.time)}",
                    "Calmest next 24h" to "${u.wind(low { it.windSpeed }.windSpeed)} at ${time.clock(low { it.windSpeed }.time)}",
                ),
                bands = windBands, marker = cur.windSpeed,
                days = days.mapIndexed { i, d -> dayLabel(i, d.date) to u.wind(d.windMax).replace(" ", "\n") },
            )
        }
        HomeCard.Precipitation -> {
            val wettest = peak { it.precipProbability.toDouble() }
            SheetData(
                "Precipitation", u.precip(today?.precipSum ?: 0.0),
                times, hours.map { it.precipitation }, true, { c.rain }, { u.precip(it).substringBefore(' ') },
                listOf(
                    "Chance today" to "${today?.precipProbability ?: 0}%",
                    "Next 24 hours" to u.precip(next24.sumOf { it.precipitation }),
                    "Most likely" to "${wettest.precipProbability}% at ${time.clock(wettest.time)}",
                    "Right now" to u.precip(cur.precipitation),
                ),
                bands = rainBands, marker = cur.precipitation,
                days = days.mapIndexed { i, d -> dayLabel(i, d.date) to "${u.precip(d.precipSum).replace(" ", "\n")}\n${d.precipProbability}%" },
                ceiling = RainScale.HOUR_MAX,
                guides = listOf(Intensity.MODERATE to "Moderate", Intensity.HEAVY to "Heavy"),
            )
        }
        HomeCard.Humidity -> SheetData(
            "Humidity", "${cur.humidity}%",
            times, hours.map { it.humidity.toDouble() }, false, { c.humidity }, { "${it.roundToInt()}%" },
            listOf(
                "Dew point" to u.temp(cur.dewPoint),
                "Highest next 24h" to "${next24.maxOf { it.humidity }}% at ${time.clock(peak { it.humidity.toDouble() }.time)}",
                "Lowest next 24h" to "${next24.minOf { it.humidity }}% at ${time.clock(low { it.humidity.toDouble() }.time)}",
            ),
            bands = humidityBands, marker = cur.humidity.toDouble(), floor = 0.0, ceiling = 100.0,
        )
        HomeCard.Uv -> {
            val top = peak { it.uvIndex }
            val exposed = next24.filter { it.uvIndex >= 3 }
            SheetData(
                "UV index", "${cur.uvIndex.roundToInt()}",
                times, hours.map { it.uvIndex }, true, { WeatherPalette.uv(it) }, { "${it.roundToInt()}" },
                listOf(
                    "Peak" to "${top.uvIndex.roundToInt()} at ${time.clock(top.time)}",
                    "Sun protection" to if (exposed.isEmpty()) "Not needed" else "${time.clock(exposed.first().time)}\u2013${time.clock(exposed.last().time + 3600)}",
                ),
                bands = uvBands, marker = cur.uvIndex,
                days = days.mapIndexed { i, d -> dayLabel(i, d.date) to "${d.uvMax.roundToInt()}" },
            )
        }
        HomeCard.FeelsLike -> {
            val feels = hours.map { it.feelsLike }
            SheetData(
                "Feels like", u.temp(cur.feelsLike),
                times, feels, false, { WeatherPalette.temperature(it, palette) }, { u.temp(it) },
                listOf(
                    "Actual temperature" to u.temp(cur.temperature),
                    "Humidity and wind" to "${cur.humidity}% \u00b7 ${u.wind(cur.windSpeed)}",
                    "Warmest next 24h" to "${u.temp(next24.maxOf { it.feelsLike })} at ${time.clock(peak { it.feelsLike }.time)}",
                    "Coolest next 24h" to "${u.temp(next24.minOf { it.feelsLike })} at ${time.clock(low { it.feelsLike }.time)}",
                ),
                second = hours.map { it.temperature },
                temperature = true,
                days = days.mapIndexed { i, d -> dayLabel(i, d.date) to "${u.temp(d.tempMax)}\n${u.temp(d.tempMin)}" },
            )
        }
        HomeCard.Pressure -> {
            val past = bundle.past.takeLast(24)
            val series = (past.map { it.pressure } + hours.map { it.pressure }).filter { it > 0 }
            val ago = past.lastOrNull { it.time <= now - 3 * 3600 }?.pressure?.takeIf { it > 0 }
            val diff = ago?.let { cur.pressure - it }
            val trend = when {
                diff == null -> "Not available yet"
                diff >= 1 -> "Rising"
                diff <= -1 -> "Falling"
                else -> "Steady"
            }
            if (series.size < 2) return null
            val offset = (past.size + hours.size) - series.size
            SheetData(
                "Pressure", u.pressure(cur.pressure),
                (past + hours).map { it.time }.drop(offset), series, false, { c.air }, { u.pressure(it).substringBefore(' ') },
                listOf(
                    "Last 3 hours" to trend,
                    "Highest next 24h" to u.pressure(next24.maxOf { it.pressure }),
                    "Lowest next 24h" to u.pressure(next24.minOf { it.pressure }),
                ),
                nowIndex = (past.size - offset).coerceAtLeast(0),
                bands = pressureBands, marker = cur.pressure,
            )
        }
        HomeCard.Visibility -> SheetData(
            "Visibility", u.visibility(cur.visibility),
            times, hours.map { it.visibility }, false, { c.air }, { u.visibility(it).substringBefore(' ') },
            listOf(
                "Best next 24h" to "${u.visibility(next24.maxOf { it.visibility })} at ${time.clock(peak { it.visibility }.time)}",
                "Worst next 24h" to "${u.visibility(next24.minOf { it.visibility })} at ${time.clock(low { it.visibility }.time)}",
            ),
            bands = visibilityBands, marker = cur.visibility, floor = 0.0, ceiling = 25_000.0,
        )
        HomeCard.AirQuality -> {
            val air = bundle.air ?: return null
            val aqi = air.europeanAqi ?: return null
            val series = air.hourly.filter { it.time + 3600 > now }.take(48)
            val n24 = series.take(24)
            fun ug(v: Double?) = v?.let { "${it.roundToInt()} \u00b5g/m\u00b3" }
            SheetData(
                "Air quality", "$aqi \u00b7 ${europeanAqiLabel(aqi)}",
                series.map { it.time }, series.map { it.europeanAqi.toDouble() }, false, { WeatherPalette.aqi(it.roundToInt()) }, { "${it.roundToInt()}" },
                listOfNotNull(
                    "European AQI" to "$aqi",
                    air.usAqi?.let { "US AQI" to "$it" },
                    n24.maxByOrNull { it.europeanAqi }?.let { "Worst next 24h" to "${it.europeanAqi} (${europeanAqiLabel(it.europeanAqi)}) at ${time.clock(it.time)}" },
                    n24.minByOrNull { it.europeanAqi }?.let { "Best next 24h" to "${it.europeanAqi} (${europeanAqiLabel(it.europeanAqi)}) at ${time.clock(it.time)}" },
                ),
                bands = aqiBands, marker = aqi.toDouble(), floor = 0.0,
                extra = { PollutantBars(air) },
            )
        }
        HomeCard.Pollen -> {
            val air = bundle.air ?: return null
            if (air.pollen.isEmpty()) return null
            val series = air.hourly.filter { it.time + 3600 > now }.take(48)
            val levels = POLLEN_TYPES.mapNotNull { t -> air.pollen[t.name]?.let { t to it } }
            val driver = levels.filter { (t, v) -> pollenLevel(t, v) > 0 }.maxByOrNull { (t, v) -> pollenLevel(t, v) * 1e6 + v / t.thresholds[1] }
            val topLevel = levels.maxOfOrNull { (t, v) -> pollenLevel(t, v) } ?: 0
            SheetData(
                "Pollen", POLLEN_LEVELS[topLevel],
                series.map { it.time }, series.map { it.pollen }, false, { pollenColor(topLevel) }, { "${it.roundToInt()}" },
                listOfNotNull(
                    driver?.let { (t, v) -> "Main allergen" to "${t.name} \u00b7 ${v.roundToInt()} grains/m\u00b3" },
                    series.take(24).maxByOrNull { it.pollen }?.takeIf { it.pollen > 0 }?.let { "Highest next 24h" to "${it.pollen.roundToInt()} grains/m\u00b3 at ${time.clock(it.time)}" },
                ),
                extra = { PollenBars(air.pollen, bundle.place.latitude >= 0) },
            )
        }
        else -> null
    }
}

private fun List<Pair<String, Double>>.bands(ramp: List<Color>) = mapIndexed { i, (label, from) -> Band(label, from, ramp[i]) }

private val pollutants = listOf(
    "PM2.5" to listOf(0, 10, 20, 25, 50, 75),
    "PM10" to listOf(0, 20, 40, 50, 100, 150),
    "Ozone" to listOf(0, 50, 100, 130, 240, 380),
    "Nitrogen dioxide" to listOf(0, 40, 90, 120, 230, 340),
)

@Composable
private fun PollutantBars(air: app.huecast.domain.AirQuality) {
    val c = Huecast.colors
    val values = mapOf("PM2.5" to air.pm25, "PM10" to air.pm10, "Ozone" to air.ozone, "Nitrogen dioxide" to air.no2)
    Column {
        pollutants.forEach { (name, edges) ->
            val v = values[name] ?: return@forEach
            val bands = aqiBands.mapIndexed { i, b -> Band(b.label, edges[i].toDouble(), b.color) }
            val level = bands.indexOfLast { v >= it.from }.coerceAtLeast(0)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(name, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
                Text("${v.roundToInt()} \u00b5g/m\u00b3 \u00b7 ${bands[level].label}", style = MaterialTheme.typography.bodyMedium, color = c.text)
            }
            Spacer(Modifier.height(4.dp))
            LevelMeter(bands, v, edges = true)
        }
    }
}

/** The level colour of a pollen level, from none (0) to very high (4). */
internal fun pollenColor(level: Int): Color = when (level) {
    0, 1 -> Tokens.Level.good
    2 -> Tokens.Level.moderate
    3 -> Tokens.Level.high
    else -> Tokens.Level.veryHigh
}

@Composable
private fun PollenBars(pollen: Map<String, Double>, northern: Boolean) {
    val c = Huecast.colors
    Column {
        POLLEN_TYPES.forEach { t ->
            val v = pollen[t.name] ?: return@forEach
            val level = pollenLevel(t, v)
            val bands = listOf("Low", "Moderate", "High", "V. high").mapIndexed { i, l -> Band(l, t.thresholds[i].toDouble(), pollenColor(i + 1)) }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(t.name, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    Text(
                        t.group.label + if (northern) " \u00b7 season ${t.season}" else "",
                        style = HuecastType.small, color = c.textSecondary,
                    )
                }
                Text("${v.roundToInt()} grains/m\u00b3 \u00b7 ${POLLEN_LEVELS[level]}", style = MaterialTheme.typography.bodyMedium, color = c.text)
            }
            Spacer(Modifier.height(4.dp))
            LevelMeter(bands, v, edges = true)
        }
    }
}

private val aqiBands = listOf(
    Band("Good", 0.0, WeatherPalette.aqi(10)), Band("Fair", 20.0, WeatherPalette.aqi(30)), Band("Moderate", 40.0, WeatherPalette.aqi(50)),
    Band("Poor", 60.0, WeatherPalette.aqi(70)), Band("V. poor", 80.0, WeatherPalette.aqi(90)), Band("Extreme", 100.0, WeatherPalette.aqi(120)),
)

private val windBands = listOf("Calm" to 0.0, "Light" to 2.0, "Moderate" to 20.0, "Strong" to 39.0, "Gale" to 62.0, "Storm" to 89.0).bands(Tokens.Ramp.wind)
private val rainBands = listOf("None" to 0.0, "Light" to 0.1, "Moderate" to 2.5, "Heavy" to 7.6, "Violent" to 50.0).bands(Tokens.Ramp.rain)
private val humidityBands = listOf("Dry" to 0.0, "Comfortable" to 30.0, "Humid" to 60.0, "Very humid" to 80.0).bands(Tokens.Ramp.humidity)
private val uvBands = listOf(
    Band("Low", 0.0, Tokens.Level.good), Band("Moderate", 3.0, Tokens.Level.moderate), Band("High", 6.0, Tokens.Level.high),
    Band("Very high", 8.0, Tokens.Level.veryHigh), Band("Extreme", 11.0, Tokens.Level.extreme),
)
// Pressure has three bands; the darkest step of the ramp is left out, as it is faint on a dark card.
private val pressureBands = listOf("Low" to 0.0, "Normal" to 1005.0, "High" to 1022.0).bands(Tokens.Ramp.air.drop(1))
private val visibilityBands = listOf("Fog" to 0.0, "Mist" to 1000.0, "Haze" to 4000.0, "Clear" to 10000.0).bands(Tokens.Ramp.air)
