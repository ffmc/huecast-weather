package app.huecast.ui.components

import app.huecast.domain.StripHour
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.huecast.R
import app.huecast.domain.DayPoint
import app.huecast.domain.HourPoint
import app.huecast.domain.TempStrip
import app.huecast.domain.UnitFormatter
import app.huecast.domain.WeatherBundle
import app.huecast.domain.forecastDays
import app.huecast.domain.tempStrip
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens

/** Five- or ten-day forecast: a temperature strip for each day. Touching a day shows its hours and details. */
@Composable
fun DailyCard(bundle: WeatherBundle, now: Long, tenDays: Boolean, onTenDays: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val f = LocalFormats.current
    val time = f.time(bundle)
    val forecast = remember(bundle, now / 3600) { forecastDays(bundle, now) }.take(if (tenDays) 10 else 5)
    val days = forecast.map { it.point }
    if (days.isEmpty()) return
    var expanded by rememberSaveable(bundle.place.id) { mutableIntStateOf(-1) }
    var line by rememberSaveable { mutableStateOf(false) }
    val labels = forecast.map { if (it.tonight) "Tonight" else time.relativeDay(it.point.date + 12 * 3600, now) }
    val under = forecast.map { if (it.tonight) "to ${time.hour(it.point.date)}" else "${time.dayOfMonth(it.point.date)}" }
    val cells = days.mapIndexed { i, day -> dayCell(day, forecast[i].strip, labels[i], f.units, strong = i == 0, night = forecast[i].tonight) }
    val columns = dayColumns(days, labels, under, cells)
    val strips = remember(forecast) { forecast.map { tempStrip(it.point.date, it.strip) } }
    val hasStrips = strips.any { !it.empty }
    HuecastCard(modifier, padding = 0.dp) {
        Row(
            Modifier.fillMaxWidth().padding(start = Tokens.Space.lg, end = Tokens.Space.md, top = Tokens.Space.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel("Next ${days.size} days", Modifier.weight(1f))
            IconSegmented(
                listOf(R.drawable.ic_view_list to "Show as list", R.drawable.ic_view_line to "Show as lines"),
                selected = if (line) 1 else 0, onSelect = { line = it == 1 },
            )
        }
        val left: (Int) -> List<HourPoint> = { i -> forecast[i].hours.filter { it.time + 3600 > now } }
        val open: @Composable (Int, Boolean) -> Unit = { i, panel ->
            if (left(i).size > 1) DayHours(hourCells(left(i), bundle.current, now, f.units, time), if (panel) 0.dp else Tokens.Space.lg)
            DayDetails(Modifier.padding(horizontal = if (panel) 0.dp else 18.dp).padding(top = Tokens.Space.xs, bottom = if (panel) 0.dp else Tokens.Space.lg), days[i], f.units, time.clock(days[i].sunrise), time.clock(days[i].sunset))
        }
        if (line) {
            val day = expanded.takeIf { it in days.indices }
            DayLines(cells, rememberScrollState(), day) { expanded = if (expanded == it) -1 else it }
            if (day != null) Box(Modifier.padding(horizontal = Tokens.Space.lg).padding(bottom = Tokens.Space.lg)) {
                val name = when {
                    forecast[day].tonight -> "${labels[day]} ${under[day]}"
                    now >= days[day].date -> labels[day]
                    else -> "${time.weekday(days[day].date + 12 * 3600, short = false)} ${under[day]}"
                }
                HoursPanel(name, whole = left(day).size <= 1, first = day == 0, last = day == days.lastIndex) { key(day) { open(day, true) } }
            }
        }
        else StripRow(columns, Modifier.padding(horizontal = 18.dp).padding(top = Tokens.Space.xs).offset(y = Tokens.Space.sm)) {
            BoxWithConstraints(it) { if (hasStrips && maxWidth >= Tokens.Size.iconSm * 4) DayPartIcons(Modifier.fillMaxWidth()) }
        }
        if (!line) days.forEachIndexed { i, day ->
            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = Huecast.colors.border)
            DayRow(
                day = day,
                label = labels[i],
                columns = columns,
                under = under[i],
                strip = strips[i],
                cell = cells[i],
                hours = forecast[i].strip,
                now = ((now - day.date) / 86_400f).takeIf { it in 0f..1f },
                expanded = expanded == i,
                onClick = { expanded = if (expanded == i) -1 else i },
            )
            AnimatedVisibility(
                expanded == i,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column { open(i, false) }
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = Huecast.colors.border)
        Text(
            if (tenDays) "Show 5 days" else "Show 10 days",
            style = MaterialTheme.typography.labelLarge,
            color = Huecast.colors.text,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clickable { onTenDays(!tenDays) }.padding(vertical = 14.dp),
        )
    }
}

/** Column widths that hold the widest text of the days shown, so the strip gets the rest. */
private class DayColumns(val day: Dp, val icon: Dp, val low: Dp, val high: Dp)

private val MIN_STRIP = 32.dp
private val CHEVRON = 12.dp

/** Leaves the space of every column but the strip's empty, so [content] lines up with the strips below it. */
@Composable
private fun StripRow(columns: DayColumns, modifier: Modifier = Modifier, content: @Composable (Modifier) -> Unit) {
    Row(modifier.fillMaxWidth()) {
        Spacer(Modifier.width(columns.day + columns.icon + columns.low + Tokens.Space.sm))
        content(Modifier.weight(1f))
        Spacer(Modifier.width(Tokens.Space.sm + columns.high + CHEVRON + Tokens.Space.xs))
    }
}

@Composable
private fun dayColumns(days: List<DayPoint>, labels: List<String>, under: List<String>, cells: List<Cell>): DayColumns {
    val units = LocalFormats.current.units
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val main = MaterialTheme.typography.bodyLarge
    fun widest(texts: List<String>, style: TextStyle) = with(density) { texts.maxOf { measurer.measure(it, style, softWrap = false).size.width }.toDp() + 1.dp }
    val axis = dp(HuecastType.small)
    return DayColumns(
        day = maxOf(widest(labels, main), widest(under, MaterialTheme.typography.bodySmall)) + Tokens.Space.sm,
        // Thunder and snow have their icon before the chance.
        icon = widest(listOf("100%"), HuecastType.smallStrong) + Tokens.Space.sm +
            if (cells.any { it.sky == Sky.Storm || it.wet && it.snow }) boltWidth(axis).dp else 0.dp,
        low = widest(days.map { units.temp(it.tempMin) }, main) + Tokens.Space.sm,
        high = widest(days.map { units.temp(it.tempMax) }, main),
    )
}

@Composable
private fun DayRow(
    day: DayPoint,
    label: String,
    columns: DayColumns,
    under: String,
    strip: TempStrip,
    cell: Cell,
    hours: List<StripHour>,
    now: Float?,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val c = Huecast.colors
    val units = LocalFormats.current.units
    val chevron by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = Tokens.Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(columns.day)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = c.text, maxLines = 1)
            Text(under, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1)
        }
        val axis = dp(HuecastType.small)
        // Strong wind has its arrows below the block, which gets lower to make room.
        val windy = cell.step >= STRONG
        val block = if (windy) textRow(axis) else blockRow(axis)
        val high = if (windy) block + Tokens.Space.xxs.value + textRow(axis) else block
        val colors = boardColors(c.surface)
        BlockCanvas(
            Modifier.width(columns.icon).height(high.dp).semantics { contentDescription = "${day.condition.label}, ${day.precipProbability}% chance of ${if (day.snow) "snow" else "rain"}" + if (windy) ", strong wind, ${cell.speed}" else "" },
            colors, axis,
        ) { w ->
            weatherBlock(cell, 0f, 0f, w, block)
            if (windy) wind(cell.step, cell.direction, 0f, high - textRow(axis), w, textRow(axis))
        }
        val low = units.temp(day.tempMin)
        Text(
            low,
            style = MaterialTheme.typography.bodyLarge,
            color = Color(colors.temperatureText(day.tempMin)),
            modifier = Modifier.width(columns.low).semantics { contentDescription = "Low $low" },
            textAlign = TextAlign.End,
            maxLines = 1,
        )
        BoxWithConstraints(Modifier.weight(1f).padding(horizontal = Tokens.Space.sm)) {
            if (maxWidth >= MIN_STRIP && !strip.empty) TemperatureStrip(strip, now, Modifier.fillMaxWidth()) { run ->
                val wet = hours.filter { ((it.time - day.date) / 3600).toInt() in run }
                Color(if (wet.all { it.snow }) colors.snowEdge else colors.rain(wet.maxOf { it.precipitation }))
            }
        }
        val warmest = units.temp(day.tempMax)
        Text(
            warmest,
            style = MaterialTheme.typography.bodyLarge,
            color = Color(colors.temperatureText(day.tempMax)),
            modifier = Modifier.width(columns.high).semantics { contentDescription = "High $warmest" },
            textAlign = TextAlign.End,
            maxLines = 1,
        )
        Spacer(Modifier.width(Tokens.Space.xs))
        Canvas(Modifier.size(CHEVRON).graphicsLayer { rotationZ = chevron }) {
            val w = size.width
            val stroke = 1.6.dp.toPx()
            drawLine(c.textSecondary, Offset(w * 0.15f, w * 0.35f), Offset(w * 0.5f, w * 0.7f), stroke)
            drawLine(c.textSecondary, Offset(w * 0.5f, w * 0.7f), Offset(w * 0.85f, w * 0.35f), stroke)
        }
    }
}

@Composable
private fun DayDetails(modifier: Modifier, day: DayPoint, units: UnitFormatter, sunrise: String, sunset: String) {
    val c = Huecast.colors
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        listOf(
            (if (day.snow) "Snow" else "Rain") to day.amount(units),
            (if (onlyGusts(day.windMax, day.gustMax)) "Gusts" else "Wind") to "${units.wind(shownWind(day.windMax, day.gustMax))} ${UnitFormatter.direction(day.windDirection)}",
            "UV" to "${day.uvMax.toInt()}",
            "Sun" to "$sunrise–$sunset",
        ).forEach { (name, value) ->
            Column(Modifier.padding(end = Tokens.Space.sm)) {
                Text(name, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1)
                Text(value, style = MaterialTheme.typography.bodySmall, color = c.text, maxLines = 1)
            }
        }
    }
}

private val DAY_CHART = 132.dp
private val HOUR_CHART = 96.dp

/** Called with true while a finger is on a sideways-scrolling chart, so the home pager does not also take the swipe. */
val LocalPagerLock = androidx.compose.runtime.compositionLocalOf<(Boolean) -> Unit> { {} }

/** The days as columns, with a curve for the highs and one for the lows, or as tabs while one is [open]. The names keep their place. */
@Composable
private fun DayLines(cells: List<Cell>, state: ScrollState, open: Int?, onClick: (Int) -> Unit) =
    ForecastColumns(
        cells, DAY_CHART, if (open == null) Modifier.padding(top = Tokens.Space.sm, bottom = Tokens.Space.lg) else Modifier,
        locksPager(), state = state, selected = open, onClick = onClick,
    )

/** The hours of one day as columns. */
@Composable
private fun DayHours(cells: List<Cell>, side: Dp) =
    ForecastColumns(cells, HOUR_CHART, Modifier.padding(top = Tokens.Space.xs, bottom = Tokens.Space.sm), locksPager(), side)

@Composable
private fun locksPager(): Modifier {
    val lock = LocalPagerLock.current
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { lock(false) } }
    return Modifier.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            lock(true)
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
            } while (event.changes.any { it.pressed })
            lock(false)
        }
    }
}
