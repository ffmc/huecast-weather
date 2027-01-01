package app.huecast.domain

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** When a day of the forecast starts, in seconds after midnight. The night belongs to the day before it. */
const val MORNING = 6 * 3600L

/** Formats epoch seconds in the forecast location's own time zone. */
class TimeFormat(utcOffsetSeconds: Int, private val is24h: Boolean, private val locale: Locale = Locale.getDefault()) {
    private val zone = ZoneOffset.ofTotalSeconds(utcOffsetSeconds)
    private val clock = DateTimeFormatter.ofPattern(if (is24h) "HH:mm" else "h:mm a", locale)
    private val hour = DateTimeFormatter.ofPattern(if (is24h) "HH:mm" else "h a", locale)
    private val date = DateTimeFormatter.ofPattern("d MMM", locale)
    private val shortHour = DateTimeFormatter.ofPattern(if (is24h) "HH" else "h", locale)

    private fun at(epoch: Long) = Instant.ofEpochSecond(epoch).atOffset(zone)

    fun startOfDay(epoch: Long): Long = at(epoch).toLocalDate().atStartOfDay().toEpochSecond(zone)

    /** When the forecast's day of [epoch] started, at 06:00. */
    fun startOfMorning(epoch: Long): Long = startOfDay(epoch - MORNING) + MORNING

    /** "14:05" or "2:05 PM". */
    fun clock(epoch: Long): String = clock.format(at(epoch))

    /** "14:00" or "2 PM". */
    fun hour(epoch: Long): String = hour.format(at(epoch))

    /** "14" or "2", for columns too narrow for [hour]. */
    fun shortHour(epoch: Long): String = shortHour.format(at(epoch))

    fun weekday(epoch: Long, short: Boolean = true): String =
        at(epoch).dayOfWeek.getDisplayName(if (short) TextStyle.SHORT else TextStyle.FULL, locale)

    /** "31 Dec". */
    fun date(epoch: Long): String = date.format(at(epoch))

    fun dayOfMonth(epoch: Long): Int = at(epoch).dayOfMonth

    fun hourOfDay(epoch: Long): Int = at(epoch).hour

    /** "Today", "Tomorrow" or the weekday name, relative to [now]. */
    fun relativeDay(epoch: Long, now: Long, short: Boolean = true): String {
        val d = at(epoch).toLocalDate()
        val today = at(now).toLocalDate()
        return when (d) {
            today -> "Today"
            today.plusDays(1) -> if (short) weekday(epoch, true) else "Tomorrow"
            else -> weekday(epoch, short)
        }
    }
}
