package app.huecast.domain

import app.huecast.ui.theme.Tokens

/** Simplified weather condition derived from WMO weather codes, as used by Open-Meteo. */
enum class Condition(val label: String, val isPrecip: Boolean = false) {
    Clear("Clear"),
    MostlyClear("Mostly clear"),
    PartlyCloudy("Partly cloudy"),
    Cloudy("Cloudy"),
    Overcast("Overcast"),
    Fog("Foggy"),
    Drizzle("Drizzle", true),
    Rain("Rain", true),
    HeavyRain("Heavy rain", true),
    FreezingRain("Freezing rain", true),
    Sleet("Sleet", true),
    Snow("Snow", true),
    HeavySnow("Heavy snow", true),
    Thunderstorm("Thunderstorm", true);

    val isSnow get() = this == Snow || this == HeavySnow

    companion object {
        /** Code 3 covers every sky from mostly cloudy up: the [cover] in percent tells cloudy from overcast, and an unknown one (0 or null) is overcast. */
        fun fromWmo(code: Int, cover: Int? = null): Condition = when (code) {
            0 -> Clear
            1 -> MostlyClear
            2 -> PartlyCloudy
            3 -> if (cover != null && cover in 1..84) Cloudy else Overcast
            45, 48 -> Fog
            51, 53, 55 -> Drizzle
            56, 57, 66, 67 -> FreezingRain
            61, 63, 80, 81 -> Rain
            65, 82 -> HeavyRain
            71, 73, 77, 85 -> Snow
            75, 86 -> HeavySnow
            95, 96, 99 -> Thunderstorm
            else -> if (code in 68..69) Sleet else Overcast
        }
    }
}

/** Precipitation intensity bands (mm/h), light / moderate / heavy. */
enum class Intensity(val label: String) {
    None(""), Light("Light"), Moderate("Moderate"), Heavy("Heavy");

    companion object {
        val LIGHT = Tokens.Steps.rain[1].second
        val MODERATE = Tokens.Steps.rain[2].second
        val HEAVY = Tokens.Steps.rain[3].second

        fun of(mmPerHour: Double): Intensity = when {
            mmPerHour >= HEAVY -> Heavy
            mmPerHour >= MODERATE -> Moderate
            mmPerHour >= LIGHT -> Light
            else -> None
        }
    }
}
