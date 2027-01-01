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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import app.huecast.domain.TempStrip
import app.huecast.domain.UnitFormatter
import app.huecast.domain.WeatherBundle
import app.huecast.domain.tempStrip
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens

/** Five- or ten-day forecast: a temperature strip for each day, with tap-to-expand details. */
@Composable
fun DailyCard(bundle: WeatherBundle, now: Long, tenDays: Boolean, onTenDays: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val f = LocalFormats.current
    val time = f.time(bundle)
    val days = bundle.daily.take(if (tenDays) 10 else 5)
    if (days.isEmpty()) return
    var expanded by rememberSaveable(bundle.place.id) { mutableIntStateOf(-1) }
    var line by rememberSaveable { mutableStateOf(false) }
    val labels = days.map { time.relativeDay(it.date + 12 * 3600, now) }
    val cells = days.mapIndexed { i, day -> dayCell(day, bundle.stripHours, labels[i], f.units, strong = i == 0) }
    val columns = dayColumns(days, labels, cells)
    val strips = remember(bundle.stripHours, days) { days.map { tempStrip(it.date, bundle.stripHours) } }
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
        if (line) DayLines(cells)
        else StripRow(columns, Modifier.padding(horizontal = 18.dp).padding(top = Tokens.Space.xs).offset(y = Tokens.Space.sm)) {
            BoxWithConstraints(it) { if (hasStrips && maxWidth >= Tokens.Size.iconSm * 4) DayPartIcons(Modifier.fillMaxWidth()) }
        }
        if (!line) days.forEachIndexed { i, day ->
            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = Huecast.colors.border)
            DayRow(
                day = day,
                label = labels[i],
                columns = columns,
                dayNumber = time.dayOfMonth(day.date + 12 * 3600),
                strip = strips[i],
                cell = cells[i],
                hours = bundle.stripHours,
                now = ((now - day.date) / 86_400f).takeIf { it in 0f..1f },
                expanded = expanded == i,
                onClick = { expanded = if (expanded == i) -1 else i },
            )
            AnimatedVisibility(
                expanded == i,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                DayDetails(day, f.units, time.clock(day.sunrise), time.clock(day.sunset))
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
private fun dayColumns(days: List<DayPoint>, labels: List<String>, cells: List<Cell>): DayColumns {
    val units = LocalFormats.current.units
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val main = MaterialTheme.typography.bodyLarge
    fun widest(texts: List<String>, style: TextStyle) = with(density) { texts.maxOf { measurer.measure(it, style, softWrap = false).size.width }.toDp() + 1.dp }
    val axis = dp(HuecastType.small)
    return DayColumns(
        day = widest(labels, main) + Tokens.Space.sm,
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
    dayNumber: Int,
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
            Text("$dayNumber", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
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
                val under = hours.filter { ((it.time - day.date) / 3600).toInt() in run && it.time >= day.date }
                Color(if (under.all { it.snow }) colors.snowEdge else colors.rain(under.maxOf { it.precipitation }))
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
private fun DayDetails(day: DayPoint, units: UnitFormatter, sunrise: String, sunset: String) {
    val c = Huecast.colors
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .padding(top = Tokens.Space.xs, bottom = Tokens.Space.lg),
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

/** Called with true while a finger is on a sideways-scrolling chart, so the home pager does not also take the swipe. */
val LocalPagerLock = androidx.compose.runtime.compositionLocalOf<(Boolean) -> Unit> { {} }

/** The days as columns, with a curve for the highs and one for the lows. */
@Composable
private fun DayLines(cells: List<Cell>) {
    val lock = LocalPagerLock.current
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { lock(false) } }
    ForecastColumns(
        cells, DAY_CHART,
        Modifier.padding(top = Tokens.Space.sm, bottom = Tokens.Space.lg),
        scrolling = Modifier
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    lock(true)
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                    lock(false)
                }
            },
    )
}
