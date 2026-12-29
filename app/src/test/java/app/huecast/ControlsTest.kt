package app.huecast

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.huecast.ui.components.IconSegmented
import app.huecast.ui.components.PrimaryButton
import app.huecast.ui.components.ReorderList
import app.huecast.ui.components.Segmented
import app.huecast.ui.components.SelectRow
import app.huecast.ui.components.SettingsRow
import app.huecast.ui.components.SwitchRow
import app.huecast.ui.theme.HuecastTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h800dp-xxhdpi")
class ControlsTest {
    @get:Rule val compose = createComposeRule()

    private fun show(content: @Composable () -> Unit) = compose.setContent { HuecastTheme(true) { Column { content() } } }

    @Test fun theWholeRowSwitches() {
        var on = false
        show { SwitchRow("Alerts", checked = on, onChange = { on = it }) }
        compose.onNodeWithText("Alerts").performClick()
        assertEquals(true, on)
    }

    @Test fun aDisabledSwitchStaysPut() {
        var on = false
        show { SwitchRow("Alerts", checked = on, onChange = { on = it }, enabled = false) }
        compose.onNodeWithText("Alerts").performClick()
        assertEquals(false, on)
    }

    @Test fun onlyTheChosenRowIsSelected() {
        show {
            SelectRow("ECMWF", selected = true, onClick = {})
            SelectRow("DWD ICON", selected = false, onClick = {})
        }
        compose.onNodeWithText("ECMWF").assertIsSelected()
        compose.onNodeWithText("DWD ICON").assertIsNotSelected()
    }

    @Test fun segmentsSwitch() {
        show {
            var units by remember { mutableStateOf("m") }
            Segmented(listOf("Metric" to "m", "Imperial" to "i"), units, { units = it })
        }
        compose.onNodeWithText("Imperial").performClick()
        compose.onNodeWithText("Imperial").assertIsSelected()
        compose.onNodeWithText("Metric").assertIsNotSelected()
    }

    @Test fun iconSegmentsHaveSpokenNames() {
        var chosen = 0
        show { IconSegmented(listOf(R.drawable.ic_view_list to "Show as list", R.drawable.ic_view_line to "Show as lines"), chosen, { chosen = it }) }
        compose.onNodeWithContentDescription("Show as list").assertIsSelected()
        compose.onNodeWithContentDescription("Show as lines").performClick()
        assertEquals(1, chosen)
    }

    @Test fun everythingIsEasyToTap() {
        show {
            SwitchRow("Switch", checked = true, onChange = {})
            SelectRow("Select", selected = false, onClick = {})
            SettingsRow("Row", "Value", onClick = {})
            Segmented(listOf("One" to 1, "Two" to 2), 1, {})
            IconSegmented(listOf(R.drawable.ic_view_list to "List"), 0, {})
            PrimaryButton("Done", onClick = {})
        }
        listOf("Switch", "Select", "Row", "One", "Done").forEach { compose.onNodeWithText(it).assertHeightIsAtLeast(48.dp) }
        compose.onNodeWithContentDescription("List").assertHeightIsAtLeast(48.dp)
    }

    private var order = listOf("One", "Two", "Three")

    private fun list() = show {
        var items by remember { mutableStateOf(order) }
        ReorderList(items, { it }, { it }, { items = it; order = it }) { item, handle -> Text(item, handle.fillMaxWidth()) }
    }

    private fun actions(name: String) =
        compose.onNodeWithContentDescription("Reorder $name").fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty()

    @Test fun rowsMoveWithoutDragging() {
        list()
        assertEquals(listOf("Move down"), actions("One").map { it.label })
        compose.runOnUiThread { actions("One").single().action() }
        compose.waitForIdle()
        assertEquals(listOf("Two", "One", "Three"), order)
        assertEquals(listOf("Move up", "Move down"), actions("One").map { it.label })
    }

    @Test fun rowsCanBeDraggedTwice() {
        list()
        repeat(2) {
            compose.onNodeWithContentDescription("Reorder One").performTouchInput {
                down(center)
                repeat(10) { moveBy(Offset(0f, height * 0.12f)) }
                up()
            }
            compose.waitForIdle()
        }
        assertEquals(listOf("Two", "Three", "One"), order)
    }

    @Test fun aCancelledDragPutsTheRowBack() {
        list()
        compose.onNodeWithContentDescription("Reorder One").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, height * 0.12f)) }
            cancel()
        }
        compose.waitForIdle()
        assertEquals(listOf("One", "Two", "Three"), order)
        assertEquals(listOf("Move down"), actions("One").map { it.label })
    }

    @Test fun aNewListEndsTheDrag() {
        var items by mutableStateOf(listOf("One", "Two", "Three"))
        show { ReorderList(items, { it }, { it }, {}) { item, handle -> Text(item, handle.fillMaxWidth()) } }
        val top = { name: String -> compose.onNodeWithContentDescription("Reorder $name").fetchSemanticsNode().boundsInRoot.top }
        val start = top("One")
        compose.onNodeWithContentDescription("Reorder One").performTouchInput {
            down(center)
            repeat(8) { moveBy(Offset(0f, height * 0.12f)) }
        }
        compose.runOnUiThread { items = listOf("One", "Two", "Three", "Four") }
        compose.waitForIdle()
        assertEquals(start, top("One"), 0.5f)
    }
}
