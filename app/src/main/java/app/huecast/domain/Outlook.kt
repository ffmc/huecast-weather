package app.huecast.domain

enum class Signal(val label: String) {
    Warning("Severe weather warnings"), Gusts("Strong gusts"), Rain("Rain and snow"), Heat("High temperature"), Drop("Temperature drop"), Calm("");

    companion object {
        /** The ones that can be switched off. */
        val alerts = entries - Calm
    }
}

/** One thing that is coming. [words] get shorter, [note] adds to the first of them, and it holds from [start] to [end]. */
class OutlookLine(val signal: Signal, val words: List<String>, val note: String? = null, val start: Long = 0, val end: Long = 0, val snow: Boolean = false, val hazard: Hazard = Hazard.Other, val severity: Severity = Severity.Unknown)

class OutlookHour(val start: Long, val temperature: Double, val rain: Double, val likely: Boolean, val gust: Double, val wind: Double, val direction: Int, val snow: Boolean) {
    val end get() = start + 3600
}

/** What is worth knowing about the next 12 hours. */
class Outlook(
    /** The most important first. Ends with the temperature when no other line is about it. */
    val lines: List<OutlookLine>,
    val hours: List<OutlookHour>,
    /** The next moment the widget would change without new data. */
    val changesAt: Long?,
) {
    companion object {
        const val GUST = 50.0
        const val STRONG_GUST = 70.0
        const val HEAT = 32.0
        const val DROP = 6.0
        const val CHANCE = 50
        private const val HOUR = 3600L
        private const val WINDOW = 12 * HOUR

        /** MeteoAlarm names a warning by its level colour, and the widget already shows the level as a colour of its own. */
        private val levelColour = Regex("^(orange|red)\\b", RegexOption.IGNORE_CASE)

        private class Span(val start: Long, val end: Long, val hit: Boolean)

        fun of(bundle: WeatherBundle, now: Long, units: UnitFormatter, time: TimeFormat, hidden: Set<Signal> = emptySet()): Outlook {
            fun at(t: Long) = if ((t + bundle.utcOffsetSeconds) % HOUR == 0L) time.hour(t) else time.clock(t)
            fun dated(t: Long) = if (t - now > WINDOW) "${time.weekday(t)} ${at(t)}" else at(t)

            val hasChance = bundle.hourly.any { it.precipProbability > 0 } || bundle.hourly.none { it.precipitation > 0 }
            val current = bundle.current.temperature.takeIf { now - bundle.fetchedAt <= 90 * 60 }
            val hours = (bundle.hourly + bundle.later).filter { it.time + HOUR > now && it.time < now + WINDOW }.take(12).mapIndexed { i, it ->
                OutlookHour(
                    it.time, current?.takeIf { i == 0 } ?: it.temperature, it.precipitation,
                    if (hasChance) it.precipProbability >= CHANCE else it.precipitation >= Intensity.LIGHT,
                    it.windGust, it.windSpeed, it.windDirection, it.condition.isSnow,
                )
            }
            val end = hours.lastOrNull()?.end ?: now
            val changes = mutableListOf<Long>()
            hours.firstOrNull()?.let { changes += it.end }

            fun until(stop: Long) = if (stop >= end) "past ${at(stop)}" else "until ${at(stop)}"
            /** "[name] from 14:00" before it starts, "[name] until 18:00" once it has, then shorter. */
            fun words(name: String, short: String, start: Long, stop: Long, before: String): List<String> {
                changes += listOf(start, stop)
                return if (start > now) listOf("$name $before ${at(start)}", "$short ${at(start)}", at(start)) else listOf("$name ${until(stop)}", "$short now", "Now")
            }

            val severe = bundle.alerts.filter {
                Signal.Warning !in hidden && it.severity >= Severity.Severe && it.severity != Severity.Unknown && (it.expires ?: Long.MAX_VALUE) > now && (it.onset ?: 0) < end
            }.maxWithOrNull(compareBy<WeatherAlert> { it.severity }.thenByDescending { it.onset ?: 0 })
            val warning = severe?.let { a ->
                val start = a.onset ?: 0
                val name = a.event.replace(levelColour, a.severity.name)
                changes += listOfNotNull(start, start + HOUR, a.expires)
                OutlookLine(
                    Signal.Warning, listOf(name) + if (start > now) listOf("Warning ${at(start)}", at(start)) else listOf("Warning now", "Now"),
                    listOfNotNull(if (start > now) at(start) else null, a.expires?.let { (if (start > now) "to " else "until ") + dated(it) }).joinToString(" ").ifEmpty { null },
                    start, a.expires ?: Long.MAX_VALUE, hazard = a.hazardOrName(), severity = a.severity,
                )
            }

            val wet = rain(bundle, hours, now)
            val rain = wet?.takeIf { Signal.Rain !in hidden }?.let { (start, stop, noun) ->
                OutlookLine(Signal.Rain, words(noun, noun, start, stop, "at"), until(stop).takeIf { start > now }, start, stop, snow = hours.any { it.end > start && it.start < stop && it.snow })
            }

            val gusty = hours.filter { it.gust >= GUST }
            val peak = gusty.maxOfOrNull { it.gust } ?: 0.0
            val gusts = if (gusty.isEmpty() || Signal.Gusts in hidden) null else {
                OutlookLine(Signal.Gusts, words("Strong gusts", "Gusts", gusty.first().start, gusty.last().end, "from"), "up to ${units.wind(peak)}", gusty.first().start, gusty.last().end)
            }

            val top = hours.maxByOrNull { it.temperature }
            val heat = top?.takeIf { it.temperature >= HEAT && Signal.Heat !in hidden }?.let {
                val stop = hours.last { h -> h.temperature >= HEAT }.end
                val value = units.temp(it.temperature)
                OutlookLine(Signal.Heat, listOf(if (it.start > now) "Up to $value at ${at(it.start)}" else "Up to $value now", "Up to $value", value), "hot ${until(stop)}")
            }

            val fall = hours.flatMapIndexed { i, a -> hours.drop(i + 1).take(3).map { a to it } }.maxByOrNull { (a, b) -> a.temperature - b.temperature }
                ?.takeIf { (a, b) -> heat == null && Signal.Drop !in hidden && a.temperature - b.temperature >= DROP }
            val drop = fall?.let { (a, b) ->
                val value = units.temp(b.temperature)
                OutlookLine(Signal.Drop, listOf("Down to $value by ${at(b.start)}", "Down to $value", value), "from ${units.temp(a.temperature)}")
            }

            val low = hours.minOfOrNull { it.temperature }?.let(units::temp)
            val high = top?.temperature?.let(units::temp)
            val range = if (low == high) "Steady at $low" else "$low to $high"
            val dry = if (wet != null || hours.isEmpty()) null else when (time.hourOfDay(end)) {
                in 18..23 -> "until tonight"
                in 0..5 -> "until tomorrow"
                else -> "until ${at(end)}"
            }
            val begun = warning != null && warning.start < now - HOUR
            val alerts = listOfNotNull(warning.takeIf { !begun }, gusts.takeIf { peak >= STRONG_GUST }, rain, gusts.takeIf { peak < STRONG_GUST }, heat, drop, warning.takeIf { begun })
            val calm = when {
                hours.isEmpty() -> OutlookLine(Signal.Calm, listOf("No forecast yet", "No data"))
                alerts.isEmpty() && dry != null -> OutlookLine(Signal.Calm, listOf("Dry $dry", "Dry"), range)
                else -> OutlookLine(Signal.Calm, listOf(range))
            }
            return Outlook(if (heat != null || drop != null) alerts else alerts + calm, hours, changes.filter { it > now }.minOrNull())
        }

        /** Start, end and name of the first wet spell; dry gaps under an hour do not end it. */
        private fun rain(bundle: WeatherBundle, hours: List<OutlookHour>, now: Long): Triple<Long, Long, String>? {
            val quarters = bundle.minutely.map { Span(it.time, it.time + 900, it.intensity >= Intensity.LIGHT) }.filter { it.end > now }
            val fine = quarters.lastOrNull()?.end ?: now
            val spans = quarters + hours.filter { it.end > fine }.map { Span(maxOf(it.start, fine), it.end, it.likely) }
            val wet = spans.filter { it.hit }
            val first = wet.firstOrNull() ?: return null
            var stop = first.end
            for (s in wet) if (s.start - stop < HOUR) stop = maxOf(stop, s.end) else break
            val condition = bundle.hourly.firstOrNull { it.time + HOUR > first.start && it.time < stop && it.condition.isPrecip }?.condition
            val noun = Summary.precipNoun(condition ?: Condition.Rain).replaceFirstChar { it.uppercase() }
            return Triple(first.start, stop, noun)
        }
    }
}
