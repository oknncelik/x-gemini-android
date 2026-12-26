package com.example.xgemini.data

import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object XOAuthPkce {
    const val REDIRECT_URI = "xgemini://auth/x/callback"
    const val AUTHORIZE_ENDPOINT = "https://x.com/i/oauth2/authorize"
    const val TOKEN_ENDPOINT = "https://api.x.com/2/oauth2/token"
    const val SCOPES = "tweet.read tweet.write users.read bookmark.read bookmark.write offline.access"

    private val secureRandom = SecureRandom()

    fun generateCodeVerifier(): String {
        val bytes = ByteArray(48)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun generateCodeChallenge(codeVerifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(Charsets.US_ASCII))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    fun generateState(): String {
        val bytes = ByteArray(24)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun buildAuthorizationUrl(
        clientId: String,
        state: String,
        codeChallenge: String,
        redirectUri: String = REDIRECT_URI
    ): String {
        val params = listOf(
            "response_type" to "code",
            "client_id" to clientId.trim(),
            "redirect_uri" to redirectUri,
            "scope" to SCOPES,
            "state" to state,
            "code_challenge" to codeChallenge,
            "code_challenge_method" to "S256"
        )
        val query = params.joinToString("&") { (key, value) ->
            "${encodeQueryParam(key)}=${encodeQueryParam(value)}"
        }
        return "$AUTHORIZE_ENDPOINT?$query"
    }

    data class CallbackParams(
        val code: String?,
        val state: String?,
        val error: String?,
        val errorDescription: String?
    )

    fun parseCallbackQuery(rawQuery: String?): CallbackParams {
        if (rawQuery.isNullOrBlank()) {
            return CallbackParams(code = null, state = null, error = null, errorDescription = null)
        }

        val map = mutableMapOf<String, String>()
        rawQuery.removePrefix("?").split("&").forEach { pair ->
            if (pair.isBlank()) return@forEach
            val idx = pair.indexOf('=')
            val key = if (idx >= 0) pair.substring(0, idx) else pair
            val value = if (idx >= 0) pair.substring(idx + 1) else ""
            val decodedKey = decodeQueryParam(key)
            val decodedValue = decodeQueryParam(value)
            if (decodedKey.isNotBlank()) {
                map[decodedKey] = decodedValue
            }
        }

        return CallbackParams(
            code = map["code"]?.takeIf { it.isNotBlank() },
            state = map["state"]?.takeIf { it.isNotBlank() },
            error = map["error"]?.takeIf { it.isNotBlank() },
            errorDescription = map["error_description"]?.takeIf { it.isNotBlank() }
        )
    }

    private fun encodeQueryParam(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    private fun decodeQueryParam(value: String): String =
        URLDecoder.decode(value, Charsets.UTF_8.name())
}
