package app.nimbus.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Nimbus palette: quiet neutrals with colour reserved for weather. */
@Immutable
data class NimbusColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val segment: Color,
    val border: Color,
    val text: Color,
    val textSecondary: Color,
    val textDisabled: Color,
    val focusRing: Color,
    val sun: Color,
    val onSun: Color,
    val danger: Color,
    val onDanger: Color,
    val rain: Color,
    val wind: Color,
    val humidity: Color,
    val air: Color,
)

val LightNimbus = Tokens.Light.run {
    NimbusColors(
        isDark = false,
        background = background,
        surface = surface,
        surfaceRaised = surfaceRaised,
        segment = segment,
        border = border,
        text = textPrimary,
        textSecondary = textSecondary,
        textDisabled = textDisabled,
        focusRing = focusRing,
        sun = sun,
        onSun = onSun,
        danger = danger,
        onDanger = onDanger,
        rain = rain,
        wind = wind,
        humidity = humidity,
        air = air,
    )
}

val DarkNimbus = Tokens.Dark.run {
    NimbusColors(
        isDark = true,
        background = background,
        surface = surface,
        surfaceRaised = surfaceRaised,
        segment = segment,
        border = border,
        text = textPrimary,
        textSecondary = textSecondary,
        textDisabled = textDisabled,
        focusRing = focusRing,
        sun = sun,
        onSun = onSun,
        danger = danger,
        onDanger = onDanger,
        rain = rain,
        wind = wind,
        humidity = humidity,
        air = air,
    )
}

val GreyNimbus = DarkNimbus.copy(
    background = Color(0xFF1E1F22),
    surface = Color(0xFF2A2C30),
    surfaceRaised = Color(0xFF35383D),
    border = Color(0xFF3E4147),
)

val LocalNimbusColors = staticCompositionLocalOf { DarkNimbus }

object Nimbus {
    val colors: NimbusColors @Composable get() = LocalNimbusColors.current
}

@Composable
fun NimbusTheme(dark: Boolean, grey: Boolean = false, content: @Composable () -> Unit) {
    val c = if (!dark) LightNimbus else if (grey) GreyNimbus else DarkNimbus
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.text, onPrimary = c.surface,
            background = c.background, onBackground = c.text,
            surface = c.surface, onSurface = c.text,
            surfaceVariant = c.surfaceRaised, onSurfaceVariant = c.textSecondary,
            surfaceContainer = c.surface, surfaceContainerHigh = c.surfaceRaised,
            surfaceContainerLow = c.surface, surfaceContainerHighest = c.surfaceRaised,
            outline = c.border, outlineVariant = c.border,
            secondaryContainer = c.surfaceRaised, onSecondaryContainer = c.text,
            error = c.danger, onError = c.onDanger,
        )
    } else {
        lightColorScheme(
            primary = c.text, onPrimary = c.surface,
            background = c.background, onBackground = c.text,
            surface = c.surface, onSurface = c.text,
            surfaceVariant = c.surfaceRaised, onSurfaceVariant = c.textSecondary,
            surfaceContainer = c.surface, surfaceContainerHigh = c.surfaceRaised,
            surfaceContainerLow = c.surface, surfaceContainerHighest = c.surfaceRaised,
            outline = c.border, outlineVariant = c.border,
            secondaryContainer = c.surfaceRaised, onSecondaryContainer = c.text,
            error = c.danger, onError = c.onDanger,
        )
    }
    CompositionLocalProvider(LocalNimbusColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = NimbusTypography, content = content)
    }
}
