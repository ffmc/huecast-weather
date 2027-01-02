package app.huecast

import app.huecast.ui.components.Sky
import app.huecast.ui.components.Cell
import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.graphics.ColorUtils
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.huecast.domain.ColorSet
import app.huecast.ui.preview.SampleData
import app.huecast.ui.components.BoardColors
import app.huecast.widget.BoardDrawing
import app.huecast.widget.BoardWidget
import app.huecast.widget.TextScale
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xhdpi")
class BoardWidgetTest {
    @Test fun textInBlocksIsReadable() {
        val failures = mutableListOf<String>()
        for (light in listOf(true, false)) for (palette in ColorSet.entries) {
            val c = BoardColors(light, palette)
            fun check(name: String, text: Int, back: Int) {
                val contrast = ColorUtils.calculateContrast(text, back)
                if (contrast < 4.5) failures += "$name light=$light $palette %.2f".format(contrast)
            }
            for (back in listOf(c.background, c.quiet, c.cloud, c.overcast, c.storm)) check("block %08X".format(back), c.on(back), back)
            for (t in -20..45) {
                check("chart $t", c.chartText(t.toDouble(), c.shade(t.toDouble())), c.shade(t.toDouble()))
                check("low $t", c.chartText(t.toDouble(), c.faint(t.toDouble())), c.faint(t.toDouble()))
                check("temperature $t", c.temperatureText(t.toDouble()), c.background)
            }
            for (tenths in 0..600) check("rain $tenths", c.on(c.rain(tenths / 10.0)), c.rain(tenths / 10.0))
        }
        assertEquals("", failures.joinToString("\n"))
    }

    @Test fun sizes() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val model = widgetModel(SampleData.rainy())
        val sizes = listOf(164 to 76, 344 to 82, 164 to 164, 207 to 180, 254 to 164, 414 to 180, 344 to 252, 414 to 270, 344 to 340, 414 to 428)
        for (light in listOf(false, true)) for (font in listOf(1f, 1.3f)) {
            val sheet = Bitmap.createBitmap(1720, 4720, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(sheet).apply { scale(2f, 2f) }
            var y = 10f
            for ((w, h) in sizes) {
                for (days in listOf(false, true)) {
                    canvas.save()
                    canvas.translate(if (days) 435f else 10f, y)
                    BoardDrawing(context, canvas, light, TextScale(font, context.resources.displayMetrics), w.toFloat(), h.toFloat()).draw(model, days)
                    canvas.restore()
                }
                y += h + 10
            }
            sheet.captureRoboImage("screenshots/board_${if (light) "light" else "dark"}_${(font * 100).toInt()}.png")
        }
    }

    /** Sky and rain in one block, with the thunder icon kept on every colour and the chance leaving first. */
    @Test fun weatherBlocks() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val sheet = Bitmap.createBitmap(1540, 300, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet).apply { scale(3f, 3f) }
        for ((i, light) in listOf(false, true).withIndex()) {
            val colors = BoardColors(light, ColorSet.Standard)
            canvas.save()
            canvas.translate(0f, i * 50f)
            canvas.drawRect(0f, 0f, 514f, 50f, android.graphics.Paint().apply { color = colors.background })
            val painter = app.huecast.ui.components.BlockPainter(context, canvas, 12f).apply { c = colors }
            fun cell(sky: Sky, chance: Int, mm: Double, day: Boolean = true) = Cell("", sky, day, chance, mm, 0.0, 0, 0.0, null)
            listOf(
                cell(Sky.Clear, 0, 0.0), cell(Sky.Clear, 0, 0.0, false), cell(Sky.Partly, 0, 0.0), cell(Sky.Partly, 0, 0.0, false), cell(Sky.Cloudy, 0, 0.0), cell(Sky.Overcast, 0, 0.0), cell(Sky.Overcast, 65, 1.0),
                cell(Sky.Storm, 0, 0.0), cell(Sky.Storm, 40, 0.3), cell(Sky.Storm, 90, 60.0), Cell("", Sky.Overcast, true, 85, 2.0, 0.0, 0, 0.0, null, snow = true),
            ).forEachIndexed { k, it -> painter.weatherBlock(it, 4f + k * 44, 14f, 42f, 22f) }
            painter.weatherBlock(cell(Sky.Storm, 90, 60.0), 4f + 11 * 44, 14f, 20f, 22f)
            canvas.restore()
        }
        sheet.captureRoboImage("screenshots/weather_blocks.png")
    }

    /** Every level of cloud, now and in the hours, with the word in a block and on the smallest sizes. */
    @Test fun clouds() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val sheet = Bitmap.createBitmap(1560, 1160, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet).apply { scale(2f, 2f); drawColor(0xFF777777.toInt()) }
        val skies = listOf(2 to 50, 3 to 75, 3 to 100, 0 to 0)
        val b = SampleData.rainy()
        skies.forEachIndexed { i, (code, cover) ->
            val bundle = b.copy(
                current = b.current.copy(weatherCode = code, cloudCover = cover),
                hourly = b.hourly.mapIndexed { k, h -> skies[(i + k) % 4].let { h.copy(weatherCode = it.first, cloudCover = it.second, precipitation = 0.0, precipProbability = 0) } },
            )
            for ((j, light) in listOf(false, true).withIndex()) {
                var y = 6f + j * 288
                for (height in listOf(176f, 84f)) {
                    canvas.save()
                    canvas.translate(6f + i * 194, y)
                    BoardDrawing(context, canvas, light, TextScale(1f, context.resources.displayMetrics), 186f, height).draw(widgetModel(bundle, light = light), false)
                    canvas.restore()
                    y += height + 8
                }
            }
        }
        sheet.captureRoboImage("screenshots/board_clouds.png")
    }

    /** The picture in the phone's widget list: copy it to res/drawable-nodpi/board_widget_preview.png. */
    @Test fun preview() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val image = Bitmap.createBitmap(1080, 510, Bitmap.Config.ARGB_8888)
        BoardDrawing(context, Canvas(image).apply { scale(3f, 3f) }, false, TextScale(1f, context.resources.displayMetrics), 360f, 170f).draw(widgetModel(SampleData.rainy()), false)
        image.captureRoboImage("screenshots/board_preview.png")
    }

    @Test fun winds() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val bundle = SampleData.rainy()
        val sheet = Bitmap.createBitmap(1720, 1160, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet).apply { scale(2f, 2f) }
        listOf(0.0, 10.0, 25.0, 45.0, 70.0, 95.0).forEachIndexed { i, kmh ->
            val model = widgetModel(
                bundle.copy(
                    current = bundle.current.copy(windSpeed = if (i == 3) 20.0 else kmh, windGust = kmh, weatherCode = listOf(0, 2, 3, 61, 95, 73)[i], precipitation = if (i > 2) 3.0 else 0.0),
                    hourly = bundle.hourly.map { it.copy(windSpeed = kmh, windGust = kmh) },
                ),
            )
            canvas.save()
            canvas.translate(10f + 425 * (i % 2), 10f + 190 * (i / 2))
            BoardDrawing(context, canvas, i % 4 < 2, TextScale(1f, context.resources.displayMetrics), 414f, 180f).draw(model, false)
            canvas.restore()
        }
        sheet.captureRoboImage("screenshots/board_winds.png")
    }

    private fun windy(gust: Double, lull: Int? = null) = SampleData.rainy().let { b ->
        val codes = listOf(0, 2, 63, 95, 73, 3)
        b.copy(
            hourly = b.hourly.mapIndexed { i, h ->
                val code = codes[i % 6]
                val wet = code > 3
                h.copy(weatherCode = code, precipitation = if (wet) 2.0 else 0.0, precipProbability = if (wet) 85 else 0, windGust = if (i == lull) 0.0 else gust)
            },
            daily = b.daily.map { it.copy(gustMax = gust) }, later = b.later.map { it.copy(windGust = gust) },
        )
    }

    /** Strong wind changes every size that shows a forecast: it never leaves for lack of room. */
    @Test fun strongWindShowsOnEverySize() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val missing = mutableListOf<String>()
        val (calm, strong) = listOf(0.0, 70.0).map { widgetModel(windy(it)) }
        for (font in listOf(1f, 1.3f, 2f)) for (w in listOf(140, 182, 250, 344, 414)) for (h in listOf(64, 76, 84, 110, 140, 176, 230, 340, 428)) for (days in listOf(false, true)) {
            var alone = false
            fun pixels(model: app.huecast.widget.WidgetModel): IntArray {
                val image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                BoardDrawing(context, Canvas(image), false, TextScale(font, context.resources.displayMetrics), w.toFloat(), h.toFloat()).run { draw(model, days); alone = this.alone }
                return IntArray(w * h).also { image.getPixels(it, 0, w, 0, 0, w, h) }
            }
            if (pixels(calm).contentEquals(pixels(strong)) && !alone) missing += "$w x $h at $font, days $days"
        }
        org.junit.Assert.assertEquals(emptyList<String>(), missing)
    }

    /** Rain, thunder, snow and strong wind together on the small sizes. */
    @Test fun windySmall() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val sheet = Bitmap.createBitmap(1720, 1560, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet).apply { scale(2f, 2f); drawColor(0xFF777777.toInt()) }
        val model = widgetModel(windy(70.0, lull = 1).let { it.copy(current = it.current.copy(windGust = 60.0)) })
        for ((i, font) in listOf(1f, 1.3f).withIndex()) {
            var y = 6f
            for (light in listOf(false, true)) for ((w, h) in listOf(414 to 84, 344 to 62, 182 to 176)) {
                for ((k, days) in (if (w < 200) listOf(false, true) else listOf(i == 1)).withIndex()) {
                    canvas.save()
                    canvas.translate(6f + i * 428 + k * 190, y)
                    BoardDrawing(context, canvas, light, TextScale(font, context.resources.displayMetrics), w.toFloat(), h.toFloat()).draw(model, days)
                    canvas.restore()
                }
                y += h + 10
            }
        }
        sheet.captureRoboImage("screenshots/board_windy_small.png")
    }

    /** Strong wind below the sky in the day rows, on dry and wet days. */
    @Test fun windyDays() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val b = SampleData.rainy()
        val gusts = mapOf(1 to 55.0, 2 to 70.0, 5 to 95.0, 6 to 60.0)
        val model = widgetModel(
            b.copy(
                daily = b.daily.mapIndexed { i, d -> gusts[i]?.let { d.copy(windMax = if (i == 5) 95.0 else d.windMax, gustMax = it) } ?: d },
                hourly = b.hourly.mapIndexed { i, hour -> if (i in 24..36) hour.copy(windGust = 55.0) else hour },
            ),
        )
        val sheet = Bitmap.createBitmap(1720, 1360, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet).apply { scale(2f, 2f) }
        for ((i, font) in listOf(1f, 1.3f).withIndex()) {
            var y = 10f
            for ((w, h) in listOf(290 to 230, 414 to 428)) {
                canvas.save()
                canvas.translate(10f + 425 * i, y)
                BoardDrawing(context, canvas, i == 1, TextScale(font, context.resources.displayMetrics), w.toFloat(), h.toFloat()).draw(model, false)
                canvas.restore()
                y += h + 10
            }
        }
        sheet.captureRoboImage("screenshots/board_windy_days.png")
    }

    /** From 6 to 7 degrees the line goes up, also when the change is under half a degree. */
    @Test fun smallChanges() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val b = SampleData.rainy()
        val first = b.hourly.indexOfFirst { it.time > SampleData.NOW }
        val sheet = Bitmap.createBitmap(1720, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet).apply { scale(2f, 2f) }
        listOf(listOf(6.3, 6.3, 6.4, 6.6, 6.7), listOf(6.0, 6.0, 8.0, 10.0, 12.0)).forEachIndexed { i, temps ->
            val model = widgetModel(b.copy(hourly = b.hourly.mapIndexed { k, hour -> temps.getOrNull(k - first)?.let { hour.copy(temperature = it) } ?: hour }))
            canvas.save()
            canvas.translate(10f + 425 * i, 10f)
            BoardDrawing(context, canvas, false, TextScale(1f, context.resources.displayMetrics), 414f, 180f).draw(model, false)
            canvas.restore()
        }
        sheet.captureRoboImage("screenshots/board_small_changes.png")
    }

    /** A touch on the forecast swaps it, and the rest of the widget opens the app. */
    @Test fun touchSwaps() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        fun shown(w: Float, h: Float) = BoardWidget.view(context, 7, widgetModel(SampleData.rainy()), w, h).apply(context, android.widget.FrameLayout(context))
        fun swap(view: android.view.View) = view.findViewById<android.view.View>(R.id.board_swap)
        val medium = shown(414f, 180f)
        assertEquals("Show days", swap(medium).contentDescription)
        assertEquals(true, medium.findViewById<android.view.View>(R.id.board_forecast).paddingLeft > 0)
        assertEquals(true, swap(medium).hasOnClickListeners() && medium.findViewById<android.view.View>(R.id.board_image).hasOnClickListeners())
        BoardWidget.swap(context, 7)
        assertEquals("Show hours", swap(shown(414f, 180f)).contentDescription)
        assertEquals("with both shown there is nothing to swap", android.view.View.GONE, shown(414f, 428f).findViewById<android.view.View>(R.id.board_forecast).visibility)
    }

    /** Rain tomorrow has its day, so its hour is not taken for today's. */
    @Test fun rainTomorrow() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val b = SampleData.rainy()
        val first = b.hourly.indexOfFirst { it.time > SampleData.NOW }
        val model = widgetModel(b.copy(hourly = b.hourly.mapIndexed { i, hour -> hour.copy(precipitation = if (i == first + 20) 1.0 else 0.0, precipProbability = if (i == first + 20) 80 else 0) }))
        val sheet = Bitmap.createBitmap(1720, 1120, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet).apply { scale(2f, 2f) }
        listOf(1f, 1.3f).forEachIndexed { i, scale ->
            val fs = TextScale(scale, context.resources.displayMetrics)
            var y = 10f
            for ((w, h) in listOf(414f to 180f, 290f to 80f, 150f to 230f)) {
                canvas.save()
                canvas.translate(10f + 425 * i, y)
                val said = BoardDrawing(context, canvas, i == 1, fs, w, h).draw(model, false)
                canvas.restore()
                assertEquals(said, true, Regex("Rain [A-Z][a-z]{2} \\d\\d:00$").containsMatchIn(said))
                y += h + 10
            }
        }
        sheet.captureRoboImage("screenshots/board_rain_tomorrow.png")
    }

    /** When the sky says rain, the umbrella never says dry. */
    @Test fun lightRainNow() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val b = SampleData.rainy()
        val model = widgetModel(b.copy(current = b.current.copy(weatherCode = 61, precipitation = 0.0), hourly = b.hourly.map { it.copy(precipitation = 0.0, precipProbability = 0) }))
        val canvas = Canvas(Bitmap.createBitmap(414, 180, Bitmap.Config.ARGB_8888))
        val said = BoardDrawing(context, canvas, false, TextScale(1f, context.resources.displayMetrics), 414f, 180f).draw(model, false)
        assertEquals(said, true, "Raining" in said && "Dry" !in said)
    }

    /** Chance and amount that disagree, as in real forecasts, with the warmest hour in the middle. */
    @Test fun rains() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val bundle = SampleData.rainy()
        val hours = listOf(Triple(37, 0.0, 24.0), Triple(28, 0.6, 27.0), Triple(84, 9.0, 29.0), Triple(10, 0.0, 28.0), Triple(0, 3.0, 23.0))
        val first = bundle.hourly.indexOfFirst { it.time > SampleData.NOW }
        val model = widgetModel(bundle.copy(hourly = bundle.hourly.mapIndexed { i, hour ->
            hours.getOrNull(i - first)?.let { (chance, mm, t) -> hour.copy(precipProbability = chance, precipitation = mm, temperature = t) } ?: hour
        }))
        val sheet = Bitmap.createBitmap(1720, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet).apply { scale(2f, 2f) }
        for (light in listOf(true, false)) {
            canvas.save()
            canvas.translate(if (light) 10f else 435f, 10f)
            BoardDrawing(context, canvas, light, TextScale(1f, context.resources.displayMetrics), 414f, 180f).draw(model, false)
            canvas.restore()
        }
        sheet.captureRoboImage("screenshots/board_rains.png")
    }
}
