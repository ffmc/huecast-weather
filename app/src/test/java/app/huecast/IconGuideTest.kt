package app.huecast

import android.app.Application
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.huecast.data.Settings
import app.huecast.domain.Condition
import app.huecast.domain.Hazard
import app.huecast.domain.Severity
import app.huecast.domain.Signal
import app.huecast.domain.UnitSystem
import app.huecast.domain.label
import app.huecast.ui.settings.GUIDE_CONDITIONS
import app.huecast.ui.settings.GUIDE_HAZARDS
import app.huecast.ui.settings.SettingsScreen
import app.huecast.ui.theme.HuecastTheme
import com.github.takahirom.roborazzi.captureRoboImage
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
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h4600dp-xhdpi")
class IconGuideTest {
    @get:Rule val compose = createComposeRule()

    private fun open(dark: Boolean = true, units: UnitSystem = UnitSystem.Metric) {
        compose.setContent {
            HuecastTheme(dark) { SettingsScreen(Settings(units = units), {}, {}, {}, {}, {}, { _, _ -> }, {}, {}) }
        }
        compose.onNodeWithText("Icons and colours").performClick()
    }

    private fun shown(text: String) = compose.onAllNodesWithText(text).onFirst().assertExists()

    @Test fun opensFromSettingsAndReturns() {
        open()
        compose.onNodeWithText("Units").assertDoesNotExist()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Units").assertExists()
    }

    @Test fun explainsEverything() {
        assertEquals(Condition.entries - Condition.Sleet, GUIDE_CONDITIONS.keys.toList())
        assertEquals(Hazard.entries.toSet(), GUIDE_HAZARDS.flatMap { it.first }.toSet())
        open()
        GUIDE_CONDITIONS.values.forEach(::shown)
        GUIDE_HAZARDS.forEach { shown(it.second) }
        Severity.entries.forEach { shown(it.label) }
        Signal.alerts.forEach { shown(it.label) }
        shown("UV: high, Air quality: poor, Pollen: high")
        shown("Air quality: fair")
        shown("UV index")
    }

    @Test fun usesTheChosenUnits() {
        open(units = UnitSystem.Imperial)
        compose.onNodeWithText("95°").assertExists()
        compose.onAllNodesWithText("km/h", substring = true).assertCountIs(0)
        compose.onAllNodesWithText(" mm", substring = true).assertCountIs(0)
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteractionCollection.assertCountIs(n: Int) = assertEquals(n, fetchSemanticsNodes().size)

    @Config(qualifiers = "w360dp-h8000dp-xhdpi")
    @Test fun nothingIsCutOffAtTheLargestFont() {
        RuntimeEnvironment.setFontScale(2f)
        open(units = UnitSystem.Imperial)
        val texts = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
        texts.fetchSemanticsNodes().forEach { node ->
            val layouts = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
            val layout = layouts.single()
            val widest = (0 until layout.lineCount).maxOf { layout.getLineRight(it) }
            assertFalse(layout.layoutInput.text.text, layout.didOverflowHeight || widest > layout.size.width + 1)
        }
        compose.onRoot().captureRoboImage("screenshots/settings_icons_big_font.png")
    }

    @Test fun dark() {
        open()
        compose.onRoot().captureRoboImage("screenshots/settings_icons_dark.png")
    }

    @Test fun light() {
        open(dark = false)
        compose.onRoot().captureRoboImage("screenshots/settings_icons_light.png")
    }
}
