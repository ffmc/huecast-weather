package app.huecast

import app.huecast.domain.StripHour
import app.huecast.domain.TimeFormat
import app.huecast.domain.forecastDays
import app.huecast.ui.preview.SampleData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForecastDaysTest {
    private val midnight = SampleData.NOW - 10 * 3600
    private val day = 86_400L
    private val bundle = tenDays().let { b ->
        // Monday's night, at 03:00 on Tuesday, is the coldest and the only wet hour.
        val cold = midnight + 2 * day + 3 * 3600
        b.copy(
            stripHours = b.daily.flatMap { d -> List(24) { StripHour(d.date + it * 3600L, 10.0 + it / 10.0, 0.0) } }
                .map { if (it.time == cold) it.copy(temperature = 2.0, precipitation = 1.5) else it },
            hourly = b.hourly.map { it.copy(precipProbability = if (it.time == cold) 90 else 5) },
            later = b.later.map { it.copy(precipProbability = 5) },
        )
    }

    @Test fun nightCountsForTheDayBefore() {
        val (_, mon, tue) = forecastDays(bundle, SampleData.NOW).map { it.point }
        assertEquals(midnight + day + 6 * 3600, mon.date)
        assertEquals(listOf(2.0, 1.5, 90.0), listOf(mon.tempMin, mon.precipSum, mon.precipProbability.toDouble()))
        assertEquals(listOf(0.0, 5.0), listOf(tue.precipSum, tue.precipProbability.toDouble()))
        assertTrue(tue.tempMin > 9)
    }

    @Test fun everyDayHasItsHours() {
        val days = forecastDays(bundle, SampleData.NOW)
        assertEquals(10, days.size)
        assertFalse(days.any { it.tonight })
        assertEquals(List(8) { 24 }, days.drop(1).dropLast(1).map { it.hours.size })
    }

    @Test fun tonightLastsUntilTheMorning() {
        val night = midnight + day + 2 * 3600
        val (tonight, monday) = forecastDays(bundle, night)
        assertTrue(tonight.tonight)
        assertEquals((0..5).map { midnight + day + it * 3600 }, tonight.strip.map { it.time })
        assertEquals(midnight + day + 6 * 3600, monday.point.date)
        assertFalse(forecastDays(bundle, midnight + day + 6 * 3600).first().tonight)
    }

    @Test fun aShortForecastKeepsTheDaysNumbers() {
        val short = bundle.copy(stripHours = bundle.stripHours.take(3 * 24 + 9), later = emptyList())
        val last = forecastDays(short, SampleData.NOW)[3].point
        assertEquals(bundle.daily[3].tempMin, last.tempMin, 0.0)
        assertEquals(bundle.daily[3].precipProbability, last.precipProbability)
    }

    @Test fun morningStartsAtSix() {
        val time = TimeFormat(3600, is24h = true)
        val six = midnight - 3600 + 6 * 3600
        assertEquals(listOf(six - day, six, six), listOf(six - 1, six, six + day - 1).map(time::startOfMorning))
    }
}
