package app.huecast

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.huecast.ui.theme.DarkHuecast
import app.huecast.ui.theme.LightHuecast
import app.huecast.ui.theme.Tokens
import app.huecast.domain.ColorSet
import app.huecast.ui.theme.WeatherPalette
import org.junit.Assert.assertEquals
import org.junit.Test

class TokensTest {
    @Test fun valuesComeFromTheSpec() {
        assertEquals(Color(0xFFFFB84D), DarkHuecast.sun)
        assertEquals(Color(0xFF2B6FBF), LightHuecast.rain)
        assertEquals(20.dp, Tokens.Radius.card)
        assertEquals(0xFF1A212C.toInt(), Tokens.Widget.backgroundDark)
        assertEquals(13, Tokens.typeCount)
    }

    @Test fun uvAndAirQualityShareOneScale() {
        for (set in ColorSet.entries) {
            assertEquals(WeatherPalette.uv(1.0, set), WeatherPalette.aqi(10, set))
            assertEquals(WeatherPalette.uv(12.0, set), WeatherPalette.aqi(120, set))
        }
    }
}
