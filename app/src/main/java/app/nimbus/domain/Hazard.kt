package app.nimbus.domain

import java.util.Locale

enum class Hazard(val label: String) {
    Rain("Rain"), Flood("Flood"), Storm("Storm"), Wind("Wind"), Coast("Coast"), Snow("Snow"), Ice("Ice"),
    Cold("Cold"), Heat("Heat"), Fog("Fog"), Fire("Fire"), Air("Air"), Other("Warning")
}

// The first match wins, so a longer phrase comes before the word it contains ("wind chill" before "wind").
private val hazardWords = listOf(
    Hazard.Ice to "ice storm|freezing rain",
    Hazard.Fog to "fog|nevoeiro",
    Hazard.Snow to "snow(fall)?|winter storm|winter weather|blizzard|avalanches?|neve",
    Hazard.Coast to "coastal(event)?|lakeshore flood|surf|rip current|storm surge|tsunami|beach hazards|agitação marítima",
    Hazard.Flood to "floods?|flooding|cheias|inundações",
    Hazard.Air to "dust|smoke|ashfall|air quality|air stagnation",
    Hazard.Cold to "wind chill|cold|freeze|frost|low[- ]temperature|tempo frio|geada",
    Hazard.Heat to "heat(wave)?|high[- ]temperature|tempo quente",
    Hazard.Fire to "fire|forest-?fire|red flag|incêndios?",
    Hazard.Storm to "thunderstorms?|storm|tornado|hurricane|typhoon|trovoada",
    Hazard.Wind to "winds?|gale|vento",
    Hazard.Rain to "rain(fall)?|precipitação|chuva",
    Hazard.Ice to "ice|icing|icy|sleet|freezing|gelo",
).map { (hazard, words) -> hazard to Regex("\\b($words)\\b") }

fun hazardOf(event: String): Hazard {
    val name = event.lowercase(Locale.ROOT)
    return hazardWords.firstOrNull { (_, words) -> words.containsMatchIn(name) }?.first ?: Hazard.Other
}

/** MeteoAlarm's awareness type, such as "10; Rain". Its names vary by country, but the number does not. */
fun hazardOfType(type: String, event: String): Hazard? = when (type.substringBefore(';').trim()) {
    "1" -> Hazard.Wind
    "2" -> if (hazardOf(event) == Hazard.Ice) Hazard.Ice else Hazard.Snow
    "3" -> Hazard.Storm
    "4" -> Hazard.Fog
    "5" -> Hazard.Heat
    "6" -> Hazard.Cold
    "7" -> Hazard.Coast
    "8" -> Hazard.Fire
    "9" -> Hazard.Snow
    "10" -> Hazard.Rain
    "12", "13" -> Hazard.Flood
    else -> null
}

fun List<WeatherAlert>.current(now: Long) = filter { it.expires == null || it.expires > now }

fun Severity.ordinalRank() = if (this == Severity.Unknown) -1 else ordinal

data class WarningPill(val hazard: Hazard, val severity: Severity)

fun warningPills(alerts: List<WeatherAlert>, now: Long): List<WarningPill> =
    alerts.current(now).groupBy { it.hazard ?: hazardOf(it.event) }
        .map { (hazard, group) ->
            val severity = group.maxBy { it.severity.ordinalRank() }.severity
            // No onset means it is already in effect, so it counts as the earliest.
            val onset = group.filter { it.severity == severity }.minOf { it.onset ?: Long.MIN_VALUE }
            WarningPill(hazard, severity) to onset
        }
        .sortedWith(
            compareByDescending<Pair<WarningPill, Long>> { it.first.severity.ordinalRank() }
                .thenBy { it.second > now }
                .thenBy { it.second },
        )
        .map { it.first }
