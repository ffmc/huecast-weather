package app.huecast.ui.components

import app.huecast.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import app.huecast.domain.Summary
import app.huecast.domain.WeatherBundle
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens

/** Minute-by-minute precipitation for the next hour. */
@Composable
fun NextHourCard(bundle: WeatherBundle, now: Long, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val series = remember(bundle.fetchedAt, now / 60) { Summary.minuteSeries(bundle.minutely, now) }
    HuecastCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Next hour", Modifier.weight(1f))
            IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = "Dismiss", tint = Huecast.colors.textSecondary, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(Tokens.Space.xs))
        Text(Summary.nextHour(bundle, now), style = MaterialTheme.typography.titleMedium, color = Huecast.colors.text)
        Spacer(Modifier.height(Tokens.Space.sm))
        NextHourBlocks(series, Summary.nextHourCondition(bundle).isSnow)
    }
}

/** A track for every five minutes, coloured by the heaviest rain in it, or white for snow. */
@Composable
private fun NextHourBlocks(series: List<Double>, snow: Boolean) {
    val c = Huecast.colors
    val steps = series.take(60).chunked(5).map { it.max() }
    val axis = dp(HuecastType.small)
    BlockCanvas(Modifier.fillMaxWidth().height(Tokens.Board.track.dp), boardColors(c.surface), axis) { w ->
        row(w, Tokens.Board.track, steps.map { this.c.falling(it, snow) })
    }
    Row(Modifier.fillMaxWidth().padding(top = Tokens.Space.xs)) {
        listOf("Now", "15m", "30m", "45m").forEachIndexed { i, name ->
            Text(name, Modifier.weight(1f), style = if (i == 0) HuecastType.smallStrong else HuecastType.axis, color = if (i == 0) c.text else c.textSecondary, maxLines = 1)
        }
    }
}
