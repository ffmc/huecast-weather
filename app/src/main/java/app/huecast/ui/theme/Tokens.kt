// Generated from design_system/design.md by design_system/generator/gen.py. Do not edit by hand.
package app.huecast.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Background, text and supporting text of a Huecast Glance signal. */
class GlanceTone(val back: Int, val text: Int, val soft: Int)

object Tokens {
    const val typeCount = 13

    object Light {
        val background = Color(0xFFF6F5F2)
        val surface = Color(0xFFFFFFFF)
        val surfaceRaised = Color(0xFFEFEDE8)
        val segment = Color(0xFFFFFFFF)
        val border = Color(0xFFE6E3DD)
        val textPrimary = Color(0xFF15171A)
        val textSecondary = Color(0xFF666B73)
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
        val background = Color(0xFF0A0C0F)
        val surface = Color(0xFF1B1F26)
        val surfaceRaised = Color(0xFF262B34)
        val segment = Color(0xFF3A414D)
        val border = Color(0xFF30363F)
        val textPrimary = Color(0xFFF1F2F4)
        val textSecondary = Color(0xFF959BA5)
        val textDisabled = Color(0xFF5D636D)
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
        val good = Color(0xFF5DB075)
        val fair = Color(0xFFA3B84F)
        val moderate = Color(0xFFE8B931)
        val high = Color(0xFFF28C28)
        val veryHigh = Color(0xFFE5484D)
        val extreme = Color(0xFF9B59D0)
        val unknown = Color(0xFF8B929C)
    }

    object Drawing {
        val sunNight = Color(0xFF1B2A4A)
        val sunTwilight = Color(0xFF5468A0)
        val sunGolden = Color(0xFFF2A93B)
        val sunDay = Color(0xFFF7D774)
        val horizonSky = Color(0xFF7FB3F0)
        val horizonSkyLow = Color(0xFFCFE4FA)
        val horizonFar = Color(0xFF8CA3BD)
        val horizonNear = Color(0xFF4F6D8F)
        val horizonFog = Color(0xFFE6EBF0)
    }

    object Ramp {
        val rain = listOf(Color(0xFF8A93A0), Color(0xFF8FD0FF), Color(0xFF3D86DA), Color(0xFF1F4FB8), Color(0xFF7C3AED))
        val wind = listOf(Color(0xFF8A93A0), Color(0xFF8FE6D2), Color(0xFF22B8A0), Color(0xFF0E7F86), Color(0xFF7C5CD6), Color(0xFFB03A6E))
        val humidity = listOf(Color(0xFFE8B931), Color(0xFF5DB075), Color(0xFF4CC3E0), Color(0xFF1A7F9C))
        val air = listOf(Color(0xFF4F6077), Color(0xFF6F84A3), Color(0xFF94A8C4), Color(0xFFB9C7DA))
    }

    object Widget {
        val backgroundLight = 0xFFF1F4F9.toInt()
        val backgroundDark = 0xFF1A212C.toInt()
        val inkSky = 0xFFFFFFFF.toInt()
        val inkLight = 0xFF1B2433.toInt()
        val inkDark = 0xFFFFFFFF.toInt()
        val inkSecondaryLight = 0xFF44546A.toInt()
        val inkSecondaryDark = 0xFFB4C2D4.toInt()
        val rainOnSky = 0xFFA8D4FF.toInt()
        const val paddingHorizontal = 16
        const val paddingVertical = 12
        val temperatureSizes = listOf(46, 38, 32, 26)
        val headlineSizes = listOf(24, 19, 16, 13)
        const val valueSize = 14
        const val metricSize = 13
        const val smallSize = 12
        const val axisSize = 11
        val weatherIcons = listOf(32, 24, 16)
        val daySky = mapOf(
            "clear" to (0xFF205196.toInt() to 0xFF4477AB.toInt()),
            "partlyCloudy" to (0xFF2A568C.toInt() to 0xFF4E769C.toInt()),
            "cloudy" to (0xFF485769.toInt() to 0xFF657585.toInt()),
            "fog" to (0xFF4B545D.toInt() to 0xFF6B747E.toInt()),
            "snow" to (0xFF38557D.toInt() to 0xFF5B7598.toInt()),
            "rain" to (0xFF3A4A63.toInt() to 0xFF63758C.toInt()),
            "heavyRain" to (0xFF2E3B4F.toInt() to 0xFF546478.toInt()),
            "thunderstorm" to (0xFF2A2E41.toInt() to 0xFF515870.toInt()),
        )
        val glance = mapOf(
            "warning" to (GlanceTone(0xFFF7B5B2.toInt(), 0xFF4A0A0C.toInt(), 0xFF6F2628.toInt()) to GlanceTone(0xFF8E1B22.toInt(), 0xFFFFFFFF.toInt(), 0xFFF7D0D0.toInt())),
            "gusts" to (GlanceTone(0xFFFBDF9A.toInt(), 0xFF432E00.toInt(), 0xFF674C10.toInt()) to GlanceTone(0xFF6B4F08.toInt(), 0xFFFFFFFF.toInt(), 0xFFF0DFB6.toInt())),
            "rain" to (GlanceTone(0xFFC4DEFB.toInt(), 0xFF0B2D57.toInt(), 0xFF2F527D.toInt()) to GlanceTone(0xFF14427A.toInt(), 0xFFFFFFFF.toInt(), 0xFFC3D9F3.toInt())),
            "heat" to (GlanceTone(0xFFFFC7A3.toInt(), 0xFF4F1D00.toInt(), 0xFF74391A.toInt()) to GlanceTone(0xFF9A3F10.toInt(), 0xFFFFFFFF.toInt(), 0xFFFAD8C4.toInt())),
            "drop" to (GlanceTone(0xFFDDCFFA.toInt(), 0xFF2A1458.toInt(), 0xFF503A80.toInt()) to GlanceTone(0xFF4A2F7A.toInt(), 0xFFFFFFFF.toInt(), 0xFFDCCDF5.toInt())),
            "calm" to (GlanceTone(0xFFF1F4F9.toInt(), 0xFF1B2433.toInt(), 0xFF55647A.toInt()) to GlanceTone(0xFF1A212C.toInt(), 0xFFFFFFFF.toInt(), 0xFFB4C2D4.toInt())),
        )
    }

    object Space {
        val xxs = 2.dp
        val xs = 4.dp
        val sm = 8.dp
        val md = 12.dp
        val lg = 16.dp
        val xl = 20.dp
        val xxl = 24.dp
        val xxxl = 32.dp
    }

    object Radius {
        val sm = 8.dp
        val card = 20.dp
        val full = 999.dp
    }

    object Size {
        val hit = 48.dp
        val mark = 20.dp
        val iconSm = 16.dp
        val iconMd = 20.dp
        val iconLg = 24.dp
        val weatherIconSm = 24.dp
        val weatherIconLg = 32.dp
        val switchWidth = 44.dp
        val switchHeight = 26.dp
        val switchKnob = 20.dp
        val logoWidth = 46.dp
        val logoHeight = 28.dp
    }

    object Motion {
        const val quick = 180
        const val screen = 250
        const val sky = 700
    }

    object Chart {
        const val dashOn = 3f
        const val dashOff = 5f
        const val line = 2.5f
        const val dot = 3.5f
        const val dotGap = 6f
        const val rule = 1f
        const val barMaxWidth = 22f
        const val barRadius = 4f
        const val barMinHeight = 2f
        const val meter = 6f
        const val meterMarker = 5f
        const val meterMarkerGap = 8f
        const val strip = 8f
        const val stripGap = 1.5f
        const val stripInnerRadius = 1f
        const val stripPastOpacity = 0.35f
        const val labelGap = 4f
        const val lineRoom = 0.33f
        const val rainHourMax = 8f
        const val rainDayMax = 20f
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
