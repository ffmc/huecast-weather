package app.nimbus.domain

import kotlinx.serialization.Serializable

private const val DAY = 86400L

/** A null [start] means it is already in effect; a null [end] means none was given. */
@Serializable
data class LevelPeriod(val severity: Severity, val start: Long?, val end: Long?)

data class HazardDay(val hazard: Hazard, val periods: List<LevelPeriod>, val alerts: List<WeatherAlert>) {
    val severity: Severity get() = periods.maxBy { it.severity.ordinalRank() }.severity
}

data class WarningDay(val start: Long, val hazards: List<HazardDay>)

// US feeds can give only the message's expiry, which may come before the warning starts.
private fun WeatherAlert.period() = LevelPeriod(severity, onset, expires?.takeIf { onset == null || it > onset })

private fun List<WeatherAlert>.byHazard(now: Long) = current(now).groupBy { it.hazard ?: hazardOf(it.event) }

/** Unbroken stretches of one level, in time order. Where levels overlap, the most serious one counts. */
fun hazardPeriods(alerts: List<WeatherAlert>, now: Long): Map<Hazard, List<LevelPeriod>> =
    alerts.byHazard(now).mapValues { (_, group) -> levels(group.map { it.period() }) }

private fun levels(periods: List<LevelPeriod>): List<LevelPeriod> {
    val (open, closed) = periods.partition { it.end == null }
    val edges = closed.flatMap { listOf(it.start ?: Long.MIN_VALUE, it.end!!) }.distinct().sorted()
    val joined = mutableListOf<LevelPeriod>()
    edges.zipWithNext { from, to ->
        val level = closed.filter { (it.start ?: Long.MIN_VALUE) <= from && it.end!! >= to }.maxByOrNull { it.severity.ordinalRank() }?.severity
            ?: return@zipWithNext
        val last = joined.lastOrNull()
        if (last?.end == from && last.severity == level) joined[joined.lastIndex] = last.copy(end = to)
        else joined += LevelPeriod(level, from.takeIf { it != Long.MIN_VALUE }, to)
    }
    return (joined + open.distinct()).sortedBy { it.start ?: Long.MIN_VALUE }
}

/** The days from today on that have a warning. Days run from midnight to midnight in the place's time zone. */
fun warningDays(alerts: List<WeatherAlert>, now: Long, time: TimeFormat): List<WarningDay> {
    val today = time.startOfDay(now)
    return alerts.byHazard(now).flatMap { (hazard, group) ->
        val periods = levels(group.map { it.period() })
        periods.flatMap { it.days(today, time) }.distinct().map { day ->
            day to HazardDay(hazard, periods.mapNotNull { it.on(day, today, time) }, group.filter { day in it.period().days(today, time) })
        }
    }.groupBy({ it.first }, { it.second }).toSortedMap().map { (day, hazards) ->
        WarningDay(day, hazards.sortedWith(compareByDescending<HazardDay> { it.severity.ordinalRank() }.thenBy { it.periods.first().start ?: Long.MIN_VALUE }))
    }
}

private fun LevelPeriod.days(today: Long, time: TimeFormat): List<Long> {
    val first = maxOf(today, time.startOfDay(start ?: today))
    return if (end == null) listOf(first) else (first until end step DAY).toList()
}

private fun LevelPeriod.on(day: Long, today: Long, time: TimeFormat): LevelPeriod? = when {
    day !in days(today, time) -> null
    end == null -> this
    else -> copy(start = if (start == null && day == today) null else maxOf(start ?: day, day), end = minOf(end, day + DAY))
}
