package com.example.xgemini.data

import com.example.xgemini.model.Post
import com.example.xgemini.model.XAccountSession
import com.example.xgemini.model.XAuthMode
import com.example.xgemini.model.computeAvatarInitials
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException

sealed class XProfileResult {
    data class Success(val session: XAccountSession) : XProfileResult()
    data class Error(val message: String) : XProfileResult()
}

sealed class XTimelineResult {
    data class Success(val posts: List<Post>) : XTimelineResult()
    data class Unavailable(val reason: String) : XTimelineResult()
}

interface XAuthRepository {
    suspend fun exchangeCodeAndFetchProfile(
        clientId: String,
        code: String,
        codeVerifier: String
    ): XProfileResult

    suspend fun fetchHomeTimeline(
        userId: String,
        accessToken: String
    ): XTimelineResult
}

class XOAuthClient : XAuthRepository {

    override suspend fun exchangeCodeAndFetchProfile(
        clientId: String,
        code: String,
        codeVerifier: String
    ): XProfileResult = withContext(Dispatchers.IO) {
        val tokenBody = buildTokenFormBody(
            clientId = clientId,
            code = code,
            codeVerifier = codeVerifier,
            redirectUri = XOAuthPkce.REDIRECT_URI
        )

        var tokenConn: HttpURLConnection? = null
        val (accessToken, refreshToken) = try {
            tokenConn = (URL(XOAuthPkce.TOKEN_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            }
            tokenConn.outputStream.use { out ->
                out.write(tokenBody.toByteArray(Charsets.UTF_8))
                out.flush()
            }

            val status = tokenConn.responseCode
            val raw = (if (status in 200..299) tokenConn.inputStream else tokenConn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (status !in 200..299) {
                return@withContext XProfileResult.Error(
                    "X token doğrulaması başarısız oldu ($status). Client ID ve Callback URL ayarlarını kontrol edin."
                )
            }
            parseTokenResponse(raw)
                ?: return@withContext XProfileResult.Error("X erişim anahtarı (access_token) yanıtta bulunamadı.")
        } catch (_: SocketTimeoutException) {
            return@withContext XProfileResult.Error("X sunucusuna bağlanırken zaman aşımı oluştu.")
        } catch (_: UnknownHostException) {
            return@withContext XProfileResult.Error("X sunucusuna ulaşılamadı. İnternet bağlantınızı kontrol edin.")
        } catch (e: IOException) {
            return@withContext XProfileResult.Error("X bağlantı hatası: ${e.localizedMessage ?: "Bilinmeyen hata"}")
        } finally {
            tokenConn?.disconnect()
        }

        var meConn: HttpURLConnection? = null
        try {
            meConn = (URL(USERS_ME_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            val status = meConn.responseCode
            val raw = (if (status in 200..299) meConn.inputStream else meConn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (status !in 200..299) {
                return@withContext XProfileResult.Error(
                    "X profil bilgileri alınamadı ($status). İzinleri (users.read) kontrol edin."
                )
            }

            val session = parseUserMeResponse(raw, accessToken, refreshToken)
                ?: return@withContext XProfileResult.Error("X profil yanıtı okunamadı.")

            XProfileResult.Success(session)
        } catch (_: SocketTimeoutException) {
            XProfileResult.Error("X profil isteği zaman aşımına uğradı.")
        } catch (_: UnknownHostException) {
            XProfileResult.Error("X API sunucusuna ulaşılamadı.")
        } catch (e: IOException) {
            XProfileResult.Error("X profil hatası: ${e.localizedMessage ?: "Bilinmeyen hata"}")
        } finally {
            meConn?.disconnect()
        }
    }

    override suspend fun fetchHomeTimeline(
        userId: String,
        accessToken: String
    ): XTimelineResult = withContext(Dispatchers.IO) {
        val url = "https://api.x.com/2/users/$userId/timelines/reverse_chronological" +
            "?max_results=20&tweet.fields=created_at,public_metrics" +
            "&expansions=author_id&user.fields=name,username,verified"

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Authorization", "Bearer $accessToken")
            }

            val status = conn.responseCode
            val raw = (if (status in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            when (status) {
                in 200..299 -> {
                    val posts = parseTimelineResponse(raw)
                    if (posts.isEmpty()) {
                        XTimelineResult.Unavailable(
                            "X ana akışı boş döndü; örnek gönderiler gösteriliyor."
                        )
                    } else {
                        XTimelineResult.Success(posts)
                    }
                }
                402, 403 -> XTimelineResult.Unavailable(
                    "X hesabınız bağlandı ancak canlı akış bu API paketinde kısıtlı ($status). Örnek gönderiler gösteriliyor."
                )
                else -> XTimelineResult.Unavailable(
                    "Canlı X akışı şu an alınamadı ($status). Örnek gönderiler gösteriliyor."
                )
            }
        } catch (_: Exception) {
            XTimelineResult.Unavailable(
                "Canlı X akışı alınamadı. Örnek gönderiler gösteriliyor."
            )
        } finally {
            conn?.disconnect()
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 25_000
        private const val USERS_ME_ENDPOINT =
            "https://api.x.com/2/users/me?user.fields=name,username,verified"

        private val avatarPalette = listOf(
            0xFF1D9BF0L,
            0xFF9B72CBL,
            0xFF00BA7CL,
            0xFF4285F4L,
            0xFFD96570L,
            0xFFFF7A00L
        )

        internal fun buildTokenFormBody(
            clientId: String,
            code: String,
            codeVerifier: String,
            redirectUri: String = XOAuthPkce.REDIRECT_URI
        ): String {
            fun enc(v: String) = URLEncoder.encode(v, Charsets.UTF_8.name())
            return listOf(
                "code" to code,
                "grant_type" to "authorization_code",
                "client_id" to clientId.trim(),
                "redirect_uri" to redirectUri,
                "code_verifier" to codeVerifier
            ).joinToString("&") { (k, v) -> "${enc(k)}=${enc(v)}" }
        }

        internal fun parseTokenResponse(responseBody: String): Pair<String, String?>? {
            if (responseBody.isBlank()) return null
            val obj = runCatching { JSONObject(responseBody) }.getOrNull() ?: return null
            val accessToken = obj.optString("access_token", "").takeIf { it.isNotBlank() } ?: return null
            val refreshToken = obj.optString("refresh_token", "").takeIf { it.isNotBlank() }
            return accessToken to refreshToken
        }

        internal fun parseUserMeResponse(
            responseBody: String,
            accessToken: String,
            refreshToken: String?
        ): XAccountSession? {
            if (responseBody.isBlank()) return null
            val root = runCatching { JSONObject(responseBody) }.getOrNull() ?: return null
            val data = root.optJSONObject("data") ?: return null
            val id = data.optString("id", "").takeIf { it.isNotBlank() }
            val username = data.optString("username", "").takeIf { it.isNotBlank() } ?: return null
            val name = data.optString("name", username).ifBlank { username }
            val verified = data.optBoolean("verified", false)
            val handle = "@${username.removePrefix("@")}"

            return XAccountSession(
                mode = XAuthMode.OAUTH,
                displayName = name,
                handle = handle,
                avatarInitials = computeAvatarInitials(name, handle),
                userId = id,
                isVerified = verified,
                accessToken = accessToken,
                refreshToken = refreshToken
            )
        }

        internal fun parseTimelineResponse(responseBody: String): List<Post> {
            if (responseBody.isBlank()) return emptyList()
            val root = runCatching { JSONObject(responseBody) }.getOrNull() ?: return emptyList()
            val data = root.optJSONArray("data") ?: return emptyList()

            val usersById = mutableMapOf<String, Triple<String, String, Boolean>>()
            val users = root.optJSONObject("includes")?.optJSONArray("users")
            if (users != null) {
                for (i in 0 until users.length()) {
                    val user = users.optJSONObject(i) ?: continue
                    val id = user.optString("id", "")
                    val username = user.optString("username", "x_user").ifBlank { "x_user" }
                    val name = user.optString("name", username).ifBlank { username }
                    val verified = user.optBoolean("verified", false)
                    if (id.isNotBlank()) {
                        usersById[id] = Triple(name, "@${username.removePrefix("@")}", verified)
                    }
                }
            }

            val posts = mutableListOf<Post>()
            for (i in 0 until data.length()) {
                val tweet = data.optJSONObject(i) ?: continue
                val id = tweet.optString("id", "x_$i")
                val text = tweet.optString("text", "")
                if (text.isBlank()) continue

                val authorId = tweet.optString("author_id", "")
                val (authorName, authorHandle, verified) = usersById[authorId]
                    ?: Triple("X Kullanıcısı", "@x", false)
                val metrics = tweet.optJSONObject("public_metrics")
                val color = avatarPalette[i % avatarPalette.size]

                posts.add(
                    Post(
                        id = "x_$id",
                        authorName = authorName,
                        authorHandle = authorHandle,
                        avatarInitials = computeAvatarInitials(authorName, authorHandle),
                        avatarColorHex = color,
                        isVerified = verified,
                        timeAgo = formatShortTimestamp(tweet.optString("created_at", "")),
                        content = text,
                        replyCount = metrics?.optInt("reply_count", 0) ?: 0,
                        repostCount = metrics?.optInt("retweet_count", 0) ?: 0,
                        likeCount = metrics?.optInt("like_count", 0) ?: 0,
                        viewCount = metrics?.optInt("impression_count", 0) ?: 0,
                        isFollowing = true,
                        topicTag = "X"
                    )
                )
            }
            return posts
        }

        private fun formatShortTimestamp(iso: String): String {
            return if (iso.length >= 10) iso.substring(5, 10) else "Yeni"
        }
    }
}
