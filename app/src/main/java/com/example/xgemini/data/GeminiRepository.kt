package com.example.xgemini.data

import com.example.xgemini.model.Post

sealed class GeminiResult {
    data class Success(
        val text: String,
        val interactionId: String?,
        val isDemoMode: Boolean
    ) : GeminiResult()

    data class Error(
        val message: String
    ) : GeminiResult()
}

sealed class GeminiVerificationResult {
    data class Success(val model: String) : GeminiVerificationResult()
    data class Error(val message: String) : GeminiVerificationResult()
}

interface GeminiRepository {
    suspend fun askGemini(
        question: String,
        postContext: Post? = null,
        previousInteractionId: String? = null
    ): GeminiResult

    suspend fun verifyApiKey(apiKey: String): GeminiVerificationResult

    fun hasLiveApiKey(): Boolean
}
