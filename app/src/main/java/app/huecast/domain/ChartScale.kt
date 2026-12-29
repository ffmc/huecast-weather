package app.huecast.domain

import app.huecast.ui.theme.Tokens
import kotlin.math.ln

/** Y positions for temperature lines on one shared scale, centred between [top] and [bottom]. */
fun lineYs(lines: List<List<Double>>, top: Float, bottom: Float, minRange: Double): List<List<Float>> {
    val all = lines.flatten()
    val lo = all.min()
    val hi = all.max()
    val perDegree = (bottom - top).coerceAtLeast(0f) / maxOf(hi - lo, minRange)
    val mid = (lo + hi) / 2
    return lines.map { line -> line.map { ((top + bottom) / 2 - (it - mid) * perDegree).toFloat() } }
}

/** The lowest a line may reach above an axis that is not zero: [room] or a third of the height, whichever is more, so a low value does not look like none. */
fun lineBottom(top: Float, axis: Float, room: Float): Float = maxOf(axis - maxOf(room, (axis - top) * Tokens.Chart.lineRoom), top)

/** One piece of a curve: its two control points and its end. */
class Segment(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val x: Float, val y: Float)

/** A smooth curve that is flat at every peak and dip, so it never passes the values it joins. */
fun smoothSegments(xs: List<Float>, ys: List<Float>): List<Segment> {
    val steps = (1 until xs.size).map { (ys[it] - ys[it - 1]) / (xs[it] - xs[it - 1]) }
    val slopes = xs.indices.map { i ->
        val before = steps.getOrNull(i - 1) ?: return@map steps.getOrElse(i) { 0f }
        val after = steps.getOrNull(i) ?: return@map before
        if (before * after <= 0) 0f else 2 * before * after / (before + after)
    }
    return (1 until xs.size).map { i ->
        val third = (xs[i] - xs[i - 1]) / 3
        Segment(xs[i - 1] + third, ys[i - 1] + slopes[i - 1] * third, xs[i] - third, ys[i] - slopes[i] * third, xs[i], ys[i])
    }
}

/** Maps mm/h onto 0..1 with a log curve so light rain is visible but heavy rain still fits. */
fun level(mmPerHour: Double): Float = (ln(1 + mmPerHour) / ln(1 + 16.0)).toFloat().coerceIn(0f, 1f)

/** Fixed linear rain scale, so equal bar heights always mean equal amounts. */
object RainScale {
    const val HOUR_MAX = Tokens.Chart.rainHourMax.toDouble()
    const val DAY_MAX = Tokens.Chart.rainDayMax.toDouble()
    fun fraction(mm: Double, max: Double): Float = (mm / max).coerceIn(0.0, 1.0).toFloat()
    /** Bar height in the unit of [area], leaving [label] free above a full bar. The minimum only keeps a trace visible. */
    fun barHeight(mm: Double, max: Double, area: Float, unit: Float, label: Float = 0f): Float =
        maxOf(Tokens.Chart.barMinHeight * unit, fraction(mm, max) * (area - label))
}
