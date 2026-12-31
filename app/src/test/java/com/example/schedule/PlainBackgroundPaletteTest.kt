package com.example.schedule

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlainBackgroundPaletteTest {

    @Test
    fun darkNeutralSolidBackgroundProducesFourReadablePresets() {
        val bg = Color(0xFF0E0F14)
        val presets = WallpaperPaletteExtractor.buildPresetsForPlainBackground(
            backgroundColor = bg,
            currentAccent = Color(0xFF2997FF),
            isDarkTheme = true,
            bgMode = "Solid"
        )
        assertEquals(4, presets.size)
        presets.forEach { p ->
            assertTrue("Expected dark theme recommendation for dark bg", p.recommendedDarkTheme)
            assertEquals(bg, p.backgroundColor)
            assertTrue(
                "Primary accent contrast too low for ${p.name}",
                WallpaperPaletteExtractor.wcagContrastRatio(p.accentColor, bg) >= 4.5f
            )
            assertTrue(
                "Button text contrast too low for ${p.name}",
                WallpaperPaletteExtractor.wcagContrastRatio(p.buttonTextColor, p.buttonBgColor) >= 4.5f
            )
            assertTrue(
                "Input text contrast too low for ${p.name}",
                WallpaperPaletteExtractor.wcagContrastRatio(p.inputTextColor, p.inputBgColor) >= 4.5f
            )
        }
    }

    @Test
    fun lightChromaticSolidBackgroundProducesFourReadablePresets() {
        val bg = Color(0xFFF2E8D5) // warm cream
        val presets = WallpaperPaletteExtractor.buildPresetsForPlainBackground(
            backgroundColor = bg,
            currentAccent = Color(0xFF2997FF),
            isDarkTheme = false,
            bgMode = "Solid"
        )
        assertEquals(4, presets.size)
        presets.forEach { p ->
            assertFalse("Expected light theme recommendation for light bg", p.recommendedDarkTheme)
            assertEquals(bg, p.backgroundColor)
            assertTrue(
                "Primary accent contrast too low for ${p.name}",
                WallpaperPaletteExtractor.wcagContrastRatio(p.accentColor, bg) >= 4.5f
            )
            assertTrue(
                "Button text contrast too low for ${p.name}",
                WallpaperPaletteExtractor.wcagContrastRatio(p.buttonTextColor, p.buttonBgColor) >= 4.5f
            )
        }
    }

    @Test
    fun darkChromaticSolidBackgroundPreservesBackgroundAndProducesDistinctPresets() {
        val bg = Color(0xFF10223A) // deep navy
        val presets = WallpaperPaletteExtractor.buildPresetsForPlainBackground(
            backgroundColor = bg,
            currentAccent = Color(0xFF5AC8FA),
            isDarkTheme = true,
            bgMode = "Solid"
        )
        assertEquals(4, presets.size)
        assertEquals(4, presets.map { it.id }.toSet().size)
        presets.forEach { p ->
            assertTrue(p.recommendedDarkTheme)
            assertEquals(bg, p.backgroundColor)
            assertTrue(WallpaperPaletteExtractor.wcagContrastRatio(p.accentColor, bg) >= 4.5f)
        }
    }
}
