package app.huecast.domain

import app.huecast.ui.theme.Tokens
import kotlin.math.roundToInt

/**
 * A day of the forecast, from one morning to the next. [point] has the numbers of those hours, and its date is when the day starts.
 * The sun and UV stay those of the calendar day. [tonight] is what is left of the night before today, only until the morning.
 */
class ForecastDay(val point: DayPoint, val strip: List<StripHour>, val hours: List<HourPoint>, val tonight: Boolean = false)

private const val DAY = 86_400L

/**
 * The sky of a day with these [hours]: the most severe when it storms, snows or is likely to rain.
 * Otherwise the middle one by day, or by [night], as WMO codes go from clear to overcast, fog and drizzle.
 */
internal fun DayPoint.withSky(hours: List<HourPoint>, night: Boolean): DayPoint {
    val worst = hours.maxOf { it.weatherCode }
    val falls = precipProbability >= Outlook.POSSIBLE || hours.any { it.precipitation >= Tokens.Steps.rain[1].second || it.condition.isSnow }
    if (falls || Condition.fromWmo(worst) == Condition.Thunderstorm) return copy(weatherCode = worst, cloudCover = null)
    val seen = hours.filter { it.isDay != night }.ifEmpty { hours }.sortedBy { it.weatherCode }
    return copy(weatherCode = seen[(seen.size - 1) / 2].weatherCode, cloudCover = seen.map { it.cloudCover }.average().roundToInt())
}

/** The days from [now] on. Before the morning, the first is tonight. */
fun forecastDays(bundle: WeatherBundle, now: Long): List<ForecastDay> {
    val time = TimeFormat(bundle.utcOffsetSeconds, is24h = true)
    val midnight = time.startOfDay(now)
    val hours = bundle.past + bundle.hourly + bundle.later

    fun day(of: DayPoint, start: Long, from: Long, tonight: Boolean = false): ForecastDay {
        val window = from until start + DAY
        val strip = bundle.stripHours.filter { it.time in window }
        val points = hours.filter { it.time in window }
        // Where a short forecast ends, a few hours say less than the calendar day's own numbers.
        val enough = (window.last - window.first + 1) / 3600 * 3 / 4
        var point = of.copy(date = start, uvMax = if (tonight) 0.0 else of.uvMax)
        if (strip.size >= enough) point = point.copy(
            tempMin = strip.minOf { it.temperature }, tempMax = strip.maxOf { it.temperature }, precipSum = strip.sumOf { it.precipitation },
        )
        if (points.size >= enough) {
            val windiest = points.maxBy { it.windSpeed }
            point = point.copy(
                precipProbability = points.maxOf { it.precipProbability },
                snowSum = points.sumOf { it.snowfall },
                windMax = windiest.windSpeed, windDirection = windiest.windDirection, gustMax = points.maxOf { it.windGust },
            ).withSky(points, tonight)
        }
        return ForecastDay(point, strip, points, tonight)
    }

    val days = bundle.daily.filter { it.date >= midnight }
    val tonight = days.firstOrNull()?.takeIf { now < midnight + MORNING }?.let { day(it, midnight + MORNING - DAY, midnight, tonight = true) }
    return listOfNotNull(tonight) + days.map { day(it, it.date + MORNING, it.date + MORNING) }
}
