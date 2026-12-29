package app.huecast.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.huecast.domain.TimeFormat
import app.huecast.domain.UnitFormatter
import app.huecast.domain.UnitSystem
import app.huecast.domain.WeatherBundle
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.Tokens

/** Display preferences available throughout the UI. */
data class Formats(val units: UnitFormatter, val is24h: Boolean) {
    fun time(bundle: WeatherBundle) = TimeFormat(bundle.utcOffsetSeconds, is24h)
}

val LocalFormats = compositionLocalOf { Formats(UnitFormatter(UnitSystem.Metric), true) }

val CardShape = RoundedCornerShape(Tokens.Radius.card)

@Composable
fun HuecastCard(
    modifier: Modifier = Modifier,
    padding: Dp = Tokens.Space.lg,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Huecast.colors
    Column(
        modifier
            .clip(CardShape)
            .background(c.surface.copy(alpha = if (c.isDark) 0.95f else 0.9f))
            .border(1.dp, c.border.copy(alpha = if (c.isDark) 1f else 0.9f), CardShape)
            .padding(padding),
        content = content,
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall,
        color = Huecast.colors.textSecondary,
    )
}
