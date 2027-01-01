package app.huecast

import app.huecast.domain.Hazard
import app.huecast.domain.Outlook
import app.huecast.domain.Severity
import app.huecast.domain.Signal
import app.huecast.domain.TimeFormat
import app.huecast.domain.UnitFormatter
import app.huecast.domain.UnitSystem
import app.huecast.domain.WeatherAlert
import app.huecast.domain.WeatherBundle
import app.huecast.ui.preview.SampleData
import app.huecast.ui.preview.SampleData.NOW
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

/** NOW is 10:00. */
class OutlookTest {
    private val h = 3600L

    /** [rain], [gust] and [temp] are keyed by the hour of the day in which they start (rain, gust) or hold (temp). */
    private fun bundle(
        rain: IntRange? = null, chance: Int = 80, gust: Map<IntRange, Double> = emptyMap(), code: Int = 61,
        temp: (Int) -> Double = { 14.0 }, alerts: List<WeatherAlert> = emptyList(),
    ): WeatherBundle {
        val b = SampleData.rainy()
        return b.copy(
            fetchedAt = NOW,
            current = b.current.copy(temperature = temp(10)),
            minutely = b.minutely.map { it.copy(precipitation = if (rain != null && (10 + (it.time - NOW).floorDiv(h)).toInt() in rain) 0.3 else 0.0) },
            hourly = b.hourly.mapIndexed { i, p ->
                val start = 10 + i
                val wet = rain != null && start in rain
                p.copy(
                    temperature = temp(10 + i),
                    precipitation = if (wet) 1.0 else 0.0,
                    precipProbability = if (wet) chance else 5,
                    weatherCode = if (wet) code else 3,
                    windGust = gust.entries.firstOrNull { start in it.key }?.value ?: 20.0,
                )
            },
            alerts = alerts,
        )
    }

    private fun outlook(b: WeatherBundle, now: Long = NOW, hidden: Set<Signal> = emptySet()) =
        Outlook.of(b, now, UnitFormatter(UnitSystem.Metric), TimeFormat(0, true, Locale.UK), hidden)

    private fun text(b: WeatherBundle, now: Long = NOW) = outlook(b, now).lines.map { it.words.first() }
    private val Outlook.signal get() = lines.first().signal

    private fun warning(onset: Long?, expires: Long?, severity: Severity = Severity.Severe) =
        WeatherAlert("a", "Orange wind warning", severity = severity, onset = onset, expires = expires, source = "IPMA")

    @Test fun rainLater() {
        val lines = outlook(bundle(rain = 12..13, temp = { if (it == 15) 16.0 else 14.0 })).lines
        assertEquals(listOf("Rain at 12:00", "14° to 16°"), lines.map { it.words.first() })
        assertEquals(listOf("Rain at 12:00", "Rain 12:00", "12:00"), lines.first().words)
        assertEquals("until 14:00", lines.first().note)
    }

    @Test fun rainNow() = assertEquals(listOf("Rain until 14:00", "Rain now", "Now"), outlook(bundle(rain = 10..13), NOW + 60).lines.first().words)

    @Test fun rainBeyondWindow() = assertEquals("Rain past 22:00", text(bundle(rain = 10..30)).first())

    @Test fun rainWithinTwoHoursUsesQuarters() {
        val b = bundle()
        assertEquals("Rain at 10:30", text(b.copy(minutely = b.minutely.map { it.copy(precipitation = if (it.time >= NOW + 1800) 0.3 else 0.0) })).first())
    }

    @Test fun lowChanceStaysDry() = assertEquals("Chance of rain", text(bundle(rain = 14..15, chance = 40)).first())

    @Test fun modelWithoutChanceUsesAmount() {
        val b = bundle(rain = 14..15)
        assertEquals("Rain at 14:00", text(b.copy(hourly = b.hourly.map { it.copy(precipProbability = 0) })).first())
    }

    @Test fun snow() = outlook(bundle(rain = 13..14, code = 73)).lines.first().let {
        assertEquals("Snow at 13:00", it.words.first())
        assertEquals(true, it.snow)
    }

    @Test fun rainThenGusts() {
        val lines = outlook(bundle(rain = 12..14, gust = mapOf(14..16 to 55.0))).lines
        assertEquals(listOf("Rain at 12:00", "Strong gusts from 14:00", "Steady at 14°"), lines.map { it.words.first() })
        assertEquals("up to 55 km/h", lines[1].note)
    }

    @Test fun strongGustsLead() =
        assertEquals(listOf(Signal.Gusts, Signal.Rain, Signal.Calm), outlook(bundle(rain = 12..14, gust = mapOf(14..16 to 75.0))).lines.map { it.signal })

    @Test fun gustsBelowThreshold() = assertEquals(Signal.Calm, outlook(bundle(gust = mapOf(14..16 to 49.0))).signal)

    @Test fun heat() {
        val b = bundle(temp = { if (it in 14..17) 34.0 else 29.0 })
        assertEquals(listOf("Up to 34° at 14:00"), text(b))
        assertEquals("hot until 18:00", outlook(b).lines.first().note)
        assertEquals(Signal.Calm, outlook(bundle(temp = { if (it in 14..17) 31.0 else 28.0 })).signal)
    }

    @Test fun heatRanksAfterGustsAndBeforeDrop() {
        assertEquals(listOf(Signal.Gusts, Signal.Heat), outlook(bundle(gust = mapOf(14..16 to 55.0), temp = { if (it in 14..17) 34.0 else 24.0 })).lines.map { it.signal })
        assertEquals(Signal.Drop, outlook(bundle(temp = { if (it < 16) 20.0 else 12.0 })).signal)
    }

    @Test fun drop() {
        val line = outlook(bundle(temp = { hour -> when { hour < 16 -> 18.0; hour == 16 -> 15.0; hour == 17 -> 12.0; else -> 9.0 } })).lines.single()
        assertEquals("Down to 9° by 18:00", line.words.first())
        assertEquals("from 18°", line.note)
        assertEquals(Signal.Calm, outlook(bundle(temp = { 20.0 - (it - 10) * 1.5 })).signal)
    }

    @Test fun calm() = outlook(bundle()).lines.single().let {
        assertEquals(listOf("Dry until Friday", "Dry until Fri", "Dry"), it.words)
        assertEquals("Steady at 14°", it.note)
    }

    @Test fun quietSaysWhenItTurns() {
        fun line(b: WeatherBundle, now: Long = NOW) = outlook(b, now).lines.single()
        assertEquals("16° at 15:00", line(bundle(temp = { if (it == 15) 16.0 else 14.0 })).note)
        assertEquals("the lowest once it only gets colder", "12° at 21:00", line(bundle(temp = { if (it == 21) 12.0 else if (it == 10) 15.0 else 14.0 })).note)
        assertEquals("Dry until tomorrow", line(bundle(rain = 34..35)).words.first())
        assertEquals("Dry until 01:00", line(bundle(rain = 25..26)).words.first())
        val dry = bundle().let { b -> b.copy(daily = b.daily.map { it.copy(precipProbability = 0) }, stripHours = b.stripHours.map { it.copy(precipitation = 0.0) }) }
        assertEquals("No rain this week", line(dry).words.first())
        assertEquals("No rain forecast", line(dry.copy(daily = dry.daily.take(4))).words.first())
    }

    /** The words name the first blue block, and only a quiet day has the week. */
    @Test fun theWeekAgreesWithTheWords() {
        val week = outlook(bundle()).week
        assertEquals(listOf("Today", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"), week.map { it.name })
        assertEquals("Fri", week.first { it.wet }.name)
        assertEquals(emptyList<Any>(), outlook(bundle(rain = 12..13)).week)
        assertEquals("rain that has passed does not count", false, outlook(bundle(rain = 10..11), NOW + 3 * h).week.first().wet)
        assertEquals(listOf("Tonight", "Today", "Tue"), outlook(bundle(), NOW + 16 * h).week.take(3).map { it.name })
    }

    @Test fun warningLeadsUntilAnHourAfterItsStart() {
        val b = bundle(rain = 10..20, alerts = listOf(warning(NOW + 5 * h, NOW + 29 * h)))
        val ahead = outlook(b).lines
        assertEquals(listOf(Signal.Warning, Signal.Rain, Signal.Calm), ahead.map { it.signal })
        assertEquals(listOf("Severe wind warning", "Warning 15:00", "15:00"), ahead.first().words)
        assertEquals("15:00 to Mon 15:00", ahead.first().note)
        assertEquals(Hazard.Wind, ahead.first().hazard)
        assertEquals("until Mon 15:00", outlook(b, NOW + 5 * h).lines.first().note)
        assertEquals(listOf(Signal.Rain, Signal.Warning, Signal.Calm), outlook(b, NOW + 7 * h).lines.map { it.signal })
        assertEquals(false, outlook(b, NOW + 29 * h).lines.any { it.signal == Signal.Warning })
    }

    @Test fun warningWithoutTimesIsInForce() {
        val line = outlook(bundle(alerts = listOf(warning(null, null)))).lines.single { it.signal == Signal.Warning }
        assertEquals("Warning now", line.words[1])
        assertNull(line.note)
    }

    @Test fun mildWarningsAreLeftOut() = listOf(Severity.Minor, Severity.Moderate, Severity.Unknown).forEach {
        assertEquals(Signal.Calm, outlook(bundle(alerts = listOf(warning(NOW, NOW + h, it)))).signal)
    }

    @Test fun hiddenAlertsAreLeftOut() {
        val b = bundle(rain = 12..14, gust = mapOf(14..16 to 55.0), temp = { if (it < 16) 33.0 else 20.0 }, alerts = listOf(warning(NOW, NOW + 9 * h)))
        val order = listOf(Signal.Warning, Signal.Rain, Signal.Gusts, Signal.Heat, Signal.Drop)
        order.forEachIndexed { i, signal -> assertEquals(signal, outlook(b, hidden = order.take(i).toSet()).signal) }
        // Rain is coming, so it must not claim to be dry.
        assertEquals(listOf("20° to 33°"), outlook(b, hidden = order.toSet()).lines.map { it.words.first() })
    }

    @Test fun changesWithTheHour() = assertEquals(NOW + h, outlook(bundle(rain = 14..15), NOW + 60).changesAt)

    @Test fun noHoursLeft() = assertEquals("No forecast yet", text(bundle().copy(hourly = emptyList()), NOW + 100 * h).first())
}
