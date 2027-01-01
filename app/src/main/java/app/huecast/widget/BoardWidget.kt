package app.huecast.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import app.huecast.MainActivity
import app.huecast.R
import app.huecast.graph
import kotlinx.coroutines.launch

private const val SWAP = "app.huecast.SWAP_BOARD"

/**
 * This moment on the left, the forecast on the right, drawn on one bitmap. Made without Glance, which starts a background
 * session before it answers a touch.
 */
object BoardWidget {
    private fun swapped(context: Context) = context.getSharedPreferences("board", Context.MODE_PRIVATE)
    private fun days(context: Context, id: Int) = swapped(context).getBoolean("$id", false)

    fun ids(context: Context): IntArray = AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, BoardWidgetReceiver::class.java))

    fun swap(context: Context, id: Int) = swapped(context).edit().putBoolean("$id", !days(context, id)).apply()

    fun forget(context: Context, ids: IntArray) = swapped(context).edit().apply { ids.forEach { remove("$it") } }.apply()

    /** Draws [ids] with the stored forecast at once, and again if there was a newer one to fetch. */
    suspend fun update(context: Context, ids: IntArray = ids(context)) {
        if (ids.isEmpty()) return
        val stored = WidgetData.load(context, fetch = false)
        if (stored != null) draw(context, ids, stored)
        val fresh = WidgetData.load(context)
        if (fresh == null || fresh.bundle !== stored?.bundle) draw(context, ids, fresh)
    }

    suspend fun drawStored(context: Context, id: Int) = draw(context, intArrayOf(id), WidgetData.load(context, fetch = false))

    private fun draw(context: Context, ids: IntArray, model: WidgetModel?) {
        val manager = AppWidgetManager.getInstance(context)
        for (id in ids) manager.updateAppWidget(id, views(context, id, model, manager.getAppWidgetOptions(id)))
    }

    private fun views(context: Context, id: Int, model: WidgetModel?, options: Bundle): RemoteViews {
        fun at(w: String, h: String) = view(context, id, model, options.getInt(w).toFloat(), options.getInt(h).toFloat())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            @Suppress("DEPRECATION")
            val sizes = options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES).orEmpty().distinct()
            if (sizes.isNotEmpty()) return RemoteViews(sizes.associateWith { view(context, id, model, it.width, it.height) })
        }
        return RemoteViews(
            at(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT),
            at(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT),
        )
    }

    /** One widget at [w] by [h] dp. Touching the forecast swaps hours and days, and the rest opens the app. */
    internal fun view(context: Context, id: Int, model: WidgetModel?, w: Float, h: Float): RemoteViews {
        val density = context.resources.displayMetrics.density
        val days = days(context, id)
        val bitmap = Bitmap.createBitmap((w * density).toInt().coerceAtLeast(1), (h * density).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val drawing = BoardDrawing(context, Canvas(bitmap).apply { scale(density, density) }, !isNight(context), textScale(context), w, h)
        val said = drawing.draw(model, days)
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return RemoteViews(context.packageName, R.layout.widget_board).apply {
            setImageViewBitmap(R.id.board_image, bitmap)
            setContentDescription(R.id.board_image, said)
            setOnClickPendingIntent(R.id.board_image, open)
            val swaps = model != null && !drawing.both && !drawing.alone
            setViewVisibility(R.id.board_forecast, if (swaps) View.VISIBLE else View.GONE)
            if (!swaps) return@apply
            val left = if (drawing.stacked) 0f else drawing.forecastLeft
            val top = if (drawing.stacked) drawing.forecastTop else 0f
            setViewPadding(R.id.board_forecast, (left * density).toInt(), (top * density).toInt(), 0, 0)
            setContentDescription(R.id.board_swap, if (days) "Show hours" else "Show days")
            val swap = Intent(context, BoardWidgetReceiver::class.java).setAction(SWAP).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            setOnClickPendingIntent(R.id.board_swap, PendingIntent.getBroadcast(context, id, swap, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        }
    }
}

class BoardWidgetReceiver : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != SWAP) return super.onReceive(context, intent)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        BoardWidget.swap(context, id)
        draw(context, intArrayOf(id))
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        draw(context, ids)
        WidgetScheduler.refreshNow(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = draw(context, intArrayOf(id))

    override fun onDeleted(context: Context, ids: IntArray) = BoardWidget.forget(context, ids)

    private fun draw(context: Context, ids: IntArray) {
        val pending = goAsync()
        context.graph.scope.launch {
            try {
                ids.forEach { BoardWidget.drawStored(context, it) }
            } finally {
                pending.finish()
            }
        }
    }
}
