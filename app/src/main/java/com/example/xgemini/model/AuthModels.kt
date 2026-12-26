package com.example.xgemini.model

import java.util.Locale

enum class XAuthMode {
    OAUTH,
    LOCAL
}

data class XAccountSession(
    val mode: XAuthMode,
    val displayName: String,
    val handle: String,
    val avatarInitials: String,
    val userId: String? = null,
    val isVerified: Boolean = false,
    val accessToken: String? = null,
    val refreshToken: String? = null
)

enum class GeminiAuthMode {
    NONE,
    LIVE,
    DEMO
}

data class PendingXOAuthRequest(
    val state: String,
    val codeVerifier: String,
    val clientId: String
)

fun computeAvatarInitials(displayName: String, handle: String): String {
    val words = displayName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    val raw = when {
        words.size >= 2 -> "${words[0].first()}${words[1].first()}"
        words.size == 1 -> words[0].take(2)
        else -> handle.trim().removePrefix("@").take(2)
    }
    return raw.ifBlank { "X" }.uppercase(Locale.ROOT)
}
