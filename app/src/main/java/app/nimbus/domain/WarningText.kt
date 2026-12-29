package app.nimbus.domain

private const val DAY = 86400L

val Severity.label: String get() = if (this == Severity.Unknown) "Advisory" else name

/** "Today", "Tomorrow", "Thu", or "5 Jan" from a week ahead. */
fun signDay(day: Long, now: Long, time: TimeFormat): String = when (val ahead = daysAhead(day, now, time)) {
    0L, 1L -> time.relativeDay(day, now, short = false)
    else -> if (ahead < 7) time.weekday(day) else time.date(day)
}

fun signSpoken(day: WarningDay, now: Long, time: TimeFormat): String {
    val name = time.relativeDay(day.start, now, short = false) + if (daysAhead(day.start, now, time) < 7) "" else " ${time.date(day.start)}"
    return "$name: " + day.hazards.joinToString("; ") { "${it.hazard.label}, ${it.severity.label}".lowercase() }
}

private fun daysAhead(day: Long, now: Long, time: TimeFormat) = (day - time.startOfDay(now)) / DAY

/** The times of a period already cut to one [day]. */
fun periodText(p: LevelPeriod, day: Long, now: Long, time: TimeFormat): String {
    val end = p.end?.let { if (it == day + DAY) "midnight" else time.clock(it) }
    return when {
        end == null -> if (p.start != null && p.start > now) "From ${time.clock(p.start)}" else "In effect, no end time given"
        p.start == null -> "Until $end"
        p.start == day && p.end == day + DAY -> "All day"
        else -> "${if (p.start == day) "midnight" else time.clock(p.start)} – $end"
    }
}

/** What is left of [periods]: those that are over are dropped, and those already in effect lose their start. */
fun remaining(periods: List<LevelPeriod>, now: Long): List<LevelPeriod> =
    periods.filter { it.end == null || it.end > now }.map { if (it.start != null && it.start <= now) it.copy(start = null) else it }

/**
 * The current or next unbroken stretch, such as "Thu 03:00 – Fri 18:00, severe from Thu 09:00",
 * and the start of a more serious one after it.
 */
fun warningSummary(periods: List<LevelPeriod>, now: Long, time: TimeFormat): String {
    fun dated(epoch: Long) = "${time.weekday(epoch)} ${time.clock(epoch)}"
    val left = remaining(periods, now)
    val run = left.take(1 + left.zipWithNext().takeWhile { (a, b) -> a.end != null && a.end == b.start }.size)
    val start = run.first().start
    val end = run.last().end
    val span = when {
        end == null -> if (start == null) "In effect" else "From ${dated(start)}"
        start == null -> "Until ${dated(end)}"
        time.startOfDay(start) == time.startOfDay(end) -> "${dated(start)} – ${time.clock(end)}"
        else -> "${dated(start)} – ${dated(end)}"
    }
    val worst = run.maxBy { it.severity.ordinalRank() }
    val level = worst.severity.label.lowercase()
    val change = when {
        run.size == 1 -> ""
        worst == run.first() -> " until ${dated(worst.end!!)}"
        else -> " from ${dated(worst.start!!)}"
    }
    val later = left.drop(run.size).maxByOrNull { it.severity.ordinalRank() }?.takeIf { it.severity.ordinalRank() > worst.severity.ordinalRank() }
    return "$span, $level$change" + later?.let { "; ${it.severity.label.lowercase()} from ${dated(it.start!!)}" }.orEmpty()
}
