package com.trademind.ai.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsRepositoryTest {

    @Test
    fun size_unknownValueFallsBackToMedium() {
        assertEquals("medium", SettingsRepository.normalizeSize(null))
        assertEquals("medium", SettingsRepository.normalizeSize("huge"))
        assertEquals("small", SettingsRepository.normalizeSize("small"))
        assertEquals("large", SettingsRepository.normalizeSize("large"))
    }

    @Test
    fun opacity_isClampedTo30to100() {
        assertEquals(30, SettingsRepository.normalizeOpacity(0))
        assertEquals(100, SettingsRepository.normalizeOpacity(500))
        assertEquals(70, SettingsRepository.normalizeOpacity(70))
    }

    @Test
    fun position_unknownValueFallsBackToMiddleRight() {
        assertEquals("middle_right", SettingsRepository.normalizePosition("center"))
        assertEquals("top_left", SettingsRepository.normalizePosition("top_left"))
    }

    @Test
    fun sizeToDp_mapsEachSize() {
        assertEquals(48, SettingsRepository.sizeToDp("small"))
        assertEquals(60, SettingsRepository.sizeToDp("medium"))
        assertEquals(72, SettingsRepository.sizeToDp("large"))
    }
}

class SettingsRepositoryAiTest {

    @Test
    fun model_fallsBackToDefaultForUnsafeText() {
        assertEquals(SettingsRepository.DEFAULT_GEMINI_MODEL, SettingsRepository.normalizeModel(null))
        assertEquals(SettingsRepository.DEFAULT_GEMINI_MODEL, SettingsRepository.normalizeModel("bad model/../x"))
        assertEquals("gemini-3.5-flash", SettingsRepository.normalizeModel(" gemini-3.5-flash "))
    }

    @Test
    fun aiMode_defaultsToAuto() {
        assertEquals("auto", SettingsRepository.normalizeAiMode(null))
        assertEquals("offline", SettingsRepository.normalizeAiMode("offline"))
        assertEquals("auto", SettingsRepository.normalizeAiMode("whatever"))
    }

    @Test
    fun key_validation() {
        assertEquals("AIzaSyA-bc_123", SettingsRepository.normalizeKey("  AIzaSyA-bc_123 "))
        assertEquals("", SettingsRepository.normalizeKey(""))
        assertEquals(null, SettingsRepository.normalizeKey("key with spaces"))
        assertEquals(null, SettingsRepository.normalizeKey("key\nnewline"))
    }
}
