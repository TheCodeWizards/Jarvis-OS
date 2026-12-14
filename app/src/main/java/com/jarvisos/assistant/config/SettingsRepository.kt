package com.jarvisos.assistant.config

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class JarvisSettings(
    val apiKey: String,
    val modelName: String,
    val recognitionLocale: String,
    val ttsEnabled: Boolean,
    val overlayEnabled: Boolean,
    val wakeWordEnabled: Boolean
) {
    val hasValidApiKey: Boolean
        get() = apiKey.isNotBlank() &&
            apiKey != Secrets.PLACEHOLDER_API_KEY &&
            !apiKey.startsWith("PASTE_YOUR")
}

class SettingsRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<JarvisSettings> = _settings.asStateFlow()

    private fun loadSettings(): JarvisSettings {
        val savedKey = prefs.getString(KEY_API_KEY, null)?.trim()
        val effectiveKey = when {
            !savedKey.isNullOrBlank() -> savedKey
            Secrets.buildTimeGeminiKey.isNotBlank() -> Secrets.buildTimeGeminiKey
            else -> Secrets.PLACEHOLDER_API_KEY
        }
        return JarvisSettings(
            apiKey = effectiveKey,
            modelName = prefs.getString(KEY_MODEL_NAME, Secrets.DEFAULT_GEMINI_MODEL)
                ?: Secrets.DEFAULT_GEMINI_MODEL,
            recognitionLocale = prefs.getString(KEY_LOCALE, LOCALE_EN_IN) ?: LOCALE_EN_IN,
            ttsEnabled = prefs.getBoolean(KEY_TTS_ENABLED, true),
            overlayEnabled = prefs.getBoolean(KEY_OVERLAY_ENABLED, false),
            wakeWordEnabled = prefs.getBoolean(KEY_WAKE_WORD_ENABLED, true)
        )
    }

    fun updateApiKey(newKey: String) {
        val cleaned = newKey.trim()
        prefs.edit().putString(KEY_API_KEY, cleaned).apply()
        _settings.value = loadSettings()
    }

    fun updateModelName(modelName: String) {
        val cleaned = modelName.trim().ifBlank { Secrets.DEFAULT_GEMINI_MODEL }
        prefs.edit().putString(KEY_MODEL_NAME, cleaned).apply()
        _settings.value = loadSettings()
    }

    fun updateRecognitionLocale(locale: String) {
        prefs.edit().putString(KEY_LOCALE, locale).apply()
        _settings.value = loadSettings()
    }

    fun updateTtsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TTS_ENABLED, enabled).apply()
        _settings.value = loadSettings()
    }

    fun updateOverlayEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OVERLAY_ENABLED, enabled).apply()
        _settings.value = loadSettings()
    }

    fun updateWakeWordEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WAKE_WORD_ENABLED, enabled).apply()
        _settings.value = loadSettings()
    }

    companion object {
        private const val PREFS_NAME = "jarvis_os_prefs"
        private const val KEY_API_KEY = "gemini_api_key"
        private const val KEY_MODEL_NAME = "gemini_model"
        private const val KEY_LOCALE = "recognition_locale"
        private const val KEY_TTS_ENABLED = "tts_enabled"
        private const val KEY_OVERLAY_ENABLED = "overlay_enabled"
        private const val KEY_WAKE_WORD_ENABLED = "wake_word_enabled"

        const val LOCALE_EN_IN = "en-IN"
        const val LOCALE_HI_IN = "hi-IN"
        const val LOCALE_EN_US = "en-US"
    }
}
