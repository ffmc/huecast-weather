package app.nimbus

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.nimbus.ui.theme.DarkNimbus
import app.nimbus.ui.theme.LightNimbus
import app.nimbus.ui.theme.Tokens
import app.nimbus.ui.theme.WeatherPalette
import org.junit.Assert.assertEquals
import org.junit.Test

class TokensTest {
    @Test fun valuesComeFromTheSpec() {
        assertEquals(Color(0xFFFFB84D), DarkNimbus.sun)
        assertEquals(Color(0xFF2B6FBF), LightNimbus.rain)
        assertEquals(20.dp, Tokens.Radius.card)
        assertEquals(0xFF205196.toInt() to 0xFF4477AB.toInt(), Tokens.Widget.daySky["clear"])
        assertEquals(13, Tokens.typeCount)
    }

    @Test fun uvAndAirQualityShareOneScale() {
        assertEquals(WeatherPalette.uv(1.0), WeatherPalette.aqi(10))
        assertEquals(WeatherPalette.uv(12.0), WeatherPalette.aqi(120))
    }
}
