package app.nimbus.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.nimbus.R

val Inter = FontFamily(
    Font(R.font.inter_light, FontWeight.Light),
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

val NimbusTypography = Typography(
    displayLarge = NimbusType.hero,
    headlineLarge = NimbusType.value,
    headlineMedium = NimbusType.titleLg,
    headlineSmall = NimbusType.title,
    titleLarge = NimbusType.title,
    titleMedium = NimbusType.heading,
    titleSmall = NimbusType.label,
    bodyLarge = NimbusType.bodyLg,
    bodyMedium = NimbusType.body,
    bodySmall = NimbusType.small,
    labelLarge = NimbusType.label,
    labelMedium = NimbusType.smallStrong,
    labelSmall = NimbusType.section,
)
