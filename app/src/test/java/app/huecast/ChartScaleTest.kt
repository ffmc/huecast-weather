package app.huecast

import app.huecast.domain.smoothSegments
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartScaleTest {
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

}
