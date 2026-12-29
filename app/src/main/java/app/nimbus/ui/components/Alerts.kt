package app.nimbus.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import app.nimbus.R
import app.nimbus.domain.Hazard
import app.nimbus.domain.HazardDay
import app.nimbus.domain.Severity
import app.nimbus.domain.TimeFormat
import app.nimbus.domain.WarningDay
import app.nimbus.domain.WeatherAlert
import app.nimbus.domain.headingDates
import app.nimbus.domain.headingDays
import app.nimbus.domain.label
import app.nimbus.domain.ordinalRank
import app.nimbus.domain.periodText
import app.nimbus.domain.signDays
import app.nimbus.domain.signSpoken
import app.nimbus.ui.theme.Nimbus
import app.nimbus.ui.theme.NimbusType
import app.nimbus.ui.theme.Tokens
import app.nimbus.ui.theme.WeatherPalette

/** The frame of a sign. It is drawn smaller than its tap area. */
@Composable
private fun SignFrame(onClick: () -> Unit, startsWithText: Boolean, content: @Composable RowScope.() -> Unit) {
    val c = Nimbus.colors
    val shape = RoundedCornerShape(Tokens.Radius.sm)
    Box(
        Modifier.clip(shape).clickable(onClickLabel = "Show", onClick = onClick).heightIn(min = Tokens.Size.hit),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.clip(shape).background(c.surface).border(1.dp, c.border, shape).padding(Tokens.Space.xs)
                .padding(start = if (startsWithText) Tokens.Space.xs else 0.dp, end = if (startsWithText) 0.dp else Tokens.Space.xs)
                .heightIn(min = Tokens.Size.iconSm + Tokens.Space.sm),
            horizontalArrangement = Arrangement.spacedBy(Tokens.Space.sm),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
private fun SignIcon(icon: Painter, color: Color, mark: Color) =
    Box(Modifier.clip(RoundedCornerShape(Tokens.Space.xs)).background(color).padding(Tokens.Space.xs)) {
        Icon(icon, contentDescription = null, tint = mark, modifier = Modifier.size(Tokens.Size.iconSm))
    }

@Composable
private fun SignLabel(label: String, spoken: String) =
    Text(label, style = NimbusType.label, color = Nimbus.colors.text, maxLines = 1, modifier = Modifier.semantics { contentDescription = spoken })

/** Brings back a closed card. */
@Composable
fun Sign(icon: Painter, label: String, color: Color, mark: Color, spoken: String, onClick: () -> Unit) = SignFrame(onClick, startsWithText = false) {
    SignIcon(icon, color, mark)
    SignLabel(label, spoken)
}

@Composable
fun DaySign(day: WarningDay, now: Long, time: TimeFormat, onClick: () -> Unit) = SignFrame(onClick, startsWithText = true) {
    SignLabel(signDays(day, now, time), signSpoken(day, now, time))
    Row(horizontalArrangement = Arrangement.spacedBy(Tokens.Space.xs)) { day.hazards.forEach { HazardMark(it) } }
}

@Composable
fun MoreDaysSign(count: Int, onClick: () -> Unit) = SignFrame(onClick, startsWithText = true) {
    val days = if (count == 1) "day" else "days"
    Box(Modifier.padding(end = Tokens.Space.xs)) { SignLabel("+$count $days", "$count more $days with warnings") }
}

@Composable
private fun HazardMark(day: HazardDay) = SignIcon(hazardIcon(day.hazard), WeatherPalette.severity(day.severity), Nimbus.colors.onSun)

@Composable
internal fun hazardIcon(hazard: Hazard): Painter = when (hazard) {
    Hazard.Rain -> painterResource(R.drawable.ic_rain)
    Hazard.Wind -> painterResource(R.drawable.ic_wind)
    Hazard.Storm -> painterResource(R.drawable.ic_hazard_storm)
    Hazard.Coast -> painterResource(R.drawable.ic_hazard_coast)
    Hazard.Flood -> painterResource(R.drawable.ic_hazard_flood)
    Hazard.Snow -> painterResource(R.drawable.ic_hazard_snow)
    Hazard.Ice -> painterResource(R.drawable.ic_hazard_ice)
    Hazard.Cold -> painterResource(R.drawable.ic_low)
    Hazard.Heat -> painterResource(R.drawable.ic_high)
    Hazard.Fog -> painterResource(R.drawable.ic_hazard_fog)
    Hazard.Air -> painterResource(R.drawable.ic_hazard_air)
    Hazard.Fire -> painterResource(R.drawable.ic_hazard_fire)
    Hazard.Other -> rememberVectorPainter(Icons.Filled.Warning)
}

/** The warnings by day, scrolled to the day that starts at [openAt]. */
@Composable
fun AlertsSheet(days: List<WarningDay>, openAt: Long, time: TimeFormat, now: Long, onDismiss: () -> Unit) {
    val scroll = rememberScrollState()
    var top by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(top) { top?.let { scroll.scrollTo(it) } }
    DetailSheetFrame(onDismiss, scroll) {
        AlertsSheetContent(days, time, now) { day, y -> if (day == openAt && top == null) top = y }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlertsSheetContent(days: List<WarningDay>, time: TimeFormat, now: Long, onDayPlaced: (Long, Int) -> Unit = { _, _ -> }) {
    val c = Nimbus.colors
    days.forEachIndexed { i, day ->
        if (i > 0) Spacer(Modifier.height(Tokens.Space.xxl))
        FlowRow(
            Modifier.onPlaced { onDayPlaced(day.start, it.positionInParent().y.toInt()) }.semantics(mergeDescendants = true) { heading() }
                .padding(bottom = Tokens.Space.sm),
            horizontalArrangement = Arrangement.spacedBy(Tokens.Space.sm),
        ) {
            Text(headingDays(day, now, time), style = NimbusType.titleLg, color = c.text, modifier = Modifier.alignByBaseline())
            Text(headingDates(day, time), style = NimbusType.body, color = c.textSecondary, modifier = Modifier.alignByBaseline())
        }
        day.hazards.forEach { hazard -> key(day.start, hazard.hazard) { HazardRow(hazard, day, now, time) } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HazardRow(day: HazardDay, group: WarningDay, now: Long, time: TimeFormat) {
    val c = Nimbus.colors
    var open by rememberSaveable { mutableStateOf(false) }
    HorizontalDivider(color = c.border)
    Column(
        Modifier.fillMaxWidth().clickable(onClickLabel = if (open) "Hide details" else "Show details") { open = !open }
            .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
            .heightIn(min = Tokens.Size.hit).padding(vertical = Tokens.Space.md),
        verticalArrangement = Arrangement.spacedBy(Tokens.Space.sm),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Tokens.Space.sm), verticalAlignment = Alignment.CenterVertically) {
            HazardMark(day)
            val spoken = "${day.hazard.label}, ${day.severity.label.lowercase()}"
            Text(day.hazard.label, style = NimbusType.heading, color = c.text, modifier = Modifier.weight(1f).semantics { contentDescription = spoken })
            Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = c.textSecondary, modifier = Modifier.size(Tokens.Size.iconMd))
        }
        day.periods.forEach { p ->
            val style = if (p.severity == day.severity) NimbusType.label else NimbusType.body
            FlowRow(Modifier.fillMaxWidth().padding(start = Tokens.Space.xxxl), horizontalArrangement = Arrangement.SpaceBetween) {
                LevelName(p.severity, p.severity.label, style)
                Text(periodText(p, group, now, time), style = style, color = c.text)
            }
        }
    }
    if (open) OfficialText(day.alerts)
}

@Composable
private fun LevelName(severity: Severity, name: String, style: TextStyle) =
    Row(horizontalArrangement = Arrangement.spacedBy(Tokens.Space.sm), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(Tokens.Space.sm).clip(CircleShape).background(WeatherPalette.severity(severity)))
        Text(name, style = style, color = Nimbus.colors.text)
    }

private fun isMoreThanAName(c: Char) = c.isDigit() || c in ",.;:"

@Composable
private fun OfficialText(alerts: List<WeatherAlert>) {
    val c = Nimbus.colors
    Column(
        Modifier.padding(start = Tokens.Space.xxxl, bottom = Tokens.Space.lg),
        verticalArrangement = Arrangement.spacedBy(Tokens.Space.sm),
    ) {
        alerts.groupBy { it.severity }.toSortedMap(compareByDescending { it.ordinalRank() }).forEach { (severity, group) ->
            Spacer(Modifier.height(Tokens.Space.xs))
            LevelName(severity, if (severity == Severity.Unknown) severity.label else "While ${severity.label.lowercase()}", NimbusType.label)
            group.map { it.event }.distinct().forEach { Text(it, style = NimbusType.label, color = c.textSecondary) }
            group.flatMap { listOfNotNull(it.headline?.takeUnless { h -> h == it.event || h.removePrefix("${it.event} for ").let { place -> place != h && place.none(::isMoreThanAName) } }, it.description, it.instruction) }
                .map { it.trim() }.distinct().forEach { Text(it, style = NimbusType.body, color = c.text) }
        }
        Text("Source: ${alerts.map { it.source }.distinct().joinToString()}", style = NimbusType.small, color = c.textSecondary)
    }
}
