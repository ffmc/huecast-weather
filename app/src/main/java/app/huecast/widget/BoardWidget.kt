package app.huecast.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import app.huecast.MainActivity
import app.huecast.graph

/** This moment on the left, the forecast on the right, drawn on one bitmap. */
class BoardWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val first = WidgetData.load(context, fetch = false) ?: WidgetData.load(context)
        val settings = context.graph.settings
        provideContent {
            val current by settings.settings.collectAsState(initial = null)
            val state = currentState<Preferences>()
            var model by remember { mutableStateOf(first) }
            LaunchedEffect(current, state[REFRESH_KEY]) {
                if (current != null) WidgetData.load(context)?.let { model = it }
            }
            Content(model, state[SWAPPED_KEY] ?: false)
        }
    }

    @Composable
    internal fun Content(model: WidgetModel?, days: Boolean) {
        val size = LocalSize.current
        val resources = LocalContext.current.resources
        val light = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK != Configuration.UI_MODE_NIGHT_YES
        val density = resources.displayMetrics.density
        val w = size.width.value
        val h = size.height.value
        val bitmap = Bitmap.createBitmap((w * density).toInt().coerceAtLeast(1), (h * density).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val drawing = BoardDrawing(LocalContext.current, Canvas(bitmap).apply { scale(density, density) }, light, textScale(), w, h)
        val description = drawing.draw(model, days)
        val open = GlanceModifier.clickable(actionStartActivity<MainActivity>())
        val swap = GlanceModifier.clickable(actionRunCallback<SwapBoardAction>()).semantics { contentDescription = if (days) "Show hours" else "Show days" }
        Box(GlanceModifier.fillMaxSize()) {
            Image(ImageProvider(bitmap), contentDescription = description, contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxSize())
            when {
                model == null || drawing.both || drawing.alone -> Box(open.fillMaxSize()) {}
                drawing.stacked -> Column(GlanceModifier.fillMaxSize()) {
                    Box(open.fillMaxWidth().height(drawing.forecastTop.dp)) {}
                    Box(swap.fillMaxWidth().defaultWeight()) {}
                }
                else -> Row(GlanceModifier.fillMaxSize()) {
                    Box(open.width(drawing.forecastLeft.dp).fillMaxHeight()) {}
                    Box(swap.defaultWeight().fillMaxHeight()) {}
                }
            }
        }
    }
}

class SwapBoardAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        updateAppWidgetState(context, glanceId) { it[SWAPPED_KEY] = !(it[SWAPPED_KEY] ?: false) }
        BoardWidget().update(context, glanceId)
    }
}

class BoardWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BoardWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetScheduler.refreshNow(context)
    }
}
