package app.huecast.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import app.huecast.data.Settings
import app.huecast.data.ThemeMode
import app.huecast.domain.GlanceChart
import app.huecast.domain.Signal
import app.huecast.domain.UnitSystem
import app.huecast.graph
import app.huecast.ui.components.PrimaryButton
import app.huecast.ui.settings.GlanceOptions
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastTheme
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens
import kotlinx.coroutines.launch

/** Shown when a Huecast Glance widget is added or edited: which alerts and chart it shows. */
class OutlookConfigActivity : ComponentActivity() {
    private var settings by mutableStateOf<Settings?>(null)
    private var saving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        // Leaving without Done cancels adding the widget.
        setResult(RESULT_CANCELED, result)
        lifecycleScope.launch { settings = graph.settings.current() }
        setContent {
            val s = settings ?: return@setContent
            val dark = when (s.theme) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            HuecastTheme(dark) {
                OutlookConfig(s.hiddenSignals, s.glanceChart, s.units, { settings = s.copy(hiddenSignals = it) }, { settings = s.copy(glanceChart = it) }) {
                    if (!saving) {
                        saving = true
                        lifecycleScope.launch {
                            graph.settings.setHiddenSignals(s.hiddenSignals)
                            graph.settings.setGlanceChart(s.glanceChart)
                            // Android sends no first update to a widget with a setup screen.
                            OutlookWidget().update(this@OutlookConfigActivity, GlanceAppWidgetManager(this@OutlookConfigActivity).getGlanceIdBy(widgetId))
                            WidgetUpdater.updateAll(this@OutlookConfigActivity)
                            setResult(RESULT_OK, result)
                            finish()
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun OutlookConfig(
    hidden: Set<Signal>, chart: GlanceChart, units: UnitSystem,
    onHidden: (Set<Signal>) -> Unit, onChart: (GlanceChart) -> Unit, onDone: () -> Unit,
) {
    val c = Huecast.colors
    Column(
        Modifier.fillMaxSize().background(c.background).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(Tokens.Space.lg),
        verticalArrangement = Arrangement.spacedBy(Tokens.Space.xxl),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Tokens.Space.sm)) {
            Text("Huecast Glance", style = HuecastType.title, color = c.text)
            Text(
                "Choose what to show. You can change this later in the app, in Settings, under Huecast Glance. The choice applies to every Huecast Glance widget.",
                style = HuecastType.body, color = c.textSecondary,
            )
        }
        GlanceOptions(hidden, chart, units, onHidden, onChart)
        PrimaryButton("Done", onDone, Modifier.fillMaxWidth())
    }
}
