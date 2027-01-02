package app.huecast.ui.components

import app.huecast.domain.Fall
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.huecast.domain.HomeCard
import app.huecast.domain.POLLEN_LEVELS
import app.huecast.domain.POLLEN_TYPES
import app.huecast.domain.pollenLevel
import app.huecast.domain.Summary
import app.huecast.domain.TimeFormat
import app.huecast.domain.UnitFormatter
import app.huecast.domain.WeatherBundle
import app.huecast.domain.europeanAqiLabel
import app.huecast.domain.forecastDays
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens
import app.huecast.ui.theme.WeatherPalette
import kotlin.math.roundToInt
import app.huecast.domain.AHEAD_HOURS
import app.huecast.domain.AirHour
import app.huecast.domain.HourPoint
import app.huecast.domain.STEP_HOURS
import app.huecast.domain.pressureNote
import app.huecast.domain.rainNote
import app.huecast.domain.steps
import app.huecast.domain.topPollen
import app.huecast.domain.uvLabel
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import app.huecast.domain.AirQuality
import app.huecast.domain.ColorSet
import app.huecast.ui.theme.LocalColorSet
import app.huecast.ui.theme.LocalHuecastColors
import kotlin.math.abs

private val sheetCards = setOf(
    HomeCard.Wind, HomeCard.Humidity, HomeCard.Uv, HomeCard.FeelsLike,
    HomeCard.Precipitation, HomeCard.Pressure, HomeCard.Visibility, HomeCard.AirQuality, HomeCard.Pollen, HomeCard.Sun, HomeCard.Moon,
)

fun hasSheet(card: HomeCard) = card in sheetCards

fun hasSheet(card: HomeCard, bundle: WeatherBundle, now: Long) =
    hasSheet(card) && (card != HomeCard.AirQuality || bundle.air?.europeanAqi != null) &&
        (card == HomeCard.Sun || card == HomeCard.Moon || bundle.hourly.any { it.time + 3600 > now })

private const val NEXT = "Next 24 hours"

/** The next 24 hours, or a day when [date] is set, in the row above the chart. */
private class Period(val date: Long?, val name: String, val value: String, val color: Color, val wind: Pair<Int, Int>? = null)

private class SheetData(
    val title: String,
    val value: String,
    val about: String?,
    val facts: List<Pair<String, String>>,
    val bands: List<Band>? = null,
    val level: Double = 0.0,
    /** Writes where a level starts. */
    val start: ((Double) -> String)? = null,
    /** The direction of the arrows above the levels of the wind. */
    val arrows: Int? = null,
    val extra: (@Composable () -> Unit)? = null,
    /** The hours in the chart when no day is chosen. */
    val span: String = NEXT,
    val chart: (@Composable () -> Unit)?,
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
    val c = Huecast.colors
    var picked by remember(card) { mutableStateOf<Long?>(null) }
    val palette = LocalColorSet.current
    val periods = remember(card, bundle, now / 60, f.units, f.is24h, palette) { periods(card, bundle, now, f.units, time, palette) }
    val day = picked.takeIf { date -> periods.any { it.date == date } }
    val fog = visibilityBands()
    val data = remember(card, bundle, now / 60, f.units, f.is24h, day, c, palette) { sheetData(card, bundle, now, day, f.units, time, fog, palette) } ?: return
    // A day can have fewer facts. The sheet keeps its height, so the row of days stays under the finger.
    var tallest by remember(card) { mutableStateOf(0) }
    Column(modifier.fillMaxWidth().heightIn(min = with(LocalDensity.current) { tallest.toDp() }).onSizeChanged { tallest = maxOf(tallest, it.height) }, verticalArrangement = Arrangement.SpaceBetween) {
    Column(Modifier.fillMaxWidth()) {
        SectionLabel(if (day == null) data.title else "${data.title} · ${time.weekday(day + 12 * 3600, short = false)}")
        Spacer(Modifier.height(4.dp))
        Text(data.value, style = HuecastType.display, color = c.text)
        if (data.about != null) Text(data.about, style = HuecastType.body, color = c.textSecondary)
        Spacer(Modifier.height(Tokens.Space.md))
        if (periods.size > 1) {
            PeriodRow(periods, day, joined = data.chart != null) { picked = it }
            if (data.chart == null) Spacer(Modifier.height(Tokens.Space.lg))
        }
        data.chart?.let {
            if (periods.size > 1) HoursPanel(
                if (day == null) data.span else time.weekday(day + 12 * 3600, short = false), data.span == NEXT && day == null,
                first = day == periods.first().date, last = day == periods.last().date, it,
            ) else it()
            Spacer(Modifier.height(Tokens.Space.lg))
        }
        data.facts.forEachIndexed { i, (k, v) ->
            if (i > 0) HorizontalDivider(color = c.border)
            Row(Modifier.fillMaxWidth().padding(vertical = 11.dp)) {
                Text(k, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
                Text(v, style = MaterialTheme.typography.bodyMedium, color = c.text)
            }
        }
        data.extra?.let {
            if (data.facts.isNotEmpty()) Spacer(Modifier.height(Tokens.Space.md))
            it()
        }
    }
    data.bands?.let {
        Column(Modifier.padding(top = if (data.extra == null) Tokens.Space.lg else Tokens.Space.xxl)) {
            LevelMeter(it, data.level, data.start, data.arrows?.let { direction -> { Arrows(it.map { band -> windStep(band.from) to direction }) } })
        }
    }
    }
}

/** Wind arrows, one group to a column. */
@Composable
private fun Arrows(winds: List<Pair<Int, Int>>) {
    val axis = dp(HuecastType.small)
    BlockCanvas(Modifier.fillMaxWidth().height(textRow(axis).dp), boardColors(Huecast.colors.surface), axis) { w ->
        val column = w / winds.size
        winds.forEachIndexed { i, (step, direction) -> wind(step, direction, i * column + 1, 0f, column - 2, textRow(axis)) }
    }
}

/** The chart of the chosen tab, on a panel joined to it, under the name of its day. Square where the [first] or [last] tab meets its corner. */
@Composable
internal fun HoursPanel(name: String, whole: Boolean, first: Boolean, last: Boolean, chart: @Composable () -> Unit) {
    val c = Huecast.colors
    val r = Tokens.Radius.sm
    val square = 0.dp
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(if (first) square else r, if (last) square else r, r, r)).background(c.surfaceRaised)
            .padding(horizontal = Tokens.Space.sm, vertical = Tokens.Space.md),
        verticalArrangement = Arrangement.spacedBy(Tokens.Space.sm),
    ) {
        Text(
            buildAnnotatedString {
                append(name)
                if (!whole) withStyle(SpanStyle(color = c.textSecondary)) { append(", hour by hour") }
            },
            style = HuecastType.label, color = c.text,
        )
        CompositionLocalProvider(LocalHuecastColors provides c.copy(surface = c.surfaceRaised, surfaceRaised = c.surface)) { Column { chart() } }
    }
}

/** The next 24 hours and the days after today as tabs, each with its value. Touching one shows its hours below, [joined] to it. Scrolls when they do not fit. */
@Composable
private fun PeriodRow(periods: List<Period>, selected: Long?, joined: Boolean, onSelect: (Long?) -> Unit) {
    val c = Huecast.colors
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val widest = periods.maxOf { maxOf(measurer.measure(it.value, HuecastType.label).size.width, measurer.measure(it.name, HuecastType.small).size.width) }
        val column = maxOf(maxWidth / periods.size, with(LocalDensity.current) { widest.toDp() } + Tokens.Space.md)
        val r = Tokens.Radius.sm
        val shape = if (joined) RoundedCornerShape(topStart = r, topEnd = r) else RoundedCornerShape(r)
        Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup()) {
            periods.forEach { p ->
                val on = p.date == selected
                Column(
                    Modifier.width(column).clip(shape)
                        .background(if (on) c.surfaceRaised else Color.Transparent)
                        .selectable(on, role = Role.Tab) { onSelect(p.date) }
                        .heightIn(min = Tokens.Size.hit).padding(Tokens.Space.xs),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Tokens.Space.xxs),
                ) {
                    Text(p.name, style = HuecastType.small, color = if (on) c.text else c.textSecondary, maxLines = 1)
                    Text(p.value, style = HuecastType.label, color = c.text, maxLines = 1)
                    if (p.wind != null) Arrows(listOf(p.wind)) else Tracks(listOf(p.color))
                }
            }
        }
    }
}

/** From the morning to midnight. A day with fewer hours has no chart of its own. Air quality and pollen forecasts end during a night. */
private const val FULL_DAY = 18
private const val DAYS = 5

/** The hours of each day after today, from one morning to the next. */
private fun <T> daysAfter(hours: List<T>, now: Long, time: TimeFormat, at: (T) -> Long): Map<Long, List<T>> =
    hours.groupBy { time.startOfMorning(at(it)) }.filter { (date, of) -> date > now && of.size >= FULL_DAY }

private fun periods(card: HomeCard, bundle: WeatherBundle, now: Long, u: UnitFormatter, time: TimeFormat, palette: ColorSet): List<Period> {
    fun <T> each(first: List<T>, days: Map<Long, List<T>>, make: (Long?, String, List<T>) -> Period): List<Period> =
        if (first.isEmpty()) emptyList()
        else listOf(make(null, "24 h", first)) + days.entries.take(DAYS).map { (date, of) -> make(date, time.weekday(date + 12 * 3600), of) }
    // Pressure is about the next hours, and visibility cannot be forecast well for days.
    if (card == HomeCard.Pressure || card == HomeCard.Visibility) return emptyList()
    val air = bundle.air
    if (card == HomeCard.AirQuality || card == HomeCard.Pollen) {
        if (air == null) return emptyList()
        val first = airAhead(air, now).take(AHEAD_HOURS)
        if (card == HomeCard.AirQuality) return each(first, daysAfter(air.hourly, now, time) { it.time }) { date, name, of ->
            of.maxOf { it.europeanAqi }.let { Period(date, name, "$it", WeatherPalette.aqi(it, palette)) }
        }
        if (first.any { it.pollenLevel == null }) return emptyList()
        // The pollen forecast ends a day before the one for air quality.
        return each(first, daysAfter(air.hourly.filter { it.pollenLevel != null }, now, time) { it.time }) { date, name, of -> of.maxOf { it.pollenLevel ?: 0 }.let { Period(date, name, POLLEN_LEVELS[it], WeatherPalette.pollen(it, palette)) } }
    }
    fun number(text: String) = text.substringBefore(' ')
    return each(hoursAhead(bundle, now).take(AHEAD_HOURS), daysAfter(bundle.hourly + bundle.later, now, time) { it.time }) { date, name, of ->
        when (card) {
            HomeCard.Wind -> of.maxBy { it.windSpeed }.let {
                Period(date, name, "${u.windValue(it.windSpeed)}", windBands.at(it.windSpeed).color, windStep(it.windSpeed, of.maxOf { h -> h.windGust }) to it.windDirection)
            }
            HomeCard.Precipitation -> Fall(of).let {
                val text = it.text(u)
                Period(date, name, if (it.snow) text else number(text), if (it.most < WET) Color.Transparent else if (it.snow) SNOW else rainBands.at(it.most).color)
            }
            HomeCard.Humidity -> of.map { it.humidity }.average().let { Period(date, name, "${it.roundToInt()}%", humidityBands.at(it).color) }
            HomeCard.Uv -> of.maxOf { it.uvIndex }.let { Period(date, name, "${it.roundToInt()}", uvBands(palette).at(it).color) }
            else -> of.maxOf { it.feelsLike }.let { Period(date, name, u.temp(it), WeatherPalette.temperature(it, palette)) }
        }
    }
}

/** The page for the next 24 hours, with the weather of this moment as its value, or for the day of [date], with that day's. */
private fun sheetData(card: HomeCard, bundle: WeatherBundle, now: Long, date: Long?, u: UnitFormatter, time: TimeFormat, fog: List<Band>, palette: ColorSet): SheetData? {
    val cur = bundle.current
    val ahead = hoursAhead(bundle, now)
    val hours = if (date == null) ahead.take(AHEAD_HOURS) else (bundle.hourly + bundle.later).filter { time.startOfMorning(it.time) == date }
    if (ahead.isEmpty() || hours.isEmpty()) return null
    val live = date == null
    val labels = stepLabels(hours.map { it.time }, time, 0.takeIf { live })
    fun chart(content: @Composable () -> Unit) = content.takeIf { hours.size >= 2 }
    fun number(text: String) = text.substringBefore(' ')
    fun unit(text: String) = text.substringAfter(' ')
    fun extremes(most: String, least: String, of: (HourPoint) -> Double, write: (Double) -> String) = listOf(
        most to hours.maxBy(of).let { "${write(of(it))} at ${time.hour(it.time)}" },
        least to hours.minBy(of).let { "${write(of(it))} at ${time.hour(it.time)}" },
    )
    return when (card) {
        HomeCard.Wind -> {
            val top = hours.maxBy { it.windSpeed }
            val gust = hours.maxBy { it.windGust }
            val speed = if (live) cur.windSpeed else top.windSpeed
            val direction = if (live) cur.windDirection else top.windDirection
            SheetData(
                "Wind, ${u.windUnit}", "${u.windValue(speed)} from ${UnitFormatter.direction(direction)}",
                "${windBands.at(speed).label}, with gusts up to ${u.windValue(if (live) cur.windGust else gust.windGust)}",
                extremes("Strongest", "Calmest", { it.windSpeed }) { "${u.windValue(it)}" } +
                    ("Strongest gust" to "${u.windValue(gust.windGust)} at ${time.hour(gust.time)}"),
                bands = windBands, level = speed, start = { "${u.windValue(it)}" }, arrows = direction,
                chart = chart { WindChart(hours.map { it.windSpeed }, hours.map { it.windGust }, hours.map { it.windDirection }, labels) { "${u.windValue(it)}" } },
            )
        }
        HomeCard.Precipitation -> {
            val fall = Fall(hours)
            val (snow, rain) = hours.partition { it.condition.isSnow }
            val snows = snow.any { it.precipitation >= WET }
            val rains = rain.any { it.precipitation >= WET }
            val likely = hours.maxBy { it.precipProbability }
            val heaviest = hours.maxBy { it.precipitation }
            // Rain and snow have their own units, so with snow each amount says which.
            fun told(text: String) = if (snows) text else number(text)
            SheetData(
                "Precipitation, ${unit(fall.text(u))}", number(fall.text(u)), rainNote(hours, time),
                listOfNotNull(
                    if (snows && rains) "Snow" to Fall(snow).text(u) else null,
                    if (snows && rains) "Rain" to Fall(rain).text(u) else null,
                    "Most likely" to "${likely.precipProbability}% at ${time.hour(likely.time)}",
                    if (heaviest.precipitation >= WET) "Heaviest hour" to "${told(heaviest.amount(u))} at ${time.hour(heaviest.time)}" else null,
                    if (live) "Right now" to told(if (cur.condition.isSnow) hours[0].amount(u) else u.precip(cur.precipitation)) else null,
                    forecastDays(bundle, now).firstOrNull()?.takeIf { live }?.let { (if (it.tonight) "Tonight" else "Today") to "${told(it.point.amount(u))} · ${it.point.precipProbability}%" },
                ),
                // All snow is white, so the scale is only for rain.
                bands = rainBands.takeIf { rains || !snows }, level = rain.maxOfOrNull { it.precipitation } ?: 0.0, start = { number(u.precip(it)).removeSuffix(".0") },
                chart = chart { RainChart(hours, labels, u) },
            )
        }
        HomeCard.Humidity -> {
            val value = if (live) cur.humidity.toDouble() else hours.map { it.humidity }.average()
            SheetData(
                "Humidity", "${value.roundToInt()}%", humidityBands.at(value).label + if (live) "" else " on average",
                (if (live) listOf("Dew point" to u.temp(cur.dewPoint)) else emptyList()) +
                    extremes("Highest", "Lowest", { it.humidity.toDouble() }) { "${it.roundToInt()}%" },
                bands = humidityBands, level = value, start = { "${it.roundToInt()}%" },
                chart = chart { HumidityChart(hours.map { it.humidity }, labels) },
            )
        }
        HomeCard.Uv -> {
            val top = hours.maxBy { it.uvIndex }
            val exposed = hours.filter { it.uvIndex >= 3 }
            val midnight = time.startOfDay(top.time)
            val sun = bundle.daily.firstOrNull { it.date == midnight }
            // The whole day of the next peak, from sunrise to sunset, as far as its hours are known.
            val day = (bundle.past + ahead + bundle.later).filter { sun != null && it.time + 3600 > sun.sunrise && it.time < sun.sunset }.distinctBy { it.time }.sortedBy { it.time }
            val value = if (live) cur.uvIndex else top.uvIndex
            SheetData(
                "UV index", "${value.roundToInt()}",
                when {
                    top.uvIndex < .5 -> if (live) "None for 24 hours" else "None all day"
                    live -> "${uvLabel(value)}, up to ${top.uvIndex.roundToInt()} at ${time.hour(top.time)}${if (midnight > now) " tomorrow" else ""}"
                    else -> "${uvLabel(value)}, highest at ${time.hour(top.time)}"
                },
                listOf("Sun protection" to if (exposed.isEmpty()) "Not needed" else "${time.hour(exposed.first().time)}–${time.hour(exposed.last().time + 3600)}"),
                bands = uvBands(palette), level = value, start = { "${it.roundToInt()}" },
                span = if (midnight > now) "Tomorrow" else "Today",
                chart = if (day.size < 2 || top.uvIndex < .5) null else chart {
                    UvChart(day.map { it.uvIndex }, day.map { time.hour(it.time) }, day.indexOfFirst { it.time == ahead[0].time }.takeIf { it >= 0 })
                },
            )
        }
        HomeCard.FeelsLike -> {
            val diff = u.tempValue(cur.feelsLike) - u.tempValue(cur.temperature)
            SheetData(
                "Feels like", u.temp(if (live) cur.feelsLike else hours.maxOf { it.feelsLike }),
                when {
                    !live -> "At its warmest. The dashed line is the real temperature"
                    diff == 0 -> "The same as the real temperature"
                    else -> "${abs(diff)}° ${if (diff < 0) "colder" else "warmer"} than the real ${u.temp(cur.temperature)}, the dashed line"
                },
                (if (live) listOf("Humidity and wind" to "${cur.humidity}% · ${u.wind(cur.windSpeed)}") else emptyList()) +
                    extremes("Warmest", "Coldest", { it.feelsLike }) { u.temp(it) },
                chart = chart { FeelsChart(hours.map { it.feelsLike }, hours.map { it.temperature }, labels) { u.temp(it) } },
            )
        }
        HomeCard.Pressure -> {
            val before = bundle.past.filter { it.time < ahead[0].time && it.pressure > 0 }
            val past = before.takeLast(PAST_STEPS * STEP_HOURS).let { it.takeLast(it.size / STEP_HOURS * STEP_HOURS) }
            val line = (past + hours.filter { it.pressure > 0 }).take(AHEAD_HOURS)
            val diff = before.lastOrNull { it.time <= now - 3 * 3600 }?.let { cur.pressure - it.pressure }
            val value = cur.pressure
            SheetData(
                "Pressure, ${unit(u.pressure(value))}", number(u.pressure(value)), pressureNote(hours, value, u),
                listOfNotNull(diff?.let { "Last 3 hours" to if (it >= 1) "Rising" else if (it <= -1) "Falling" else "Steady" }) +
                    extremes("Highest", "Lowest", { it.pressure }) { number(u.pressure(it)) },
                bands = pressureBands, level = value, start = { if (it > 0) number(u.pressure(it)) else "" },
                chart = if (line.size < 2) null else chart {
                    val first = past.size / STEP_HOURS
                    PressureChart(line.map { it.pressure }, first, stepLabels(line.map { it.time }, time, first)) { number(u.pressure(it)) }
                },
            )
        }
        HomeCard.Visibility -> {
            val value = cur.visibility
            SheetData(
                "Visibility, ${unit(u.visibility(value))}", number(u.visibility(value)), fog.at(value).label,
                extremes("Best", "Worst", { it.visibility }) { number(u.visibility(it)) },
                bands = fog, level = value, start = { if (it > 0) number(u.visibility(it)).removeSuffix(".0") else "0" },
                chart = chart { FogChart(hours.map { it.visibility }, labels) { number(u.visibility(it)).removeSuffix(".0") } },
            )
        }
        HomeCard.AirQuality -> {
            val air = bundle.air ?: return null
            val next = airHours(air, now, date, time)
            val aqi = (if (live) air.europeanAqi else next.maxOfOrNull { it.europeanAqi }) ?: return null
            val worst = next.maxByOrNull { it.europeanAqi }
            val at = worst?.let { time.hour(it.time) }
            SheetData(
                "Air quality", "$aqi",
                europeanAqiLabel(aqi) + if (!live) " at its worst, at $at" else if (worst != null && worst.europeanAqi > aqi) ", up to ${worst.europeanAqi} at $at" else "",
                emptyList(),
                bands = aqiBands(palette), level = aqi - .5, start = { "${it.roundToInt()}" },
                extra = {
                    fun worst(of: (AirHour) -> Double?) = next.mapNotNull(of).maxOrNull()
                    Pollutants(
                        if (live) listOf(air.pm25, air.pm10, air.ozone, air.no2)
                        else listOf(worst { it.pm25 }, worst { it.pm10 }, worst { it.ozone }, worst { it.no2 }),
                        if (live) "Pollutants" else "Pollutants at their worst",
                    )
                },
                chart = if (next.size < 2) null else chart {
                    val values = next.steps().map { step -> step.maxOf { it.europeanAqi } }
                    ValueBlocks(values.map { "$it" to aqiBands(palette).at(it - .5).color }, stepLabels(next.map { it.time }, time, 0.takeIf { live }))
                },
            )
        }
        HomeCard.Pollen -> {
            val air = bundle.air ?: return null
            if (air.pollen.isEmpty()) return null
            val next = airHours(air, now, date, time).filter { live || it.pollenLevel != null }
            val levels = next.mapNotNull { it.pollenLevel }
            val driver = POLLEN_TYPES.mapNotNull { t -> air.pollen[t.name]?.let { t to it } }.filter { (t, v) -> pollenLevel(t, v) > 0 }
                .maxByOrNull { (t, v) -> pollenLevel(t, v) * 1e6 + v / t.thresholds[1] }
            SheetData(
                "Pollen", POLLEN_LEVELS[if (live) topPollen(air.pollen) else levels.maxOrNull() ?: 0],
                if (live) driver?.let { (t, _) -> "Mostly ${t.name.lowercase()}" } else "At its highest", emptyList(),
                extra = if (live) ({ PollenBars(air.pollen, bundle.place.latitude >= 0) }) else null,
                chart = if (levels.size < 2 || levels.size < next.size) null else chart {
                    LevelsChart(levels.steps().map { it.max() }, (1..4).map { WeatherPalette.pollen(it, palette) }, stepLabels(next.map { it.time }, time, 0.takeIf { live }))
                },
            )
        }
        else -> null
    }
}

private fun airHours(air: AirQuality, now: Long, date: Long?, time: TimeFormat): List<AirHour> =
    if (date == null) airAhead(air, now).take(AHEAD_HOURS) else air.hourly.filter { time.startOfMorning(it.time) == date }

/** How much of the past the pressure shows, in steps. */
private const val PAST_STEPS = 3

private fun List<Pair<String, Double>>.bands(ramp: List<Color>) = mapIndexed { i, (label, from) -> Band(label, from, ramp[i]) }

private val pollutants = listOf(
    "PM2.5" to listOf(0, 10, 20, 25, 50, 75),
    "PM10" to listOf(0, 20, 40, 50, 100, 150),
    "Ozone" to listOf(0, 50, 100, 130, 240, 380),
    "NO₂" to listOf(0, 40, 90, 120, 230, 340),
)

/** The [values] of [pollutants], each with the colour of its level. */
@Composable
private fun Pollutants(values: List<Double?>, title: String) {
    val palette = LocalColorSet.current
    val c = Huecast.colors
    val known = pollutants.zip(values).filter { it.second != null }
    if (known.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(Tokens.Space.sm)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Tokens.Space.xs)) {
            SectionLabel(title, Modifier.alignByBaseline())
            // Not in the label: its capitals would turn micrograms into milligrams.
            Text("\u00b5g/m\u00b3", Modifier.alignByBaseline(), style = HuecastType.axis, color = c.textSecondary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Tokens.Space.sm)) {
            known.forEach { (pollutant, value) ->
                val (name, edges) = pollutant
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Tokens.Space.xxs)) {
                    Text(name, style = HuecastType.small, color = c.textSecondary, maxLines = 1)
                    Text("${value!!.roundToInt()}", style = HuecastType.label, color = c.text, maxLines = 1)
                    Tracks(listOf(aqiBands(palette)[edges.indexOfLast { value >= it }.coerceAtLeast(0)].color))
                }
            }
        }
    }
}

/** A track for each level, filled up to [level] in its colour. */
@Composable
private fun LevelTracks(colors: List<Color>, level: Int) {
    val quiet = Color(boardColors(Huecast.colors.surface).quiet)
    Tracks(colors.indices.map { if (it < level) colors[level - 1] else quiet })
}

@Composable
private fun PollenBars(pollen: Map<String, Double>, northern: Boolean) {
    val palette = LocalColorSet.current
    val c = Huecast.colors
    Column {
        POLLEN_TYPES.forEach { t ->
            val v = pollen[t.name] ?: return@forEach
            val level = pollenLevel(t, v)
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
            LevelTracks((1..4).map { WeatherPalette.pollen(it, palette) }, level)
        }
    }
}

internal fun aqiBands(set: ColorSet) = listOf("Good" to 0.0, "Fair" to 20.0, "Moderate" to 40.0, "Poor" to 60.0, "V. poor" to 80.0, "Extreme" to 100.0)
    .map { (label, from) -> Band(label, from, WeatherPalette.aqi(from.toInt() + 1, set)) }

internal val windBands = Tokens.Steps.wind.bands(Tokens.Ramp.wind)
internal val rainBands = Tokens.Steps.rain.bands(Tokens.Ramp.rain)
internal val humidityBands = listOf("Dry" to 0.0, "Comfortable" to 30.0, "Humid" to 60.0, "Very humid" to Summary.VERY_HUMID).bands(Tokens.Ramp.humidity)
internal fun uvBands(set: ColorSet) = listOf("Low" to 0.0, "Moderate" to 3.0, "High" to 6.0, "Very high" to 8.0, "Extreme" to 11.0)
    .map { (label, from) -> Band(label, from, WeatherPalette.uv(from, set)) }
// Pressure has three bands; the darkest step of the ramp is left out, as it is faint on a dark card.
internal val pressureBands = listOf("Low" to 0.0, "Normal" to 1005.0, "High" to 1022.0).bands(Tokens.Ramp.air.drop(1))
