package app.nimbus.domain

private const val DAY = 86400L

val Severity.label: String get() = if (this == Severity.Unknown) "Advisory" else name

/** "Today", "Tomorrow", "Thu", or "5 Jan" from a week ahead. */
fun signDay(day: Long, now: Long, time: TimeFormat): String = when (val ahead = daysAhead(day, now, time)) {
    0L, 1L -> time.relativeDay(day, now, short = false)
    else -> if (ahead < 7) time.weekday(day) else time.date(day)
}

/** "Thu", or "Thu – Fri" for joined days. */
fun signDays(day: WarningDay, now: Long, time: TimeFormat): String = range(day) { signDay(it, now, time) }

/** "Thursday", or "Thursday – Friday" for joined days. */
fun headingDays(day: WarningDay, now: Long, time: TimeFormat): String = range(day) { time.relativeDay(it, now, short = false) }

/** "31 Dec", or "31 Dec – 1 Jan" for joined days. */
fun headingDates(day: WarningDay, time: TimeFormat): String = range(day, name = time::date)

private fun range(day: WarningDay, separator: String = " – ", name: (Long) -> String) =
    if (day.days == 1) name(day.start) else name(day.start) + separator + name(day.end - DAY)

fun signSpoken(day: WarningDay, now: Long, time: TimeFormat): String {
    val name = range(day, " to ") { time.relativeDay(it, now, short = false) + if (daysAhead(it, now, time) < 7) "" else " ${time.date(it)}" }
    return "$name: " + day.hazards.joinToString("; ") { "${it.hazard.label}, ${it.severity.label}".lowercase() }
}

private fun daysAhead(day: Long, now: Long, time: TimeFormat) = (day - time.startOfDay(now)) / DAY

/** The times of a period already cut to [day]. */
fun periodText(p: LevelPeriod, day: WarningDay, now: Long, time: TimeFormat): String {
    if (day.days > 1) return joinedPeriodText(p, day, now, time)
    val end = p.end?.let { if (it == day.end) "midnight" else time.clock(it) }
    return when {
        end == null -> if (p.start != null && p.start > now) "From ${time.clock(p.start)}" else "In effect, no end time given"
        p.start == null -> "Until $end"
        p.start == day.start && p.end == day.end -> "All day"
        else -> "${if (p.start == day.start) "midnight" else time.clock(p.start)} – $end"
    }
}

/** "Midnight" does not say which end of a named day it is, so here a day starts at 00:00 and ends at "end of Fri". */
private fun joinedPeriodText(p: LevelPeriod, day: WarningDay, now: Long, time: TimeFormat): String {
    fun name(epoch: Long) = if (day.days > 7) time.date(epoch) else time.weekday(epoch)
    fun dated(epoch: Long) = "${name(epoch)} ${time.clock(epoch)}"
    val lastDay = p.end?.let { time.startOfDay(it - 1) }
    val atMidnight = p.end != null && p.end == time.startOfDay(p.end)
    val end = p.end?.let { if (atMidnight) "end of ${name(lastDay!!)}" else dated(it) }
    return when {
        end == null -> if (p.start != null && p.start > now) "From ${dated(p.start)}" else "In effect, no end time given"
        p.start == null -> "Until $end"
        p.start == day.start && p.end == day.end -> "All day"
        time.startOfDay(p.start) == lastDay -> "${dated(p.start)} – ${if (atMidnight) "midnight" else time.clock(p.end)}"
        else -> "${dated(p.start)} – $end"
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
