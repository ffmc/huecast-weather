package app.huecast

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.huecast.domain.UnitFormatter
import app.huecast.domain.UnitSystem
import app.huecast.ui.components.DailyCard
import app.huecast.ui.components.Formats
import app.huecast.ui.components.LocalFormats
import app.huecast.ui.preview.SampleData
import app.huecast.ui.theme.HuecastTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h800dp-xxhdpi")
class DayColumnsTest {
    @get:Rule val compose = createComposeRule()

    /** How far the days slide sideways in the line view. */
    private fun slide(tenDays: Boolean, font: Float = 1f): Float {
        RuntimeEnvironment.setFontScale(font)
        compose.setContent {
            HuecastTheme(true) {
                CompositionLocalProvider(LocalFormats provides Formats(UnitFormatter(UnitSystem.Metric), is24h = true)) {
                    Box(Modifier.padding(horizontal = 16.dp)) { DailyCard(SampleData.rainy(), SampleData.NOW, tenDays, onTenDays = {}) }
                }
            }
        }
        compose.onNodeWithContentDescription("Show as lines").performClick()
        compose.waitForIdle()
        return compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange)).fetchSemanticsNodes()
            .maxOfOrNull { it.config[SemanticsProperties.HorizontalScrollAxisRange].maxValue() } ?: 0f
    }

    @Test fun fiveDaysDoNotSlide() = assertEquals(0f, slide(tenDays = false), 0f)
    @Test fun fiveDaysDoNotSlideAtALargeFont() = assertEquals(0f, slide(tenDays = false, font = 1.3f), 0f)
    @Test fun tenDaysScroll() = assertEquals(true, slide(tenDays = true) > 0f)
}
