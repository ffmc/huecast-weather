package app.huecast.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.currentState
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import app.huecast.MainActivity
import app.huecast.graph

/** What is coming in the next 12 hours, drawn on one bitmap. */
class OutlookWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val first = WidgetData.load(context, fetch = false) ?: WidgetData.load(context)
        val settings = context.graph.settings
        provideContent {
            val current by settings.settings.collectAsState(initial = null)
            val state = currentState<Preferences>()
            var model by remember { mutableStateOf(first) }
            // A running session does not call provideGlance again, so reload here.
            LaunchedEffect(current, state[REFRESH_KEY]) {
                if (current != null) WidgetData.load(context)?.let { model = it }
            }
            val size = LocalSize.current
            val resources = LocalContext.current.resources
            val light = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK != Configuration.UI_MODE_NIGHT_YES
            val density = resources.displayMetrics.density
            val bitmap = Bitmap.createBitmap((size.width.value * density).toInt().coerceAtLeast(1), (size.height.value * density).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            val said = GlanceDrawing(LocalContext.current, Canvas(bitmap).apply { scale(density, density) }, light, textScale(), size.width.value, size.height.value).draw(model)
            Image(ImageProvider(bitmap), contentDescription = said, contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxSize().clickable(actionStartActivity<MainActivity>()))
        }
    }
}

class OutlookWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = OutlookWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetScheduler.refreshNow(context)
    }
}
