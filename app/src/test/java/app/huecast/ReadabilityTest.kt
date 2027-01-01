package app.huecast

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.huecast.domain.MORNING
import app.huecast.domain.UnitFormatter
import app.huecast.domain.UnitSystem
import app.huecast.ui.components.Band
import app.huecast.ui.components.DailyCard
import app.huecast.ui.components.Formats
import app.huecast.ui.components.LevelMeter
import app.huecast.ui.components.LocalFormats
import app.huecast.ui.components.SunSheetContent
import app.huecast.ui.home.WeatherPage
import app.huecast.ui.preview.SampleData
import app.huecast.ui.theme.HuecastTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h4500dp-xxhdpi")
class ReadabilityTest {
    @get:Rule val compose = createComposeRule()
    private val formats = Formats(UnitFormatter(UnitSystem.Metric), is24h = true)

    private fun tiles(scale: Float) {
        RuntimeEnvironment.setFontScale(scale)
        compose.setContent {
            HuecastTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    WeatherPage(SampleData.rainy(), SampleData.NOW, refreshing = false, error = null, onRefresh = {})
                }
            }
        }
        listOf("usts up to", "hPa", "km/h", "Very humid", "oldest at", "12:00 to 17:00", "tays clear").forEach { text ->
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onAllNodesWithText(text, substring = true, useUnmergedTree = true).onLast().fetchSemanticsNode()
                .config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
            val layout = layouts.single()
            val widest = (0 until layout.lineCount).maxOf { layout.getLineRight(it) }
            assertFalse("$text at $scale", layout.didOverflowHeight || widest > layout.size.width + 1)
        }
    }

    @Test fun tilesFitAtNormalFont() = tiles(1f)
    @Test fun tilesFitAtLargeFont() = tiles(1.3f)
    @Test fun tilesFitAtLargestFont() = tiles(2f)

    @Test fun sunStripHoursSitUnderTheirTime() {
        compose.setContent {
            HuecastTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) { SunSheetContent(SampleData.rainy(), SampleData.NOW) }
            }
        }
        listOf(6, 12, 18).forEach { h ->
            val box = compose.onNodeWithText("%02d:00".format(h)).getUnclippedBoundsInRoot()
            assertEquals("$h", 400.dp.value * h / 24, (box.left + box.right).value / 2, 1f)
        }
    }

    private fun checkWhole(text: String, where: String) {
        compose.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().also { assertTrue("$text missing, $where", it.isNotEmpty()) }.forEach { node ->
            val layouts = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
            val layout = layouts.single()
            assertEquals("lines of $text, $where", 1, layout.lineCount)
            assertFalse("$text cut, $where", layout.didOverflowHeight || layout.getLineRight(0) - layout.getLineLeft(0) > layout.size.width + 1)
            assertTrue("$text off the card, $where", node.boundsInRoot.right <= 360 * 3)
        }
    }

    private fun dailyList(scale: Float) {
        RuntimeEnvironment.setFontScale(scale)
        val cold = SampleData.rainy().let { b ->
            val monday = (b.daily[1].date + MORNING).let { it until it + 86_400 }
            b.copy(
                hourly = b.hourly.map { if (it.time in monday) it.copy(precipProbability = 100) else it },
                stripHours = b.stripHours.map { if (it.time in monday) it.copy(temperature = if (it.time == monday.first) -10.0 else -12.0) else it },
            )
        }
        compose.setContent {
            HuecastTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) { DailyCard(cold, SampleData.NOW, false, {}, Modifier.width(328.dp)) }
            }
        }
        listOf("Today", "Mon", "-12°", "-10°", "9°", "10°", "16°", "20°").forEach { checkWhole(it, "font $scale") }
        // The chance is drawn in the weather block, which is as wide as "100%" needs.
        listOf("85%", "100%").forEach { compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("$it chance of rain", substring = true)).onLast().assertExists() }
    }

    @Test fun dailyListAtNormalFont() = dailyList(1f)
    @Test fun dailyListAtLargeFont() = dailyList(1.5f)
    @Test fun dailyListAtLargestFont() = dailyList(2f)

    private fun meter(scale: Float) {
        RuntimeEnvironment.setFontScale(scale)
        val names = listOf("Good", "Fair", "Moderate", "Poor", "V. poor", "Extreme")
        compose.setContent {
            HuecastTheme(true) { Box(Modifier.width(320.dp)) { LevelMeter(names.mapIndexed { i, n -> Band(n, i * 20.0, Color.Red) }, 110.0) } }
        }
        val shown = names.filter { compose.onAllNodesWithText(it, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        assertTrue("current level named", "Extreme" in shown)
        shown.forEach { checkWhole(it, "font $scale") }
    }

    @Test fun meterNamesAtNormalFont() = meter(1f)
    @Test fun meterNamesAtSlightlyLargerFont() = meter(1.15f)
    @Test fun meterNamesAtLargestFont() = meter(2f)
}
