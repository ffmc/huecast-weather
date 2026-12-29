package app.huecast.ui.components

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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.huecast.R
import app.huecast.domain.DayPoint
import app.huecast.domain.TempStrip
import app.huecast.domain.UnitFormatter
import app.huecast.domain.WeatherBundle
import app.huecast.domain.lineYs
import app.huecast.domain.tempStrip
import app.huecast.ui.icons.WeatherIcon
import app.huecast.ui.theme.LocalTempPalette
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens
import app.huecast.ui.theme.WeatherPalette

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
    val columns = dayColumns(days, labels)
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
        if (line) DayLines(days, bundle.current.temperature, now, time)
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

private fun chance(day: DayPoint) = if (day.precipProbability >= 10) "${day.precipProbability}%" else ""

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
private fun dayColumns(days: List<DayPoint>, labels: List<String>): DayColumns {
    val units = LocalFormats.current.units
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val main = MaterialTheme.typography.bodyLarge
    fun widest(texts: List<String>, style: TextStyle) = with(density) { texts.maxOf { measurer.measure(it, style, softWrap = false).size.width }.toDp() + 1.dp }
    return DayColumns(
        day = widest(labels, main) + Tokens.Space.xs,
        icon = maxOf(Tokens.Size.weatherIconLg, widest(days.map(::chance), MaterialTheme.typography.labelMedium)),
        low = widest(days.map { units.temp(it.tempMin) }, main) + Tokens.Space.xs,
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
        val chanceStyle = MaterialTheme.typography.labelMedium
        val chanceHeight = with(LocalDensity.current) { chanceStyle.lineHeight.toDp() }
        Column(
            Modifier.width(columns.icon).heightIn(min = Tokens.Size.weatherIconLg + chanceHeight),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            WeatherIcon(day.condition, isDay = true, modifier = Modifier.size(Tokens.Size.weatherIconLg), animated = false)
            if (chance(day).isNotEmpty()) Text(chance(day), style = chanceStyle, color = c.rain, maxLines = 1)
        }
        val low = units.temp(day.tempMin)
        Text(
            low,
            style = MaterialTheme.typography.bodyLarge,
            color = c.textSecondary,
            modifier = Modifier.width(columns.low).semantics { contentDescription = "Low $low" },
            textAlign = TextAlign.End,
            maxLines = 1,
        )
        BoxWithConstraints(Modifier.weight(1f).padding(horizontal = Tokens.Space.sm)) {
            if (maxWidth >= MIN_STRIP && !strip.empty) TemperatureStrip(strip, now, Modifier.fillMaxWidth())
        }
        val high = units.temp(day.tempMax)
        Text(
            high,
            style = MaterialTheme.typography.bodyLarge,
            color = c.text,
            modifier = Modifier.width(columns.high).semantics { contentDescription = "High $high" },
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
            R.drawable.ic_precip to units.precip(day.precipSum),
            R.drawable.ic_wind to "${units.wind(day.windMax)} ${UnitFormatter.direction(day.windDirection)}",
            R.drawable.ic_uv to "${day.uvMax.toInt()}",
            R.drawable.ic_sunrise to "$sunrise–$sunset",
        ).forEach { (icon, v) ->
            Row(Modifier.padding(end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(icon), contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(v, style = MaterialTheme.typography.bodySmall, color = c.text, maxLines = 1)
            }
        }
    }
}

private val DAY_COLUMN = 84.dp
private val DAY_CURVE_HEIGHT = 58.dp

/** Called with true while a finger is on a sideways-scrolling chart, so the home pager does not also take the swipe. */
val LocalPagerLock = androidx.compose.runtime.compositionLocalOf<(Boolean) -> Unit> { {} }

/** Highs and lows as two temperature lines, one column per day, scrolling sideways. */
@Composable
private fun DayLines(days: List<DayPoint>, currentTemp: Double, now: Long, time: app.huecast.domain.TimeFormat) {
    val c = Huecast.colors
    val units = LocalFormats.current.units
    val palette = LocalTempPalette.current
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val icons = app.huecast.ui.icons.rememberIconPainter()
    val density = LocalDensity.current
    val larger = (density.fontScale - 1f).coerceAtLeast(0f)
    val column = DAY_COLUMN * (1f + larger)
    val dayStyle = HuecastType.smallStrong.copy(color = c.text)
    val numberStyle = HuecastType.small.copy(color = c.textSecondary)
    val highStyle = HuecastType.label.copy(color = c.text)
    val lowStyle = highStyle.copy(color = c.textSecondary)
    val popStyle = HuecastType.small.copy(color = c.rain)
    fun heightOf(style: androidx.compose.ui.text.TextStyle) = with(density) { measurer.measure("0", style).size.height.toDp() }
    val iconSize = Tokens.Size.weatherIconLg
    val iconTop = 6.dp + heightOf(dayStyle) + heightOf(numberStyle) + 6.dp
    val curveTop = iconTop + iconSize + Tokens.Space.xs + heightOf(highStyle) + Tokens.Chart.dotGap.dp
    val curveBottom = curveTop + DAY_CURVE_HEIGHT
    val height = curveBottom + Tokens.Chart.dotGap.dp + heightOf(lowStyle) + 6.dp + heightOf(popStyle) + Tokens.Space.sm
    val highs = days.map { units.tempValue(it.tempMax).toDouble() }
    val lows = days.map { units.tempValue(it.tempMin).toDouble() }
    val minRange = if (units.system == app.huecast.domain.UnitSystem.Imperial) 9.0 else 5.0
    val lock = LocalPagerLock.current
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { lock(false) } }
    Box(
        Modifier
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    lock(true)
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                    lock(false)
                }
            }
            .horizontalScroll(rememberScrollState())
            .padding(bottom = Tokens.Space.md),
    ) {
        Canvas(Modifier.width(column * days.size + 12.dp).height(height)) {
            val col = column.toPx()
            translate(left = 6.dp.toPx()) {
                val icon = iconSize.toPx()
                val ys = lineYs(listOf(highs, lows), curveTop.toPx(), curveBottom.toPx(), minRange)
                listOf(ys[0] to days.map { it.tempMax }, ys[1] to days.map { it.tempMin }).forEachIndexed { line, (y, temps) ->
                    val pts = y.mapIndexed { i, v -> Offset(i * col + col / 2, v) }
                    val colors = temps.map { WeatherPalette.temperature(it, palette) }
                    if (pts.size > 1) smoothLine(pts, Brush.horizontalGradient(colors, startX = pts.first().x, endX = pts.last().x))
                    pts.forEachIndexed { i, p ->
                        chartDot(p, colors[i], c.surface)
                        val t = measurer.measure(units.temp(temps[i]), if (line == 0) highStyle else lowStyle)
                        val gap = Tokens.Chart.dotGap.dp.toPx()
                        val ty = if (line == 0) p.y - t.size.height - gap else p.y + gap
                        drawText(t, topLeft = Offset(p.x - t.size.width / 2, ty))
                    }
                }
                days.forEachIndexed { i, day ->
                    val cx = i * col + col / 2
                    val at = day.date + 12 * 3600
                    val name = measurer.measure(time.relativeDay(at, now), dayStyle)
                    drawText(name, topLeft = Offset(cx - name.size.width / 2, 6.dp.toPx()))
                    val number = measurer.measure("${time.dayOfMonth(at)}", numberStyle)
                    drawText(number, topLeft = Offset(cx - number.size.width / 2, 6.dp.toPx() + name.size.height))
                    translate(cx - icon / 2, iconTop.toPx()) {
                        drawIntoCanvas { icons.draw(it.nativeCanvas, icon, icon, day.condition, true) }
                    }
                    if (day.precipProbability >= 10) {
                        val pop = measurer.measure("${day.precipProbability}%", popStyle)
                        drawText(pop, topLeft = Offset(cx - pop.size.width / 2, height.toPx() - pop.size.height - Tokens.Space.sm.toPx()))
                    }
                    if (i > 0) drawLine(c.border, Offset(i * col, 6.dp.toPx()), Offset(i * col, height.toPx() - 8.dp.toPx()), 1.dp.toPx())
                }
            }
        }
    }
}
