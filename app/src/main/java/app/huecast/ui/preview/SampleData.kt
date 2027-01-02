package app.huecast.ui.preview

import app.huecast.domain.AirHour
import app.huecast.domain.AirQuality
import app.huecast.domain.CurrentConditions
import app.huecast.domain.DayPoint
import app.huecast.domain.HourPoint
import app.huecast.domain.MinutePoint
import app.huecast.domain.Place
import app.huecast.domain.Severity
import app.huecast.domain.StripHour
import app.huecast.domain.WeatherAlert
import app.huecast.domain.WeatherBundle
import kotlin.math.PI
import kotlin.math.sin

/** Deterministic forecasts for previews and screenshot tests. */
object SampleData {
    /** 2026-12-20 10:00 UTC. */
    const val NOW = 1797760800L
    private const val OFFSET = 0 // Porto in winter

    val porto = Place("geo:2735943", "Porto", "Porto", null, "Portugal", "PT", 41.1496, -8.6109)
    val current = porto.copy(id = Place.CURRENT_ID)

    /** Showers arriving within the hour, clearing by evening. */
    fun rainy(place: Place = current): WeatherBundle {
        val hourCodes = listOf(3, 3, 61, 63, 63, 61, 80, 3, 3, 2, 2, 1, 1, 0, 0, 0, 0, 0, 1, 1, 2, 2, 3, 3) +
            listOf(3, 3, 3, 2, 2, 1, 1, 0, 0, 0, 0, 1, 2, 2, 3, 61, 61, 3, 3, 2, 2, 1, 1, 0)
        val hourly = hourCodes.mapIndexed { i, code ->
            val t = NOW + i * 3600L
            val hourOfDay = (10 + i) % 24
            val temp = 12.5 + 4.5 * sin((hourOfDay - 9) / 24.0 * 2 * PI)
            HourPoint(
                time = t,
                temperature = temp,
                feelsLike = temp - 2,
                precipProbability = when (code) { 61 -> 65; 63 -> 85; 80 -> 55; 3 -> 20; else -> 5 },
                precipitation = when (code) { 61 -> 0.6; 63 -> 2.4; 80 -> 0.4; else -> 0.0 },
                weatherCode = code,
                isDay = hourOfDay in 8..17,
                windSpeed = 18.0 + i % 5,
                windDirection = 300,
                humidity = 70 + (i * 3) % 20,
                pressure = 1009.0 + i * 0.3,
                visibility = 18000.0 - i * 150,
                cloudCover = when (code) { 0 -> 0; 1 -> 20; 2 -> 50; 3 -> if (i in 7..8) 75 else 95; else -> 100 },
                uvIndex = if (hourOfDay in 10..15) 2.0 else 0.0,
            )
        }
        val dayStart = NOW - 10 * 3600
        val daily = listOf(
            Triple(63, 10.4 to 16.1, 80), Triple(3, 9.2 to 15.4, 20), Triple(2, 8.1 to 16.8, 5),
            Triple(0, 7.4 to 18.2, 0), Triple(1, 8.8 to 19.5, 0), Triple(61, 11.0 to 17.0, 70),
            Triple(65, 11.6 to 15.2, 90), Triple(80, 10.1 to 14.6, 60), Triple(2, 8.0 to 15.9, 10),
            Triple(0, 6.5 to 16.4, 0),
        ).mapIndexed { i, (code, temps, pop) ->
            val d = dayStart + i * 86400L
            DayPoint(
                date = d, weatherCode = code, tempMin = temps.first, tempMax = temps.second,
                precipProbability = pop, precipSum = if (pop >= 50) pop / 10.0 else 0.0,
                sunrise = d + 7 * 3600 + 54 * 60 + i * 20, sunset = d + 17 * 3600 + 6 * 60 + i * 30,
                uvMax = 2.0 + i % 3, windMax = 20.0 + i * 2, windDirection = 300,
                humidity = 60 + pop * 3 / 10,
            )
        }
        val rainAt = mapOf(5 to 8..16, 6 to 1..13, 7 to 15..20)
        val stripHours = daily.flatMapIndexed { i, d ->
            List(24) { h ->
                val t = d.date + h * 3600L
                val warmth = (1 + sin((h - 9) / 24.0 * 2 * PI)) / 2
                val mm = hourly.firstOrNull { it.time == t }?.precipitation ?: if (h in (rainAt[i] ?: IntRange.EMPTY)) 0.8 else 0.0
                StripHour(t, d.tempMin + (d.tempMax - d.tempMin) * warmth, mm)
            }
        }
        return WeatherBundle(
            place = place,
            fetchedAt = NOW - 120,
            utcOffsetSeconds = OFFSET,
            current = CurrentConditions(
                temperature = 13.2, feelsLike = 11.0, humidity = 82, dewPoint = 10.2,
                precipitation = 0.0, weatherCode = 3, isDay = true, pressure = 1009.0,
                windSpeed = 22.0, windDirection = 300, windGust = 41.0, visibility = 18000.0, uvIndex = 1.0,
            ),
            minutely = listOf(0.0, 0.05, 0.35, 0.7, 0.9, 0.6, 0.5, 0.3).mapIndexed { i, mm ->
                MinutePoint(NOW + i * 900L, mm)
            },
            hourly = hourly,
            daily = daily,
            air = AirQuality(europeanAqi = 18, pm25 = 4.2, pm10 = 9.0, ozone = 61.0, no2 = 8.0, pollen = mapOf("Grass" to 34.0, "Birch" to 12.0, "Alder" to 3.0),
                hourly = List(48) { AirHour(NOW + it * 3600L, 18 + (12 * sin(it / 48.0 * 2 * PI)).toInt() + it / 6, 34.0, if (it % 24 in 9..18) 2 else 3, 4.0 + it / 4, 9.0 + it / 2, 61.0 + it, 8.0) }),
            alerts = listOf(
                WeatherAlert(
                    id = "pt-1", event = "Yellow rain warning",
                    headline = "Periods of heavy rain, at times persistent",
                    description = "Periods of rain, sometimes heavy and persistent, especially in the afternoon.",
                    severity = Severity.Moderate, onset = NOW + 3600, expires = NOW + 9 * 3600,
                    source = "IPMA (Portugal)",
                ),
            ),
            alertsSupported = true,
            yesterdayTemp = 10.0,
            stripHours = stripHours,
        )
    }

    /** A clear, calm night. */
    fun clearNight(place: Place = porto.copy(id = "geo:5128581", name = "New York", region = "New York", country = "United States", countryCode = "US")): WeatherBundle {
        val base = rainy(place)
        return base.copy(
            current = base.current.copy(weatherCode = 0, isDay = false, temperature = -2.4, feelsLike = -6.0, humidity = 55, visibility = 30000.0),
            minutely = base.minutely.map { it.copy(precipitation = 0.0) },
            hourly = base.hourly.map { it.copy(weatherCode = if (it.weatherCode >= 51) 2 else it.weatherCode, precipitation = 0.0, precipProbability = 0, temperature = it.temperature - 12) },
            daily = base.daily.map { it.copy(tempMin = it.tempMin - 12, tempMax = it.tempMax - 12) },
            stripHours = base.stripHours.map { it.copy(temperature = it.temperature - 12, precipitation = 0.0) },
            alerts = emptyList(),
        )
    }
}
