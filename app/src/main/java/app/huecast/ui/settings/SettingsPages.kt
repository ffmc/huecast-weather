package app.huecast.ui.settings

import app.huecast.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.huecast.domain.CHANGELOG
import app.huecast.domain.HomeCard
import app.huecast.domain.Outlook
import app.huecast.domain.Signal
import app.huecast.domain.UnitFormatter
import app.huecast.domain.UnitSystem
import app.huecast.ui.components.HuecastCard
import app.huecast.ui.components.HuecastSwitch
import app.huecast.ui.components.ReorderList
import app.huecast.ui.components.SectionLabel
import app.huecast.ui.components.SwitchRow
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens

/** The frame of the settings list and its pages: a back button, a title and a scrolling column. */
@Composable
internal fun SettingsFrame(title: String, onBack: () -> Unit, scroll: ScrollState = rememberScrollState(), content: @Composable () -> Unit) {
    val c = Huecast.colors
    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(Tokens.Space.xs), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back", tint = c.text) }
            Text(title, style = HuecastType.title, color = c.text)
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(Tokens.Space.lg).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Tokens.Space.xxl),
        ) { content() }
    }
}

@Composable
internal fun Group(title: String, content: @Composable () -> Unit) {
    Column {
        SectionLabel(title, Modifier.padding(bottom = Tokens.Space.sm))
        HuecastCard(Modifier.fillMaxWidth(), padding = 0.dp) {
            Column(Modifier.padding(horizontal = Tokens.Space.lg)) { content() }
        }
    }
}

/** Settings rows with a divider between them. */
@Composable
internal fun Rows(vararg rows: @Composable () -> Unit) {
    rows.forEachIndexed { i, row ->
        if (i > 0) HorizontalDivider(color = Huecast.colors.border)
        row()
    }
}

@Composable
internal fun NewsPage(onBack: () -> Unit) = SettingsFrame("What's new", onBack) {
    val c = Huecast.colors
    CHANGELOG.forEach { release ->
        Column(verticalArrangement = Arrangement.spacedBy(Tokens.Space.sm)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(release.version, style = HuecastType.title, color = c.text)
                Text(release.date, style = HuecastType.small, color = c.textSecondary)
            }
            release.changes.forEach { Text(it, style = HuecastType.body, color = c.textSecondary) }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Tokens.Space.sm)) {
        SectionLabel("Data sources")
        Text(
            "Forecasts, air quality and city search by Open-Meteo.com (CC BY 4.0). " +
                "Alerts by MeteoAlarm (EUMETNET) and the US National Weather Service.",
            style = HuecastType.small, color = c.textSecondary,
        )
    }
}

@Composable
internal fun HomeCardsPage(
    order: List<HomeCard>, hidden: Set<HomeCard>,
    onOrder: (List<HomeCard>) -> Unit, onHidden: (HomeCard, Boolean) -> Unit, onBack: () -> Unit,
) {
    val c = Huecast.colors
    SettingsFrame("Home cards", onBack) {
        HuecastCard(Modifier.fillMaxWidth(), padding = 0.dp) {
            Column(Modifier.padding(start = Tokens.Space.xs, end = Tokens.Space.lg)) {
                ReorderList(order, key = { it.name }, name = { it.label }, onReorder = onOrder) { card, handle ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(handle.size(Tokens.Size.hit), contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.ic_grip), contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(Tokens.Size.iconMd))
                        }
                        Row(
                            Modifier
                                .weight(1f)
                                .toggleable(card !in hidden, role = Role.Switch, onValueChange = { onHidden(card, !it) })
                                .heightIn(min = Tokens.Size.hit),
                            horizontalArrangement = Arrangement.spacedBy(Tokens.Space.md),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(card.label, style = HuecastType.body, color = c.text, modifier = Modifier.weight(1f).padding(vertical = Tokens.Space.sm))
                            HuecastSwitch(card !in hidden)
                        }
                    }
                }
            }
        }
    }
}

internal fun signalDetail(signal: Signal, units: UnitFormatter): String = when (signal) {
    Signal.Warning -> "Official warnings, severe and extreme only"
    Signal.Gusts -> "${units.wind(Outlook.GUST)} or more"
    Signal.Rain -> "${Outlook.CHANCE}% chance or more"
    Signal.Heat -> "${units.temp(Outlook.HEAT)} or more"
    Signal.Drop -> "${units.tempValue(Outlook.DROP) - units.tempValue(0.0)}° or more within 3 hours"
    Signal.Calm -> ""
}

/** What the Huecast Glance widget shows. */
@Composable
internal fun GlanceOptions(
    hidden: Set<Signal>, system: UnitSystem,
    onHidden: (Set<Signal>) -> Unit,
) {
    val units = UnitFormatter(system)
    Group("Huecast Glance alerts") {
        Rows(*Signal.alerts.map<Signal, @Composable () -> Unit> { signal ->
            {
                SwitchRow(signal.label, signal !in hidden, { onHidden(if (it) hidden - signal else hidden + signal) }, signalDetail(signal, units))
            }
        }.toTypedArray())
    }
}
