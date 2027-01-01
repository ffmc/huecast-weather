package app.huecast.domain

import kotlinx.serialization.Serializable
import kotlin.math.abs

@Serializable
data class StripHour(val time: Long, val temperature: Double, val precipitation: Double, val snow: Boolean = false)

/** One day from midnight to midnight: a temperature for each hour, null where the forecast has none, and the runs of wet hours, each only rain or only snow. */
class TempStrip(val temps: List<Double?>, val rain: List<IntRange>) {
    val empty get() = temps.all { it == null }

    /** Each hour blended with up to two hours on either side, for softer colours. */
    fun softened(): List<Double?> = temps.mapIndexed { i, t ->
        if (t == null) return@mapIndexed null
        val near = (-2..2).mapNotNull { d -> temps.getOrNull(i + d)?.let { it to 3 - abs(d) } }
        near.sumOf { (temp, weight) -> temp * weight } / near.sumOf { it.second }
    }
}

private const val WET_MM = 0.1

fun tempStrip(midnight: Long, hours: List<StripHour>): TempStrip {
    val byHour = hours.associateBy { Math.floorDiv(it.time - midnight, 3600L).toInt() }
    val wet = (0..23).filter { (byHour[it]?.precipitation ?: 0.0) >= WET_MM }
    val (snow, rain) = wet.partition { byHour[it]!!.snow }
    return TempStrip((0..23).map { byHour[it]?.temperature }, (rain.runs() + snow.runs()).sortedBy { it.first })
}

/** Joins neighbours in a rising list: 1, 2, 5 becomes 1..2, 5..5. */
fun List<Int>.runs(): List<IntRange> = fold(emptyList()) { runs, i ->
    val last = runs.lastOrNull()
    if (last?.last == i - 1) runs.dropLast(1).plusElement(last.first..i) else runs.plusElement(i..i)
}
