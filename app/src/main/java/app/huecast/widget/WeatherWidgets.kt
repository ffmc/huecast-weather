package app.huecast.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Paint
import android.graphics.Typeface
import android.text.format.DateFormat
import android.util.DisplayMetrics
import android.util.TypedValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.LocalContext
import androidx.glance.layout.size
import app.huecast.domain.Condition
import app.huecast.domain.DayPoint
import app.huecast.domain.ForecastDay
import app.huecast.domain.HourPoint
import app.huecast.domain.Outlook
import app.huecast.domain.Signal
import app.huecast.domain.ColorSet
import app.huecast.domain.TimeFormat
import app.huecast.domain.UnitFormatter
import app.huecast.domain.WeatherBundle
import app.huecast.domain.forecastDays
import app.huecast.graph
import app.huecast.ui.theme.Tokens
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

// ---- data ----

/** What a widget renders: a forecast trimmed to "from now on", plus display preferences. */
class WidgetModel(
    val bundle: WeatherBundle,
    val now: Long,
    val units: UnitFormatter,
    val time: TimeFormat,
    val palette: ColorSet = ColorSet.Standard,
    val light: Boolean = false,
    val hiddenSignals: Set<Signal> = emptySet(),
) {
    val hours: List<HourPoint> = bundle.hourly.filter { it.time + 3600 > now }
    val days: List<ForecastDay> = forecastDays(bundle, now)

    /** Current conditions, or the forecast for this hour if the data is old. */
    val stale = now - bundle.fetchedAt > 90 * 60
    val temperature: Double = if (stale) hours.firstOrNull()?.temperature ?: bundle.current.temperature else bundle.current.temperature
    val condition: Condition = if (stale) hours.firstOrNull()?.condition ?: bundle.current.condition else bundle.current.condition
    val isDay: Boolean = if (stale) hours.firstOrNull()?.isDay ?: bundle.current.isDay else bundle.current.isDay
    val today: DayPoint? = days.firstOrNull()?.point
    val feelsLike: Double? = if (stale) null else bundle.current.feelsLike
    val outlook: Outlook by lazy { Outlook.of(bundle, now, units, time, hiddenSignals) }
}

object WidgetData {
    /** [fetch] false returns what is cached, however old, without waiting on the network. */
    suspend fun load(context: Context, fetch: Boolean = true): WidgetModel? {
        val g = context.graph
        val place = g.settings.chosenWidgetPlace() ?: g.settings.lastLocation.first() ?: g.settings.savedPlaces.first().firstOrNull() ?: return null
        val now = System.currentTimeMillis() / 1000
        val cached = g.repository.cached(place)
        val bundle = if (fetch && (cached == null || now - cached.fetchedAt > 60 * 60 || cached.stripHours.isEmpty())) {
            withTimeoutOrNull(20_000) { runCatching { g.repository.weather(place) }.getOrNull() } ?: cached
        } else cached
        bundle ?: return null
        return WidgetModel(
            bundle = bundle,
            now = now,
            units = UnitFormatter(g.settings.current().units),
            time = TimeFormat(bundle.utcOffsetSeconds, DateFormat.is24HourFormat(context)),
            palette = g.settings.current().colorSet,
            hiddenSignals = g.settings.current().hiddenSignals,
            light = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_YES,
        )
    }
}

// ---- text and icon sizes ----

/**
 * The system font size. [rows] is the font scale, for the heights of rows, so they grow with their text. Android scales
 * large text less than small text, so [dp] gives the drawn size of a text.
 */
internal class TextScale(val rows: Float, private val metrics: DisplayMetrics) {
    /** Up to [LARGE] the plain scale is close enough. Above it a text never counts as smaller than at [LARGE], so a larger font never adds anything. */
    fun dp(sp: Int): Float = if (rows <= LARGE) sp * rows else maxOf(sp * LARGE, TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp.toFloat(), metrics) / metrics.density)

    /** The scale of a text of [sp]. */
    fun of(sp: Int): Float = if (rows <= LARGE) rows else dp(sp) / sp
}

internal const val LARGE = 1.3f

@Composable
internal fun textScale() = textScale(LocalContext.current)

internal fun textScale(context: Context) = context.resources.let { TextScale(it.configuration.fontScale.coerceAtLeast(1f), it.displayMetrics) }

internal fun isNight(context: Context) = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

/** Measured at 100 px, because letter widths are rounded at small sizes. */
internal fun textWidth(text: String, fs: TextScale, size: Int = Tokens.Widget.metricSize, medium: Boolean = false) = Paint().apply {
    textSize = 100f
    if (medium) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
}.measureText(text) * fs.dp(size) / 100

internal val REFRESH_KEY = longPreferencesKey("refreshed")
