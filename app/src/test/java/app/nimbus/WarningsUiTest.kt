package app.nimbus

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
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.nimbus.domain.Severity
import app.nimbus.domain.Severity.Moderate
import app.nimbus.domain.Severity.Severe
import app.nimbus.domain.TimeFormat
import app.nimbus.domain.UnitFormatter
import app.nimbus.domain.UnitSystem
import app.nimbus.domain.WeatherAlert
import app.nimbus.domain.warningDays
import app.nimbus.ui.components.AlertsSheet
import app.nimbus.ui.components.Formats
import app.nimbus.ui.components.LocalFormats
import app.nimbus.ui.home.WeatherPage
import app.nimbus.ui.preview.SampleData
import app.nimbus.ui.theme.NimbusTheme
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
        NimbusTheme(true) {
            CompositionLocalProvider(LocalFormats provides Formats(UnitFormatter(UnitSystem.Metric), true)) {
                WeatherPage(
                    SampleData.rainy().copy(alerts = alerts(), utcOffsetSeconds = 0, minutely = emptyList()), now,
                    refreshing = false, error = null, onRefresh = {},
                )
            }
        }
    }

    private fun sheet(vararg alerts: WeatherAlert, fontScale: Float = 1f) = compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
            NimbusTheme(true) {
                val days = warningDays(alerts.toList(), now, time)
                AlertsSheet(days, days.first().start, time, now, {})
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

    @Test fun matchingDaysShareASignAndAText() {
        home(alert("Surf", Severe, 9, 30, description = "High waves"))
        compose.onNodeWithText("Thu – Fri").assertIsDisplayed().performClick()
        compose.onNode(hasText("Thursday – Friday") and hasText("31 Dec – 1 Jan")).assertIsDisplayed()
        compose.onNodeWithContentDescription("Coast, severe").performClick()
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

    @Test fun tappingADayOpensTheSheetThere() {
        home(*alternating(20))
        compose.onNodeWithText("+17 days").performClick()
        compose.onNode(hasText("Sunday") and hasText("3 Jan") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        compose.onNode(hasText("Thursday") and hasText("31 Dec") and hasAnyAncestor(isDialog())).assertIsNotDisplayed()
    }

    @Test fun textIsHiddenUntilTheHazardIsTapped() {
        sheet(alert("Surf", Severe, 9, 12, description = "High waves"))
        compose.onNodeWithText("High waves").assertDoesNotExist()
        compose.onNodeWithContentDescription("Coast, severe").performClick()
        compose.onNodeWithText("High waves").assertIsDisplayed()
        compose.onNodeWithContentDescription("Coast, severe").performClick()
        compose.onNodeWithText("High waves").assertDoesNotExist()
    }

    @Test fun identicalTextAppearsOnce() {
        sheet(
            alert("Surf", Moderate, 0, 3, description = "High waves", instruction = "Stay away"),
            alert("Surf", Moderate, 6, 9, description = "High waves", instruction = "Stay away"),
        )
        compose.onNodeWithContentDescription("Coast, moderate").performClick()
        listOf("Surf", "High waves", "Stay away").forEach { compose.onAllNodesWithText(it).assertCountEquals(1) }
    }

    @Test fun bothTextsOfAnOverlapAreShown() {
        sheet(alert("Surf", Moderate, 0, 12, description = "High waves"), alert("Surf", Severe, 0, 12, description = "Very high waves"))
        compose.onNodeWithContentDescription("Coast, severe").performClick()
        listOf("High waves", "Very high waves", "While severe", "While moderate").forEach {
            compose.onNodeWithText(it).assertExists()
        }
    }

    @Test fun headlineOnlyWhenItAddsSomething() {
        sheet(
            alert("Yellow Rain Warning", Moderate, 0, 3, headline = "Yellow Rain Warning for Porto"),
            alert("Yellow Rain Warning", Moderate, 6, 9, headline = "Heavy rain after 15:00"),
        )
        compose.onNodeWithContentDescription("Rain, moderate").performClick()
        compose.onNodeWithText("Yellow Rain Warning for Porto").assertDoesNotExist()
        compose.onNodeWithText("Heavy rain after 15:00").assertIsDisplayed()
    }

    @Test fun headlineWithMoreThanAPlaceIsKept() {
        sheet(alert("Wind Warning", Severe, 0, 3, headline = "Wind Warning for Cork and Kerry, gusts to 130 km/h"))
        compose.onNodeWithContentDescription("Wind, severe").performClick()
        compose.onNodeWithText("Wind Warning for Cork and Kerry, gusts to 130 km/h").assertIsDisplayed()
    }

    @Test fun aSheetThatLostItsWarningsStaysClosed() {
        var alerts by mutableStateOf(listOf(alert("Surf", Severe, 0, 3)))
        val all = alerts
        home { alerts }
        compose.onNodeWithContentDescription("Thursday: coast, severe").performClick()
        compose.onNodeWithContentDescription("Coast, severe").assertExists()
        alerts = emptyList()
        compose.waitForIdle()
        alerts = all
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Coast, severe").assertDoesNotExist()
    }

    @Test fun largeFontKeepsTimes() = keepsTimes("09:00 – midnight", to = 24)

    @Test fun largeFontKeepsTimesOfJoinedDays() = keepsTimes("Thu 09:00 – Fri 06:00", to = 30)

    private fun keepsTimes(text: String, to: Int) {
        sheet(alert("Surf", Severe, 9, to), fontScale = 2f)
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val l = layouts.single()
        assertEquals(1, l.lineCount)
        assertTrue(l.getLineRight(0) <= l.size.width)
        compose.onNodeWithText(text, useUnmergedTree = true).assertIsDisplayed()
    }
}
