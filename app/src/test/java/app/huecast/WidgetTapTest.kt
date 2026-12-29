package app.huecast

import android.app.Application
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.huecast.ui.preview.SampleData
import app.huecast.widget.HuecastWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A touch on the chart of a medium widget swaps hours and days, and nothing else. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h880dp-xhdpi")
class WidgetTapTest {
    private val byHour = "Chance of rain by hour"
    private val byDay = "Chance of rain by day"
    private val metrics = listOf("Current location", "Overcast", "Feels like", "High", "Low", "Wind", "Chance of rain", "Rain amount", "Humidity", "Air quality", "Sunrise", "Sunset")

    private fun views(sizes: List<Pair<Int, Int>>, daily: Boolean, swapped: Boolean, fontScale: Float = 1f) =
        widgetViews(HuecastWidget(), sizes, fontScale, daily, SampleData.rainy(), swapped)

    private fun Shown.left() = iconViews.filter { it.contentDescription in metrics }.map { Triple(it.contentDescription, bounds(it), beside(it)) }
    private fun Shown.chartStart() = iconViews.firstOrNull { it.contentDescription == byHour || it.contentDescription == byDay }?.let { bounds(it).left }
    private fun Shown.tappable() = root.clickables() > 1
    private fun android.view.View.clickables(): Int = (if (hasOnClickListeners()) 1 else 0) + ((this as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).sumOf { g.getChildAt(it).clickables() } } ?: 0)

    @Test fun mediumSwapsHoursAndDays() {
        for (daily in listOf(false, true)) {
            val own = views(listOf(360 to 170), daily, false).single()
            val other = views(listOf(360 to 170), daily, true).single()
            assertEquals(listOf(daily, !daily), listOf(byDay in own.icons, byHour in own.icons))
            assertEquals(listOf(!daily, daily), listOf(byDay in other.icons, byHour in other.icons))
            assertTrue(own.tappable() && other.tappable())
        }
    }

    @Test fun otherSizesKeepTheirLayout() {
        val sizes = listOf(110 to 110, 360 to 420)
        for (daily in listOf(false, true)) views(sizes, daily, false).zip(views(sizes, daily, true)).forEach { (own, other) ->
            assertEquals(own.icons, other.icons)
            assertEquals(own.texts.map { it.text.toString() }, other.texts.map { it.text.toString() })
            assertTrue(!own.tappable() && !other.tappable())
        }
    }

    @Test fun theLeftSideStaysStill() {
        val sizes = listOf(290, 330, 360, 400, 450).flatMap { w -> listOf(110, 140, 170, 200, 220).map { w to it } }
        for (daily in listOf(false, true)) for (fontScale in listOf(1f, 1.3f, 2f)) {
            views(sizes, daily, false, fontScale).zip(views(sizes, daily, true, fontScale)).forEachIndexed { i, (own, other) ->
                assertEquals("daily $daily ${sizes[i]} font $fontScale", own.left(), other.left())
            }
        }
    }

    @Test fun theChartKeepsItsPlace() {
        val sizes = listOf(330, 345, 360, 375, 390, 400, 410, 420, 433, 450).flatMap { w -> listOf(140, 170, 200).map { w to it } }
        for (daily in listOf(false, true)) for (fontScale in listOf(1f, 1.3f, 2f)) {
            views(sizes, daily, false, fontScale).zip(views(sizes, daily, true, fontScale)).forEachIndexed { i, (own, other) ->
                if (own.tappable()) assertEquals("daily $daily ${sizes[i]} font $fontScale", own.chartStart(), other.chartStart())
            }
        }
    }

    @Test fun hoursAndDaysAreEquallyMany() {
        for ((width, count) in listOf(360 to 4, 375 to 4, 410 to 5, 420 to 5, 433 to 5, 450 to 6)) for (daily in listOf(false, true)) for (swapped in listOf(false, true)) {
            val shown = views(listOf(width to 170), daily, swapped).single()
            assertEquals("daily $daily swapped $swapped $width", count, shown.texts.count { Regex("\\d\\d:00|Mon|Tue|Wed|Thu|Fri|Sat|Sun").matches(it.text) })
        }
    }

    @Test fun partIconsAreMidwayBetweenTheLineAndTheStrip() {
        val s = views(listOf(360 to 380), false, false).single()
        val moon = s.bounds(s.iconViews.first { it.contentDescription == "Night" })
        val day = s.bounds(s.texts.first { it.text.startsWith("Today") })
        val dp = s.root.resources.displayMetrics.density
        // The strip is 6 dp high, level with the day's name; the list starts 4 dp below the line.
        val below = (day.centerY() - moon.bottom) / dp - 3
        assertEquals(8f, below, 4f)
        assertTrue(moon.height() / dp == 12f)
    }
}
