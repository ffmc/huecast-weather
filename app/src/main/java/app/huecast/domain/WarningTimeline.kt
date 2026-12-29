package app.huecast.domain

/** Everything about one hazard. [periods] are the ones not over yet; those in effect have no start. */
data class WarningTimeline(val hazard: Hazard, val periods: List<LevelPeriod>, val steps: List<WarningStep>, val sources: List<String>) {
    /** The current or next period of the most serious level. */
    val worst: LevelPeriod get() = periods.maxBy { it.severity.ordinalRank() }
}

/**
 * A change of level, or the end when [level] is null. A null [at] means it is already in effect, or that no end was given.
 * [overlapped] are less serious warnings that no step shows as its own. [sameAs] is an earlier step with the same text.
 */
data class WarningStep(
    val at: Long?,
    val change: String,
    val level: Severity? = null,
    val alerts: List<WeatherAlert> = emptyList(),
    val overlapped: List<WeatherAlert> = emptyList(),
    val sameAs: WarningStep? = null,
)

/** One per hazard, most serious first, then the one that starts first. */
fun warningTimelines(alerts: List<WeatherAlert>, now: Long): List<WarningTimeline> =
    hazardPeriods(alerts, now).map { (hazard, all) ->
        val group = alerts.current(now).filter { it.hazardOrName() == hazard }
        val periods = remaining(all, now)
        WarningTimeline(hazard, periods, steps(periods, group), group.map { it.source }.distinct())
    }.sortedWith(compareByDescending<WarningTimeline> { it.worst.severity.ordinalRank() }.thenBy { it.periods.first().start ?: Long.MIN_VALUE })

private fun steps(periods: List<LevelPeriod>, alerts: List<WeatherAlert>): List<WarningStep> {
    val own = periods.map { p -> alerts.filter { it.severity == p.severity && it.period().overlaps(p) } }
    val overlapped = (alerts - own.flatten().toSet()).groupBy { a -> periods.indexOfFirst { a.period().overlaps(it) } }
    val steps = mutableListOf<WarningStep>()
    periods.forEachIndexed { i, p ->
        val step = WarningStep(p.start, change(periods, i), p.severity, own[i], overlapped[i].orEmpty())
        steps += step.copy(sameAs = steps.firstOrNull { it.sameAs == null && it.level != null && it.texts() == step.texts() })
        if (p.end == null) steps += WarningStep(null, "No end time given")
        else if (periods.getOrNull(i + 1)?.start != p.end) steps += WarningStep(p.end, "Ends")
    }
    return steps
}

private fun change(periods: List<LevelPeriod>, i: Int): String {
    val level = periods[i].severity
    val before = periods.getOrNull(i - 1)?.takeIf { it.end == periods[i].start } ?: return level.label
    val verb = when {
        level.ordinalRank() > before.severity.ordinalRank() -> "Rises to"
        periods.take(i).any { it.severity == level } -> "Back to"
        else -> "Drops to"
    }
    return "$verb ${level.label.lowercase()}"
}

private fun WarningStep.texts() = listOf(alerts, overlapped).map { group -> group.map { listOf(it.event, it.headline, it.description, it.instruction) }.toSet() }

private fun LevelPeriod.overlaps(other: LevelPeriod) =
    (start ?: Long.MIN_VALUE) < (other.end ?: Long.MAX_VALUE) && (other.start ?: Long.MIN_VALUE) < (end ?: Long.MAX_VALUE)
