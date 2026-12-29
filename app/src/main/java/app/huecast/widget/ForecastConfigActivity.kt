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
import androidx.compose.ui.res.stringResource
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import app.huecast.R
import app.huecast.data.ThemeMode
import app.huecast.graph
import app.huecast.ui.components.PrimaryButton
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastTheme
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens
import kotlinx.coroutines.launch

/** Shown when a Huecast Hourly or Daily widget is added: how to switch its chart and resize it. */
class ForecastConfigActivity : ComponentActivity() {
    private var theme by mutableStateOf<ThemeMode?>(null)
    private var saving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        // Leaving without the button cancels adding the widget.
        setResult(RESULT_CANCELED, result)
        val daily = AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)?.provider?.className == DailyWidgetReceiver::class.java.name
        lifecycleScope.launch { theme = graph.settings.current().theme }
        setContent {
            val dark = when (theme ?: return@setContent) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            HuecastTheme(dark) {
                ForecastConfig(stringResource(if (daily) R.string.daily_widget_name else R.string.widget_name)) {
                    if (!saving) {
                        saving = true
                        lifecycleScope.launch {
                            // Android sends no first update to a widget with a setup screen.
                            (if (daily) DailyWidget() else HuecastWidget()).update(this@ForecastConfigActivity, GlanceAppWidgetManager(this@ForecastConfigActivity).getGlanceIdBy(widgetId))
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
internal fun ForecastConfig(name: String, onDone: () -> Unit) {
    val c = Huecast.colors
    Column(
        Modifier.fillMaxSize().background(c.background).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(Tokens.Space.lg),
        verticalArrangement = Arrangement.spacedBy(Tokens.Space.xxl),
    ) {
        Text(name, style = HuecastType.title, color = c.text)
        Tip("Touch the chart", "On the medium size, touching the chart switches between hours and days. Touching anywhere else opens Huecast.")
        Tip("Resize it", "Touch and hold the widget on your Home Screen, then drag its edges. A larger widget shows more, a smaller one only the essentials.")
        PrimaryButton("Add widget", onDone, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Tip(title: String, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(Tokens.Space.sm)) {
        Text(title, style = HuecastType.heading, color = Huecast.colors.text)
        Text(text, style = HuecastType.body, color = Huecast.colors.textSecondary)
    }
}
