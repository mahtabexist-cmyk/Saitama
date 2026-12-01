package com.example.ai

/**
 * Centralized Gemini model and endpoint configuration.
 * All AI paths (Firebase AI Logic + direct Google AI Studio REST API) read from here
 * so model upgrades only require changing a single file.
 */
object GeminiModelConfig {
    const val PRIMARY_TEXT_MODEL = "gemini-3.8-flash"
    const val FALLBACK_TEXT_MODEL = "gemini-3.5-flash-lite"

    val DIRECT_MODEL_PRIORITY = listOf(
        PRIMARY_TEXT_MODEL,
        FALLBACK_TEXT_MODEL
    )

    const val DIRECT_API_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
    const val MODELS_LIST_URL = "https://generativelanguage.googleapis.com/v1beta/models"

    const val PRIMARY_TIMEOUT_MS = 45_000L
    const val FALLBACK_TIMEOUT_MS = 25_000L
    const val VERIFY_TIMEOUT_MS = 12_000L
}
