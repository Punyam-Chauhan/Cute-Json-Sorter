package com.beautifuljsonsorter.ui.theme

import androidx.compose.ui.graphics.luminance
import com.beautifuljsonsorter.data.model.AccentColorPreset
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeColorSchemeTest {

    @Test
    fun generatesDistinctAccessibleLightAndDarkSchemesAcrossPresetsAndCustomHues() {
        val indigoLight = buildSeededColorScheme(AccentColorPreset.INDIGO, customHue = 228f, darkTheme = false)
        val emeraldLight = buildSeededColorScheme(AccentColorPreset.EMERALD, customHue = 174f, darkTheme = false)
        val roseDark = buildSeededColorScheme(AccentColorPreset.ROSE, customHue = 333f, darkTheme = true)

        assertNotEquals(indigoLight.primary, emeraldLight.primary)
        assertTrue(indigoLight.surfaceContainerLow.luminance() > 0.85f)
        assertTrue(roseDark.surfaceContainerLow.luminance() < 0.05f)

        // Ensure readable foreground/container luminance separation across every preset and tricky hues
        for (preset in AccentColorPreset.entries) {
            for (dark in listOf(false, true)) {
                val scheme = buildSeededColorScheme(preset, customHue = 55f, darkTheme = dark)
                assertTrue(
                    "Contrast too low on primary for ${preset.name} dark=$dark",
                    kotlin.math.abs(scheme.primary.luminance() - scheme.onPrimary.luminance()) > 0.25f
                )
                assertTrue(
                    "Contrast too low on primaryContainer for ${preset.name} dark=$dark",
                    kotlin.math.abs(scheme.primaryContainer.luminance() - scheme.onPrimaryContainer.luminance()) > 0.30f
                )
            }
        }
    }
}
