package app.huecast

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.huecast.domain.Hazard
import app.huecast.domain.Severity
import app.huecast.domain.Severity.Moderate
import app.huecast.domain.Severity.Severe
import app.huecast.domain.TimeFormat
import app.huecast.domain.UnitFormatter
import app.huecast.domain.UnitSystem
import app.huecast.domain.WeatherAlert
import app.huecast.domain.warningTimelines
import app.huecast.ui.components.AlertsSheet
import app.huecast.ui.components.Formats
import app.huecast.ui.components.LocalFormats
import app.huecast.ui.home.WeatherPage
import app.huecast.ui.preview.SampleData
import app.huecast.ui.theme.HuecastTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h880dp-xxhdpi")
class WarningsUiTest {
    @get:Rule val compose = createComposeRule()

    private val now = at("2026-12-29T20:00Z")
    private val thu = at("2026-12-31T00:00Z")
    private val time = TimeFormat(0, true)

    private fun alert(event: String, severity: Severity, from: Int, to: Int, headline: String? = null, description: String? = null, instruction: String? = null) =
        WeatherAlert("$event$from", event, headline, description, instruction, severity, thu + from * 3600L, thu + to * 3600L, "IPMA")

    private fun home(vararg alerts: WeatherAlert) = home { alerts.toList() }

    private fun home(alerts: () -> List<WeatherAlert>) = compose.setContent {
        HuecastTheme(true) {
            CompositionLocalProvider(LocalFormats provides Formats(UnitFormatter(UnitSystem.Metric), true)) {
                WeatherPage(
                    SampleData.rainy().copy(alerts = alerts(), utcOffsetSeconds = 0, minutely = emptyList()), now,
                    refreshing = false, error = null, onRefresh = {},
                )
            }
        }
    }

    private fun sheet(vararg alerts: WeatherAlert, openAt: Hazard? = null, fontScale: Float = 1f) = compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
            HuecastTheme(true) {
                val timelines = warningTimelines(alerts.toList(), now)
                AlertsSheet(timelines, openAt ?: timelines.first().hazard, time, now, {})
            }
        }
    }

    /** Rain and wind on alternate days, so that no two days in a row match. */
    private fun alternating(days: Int) = Array(days) { alert(if (it % 2 == 0) "Rain" else "Wind", Moderate, it * 24, it * 24 + 9) }

    @Test fun oneSignPerDayThenTheRest() {
        home(*alternating(3), alert("Wind", Moderate, 3 * 24, 5 * 24))
        listOf("Thursday: rain", "Friday: wind", "Saturday: rain").forEach { compose.onNodeWithContentDescription("$it, moderate").assertIsDisplayed() }
        compose.onNodeWithText("+2 days").assertIsDisplayed()
        compose.onNodeWithContentDescription("Sunday to Monday: wind, moderate").assertDoesNotExist()
    }

    @Test fun matchingDaysShareASignAndATimeline() {
        home(alert("Surf", Severe, 9, 30, description = "High waves"))
        compose.onNodeWithText("Thu – Fri").assertIsDisplayed().performClick()
        compose.onNodeWithText("Warnings").assertIsDisplayed()
        compose.onNodeWithContentDescription("Coast, severe, Thursday 09:00 to Friday 06:00").assertIsDisplayed()
        compose.onAllNodesWithText("High waves").assertCountEquals(1)
    }

    @Test fun oneDayLeftIsSingular() {
        home(*alternating(4))
        compose.onNodeWithText("+1 day").assertIsDisplayed()
    }

    @Test fun signIsSpokenInFull() {
        home(alert("Rain", Moderate, 0, 9), alert("Surf", Severe, 9, 12))
        compose.onNodeWithContentDescription("Thursday: coast, severe; rain, moderate").assertIsDisplayed()
    }

    @Test fun tappingASignOpensItsMostSeriousHazard() {
        home(alert("Surf", Severe, 0, 9, description = "High waves"), alert("Rain", Moderate, 24, 33, description = "Heavy rain"))
        compose.onNodeWithText("Fri").performClick()
        compose.onNodeWithText("Heavy rain").assertIsDisplayed()
        compose.onNodeWithText("High waves").assertDoesNotExist()
    }

    @Test fun aHazardFarDownIsScrolledTo() {
        val names = listOf("Wind", "Storm", "Surf", "Flood", "Snow", "Ice", "Cold", "Heat", "Fog", "Air quality", "Fire", "Rain")
        sheet(*names.mapIndexed { i, name -> alert(name, Moderate, i, 30, description = "About $name ".repeat(60)) }.toTypedArray(), openAt = Hazard.Rain)
        compose.onNodeWithContentDescription("Rain, moderate, Thursday 11:00 to Friday 06:00").assertIsDisplayed()
        compose.onNodeWithText("Warnings").assertIsNotDisplayed()
    }

    @Test fun severalTimelinesCanBeOpen() {
        sheet(alert("Surf", Severe, 9, 12, description = "High waves"), alert("Rain", Moderate, 0, 3, description = "Heavy rain"))
        val coast = compose.onNodeWithContentDescription("Coast, severe, Thursday 09:00 to 12:00")
        compose.onNodeWithText("High waves").assertIsDisplayed()
        compose.onNodeWithContentDescription("Rain, moderate, Thursday 00:00 to 03:00").performClick()
        listOf("High waves", "Heavy rain").forEach { compose.onNodeWithText(it).assertExists() }
        coast.performClick()
        compose.onNodeWithText("High waves").assertDoesNotExist()
    }

    @Test fun stepsAreSpokenTimeFirst() {
        sheet(alert("Surf", Moderate, 3, 9), alert("Surf", Severe, 9, 30))
        listOf("Thursday 03:00, Moderate", "Thursday 09:00, Rises to severe", "Friday 06:00, Ends").forEach { compose.onNodeWithContentDescription(it).assertExists() }
    }

    @Test fun fullTextHoldsTheRest() {
        sheet(alert("Surf", Severe, 9, 12, description = "High waves", instruction = "Stay away"))
        compose.onNodeWithText("Stay away").assertDoesNotExist()
        compose.onNodeWithText("Full text").performClick()
        listOf("Surf", "Stay away").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onAllNodesWithText("High waves").assertCountEquals(1)
    }

    @Test fun repeatedTextPointsToTheFirst() {
        sheet(alert("Surf", Moderate, 0, 3, description = "High waves"), alert("Surf", Moderate, 6, 9, description = "High waves"))
        compose.onAllNodesWithText("High waves").assertCountEquals(1)
        compose.onNodeWithText("Same as Thu 00:00").assertExists()
        compose.onAllNodesWithText("Full text").assertCountEquals(1)
    }

    @Test fun textOfAHiddenWarningIsKept() {
        sheet(alert("Surf", Moderate, 0, 12, description = "High waves"), alert("Surf", Severe, 0, 12, description = "Very high waves"))
        compose.onNodeWithText("High waves").assertDoesNotExist()
        compose.onNodeWithText("Full text").performClick()
        listOf("Also in effect: moderate", "High waves").forEach { compose.onNodeWithText(it).assertExists() }
    }

    @Test fun headlineOnlyWhenItAddsSomething() {
        sheet(
            alert("Yellow Rain Warning", Moderate, 0, 3, headline = "Yellow Rain Warning for Porto"),
            alert("Yellow Rain Warning", Moderate, 6, 9, headline = "Heavy rain after 15:00"),
        )
        repeat(2) { compose.onAllNodesWithText("Full text")[it].performClick() }
        compose.onNodeWithText("Yellow Rain Warning for Porto").assertDoesNotExist()
        compose.onNodeWithText("Heavy rain after 15:00").assertExists()
    }

    @Test fun headlineWithMoreThanAPlaceIsKept() {
        sheet(alert("Wind Warning", Severe, 0, 3, headline = "Wind Warning for Cork and Kerry, gusts to 130 km/h"))
        compose.onNodeWithText("Full text").performClick()
        compose.onNodeWithText("Wind Warning for Cork and Kerry, gusts to 130 km/h").assertExists()
    }

    @Test fun aSheetThatLostItsWarningsStaysClosed() {
        var alerts by mutableStateOf(listOf(alert("Surf", Severe, 0, 3)))
        val all = alerts
        home { alerts }
        compose.onNodeWithContentDescription("Thursday: coast, severe").performClick()
        compose.onNodeWithContentDescription("Coast, severe, Thursday 00:00 to 03:00").assertExists()
        alerts = emptyList()
        compose.waitForIdle()
        alerts = all
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Coast, severe, Thursday 00:00 to 03:00").assertDoesNotExist()
    }

    @Test fun largeFontKeepsTimes() {
        sheet(alert("Surf", Severe, 9, 30), fontScale = 2f)
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithContentDescription("Thursday 09:00, Severe", useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(1, layouts.single().lineCount)
        assertTrue(layouts.single().getLineRight(0) <= layouts.single().size.width)
    }
}
