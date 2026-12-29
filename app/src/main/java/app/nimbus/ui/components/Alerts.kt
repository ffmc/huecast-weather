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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import app.nimbus.domain.Severity
import app.nimbus.domain.TimeFormat
import app.nimbus.domain.WeatherAlert
import app.nimbus.ui.theme.Nimbus
import app.nimbus.ui.theme.NimbusType
import app.nimbus.ui.theme.Tokens
import app.nimbus.ui.theme.WeatherPalette

private const val TINT = 0.15f

/** A small chip that opens the warnings or brings back a closed card when tapped. It is drawn smaller than its tap area. */
@Composable
fun PillChip(icon: Painter, label: String, color: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Nimbus.colors
    Box(
        modifier.clip(CircleShape).clickable(onClickLabel = "Show", onClick = onClick).heightIn(min = Tokens.Size.hit),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .clip(CircleShape)
                .background(color.copy(alpha = TINT))
                .border(1.dp, color.copy(alpha = 0.45f), CircleShape)
                .padding(horizontal = Tokens.Space.md, vertical = Tokens.Space.sm),
            horizontalArrangement = Arrangement.spacedBy(Tokens.Space.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(Tokens.Size.iconSm))
            Text(label, style = NimbusType.label, color = c.text)
        }
    }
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

private fun severityLabel(s: Severity) = when (s) {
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
