package app.huecast.ui.components

import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.huecast.domain.CurrentConditions
import app.huecast.domain.HourPoint
import app.huecast.domain.Summary
import app.huecast.domain.TimeFormat
import app.huecast.domain.UnitFormatter
import app.huecast.domain.WeatherBundle
import app.huecast.ui.theme.Tokens

/**
 * The top of the page, from edge to edge: the weather now and the next 24 hours on one curve that scrolls sideways.
 * The temperature now belongs to its hour, so it scrolls away with it.
 */
@Composable
fun NowAndNext(bundle: WeatherBundle, now: Long, modifier: Modifier = Modifier) {
    val f = LocalFormats.current
    val time = f.time(bundle)
    val cur = bundle.current
    val hours = bundle.hourly.filter { it.time + 3600 > now }.take(25)
    if (hours.isEmpty()) return
    val cells = hourCells(hours, cur, now, f.units, time)
    val past = bundle.stripHours.filter { it.time < hours[0].time }.takeLast(PAST).map { it.temperature }
    val colors = boardColors(Huecast.colors.background)
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val column = COLUMN * scale
    val lead = COLUMN * scale
    val big = dp(HuecastType.hero)
    val number = dp(HuecastType.label)
    val width = lead + column * cells.size
    val height = HEIGHT * scale + if (cells.any { it.rain >= WET }) textRow(dp(HuecastType.small)).dp else 0.dp
    val extra = Summary.extra(bundle, now, time)
    Box(
        modifier
            .layout { measurable, constraints ->
                val out = Tokens.Space.lg.roundToPx() * 2
                val placed = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + out, maxWidth = constraints.maxWidth + out))
                layout(constraints.maxWidth, placed.height) { placed.place(-out / 2, 0) }
            }
            .horizontalScroll(rememberScrollState())
            .padding(top = Tokens.Space.sm, bottom = Tokens.Space.md),
    ) {
        BlockCanvas(Modifier.width(width).height(height), colors, dp(HuecastType.small)) { w ->
            timeline(cells, past, lead.value, column.value, w, height.value, big, number, cur.condition.label, cur.feelsLike, extra)
        }
        ColumnDescriptions(cells, Modifier.matchParentSize().padding(start = lead))
        Box(Modifier.width(lead).height(height).semantics { contentDescription = "Now ${f.units.temp(cur.temperature)}, ${cur.condition.label}, feels like ${f.units.temp(cur.feelsLike)}${extra?.let { ", $it" } ?: ""}" })
    }
}

/** An hour that has started is now, with the [current] weather. Midnight has the name of its day. */
internal fun hourCells(hours: List<HourPoint>, current: CurrentConditions, now: Long, units: UnitFormatter, time: TimeFormat) = hours.map { h ->
    val midnight = time.hourOfDay(h.time) == 0
    if (h.time <= now) hourCell(
        h.copy(
            temperature = current.temperature, weatherCode = current.weatherCode, cloudCover = current.cloudCover ?: h.cloudCover, isDay = current.isDay,
            windSpeed = current.windSpeed, windGust = current.windGust, windDirection = current.windDirection,
        ),
        "Now", units, strong = true,
    )
    else hourCell(h, if (midnight) time.weekday(h.time) else time.hour(h.time), units, strong = midnight)
}

private const val PAST = 2
private val COLUMN = 60.dp
private val HEIGHT = 342.dp
