package app.huecast

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.huecast.ui.theme.Tokens
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetBackgroundTest {
    private fun contrast(a: Color, b: Color): Double {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05) / (dark + 0.05)
    }

    @Test fun textIsReadableOnBothBackgrounds() {
        listOf(
            Tokens.Widget.backgroundLight to listOf(Tokens.Widget.inkLight, Tokens.Widget.inkSecondaryLight),
            Tokens.Widget.backgroundDark to listOf(Tokens.Widget.inkDark, Tokens.Widget.inkSecondaryDark),
        ).forEach { (back, inks) -> inks.forEach { assertTrue(contrast(Color(it), Color(back)) >= 4.5) } }
    }
}
