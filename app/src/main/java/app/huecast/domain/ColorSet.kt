package app.huecast.domain

import app.huecast.ui.theme.Levels
import app.huecast.ui.theme.Tokens

/** The colours the user can choose: a scale for temperature, as (°C, ARGB) stops, and the levels. */
enum class ColorSet(val label: String, val short: String, val stops: List<Pair<Double, Long>>, val levels: Levels) {
    Standard("Standard", "Standard", Tokens.Temperature.standard, Tokens.Level.standard),
    ColorBlind("Colour-blind friendly", "Colour-blind", Tokens.Temperature.colorBlind, Tokens.Level.colorBlind),
}
