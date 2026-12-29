package app.nimbus.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.nimbus.R
import app.nimbus.domain.Hazard
import app.nimbus.domain.Severity
import app.nimbus.domain.TimeFormat
import app.nimbus.domain.WarningPill
import app.nimbus.domain.WeatherAlert
import app.nimbus.ui.theme.Nimbus
import app.nimbus.ui.theme.NimbusType
import app.nimbus.ui.theme.Tokens
import app.nimbus.ui.theme.WeatherPalette

private const val TINT = 0.15f

/** A small sign that opens the warnings or brings back a closed card when tapped. It is drawn smaller than its tap area. */
@Composable
fun Sign(icon: Painter, label: String, color: Color, mark: Color, spoken: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Nimbus.colors
    val shape = RoundedCornerShape(Tokens.Radius.sm)
    Box(
        modifier.clip(shape).clickable(onClickLabel = "Show", onClick = onClick).heightIn(min = Tokens.Size.hit),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.clip(shape).background(c.surface).border(1.dp, c.border, shape).padding(Tokens.Space.xs).padding(end = Tokens.Space.xs),
            horizontalArrangement = Arrangement.spacedBy(Tokens.Space.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.clip(RoundedCornerShape(Tokens.Space.xs)).background(color).padding(Tokens.Space.xs)) {
                Icon(icon, contentDescription = null, tint = mark, modifier = Modifier.size(Tokens.Size.iconSm))
            }
            Text(label, style = NimbusType.label, color = c.text, maxLines = 1, modifier = Modifier.semantics { contentDescription = spoken })
        }
    }
}

@Composable
fun WarningSign(pill: WarningPill, onClick: () -> Unit) = Sign(
    hazardIcon(pill.hazard), pill.hazard.label, WeatherPalette.severity(pill.severity), Nimbus.colors.onSun,
    "${pill.hazard.label}, ${severityLabel(pill.severity).lowercase()} warning", onClick,
)

@Composable
internal fun hazardIcon(hazard: Hazard): Painter = when (hazard) {
    Hazard.Rain -> painterResource(R.drawable.ic_rain)
    Hazard.Wind -> painterResource(R.drawable.ic_wind)
    Hazard.Storm -> painterResource(R.drawable.ic_hazard_storm)
    Hazard.Coast, Hazard.Flood -> painterResource(R.drawable.ic_hazard_coast)
    Hazard.Snow, Hazard.Ice -> painterResource(R.drawable.ic_hazard_snow)
    Hazard.Cold -> painterResource(R.drawable.ic_low)
    Hazard.Heat -> painterResource(R.drawable.ic_high)
    Hazard.Fog, Hazard.Air -> painterResource(R.drawable.ic_hazard_fog)
    Hazard.Fire -> painterResource(R.drawable.ic_hazard_fire)
    Hazard.Other -> rememberVectorPainter(Icons.Filled.Warning)
}

fun alertWindow(alert: WeatherAlert, time: TimeFormat, now: Long): String {
    val onset = alert.onset
    val expires = alert.expires
    return when {
        onset != null && onset > now -> "From ${time.relativeDay(onset, now, short = false).let { if (it == "Today") "" else "$it " }}${time.clock(onset)}"
        expires != null -> "Until ${time.relativeDay(expires, now, short = false).let { if (it == "Today") "" else "$it " }}${time.clock(expires)}"
        else -> "In effect"
    }
}

internal fun severityLabel(s: Severity) = when (s) {
    Severity.Extreme -> "Extreme"
    Severity.Severe -> "Severe"
    Severity.Moderate -> "Moderate"
    Severity.Minor -> "Minor"
    Severity.Unknown -> "Advisory"
}

@Composable
fun AlertsSheet(alerts: List<WeatherAlert>, time: TimeFormat, now: Long, onDismiss: () -> Unit) {
    val c = Nimbus.colors
    DetailSheetFrame(onDismiss) {
        alerts.forEachIndexed { i, alert ->
            if (i > 0) Spacer(Modifier.height(Tokens.Space.xxl))
            Row(horizontalArrangement = Arrangement.spacedBy(Tokens.Space.sm), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.clip(RoundedCornerShape(Tokens.Radius.sm)).background(WeatherPalette.severity(alert.severity).copy(alpha = TINT))
                        .padding(horizontal = Tokens.Space.sm, vertical = Tokens.Space.xxs),
                ) {
                    Text(severityLabel(alert.severity).uppercase(), style = NimbusType.section, color = c.text)
                }
                Text(alertWindow(alert, time, now), style = NimbusType.small, color = c.textSecondary)
            }
            Spacer(Modifier.height(Tokens.Space.md))
            Text(alert.event, style = NimbusType.titleLg, color = c.text)
            alert.headline?.takeIf { it != alert.event }?.let {
                Spacer(Modifier.height(Tokens.Space.xs))
                Text(it, style = NimbusType.label, color = c.textSecondary)
            }
            alert.description?.let {
                Spacer(Modifier.height(Tokens.Space.lg))
                Text(it.trim(), style = NimbusType.body, color = c.text)
            }
            alert.instruction?.let {
                Spacer(Modifier.height(Tokens.Space.lg))
                SectionLabel("What to do")
                Spacer(Modifier.height(Tokens.Space.xs))
                Text(it.trim(), style = NimbusType.body, color = c.text)
            }
            Spacer(Modifier.height(Tokens.Space.lg))
            Text("Source: ${alert.source}", style = NimbusType.small, color = c.textSecondary)
        }
    }
}
