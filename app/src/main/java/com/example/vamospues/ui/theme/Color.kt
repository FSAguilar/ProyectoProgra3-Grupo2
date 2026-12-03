package com.example.vamospues.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Valores Light/Dark de la tabla de color de Honey Mist.
// Los roles sin valor aprobado en Figma usan los valores de Material 3.
internal val LightColorScheme = lightColorScheme(
    primary = Color(0xFF62569B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC7BCE9),
    onPrimaryContainer = Color(0xFF33294C),
    secondary = Color(0xFF78612E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE9D29A),
    onSecondaryContainer = Color(0xFF594A25),
    tertiary = Color(0xFF426B5C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC4E3D8),
    onTertiaryContainer = Color(0xFF25473E),
    background = Color(0xFFFAF9F5),
    onBackground = Color(0xFF292635),
    surface = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF0EDF5),
    surfaceContainerLow = Color(0xFFF6F3F9),
    surfaceContainerHigh = Color(0xFFE9E4F0),
    onSurface = Color(0xFF292635),
    onSurfaceVariant = Color(0xFF686476),
    outline = Color(0xFF827C90),
    outlineVariant = Color(0xFFD6D0E0),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    inverseSurface = Color(0xFF302D3C),
    inverseOnSurface = Color(0xFFF4F0FC),
    inversePrimary = Color(0xFFC7B8F4),
    scrim = Color(0xFF17121F),
)

internal val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFC7B8F4),
    onPrimary = Color(0xFF33264F),
    primaryContainer = Color(0xFF4B3D69),
    onPrimaryContainer = Color(0xFFEADDFF),
    secondary = Color(0xFFE9D29A),
    onSecondary = Color(0xFF3D2F0D),
    secondaryContainer = Color(0xFF594A25),
    onSecondaryContainer = Color(0xFFF6E1AE),
    tertiary = Color(0xFFA7D0C0),
    onTertiary = Color(0xFF10382D),
    tertiaryContainer = Color(0xFF345C55),
    onTertiaryContainer = Color(0xFFC4E3D8),
    background = Color(0xFF1D1A29),
    onBackground = Color(0xFFF4F0FC),
    surface = Color(0xFF292638),
    surfaceContainer = Color(0xFF302B41),
    surfaceContainerLow = Color(0xFF252132),
    surfaceContainerHigh = Color(0xFF3B354C),
    onSurface = Color(0xFFF4F0FC),
    onSurfaceVariant = Color(0xFFC7C0D3),
    outline = Color(0xFF948BA3),
    outlineVariant = Color(0xFF4C455C),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = Color(0xFFE7E0EF),
    inverseOnSurface = Color(0xFF302D3C),
    inversePrimary = Color(0xFF62569B),
    scrim = Color(0xFF09060E),
)

@Immutable
data class AuroraColors(
    val base: Color,
    val lavender: Color,
    val honeyMist: Color,
    val seafoam: Color,
    val skyMist: Color,
) {
    val lavenderFade: Color get() = lavender.copy(alpha = 0f)
    val honeyMistFade: Color get() = honeyMist.copy(alpha = 0f)
    val seafoamFade: Color get() = seafoam.copy(alpha = 0f)
    val skyMistFade: Color get() = skyMist.copy(alpha = 0f)

    val layerOpacity: Float get() = 0.8f
}

@Immutable
data class HoneyMistColors(
    val accentBlue: Color,
    val onAccentBlue: Color,
    val shadow: Color,
    val qrSurface: Color,
    val qrInk: Color,
    val aurora: AuroraColors,
)

internal val LightHoneyMistColors = HoneyMistColors(
    accentBlue = Color(0xFFC9DDF1),
    onAccentBlue = Color(0xFF30485F),
    shadow = Color(0xFF292635),
    qrSurface = Color(0xFFFFFFFF),
    qrInk = Color(0xFF292635),
    aurora = AuroraColors(
        base = LightColorScheme.background,
        lavender = Color(0xFFC7BCE9),
        honeyMist = Color(0xFFE9D29A),
        seafoam = Color(0xFFC4E3D8),
        skyMist = Color(0xFFC9DDF1),
    ),
)

internal val DarkHoneyMistColors = HoneyMistColors(
    accentBlue = Color(0xFF3C526F),
    onAccentBlue = Color(0xFFD7E9FC),
    shadow = Color(0xFF000000),
    qrSurface = Color(0xFFFFFFFF),
    qrInk = Color(0xFF292635),
    aurora = AuroraColors(
        base = DarkColorScheme.background,
        lavender = Color(0xFF655583),
        honeyMist = Color(0xFF79613B),
        seafoam = Color(0xFF345C55),
        skyMist = Color(0xFF3C526F),
    ),
)
