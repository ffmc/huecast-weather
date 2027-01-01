package app.huecast

import app.huecast.domain.Fall
import app.huecast.domain.StripHour
import app.huecast.domain.snowWord
import app.huecast.domain.tempStrip
import app.huecast.domain.UnitFormatter
import app.huecast.domain.UnitSystem
import app.huecast.domain.changeNote
import app.huecast.domain.pressureNote
import app.huecast.domain.rainNote
import app.huecast.domain.steps
import app.huecast.domain.topPollen
import app.huecast.ui.preview.SampleData
import org.junit.Assert.assertEquals
import org.junit.Test

class AheadTest {
    private val bundle = SampleData.rainy()
    private val time = app.huecast.ui.components.Formats(UnitFormatter(UnitSystem.Metric), is24h = true).time(bundle)
    private val hours = bundle.hourly.filter { it.time + 3600 > SampleData.NOW }
    private val times = hours.map { it.time }
    private fun at(i: Int) = time.hour(times[i])
    private fun rain(vararg wet: Int) = hours.mapIndexed { i, h -> h.copy(precipitation = if (i in wet) 1.0 else 0.0, weatherCode = 61) }

    @Test fun aLevelSaysWhenItFirstChanges() {
        assertEquals("Humid from ${at(2)}", changeNote(listOf("Dry", "Dry", "Humid", "Dry"), times, time))
        assertEquals("Stays dry", changeNote(List(24) { "Dry" } + "Humid", times, time))
        assertEquals("", changeNote(emptyList(), emptyList(), time))
    }

    @Test fun rainSaysWhenItStartsAndStops() {
        assertEquals("Dry for 24 hours", rainNote(rain(), time))
        assertEquals("Rain until ${at(2)}", rainNote(rain(0, 1), time))
        assertEquals("Rain ${at(3)} to ${at(5)}", rainNote(rain(3, 4, 9), time))
        assertEquals("Rain from ${at(20)}", rainNote(rain(20, 21, 22, 23), time))
        assertEquals("Rain for 24 hours", rainNote(rain(*IntArray(24) { it }), time))
    }

    private fun falling(vararg snow: Int) = rain(3, 4, 5, 6).mapIndexed { i, h -> if (i in snow) h.copy(weatherCode = 73, snowfall = .7) else h }

    @Test fun rainThatTurnsToSnowSaysWhen() {
        assertEquals("Rain ${at(3)}, snow ${at(5)}", rainNote(falling(5, 6), time))
        assertEquals("Snow, rain from ${at(1)}", rainNote(rain(0, 1).mapIndexed { i, h -> if (i == 0) h.copy(weatherCode = 73) else h }, time))
        assertEquals("Snow ${at(3)} to ${at(7)}", rainNote(falling(3, 4, 5, 6), time))
    }

    @Test fun snowIsMeasuredInCentimetresWhenItIsMostOfTheWater() {
        val u = UnitFormatter(UnitSystem.Metric)
        fun told(vararg snow: Int) = Fall(falling(*snow)).let { it.snow to it.text(u) }
        assertEquals(true to "2.8 cm", told(3, 4, 5, 6))
        assertEquals(true to "1.4 cm", told(5, 6))
        assertEquals(false to "4.0 mm", told(6))
        assertEquals(false to "0.0 mm", Fall(rain()).let { it.snow to it.text(u) })
        // Saved before the app knew the depth of snow.
        assertEquals(true to "4.0 mm", Fall(falling(3, 4, 5, 6).map { it.copy(snowfall = 0.0) }).let { it.snow to it.text(u) })
        assertEquals("1.1 in", UnitFormatter(UnitSystem.Imperial).snow(2.8))
        assertEquals(listOf(null, "Light", "Moderate", "Heavy"), listOf(0.0, .3, 2.0, 5.0).map(::snowWord))
    }

    @Test fun stripKeepsRainAndSnowApart() {
        val strip = tempStrip(0, List(24) { StripHour(it * 3600L, 1.0, if (it in 3..8) 1.0 else 0.0, snow = it >= 6) })
        assertEquals(listOf(3..5, 6..8), strip.rain)
    }

    @Test fun pressureSaysWhereItGoes() {
        val u = UnitFormatter(UnitSystem.Metric)
        fun ending(hpa: Double) = pressureNote(hours.map { it.copy(pressure = hpa) }, 1010.0, u)
        assertEquals("Rising to 1015 hPa", ending(1015.0))
        assertEquals("Falling to 1004 hPa", ending(1004.0))
        assertEquals("Steady for 24 hours", ending(1011.0))
    }

    @Test fun stepsCoverOneDay() = assertEquals(List(8) { 3 }, List(48) { it }.steps().map { it.size })

    @Test fun pollenLevelIsTheHighestOfItsTypes() {
        // 34 is high for grass but only moderate for a tree.
        assertEquals(3, topPollen(mapOf("Birch" to 34.0, "Grass" to 34.0)))
        assertEquals(2, topPollen(mapOf("Birch" to 34.0)))
        assertEquals(0, topPollen(emptyMap()))
    }
}
