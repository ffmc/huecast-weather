package app.nimbus

import app.nimbus.domain.Hazard
import app.nimbus.domain.HazardDay
import app.nimbus.domain.LevelPeriod
import app.nimbus.domain.Severity
import app.nimbus.domain.Severity.Moderate
import app.nimbus.domain.Severity.Severe
import app.nimbus.domain.TimeFormat
import app.nimbus.domain.WarningDay
import app.nimbus.domain.hazardPeriods
import app.nimbus.domain.headingDates
import app.nimbus.domain.headingDays
import app.nimbus.domain.label
import app.nimbus.domain.periodText
import app.nimbus.domain.remaining
import app.nimbus.domain.signDay
import app.nimbus.domain.signDays
import app.nimbus.domain.signSpoken
import app.nimbus.domain.warningSummary
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class WarningTextTest {
    private val time = TimeFormat(0, true, Locale.UK)
    private val now = at("2026-12-29T20:00Z")
    private val today = at("2026-12-29T00:00Z")
    private val thu = at("2026-12-31T00:00Z")

    private fun thu(hour: Int) = thu + hour * 3600L

    private fun text(start: Long?, end: Long?, seen: Long = now, format: TimeFormat = time) =
        periodText(LevelPeriod(Severe, start, end), WarningDay(thu, emptyList()), seen, format).replace(Regex("[\\u202f\\u00a0]"), " ")

    private fun summary(seen: Long, vararg periods: LevelPeriod) = warningSummary(periods.toList(), seen, time)

    private val porto = hazardPeriods(portoWarnings(now), now).values.single().toTypedArray()

    @Test fun levels() = assertEquals(listOf("Minor", "Moderate", "Severe", "Extreme", "Advisory"), Severity.entries.map { it.label })

    @Test fun signDays() = assertEquals(
        listOf("Today", "Tomorrow", "Thu", "Mon", "5 Jan"),
        listOf(0, 1, 2, 6, 7).map { signDay(today + it * 86400L, now, time) },
    )

    @Test fun signIsSpokenInFull() {
        fun hazard(h: Hazard, s: Severity) = HazardDay(h, listOf(LevelPeriod(s, thu, thu(3))), emptyList())
        val hazards = listOf(hazard(Hazard.Coast, Severe), hazard(Hazard.Rain, Moderate))
        assertEquals("Thursday: coast, severe; rain, moderate", signSpoken(WarningDay(thu, hazards), now, time))
        assertEquals("Today: coast, severe; rain, moderate", signSpoken(WarningDay(today, hazards), now, time))
    }

    private fun group(start: Long, days: Int) = WarningDay(start, emptyList(), start + days * 86400L)

    private fun joined(start: Long?, end: Long?, seen: Long = now, days: Int = 2) =
        periodText(LevelPeriod(Severe, start, end), group(thu, days), seen, time)

    @Test fun joinedDaysAreNamedAsARange() {
        assertEquals("Thu – Fri", signDays(group(thu, 2), now, time))
        assertEquals("Today – Fri", signDays(group(today, 4), now, time))
        assertEquals("Thu", signDays(group(thu, 1), now, time))
        assertEquals("Thursday – Friday", headingDays(group(thu, 2), now, time))
        assertEquals("31 Dec – 1 Jan", headingDates(group(thu, 2), time))
        val coast = HazardDay(Hazard.Coast, listOf(LevelPeriod(Severe, thu, thu(30))), emptyList())
        assertEquals("Thursday to Friday: coast, severe", signSpoken(WarningDay(thu, listOf(coast), thu(48)), now, time))
    }

    @Test fun periodsInJoinedDays() = assertEquals(
        listOf("Thu 03:00 – 09:00", "Thu 09:00 – Fri 06:00", "Thu 09:00 – midnight", "Fri 00:00 – 06:00", "Thu 09:00 – end of Fri", "All day"),
        listOf(joined(thu(3), thu(9)), joined(thu(9), thu(30)), joined(thu(9), thu(24)), joined(thu(24), thu(30)), joined(thu(9), thu(48)), joined(thu, thu(48))),
    )

    @Test fun openPeriodsInJoinedDays() = assertEquals(
        listOf("Until Fri 06:00", "Until end of Fri", "From Fri 09:00", "In effect, no end time given"),
        listOf(joined(null, thu(30)), joined(null, thu(48)), joined(thu(33), null), joined(thu(33), null, seen = thu(34))),
    )

    @Test fun rangesLongerThanAWeekUseDates() = assertEquals("31 Dec 09:00 – 10 Jan 06:00", joined(thu(9), thu(246), days = 11))

    @Test fun periodsWithinADay() = assertEquals(
        listOf("03:00 – 09:00", "09:00 – midnight", "midnight – 06:00", "All day"),
        listOf(text(thu(3), thu(9)), text(thu(9), thu(24)), text(thu, thu(6)), text(thu, thu(24))),
    )

    @Test fun noStart() = assertEquals(listOf("Until 18:00", "Until midnight"), listOf(text(null, thu(18)), text(null, thu(24))))

    @Test fun noEnd() = assertEquals(
        listOf("From 09:00", "In effect, no end time given", "In effect, no end time given"),
        listOf(text(thu(9), null), text(thu(9), null, seen = thu(10)), text(null, null)),
    )

    @Test fun twelveHourClock() = assertEquals("9:00 AM – midnight", text(thu(9), thu(24), format = TimeFormat(0, false, Locale.US)))

    @Test fun summaryBeforeAndDuring() {
        assertEquals("Thu 03:00 – Fri 18:00, severe from Thu 09:00", summary(now, *porto))
        assertEquals("Until Fri 18:00, severe from Thu 09:00", summary(thu(4), *porto))
        assertEquals("Until Fri 18:00, severe until Fri 06:00", summary(thu(12), *porto))
    }

    @Test fun summaryOfOneLevel() = assertEquals("Thu 03:00 – 09:00, moderate", summary(now, LevelPeriod(Moderate, thu(3), thu(9))))

    @Test fun summaryWhenItEases() = assertEquals(
        "Thu 03:00 – 12:00, severe until Thu 09:00",
        summary(now, LevelPeriod(Severe, thu(3), thu(9)), LevelPeriod(Moderate, thu(9), thu(12))),
    )

    @Test fun summaryStopsAtAGap() = assertEquals(
        "Thu 03:00 – 09:00, moderate",
        summary(now, LevelPeriod(Moderate, thu(3), thu(9)), LevelPeriod(Moderate, thu(12), thu(15))),
    )

    @Test fun summaryNamesAMoreSeriousLaterPeriod() = assertEquals(
        "Thu 03:00 – 09:00, moderate; severe from Fri 09:00",
        summary(now, LevelPeriod(Moderate, thu(3), thu(9)), LevelPeriod(Severe, thu(33), thu(36))),
    )

    @Test fun summaryWithNoEnd() {
        assertEquals("From Thu 09:00, severe", summary(now, LevelPeriod(Severe, thu(9), null)))
        assertEquals("In effect, severe", summary(thu(10), LevelPeriod(Severe, thu(9), null)))
    }

    @Test fun remainingDropsWhatIsOver() = assertEquals(
        listOf(LevelPeriod(Severe, null, thu(30)), LevelPeriod(Moderate, thu(30), thu(42))),
        remaining(porto.toList(), thu(10)),
    )
}
