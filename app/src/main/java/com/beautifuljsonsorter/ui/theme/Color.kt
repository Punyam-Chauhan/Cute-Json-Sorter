package com.beautifuljsonsorter.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.beautifuljsonsorter.data.model.AccentColorPreset

/** Generates a harmonized Material 3 color scheme for any seed hue or monochrome preset. */
fun buildSeededColorScheme(
    preset: AccentColorPreset,
    customHue: Float,
    darkTheme: Boolean
): ColorScheme {
    val hue = ((if (preset == AccentColorPreset.CUSTOM) customHue else preset.hue) % 360f + 360f) % 360f
    val primarySat = if (preset.isMonochrome) 0.08f else 0.72f
    val secondarySat = if (preset.isMonochrome) 0.06f else 0.45f
    val tertiarySat = if (preset.isMonochrome) 0.08f else 0.55f
    val neutralSat = if (preset.isMonochrome) 0.03f else 0.14f

    val secondaryHue = (hue + 38f) % 360f
    val tertiaryHue = (hue + 305f) % 360f

    return if (darkTheme) {
        val primary = Color.hsl(hue, (primarySat * 0.95f).coerceAtMost(0.85f), 0.78f)
        val secondary = Color.hsl(secondaryHue, secondarySat, 0.76f)
        val tertiary = Color.hsl(tertiaryHue, tertiarySat, 0.80f)
        darkColorScheme(
            primary = primary,
            onPrimary = accessibleOnColor(primary, hue, primarySat, darkPreferred = true),
            primaryContainer = Color.hsl(hue, (primarySat * 0.80f).coerceAtMost(0.70f), 0.27f),
            onPrimaryContainer = Color.hsl(hue, (primarySat * 0.95f).coerceAtMost(0.85f), 0.92f),
            secondary = secondary,
            onSecondary = accessibleOnColor(secondary, secondaryHue, secondarySat, darkPreferred = true),
            secondaryContainer = Color.hsl(secondaryHue, secondarySat * 0.85f, 0.24f),
            onSecondaryContainer = Color.hsl(secondaryHue, secondarySat, 0.90f),
            tertiary = tertiary,
            onTertiary = accessibleOnColor(tertiary, tertiaryHue, tertiarySat, darkPreferred = true),
            tertiaryContainer = Color.hsl(tertiaryHue, tertiarySat * 0.85f, 0.28f),
            onTertiaryContainer = Color.hsl(tertiaryHue, tertiarySat, 0.92f),
            background = Color.hsl(hue, neutralSat, 0.07f),
            surface = Color.hsl(hue, neutralSat, 0.07f),
            surfaceContainerLowest = Color.hsl(hue, neutralSat, 0.05f),
            surfaceContainerLow = Color.hsl(hue, neutralSat, 0.10f),
            surfaceContainer = Color.hsl(hue, neutralSat, 0.125f),
            surfaceContainerHigh = Color.hsl(hue, neutralSat, 0.16f),
            surfaceContainerHighest = Color.hsl(hue, neutralSat, 0.20f),
            outline = Color.hsl(hue, neutralSat * 0.9f, 0.56f),
            outlineVariant = Color.hsl(hue, neutralSat * 0.9f, 0.28f)
        )
    } else {
        // Slightly deeper lightness on bright yellow/green hues to preserve crisp white foreground contrast.
        val lightPrimaryY = if (hue in 45f..165f) 0.31f else 0.40f
        val primary = Color.hsl(hue, primarySat, lightPrimaryY)
        val secondary = Color.hsl(secondaryHue, secondarySat, 0.36f)
        val tertiary = Color.hsl(tertiaryHue, tertiarySat, 0.40f)
        lightColorScheme(
            primary = primary,
            onPrimary = accessibleOnColor(primary, hue, primarySat, darkPreferred = false),
            primaryContainer = Color.hsl(hue, (primarySat * 0.90f).coerceAtMost(0.85f), 0.90f),
            onPrimaryContainer = Color.hsl(hue, (primarySat * 0.95f).coerceAtMost(0.90f), 0.14f),
            secondary = secondary,
            onSecondary = accessibleOnColor(secondary, secondaryHue, secondarySat, darkPreferred = false),
            secondaryContainer = Color.hsl(secondaryHue, secondarySat * 0.90f, 0.90f),
            onSecondaryContainer = Color.hsl(secondaryHue, secondarySat, 0.14f),
            tertiary = tertiary,
            onTertiary = accessibleOnColor(tertiary, tertiaryHue, tertiarySat, darkPreferred = false),
            tertiaryContainer = Color.hsl(tertiaryHue, tertiarySat * 0.90f, 0.91f),
            onTertiaryContainer = Color.hsl(tertiaryHue, tertiarySat, 0.16f),
            background = Color.hsl(hue, neutralSat * 0.8f, 0.985f),
            surface = Color.hsl(hue, neutralSat * 0.8f, 0.985f),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color.hsl(hue, neutralSat, 0.955f),
            surfaceContainer = Color.hsl(hue, neutralSat, 0.93f),
            surfaceContainerHigh = Color.hsl(hue, neutralSat, 0.905f),
            surfaceContainerHighest = Color.hsl(hue, neutralSat, 0.88f),
            outline = Color.hsl(hue, neutralSat, 0.47f),
            outlineVariant = Color.hsl(hue, neutralSat, 0.78f)
        )
    }
}

private fun accessibleOnColor(
    container: Color,
    hue: Float,
    saturation: Float,
    darkPreferred: Boolean
): Color {
    return if (container.luminance() > 0.42f || darkPreferred) {
        Color.hsl(hue, (saturation * 0.8f).coerceAtMost(0.75f), 0.13f)
    } else {
        Color.White
    }
}
