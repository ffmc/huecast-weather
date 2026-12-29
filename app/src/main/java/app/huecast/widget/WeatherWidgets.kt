package app.huecast.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.format.DateFormat
import android.util.DisplayMetrics
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.background
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.RowScope
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import app.huecast.MainActivity
import app.huecast.R
import app.huecast.domain.Condition
import app.huecast.domain.DayPoint
import app.huecast.domain.GlanceChart
import app.huecast.domain.HourPoint
import app.huecast.domain.IconSet
import app.huecast.domain.Outlook
import app.huecast.domain.RainScale
import app.huecast.domain.Signal
import app.huecast.domain.TempPalette
import app.huecast.domain.TempStrip
import app.huecast.domain.TimeFormat
import app.huecast.domain.UnitFormatter
import app.huecast.domain.UnitSystem
import app.huecast.domain.WeatherBundle
import app.huecast.domain.europeanAqiLabel
import app.huecast.domain.lineBottom
import app.huecast.domain.lineYs
import app.huecast.domain.runs
import app.huecast.domain.smoothSegments
import app.huecast.domain.tempStrip
import app.huecast.graph
import app.huecast.ui.components.DAY_PARTS
import app.huecast.ui.components.stripStops
import app.huecast.ui.icons.WeatherIconPainter
import app.huecast.ui.theme.DarkHuecast
import app.huecast.ui.theme.LightHuecast
import app.huecast.ui.theme.Tokens
import app.huecast.ui.theme.WeatherPalette
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

// ---- data ----

/** What a widget renders: a forecast trimmed to "from now on", plus display preferences. */
class WidgetModel(
    val bundle: WeatherBundle,
    val now: Long,
    val units: UnitFormatter,
    val time: TimeFormat,
    val palette: TempPalette = TempPalette.Current,
    val iconSet: IconSet = IconSet.Soft,
    /** A plain dark or light background instead of the weather sky; [light] picks which. */
    val plain: Boolean = false,
    val light: Boolean = false,
    val hiddenSignals: Set<Signal> = emptySet(),
    val glanceChart: GlanceChart = GlanceChart.Auto,
) {
    val hours: List<HourPoint> = bundle.hourly.filter { it.time + 3600 > now }
    val days: List<DayPoint> = bundle.daily.filter { it.date + 86400 > now }

    /** Current conditions, or the forecast for this hour if the data is old. */
    val stale = now - bundle.fetchedAt > 90 * 60
    val temperature: Double = if (stale) hours.firstOrNull()?.temperature ?: bundle.current.temperature else bundle.current.temperature
    val condition: Condition = if (stale) hours.firstOrNull()?.condition ?: bundle.current.condition else bundle.current.condition
    val isDay: Boolean = if (stale) hours.firstOrNull()?.isDay ?: bundle.current.isDay else bundle.current.isDay
    val today: DayPoint? = days.firstOrNull()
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
            palette = g.settings.current().tempPalette,
            iconSet = g.settings.current().iconSet,
            hiddenSignals = g.settings.current().hiddenSignals,
            glanceChart = g.settings.current().glanceChart,
            plain = !g.settings.current().widgetWeatherBackground,
            light = !g.settings.current().widgetWeatherBackground &&
                (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_YES,
        )
    }
}

// ---- theme ----

/** Text and mark colours: white on the weather sky and on dark, dark ink on the light plain background. */
private object Ink {
    @Volatile var light = false
    /** The app's own surface behind the widget, instead of the sky. */
    @Volatile var plain = false
    /** A clear daytime sky, nearly the same blue as the rain bars. */
    @Volatile var blueSky = false

    private val mode get() = if (light) LightHuecast else DarkHuecast
    val main get() = if (!plain) Tokens.Widget.inkSky else if (light) Tokens.Widget.inkLight else Tokens.Widget.inkDark
    /** On a sky every text is white, because nothing fainter stays readable there. */
    val secondary get() = if (!plain) Tokens.Widget.inkSky else if (light) Tokens.Widget.inkSecondaryLight else Tokens.Widget.inkSecondaryDark
    val bar get() = if (blueSky) Tokens.Widget.rainOnSky else mode.rain.toArgb()
    /** Rain icons. */
    val precip get() = if (plain) mode.rain.toArgb() else Tokens.Widget.rainOnSky
    val precipText get() = if (plain) mode.rain.toArgb() else main
    val sun get() = mode.sun.toArgb()
    /** Chart rules, dividers and the hours of a strip without a forecast. */
    val rule get() = if (plain) mode.border.toArgb() else ColorUtils.setAlphaComponent(main, 0x55)
}

private fun provider(argb: Int) = ColorProvider(Color(argb), Color(argb))

private object W {
    val text get() = provider(Ink.main)
    val secondary get() = provider(Ink.secondary)
    val precip get() = provider(Ink.precip)
    val precipText get() = provider(Ink.precipText)

    fun style(size: Int, color: androidx.glance.unit.ColorProvider = text, weight: FontWeight = FontWeight.Normal) =
        TextStyle(
            color = color,
            fontSize = size.sp,
            fontWeight = weight,
            fontFamily = FontFamily.SansSerif,
        )
}

private fun painter(set: IconSet) =
    WeatherIconPainter(WeatherIconPainter.style(set, if (Ink.light) WeatherIconPainter.Surface.Light else WeatherIconPainter.Surface.Widget))

private fun icon(condition: Condition, isDay: Boolean, px: Int, set: IconSet = IconSet.Soft): ImageProvider =
    ImageProvider(painter(set).bitmap(px, condition, isDay))

/** The icon without its empty margins, so its drawing can be sized to match text. */
private fun croppedIcon(condition: Condition, isDay: Boolean, painter: WeatherIconPainter): Bitmap {
    val px = 192
    val bmp = painter.bitmap(px, condition, isDay)
    val pixels = IntArray(px * px).also { bmp.getPixels(it, 0, px, 0, 0, px, px) }
    val drawn = pixels.indices.filter { pixels[it] ushr 24 > 24 }
    val x = drawn.minOf { it % px }
    val y = drawn.first() / px
    return Bitmap.createBitmap(bmp, x, y, drawn.maxOf { it % px } - x + 1, drawn.last() / px - y + 1)
}

/** The app's temperature strip as a bitmap: Glance cannot draw gradients itself. */
private fun stripImage(strip: TempStrip, widthDp: Int, palette: TempPalette): ImageProvider {
    val k = 3f
    val w = widthDp * k
    val h = Tokens.Chart.meter * k
    val top = (STRIP_HEIGHT * k - h) / 2
    val bmp = Bitmap.createBitmap(w.toInt(), (STRIP_HEIGHT * k).toInt(), Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val hour = w / 24
    strip.rain.forEach {
        val y = top + h + Tokens.Space.xxs.value * k
        p.color = Ink.bar
        c.drawRoundRect(RectF(it.first * hour, y, (it.last + 1) * hour, y + RAIN_LINE * k), k, k, p)
    }
    val half = Tokens.Chart.stripGap * k / 2
    val end = h / 2
    val inner = Tokens.Chart.stripInnerRadius * k
    c.clipPath(
        Path().apply {
            for (i in 0..3) {
                val left = if (i == 0) end else inner
                val right = if (i == 3) end else inner
                addRoundRect(
                    RectF(i * 6 * hour + if (i > 0) half else 0f, top, (i + 1) * 6 * hour - if (i < 3) half else 0f, top + h),
                    floatArrayOf(left, left, right, right, right, right, left, left), Path.Direction.CW,
                )
            }
        },
    )
    val temps = strip.softened()
    val stops = stripStops(temps, null, palette)
    val gradient = LinearGradient(0f, 0f, w, 0f, stops.map { it.second.toArgb() }.toIntArray(), stops.map { it.first }.toFloatArray(), Shader.TileMode.CLAMP)
    temps.indices.groupBy { temps[it] != null }.forEach { (known, hours) ->
        p.color = if (known) Ink.main else Ink.rule
        p.shader = if (known) gradient else null
        hours.runs().forEach { c.drawRect(it.first * hour, top, (it.last + 1) * hour, top + h, p) }
    }
    return ImageProvider(bmp)
}

/** Rain bars, one per column, on a fixed scale where [full] mm fills the lane, each with its amount written above it. */
private fun rainBars(mm: List<Double>, labels: List<String>, full: Double, widthDp: Int, heightDp: Int, fs: TextScale): ImageProvider {
    val k = 3f
    val w = (widthDp * k).toInt().coerceAtLeast(2)
    val h = (heightDp * k).toInt().coerceAtLeast(2)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = Ink.rule
    c.drawRect(0f, h - Tokens.Chart.rule * k, w.toFloat(), h.toFloat(), p)
    val col = w.toFloat() / mm.size
    val bw = minOf(Tokens.Chart.barMaxWidth * k, col - 8 * k)
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = fs.dp(Tokens.Widget.axisSize) * k
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    val label = text.textSize + Tokens.Chart.labelGap * k
    mm.forEachIndexed { i, v ->
        val x = (i + 0.5f) * col
        val top = if (v > 0) h - RainScale.barHeight(v, full, h.toFloat(), k, label) else h - Tokens.Chart.rule * k
        if (v > 0) {
            p.color = Ink.bar
            val r = minOf(Tokens.Chart.barRadius * k, (h - top) / 2)
            c.drawRoundRect(RectF(x - bw / 2, top, x + bw / 2, h.toFloat()), r, r, p)
        }
        text.color = if (v > 0) Ink.main else Ink.secondary
        c.drawText(labels[i], x, top - Tokens.Chart.labelGap * k, text)
    }
    return ImageProvider(bmp)
}

/**
 * One weather icon per column, as one bitmap so it spans the columns evenly. Each series is a smooth line; a second
 * one (the lows) has its numbers below it. Two series too short for lines become the numbers alone. [axis] draws a
 * thin line along the bottom, to set the temperatures apart from the rain below.
 */
private fun lineChart(
    icons: List<Pair<Condition, Boolean>>, lines: List<List<Double>>, temps: List<List<Double>>,
    labels: List<List<String>>, widthDp: Int, heightDp: Int, palette: TempPalette, minRange: Double, iconSet: IconSet, axis: Boolean, fs: TextScale,
): ImageProvider {
    val k = 3f
    val w = (widthDp * k).toInt().coerceAtLeast(2)
    val h = (heightDp * k).toInt().coerceAtLeast(2)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val n = icons.size
    val col = w.toFloat() / n
    val xs = List(n) { (it + 0.5f) * col }
    val low = lines.size > 1
    val numbersOnly = low && heightDp < LINES_HEIGHT.sc(fs)
    val number = fs.dp(Tokens.Widget.valueSize)
    val digits = number * DIGIT_HEIGHT
    // The number above the highest point stays clear of the icons, so a low chart has smaller ones.
    val aboveLine = digits + 9 + ICON_CLEAR
    val crowded = !low && heightDp - 1 - CHART_ICON - aboveLine < MIN_LINE
    val iconSize = (if (numbersOnly || crowded) CHART_ICON_SMALL else CHART_ICON) * k
    val painter = painter(iconSet)
    icons.forEachIndexed { i, (condition, isDay) ->
        c.save()
        c.translate(xs[i] - iconSize / 2, 1 * k)
        painter.draw(c, iconSize, iconSize, condition, isDay)
        c.restore()
    }
    if (axis) {
        p.color = Ink.rule
        c.drawRect(0f, h - Tokens.Chart.rule * k, w.toFloat(), h.toFloat(), p)
    }
    val t = Paint(Paint.ANTI_ALIAS_FLAG)
    t.textSize = number * k
    t.textAlign = Paint.Align.CENTER
    t.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    if (numbersOnly) {
        labels.forEachIndexed { li, row ->
            t.color = if (li == 0) Ink.main else Ink.secondary
            for (i in 0 until n) c.drawText(row[i], xs[i], iconSize + (9 + digits + (number + 1) * li) * k, t)
        }
        return ImageProvider(bmp)
    }

    val top = minOf(iconSize + (1 + aboveLine) * k, h - 4 * k)
    val room = (if (low) number + 12 else if (axis) 9f else 5f) * k
    val ys = lineYs(lines, top, if (axis) lineBottom(top, h.toFloat(), room) else maxOf(h - room, top), minRange)
    lines.indices.forEach { li ->
        val y = ys[li]
        val path = Path().apply {
            moveTo(xs[0], y[0])
            smoothSegments(xs, y).forEach { cubicTo(it.x1, it.y1, it.x2, it.y2, it.x, it.y) }
        }
        val colors = temps[li].map { WeatherPalette.temperature(it, palette).toArgb() }
        // Each line is drawn on its own layer, so clearing around its dots leaves the other line alone.
        val layer = c.saveLayer(null, null)
        p.style = Paint.Style.STROKE
        p.strokeWidth = Tokens.Chart.line * k
        p.strokeCap = Paint.Cap.ROUND
        p.color = colors[0]
        if (n > 1) p.shader = LinearGradient(xs.first(), 0f, xs.last() + 1f, 0f, colors.toIntArray(), FloatArray(n) { (xs[it] - xs.first()) / (xs.last() - xs.first() + 1f) }, Shader.TileMode.CLAMP)
        c.drawPath(path, p)
        p.shader = null
        p.style = Paint.Style.FILL
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        for (i in 0 until n) c.drawCircle(xs[i], y[i], Tokens.Chart.dotGap * k, p)
        p.xfermode = null
        t.color = if (li == 0) Ink.main else Ink.secondary
        for (i in 0 until n) {
            p.color = colors[i]
            c.drawCircle(xs[i], y[i], Tokens.Chart.dot * k, p)
            c.drawText(labels[li][i], xs[i], if (li == 0) y[i] - 9 * k else y[i] + (8 + digits) * k, t)
        }
        c.restoreToCount(layer)
    }
    return ImageProvider(bmp)
}

// ---- widgets ----

/** Current weather and the next hours, resizable: the layout is picked from its current size. */
open class HuecastWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    protected open val daily = false

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // The first tap after an idle spell starts here, so show the cache now; the effect below refreshes it.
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
            Frame(model, state[SWAPPED_KEY] ?: false)
        }
    }

    @Composable
    fun Frame(model: WidgetModel?, swapped: Boolean = false) {
        val size = LocalSize.current
        Ink.light = model?.plain == true && model.light
        Ink.plain = model?.plain == true
        Ink.blueSky = model != null && !model.plain && model.isDay &&
            model.condition in setOf(Condition.Clear, Condition.MostlyClear)
        val w = (size.width.value * 2).toInt().coerceAtLeast(2)
        val h = (size.height.value * 2).toInt().coerceAtLeast(2)
        val sky = if (model?.plain == true) SkyBackground.plain(w, h, 48f, model.light)
        else SkyBackground.bitmap(w, h, 48f, model?.condition ?: Condition.PartlyCloudy, model?.isDay ?: true)
        Box(GlanceModifier.fillMaxSize().clickable(actionStartActivity<MainActivity>())) {
            Image(ImageProvider(sky), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxSize())
            Box(GlanceModifier.fillMaxSize().padding(horizontal = Tokens.Widget.paddingHorizontal.dp, vertical = Tokens.Widget.paddingVertical.dp)) {
                CompositionLocalProvider(LocalFs provides textScale()) {
                    if (model == null) Empty() else Content(model, daily, swapped)
                }
            }
        }
    }

    @Composable
    private fun Empty() {
        Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
            Image(icon(Condition.PartlyCloudy, true, 96), contentDescription = null, modifier = GlanceModifier.size(40.dp))
            Spacer(GlanceModifier.height(6.dp))
            Text("Open Huecast to set up", style = W.style(Tokens.Widget.metricSize, W.secondary).copy(textAlign = TextAlign.Center))
        }
    }
}

/** Current weather and the coming days. */
class DailyWidget : HuecastWidget() {
    override val daily = true
}

@Composable
private fun PlaceLine(m: WidgetModel, height: Int = hourRowFor(LocalFs.current)) {
    Row(GlanceModifier.fillMaxWidth().height(height.dp), verticalAlignment = Alignment.CenterVertically) {
        if (m.bundle.place.isCurrentLocation) {
            IconSlot { Image(ImageProvider(R.drawable.ic_near_me), contentDescription = "Current location", colorFilter = ColorFilter.tint(W.text), modifier = GlanceModifier.size(12.dp)) }
            Spacer(GlanceModifier.width(3.dp))
        }
        Text(
            m.bundle.place.name,
            style = W.style(Tokens.Widget.valueSize, weight = FontWeight.Medium),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight(),
        )
    }
}

private const val DAY_ROW = 28
private const val DAY_ICON = 24
private const val DAY_MARK = 12
private const val DAY_GAP = 8
private const val DAY_BAR = 34
/** The bar's own padding, and its least width beside wind or humidity. */
private const val BAR_PADDING = 6
private const val WIDE_DAY_BAR = 72 + 2 * BAR_PADDING
private const val DAYS_GAP = 8
/** The strip with room for its rain line, and as much above it to keep it level with the text. */
private const val STRIP_HEIGHT = 14
private const val RAIN_LINE = 2
private const val PARTS_ROW = 14
/** The icons hang into the empty top of the first row, midway between the line above and the strip. */
private const val PARTS_DROP = 4
private const val DAY_LANE = 48
private const val DAY_LANE_GAP = 10
/** For the three-column layout, where the chart may be lower. */
private const val LOW_LINES = 92
private const val LOW_LANE = 40
private const val LOW_LANE_GAP = 8
private const val DAY_TOP_GAP = 12
private const val ICON_SLOT = 20
private const val GAP = 8
private const val MIN_CHART = 74
private const val LANE = 40
private const val GUTTER = 18
private const val TIGHT_LANE = 34
private const val TIGHT_CHART = 60
private const val MIN_COLUMN = 38
/** The most the rows of metrics are apart. */
private const val MAX_ROW = 30
private const val HOUR_COLUMN = 42

private val CHART_ICON = Tokens.Widget.weatherIcons[1]
private val CHART_ICON_SMALL = Tokens.Widget.weatherIcons[2]
/** Below this the day chart has no room for its two lines. */
private const val LINES_HEIGHT = 84
/** Between the weather icons and the number above the highest point. */
private const val ICON_CLEAR = 7
/** From the highest point to the axis; a lower chart takes the small icons. */
private const val MIN_LINE = 22
/** Height of a digit as a share of the text size. */
private const val DIGIT_HEIGHT = 0.72f

/** The left column: its icons keep their size when the text grows. */
private fun leftWidth(fs: TextScale) = 45 + kotlin.math.ceil(71 * fs.of(Tokens.Widget.metricSize)).toInt()

/** The width inside a widget of 330 dp, from which Huecast Hourly always shows hours. */
private const val HOURS_FROM = 330 - 2 * Tokens.Widget.paddingHorizontal

/** The left column without the amount of rain: as wide as its widest metric. */
private fun narrowLeft(m: WidgetModel, fs: TextScale) =
    TodayLines(m, Int.MAX_VALUE, fs, amount = false).run { all.values.filter { it.icon != R.drawable.ic_sunrise }.maxOf { it.width(first(it), fs) } }

/** Added to the left column once four columns still fit beside it, so a two-digit rain amount keeps its line. */
private const val LEFT_EXTRA = 8

/** The height from which the day chart has room for rain bars without squeezing its two temperature lines. */
private fun dayBarsHeight(fs: TextScale) = hourRowFor(fs) + maxOf(104, LINES_HEIGHT.sc(fs)) + DAY_LANE_GAP + DAY_LANE.sc(fs) + DAY_LANE_GAP / 2 + valueRowFor(fs)

/** The least height of the day chart in the three-column layout, with or without rain bars. */
private fun lowChartHeight(bars: Boolean, fs: TextScale) =
    hourRowFor(fs) + LOW_LINES.sc(fs) + valueRowFor(fs) + if (bars) LOW_LANE_GAP + LOW_LANE.sc(fs) + LOW_LANE_GAP / 2 else 0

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
internal fun textScale() = LocalContext.current.resources.let { TextScale(it.configuration.fontScale.coerceAtLeast(1f), it.displayMetrics) }

private val LocalFs = compositionLocalOf<TextScale> { error("No text scale") }

internal fun Int.sc(fs: TextScale) = kotlin.math.ceil(this * fs.rows).toInt()
private fun hourRowFor(fs: TextScale) = maxOf(22, 16.sc(fs))
private fun valueRowFor(fs: TextScale) = kotlin.math.ceil(20 * fs.of(Tokens.Widget.metricSize)).toInt()

@Composable
private fun Cell(height: Int, content: @Composable () -> Unit) {
    Box(GlanceModifier.fillMaxWidth().height(height.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun MeasureIcon(res: Int, color: androidx.glance.unit.ColorProvider, name: String, size: Int = 16) {
    Image(ImageProvider(res), contentDescription = name, colorFilter = ColorFilter.tint(color), modifier = GlanceModifier.size(size.dp))
}

internal fun metricName(icon: Int) = when (icon) {
    R.drawable.ic_feels -> "Feels like"
    R.drawable.ic_high -> "High"
    R.drawable.ic_low -> "Low"
    R.drawable.ic_wind -> "Wind"
    R.drawable.ic_rain -> "Chance of rain"
    R.drawable.ic_precip -> "Rain amount"
    R.drawable.ic_humidity -> "Humidity"
    R.drawable.ic_leaf -> "Air quality"
    R.drawable.ic_sunrise -> "Sunrise"
    R.drawable.ic_sunset -> "Sunset"
    else -> "UV index"
}

/** Every icon in the left column is centred in a slot of one width, so icons and texts line up. */
@Composable
private fun IconSlot(content: @Composable () -> Unit) {
    Box(GlanceModifier.width(ICON_SLOT.dp), contentAlignment = Alignment.Center) { content() }
}

/** One metric, or two that share a line, each behind its own icon. */
private class TodayMetric(
    val icon: Int, val color: androidx.glance.unit.ColorProvider, val text: String,
    val icon2: Int = 0, val color2: androidx.glance.unit.ColorProvider = color, val text2: String = "",
)

/** Measured at 100 px, because letter widths are rounded at small sizes. */
internal fun textWidth(text: String, fs: TextScale, size: Int = Tokens.Widget.metricSize, medium: Boolean = false) = Paint().apply {
    textSize = 100f
    if (medium) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
}.measureText(text) * fs.dp(size) / 100

private fun windText(m: WidgetModel) = "${UnitFormatter.arrow(m.bundle.current.windDirection)} ${m.units.wind(m.bundle.current.windSpeed)}"

private fun rainAmount(m: WidgetModel, mm: Double) = shortAmount(m, mm) + if (m.units.system == UnitSystem.Imperial) "in" else "mm"

/** Everything the widgets can say about today, by icon. */
private fun todayMetrics(m: WidgetModel): Map<Int, TodayMetric> = buildList {
    fun temperature(t: Double) = provider(WeatherPalette.temperature(t, m.palette).toArgb())
    m.feelsLike?.let { add(TodayMetric(R.drawable.ic_feels, temperature(it), m.units.temp(it))) }
    m.today?.let { add(TodayMetric(R.drawable.ic_high, temperature(it.tempMax), m.units.temp(it.tempMax), R.drawable.ic_low, temperature(it.tempMin), m.units.temp(it.tempMin))) }
    add(TodayMetric(R.drawable.ic_wind, W.secondary, windText(m)))
    m.today?.let { add(TodayMetric(R.drawable.ic_rain, W.precip, "${it.precipProbability}%", R.drawable.ic_precip, text2 = rainAmount(m, it.precipSum))) }
    add(TodayMetric(R.drawable.ic_humidity, W.precip, "${m.bundle.current.humidity}%"))
    m.bundle.air?.europeanAqi?.let { aqi ->
        add(TodayMetric(R.drawable.ic_leaf, provider(WeatherPalette.aqi(aqi).toArgb()), "$aqi · ${europeanAqiLabel(aqi).replace("Extremely poor", "Extreme")}"))
    }
    m.today?.takeIf { it.sunrise > 0 }?.let {
        add(TodayMetric(R.drawable.ic_sunrise, provider(Ink.sun), m.time.clock(it.sunrise), R.drawable.ic_sunset, text2 = m.time.clock(it.sunset)))
    }
}.associateBy { it.icon }

/** The second icon starts [first] after the first text, so lines of two metrics form columns. */
@Composable
private fun MetricLine(x: TodayMetric, height: Int, first: Int) {
    Row(GlanceModifier.height(height.dp), verticalAlignment = Alignment.CenterVertically) {
        IconSlot { MeasureIcon(x.icon, x.color, metricName(x.icon)) }
        Spacer(GlanceModifier.width(3.dp))
        if (x.icon2 == 0) Text(x.text, style = W.style(Tokens.Widget.metricSize), maxLines = 1)
        else {
            Text(x.text, style = W.style(Tokens.Widget.metricSize), maxLines = 1, modifier = GlanceModifier.width(first.dp))
            MeasureIcon(x.icon2, x.color2, metricName(x.icon2))
            Spacer(GlanceModifier.width(3.dp))
            Text(x.text2, style = W.style(Tokens.Widget.metricSize), maxLines = 1)
        }
    }
}

/** Between the first text of a pair and the second icon. */
private const val PAIR_GAP = 6

private fun TodayMetric.width(first: Int, fs: TextScale) =
    ICON_SLOT + 3 + if (icon2 == 0) textWidth(text, fs).toInt() + 2 else first + 19 + textWidth(text2, fs).toInt() + 2

/** Today's metrics as lines of at most [width], in the order they are shown. */
private class TodayLines(m: WidgetModel, val width: Int, val fs: TextScale, amount: Boolean = true, private val roomy: Int = width) {
    private val complete = todayMetrics(m)
    val all = complete.mapValues { (icon, x) -> if (icon == R.drawable.ic_rain && !amount) TodayMetric(x.icon, x.color, x.text) else x }
    /** The low and the rain amount share a column; only a wider text, such as 100% or a clock time, pushes its own line out. */
    private val column = maxOf(textWidth("88%", fs), all[R.drawable.ic_high]?.let { textWidth(it.text, fs) } ?: 0f)
    fun first(x: TodayMetric) = maxOf(column, textWidth(x.text, fs)).toInt() + PAIR_GAP

    /** A pair that is too wide is split, so nothing is cut off. */
    fun split(x: TodayMetric, width: Int = this.width) =
        if (x.icon2 == 0 || x.width(first(x), fs) <= width) listOf(x) else listOf(TodayMetric(x.icon, x.color, x.text), TodayMetric(x.icon2, x.color2, x.text2))

    /** Rows to make room for, as in the [roomy] column. A missing amount of rain counts too, as a smaller font may show it. */
    fun count(icon: Int) = complete[icon]?.let { split(it, roomy).size } ?: 0
    fun shown(icons: Set<Int>) = all.values.filter { it.icon in icons }.map { split(it) }.flatMap { l ->
        val fitting = l.filter { it.width(first(it), fs) <= width }
        // The chance of rain also says something without its amount.
        if (fitting.size == l.size || l[0].icon == R.drawable.ic_rain && fitting.firstOrNull() === l[0]) fitting else emptyList()
    }
}

/** One thing a larger widget adds. */
private sealed interface Step
private class Grow(val size: LeftSize) : Step
private class Show(val metric: Int) : Step
private class Days(val count: Int) : Step

private val highLow = Show(R.drawable.ic_high)
private val rain = Show(R.drawable.ic_rain)
private val feels = Show(R.drawable.ic_feels)
private val wind = Show(R.drawable.ic_wind)
private val humidity = Show(R.drawable.ic_humidity)
private val air = Show(R.drawable.ic_leaf)
private val sun = Show(R.drawable.ic_sunrise)

private val hourlySteps =
    listOf(highLow, rain, Grow(LeftSize.Low), feels, Grow(LeftSize.Snug), Grow(LeftSize.Full), wind) + (2..7).map(::Days) + listOf(humidity, air, sun)
/** At the largest fonts the first days come before the wind, or a large widget would have none. */
private val largeFontSteps = hourlySteps.filter { it !== wind }.let { steps -> steps.indexOfFirst { it is Days }.let { steps.take(it + 1) + wind + steps.drop(it + 1) } }
/** Beside the day chart, the same without the list of days. */
private val besideSteps = hourlySteps.filter { it !is Days }
private val dailySteps = listOf(
    highLow, rain, Days(2), feels, Days(3), wind, Grow(LeftSize.Low), Days(4), Grow(LeftSize.Snug), humidity, Grow(LeftSize.Full), air, sun,
)

/** What fits in a height. */
private class Fit(val size: LeftSize, val metrics: Set<Int>, val days: Int)

/**
 * The longest start of [steps] that fits in [height], so a larger widget only ever adds. A step that is too wide for the
 * widget still takes its height: a wider widget, which can show it, must have room for everything seen here.
 */
private fun fit(steps: List<Step>, height: Int, lines: TodayLines): Fit {
    var fit = Fit(LeftSize.Tiny, emptySet(), 0)
    for (step in steps) {
        val next = when (step) {
            is Grow -> Fit(step.size, fit.metrics, fit.days)
            is Show -> Fit(fit.size, fit.metrics + step.metric, fit.days)
            is Days -> Fit(fit.size, fit.metrics, step.count)
        }
        val rows = next.metrics.sumOf(lines::count)
        if (next.size.height(lines.fs, rows) + daysHeight(next.days, lines.fs) > height) break
        fit = next
    }
    return fit
}

/** [parts] is the row of icons above the strips. Choosing the days always counts it, so a wider widget that gains it keeps its days. Large fonts have no room for it. */
private fun daysHeight(days: Int, fs: TextScale, parts: Boolean = true) = if (days > 0) DAYS_GAP + (if (parts && fs.rows <= LARGE) PARTS_ROW else 0) + days * DAY_ROW.sc(fs) else 0

/** Today's metrics below the temperature, evenly spaced. Spare height goes above them [besideChart], to keep the last row level with the chart's, and below them otherwise. */
@Composable
private fun TodayMetrics(shown: List<TodayMetric>, lines: TodayLines, height: Int, besideChart: Boolean) {
    if (shown.isEmpty()) return
    // At the largest fonts the chart's last row is taller than these, so only its own height keeps the two level.
    val valueRow = valueRowFor(lines.fs).let { if (besideChart && lines.fs.rows > LARGE) it else minOf(it, height / shown.size) }
    val row = minOf(((height - valueRow / 2f) / (shown.size - 0.5f)).toInt(), MAX_ROW.sc(lines.fs))
    val last = minOf(height - row * (shown.size - 1), (row + valueRow) / 2 + 1)
    // Glance caps a Column at 10 children.
    Column(GlanceModifier.fillMaxWidth().height(height.dp)) {
        if (besideChart) Spacer(GlanceModifier.defaultWeight())
        shown.dropLast(1).chunked(5).forEach { some -> Column { some.forEach { MetricLine(it, row, lines.first(it)) } } }
        Box(GlanceModifier.height(last.dp), contentAlignment = Alignment.BottomStart) { shown.last().let { MetricLine(it, minOf(valueRow, last), lines.first(it)) } }
    }
}

/** The height above which [metrics] would be more than [MAX_ROW] apart. */
private fun spreadHeight(size: LeftSize, metrics: Int, fs: TextScale) = (size.height(fs) + MAX_ROW.sc(fs) * (metrics - 0.5f) + valueRowFor(fs) / 2f).toInt()

/** Today's metrics in three columns, for the top of the tallest Huecast Daily. */
private class TodayGrid(m: WidgetModel, private val fs: TextScale) {
    private val all = todayMetrics(m)
    private val sun = all[R.drawable.ic_sunrise]
    private val uv = m.bundle.current.uvIndex
    val columns = listOf(
        listOf(all[R.drawable.ic_feels], all[R.drawable.ic_high], all[R.drawable.ic_wind]),
        listOf(all[R.drawable.ic_rain], all[R.drawable.ic_humidity], all[R.drawable.ic_leaf]),
        listOf(
            TodayMetric(R.drawable.ic_uv, provider(WeatherPalette.uv(uv).toArgb()), "UV ${uv.roundToInt()}"),
            sun?.let { TodayMetric(it.icon, it.color, it.text) }, sun?.let { TodayMetric(it.icon2, it.color2, it.text2) },
        ),
    )
    fun first(x: TodayMetric) = textWidth(x.text, fs).toInt() + PAIR_GAP
    val widths = columns.map { column -> column.maxOf { x -> x?.width(first(x), fs) ?: 0 } }
}

/** The top of the tallest Huecast Daily: place and temperature, then today's metrics in three columns. */
@Composable
private fun CompleteTop(m: WidgetModel, grid: TodayGrid, height: Int, width: Int) {
    val fs = LocalFs.current
    val size = tempSize(m, LeftSize.Full, width)
    val row = (height - size.height(fs)) / 3
    val spare = (width - grid.widths.sum()) / 2
    Column(GlanceModifier.fillMaxWidth().height(height.dp)) {
        PlaceLine(m, size.place.sc(fs))
        TempLine(m, size, width)
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth()) {
            grid.columns.forEachIndexed { i, cells ->
                Column(GlanceModifier.width((grid.widths[i] + if (i < 2) spare else 0).dp)) {
                    cells.forEach { x -> if (x == null) Spacer(GlanceModifier.height(row.dp)) else MetricLine(x, row, grid.first(x)) }
                }
            }
        }
    }
}

/** Measures of the temperature and its icon, each as a share of the text size. */
internal class TempShape(m: WidgetModel, painter: WeatherIconPainter = painter(m.iconSet)) {
    val art = croppedIcon(m.condition, m.isDay, painter)
    private val paint = Paint().apply { textSize = 100f }
    private val zero = Rect().also { paint.getTextBounds("0", 0, 1, it) }
    val text = paint.measureText(m.units.temp(m.temperature)) / 100
    val digits = zero.height() / 100f
    val above = (zero.top - paint.fontMetrics.top) / 100
    /** The same in a [TightText]. */
    val tightAbove = (zero.top - paint.fontMetrics.ascent) / 100
    val icon = digits * art.width / art.height
    val width = text + TEMP_GAP + icon
}

/** Android scales large text less than small text, so the font scale alone would be wrong for the temperature. */
@Composable
internal fun spToDp(sp: Int) = LocalContext.current.resources.displayMetrics.let { TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp.toFloat(), it) / it.density }

/** [largest], or the first step below it at which the temperature and its icon fit in [width]. */
@Composable
private fun tempSize(m: WidgetModel, largest: LeftSize, width: Int): LeftSize {
    val shape = TempShape(m)
    return LeftSize.entries.drop(largest.ordinal).firstOrNull { shape.width * spToDp(it.font) <= width } ?: LeftSize.Tiny
}

/** One line of text in [argb], without the space Android adds above and below it. */
@Composable
internal fun TightText(layout: Int, text: String, sp: Int, argb: Int) = AndroidRemoteViews(
    RemoteViews(LocalContext.current.packageName, layout).apply {
        setTextViewText(R.id.text, text)
        setTextViewTextSize(R.id.text, TypedValue.COMPLEX_UNIT_SP, sp.toFloat())
        setTextColor(R.id.text, argb)
    },
)

/** The temperature with the condition icon beside it, as tall as the digits and level with them. */
@Composable
internal fun TempLine(m: WidgetModel, size: LeftSize, width: Int, fs: TextScale = LocalFs.current, shape: TempShape = TempShape(m), color: androidx.glance.unit.ColorProvider = W.text, tight: Int? = null) {
    val unit = spToDp(size.font)
    // Only at the smallest size with a large font does the icon have to give way.
    val iconWidth = minOf(shape.icon * unit, width - (shape.text + TEMP_GAP) * unit - 1)
    val iconHeight = iconWidth * shape.art.height / shape.art.width
    // A set height, because the text brings padding of its own that would push the rows below off the widget.
    Row(GlanceModifier.height(size.temp(fs).dp)) {
        if (tight != null) TightText(R.layout.widget_tight_temperature, m.units.temp(m.temperature), size.font, tight)
        else Text(m.units.temp(m.temperature), style = W.style(size.font, color), maxLines = 1)
        Spacer(GlanceModifier.width((TEMP_GAP * unit).dp))
        // Three digits at the largest fonts leave no room for the icon.
        if (iconWidth >= 1) Column {
            Spacer(GlanceModifier.height(((if (tight != null) shape.tightAbove else shape.above) * unit + (shape.digits * unit - iconHeight) / 2).dp))
            Image(ImageProvider(shape.art), contentDescription = m.condition.label, modifier = GlanceModifier.size(iconWidth.dp, iconHeight.dp))
        }
    }
}

private const val TEMP_GAP = 0.14f

/** Row heights and temperature size of the current conditions, roomiest first. */
internal enum class LeftSize(val place: Int, val temp: Int, val row: Int) {
    Full(22, 55, 20),
    Snug(20, 46, 18),
    Low(20, 38, 17),
    Tiny(18, 32, 16);

    val font get() = Tokens.Widget.temperatureSizes[ordinal]
    fun temp(fs: TextScale) = kotlin.math.ceil(temp * fs.of(font)).toInt()
    /** The place and the temperature, with [metrics] rows below. */
    fun height(fs: TextScale, metrics: Int = 0) = kotlin.math.ceil((place + metrics * row) * fs.rows + temp * fs.of(font)).toInt()
}

/** Place, temperature and [TodayMetrics]. */
@Composable
private fun CurrentColumn(m: WidgetModel, modifier: GlanceModifier, height: Int, lines: TodayLines, fit: Fit, besideChart: Boolean) {
    val fs = LocalFs.current
    val size = tempSize(m, fit.size, lines.width)
    Column(modifier) {
        PlaceLine(m, size.place.sc(fs))
        TempLine(m, size, lines.width)
        TodayMetrics(lines.shown(fit.metrics), lines, height - size.height(fs), besideChart)
    }
}

private class ChartRow(val cells: List<String>, val colors: List<androidx.glance.unit.ColorProvider>, val icon: Int, val name: String)

/**
 * Header labels, icons with temperature line(s), rain bars when [lane] is given, then rows of values. A left column
 * holds the row icons. [laneGap] is extra space above the bars, and half of it below.
 */
@Composable
private fun Chart(
    labels: List<String>, icons: List<Pair<Condition, Boolean>>, lines: List<List<Double>>, temps: List<List<Double>>,
    lineLabels: List<List<String>>, rows: List<ChartRow>,
    modifier: GlanceModifier, height: Int, widthDp: Int, palette: TempPalette, minRange: Double, iconSet: IconSet,
    lane: List<Double>? = null, laneLabels: List<String> = emptyList(), laneFull: Double = RainScale.HOUR_MAX, gutter: Int = 0, laneHeight: Int? = null, laneGap: Int = 0,
) {
    val fs = LocalFs.current
    val hourRow = hourRowFor(fs)
    val valueRow = valueRowFor(fs)
    val laneH = if (lane != null) laneHeight ?: LANE.sc(fs) else 0
    val gap = if (lane != null) laneGap else 0
    val chart = (height - hourRow - laneH - gap - gap / 2 - valueRow * rows.size).coerceAtLeast(30)
    Row(modifier) {
        if (gutter > 0) {
            Column(GlanceModifier.width(gutter.dp).fillMaxHeight()) {
                Cell(hourRow) {}
                Cell(chart) {}
                Spacer(GlanceModifier.height((laneH + gap + gap / 2).dp))
                rows.forEach { r -> Cell(valueRow) { MeasureIcon(r.icon, if (r.icon == R.drawable.ic_wind) W.secondary else W.precip, r.name) } }
            }
        }
        Column(GlanceModifier.defaultWeight().fillMaxHeight()) {
            Row(GlanceModifier.fillMaxWidth().height(hourRow.dp)) {
                labels.forEach { l ->
                    Box(GlanceModifier.defaultWeight().fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Text(l, style = W.style(Tokens.Widget.smallSize, W.secondary), maxLines = 1)
                    }
                }
            }
            Image(
                lineChart(icons, lines, temps, lineLabels, widthDp - gutter, chart, palette, minRange, iconSet, axis = lane != null || rows.isNotEmpty(), fs),
                contentDescription = icons.joinToString { it.first.label },
                contentScale = ContentScale.FillBounds,
                modifier = GlanceModifier.fillMaxWidth().height(chart.dp),
            )
            if (lane != null) {
                if (gap > 0) Spacer(GlanceModifier.height(gap.dp))
                Image(
                    rainBars(lane, laneLabels, laneFull, widthDp - gutter, laneH, fs),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = GlanceModifier.fillMaxWidth().height(laneH.dp),
                )
                if (gap > 0) Spacer(GlanceModifier.height((gap / 2).dp))
            }
            rows.forEach { r ->
                Row(GlanceModifier.fillMaxWidth().height(valueRow.dp)) {
                    r.cells.forEachIndexed { i, text ->
                        Box(GlanceModifier.defaultWeight().fillMaxHeight(), contentAlignment = Alignment.Center) {
                            Text(text, style = W.style(Tokens.Widget.metricSize, r.colors[i]), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/** The narrowest column that keeps [texts], of size [size], apart from their neighbours. */
private fun column(texts: List<String>, size: Int, fs: TextScale) = (texts.maxOfOrNull { textWidth(it, fs, size) } ?: 0f).toInt() + 5

private fun hourLabel(m: WidgetModel, time: Long, short: Boolean) = if (short) m.time.shortHour(time) else m.time.hour(time)

private fun hourColumn(m: WidgetModel, fs: TextScale, short: Boolean = false) = m.hours.drop(1).take(6).let { hours ->
    maxOf(MIN_COLUMN, column(hours.map { hourLabel(m, it.time, short) }, Tokens.Widget.smallSize, fs), column(hours.map { "${it.precipProbability}%" }, Tokens.Widget.metricSize, fs))
}

private fun dayColumn(m: WidgetModel, fs: TextScale) = m.days.drop(1).take(6).let { days ->
    maxOf(MIN_COLUMN, column(days.map { m.time.weekday(it.date + 12 * 3600) }, Tokens.Widget.smallSize, fs), column(days.map { "${it.precipProbability}%" }, Tokens.Widget.metricSize, fs))
}

private fun amount(m: WidgetModel, mm: Double) = if (mm > 0) m.units.precip(mm).substringBefore(' ') else "0"

private fun minRange(m: WidgetModel) = if (m.units.system == UnitSystem.Imperial) 9.0 else 5.0

/** The next hours (the current one is on the left). With [block], rain amount bars with the chance below. */
@Composable
private fun HourChart(m: WidgetModel, modifier: GlanceModifier, count: Int, height: Int, showWind: Boolean, block: Boolean, showPop: Boolean, widthDp: Int, tightLane: Int?, short: Boolean) {
    val hours = m.hours.drop(1).take(count)
    if (hours.isEmpty()) return
    val rows = buildList {
        if (block || showPop) add(ChartRow(hours.map { "${it.precipProbability}%" }, hours.map { if (it.precipProbability >= 20) W.precipText else W.secondary }, R.drawable.ic_rain, "Chance of rain by hour"))
        if (showWind) add(ChartRow(hours.map { "${UnitFormatter.arrow(it.windDirection)}${m.units.windValue(it.windSpeed)}" }, hours.map { W.secondary }, R.drawable.ic_wind, "Wind by hour"))
    }
    Chart(
        hours.map { hourLabel(m, it.time, short) }, hours.map { it.condition to it.isDay },
        listOf(hours.map { m.units.tempValue(it.temperature).toDouble() }), listOf(hours.map { it.temperature }),
        listOf(hours.map { m.units.temp(it.temperature) }), rows, modifier, height, widthDp, m.palette, minRange(m), m.iconSet,
        // A dry spell gets no empty chart; the line takes the space.
        lane = if (block && hours.any { it.precipitation > 0 }) hours.map { it.precipitation } else null,
        laneLabels = hours.map { amount(m, it.precipitation) },
        gutter = GUTTER, laneHeight = tightLane,
    )
}

/**
 * The days from tomorrow, as today is in the block beside or above: icons over lines of highs and lows, then the
 * chance of rain. With enough height, and rain to show, the amounts are bars above the chance.
 */
@Composable
private fun DayChart(m: WidgetModel, modifier: GlanceModifier, count: Int, height: Int, widthDp: Int, stacked: Boolean = false) {
    val fs = LocalFs.current
    val showRain = height - hourRowFor(fs) - valueRowFor(fs) >= 64
    val days = m.days.drop(1).take(count)
    val low = height < dayBarsHeight(fs)
    val bars = (!low || stacked && height >= lowChartHeight(true, fs)) && days.any { isWet(m, it) }
    if (days.isEmpty()) return
    val rows = if (!showRain) emptyList() else listOf(
        ChartRow(days.map { "${it.precipProbability}%" }, days.map { if (it.precipProbability >= 20) W.precipText else W.secondary }, R.drawable.ic_rain, "Chance of rain by day"),
    )
    Chart(
        days.map { m.time.weekday(it.date + 12 * 3600) }, days.map { it.condition to true },
        listOf(days.map { m.units.tempValue(it.tempMax).toDouble() }, days.map { m.units.tempValue(it.tempMin).toDouble() }),
        listOf(days.map { it.tempMax }, days.map { it.tempMin }),
        listOf(days.map { m.units.temp(it.tempMax) }, days.map { m.units.temp(it.tempMin) }), rows, modifier, height, widthDp, m.palette, minRange(m), m.iconSet,
        lane = if (bars) days.map { it.precipSum } else null, laneLabels = days.map { shortAmount(m, it.precipSum) }, laneFull = RainScale.DAY_MAX,
        gutter = GUTTER, laneHeight = (if (low) LOW_LANE else DAY_LANE).sc(fs), laneGap = if (low) LOW_LANE_GAP else DAY_LANE_GAP,
    )
}

private fun isWet(m: WidgetModel, day: DayPoint) = shortAmount(m, day.precipSum) != "0"

/** Inches go without the leading zero. */
private fun shortAmount(m: WidgetModel, mm: Double) = when {
    mm <= 0 -> "0"
    m.units.system == UnitSystem.Imperial -> amount(m, mm).replace("0.", ".")
    else -> amount(m, mm)
}

internal val REFRESH_KEY = longPreferencesKey("refreshed")
/** Whether this widget shows the other widget's chart. */
internal val SWAPPED_KEY = booleanPreferencesKey("swapped")
private val DAILY_PARAM = ActionParameters.Key<Boolean>("daily")

class SwapChartAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        updateAppWidgetState(context, glanceId) { it[SWAPPED_KEY] = !(it[SWAPPED_KEY] ?: false) }
        (if (parameters[DAILY_PARAM] == true) DailyWidget() else HuecastWidget()).update(context, glanceId)
    }
}

/** A column of the day rows: one icon with a value for each day. */
private class DayColumn(val icon: Int, val name: String, val values: List<String>, val width: Int)

/**
 * What the rows of [days] have room for in [width]. The name, icon, low and high are always there; then come the bar, the
 * chance of rain, the wind, the date and the humidity, which leave from the end. The bar takes the width that is left.
 */
private class DayColumns(m: WidgetModel, val days: List<DayPoint>, width: Int, private val fs: TextScale, chanceOnly: Boolean = false) {
    private fun wide(texts: List<String>, size: Int = Tokens.Widget.valueSize) = (texts.maxOfOrNull { textWidth(it, fs, size, medium = true) } ?: 0f).toInt() + 3
    private fun column(icon: Int, name: String, values: List<String>) = DayColumn(icon, name, values, DAY_MARK + 3 + wide(values, Tokens.Widget.smallSize) + DAY_GAP)
    private val names = days.map { if (it === m.today) "Today" else m.time.weekday(it.date + 12 * 3600) }
    private val dated = days.mapIndexed { i, d -> "${names[i]} ${m.time.dayOfMonth(d.date + 12 * 3600)}" }
    private val rain = column(R.drawable.ic_rain, "Chance of rain by day", days.map { "${it.precipProbability}%" })
    private val wind = column(R.drawable.ic_wind, "Wind by day", days.map { "${m.units.windValue(it.windMax)}" })
    private val humidity = days.mapNotNull { it.humidity }.takeIf { it.size == days.size }?.let { all -> column(R.drawable.ic_humidity, "Humidity by day", all.map { "$it%" }) }
    val degrees = wide(days.flatMap { listOf(m.units.temp(it.tempMin), m.units.temp(it.tempMax)) })
    private val room = width - wide(names) - (DAY_ICON + 6) - 2 * degrees
    val fits = room >= DAY_GAP
    val showBar = room >= DAY_BAR
    private val withWind = rain.width + wind.width + WIDE_DAY_BAR
    private val withDate = withWind + wide(dated) - wide(names)
    val columns = when {
        chanceOnly && room >= rain.width + DAY_BAR -> listOf(rain)
        humidity != null && room >= withDate + humidity.width -> listOf(rain, wind, humidity)
        room >= withWind -> listOf(rain, wind)
        room >= rain.width + DAY_BAR -> listOf(rain)
        else -> emptyList()
    }
    val labels = if (room >= withDate) dated else names
    val labelWidth = wide(labels)
    val strips = days.map { tempStrip(it.date, m.bundle.stripHours) }
    val barStart = labelWidth + DAY_ICON + 6 + columns.sumOf { it.width } + degrees + BAR_PADDING
    val barWidth = width - barStart - BAR_PADDING - degrees
    val showParts = fs.rows <= LARGE && barWidth >= 4 * DAY_MARK && strips.any { !it.empty }
}

@Composable
private fun DayRows(m: WidgetModel, c: DayColumns) {
    val rowH = DAY_ROW.sc(LocalFs.current)
    Box(GlanceModifier.fillMaxWidth()) {
        // Glance caps a Column at 10 children, so the day rows get their own.
        Column(GlanceModifier.fillMaxWidth().padding(top = (if (c.showParts) PARTS_ROW else 0).dp)) {
            c.days.forEachIndexed { i, d ->
                Row(GlanceModifier.fillMaxWidth().height(rowH.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(c.labels[i], style = W.style(Tokens.Widget.valueSize, weight = FontWeight.Medium), modifier = GlanceModifier.width(c.labelWidth.dp), maxLines = 1)
                    Box(GlanceModifier.size((DAY_ICON + 6).dp, DAY_ICON.dp), contentAlignment = Alignment.CenterStart) {
                        Image(icon(d.condition, true, 108, m.iconSet), contentDescription = d.condition.label, modifier = GlanceModifier.size(DAY_ICON.dp))
                    }
                    // Glance caps a Row at 10 children.
                    c.columns.forEach { x ->
                        // Low chances are greyed on a plain background.
                        val color = if (x.icon != R.drawable.ic_rain) W.secondary else if (d.precipProbability >= 20) W.precipText else W.secondary
                        val iconColor = when {
                            x.icon == R.drawable.ic_wind -> W.secondary
                            x.icon == R.drawable.ic_rain && d.precipProbability < 20 && Ink.plain -> W.secondary
                            else -> W.precip
                        }
                        Row(GlanceModifier.width(x.width.dp), verticalAlignment = Alignment.CenterVertically) {
                            MeasureIcon(x.icon, iconColor, x.name, DAY_MARK)
                            Spacer(GlanceModifier.width(3.dp))
                            Text(x.values[i], style = W.style(Tokens.Widget.smallSize, color), maxLines = 1)
                        }
                    }
                    if (!c.showBar) Spacer(GlanceModifier.defaultWeight())
                    Text(
                        m.units.temp(d.tempMin),
                        style = W.style(Tokens.Widget.valueSize, W.secondary).copy(textAlign = TextAlign.End),
                        modifier = GlanceModifier.width(c.degrees.dp),
                        maxLines = 1,
                    )
                    if (!c.showBar) Spacer(GlanceModifier.width(DAY_GAP.dp))
                    if (c.showBar && c.strips[i].empty) Spacer(GlanceModifier.defaultWeight())
                    else if (c.showBar) Image(
                        stripImage(c.strips[i], c.barWidth, m.palette),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = GlanceModifier.defaultWeight().height(STRIP_HEIGHT.dp).padding(horizontal = BAR_PADDING.dp),
                    )
                    Text(
                        m.units.temp(d.tempMax),
                        style = W.style(Tokens.Widget.valueSize, weight = FontWeight.Medium),
                        modifier = GlanceModifier.width(c.degrees.dp),
                        maxLines = 1,
                    )
                }
            }
        }
        if (c.showParts) Row(GlanceModifier.fillMaxWidth().padding(top = PARTS_DROP.dp)) {
            Spacer(GlanceModifier.width(c.barStart.dp))
            Row(GlanceModifier.width(c.barWidth.dp)) {
                DAY_PARTS.forEach { (icon, name) ->
                    Box(GlanceModifier.defaultWeight(), contentAlignment = Alignment.Center) { MeasureIcon(icon, W.secondary, name, DAY_MARK) }
                }
            }
        }
    }
}

/**
 * Picks a layout from the widget's size and the font scale. What is shown comes from [fit], so it is the same choice in
 * every layout: a larger widget keeps everything a smaller one has.
 */
@Composable
private fun Content(m: WidgetModel, daily: Boolean, swapped: Boolean) {
    val fs = LocalFs.current
    val size: DpSize = LocalSize.current
    val height = size.height.value.toInt() - 2 * Tokens.Widget.paddingVertical
    val width = size.width.value.toInt() - 2 * Tokens.Widget.paddingHorizontal
    val roomy = leftWidth(fs) + LEFT_EXTRA
    val left = if (width >= roomy + GAP + GUTTER + LISTED_DAYS * dayColumn(m, fs)) roomy else leftWidth(fs)
    if (daily) DailyContent(m, width, height, left, TodayLines(m, minOf(width, left), fs), swapped) else HourlyContent(m, width, height, left, swapped)
}

/** The chart beside the current conditions, set apart with the width its columns do not need. A touch on it swaps hours and days. */
@Composable
private fun RowScope.Beside(air: Int, canSwap: Boolean, daily: Boolean, chart: @Composable () -> Unit) {
    Spacer(GlanceModifier.width((GAP + air).dp))
    val area = GlanceModifier.defaultWeight().fillMaxHeight()
    Box(if (canSwap) area.clickable(actionRunCallback<SwapChartAction>(actionParametersOf(DAILY_PARAM to daily))) else area) { chart() }
}

/** The hours and days that fit in [beside]. Both charts start after the same [air], so swapping them moves nothing. */
private class BesideFit(beside: Int, hourColumn: Int, dayColumn: Int) {
    private val hourWidth = maxOf(HOUR_COLUMN, hourColumn)
    private val dayColumns = (beside / dayColumn).coerceAtMost(6)
    val hours = (beside / hourWidth).coerceIn(2, 6)
    private val mostDays = if (dayColumns >= LISTED_DAYS) dayColumns else 2
    val days = minOf(mostDays, maxOf(hours, LISTED_DAYS))
    val air = (beside - maxOf(hours * hourWidth, mostDays * maxOf(HOUR_COLUMN, dayColumn))).coerceIn(0, 16)
}

@Composable
private fun RowScope.HoursBeside(m: WidgetModel, beside: Int, height: Int, column: Int, short: Boolean, wind: Boolean, canSwap: Boolean, daily: Boolean) {
    val fs = LocalFs.current
    val hourRow = hourRowFor(fs)
    val valueRow = valueRowFor(fs)
    val sizes = BesideFit(beside, column, dayColumn(m, fs))
    val tight = fs.rows > 1f && height < hourRow + MIN_CHART + LANE.sc(fs) + valueRow
    val lane = if (tight) TIGHT_LANE else LANE.sc(fs)
    val spare = height - hourRow - if (tight) TIGHT_CHART else MIN_CHART
    val block = spare >= lane + valueRow
    val showWind = wind && spare >= lane + 2 * valueRow
    val showPop = !block && height - hourRow - valueRow >= 64
    Beside(sizes.air, canSwap, daily) { HourChart(m, GlanceModifier.fillMaxSize(), sizes.hours, height, showWind, block, showPop, GUTTER + beside - sizes.air, if (tight) lane else null, short) }
}

@Composable
private fun RowScope.DaysBeside(m: WidgetModel, beside: Int, height: Int, hourColumn: Int, canSwap: Boolean, daily: Boolean) {
    val sizes = BesideFit(beside, hourColumn, dayColumn(m, LocalFs.current))
    Beside(sizes.air, canSwap, daily) { DayChart(m, GlanceModifier.fillMaxSize(), sizes.days, height, GUTTER + beside - sizes.air) }
}

/** Current conditions with the next hours to the right, when there is width, and the coming days below, when there is height. */
@Composable
private fun HourlyContent(m: WidgetModel, width: Int, height: Int, wide: Int, swapped: Boolean) {
    val fs = LocalFs.current
    val large = fs.rows > LARGE
    val short = large && width - wide - GAP - GUTTER < 2 * hourColumn(m, fs)
    val column = hourColumn(m, fs, short)
    // Where the hours would not fit at HOURS_FROM, the amount of rain leaves for them; narrower widgets leave it out too, so that growing never removes it.
    val withAmount = !large || (wide + GAP + GUTTER + 2 * hourColumn(m, fs, true)).let { it <= HOURS_FROM || it <= width }
    val left = if (withAmount || width < HOURS_FROM) wide else narrowLeft(m, fs)
    val lines = TodayLines(m, minOf(width, left), fs, withAmount, minOf(width, wide))
    val fit = fit(if (large) largeFontSteps else hourlySteps, height, lines)
    val days = DayColumns(m, m.days.take(fit.days), width, fs)
    val withDays = days.days.size >= 2 && days.fits
    val top = if (withDays) height - daysHeight(days.days.size, fs, days.showParts) else height
    val beside = width - left - GAP - GUTTER
    Column(GlanceModifier.fillMaxSize()) {
        if (beside < 2 * column || !withAmount && width < HOURS_FROM) CurrentColumn(m, GlanceModifier.fillMaxWidth().height(top.dp), top, lines, fit, besideChart = false)
        else {
            Row(GlanceModifier.fillMaxWidth().height(top.dp)) {
                CurrentColumn(m, GlanceModifier.width(left.dp).fillMaxHeight(), top, lines, fit, besideChart = true)
                val canSwap = !withDays && beside >= 2 * dayColumn(m, fs)
                // Days come before the wind by hour, so it waits until they are all there.
                if (canSwap && swapped) DaysBeside(m, beside, top, column, canSwap = true, daily = false)
                else HoursBeside(m, beside, top, column, short, wind = fit.days == 7, canSwap, daily = false)
            }
        }
        if (withDays) {
            Column(GlanceModifier.fillMaxWidth().height(DAYS_GAP.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(GlanceModifier.fillMaxWidth().height(Tokens.Chart.rule.dp).background(Color(Ink.rule), Color(Ink.rule))) {}
            }
            DayRows(m, days)
        }
    }
}

/**
 * Current conditions and the days from tomorrow: a chart beside them, a list below them where the chart would show fewer
 * days, or in the tallest widget a chart below them.
 */
@Composable
private fun DailyContent(m: WidgetModel, width: Int, height: Int, left: Int, lines: TodayLines, swapped: Boolean) {
    val fs = LocalFs.current
    val column = dayColumn(m, fs)
    val grid = TodayGrid(m, fs)
    val coming = m.days.drop(1).take(6)
    val rowsFitUntil = spreadHeight(tempSize(m, LeftSize.Full, lines.width), lines.shown(fit(besideSteps, height, lines).metrics).size, fs)
    val lowTop = LeftSize.Full.height(fs, 3)
    if (height > rowsFitUntil && height >= lowTop + DAY_TOP_GAP + lowChartHeight(coming.any { isWet(m, it) }, fs) && grid.widths.sum() <= width) {
        val top = if (height >= 150.sc(fs) + DAY_TOP_GAP + dayBarsHeight(fs)) 150.sc(fs) else lowTop
        val chart = height - top - DAY_TOP_GAP
        Column(GlanceModifier.fillMaxSize()) {
            CompleteTop(m, grid, top, width)
            Spacer(GlanceModifier.height(DAY_TOP_GAP.dp))
            DayChart(m, GlanceModifier.fillMaxWidth().height(chart.dp), ((width - GUTTER) / column).coerceAtMost(6), chart, width, stacked = true)
        }
        return
    }
    val listed = fit(dailySteps, height, lines)
    val beside = width - left - GAP - GUTTER
    val columns = (beside / column).coerceAtMost(6)
    // The chart that replaces the list in a wider widget has no wind, so the list has none to lose.
    val days = DayColumns(m, m.days.drop(1).take(listed.days), width, fs, chanceOnly = true)
    val withDays = days.days.size >= 2 && days.fits
    if (columns >= LISTED_DAYS || columns >= 2 && !withDays) {
        val short = fs.rows > LARGE && beside < 2 * hourColumn(m, fs)
        val hour = hourColumn(m, fs, short)
        val canSwap = beside >= 2 * hour
        Row(GlanceModifier.fillMaxSize()) {
            CurrentColumn(m, GlanceModifier.width(left.dp).fillMaxHeight(), height, lines, if (columns >= LISTED_DAYS) fit(besideSteps, height, lines) else listed, besideChart = true)
            if (canSwap && swapped) HoursBeside(m, beside, height, hour, short, wind = false, canSwap = true, daily = true)
            else DaysBeside(m, beside, height, hour, canSwap, daily = true)
        }
        return
    }
    val block = if (withDays) height - daysHeight(days.days.size, fs, days.showParts) else height
    Column(GlanceModifier.fillMaxSize()) {
        CurrentColumn(m, GlanceModifier.fillMaxWidth().height(block.dp), block, lines, listed, besideChart = false)
        if (withDays) {
            Spacer(GlanceModifier.height(DAYS_GAP.dp))
            DayRows(m, days)
        }
    }
}

/** The most days the list in Huecast Daily shows, and so the fewest a chart beside the current conditions must show. */
private const val LISTED_DAYS = 4

// ---- receivers ----

class DailyWidgetReceiver : HuecastWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DailyWidget()
}

open class HuecastWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HuecastWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetScheduler.refreshNow(context)
    }
}
