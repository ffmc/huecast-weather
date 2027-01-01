package app.huecast.ui.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.huecast.domain.Severity
import app.huecast.domain.ColorSet

val LocalColorSet = compositionLocalOf { ColorSet.Standard }

/** Colours that carry weather meaning. Shared by the app UI and the widget bitmaps. */
object WeatherPalette {

    /** Colour for a temperature in °C on the chosen scale, used for bars and curves. */
    fun temperature(celsius: Double, palette: ColorSet): Color {
        val stops = palette.stops
        if (celsius <= stops.first().first) return Color(stops.first().second)
        if (celsius >= stops.last().first) return Color(stops.last().second)
        val i = stops.indexOfLast { it.first <= celsius }
        val (t0, c0) = stops[i]
        val (t1, c1) = stops[i + 1]
        return lerp(Color(c0), Color(c1), ((celsius - t0) / (t1 - t0)).toFloat())
    }

    fun severity(s: Severity, set: ColorSet): Color = when (s) {
        Severity.Extreme -> set.levels.veryHigh
        Severity.Severe -> set.levels.high
        Severity.Moderate -> set.levels.moderate
        Severity.Minor -> set.levels.good
        Severity.Unknown -> set.levels.unknown
    }

    fun uv(uv: Double, set: ColorSet): Color = when {
        uv < 3 -> set.levels.good
        uv < 6 -> set.levels.moderate
        uv < 8 -> set.levels.high
        uv < 11 -> set.levels.veryHigh
        else -> set.levels.extreme
    }

    fun aqi(aqi: Int, set: ColorSet): Color = when {
        aqi <= 20 -> set.levels.good
        aqi <= 40 -> set.levels.fair
        aqi <= 60 -> set.levels.moderate
        aqi <= 80 -> set.levels.high
        aqi <= 100 -> set.levels.veryHigh
        else -> set.levels.extreme
    }

    /** From none (0) to very high (4). */
    fun pollen(level: Int, set: ColorSet): Color = when (level) {
        0, 1 -> set.levels.good
        2 -> set.levels.moderate
        3 -> set.levels.high
        else -> set.levels.veryHigh
    }
}
