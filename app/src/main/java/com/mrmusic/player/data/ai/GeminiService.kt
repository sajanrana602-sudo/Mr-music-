package com.mrmusic.player.data.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Thin wrapper around Firebase AI (Gemini). Fails gracefully when Gemini is unavailable. */
object GeminiService {
    private fun model() = Firebase.ai(backend = GenerativeBackend.googleAI())
        .generativeModel(modelName = "gemini-2.0-flash")

    suspend fun text(prompt: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            model().generateContent(prompt).text?.trim()?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }
}
