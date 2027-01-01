package app.huecast

import app.huecast.domain.UnitFormatter
import app.huecast.domain.UnitSystem
import app.huecast.ui.components.STRONG
import app.huecast.ui.components.dayCell
import app.huecast.data.AlertsApi
import app.huecast.data.AppJson
import app.huecast.data.OpenMeteoApi
import app.huecast.domain.Place
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Parses responses captured from the live services on 2026-12-20. */
class RealResponsesTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()
    private val alerts = AlertsApi(OkHttpClient(), AppJson)
    private val meteo = OpenMeteoApi(OkHttpClient(), AppJson)

    /** Ten days of hours, as the app asks for: two in [hourly], the rest in [later]. */
    @Test fun hoursAfterTwoDaysAreKeptWithTheirSnow() {
        val n = 241
        val start = 1797760800L
        fun list(of: (Int) -> Any) = List(n, of).joinToString(",", "[", "]")
        val body = """{"utc_offset_seconds":0,"current":{"time":$start,"temperature_2m":1.0},"hourly":{"time":${list { start + it * 3600L }},
            "temperature_2m":${list { 1.0 }},"precipitation":${list { if (it > 99) 1.0 else 0.0 }},"weather_code":${list { if (it > 99) 73 else 3 }},"snowfall":${list { if (it > 99) 0.7 else 0.0 }}},
            "daily":{"time":[$start],"temperature_2m_max":[1.0],"precipitation_sum":[10.0],"snowfall_sum":[7.0],"wind_speed_10m_max":[24.8],"wind_gusts_10m_max":[64.1]}}"""
        val f = meteo.parseForecast(body)
        assertEquals(48, f.hourly.size)
        assertEquals(192, f.later.size)
        assertEquals(f.hourly.last().time + 3600, f.later.first().time)
        assertEquals(0.7, f.later.last().snowfall, 0.0)
        assertEquals(true, f.stripHours.last().snow)
        assertEquals(true, f.daily.single().snow)
        // Madrid on 2 January 2027: a light wind with strong gusts.
        val day = dayCell(f.daily.single(), f.stripHours, "Sat", UnitFormatter(UnitSystem.Metric))
        assertEquals(STRONG, day.step)
        assertEquals("64 km/h", day.speed)
    }

    @Test fun meteoAlarmPortugalFiltersByAreaAndTime() {
        val viana = Place("geo:1", "Viana do Castelo", region = "Viana do Castelo", countryCode = "PT", latitude = 41.7, longitude = -8.8)
        val now = 1797760800L // 2026-12-20 10:00 UTC
        val found = alerts.parseMeteoAlarm(res("meteoalarm_portugal.json"), viana, now)
        assertTrue("expected active warnings for Viana do Castelo", found.isNotEmpty())
        assertTrue(found.all { (it.expires ?: Long.MAX_VALUE) >= now })
        assertEquals(found.size, found.map { Triple(it.event, it.onset, it.expires) }.toSet().size)
        // A place far from any warned district gets nothing.
        val nowhere = Place("geo:2", "Zzyzx", region = "Zzyzx", countryCode = "PT", latitude = 0.0, longitude = 0.0)
        assertTrue(alerts.parseMeteoAlarm(res("meteoalarm_portugal.json"), nowhere, now).isEmpty())
    }

    @Test fun nwsAlaska() {
        val found = alerts.parseNws(res("nws_alaska.json"))
        assertEquals(9, found.size)
        assertTrue(found.all { it.event.isNotBlank() && it.source.isNotBlank() })
    }

    @Test fun geocodingAndAirQuality() {
        val places = meteo.parseSearch(res("geocoding_lisbon.json"))
        assertEquals("Lisbon", places.first().name)
        assertEquals("PT", places.first().countryCode)
        assertEquals(23, meteo.parseAirQuality(res("air_lisbon.json")).europeanAqi)
    }
}
