package app.huecast.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.huecast.R

val Inter = FontFamily(
    Font(R.font.inter_light, FontWeight.Light),
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

val HuecastTypography = Typography(
    displayLarge = HuecastType.hero,
    headlineLarge = HuecastType.value,
    headlineMedium = HuecastType.titleLg,
    headlineSmall = HuecastType.title,
    titleLarge = HuecastType.title,
    titleMedium = HuecastType.heading,
    titleSmall = HuecastType.label,
    bodyLarge = HuecastType.bodyLg,
    bodyMedium = HuecastType.body,
    bodySmall = HuecastType.small,
    labelLarge = HuecastType.label,
    labelMedium = HuecastType.smallStrong,
    labelSmall = HuecastType.section,
)
