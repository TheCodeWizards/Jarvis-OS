package com.jarvisos.assistant.config

import com.jarvisos.assistant.BuildConfig

/**
 * Central configuration constants and placeholders for Jarvis-OS.
 *
 * You can configure your free Google AI Studio Gemini API key in either:
 * 1) `local.properties` -> GEMINI_API_KEY=AIza...
 * 2) Directly inside the in-app Settings screen (no rebuild required).
 */
object Secrets {
    const val PLACEHOLDER_API_KEY = "PASTE_YOUR_FREE_GEMINI_API_KEY_HERE"

    /**
     * Build-time key injected from local.properties (or placeholder if unset).
     */
    val buildTimeGeminiKey: String
        get() = BuildConfig.GEMINI_API_KEY

    const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/"
    const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
}
