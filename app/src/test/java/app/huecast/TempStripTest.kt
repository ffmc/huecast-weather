package app.huecast

import app.huecast.data.AppJson
import app.huecast.data.OpenMeteoApi
import app.huecast.domain.StripHour
import app.huecast.domain.WeatherBundle
import app.huecast.domain.tempStrip
import app.huecast.ui.preview.SampleData
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TempStripTest {
    private val midnight = 1797724800L
    private fun hour(h: Int, mm: Double = 0.0) = StripHour(midnight + h * 3600L, h.toDouble(), mm)

    @Test fun takesOnlyTheHoursOfItsDay() {
        val strip = tempStrip(midnight, (-24..47).map { hour(it) })
        assertEquals((0..23).map { it.toDouble() }, strip.temps)
    }

    @Test fun missingHoursStayEmpty() {
        val strip = tempStrip(midnight, listOf(hour(3), hour(5)))
        assertEquals(listOf(3, 5), strip.temps.indices.filter { strip.temps[it] != null })
        assertTrue(tempStrip(midnight, emptyList()).empty)
    }

    @Test fun joinsNeighbouringRainHours() {
        val wet = mapOf(0 to 0.1, 1 to 2.0, 5 to 0.05, 9 to 1.0, 23 to 0.4)
        assertEquals(listOf(0..1, 9..9, 23..23), tempStrip(midnight, (0..23).map { hour(it, wet[it] ?: 0.0) }).rain)
    }

    @Test fun softenedHoursBlendWithTheirNeighbours() {
        val peak = tempStrip(midnight, (0..23).map { StripHour(midnight + it * 3600L, if (it == 12) 19.0 else 10.0, 0.0) }).softened()
        assertEquals(listOf(10.0, 11.0, 12.0, 13.0, 12.0, 11.0, 10.0), (9..15).map { peak[it] })
        assertEquals(10.0, peak[0]!!, 0.0)
        val gap = tempStrip(midnight, listOf(hour(3), hour(5))).softened()
        assertEquals(listOf(3, 5), gap.indices.filter { gap[it] != null })
    }

    @Test fun forecastKeepsTwoDaysOfHoursAndAllStripHours() {
        val times = (-24..240).map { midnight + it * 3600L }
        val body = """{"current":{"time":$midnight,"temperature_2m":13},"hourly":{"time":$times,
            "temperature_2m":${times.indices.map { it }},"precipitation":${times.indices.map { if (it == 30) 5 else 0 }}}}"""
        val f = OpenMeteoApi(OkHttpClient(), AppJson).parseForecast(body)
        assertEquals(48, f.hourly.size)
        assertEquals(midnight, f.hourly.first().time)
        assertEquals(264, f.stripHours.size)
        // Rain is given for the hour before its timestamp.
        assertEquals(midnight + 5 * 3600, f.stripHours.single { it.precipitation > 0 }.time)
    }

    @Test fun forecastSavedBeforeStripsStillLoads() {
        val saved = AppJson.encodeToJsonElement(WeatherBundle.serializer(), SampleData.rainy()).jsonObject
        val old = JsonObject(saved - "stripHours")
        assertTrue(AppJson.decodeFromJsonElement(WeatherBundle.serializer(), old).stripHours.isEmpty())
    }
}
