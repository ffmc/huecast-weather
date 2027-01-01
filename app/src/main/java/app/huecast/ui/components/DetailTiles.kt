package app.huecast.ui.components

import app.huecast.domain.Fall
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import app.huecast.domain.HomeCard
import app.huecast.domain.POLLEN_LEVELS
import app.huecast.domain.POLLEN_TYPES
import app.huecast.domain.pollenLevel
import app.huecast.domain.MoonPhase
import app.huecast.domain.WeatherBundle
import app.huecast.domain.Astro
import app.huecast.domain.europeanAqiLabel
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import app.huecast.domain.AHEAD_HOURS
import app.huecast.domain.HourPoint
import app.huecast.domain.changeNote
import app.huecast.domain.pressureNote
import app.huecast.domain.rainNote
import app.huecast.domain.steps
import app.huecast.domain.topPollen
import app.huecast.ui.theme.LocalColorSet
import app.huecast.ui.theme.WeatherPalette

fun hasTile(card: HomeCard, bundle: WeatherBundle): Boolean = when (card) {
    HomeCard.Pollen -> bundle.air?.pollen?.isNotEmpty() == true
    HomeCard.Sun -> (bundle.daily.firstOrNull()?.sunrise ?: 0) > 0
    else -> true
}

/** The next 24 hours as tracks, [colors] being a colour for each step, or null for none. */
private class Ahead(val colors: List<Color?>, val labels: List<String>?)

@Composable
fun DetailTile(card: HomeCard, bundle: WeatherBundle, now: Long, modifier: Modifier = Modifier) {
    val f = LocalFormats.current
    val u = f.units
    val time = f.time(bundle)
    val cur = bundle.current
    val palette = LocalColorSet.current
    val colors = boardColors(Huecast.colors.surface)
    val hours = remember(bundle, now / 60) { hoursAhead(bundle, now) }
    val times = hours.map { it.time }
    val labels = stepLabels(times, time)
    fun ahead(color: (List<HourPoint>) -> Color?) = Ahead(hours.steps().map(color), labels)
    /** A measure with levels: its tracks, its level now and when that changes. */
    @Composable
    fun LevelTile(title: String, value: String, unit: String?, bands: List<Band>, now: Double, of: (HourPoint) -> Double, pick: (List<Double>) -> Double) = Tile(
        title, value, unit, bands.at(now).label, ahead { step -> bands.at(pick(step.map(of))).color },
        changeNote(hours.map { bands.at(of(it)).label }, times, time), modifier,
    )
    when (card) {
        HomeCard.Wind -> Tile(
            "Wind", "${u.windValue(cur.windSpeed)}", u.windUnit, windBands.at(cur.windSpeed).label,
            ahead { step -> windColor(step.maxOf { it.windSpeed }, step.maxOf { it.windGust }) },
            "Gusts up to ${u.wind(maxOf(cur.windGust, hours.take(AHEAD_HOURS).maxOfOrNull { it.windGust } ?: 0.0))}", modifier,
        )
        HomeCard.Humidity -> LevelTile("Humidity", "${cur.humidity}%", null, humidityBands, cur.humidity.toDouble(), { it.humidity.toDouble() }) { it.average() }
        HomeCard.Visibility -> u.visibility(cur.visibility).split(' ').let { (value, unit) ->
            LevelTile("Visibility", value, unit, visibilityBands(), cur.visibility, { it.visibility }) { it.min() }
        }
        HomeCard.Uv -> {
            val peak = hours.take(AHEAD_HOURS).maxByOrNull { it.uvIndex }
            val highest = peak?.uvIndex?.roundToInt() ?: 0
            Tile(
                "UV index", "${cur.uvIndex.roundToInt()}", null, uvBands(palette).at(cur.uvIndex).label,
                ahead { step -> step.maxOf { it.uvIndex }.takeIf { it >= .5 }?.let { uvBands(palette).at(it).color } },
                when {
                    peak == null -> ""
                    highest == 0 -> "None for 24 hours"
                    peak === hours[0] -> "At its highest now"
                    else -> "Up to $highest at ${time.hour(peak.time)}"
                },
                modifier,
            )
        }
        HomeCard.AirQuality -> {
            val air = bundle.air
            val aqi = air?.europeanAqi
            if (air == null || aqi == null) Tile("Air quality", "—", null, null, Ahead(emptyList(), null), "Not available here", modifier)
            else {
                val next = airAhead(air, now).take(AHEAD_HOURS)
                Tile(
                    "Air quality", "$aqi", null, europeanAqiLabel(aqi),
                    Ahead(next.steps().map { step -> WeatherPalette.aqi(step.maxOf { it.europeanAqi }, palette) }, stepLabels(next.map { it.time }, time)),
                    changeNote(next.map { europeanAqiLabel(it.europeanAqi) }, next.map { it.time }, time), modifier,
                )
            }
        }
        HomeCard.Pollen -> bundle.air?.let { air ->
            val level = topPollen(air.pollen)
            val types = POLLEN_TYPES.mapNotNull { t -> air.pollen[t.name]?.let { t to it } }.filter { (t, v) -> pollenLevel(t, v) > 0 }
                .sortedByDescending { (t, v) -> pollenLevel(t, v) * 1e6 + v / t.thresholds[1] }
            val next = airAhead(air, now)
            val levels = next.mapNotNull { it.pollenLevel }
            val known = levels.size == next.size && levels.isNotEmpty()
            Tile(
                "Pollen", POLLEN_LEVELS[level], null, types.firstOrNull()?.first?.name,
                if (known) Ahead(levels.steps().map { step -> step.max().takeIf { it > 0 }?.let { WeatherPalette.pollen(it, palette) } }, stepLabels(next.map { it.time }, time))
                else Ahead(List(4) { if (it < level) WeatherPalette.pollen(level, palette) else null }, null),
                if (known) changeNote(levels.map { POLLEN_LEVELS[it] }, next.map { it.time }, time)
                else types.take(2).joinToString(" · ") { (t, v) -> "${t.name} ${v.roundToInt()}" }.ifEmpty { "No pollen detected" },
                modifier,
            )
        }
        HomeCard.FeelsLike -> {
            val diff = u.tempValue(cur.feelsLike) - u.tempValue(cur.temperature)
            val next = hours.take(AHEAD_HOURS)
            val coldest = next.minByOrNull { it.feelsLike }
            val warmest = next.maxByOrNull { it.feelsLike }
            // On a mild or hot day the heat is what matters, on a cool one the cold.
            val (name, far) = if (cur.feelsLike >= 20) "Warmest" to warmest else "Coldest" to coldest
            Tile(
                "Feels like", u.temp(cur.feelsLike), null, if (diff == 0) null else "${abs(diff)}° ${if (diff < 0) "colder" else "warmer"}",
                ahead { step -> WeatherPalette.temperature(step.map { it.feelsLike }.average(), palette) },
                when {
                    far == null -> ""
                    far === hours[0] -> "$name now"
                    else -> "$name at ${time.hour(far.time)}, ${u.temp(far.feelsLike)}"
                },
                modifier, color = Color(colors.temperatureText(cur.feelsLike, large = true)),
            )
        }
        HomeCard.Precipitation -> {
            val next = hours.take(AHEAD_HOURS)
            val fall = Fall(next)
            val (value, unit) = fall.text(u).split(' ')
            Tile(
                "Precipitation", value, unit, if (fall.most < WET) null else if (fall.snow) fall.word else rainBands.at(fall.most).label,
                ahead { step -> Fall(step).takeIf { it.most >= WET }?.let { Color(colors.falling(it.most, it.snow)) } },
                rainNote(hours, time), modifier,
            )
        }
        HomeCard.Pressure -> {
            val (value, unit) = u.pressure(cur.pressure).split(' ')
            Tile(
                "Pressure", value, unit, pressureBands.at(cur.pressure).label,
                ahead { step -> pressureBands.at(step.map { it.pressure }.average()).color },
                pressureNote(hours, cur.pressure, u), modifier,
            )
        }
        HomeCard.Sun -> SunCard(bundle, now)
        HomeCard.Moon -> MoonCard(bundle, now)
        else -> {}
    }
}

/** Room for one line of note, and for more where the cards are narrow for the phone's font size. */
private val tileHeight: Dp
    @Composable get() {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        // Above 150% there is one card to a row.
        val width = LocalConfiguration.current.screenWidthDp * (if (scale > 1.5f) 2 else 1) / scale
        val lines = if (width >= 400) 1 else if (width >= 300) 2 else 3
        return Tokens.Space.lg * 2 + (98.dp + 16.dp * lines) * scale
    }

/** The value now with the [word] for it, the next 24 hours as tracks and a [note] on what changes. */
@Composable
private fun Tile(
    title: String,
    value: String,
    unit: String?,
    word: String?,
    ahead: Ahead,
    note: String,
    modifier: Modifier = Modifier,
    color: Color = Huecast.colors.text,
) {
    val c = Huecast.colors
    val quiet = Color(boardColors(c.surface).quiet)
    val measurer = rememberTextMeasurer()
    // "Moderate" and "Very high" need a smaller size to fit.
    val style = if (value.length > 4 && value[0].isLetter()) HuecastType.title else HuecastType.value
    HuecastCard(modifier.height(tileHeight), padding = Tokens.Space.lg) {
        SectionLabel(title)
        Spacer(Modifier.height(Tokens.Space.sm))
        BoxWithConstraints(Modifier.fillMaxSize()) {
            fun width(text: String?, style: TextStyle) = if (text == null) 0 else measurer.measure(text, style, softWrap = false).size.width
            val taken = width(value, style) + width(unit, HuecastType.small) + width(word, HuecastType.smallStrong)
            val beside = taken + with(LocalDensity.current) { (Tokens.Space.xs * 3).roundToPx() } <= constraints.maxWidth
            Column {
                Row(Modifier.fillMaxWidth()) {
                    Text(value, Modifier.alignByBaseline(), style = style, color = color, maxLines = 1)
                    if (unit != null) Text(unit, Modifier.alignByBaseline().padding(start = Tokens.Space.xs), style = HuecastType.small, color = c.textSecondary, maxLines = 1)
                    if (word != null && beside) {
                        Spacer(Modifier.weight(1f))
                        Text(word, Modifier.alignByBaseline(), style = HuecastType.smallStrong, color = c.text, maxLines = 1)
                    }
                }
                Spacer(Modifier.height(Tokens.Space.sm))
                if (ahead.colors.isNotEmpty()) Tracks(ahead.colors.map { it ?: quiet })
                Spacer(Modifier.height(Tokens.Space.xs))
                if (ahead.labels?.isNotEmpty() == true) StepTexts(ahead.labels, HuecastType.axis, c.textSecondary, 0)
                // The note stands at the bottom, and a second line goes up.
                Spacer(Modifier.weight(1f))
                Text(if (word == null || beside) note else "$word · ${note.replaceFirstChar { it.lowercase() }}", style = HuecastType.small, color = c.text)
            }
        }
    }
}

@Composable
private fun SunCard(bundle: WeatherBundle, now: Long) {
    val c = Huecast.colors
    val time = LocalFormats.current.time(bundle)
    val today = bundle.daily.first()
    val tomorrow = bundle.daily.getOrNull(1)
    val rise = today.sunrise
    val set = today.sunset
    val progress = ((now - rise).toFloat() / (set - rise)).coerceIn(0f, 1f)
    val daylight = (set - rise) / 60
    HuecastCard(Modifier.fillMaxWidth(), padding = Tokens.Space.lg) {
        SectionLabel("Sun")
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(110.dp)) {
            Canvas(Modifier.fillMaxWidth().height(110.dp)) {
                val baseY = size.height - 8.dp.toPx()
                val w = size.width
                val rx = w * 0.42f
                val ry = baseY - 14.dp.toPx()
                val cx = w / 2
                baseline(baseY, c.border)
                val track = Path().apply {
                    for (i in 0..60) {
                        val a = PI * (1 - i / 60.0)
                        val p = Offset(cx + (cos(a) * rx).toFloat(), baseY - (sin(a) * ry).toFloat())
                        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                    }
                }
                drawPath(track, c.textSecondary, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 6.dp.toPx()))))
                val done = Path().apply {
                    val steps = (60 * progress).toInt().coerceAtLeast(1)
                    for (i in 0..steps) {
                        val a = PI * (1 - progress * i / steps)
                        val p = Offset(cx + (cos(a) * rx).toFloat(), baseY - (sin(a) * ry).toFloat())
                        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                    }
                }
                drawPath(done, c.sun, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                val a = PI * (1 - progress)
                val sun = Offset(cx + (cos(a) * rx).toFloat(), baseY - (sin(a) * ry).toFloat())
                val up = now in rise..set
                drawCircle(c.surface, 11.dp.toPx(), sun)
                drawCircle(if (up) c.sun else c.textSecondary, 7.dp.toPx(), sun)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            LabeledValue("Sunrise", time.clock(rise), Modifier.weight(1f))
            LabeledValue("Daylight", "${daylight / 60}h ${daylight % 60}m", Modifier.weight(1f), Alignment.CenterHorizontally)
            LabeledValue("Sunset", time.clock(set), Modifier.weight(1f), Alignment.End)
        }
        if (tomorrow != null) {
            val delta = ((tomorrow.sunset - tomorrow.sunrise) - (set - rise)) / 60
            Spacer(Modifier.height(10.dp))
            val untilText = when {
                now < rise -> "Sunrise in ${(rise - now) / 3600}h ${(rise - now) % 3600 / 60}m"
                now < set -> "Sunset in ${(set - now) / 3600}h ${(set - now) % 3600 / 60}m"
                else -> tomorrow.sunrise.takeIf { it > now }?.let { "Sunrise in ${(it - now) / 3600}h ${(it - now) % 3600 / 60}m" }
            }
            untilText?.let { Text(it, style = HuecastType.body, color = c.text) }
            Text(
                when {
                    delta > 0 -> "Tomorrow will be $delta min longer."
                    delta < 0 -> "Tomorrow will be ${abs(delta)} min shorter."
                    else -> "Tomorrow will be about the same length."
                },
                style = HuecastType.small,
                color = c.textSecondary,
            )
        }
    }
}

@Composable
private fun LabeledValue(label: String, value: String, modifier: Modifier, align: Alignment.Horizontal = Alignment.Start) {
    val c = Huecast.colors
    Column(modifier, horizontalAlignment = align) {
        Text(label.uppercase(), style = HuecastType.section, color = c.textSecondary)
        Spacer(Modifier.height(2.dp))
        Text(value, style = HuecastType.heading, color = c.text)
    }
}

@Composable
private fun MoonCard(bundle: WeatherBundle, now: Long) {
    val c = Huecast.colors
    val time = LocalFormats.current.time(bundle)
    val moon = MoonPhase.at(now)
    val next = remember(now / 600, bundle.place.id) {
        val start = Astro.dayStart(now, bundle.utcOffsetSeconds)
        val lat = bundle.place.latitude
        val lon = bundle.place.longitude
        val events = listOf(start, start + 86400).flatMap {
            val t = Astro.moonTimes(it, lat, lon)
            listOfNotNull(t.rise?.let { r -> "Moonrise" to r }, t.set?.let { s -> "Moonset" to s })
        }
        events.filter { it.second > now }.minByOrNull { it.second }
    }
    HuecastCard(Modifier.fillMaxWidth(), padding = Tokens.Space.lg) {
        SectionLabel("Moon")
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(64.dp)) { drawMoon(moon, c.moonShade, c.moonLit) }
            Spacer(Modifier.width(18.dp))
            Column {
                Text(moon.name, style = HuecastType.title, color = c.text)
                Spacer(Modifier.height(2.dp))
                Text(
                    "${(moon.illumination * 100).roundToInt()}% illuminated · ${if (moon.waxing) "waxing" else "waning"}",
                    style = HuecastType.small,
                    color = c.textSecondary,
                )
                next?.let {
                    Spacer(Modifier.height(2.dp))
                    Text("${it.first} ${time.clock(it.second)}", style = HuecastType.small, color = c.textSecondary)
                }
            }
        }
    }
}

/** Draws the moon disc with its lit portion; the terminator is a half-ellipse. */
fun DrawScope.drawMoon(moon: MoonPhase, dark: Color, lit: Color) {
    val r = size.minDimension / 2
    val center = Offset(size.width / 2, size.height / 2)
    drawCircle(dark, r, center)
    val f = moon.fraction
    val k = cos(2 * PI * f).toFloat() // 1 at new, -1 at full
    val rx = abs(k) * r
    val path = Path().apply {
        // Lit limb: right half when waxing, left half when waning.
        val rect = Rect(center.x - r, center.y - r, center.x + r, center.y + r)
        val ellipse = Rect(center.x - rx, center.y - r, center.x + rx, center.y + r)
        if (moon.waxing) {
            arcTo(rect, -90f, 180f, true)
            // Back up along the terminator: bulges left past centre when gibbous (k < 0).
            arcTo(ellipse, 90f, if (k < 0) 180f else -180f, false)
        } else {
            arcTo(rect, 90f, 180f, true)
            arcTo(ellipse, -90f, if (k < 0) 180f else -180f, false)
        }
        close()
    }
    drawPath(path, lit)
}
