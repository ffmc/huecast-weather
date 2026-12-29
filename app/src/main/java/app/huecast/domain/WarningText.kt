package app.huecast.domain

private const val DAY = 86400L

val Severity.label: String get() = if (this == Severity.Unknown) "Advisory" else name

/** "Today", "Tomorrow", "Thu", or "5 Jan" from a week ahead. */
fun signDay(day: Long, now: Long, time: TimeFormat): String = when (val ahead = daysAhead(day, now, time)) {
    0L, 1L -> time.relativeDay(day, now, short = false)
    else -> if (ahead < 7) time.weekday(day) else time.date(day)
}

/** "Thu", or "Thu – Fri" for joined days. */
fun signDays(day: WarningDay, now: Long, time: TimeFormat): String = range(day) { signDay(it, now, time) }

private fun range(day: WarningDay, separator: String = " – ", name: (Long) -> String) =
    if (day.days == 1) name(day.start) else name(day.start) + separator + name(day.end - DAY)

fun signSpoken(day: WarningDay, now: Long, time: TimeFormat): String {
    val name = range(day, " to ") { time.relativeDay(it, now, short = false) + if (daysAhead(it, now, time) < 7) "" else " ${time.date(it)}" }
    return "$name: " + day.hazards.joinToString("; ") { "${it.hazard.label}, ${it.severity.label}".lowercase() }
}

private fun daysAhead(day: Long, now: Long, time: TimeFormat) = (day - time.startOfDay(now)) / DAY

/** "Thu 03:00", or "5 Jan 03:00" from a week ahead. */
private fun dated(epoch: Long, now: Long, time: TimeFormat, short: Boolean = true) =
    "${if (daysAhead(epoch, now, time) < 7) time.weekday(epoch, short) else time.date(epoch)} ${time.clock(epoch)}"

/** The time beside a step. It is empty when no end was given. */
fun stepTime(step: WarningStep, now: Long, time: TimeFormat, short: Boolean = true): String = when {
    step.at != null -> dated(step.at, now, time, short)
    step.level != null -> "Now"
    else -> ""
}

fun sameAsText(step: WarningStep, now: Long, time: TimeFormat): String =
    "Same as " + if (step.at == null) "now" else stepTime(step, now, time)

fun worstText(worst: LevelPeriod, now: Long, time: TimeFormat): String = "${worst.severity.label} ${span(worst, now, time, " – ", short = true)}"

fun timelineSpoken(timeline: WarningTimeline, now: Long, time: TimeFormat): String =
    "${timeline.hazard.label}, ${timeline.worst.severity.label.lowercase()}, ${span(timeline.worst, now, time, " to ", short = false)}"

private fun span(p: LevelPeriod, now: Long, time: TimeFormat, separator: String, short: Boolean): String {
    fun at(epoch: Long) = dated(epoch, now, time, short)
    return when {
        p.end == null -> if (p.start == null) "now, no end time given" else "from ${at(p.start)}"
        p.start == null -> "until ${at(p.end)}"
        time.startOfDay(p.start) == time.startOfDay(p.end) -> at(p.start) + separator + time.clock(p.end)
        else -> at(p.start) + separator + at(p.end)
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
