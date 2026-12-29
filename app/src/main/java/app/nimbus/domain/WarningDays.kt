package app.nimbus.domain

import kotlinx.serialization.Serializable

private const val DAY = 86400L

/** A null [start] means it is already in effect; a null [end] means none was given. */
@Serializable
data class LevelPeriod(val severity: Severity, val start: Long?, val end: Long?)

data class HazardDay(val hazard: Hazard, val periods: List<LevelPeriod>, val alerts: List<WeatherAlert>) {
    val severity: Severity get() = periods.maxBy { it.severity.ordinalRank() }.severity
}

/** One day, or several in a row whose signs would look the same. */
data class WarningDay(val start: Long, val hazards: List<HazardDay>, val end: Long = start + DAY) {
    val days: Int get() = ((end - start) / DAY).toInt()
}

// US feeds can give only the message's expiry, which may come before the warning starts.
private fun WeatherAlert.period() = LevelPeriod(severity, onset, expires?.takeIf { onset == null || it > onset })

private fun List<WeatherAlert>.byHazard(now: Long) = current(now).groupBy { it.hazardOrName() }

/** Unbroken stretches of one level, in time order. Where levels overlap, the most serious one counts. */
fun hazardPeriods(alerts: List<WeatherAlert>, now: Long): Map<Hazard, List<LevelPeriod>> =
    alerts.byHazard(now).mapValues { (_, group) -> levels(group.map { it.period() }) }

private fun levels(periods: List<LevelPeriod>): List<LevelPeriod> {
    val spans = periods.map { Triple(it.start ?: Long.MIN_VALUE, it.end ?: Long.MAX_VALUE, it.severity) }
    val joined = mutableListOf<LevelPeriod>()
    spans.flatMap { listOf(it.first, it.second) }.distinct().sorted().zipWithNext { from, to ->
        val level = spans.filter { it.first <= from && it.second >= to }.maxByOrNull { it.third.ordinalRank() }?.third ?: return@zipWithNext
        val end = to.takeIf { it != Long.MAX_VALUE }
        val last = joined.lastOrNull()
        if (last?.end == from && last.severity == level) joined[joined.lastIndex] = last.copy(end = end)
        else joined += LevelPeriod(level, from.takeIf { it != Long.MIN_VALUE }, end)
    }
    return joined
}

/** The days from today on that have a warning, with matching days in a row joined. Days run from midnight to midnight in the place's time zone. */
fun warningDays(alerts: List<WeatherAlert>, now: Long, time: TimeFormat): List<WarningDay> {
    val today = time.startOfDay(now)
    return alerts.byHazard(now).flatMap { (hazard, group) ->
        val periods = levels(group.map { it.period() })
        periods.flatMap { it.days(today, time) }.distinct().map { day ->
            day to HazardDay(hazard, periods.mapNotNull { it.on(day, today, time) }, group.filter { it.period().covers(day, today, time) })
        }
    }.groupBy({ it.first }, { it.second }).toSortedMap().map { (day, hazards) ->
        WarningDay(day, hazards.sortedWith(compareByDescending<HazardDay> { it.severity.ordinalRank() }.thenBy { it.periods.first().start ?: Long.MIN_VALUE }))
    }.fold(emptyList()) { joined, day ->
        val last = joined.lastOrNull()
        if (last != null && last.end == day.start && last.levels() == day.levels()) joined.dropLast(1) + last.joinedWith(day) else joined + day
    }
}

private fun WarningDay.levels() = hazards.associate { it.hazard to it.severity }

private fun WarningDay.joinedWith(next: WarningDay) = WarningDay(
    start,
    hazards.map { a ->
        val b = next.hazards.first { it.hazard == a.hazard }
        HazardDay(a.hazard, levels(a.periods + b.periods), (a.alerts + b.alerts).distinct())
    },
    next.end,
)

private fun LevelPeriod.days(today: Long, time: TimeFormat): List<Long> {
    val first = maxOf(today, time.startOfDay(start ?: today))
    return if (end == null) listOf(first) else (first until end step DAY).toList()
}

private fun LevelPeriod.covers(day: Long, today: Long, time: TimeFormat) =
    if (end == null) day >= days(today, time).single() else day in days(today, time)

private fun LevelPeriod.on(day: Long, today: Long, time: TimeFormat): LevelPeriod? = when {
    day !in days(today, time) -> null
    end == null -> this
    else -> copy(start = if (start == null && day == today) null else maxOf(start ?: day, day), end = minOf(end, day + DAY))
}
