package app.huecast

import app.huecast.data.AppJson
import app.huecast.data.OpenMeteoApi
import app.huecast.domain.Condition
import app.huecast.domain.MoonPhase
import app.huecast.domain.Summary
import app.huecast.domain.TimeFormat
import app.huecast.domain.UnitFormatter
import app.huecast.domain.UnitSystem
import app.huecast.domain.WeatherBundle
import app.huecast.ui.preview.SampleData
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainTest {
    private val metric = UnitFormatter(UnitSystem.Metric)

    @Test fun windColourFollowsTheArrows() {
        val winds = listOf(21.0 to 30.0, 38.0 to 49.0, 25.0 to 55.0, 39.0 to 45.0, 65.0 to 90.0, 95.0 to 120.0)
        assertEquals(listOf(2, 2, 3, 3, 4, 5), winds.map { (wind, gust) -> app.huecast.ui.theme.Tokens.Ramp.wind.indexOf(app.huecast.ui.components.windColor(wind, gust)) })
    }

    @Test fun wmoCodesMapToConditions() {
        assertEquals(Condition.Clear, Condition.fromWmo(0))
        assertEquals(Condition.PartlyCloudy, Condition.fromWmo(2))
        assertEquals(listOf(Condition.Cloudy, Condition.Overcast, Condition.Overcast), listOf(84, 85, null).map { Condition.fromWmo(3, it) })
        assertEquals(Condition.Fog, Condition.fromWmo(45))
        assertEquals(Condition.Drizzle, Condition.fromWmo(53))
        assertEquals(Condition.Rain, Condition.fromWmo(80))
        assertEquals(Condition.HeavyRain, Condition.fromWmo(65))
        assertEquals(Condition.FreezingRain, Condition.fromWmo(66))
        assertEquals(Condition.Snow, Condition.fromWmo(73))
        assertEquals(Condition.HeavySnow, Condition.fromWmo(86))
        assertEquals(Condition.Thunderstorm, Condition.fromWmo(99))
    }

    @Test fun moonPhaseMatchesKnownDates() {
        // Full moon 2024-01-25 17:54 UTC, new moon 2024-01-11 11:57 UTC.
        val full = MoonPhase.at(1706205240)
        assertEquals("Full moon", full.name)
        assertTrue(full.illumination > 0.99)
        val new = MoonPhase.at(1704974220)
        assertEquals("New moon", new.name)
        assertTrue(new.illumination < 0.01)
    }

    @Test fun unitsConvert() {
        val imperial = UnitFormatter(UnitSystem.Imperial)
        assertEquals("21°", metric.temp(21.4))
        assertEquals("71°", imperial.temp(21.4))
        assertEquals("12 km/h", metric.wind(12.3))
        assertEquals("8 mph", imperial.wind(12.3))
        assertEquals("NW", UnitFormatter.direction(315))
        assertEquals("N", UnitFormatter.direction(355))
        assertEquals("20+ km", metric.visibility(44700.0))
    }

    @Test fun nextHourSummaryAnnouncesIncomingRain() {
        val bundle = SampleData.rainy()
        assertEquals("Moderate rain starting in 15 min.", Summary.nextHour(bundle, SampleData.NOW))
        assertTrue(Summary.hasNextHourPrecip(bundle, SampleData.NOW))
    }

    @Test fun currentConditionsAddTheMostImportantThing() {
        val now = SampleData.NOW
        val rain = SampleData.rainy()
        val time = TimeFormat(rain.utcOffsetSeconds, is24h = true)
        fun extra(b: WeatherBundle) = Summary.extra(b, now, time)
        val later = rain.copy(minutely = emptyList())
        val dry = later.copy(hourly = later.hourly.map { it.copy(precipitation = 0.0) })
        val windy = dry.current.copy(windSpeed = 45.0)
        assertEquals("rain in 15 min", extra(rain))
        assertEquals("rain at 12:00", extra(later))
        assertEquals("humid", extra(dry))
        assertEquals("strong wind", extra(dry.copy(current = windy)))
        assertEquals(null, extra(dry.copy(current = dry.current.copy(humidity = 79))))
        assertEquals(null, extra(rain.copy(current = rain.current.copy(weatherCode = 61))))
        assertEquals("strong wind", extra(rain.copy(current = windy.copy(weatherCode = 61))))
    }

    @Test fun nextHourSummaryFallsBackToCondition() {
        val bundle = SampleData.clearNight()
        assertEquals("Clear.", Summary.nextHour(bundle, SampleData.NOW))
    }

    @Test fun rainGustsAndUvBelongToTheTimeBeforeTheirTimestamp() {
        val ten = 1797760800L
        val body = """{"current":{"time":${ten + 900},"interval":900,"temperature_2m":13,"precipitation":0.03},
            "minutely_15":{"time":[${ten + 900},${ten + 1800},${ten + 2700}],"precipitation":[0.9,0.2,0.0]},
            "hourly":{"time":[${ten - 3600},$ten,${ten + 3600},${ten + 7200},${ten + 10800}],
            "temperature_2m":[11,12,13,14,15],"precipitation":[0,5,0,2,0],"precipitation_probability":[0,90,10,80,0],
            "weather_code":[3,61,2,63,0],"wind_gusts_10m":[20,60,30,70,25],"uv_index":[0,1,2,3,4]}}"""
        val f = OpenMeteoApi(OkHttpClient(), AppJson).parseForecast(body)
        assertEquals("now is in mm per hour", 0.12, f.current.precipitation, 1e-9)
        assertEquals(listOf(ten, ten + 3600, ten + 7200), f.hourly.map { it.time })
        assertEquals(listOf(12.0, 13.0, 14.0), f.hourly.map { it.temperature })
        assertEquals(listOf(0.0, 2.0, 0.0), f.hourly.map { it.precipitation })
        assertEquals(listOf(10, 80, 0), f.hourly.map { it.precipProbability })
        assertEquals(listOf(30.0, 70.0, 25.0), f.hourly.map { it.windGust })
        assertEquals(listOf(2.0, 3.0, 4.0), f.hourly.map { it.uvIndex })
        assertEquals(listOf(2, 63, 0), f.hourly.map { it.weatherCode })
        assertEquals(5.0, f.past.last().precipitation, 0.0)
        assertEquals(listOf(ten + 900 to 0.2, ten + 1800 to 0.0), f.minutely.map { it.time to it.precipitation })
    }

    @Test fun parsesRealOpenMeteoResponse() {
        val body = javaClass.classLoader!!.getResource("forecast_lisbon.json")!!.readText()
        val f = OpenMeteoApi(OkHttpClient(), AppJson).parseForecast(body)
        assertEquals(47, f.hourly.size)
        assertEquals(10, f.daily.size)
        assertEquals(7, f.minutely.size)
        assertTrue(f.current.temperature in -30.0..50.0)
        assertTrue(f.daily.all { it.sunset > it.sunrise })
    }
}
