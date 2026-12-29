package app.huecast

import app.huecast.domain.RainScale
import app.huecast.domain.lineBottom
import app.huecast.domain.lineYs
import app.huecast.domain.smoothSegments
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartScaleTest {
    @Test fun smallRiseStaysVisible() {
        val ys = lineYs(listOf(listOf(15.0, 16.0, 16.0, 17.0)), 0f, 20f, 5.0)[0]
        assertEquals(8f, ys.first() - ys.last(), 0.01f)
    }

    @Test fun highAndLowShareOneScaleAndStayApart() {
        val (hi, lo) = lineYs(listOf(listOf(16.0, 15.0), listOf(10.0, 9.0)), 0f, 21f, 5.0)
        assertEquals(18f, lo[0] - hi[0], 0.01f)
    }

    @Test fun lowestPointStaysAboveTheAxis() {
        assertEquals(66f, lineBottom(0f, 100f, 9f), 1f)
        assertEquals(11f, lineBottom(0f, 20f, 9f), 0.01f)
        assertEquals(10f, lineBottom(10f, 15f, 9f), 0.01f)
    }

    @Test fun equalTemperaturesAreCentred() =
        assertEquals(listOf(10f, 10f), lineYs(listOf(listOf(12.0, 12.0)), 0f, 20f, 5.0)[0])

    @Test fun lightRainAmountsHaveDifferentHeights() {
        val trace = RainScale.barHeight(0.05, RainScale.HOUR_MAX, 26f, 1f)
        val light = RainScale.barHeight(1.2, RainScale.HOUR_MAX, 26f, 1f)
        assertEquals(2f, trace, 0.01f)
        assertEquals(3.9f, light, 0.01f)
    }

    @Test fun rainScaleIsLinearAndCapped() {
        assertEquals(0.3f, RainScale.fraction(2.4, RainScale.HOUR_MAX), 0.001f)
        assertEquals(1f, RainScale.fraction(12.0, RainScale.HOUR_MAX), 0f)
    }

    @Test fun curveNeverPassesItsValues() {
        val ys = listOf(18f, 22f, 18f, 18f, 30f)
        val segments = smoothSegments(listOf(0f, 1f, 2f, 3f, 4f), ys)
        assertEquals(4, segments.size)
        segments.forEachIndexed { i, s ->
            val range = minOf(ys[i], ys[i + 1])..maxOf(ys[i], ys[i + 1])
            assertTrue("segment $i", s.y1 in range && s.y2 in range)
        }
    }

    @Test fun onePointHasNoCurve() = assertEquals(0, smoothSegments(listOf(0f), listOf(5f)).size)

    @Test fun heavyRainLeavesRoomForItsNumber() =
        assertEquals(60f, RainScale.barHeight(40.0, RainScale.HOUR_MAX, 76f, 1f, 16f), 0.01f)
}
