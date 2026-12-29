package app.nimbus

import app.nimbus.data.AlertsApi
import app.nimbus.data.AppJson
import app.nimbus.domain.Hazard
import app.nimbus.domain.LevelPeriod
import app.nimbus.domain.Place
import app.nimbus.domain.Severity
import app.nimbus.domain.Severity.Moderate
import app.nimbus.domain.Severity.Severe
import app.nimbus.domain.TimeFormat
import app.nimbus.domain.WeatherAlert
import app.nimbus.domain.hazardPeriods
import app.nimbus.domain.warningDays
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.OffsetDateTime

fun at(iso: String): Long = OffsetDateTime.parse(iso).toEpochSecond()

/** Porto's rough-sea warnings as published on 2026-12-29. */
fun portoWarnings(now: Long): List<WeatherAlert> = AlertsApi(OkHttpClient(), AppJson).parseMeteoAlarm(
    AlertsApi::class.java.classLoader!!.getResource("meteoalarm_porto.json")!!.readText(),
    Place("porto", "Porto", region = "Porto", countryCode = "PT", latitude = 41.15, longitude = -8.61), now,
)

class WarningDaysTest {
    private val time = TimeFormat(0, true)
    private val now = at("2026-12-29T20:00Z")
    private val thu = at("2026-12-31T00:00Z")
    private val today = at("2026-12-29T00:00Z")

    private fun thu(hour: Int) = thu + hour * 3600L

    private fun alert(severity: Severity, onset: Long?, expires: Long?, event: String = "Rain", hazard: Hazard? = null) =
        WeatherAlert(id = "$event$severity$onset", event = event, severity = severity, onset = onset, expires = expires, source = "test", hazard = hazard)

    private fun periods(vararg alerts: WeatherAlert) = hazardPeriods(alerts.toList(), now).values.single()

    private fun days(vararg alerts: WeatherAlert) = warningDays(alerts.toList(), now, time).map { it.start to it.hazards.single().periods }

    @Test fun portoIsOneGroupOfTwoDays() {
        val alerts = portoWarnings(now)
        val group = warningDays(alerts, now, time).single()
        assertEquals(listOf(thu, thu(48)), listOf(group.start, group.end))
        val coast = group.hazards.single()
        assertEquals(Hazard.Coast, coast.hazard)
        assertEquals(listOf(LevelPeriod(Moderate, thu(3), thu(9)), LevelPeriod(Severe, thu(9), thu(30)), LevelPeriod(Moderate, thu(30), thu(42))), coast.periods)
        assertEquals(alerts.toSet(), coast.alerts.toSet())
        assertEquals(alerts.size, coast.alerts.size)
    }

    private fun ranges(vararg alerts: WeatherAlert) = warningDays(alerts.toList(), now, time).map { it.start to it.days }

    @Test fun anotherHazardKeepsDaysApart() {
        val alerts = listOf(alert(Severe, thu(9), thu(30), "Surf"), alert(Moderate, thu(26), thu(30)))
        val days = warningDays(alerts, now, time)
        assertEquals(listOf(thu to 1, thu(24) to 1), days.map { it.start to it.days })
        assertEquals(LevelPeriod(Severe, thu(9), thu(24)), days[0].hazards.single().periods.single())
        assertEquals(LevelPeriod(Severe, thu(24), thu(30)), days[1].hazards.first().periods.single())
    }

    @Test fun anotherLevelKeepsDaysApart() =
        assertEquals(listOf(thu to 1, thu(24) to 1), ranges(alert(Moderate, thu(9), thu(24)), alert(Severe, thu(24), thu(30))))

    @Test fun aDayWithoutWarningsKeepsDaysApart() =
        assertEquals(listOf(thu to 1, thu(48) to 1), ranges(alert(Moderate, thu(9), thu(12)), alert(Moderate, thu(57), thu(60))))

    @Test fun matchingDaysKeepTheirSeparatePeriods() = assertEquals(
        listOf(thu to listOf(LevelPeriod(Moderate, thu(9), thu(12)), LevelPeriod(Moderate, thu(33), thu(36)))),
        days(alert(Moderate, thu(9), thu(12)), alert(Moderate, thu(33), thu(36))),
    )

    @Test fun theOrderOfHazardsDoesNotMatter() = assertEquals(
        listOf(thu to 2),
        ranges(
            alert(Moderate, thu(1), thu(3)), alert(Moderate, thu(5), thu(6), "Wind"),
            alert(Moderate, thu(25), thu(27), "Wind"), alert(Moderate, thu(29), thu(30)),
        ),
    )

    @Test fun mostSeriousLevelWinsOverlaps() {
        val alerts = listOf(alert(Moderate, thu, thu(12)), alert(Severe, thu(6), thu(9)))
        val hazard = warningDays(alerts, now, time).single().hazards.single()
        assertEquals(listOf(LevelPeriod(Moderate, thu, thu(6)), LevelPeriod(Severe, thu(6), thu(9)), LevelPeriod(Moderate, thu(9), thu(12))), hazard.periods)
        assertEquals(alerts, hazard.alerts)
        assertEquals(Severe, hazard.severity)
    }

    @Test fun sameLevelJoins() {
        assertEquals(listOf(LevelPeriod(Moderate, thu, thu(12))), periods(alert(Moderate, thu, thu(6)), alert(Moderate, thu(6), thu(12))))
        assertEquals(listOf(LevelPeriod(Moderate, thu, thu(12))), periods(alert(Moderate, thu, thu(8)), alert(Moderate, thu(6), thu(12))))
    }

    @Test fun gapsStay() = assertEquals(
        listOf(LevelPeriod(Moderate, thu, thu(3)), LevelPeriod(Moderate, thu(6), thu(9))),
        periods(alert(Moderate, thu, thu(3)), alert(Moderate, thu(6), thu(9))),
    )

    @Test fun endingAtMidnightAddsNoDay() =
        assertEquals(listOf(thu to listOf(LevelPeriod(Severe, thu(9), thu(24)))), days(alert(Severe, thu(9), thu(24))))

    @Test fun noStartIsToday() = assertEquals(
        listOf(today to listOf(LevelPeriod(Severe, null, today + 108000))),
        days(alert(Severe, null, today + 108000)),
    )

    @Test fun noEndIsListedOnce() {
        assertEquals(listOf(thu to listOf(LevelPeriod(Severe, thu(9), null))), days(alert(Severe, thu(9), null)))
        assertEquals(listOf(today to listOf(LevelPeriod(Severe, today - 3600, null))), days(alert(Severe, today - 3600, null)))
        assertEquals(listOf(today to listOf(LevelPeriod(Severe, null, null))), days(alert(Severe, null, null)))
    }

    @Test fun endBeforeStartCountsAsNoEnd() =
        assertEquals(listOf(thu to listOf(LevelPeriod(Severe, thu(9), null))), days(alert(Severe, thu(9), thu(-15))))

    @Test fun aWarningWithNoEndOverridesALesserOne() = assertEquals(
        listOf(LevelPeriod(Moderate, thu, thu(6)), LevelPeriod(Severe, thu(6), null)),
        periods(alert(Moderate, thu, thu(12)), alert(Severe, thu(6), null)),
    )

    @Test fun aMoreSeriousPeriodInterruptsOneWithNoEnd() {
        val alerts = listOf(alert(Moderate, thu, null), alert(Severe, thu(33), thu(36)))
        assertEquals(
            listOf(LevelPeriod(Moderate, thu, thu(33)), LevelPeriod(Severe, thu(33), thu(36)), LevelPeriod(Moderate, thu(36), null)),
            periods(*alerts.toTypedArray()),
        )
        assertEquals(listOf(listOf(alerts[0]), alerts), warningDays(alerts, now, time).map { it.hazards.single().alerts })
    }

    @Test fun pastDaysAreLeftOut() = assertEquals(
        listOf(today to 2),
        ranges(alert(Severe, today - 86400, today + 108000)),
    )

    @Test fun expiredLeaves() = assertEquals(emptyList<Any>(), warningDays(listOf(alert(Severe, now - 7200, now - 3600)), now, time))

    @Test fun hazardsMostSeriousThenEarliest() = assertEquals(
        listOf(Hazard.Coast, Hazard.Rain, Hazard.Wind),
        warningDays(
            listOf(alert(Moderate, thu(1), thu(9), "Wind"), alert(Moderate, thu, thu(9), "Rain"), alert(Severe, thu(3), thu(9), "Surf")), now, time,
        ).single().hazards.map { it.hazard },
    )

    @Test fun unratedIsLastAndTiesKeepTheirOrder() = assertEquals(
        listOf(Hazard.Rain, Hazard.Wind, Hazard.Snow, Hazard.Heat),
        warningDays(
            listOf(
                alert(Severity.Unknown, thu, thu(9), "Heat"), alert(Severity.Minor, thu, thu(9), "Snow"),
                alert(Moderate, thu, thu(9), "Rain"), alert(Moderate, thu, thu(9), "Wind"),
            ),
            now, time,
        ).single().hazards.map { it.hazard },
    )

    @Test fun daysFollowTheCity() = assertEquals(
        listOf(at("2026-12-30T09:00Z") to at("2027-01-01T09:00Z")),
        warningDays(listOf(alert(Moderate, at("2026-12-30T21:11-09:00"), at("2026-12-31T01:00-09:00"))), now, TimeFormat(-9 * 3600, true)).map { it.start to it.end },
    )

    @Test fun officialTypeWins() =
        assertEquals(setOf(Hazard.Rain), hazardPeriods(listOf(alert(Moderate, thu, thu(3), "Storm", Hazard.Rain)), now).keys)
}
