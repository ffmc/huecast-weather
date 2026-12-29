package app.huecast.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Huecast palette: quiet neutrals with colour reserved for weather. */
@Immutable
data class HuecastColors(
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
    val moonLit: Color,
    val moonShade: Color,
)

val LightHuecast = Tokens.Light.run {
    HuecastColors(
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
        moonLit = moonLit,
        moonShade = moonShade,
    )
}

val DarkHuecast = Tokens.Dark.run {
    HuecastColors(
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
        moonLit = moonLit,
        moonShade = moonShade,
    )
}

val LocalHuecastColors = staticCompositionLocalOf { DarkHuecast }

object Huecast {
    val colors: HuecastColors @Composable get() = LocalHuecastColors.current
}

@Composable
fun HuecastTheme(dark: Boolean, content: @Composable () -> Unit) {
    val c = if (dark) DarkHuecast else LightHuecast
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
    CompositionLocalProvider(LocalHuecastColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = HuecastTypography, content = content)
    }
}
