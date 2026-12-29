package app.huecast

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.huecast.domain.Condition
import app.huecast.ui.theme.WeatherPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetSkyTest {
    private fun contrast(a: Color, b: Color): Double {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05) / (dark + 0.05)
    }

    @Test fun whiteTextIsReadableOnEverySky() {
        for (c in Condition.entries) for (day in listOf(true, false)) {
            val (from, to) = WeatherPalette.widgetSky(c, day)
            listOf(from, to).forEach { assertTrue("$c day=$day", contrast(Color.White, it) >= 4.5) }
        }
    }

    @Test fun appSkyIsUnchanged() =
        assertEquals(Color(0xFF2A6CC8) to Color(0xFF5B9FE4), WeatherPalette.skyGradient(Condition.Clear, true))
}
