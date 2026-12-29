package app.huecast

import app.huecast.data.AppJson
import app.huecast.data.OpenMeteoApi
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ForecastModelTest {
    private val meteo = OpenMeteoApi(OkHttpClient(), AppJson)

    @Test fun daysAndHoursPastAShortRangeModelAreDropped() {
        val body = """
            {"utc_offset_seconds":0,
             "current":{"time":1000,"temperature_2m":15.0,"weather_code":3},
             "hourly":{"time":[1000,4600,8200,11800],"temperature_2m":[15.0,16.0,17.0,null],"weather_code":[3,3,3,null]},
             "daily":{"time":[0,86400,172800],"temperature_2m_max":[18.0,17.0,null],"temperature_2m_min":[10.0,9.0,null],"weather_code":[3,3,null]}}
        """.trimIndent()
        val f = meteo.parseForecast(body)
        // The last hour with a temperature has no rain figure, which would come from the hour after it.
        assertEquals(listOf(15.0, 16.0), f.hourly.map { it.temperature })
        assertEquals(2, f.daily.size)
    }

    @Test fun daysCarryTheirMeanHumidity() {
        val body = """
            {"utc_offset_seconds":0,
             "current":{"time":1000,"temperature_2m":15.0,"weather_code":3},
             "daily":{"time":[0,86400],"temperature_2m_max":[18.0,17.0],"temperature_2m_min":[10.0,9.0],"relative_humidity_2m_mean":[81,null]}}
        """.trimIndent()
        assertEquals(listOf(81, null), meteo.parseForecast(body).daily.map { it.humidity })
    }

    @Test fun dailyHumidityIsRequested() {
        var asked = ""
        val http = OkHttpClient.Builder().addInterceptor { asked = it.request().url.queryParameter("daily").orEmpty(); throw IOException() }.build()
        runCatching { runBlocking { OpenMeteoApi(http, AppJson).forecast(41.15, -8.61) } }
        assertTrue(asked, "relative_humidity_2m_mean" in asked)
    }
}
