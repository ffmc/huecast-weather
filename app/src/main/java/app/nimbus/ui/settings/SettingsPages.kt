package app.nimbus.ui.settings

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.nimbus.domain.GlanceChart
import app.nimbus.domain.HomeCard
import app.nimbus.domain.Outlook
import app.nimbus.domain.Signal
import app.nimbus.domain.UnitFormatter
import app.nimbus.domain.UnitSystem
import app.nimbus.ui.components.NimbusCard
import app.nimbus.ui.components.NimbusSwitch
import app.nimbus.ui.components.ReorderList
import app.nimbus.ui.components.SectionLabel
import app.nimbus.ui.components.SelectRow
import app.nimbus.ui.components.SwitchRow
import app.nimbus.ui.theme.Nimbus
import app.nimbus.ui.theme.NimbusType
import app.nimbus.ui.theme.Tokens

/** The frame of the settings list and its pages: a back button, a title and a scrolling column. */
@Composable
internal fun SettingsFrame(title: String, onBack: () -> Unit, scroll: ScrollState = rememberScrollState(), content: @Composable () -> Unit) {
    val c = Nimbus.colors
    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(Tokens.Space.xs), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = c.text) }
            Text(title, style = NimbusType.title, color = c.text)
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
        NimbusCard(Modifier.fillMaxWidth(), padding = 0.dp) {
            Column(Modifier.padding(horizontal = Tokens.Space.lg)) { content() }
        }
    }
}

/** Settings rows with a divider between them. */
@Composable
internal fun Rows(vararg rows: @Composable () -> Unit) {
    rows.forEachIndexed { i, row ->
        if (i > 0) HorizontalDivider(color = Nimbus.colors.border)
        row()
    }
}

@Composable
internal fun HomeCardsPage(
    order: List<HomeCard>, hidden: Set<HomeCard>,
    onOrder: (List<HomeCard>) -> Unit, onHidden: (HomeCard, Boolean) -> Unit, onBack: () -> Unit,
) {
    val c = Nimbus.colors
    SettingsFrame("Home cards", onBack) {
        NimbusCard(Modifier.fillMaxWidth(), padding = 0.dp) {
            Column(Modifier.padding(start = Tokens.Space.xs, end = Tokens.Space.lg)) {
                ReorderList(order, key = { it.name }, name = { it.label }, onReorder = onOrder) { card, handle ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(handle.size(Tokens.Size.hit), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Menu, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(Tokens.Size.iconMd))
                        }
                        Row(
                            Modifier
                                .weight(1f)
                                .toggleable(card !in hidden, role = Role.Switch, onValueChange = { onHidden(card, !it) })
                                .heightIn(min = Tokens.Size.hit),
                            horizontalArrangement = Arrangement.spacedBy(Tokens.Space.md),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(card.label, style = NimbusType.body, color = c.text, modifier = Modifier.weight(1f).padding(vertical = Tokens.Space.sm))
                            NimbusSwitch(card !in hidden)
                        }
                    }
                }
            }
        }
    }
}

/** What the Nimbus Glance widget shows. */
@Composable
internal fun GlanceOptions(
    hidden: Set<Signal>, chart: GlanceChart, system: UnitSystem,
    onHidden: (Set<Signal>) -> Unit, onChart: (GlanceChart) -> Unit,
) {
    val units = UnitFormatter(system)
    Group("Nimbus Glance alerts") {
        Rows(*Signal.alerts.map<Signal, @Composable () -> Unit> { signal ->
            {
                val detail = when (signal) {
                    Signal.Warning -> "Official warnings, severe and extreme only"
                    Signal.Gusts -> "${units.wind(Outlook.GUST)} or more"
                    Signal.Rain -> "${Outlook.CHANCE}% chance or more"
                    Signal.Heat -> "${units.temp(Outlook.HEAT)} or more"
                    Signal.Drop -> "${units.tempValue(Outlook.DROP) - units.tempValue(0.0)}° or more within 3 hours"
                    Signal.Calm -> ""
                }
                SwitchRow(signal.label, signal !in hidden, { onHidden(if (it) hidden - signal else hidden + signal) }, detail)
            }
        }.toTypedArray())
    }
    Group("Nimbus Glance chart") {
        GlanceChart.entries.forEach { SelectRow(it.label, it == chart, { onChart(it) }) }
        Text(
            "Shown when the widget is large. Automatic shows rain and wind when rain or strong gusts are coming, and temperature otherwise.",
            style = NimbusType.small, color = Nimbus.colors.textSecondary, modifier = Modifier.padding(vertical = Tokens.Space.md),
        )
    }
}
