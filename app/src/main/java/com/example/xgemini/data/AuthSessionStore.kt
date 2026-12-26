package com.example.xgemini.data

import android.content.Context
import com.example.xgemini.BuildConfig
import com.example.xgemini.model.GeminiAuthMode
import com.example.xgemini.model.PendingXOAuthRequest
import com.example.xgemini.model.XAccountSession

interface AuthSessionProvider {
    fun getXSession(): XAccountSession?
    fun saveXSession(session: XAccountSession)
    fun clearXSession()

    fun getSavedXClientId(): String
    fun saveXClientId(clientId: String)

    fun getSavedXClientSecret(): String
    fun saveXClientSecret(clientSecret: String)

    fun savePendingXOAuth(request: PendingXOAuthRequest)
    fun getPendingXOAuth(): PendingXOAuthRequest?
    fun clearPendingXOAuth()

    fun getGeminiAuthMode(): GeminiAuthMode
    fun saveGeminiAuthMode(mode: GeminiAuthMode)
}

class SharedPreferencesAuthSessionStore(context: Context) : AuthSessionProvider {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun getXSession(): XAccountSession? {
        val userId = prefs.getString(KEY_X_USER_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        val accessToken = prefs.getString(KEY_X_ACCESS_TOKEN, null)?.takeIf { it.isNotBlank() } ?: return null
        val displayName = prefs.getString(KEY_X_DISPLAY_NAME, null)?.takeIf { it.isNotBlank() } ?: return null
        val handle = prefs.getString(KEY_X_HANDLE, null)?.takeIf { it.isNotBlank() } ?: return null
        val initials = prefs.getString(KEY_X_INITIALS, null)?.takeIf { it.isNotBlank() } ?: "X"

        return XAccountSession(
            userId = userId,
            displayName = displayName,
            handle = handle,
            avatarInitials = initials,
            isVerified = prefs.getBoolean(KEY_X_VERIFIED, false),
            accessToken = accessToken,
            refreshToken = prefs.getString(KEY_X_REFRESH_TOKEN, null)?.takeIf { it.isNotBlank() }
        )
    }

    override fun saveXSession(session: XAccountSession) {
        prefs.edit()
            .putString(KEY_X_USER_ID, session.userId)
            .putString(KEY_X_DISPLAY_NAME, session.displayName)
            .putString(KEY_X_HANDLE, session.handle)
            .putString(KEY_X_INITIALS, session.avatarInitials)
            .putBoolean(KEY_X_VERIFIED, session.isVerified)
            .putString(KEY_X_ACCESS_TOKEN, session.accessToken)
            .putString(KEY_X_REFRESH_TOKEN, session.refreshToken)
            .apply()
    }

    override fun clearXSession() {
        prefs.edit()
            .remove("x_auth_mode") // clean legacy v1.1.0 key if present
            .remove(KEY_X_USER_ID)
            .remove(KEY_X_DISPLAY_NAME)
            .remove(KEY_X_HANDLE)
            .remove(KEY_X_INITIALS)
            .remove(KEY_X_VERIFIED)
            .remove(KEY_X_ACCESS_TOKEN)
            .remove(KEY_X_REFRESH_TOKEN)
            .apply()
    }

    override fun getSavedXClientId(): String {
        val stored = prefs.getString(KEY_X_CLIENT_ID, null)?.trim()
        if (!stored.isNullOrEmpty()) {
            return stored
        }
        return BuildConfig.X_CLIENT_ID.trim()
    }

    override fun saveXClientId(clientId: String) {
        val trimmed = clientId.trim()
        if (trimmed.isEmpty()) {
            prefs.edit().remove(KEY_X_CLIENT_ID).apply()
        } else {
            prefs.edit().putString(KEY_X_CLIENT_ID, trimmed).apply()
        }
    }

    override fun getSavedXClientSecret(): String {
        val stored = prefs.getString(KEY_X_CLIENT_SECRET, null)?.trim()
        if (!stored.isNullOrEmpty()) {
            return stored
        }
        return BuildConfig.X_CLIENT_SECRET.trim()
    }

    override fun saveXClientSecret(clientSecret: String) {
        val trimmed = clientSecret.trim()
        if (trimmed.isEmpty()) {
            prefs.edit().remove(KEY_X_CLIENT_SECRET).apply()
        } else {
            prefs.edit().putString(KEY_X_CLIENT_SECRET, trimmed).apply()
        }
    }

    override fun savePendingXOAuth(request: PendingXOAuthRequest) {
        prefs.edit()
            .putString(KEY_PENDING_STATE, request.state)
            .putString(KEY_PENDING_VERIFIER, request.codeVerifier)
            .putString(KEY_PENDING_CLIENT_ID, request.clientId)
            .putString(KEY_PENDING_CLIENT_SECRET, request.clientSecret)
            .apply()
    }

    override fun getPendingXOAuth(): PendingXOAuthRequest? {
        val state = prefs.getString(KEY_PENDING_STATE, null)?.takeIf { it.isNotBlank() } ?: return null
        val verifier = prefs.getString(KEY_PENDING_VERIFIER, null)?.takeIf { it.isNotBlank() } ?: return null
        val clientId = prefs.getString(KEY_PENDING_CLIENT_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        val clientSecret = prefs.getString(KEY_PENDING_CLIENT_SECRET, "").orEmpty()
        return PendingXOAuthRequest(
            state = state,
            codeVerifier = verifier,
            clientId = clientId,
            clientSecret = clientSecret
        )
    }

    override fun clearPendingXOAuth() {
        prefs.edit()
            .remove(KEY_PENDING_STATE)
            .remove(KEY_PENDING_VERIFIER)
            .remove(KEY_PENDING_CLIENT_ID)
            .remove(KEY_PENDING_CLIENT_SECRET)
            .apply()
    }

    override fun getGeminiAuthMode(): GeminiAuthMode {
        val stored = prefs.getString(KEY_GEMINI_AUTH_MODE, null)
        return if (stored == GeminiAuthMode.LIVE.name) {
            GeminiAuthMode.LIVE
        } else {
            GeminiAuthMode.NONE
        }
    }

    override fun saveGeminiAuthMode(mode: GeminiAuthMode) {
        prefs.edit().putString(KEY_GEMINI_AUTH_MODE, mode.name).apply()
    }

    companion object {
        private const val PREFS_NAME = "xgemini_auth_prefs"
        private const val KEY_X_DISPLAY_NAME = "x_display_name"
        private const val KEY_X_HANDLE = "x_handle"
        private const val KEY_X_INITIALS = "x_avatar_initials"
        private const val KEY_X_USER_ID = "x_user_id"
        private const val KEY_X_VERIFIED = "x_verified"
        private const val KEY_X_ACCESS_TOKEN = "x_access_token"
        private const val KEY_X_REFRESH_TOKEN = "x_refresh_token"
        private const val KEY_X_CLIENT_ID = "x_client_id"
        private const val KEY_X_CLIENT_SECRET = "x_client_secret"
        private const val KEY_PENDING_STATE = "pending_oauth_state"
        private const val KEY_PENDING_VERIFIER = "pending_oauth_verifier"
        private const val KEY_PENDING_CLIENT_ID = "pending_oauth_client_id"
        private const val KEY_PENDING_CLIENT_SECRET = "pending_oauth_client_secret"
        private const val KEY_GEMINI_AUTH_MODE = "gemini_auth_mode"
    }
}
