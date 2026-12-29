package app.huecast.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.huecast.R
import app.huecast.domain.Hazard
import app.huecast.domain.Severity
import app.huecast.domain.TimeFormat
import app.huecast.domain.WarningDay
import app.huecast.domain.WarningStep
import app.huecast.domain.WarningTimeline
import app.huecast.domain.WeatherAlert
import app.huecast.domain.label
import app.huecast.domain.ordinalRank
import app.huecast.domain.sameAsText
import app.huecast.domain.signDays
import app.huecast.domain.signSpoken
import app.huecast.domain.stepTime
import app.huecast.domain.timelineSpoken
import app.huecast.domain.worstText
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens
import app.huecast.ui.theme.WeatherPalette

/** The frame of a sign. It is drawn smaller than its tap area. */
@Composable
private fun SignFrame(onClick: () -> Unit, startsWithText: Boolean, content: @Composable RowScope.() -> Unit) {
    val c = Huecast.colors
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
    Text(label, style = HuecastType.label, color = Huecast.colors.text, maxLines = 1, modifier = Modifier.semantics { contentDescription = spoken })

/** Brings back a closed card. */
@Composable
fun Sign(icon: Painter, label: String, color: Color, mark: Color, spoken: String, onClick: () -> Unit) = SignFrame(onClick, startsWithText = false) {
    SignIcon(icon, color, mark)
    SignLabel(label, spoken)
}

@Composable
fun DaySign(day: WarningDay, now: Long, time: TimeFormat, onClick: () -> Unit) = SignFrame(onClick, startsWithText = true) {
    SignLabel(signDays(day, now, time), signSpoken(day, now, time))
    Row(horizontalArrangement = Arrangement.spacedBy(Tokens.Space.xs)) { day.hazards.forEach { HazardMark(it.hazard, it.severity) } }
}

@Composable
fun MoreDaysSign(count: Int, onClick: () -> Unit) = SignFrame(onClick, startsWithText = true) {
    val days = if (count == 1) "day" else "days"
    Box(Modifier.padding(end = Tokens.Space.xs)) { SignLabel("+$count $days", "$count more $days with warnings") }
}

@Composable
private fun HazardMark(hazard: Hazard, severity: Severity) = SignIcon(hazardIcon(hazard), WeatherPalette.severity(severity), Huecast.colors.onSun)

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

/** One row per hazard, scrolled to [openAt] with its timeline open. */
@Composable
fun AlertsSheet(timelines: List<WarningTimeline>, openAt: Hazard, time: TimeFormat, now: Long, onDismiss: () -> Unit) {
    val scroll = rememberScrollState()
    var top by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(top) { top?.let { scroll.scrollTo(it) } }
    DetailSheetFrame(onDismiss, scroll) {
        AlertsSheetContent(timelines, openAt, time, now) { hazard, y -> if (hazard == openAt && hazard != timelines.first().hazard && top == null) top = y }
    }
}

@Composable
fun AlertsSheetContent(timelines: List<WarningTimeline>, openAt: Hazard?, time: TimeFormat, now: Long, onPlaced: (Hazard, Int) -> Unit = { _, _ -> }) {
    val c = Huecast.colors
    Text("Warnings", style = HuecastType.titleLg, color = c.text, modifier = Modifier.padding(bottom = Tokens.Space.sm).semantics { heading() })
    timelines.forEach { timeline ->
        key(timeline.hazard) {
            var open by rememberSaveable { mutableStateOf(timeline.hazard == openAt) }
            HorizontalDivider(color = c.border, modifier = Modifier.onPlaced { onPlaced(timeline.hazard, it.positionInParent().y.toInt()) })
            TimelineHeader(timeline, open, time, now) { open = !open }
            if (open) Timeline(timeline, time, now)
        }
    }
}

@Composable
private fun OpenIcon(open: Boolean) =
    Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = Huecast.colors.textSecondary, modifier = Modifier.size(Tokens.Size.iconMd))

private fun Modifier.opens(open: Boolean, what: String, onClick: () -> Unit) =
    clickable(onClickLabel = if (open) "Hide $what" else "Show $what", onClick = onClick)
        .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }

@Composable
private fun TimelineHeader(timeline: WarningTimeline, open: Boolean, time: TimeFormat, now: Long, onClick: () -> Unit) {
    val c = Huecast.colors
    Row(
        Modifier.fillMaxWidth().opens(open, "timeline", onClick).heightIn(min = Tokens.Size.hit).padding(vertical = Tokens.Space.md),
        horizontalArrangement = Arrangement.spacedBy(Tokens.Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HazardMark(timeline.hazard, timeline.worst.severity)
        val spoken = timelineSpoken(timeline, now, time)
        Column(Modifier.weight(1f).clearAndSetSemantics { contentDescription = spoken }) {
            Text(timeline.hazard.label, style = HuecastType.heading, color = c.text)
            Text(worstText(timeline.worst, now, time), style = HuecastType.body, color = c.textSecondary)
        }
        OpenIcon(open)
    }
}

@Composable
private fun Timeline(timeline: WarningTimeline, time: TimeFormat, now: Long) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val timeWidth = if (density.fontScale > STACKED_TIMES_MIN_FONT) null else with(density) {
        timeline.steps.maxOf { measurer.measure(stepTime(it, now, time), HuecastType.label).size.width }.toDp()
    }
    Column(Modifier.padding(top = Tokens.Space.xs, bottom = Tokens.Space.lg)) {
        timeline.steps.forEachIndexed { i, step -> key(i) { TimelineStep(step, timeWidth, time, now) } }
        Text("Source: ${timeline.sources.joinToString()}", style = HuecastType.small, color = Huecast.colors.textSecondary, modifier = Modifier.padding(top = Tokens.Space.lg))
    }
}

@Composable
private fun TimelineStep(step: WarningStep, timeWidth: Dp?, time: TimeFormat, now: Long) {
    val c = Huecast.colors
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Tokens.Space.md)) {
        if (timeWidth != null) StepTime(step, time, now, Modifier.width(timeWidth).padding(top = Tokens.Space.xxs))
        Rail(step.level)
        Column(Modifier.weight(1f).padding(bottom = if (step.level == null) Tokens.Space.sm else Tokens.Space.lg)) {
            Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(Tokens.Space.xs)) {
                if (timeWidth == null) StepTime(step, time, now)
                val spoken = listOf(stepTime(step, now, time, short = false), step.change).filter { it.isNotEmpty() }.joinToString()
                Text(step.change, style = HuecastType.heading, color = c.text, modifier = Modifier.semantics { contentDescription = spoken })
                if (step.sameAs != null) Text(sameAsText(step.sameAs, now, time), style = HuecastType.body, color = c.textSecondary)
                else OfficialTexts(step.alerts.map { it.description }, c.textSecondary)
            }
            if (step.level != null && step.sameAs == null) FullText(step)
        }
    }
}

@Composable
private fun StepTime(step: WarningStep, time: TimeFormat, now: Long, modifier: Modifier = Modifier) =
    Text(stepTime(step, now, time), style = HuecastType.label, color = Huecast.colors.text, softWrap = false, modifier = modifier.clearAndSetSemantics {})

/** The dot of a step and the line to the next one; the end has an empty dot and no line. */
@Composable
private fun Rail(level: Severity?) = Column(
    Modifier.fillMaxHeight().padding(top = Tokens.Space.xs),
    verticalArrangement = Arrangement.spacedBy(Tokens.Space.xs),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    val dot = Modifier.size(Tokens.Space.md)
    if (level == null) Box(dot.border(Tokens.Space.xxs, Huecast.colors.textSecondary, CircleShape))
    else {
        val color = WeatherPalette.severity(level)
        Box(dot.background(color, CircleShape))
        Box(Modifier.width(Tokens.Space.xs).weight(1f).background(color, CircleShape))
    }
}

@Composable
private fun FullText(step: WarningStep) {
    val c = Huecast.colors
    var open by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.opens(open, "full text") { open = !open }.heightIn(min = Tokens.Size.hit),
        horizontalArrangement = Arrangement.spacedBy(Tokens.Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Full text", style = HuecastType.label, color = c.textSecondary)
        OpenIcon(open)
    }
    if (open) Column(verticalArrangement = Arrangement.spacedBy(Tokens.Space.sm)) {
        OfficialTexts(step.alerts.flatMap { listOf(it.event, it.usefulHeadline(), it.instruction) }, c.text)
        step.overlapped.groupBy { it.severity }.toSortedMap(compareByDescending { it.ordinalRank() }).forEach { (severity, group) ->
            Text("Also in effect: ${severity.label.lowercase()}", style = HuecastType.label, color = c.text, modifier = Modifier.padding(top = Tokens.Space.xs))
            OfficialTexts(group.flatMap { listOf(it.event, it.usefulHeadline(), it.description, it.instruction) }, c.text)
        }
    }
}

@Composable
private fun OfficialTexts(texts: List<String?>, color: Color) =
    texts.mapNotNull { it?.trim() }.distinct().forEach { Text(it, style = HuecastType.body, color = color) }

private fun isMoreThanAName(c: Char) = c.isDigit() || c in ",.;:"

/** Null when the headline only repeats the name and the place. */
private fun WeatherAlert.usefulHeadline() = headline?.takeUnless { h ->
    h == event || h.removePrefix("$event for ").let { place -> place != h && place.none(::isMoreThanAName) }
}

private const val STACKED_TIMES_MIN_FONT = 1.5f
