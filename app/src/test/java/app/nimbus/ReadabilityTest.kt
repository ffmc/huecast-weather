package app.nimbus

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.nimbus.domain.UnitFormatter
import app.nimbus.domain.UnitSystem
import app.nimbus.ui.components.Formats
import app.nimbus.ui.components.LocalFormats
import app.nimbus.ui.components.SunSheetContent
import app.nimbus.ui.home.WeatherPage
import app.nimbus.ui.preview.SampleData
import app.nimbus.ui.theme.NimbusTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
            NimbusTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) {
                    WeatherPage(SampleData.rainy(), SampleData.NOW, refreshing = false, error = null, onRefresh = {})
                }
            }
        }
        listOf("From NW", "Low ·", "Grass 34", "Similar to", "Dew point", "80% chance", "8.0 mm").forEach { text ->
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onAllNodesWithText(text, substring = true, useUnmergedTree = true).onLast().fetchSemanticsNode()
                .config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
            val layout = layouts.single()
            val widest = (0 until layout.lineCount).maxOf { layout.getLineRight(it) }
            assertFalse("$text at $scale", layout.didOverflowHeight || widest > layout.size.width + 1)
        }
    }

    @Test fun tilesFitAtLargeFont() = tiles(1.3f)
    @Test fun tilesFitAtLargestFont() = tiles(2f)

    @Test fun sunStripHoursSitUnderTheirTime() {
        compose.setContent {
            NimbusTheme(true) {
                CompositionLocalProvider(LocalFormats provides formats) { SunSheetContent(SampleData.rainy(), SampleData.NOW) }
            }
        }
        listOf(6, 12, 18).forEach { h ->
            val box = compose.onNodeWithText("%02d:00".format(h)).getUnclippedBoundsInRoot()
            assertEquals("$h", 400.dp.value * h / 24, (box.left + box.right).value / 2, 1f)
        }
    }
}
