package app.huecast

import app.huecast.domain.Condition
import app.huecast.domain.DayPoint
import app.huecast.domain.HourPoint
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

    /** Tuesday, dry and clear except for [hours] of the day, by their hour. */
    private fun tuesday(chance: Int = 5, hours: Map<Int, Pair<Int, Int>>): DayPoint {
        val b = bundle.copy(stripHours = bundle.stripHours.map { it.copy(precipitation = 0.0) })
        fun of(h: HourPoint): HourPoint {
            val at = ((h.time - midnight) / 3600 % 24).toInt()
            val (code, cover) = hours[at] ?: (0 to 0)
            return h.copy(weatherCode = code, cloudCover = cover, isDay = at in 8..17, precipitation = 0.0, precipProbability = if (at in hours) chance else 5)
        }
        return forecastDays(b.copy(hourly = b.hourly.map(::of), later = b.later.map(::of)), SampleData.NOW)[2].point
    }

    @Test fun aDryDayHasItsTypicalSkyByDay() {
        assertEquals(Condition.Clear, tuesday(hours = mapOf(3 to (3 to 100), 9 to (3 to 100), 22 to (45 to 100))).condition)
        assertEquals(Condition.PartlyCloudy, tuesday(hours = (8..12).associateWith { 2 to 50 } + (13..16).associateWith { 3 to 100 }).condition)
        assertEquals(Condition.Cloudy, tuesday(hours = (8..17).associateWith { 3 to 84 }).condition)
        assertEquals(Condition.Overcast, tuesday(hours = (8..17).associateWith { 3 to 85 }).condition)
    }

    @Test fun rainSnowAndThunderTakeTheDay() {
        assertEquals(Condition.Rain, tuesday(chance = 60, hours = mapOf(20 to (61 to 100))).condition)
        assertEquals(Condition.Snow, tuesday(hours = mapOf(20 to (71 to 100))).condition)
        assertEquals(Condition.Thunderstorm, tuesday(hours = mapOf(20 to (95 to 100))).condition)
    }

    @Test fun morningStartsAtSix() {
        val time = TimeFormat(3600, is24h = true)
        val six = midnight - 3600 + 6 * 3600
        assertEquals(listOf(six - day, six, six), listOf(six - 1, six, six + day - 1).map(time::startOfMorning))
    }
}
