package com.example.xgemini.model

enum class MessageRole {
    USER,
    GEMINI,
    ERROR
}

data class GeminiMessage(
    val id: String,
    val role: MessageRole,
    val text: String,
    val timestamp: String,
    val attachedPost: Post? = null,
    val isDemoMode: Boolean = false
)
