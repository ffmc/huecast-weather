// Generated from design_system/design.md by design_system/generator/gen.py. Do not edit by hand.
package app.huecast.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** One colour for each level, from good to extreme. */
class Levels(val good: Color, val fair: Color, val moderate: Color, val high: Color, val veryHigh: Color, val extreme: Color, val unknown: Color)

object Tokens {
    const val typeCount = 13

    object Light {
        val background = Color(0xFFF1F4F9)
        val surface = Color(0xFFFFFFFF)
        val surfaceRaised = Color(0xFFE7EBF2)
        val segment = Color(0xFFFFFFFF)
        val border = Color(0xFFDDE3EC)
        val textPrimary = Color(0xFF15171A)
        val textSecondary = Color(0xFF5C6470)
        val textDisabled = Color(0xFFA2A6AD)
        val focusRing = Color(0xFF15171A)
        val sun = Color(0xFFF2A93B)
        val onSun = Color(0xFF15171A)
        val danger = Color(0xFFC9382A)
        val onDanger = Color(0xFFFFFFFF)
        val rain = Color(0xFF2B6FBF)
        val wind = Color(0xFF12806F)
        val humidity = Color(0xFF1A7F9C)
        val air = Color(0xFF5E7391)
        val moonLit = Color(0xFFC3CAD6)
        val moonShade = Color(0xFF5F6A7E)
    }

    object Dark {
        val background = Color(0xFF1A212C)
        val surface = Color(0xFF222B38)
        val surfaceRaised = Color(0xFF2D3747)
        val segment = Color(0xFF435067)
        val border = Color(0xFF364254)
        val textPrimary = Color(0xFFF1F2F4)
        val textSecondary = Color(0xFFA9B4C3)
        val textDisabled = Color(0xFF6B778A)
        val focusRing = Color(0xFFF1F2F4)
        val sun = Color(0xFFFFB84D)
        val onSun = Color(0xFF15171A)
        val danger = Color(0xFFFF6B5E)
        val onDanger = Color(0xFF15171A)
        val rain = Color(0xFF5EA2F0)
        val wind = Color(0xFF22B8A0)
        val humidity = Color(0xFF4CC3E0)
        val air = Color(0xFF8DA2C0)
        val moonLit = Color(0xFFE9ECF2)
        val moonShade = Color(0xFF3A4252)
    }

    object Level {
        val standard = Levels(good = Color(0xFF5DB075), fair = Color(0xFFA3B84F), moderate = Color(0xFFE8B931), high = Color(0xFFF28C28), veryHigh = Color(0xFFE5484D), extreme = Color(0xFF9B59D0), unknown = Color(0xFF8B929C))
        val colorBlind = Levels(good = Color(0xFF4A86D8), fair = Color(0xFF9CC4EE), moderate = Color(0xFFF2DF7A), high = Color(0xFFEFA22F), veryHigh = Color(0xFFC95A1E), extreme = Color(0xFF7A3A8C), unknown = Color(0xFF8B929C))
    }

    object Drawing {
        val sunNight = Color(0xFF1B2A4A)
        val sunTwilight = Color(0xFF5468A0)
        val sunGolden = Color(0xFFF2A93B)
        val sunDay = Color(0xFFF7D774)
    }

    object Steps {
        val rain = listOf("None" to 0.0, "Light" to 0.1, "Moderate" to 2.5, "Heavy" to 7.6, "Violent" to 50.0)
        val wind = listOf("Calm" to 0.0, "Light" to 2.0, "Moderate" to 20.0, "Strong" to 39.0, "Gale" to 62.0, "Storm" to 89.0)
        val snow = listOf("None" to 0.0, "Light" to 0.1, "Moderate" to 0.5, "Heavy" to 4.0)
    }

    object Temperature {
        val standard = listOf(-15.0 to 0xFF8E7CF0, -5.0 to 0xFF5A8DF0, 5.0 to 0xFF4FB6E8, 13.0 to 0xFF5DCBA5, 20.0 to 0xFFC9D157, 26.0 to 0xFFF5B240, 33.0 to 0xFFF2763C, 40.0 to 0xFFE0443A)
        val colorBlind = listOf(-15.0 to 0xFF4A5FD0, -5.0 to 0xFF4B86E0, 5.0 to 0xFF78B0EE, 14.0 to 0xFFA5CDF0, 16.0 to 0xFFE8DAD4, 18.0 to 0xFFF3DD86, 26.0 to 0xFFF2B53A, 33.0 to 0xFFDD812B, 40.0 to 0xFFB4531C)
    }

    object Ramp {
        val rain = listOf(Color(0xFF8A93A0), Color(0xFF8FD0FF), Color(0xFF3D86DA), Color(0xFF1F4FB8), Color(0xFF7C3AED))
        val wind = listOf(Color(0xFF8A93A0), Color(0xFFB4BDCB), Color(0xFF8E9AAD), Color(0xFFB565D2), Color(0xFFC93A9E), Color(0xFFE8317C))
        val humidity = listOf(Color(0xFFCFC6F2), Color(0xFFB4BDCB), Color(0xFF8E9AAD), Color(0xFF766BD6))
        val air = listOf(Color(0xFF4F6077), Color(0xFF6F84A3), Color(0xFF94A8C4), Color(0xFFB9C7DA))
    }

    object Widget {
        val backgroundLight = 0xFFF1F4F9.toInt()
        val backgroundDark = 0xFF1A212C.toInt()
        val inkLight = 0xFF1B2433.toInt()
        val inkDark = 0xFFFFFFFF.toInt()
        val inkSecondaryLight = 0xFF44546A.toInt()
        val inkSecondaryDark = 0xFFB4C2D4.toInt()
        const val paddingHorizontal = 16
        const val paddingVertical = 12
        val temperatureSizes = listOf(46, 38, 32, 26)
        val glanceTemperatureSizes = listOf(64, 42, 36, 26)
        val glanceSentenceSizes = listOf(26, 20, 15)
        const val headlineSize = 15
        const val valueSize = 14
        const val metricSize = 13
        const val smallSize = 12
        const val axisSize = 11
    }

    object Board {
        val nightLight = 0xFF4A5A8C.toInt()
        val nightDark = 0xFFE9ECF2.toInt()
        val cloudLight = 0xFFD0D9E5.toInt()
        val cloudDark = 0xFFFFFFFF.toInt()
        val overcastLight = 0xFFAEB9C8.toInt()
        val overcastDark = 0xFFCBD3DE.toInt()
        val stormLight = 0xFF515870.toInt()
        val stormDark = 0xFF515870.toInt()
        val quietLight = 0xFFE3E8F0.toInt()
        val quietDark = 0xFF252E3B.toInt()
        val snowLight = 0xFFFFFFFF.toInt()
        val snowDark = 0xFFFFFFFF.toInt()
        val snowEdgeLight = 0xFF9FB0C6.toInt()
        val snowEdgeDark = 0xFFFFFFFF.toInt()
        const val corner = 24f
        const val track = 10f
        const val word = 26f
        const val blockCorner = 0.25f
        const val shadeLight = 0.85f
        const val shadeDark = 0.75f
        const val shadeEndLight = 0.5f
        const val shadeEndDark = 0.4f
        const val faintLight = 0.4f
        const val faintDark = 0.35f
    }

    object Space {
        val xxs = 2.dp
        val xs = 4.dp
        val sm = 8.dp
        val md = 12.dp
        val lg = 16.dp
        val xl = 20.dp
        val xxl = 24.dp
    }

    object Radius {
        val sm = 8.dp
        val card = 20.dp
        val full = 999.dp
    }

    object Size {
        val hit = 48.dp
        val mark = 20.dp
        val sign = 32.dp
        val iconSm = 16.dp
        val iconMd = 20.dp
        val iconLg = 24.dp
        val switchWidth = 44.dp
        val switchHeight = 26.dp
        val switchKnob = 20.dp
        val logoWidth = 36.dp
        val logoHeight = 34.dp
    }

    object Motion {
        const val quick = 180
        const val screen = 250
    }

    object Chart {
        const val dashOn = 3f
        const val dashOff = 5f
        const val line = 2.5f
        const val dot = 3.5f
        const val dotGap = 6f
        const val rule = 1f
        const val barRadius = 4f
        const val barMinHeight = 2f
        const val meter = 6f
        const val meterMarker = 5f
        const val meterMarkerGap = 8f
        const val stripPastOpacity = 0.35f
        const val lineRoom = 0.33f
        const val rainHourMax = 8f
    }
}

object HuecastType {
    private fun style(size: Int, line: Int, weight: Int, tracking: Double) = TextStyle(
        fontFamily = Inter, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight(weight), letterSpacing = tracking.em,
    )

    val hero = style(104, 108, 400, -0.04)
    val display = style(44, 48, 500, -0.02)
    val value = style(30, 38, 500, -0.02)
    val titleLg = style(24, 30, 500, -0.01)
    val title = style(20, 26, 500, -0.01)
    val heading = style(16, 22, 500, 0.00)
    val bodyLg = style(16, 23, 400, 0.00)
    val body = style(14, 20, 400, 0.00)
    val label = style(14, 18, 500, 0.00)
    val small = style(12, 16, 400, 0.00)
    val smallStrong = style(12, 16, 500, 0.00)
    val section = style(11, 14, 500, 0.06)
    val axis = style(11, 14, 400, 0.00)
}
