package app.huecast.ui.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.huecast.domain.Condition
import app.huecast.domain.Severity
import app.huecast.domain.TempPalette

val LocalTempPalette = compositionLocalOf { TempPalette.Current }

/** Colours that carry weather meaning. Shared by the app UI and the widget bitmaps. */
object WeatherPalette {

    /** Two-stop gradient for the current weather, for the top of the app and widget nights. */
    fun skyGradient(c: Condition, day: Boolean): Pair<Color, Color> = if (day) when (c) {
        Condition.Clear, Condition.MostlyClear -> Color(0xFF2A6CC8) to Color(0xFF5B9FE4)
        Condition.PartlyCloudy -> Color(0xFF3A76C0) to Color(0xFF6BA2D6)
        Condition.Cloudy -> Color(0xFF5C7086) to Color(0xFF8296AA)
        Condition.Fog -> Color(0xFF76848F) to Color(0xFFA0ABB5)
        Condition.Snow, Condition.HeavySnow -> Color(0xFF6C8199) to Color(0xFFA4B5C8)
        Condition.Thunderstorm -> Color(0xFF2A2E41) to Color(0xFF515870)
        Condition.HeavyRain -> Color(0xFF2E3B4F) to Color(0xFF546478)
        else -> Color(0xFF3E506A) to Color(0xFF6A7E96)
    } else when (c) {
        Condition.Clear, Condition.MostlyClear -> Color(0xFF070E2A) to Color(0xFF2A3F78)
        Condition.PartlyCloudy -> Color(0xFF0C1530) to Color(0xFF2D3E69)
        Condition.Cloudy -> Color(0xFF19212F) to Color(0xFF3A4658)
        Condition.Fog -> Color(0xFF29313B) to Color(0xFF4B5663)
        Condition.Snow, Condition.HeavySnow -> Color(0xFF29344A) to Color(0xFF54647C)
        Condition.Thunderstorm -> Color(0xFF14131F) to Color(0xFF38364E)
        else -> Color(0xFF111A2B) to Color(0xFF34435A)
    }

    /** The widget background: by day deeper than [skyGradient], because small white text sits directly on it. */
    fun widgetSky(c: Condition, day: Boolean): Pair<Color, Color> {
        if (!day) return skyGradient(c, false)
        val name = when (c) {
            Condition.Clear, Condition.MostlyClear -> "clear"
            Condition.PartlyCloudy -> "partlyCloudy"
            Condition.Cloudy -> "cloudy"
            Condition.Fog -> "fog"
            Condition.Snow, Condition.HeavySnow -> "snow"
            Condition.Drizzle, Condition.Rain, Condition.FreezingRain, Condition.Sleet -> "rain"
            Condition.HeavyRain -> "heavyRain"
            Condition.Thunderstorm -> "thunderstorm"
        }
        val (from, to) = Tokens.Widget.daySky.getValue(name)
        return Color(from) to Color(to)
    }

    /** The gradient behind the header: [skyGradient], washed out in light mode so dark text stays readable. */
    fun appSky(c: Condition, day: Boolean, dark: Boolean): Pair<Color, Color> {
        val (from, to) = skyGradient(c, day)
        val mix = { x: Color -> if (dark) lerp(x, Color.Black, 0.35f) else lerp(x, Color.White, 0.72f) }
        return mix(from) to mix(to)
    }

    /** Colour for a temperature in °C on the chosen scale, used for bars and curves. */
    fun temperature(celsius: Double, palette: TempPalette): Color {
        val stops = palette.stops
        if (celsius <= stops.first().first) return Color(stops.first().second)
        if (celsius >= stops.last().first) return Color(stops.last().second)
        val i = stops.indexOfLast { it.first <= celsius }
        val (t0, c0) = stops[i]
        val (t1, c1) = stops[i + 1]
        return lerp(Color(c0), Color(c1), ((celsius - t0) / (t1 - t0)).toFloat())
    }

    /** Colours for the levels of [app.huecast.domain.Notable]: [quiet] for unremarkable values, then up the ramp. */
    fun rainSteps(quiet: Color): List<Color> = listOf(quiet) + Tokens.Ramp.rain.subList(1, 4)
    fun windSteps(quiet: Color): List<Color> = listOf(quiet) + Tokens.Ramp.wind.subList(1, 4)

    fun severity(s: Severity): Color = when (s) {
        Severity.Extreme -> Tokens.Level.veryHigh
        Severity.Severe -> Tokens.Level.high
        Severity.Moderate -> Tokens.Level.moderate
        Severity.Minor -> Tokens.Level.good
        Severity.Unknown -> Tokens.Level.unknown
    }

    fun uv(uv: Double): Color = when {
        uv < 3 -> Tokens.Level.good
        uv < 6 -> Tokens.Level.moderate
        uv < 8 -> Tokens.Level.high
        uv < 11 -> Tokens.Level.veryHigh
        else -> Tokens.Level.extreme
    }

    fun aqi(aqi: Int): Color = when {
        aqi <= 20 -> Tokens.Level.good
        aqi <= 40 -> Tokens.Level.fair
        aqi <= 60 -> Tokens.Level.moderate
        aqi <= 80 -> Tokens.Level.high
        aqi <= 100 -> Tokens.Level.veryHigh
        else -> Tokens.Level.extreme
    }
}
