package app.huecast.domain

import app.huecast.ui.theme.Tokens

/** The next 24 hours in steps of three, for the cards and the pages behind them. */
const val AHEAD_HOURS = 24
const val STEP_HOURS = 3
private const val WET_MM = 0.1

fun <T> List<T>.steps(): List<List<T>> = take(AHEAD_HOURS).chunked(STEP_HOURS)

/** When a level first changes, as in "Fair from 19:00", or that it stays. [names] are the levels of the hours at [times]. */
fun changeNote(names: List<String>, times: List<Long>, time: TimeFormat): String {
    val now = names.firstOrNull() ?: return ""
    val i = names.take(AHEAD_HOURS).indexOfFirst { it != now }
    return if (i < 0) "Stays ${now.lowercase()}" else "${names[i]} from ${time.hour(times[i])}"
}

/** Open-Meteo counts 7 cm of snow as 10 mm of water. */
private const val CM_PER_MM = 0.7

/** Whether at least half of the water falls as snow, or null when none falls. */
fun mostlySnow(mm: Double, cm: Double): Boolean? = if (mm < WET_MM) null else cm / CM_PER_MM >= mm / 2

/** What falls in some hours: the snow in cm if it is most of it, otherwise the water in mm. */
class Fall(hours: List<HourPoint>) {
    private val wet = hours.filter { it.precipitation >= WET_MM }
    private val cm = wet.filter { it.condition.isSnow }.sumOf { it.snowfall }
    private val mm = hours.sumOf { it.precipitation }
    val snow = if (cm > 0) mostlySnow(mm, cm) == true else wet.isNotEmpty() && wet.all { it.condition.isSnow }
    /** Forecasts saved before 1.6.0 have no depth for their snow. */
    private val inCm = snow && cm > 0
    val amount = if (inCm) cm else mm
    /** The heaviest hour, in mm. */
    val most = wet.maxOfOrNull { it.precipitation } ?: 0.0
    val word = if (snow) snowWord(wet.maxOfOrNull { it.snowfall } ?: 0.0) else null
    fun text(units: UnitFormatter) = if (inCm) units.snow(amount) else units.precip(amount)
}

fun snowWord(cmPerHour: Double) = Tokens.Steps.snow.last { it.second <= cmPerHour || it.second == 0.0 }.first.takeIf { it != "None" }

/** When it rains or snows in the next 24 hours. When one turns into the other, when each starts. */
fun rainNote(hours: List<HourPoint>, time: TimeFormat): String {
    val next = hours.take(AHEAD_HOURS)
    fun noun(i: Int) = Summary.precipNoun(next[i].condition)
    fun at(i: Int) = time.hour(next[i].time)
    val from = next.indexOfFirst { it.precipitation >= WET_MM }
    if (from < 0) return "Dry for 24 hours"
    val first = noun(from).replaceFirstChar { it.uppercase() }
    val turn = (from until next.size).firstOrNull { next[it].precipitation >= WET_MM && next[it].condition.isSnow != next[from].condition.isSnow }
    if (turn != null) return if (from == 0) "$first, ${noun(turn)} from ${at(turn)}" else "$first ${at(from)}, ${noun(turn)} ${at(turn)}"
    val until = (from until next.size).firstOrNull { next[it].precipitation < WET_MM }?.let(::at)
    return when {
        from == 0 -> if (until == null) "$first for 24 hours" else "$first until $until"
        until == null -> "$first from ${at(from)}"
        else -> "$first ${at(from)} to $until"
    }
}

/** Where the pressure goes in the next 24 hours. */
fun pressureNote(hours: List<HourPoint>, now: Double, units: UnitFormatter): String {
    val last = hours.take(AHEAD_HOURS).lastOrNull { it.pressure > 0 }?.pressure ?: return ""
    return when {
        last - now >= 2 -> "Rising to ${units.pressure(last)}"
        last - now <= -2 -> "Falling to ${units.pressure(last)}"
        else -> "Steady for 24 hours"
    }
}
