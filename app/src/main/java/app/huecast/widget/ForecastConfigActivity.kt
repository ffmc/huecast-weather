package app.huecast.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import app.huecast.R
import app.huecast.data.ThemeMode
import app.huecast.domain.TimeFormat
import app.huecast.domain.UnitFormatter
import app.huecast.domain.UnitSystem
import app.huecast.graph
import app.huecast.ui.components.HuecastCard
import app.huecast.ui.components.PrimaryButton
import app.huecast.ui.preview.SampleData
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastTheme
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens
import kotlinx.coroutines.launch

/** Shown when the Huecast widget is added: what a touch does and what each size shows. */
class ForecastConfigActivity : ComponentActivity() {
    private var theme by mutableStateOf<ThemeMode?>(null)
    private var model by mutableStateOf(sampleModel())
    private var saving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        // Leaving without the button cancels adding the widget.
        setResult(RESULT_CANCELED, result)
        lifecycleScope.launch {
            WidgetData.load(this@ForecastConfigActivity, fetch = false)?.let { model = it }
            theme = graph.settings.current().theme
        }
        setContent {
            val dark = when (theme ?: return@setContent) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            HuecastTheme(dark) {
                ForecastConfig(stringResource(R.string.board_widget_name), model) {
                    if (!saving) {
                        saving = true
                        lifecycleScope.launch {
                            // Android sends no first update to a widget with a setup screen.
                            BoardWidget().update(this@ForecastConfigActivity, GlanceAppWidgetManager(this@ForecastConfigActivity).getGlanceIdBy(widgetId))
                            setResult(RESULT_OK, result)
                            finish()
                        }
                    }
                }
            }
        }
    }
}

/** For the pictures, until the phone has a forecast of its own. */
internal fun sampleModel() = SampleData.rainy().let { WidgetModel(it, SampleData.NOW, UnitFormatter(UnitSystem.Metric), TimeFormat(it.utcOffsetSeconds, true)) }

@Composable
internal fun ForecastConfig(name: String, model: WidgetModel, onDone: () -> Unit) {
    val c = Huecast.colors
    Column(Modifier.fillMaxSize().background(c.background).safeDrawingPadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(Tokens.Space.lg),
            verticalArrangement = Arrangement.spacedBy(Tokens.Space.md),
        ) {
            Text(name, style = HuecastType.titleLg, color = c.text, modifier = Modifier.semantics { heading() })
            Guide("Touch it", "Try it here: touch the forecast.") { TouchPicture(model) }
            Guide("Resize it", "Touch and hold the widget on your Home Screen, then drag a dot.") { SizePictures(model) }
        }
        PrimaryButton("Add widget", onDone, Modifier.fillMaxWidth().padding(Tokens.Space.lg))
    }
}

@Composable
private fun Guide(title: String, text: String, picture: @Composable () -> Unit) {
    HuecastCard(Modifier.fillMaxWidth()) {
        Text(title, style = HuecastType.heading, color = Huecast.colors.text, modifier = Modifier.semantics { heading() })
        Text(text, style = HuecastType.body, color = Huecast.colors.textSecondary)
        Spacer(Modifier.height(Tokens.Space.md))
        picture()
    }
}

/** The widget's own drawing of [w] by [h] dp, at [scale]. */
@Composable
private fun Picture(model: WidgetModel, days: Boolean, w: Float, h: Float, scale: Float = 1f, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val light = !Huecast.colors.isDark
    Canvas(modifier.size((w * scale).dp, (h * scale).dp)) {
        drawIntoCanvas {
            val canvas = it.nativeCanvas
            canvas.save()
            canvas.scale(density * scale, density * scale)
            BoardDrawing(context, canvas, light, TextScale(1f, context.resources.displayMetrics), w, h).draw(model, days)
            canvas.restore()
        }
    }
}

/** A widget that reacts like the real one, with what each half does written below it. */
@Composable
private fun TouchPicture(model: WidgetModel) {
    var days by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints {
        val left = FORECAST_LEFT.dp
        val forecast = maxWidth - left
        Column(verticalArrangement = Arrangement.spacedBy(Tokens.Space.sm)) {
            Box {
                Picture(model, days, (left + forecast).value, MEDIUM_HEIGHT)
                Box(
                    Modifier.padding(start = left).width(forecast).height(MEDIUM_HEIGHT.dp)
                        .clickable(onClickLabel = if (days) "Show hours" else "Show days") { days = !days }
                        .semantics { contentDescription = if (days) "Forecast by day" else "Forecast by hour" },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Tokens.Space.sm)) {
                Zone("Opens Huecast", Modifier.width(left - Tokens.Space.sm))
                Zone(if (days) "Changes to hours" else "Changes to days", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Zone(text: String, modifier: Modifier) {
    val c = Huecast.colors
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Tokens.Space.xs)) {
        Box(Modifier.fillMaxWidth().height(Tokens.Space.xxs).background(c.textSecondary, CircleShape))
        Icon(painterResource(R.drawable.ic_touch), contentDescription = null, tint = c.text, modifier = Modifier.size(Tokens.Size.iconLg))
        Text(text, style = HuecastType.smallStrong, color = c.text, textAlign = TextAlign.Center)
    }
}

/** The three sizes at one scale, each with the dots that Android shows for resizing. */
@Composable
private fun SizePictures(model: WidgetModel) {
    BoxWithConstraints {
        val scale = (maxWidth.value - Tokens.Space.xl.value) / 2 / WIDE
        Row(horizontalArrangement = Arrangement.spacedBy(Tokens.Space.xl)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Tokens.Space.lg)) {
                Size(model, 164f, 76f, scale, "Small", "Now and the next hour")
                Size(model, WIDE, MEDIUM_HEIGHT, scale, "Medium", "Hours or days")
            }
            Box(Modifier.weight(1f)) { Size(model, WIDE, 340f, scale, "Large", "Hours and days together. A touch always opens Huecast") }
        }
    }
}

@Composable
private fun Size(model: WidgetModel, w: Float, h: Float, scale: Float, name: String, shows: String) {
    val c = Huecast.colors
    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(Tokens.Space.xs)) {
        Picture(model, false, w, h, scale, Modifier.drawWithContent {
            drawContent()
            val corner = CornerRadius((Tokens.Board.corner * scale).dp.toPx())
            drawRoundRect(c.text, cornerRadius = corner, style = Stroke(Tokens.Chart.rule.dp.toPx()))
            listOf(Offset(0f, center.y), Offset(size.width, center.y), Offset(center.x, 0f), Offset(center.x, size.height))
                .forEach { drawCircle(c.text, Tokens.Chart.meterMarker.dp.toPx(), it) }
        })
        Text(name, style = HuecastType.smallStrong, color = c.text, modifier = Modifier.padding(top = Tokens.Space.xs))
        Text(shows, style = HuecastType.small, color = c.textSecondary)
    }
}

private const val WIDE = 344f
private const val MEDIUM_HEIGHT = 170f
/** Where the forecast starts on the medium size. */
private val FORECAST_LEFT = Tokens.Widget.paddingHorizontal + 98 + Tokens.Space.md.value.toInt()
