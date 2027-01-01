package app.huecast.domain

import kotlin.math.ln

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
