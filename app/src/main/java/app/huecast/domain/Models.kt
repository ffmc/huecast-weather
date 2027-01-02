package app.huecast.domain

import kotlinx.serialization.Serializable

/** A place the app shows weather for. [id] is "current" for the device location. */
@Serializable
data class Place(
    val id: String,
    val name: String,
    val region: String? = null,
    val subregion: String? = null,
    val country: String? = null,
    val countryCode: String? = null,
    val latitude: Double,
    val longitude: Double,
) {
    val isCurrentLocation: Boolean get() = id == CURRENT_ID

    companion object {
        const val CURRENT_ID = "current"
    }
}

/** Everything the UI and widgets need for one place. Units: °C, km/h, hPa, mm, metres. Times: epoch seconds. */
@Serializable
data class WeatherBundle(
    val place: Place,
    val fetchedAt: Long,
    val utcOffsetSeconds: Int,
    val current: CurrentConditions,
    val minutely: List<MinutePoint>,
    val hourly: List<HourPoint>,
    val daily: List<DayPoint>,
    val air: AirQuality? = null,
    val alerts: List<WeatherAlert> = emptyList(),
    val alertsSupported: Boolean = false,
    val yesterdayTemp: Double? = null,
    val past: List<HourPoint> = emptyList(),
    /** Every hour from yesterday to the last day. Kept apart from [hourly], which other code searches as the next two days. */
    val stripHours: List<StripHour> = emptyList(),
    /** The hours after [hourly], for the pages that show the days ahead. */
    val later: List<HourPoint> = emptyList(),
)

@Serializable
data class CurrentConditions(
    val temperature: Double,
    val feelsLike: Double,
    val humidity: Int,
    val dewPoint: Double,
    val precipitation: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val pressure: Double,
    val windSpeed: Double,
    val windDirection: Int,
    val windGust: Double,
    val visibility: Double,
    val uvIndex: Double,
    /** In percent; null in forecasts saved before 1.13.0. */
    val cloudCover: Int? = null,
) {
    val condition: Condition get() = Condition.fromWmo(weatherCode, cloudCover)
}

/** Precipitation in mm over a 15-minute slot starting at [time]. */
@Serializable
data class MinutePoint(val time: Long, val precipitation: Double) {
    /** Intensity in mm/h. */
    val intensity: Double get() = precipitation * 4
}

@Serializable
data class HourPoint(
    val time: Long,
    val temperature: Double,
    val feelsLike: Double,
    val precipProbability: Int,
    val precipitation: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val windSpeed: Double,
    val uvIndex: Double,
    val windDirection: Int = 0,
    val cloudCover: Int = 0,
    val humidity: Int = 0,
    val pressure: Double = 0.0,
    val visibility: Double = 0.0,
    val windGust: Double = 0.0,
    /** In cm. */
    val snowfall: Double = 0.0,
) {
    val condition: Condition get() = Condition.fromWmo(weatherCode, cloudCover)
    fun amount(units: UnitFormatter) = if (condition.isSnow && snowfall > 0) units.snow(snowfall) else units.precip(precipitation)
}

@Serializable
data class DayPoint(
    val date: Long,
    val weatherCode: Int,
    val tempMax: Double,
    val tempMin: Double,
    val precipProbability: Int,
    val precipSum: Double,
    val sunrise: Long,
    val sunset: Long,
    val uvMax: Double,
    val windMax: Double,
    val windDirection: Int,
    /** The day's mean, in percent; null when the forecast has none. */
    val humidity: Int? = null,
    /** In cm. */
    val snowSum: Double = 0.0,
    val gustMax: Double = 0.0,
    /** In percent, over the hours that decide the day's sky; null where those are unknown. */
    val cloudCover: Int? = null,
) {
    val condition: Condition get() = Condition.fromWmo(weatherCode, cloudCover)
    val snow: Boolean get() = mostlySnow(precipSum, snowSum) ?: condition.isSnow
    fun amount(units: UnitFormatter) = if (snow && snowSum > 0) units.snow(snowSum) else units.precip(precipSum)
}

@Serializable
data class AirQuality(
    val europeanAqi: Int? = null,
    val pm25: Double? = null,
    val pm10: Double? = null,
    val ozone: Double? = null,
    val no2: Double? = null,
    val pollen: Map<String, Double> = emptyMap(),
    val hourly: List<AirHour> = emptyList(),
)

@Serializable
data class AirHour(
    val time: Long,
    val europeanAqi: Int,
    val pollen: Double = 0.0,
    /** The highest level of any type, as each has its own limits. Null in forecasts saved before 1.5.0. */
    val pollenLevel: Int? = null,
    val pm25: Double? = null,
    val pm10: Double? = null,
    val ozone: Double? = null,
    val no2: Double? = null,
)

@Serializable
enum class Severity { Minor, Moderate, Severe, Extreme, Unknown }

@Serializable
data class WeatherAlert(
    val id: String,
    val event: String,
    val headline: String? = null,
    val description: String? = null,
    val instruction: String? = null,
    val severity: Severity = Severity.Unknown,
    val onset: Long? = null,
    val expires: Long? = null,
    val source: String,
    /** Set where the source gives an official type; otherwise it is read from [event]. */
    val hazard: Hazard? = null,
)
