package com.example.xgemini.data

import com.example.xgemini.model.HomeFeedTab
import com.example.xgemini.model.Post
import com.example.xgemini.model.XAccountSession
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
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.Base64

data class XApiError(
    val statusCode: Int?,
    val message: String,
    val isUnauthorized: Boolean = false
)

sealed class XTokenRefreshResult {
    data class Success(val accessToken: String, val refreshToken: String?) : XTokenRefreshResult()
    data class Error(val error: XApiError) : XTokenRefreshResult()
}

sealed class XProfileResult {
    data class Success(val session: XAccountSession) : XProfileResult()
    data class Error(val message: String) : XProfileResult()
}

sealed class XTimelinePageResult {
    data class Success(val posts: List<Post>, val nextToken: String?) : XTimelinePageResult()
    data class Error(val error: XApiError) : XTimelinePageResult()
}

sealed class XCreatePostResult {
    data class Success(val post: Post) : XCreatePostResult()
    data class Error(val error: XApiError) : XCreatePostResult()
}

sealed class XActionResult {
    data object Success : XActionResult()
    data class Error(val error: XApiError) : XActionResult()
}

interface XAuthRepository {
    suspend fun exchangeCodeAndFetchProfile(
        clientId: String,
        clientSecret: String,
        code: String,
        codeVerifier: String
    ): XProfileResult

    suspend fun refreshAccessToken(
        clientId: String,
        clientSecret: String,
        refreshToken: String
    ): XTokenRefreshResult

    suspend fun fetchTimeline(
        tab: HomeFeedTab,
        userId: String,
        accessToken: String,
        paginationToken: String? = null
    ): XTimelinePageResult

    suspend fun createPost(
        text: String,
        session: XAccountSession
    ): XCreatePostResult

    suspend fun setRepost(
        userId: String,
        tweetId: String,
        repost: Boolean,
        accessToken: String
    ): XActionResult

    suspend fun setBookmark(
        userId: String,
        tweetId: String,
        bookmark: Boolean,
        accessToken: String
    ): XActionResult
}

class XOAuthClient : XAuthRepository {

    override suspend fun exchangeCodeAndFetchProfile(
        clientId: String,
        clientSecret: String,
        code: String,
        codeVerifier: String
    ): XProfileResult = withContext(Dispatchers.IO) {
        val isConfidential = clientSecret.isNotBlank()
        val tokenBody = buildTokenFormBody(
            clientId = clientId,
            code = code,
            codeVerifier = codeVerifier,
            includeClientId = !isConfidential,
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
                if (isConfidential) {
                    setRequestProperty("Authorization", buildBasicAuthHeader(clientId.trim(), clientSecret.trim()))
                }
            }
            tokenConn.outputStream.use { out ->
                out.write(tokenBody.toByteArray(Charsets.UTF_8))
                out.flush()
            }

            val status = tokenConn.responseCode
            val raw = readResponseBody(tokenConn, status)

            if (status !in 200..299) {
                return@withContext XProfileResult.Error(
                    extractXApiErrorMessage(status, raw)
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
            val raw = readResponseBody(meConn, status)

            if (status !in 200..299) {
                return@withContext XProfileResult.Error(extractXApiErrorMessage(status, raw))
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

    override suspend fun refreshAccessToken(
        clientId: String,
        clientSecret: String,
        refreshToken: String
    ): XTokenRefreshResult = withContext(Dispatchers.IO) {
        val isConfidential = clientSecret.isNotBlank()
        val formBody = buildRefreshFormBody(
            clientId = clientId,
            refreshToken = refreshToken,
            includeClientId = !isConfidential
        )

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(XOAuthPkce.TOKEN_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                if (isConfidential) {
                    setRequestProperty("Authorization", buildBasicAuthHeader(clientId.trim(), clientSecret.trim()))
                }
            }
            conn.outputStream.use { out ->
                out.write(formBody.toByteArray(Charsets.UTF_8))
                out.flush()
            }

            val status = conn.responseCode
            val raw = readResponseBody(conn, status)
            if (status !in 200..299) {
                return@withContext XTokenRefreshResult.Error(
                    XApiError(
                        statusCode = status,
                        message = extractXApiErrorMessage(status, raw),
                        isUnauthorized = status == 401
                    )
                )
            }

            val parsed = parseTokenResponse(raw)
                ?: return@withContext XTokenRefreshResult.Error(
                    XApiError(statusCode = status, message = "X token yenileme yanıtı okunamadı.")
                )
            XTokenRefreshResult.Success(accessToken = parsed.first, refreshToken = parsed.second)
        } catch (e: Exception) {
            XTokenRefreshResult.Error(mapNetworkError(e))
        } finally {
            conn?.disconnect()
        }
    }

    override suspend fun fetchTimeline(
        tab: HomeFeedTab,
        userId: String,
        accessToken: String,
        paginationToken: String?
    ): XTimelinePageResult = withContext(Dispatchers.IO) {
        val url = buildTimelineUrl(tab, userId, paginationToken)
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Authorization", "Bearer $accessToken")
            }

            val status = conn.responseCode
            val raw = readResponseBody(conn, status)
            if (status in 200..299) {
                val (posts, nextToken) = parseTimelinePage(
                    responseBody = raw,
                    markBookmarked = tab == HomeFeedTab.BOOKMARKS
                )
                XTimelinePageResult.Success(posts = posts, nextToken = nextToken)
            } else {
                XTimelinePageResult.Error(
                    XApiError(
                        statusCode = status,
                        message = extractXApiErrorMessage(status, raw),
                        isUnauthorized = status == 401
                    )
                )
            }
        } catch (e: Exception) {
            XTimelinePageResult.Error(mapNetworkError(e))
        } finally {
            conn?.disconnect()
        }
    }

    override suspend fun createPost(
        text: String,
        session: XAccountSession
    ): XCreatePostResult = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("text", text).toString()
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(TWEETS_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doOutput = true
                setRequestProperty("Authorization", "Bearer ${session.accessToken}")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            conn.outputStream.use { out ->
                out.write(payload.toByteArray(Charsets.UTF_8))
                out.flush()
            }

            val status = conn.responseCode
            val raw = readResponseBody(conn, status)
            if (status in 200..299) {
                val createdId = parseCreatedTweetId(raw)
                    ?: return@withContext XCreatePostResult.Error(
                        XApiError(statusCode = status, message = "Gönderi ID'si yanıtta bulunamadı.")
                    )
                val post = Post(
                    id = createdId,
                    authorName = session.displayName,
                    authorHandle = session.handle,
                    avatarInitials = session.avatarInitials,
                    avatarColorHex = 0xFF1D9BF0L,
                    isVerified = session.isVerified,
                    timeAgo = "Şimdi",
                    content = text,
                    replyCount = 0,
                    repostCount = 0,
                    likeCount = 0,
                    viewCount = 0
                )
                XCreatePostResult.Success(post)
            } else {
                XCreatePostResult.Error(
                    XApiError(
                        statusCode = status,
                        message = extractXApiErrorMessage(status, raw),
                        isUnauthorized = status == 401
                    )
                )
            }
        } catch (e: Exception) {
            XCreatePostResult.Error(mapNetworkError(e))
        } finally {
            conn?.disconnect()
        }
    }

    override suspend fun setRepost(
        userId: String,
        tweetId: String,
        repost: Boolean,
        accessToken: String
    ): XActionResult = withContext(Dispatchers.IO) {
        if (repost) {
            executeJsonPostAction(
                url = "https://api.x.com/2/users/$userId/retweets",
                jsonBody = JSONObject().put("tweet_id", tweetId).toString(),
                accessToken = accessToken
            )
        } else {
            executeDeleteAction(
                url = "https://api.x.com/2/users/$userId/retweets/$tweetId",
                accessToken = accessToken
            )
        }
    }

    override suspend fun setBookmark(
        userId: String,
        tweetId: String,
        bookmark: Boolean,
        accessToken: String
    ): XActionResult = withContext(Dispatchers.IO) {
        if (bookmark) {
            executeJsonPostAction(
                url = "https://api.x.com/2/users/$userId/bookmarks",
                jsonBody = JSONObject().put("tweet_id", tweetId).toString(),
                accessToken = accessToken
            )
        } else {
            executeDeleteAction(
                url = "https://api.x.com/2/users/$userId/bookmarks/$tweetId",
                accessToken = accessToken
            )
        }
    }

    private fun executeJsonPostAction(
        url: String,
        jsonBody: String,
        accessToken: String
    ): XActionResult {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doOutput = true
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            conn.outputStream.use { out ->
                out.write(jsonBody.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            val status = conn.responseCode
            val raw = readResponseBody(conn, status)
            if (status in 200..299) {
                XActionResult.Success
            } else {
                XActionResult.Error(
                    XApiError(
                        statusCode = status,
                        message = extractXApiErrorMessage(status, raw),
                        isUnauthorized = status == 401
                    )
                )
            }
        } catch (e: Exception) {
            XActionResult.Error(mapNetworkError(e))
        } finally {
            conn?.disconnect()
        }
    }

    private fun executeDeleteAction(url: String, accessToken: String): XActionResult {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            val status = conn.responseCode
            val raw = readResponseBody(conn, status)
            if (status in 200..299) {
                XActionResult.Success
            } else {
                XActionResult.Error(
                    XApiError(
                        statusCode = status,
                        message = extractXApiErrorMessage(status, raw),
                        isUnauthorized = status == 401
                    )
                )
            }
        } catch (e: Exception) {
            XActionResult.Error(mapNetworkError(e))
        } finally {
            conn?.disconnect()
        }
    }

    private fun readResponseBody(conn: HttpURLConnection, status: Int): String {
        val stream = if (status in 200..299) conn.inputStream else conn.errorStream
        return stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
    }

    private fun mapNetworkError(e: Exception): XApiError = when (e) {
        is SocketTimeoutException -> XApiError(null, "X API isteği zaman aşımına uğradı.")
        is UnknownHostException -> XApiError(null, "X API sunucusuna ulaşılamadı. İnternet bağlantınızı kontrol edin.")
        is IOException -> XApiError(null, "Ağ hatası: ${e.localizedMessage ?: "Bağlantı kurulamadı"}")
        else -> XApiError(null, "Beklenmeyen hata: ${e.localizedMessage ?: "Hata"}")
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 25_000
        private const val USERS_ME_ENDPOINT =
            "https://api.x.com/2/users/me?user.fields=name,username,verified"
        private const val TWEETS_ENDPOINT = "https://api.x.com/2/tweets"

        private val istanbulZone = ZoneId.of("Europe/Istanbul")
        private val turkishMonths = arrayOf(
            "Oca", "Şub", "Mar", "Nis", "May", "Haz",
            "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara"
        )

        private val avatarPalette = listOf(
            0xFF1D9BF0L,
            0xFF9B72CBL,
            0xFF00BA7CL,
            0xFF4285F4L,
            0xFFD96570L,
            0xFFFF7A00L
        )

        internal fun buildBasicAuthHeader(clientId: String, clientSecret: String): String {
            val encoded = Base64.getEncoder()
                .encodeToString("$clientId:$clientSecret".toByteArray(Charsets.UTF_8))
            return "Basic $encoded"
        }

        internal fun buildTokenFormBody(
            clientId: String,
            code: String,
            codeVerifier: String,
            includeClientId: Boolean = true,
            redirectUri: String = XOAuthPkce.REDIRECT_URI
        ): String {
            fun enc(v: String) = URLEncoder.encode(v, Charsets.UTF_8.name())
            val fields = mutableListOf(
                "code" to code,
                "grant_type" to "authorization_code",
                "redirect_uri" to redirectUri,
                "code_verifier" to codeVerifier
            )
            if (includeClientId) {
                fields.add("client_id" to clientId.trim())
            }
            return fields.joinToString("&") { (k, v) -> "${enc(k)}=${enc(v)}" }
        }

        internal fun buildRefreshFormBody(
            clientId: String,
            refreshToken: String,
            includeClientId: Boolean = true
        ): String {
            fun enc(v: String) = URLEncoder.encode(v, Charsets.UTF_8.name())
            val fields = mutableListOf(
                "grant_type" to "refresh_token",
                "refresh_token" to refreshToken
            )
            if (includeClientId) {
                fields.add("client_id" to clientId.trim())
            }
            return fields.joinToString("&") { (k, v) -> "${enc(k)}=${enc(v)}" }
        }

        internal fun buildTimelineUrl(
            tab: HomeFeedTab,
            userId: String,
            paginationToken: String? = null
        ): String {
            val path = when (tab) {
                HomeFeedTab.HOME_TIMELINE -> "timelines/reverse_chronological"
                HomeFeedTab.MY_POSTS -> "tweets"
                HomeFeedTab.BOOKMARKS -> "bookmarks"
            }
            val base = "https://api.x.com/2/users/$userId/$path" +
                "?max_results=20" +
                "&tweet.fields=created_at,public_metrics,author_id" +
                "&expansions=author_id" +
                "&user.fields=name,username,verified"
            return if (!paginationToken.isNullOrBlank()) {
                val enc = URLEncoder.encode(paginationToken, Charsets.UTF_8.name())
                "$base&pagination_token=$enc"
            } else {
                base
            }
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
            val id = data.optString("id", "").takeIf { it.isNotBlank() } ?: return null
            val username = data.optString("username", "").takeIf { it.isNotBlank() } ?: return null
            val name = data.optString("name", username).ifBlank { username }
            val verified = data.optBoolean("verified", false)
            val handle = "@${username.removePrefix("@")}"

            return XAccountSession(
                userId = id,
                displayName = name,
                handle = handle,
                avatarInitials = computeAvatarInitials(name, handle),
                isVerified = verified,
                accessToken = accessToken,
                refreshToken = refreshToken
            )
        }

        internal fun parseTimelinePage(
            responseBody: String,
            markBookmarked: Boolean = false,
            nowEpochMillis: Long = System.currentTimeMillis()
        ): Pair<List<Post>, String?> {
            if (responseBody.isBlank()) return emptyList<Post>() to null
            val root = runCatching { JSONObject(responseBody) }.getOrNull()
                ?: return emptyList<Post>() to null
            val data = root.optJSONArray("data") ?: return emptyList<Post>() to null
            val nextToken = root.optJSONObject("meta")
                ?.optString("next_token", "")
                ?.takeIf { it.isNotBlank() }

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
                val id = tweet.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                val text = tweet.optString("text", "")
                if (text.isBlank()) continue

                val authorId = tweet.optString("author_id", "")
                val (authorName, authorHandle, verified) = usersById[authorId]
                    ?: Triple("X Kullanıcısı", "@x", false)
                val metrics = tweet.optJSONObject("public_metrics")
                val color = avatarPalette[i % avatarPalette.size]

                posts.add(
                    Post(
                        id = id,
                        authorName = authorName,
                        authorHandle = authorHandle,
                        avatarInitials = computeAvatarInitials(authorName, authorHandle),
                        avatarColorHex = color,
                        isVerified = verified,
                        timeAgo = formatRelativeTime(tweet.optString("created_at", ""), nowEpochMillis),
                        content = text,
                        replyCount = metrics?.optInt("reply_count", 0) ?: 0,
                        repostCount = metrics?.optInt("retweet_count", 0) ?: 0,
                        likeCount = metrics?.optInt("like_count", 0) ?: 0,
                        viewCount = metrics?.optInt("impression_count", 0) ?: 0,
                        isBookmarked = markBookmarked
                    )
                )
            }
            return posts to nextToken
        }

        internal fun parseCreatedTweetId(responseBody: String): String? {
            if (responseBody.isBlank()) return null
            val root = runCatching { JSONObject(responseBody) }.getOrNull() ?: return null
            return root.optJSONObject("data")
                ?.optString("id", "")
                ?.takeIf { it.isNotBlank() }
        }

        internal fun extractXApiErrorMessage(statusCode: Int, responseBody: String): String {
            val detail = runCatching {
                val obj = JSONObject(responseBody)
                when {
                    obj.optString("detail").isNotBlank() -> obj.optString("detail")
                    obj.optString("error_description").isNotBlank() -> obj.optString("error_description")
                    obj.optString("title").isNotBlank() -> obj.optString("title")
                    obj.optJSONArray("errors")?.optJSONObject(0)?.optString("message")?.isNotBlank() == true ->
                        obj.getJSONArray("errors").getJSONObject(0).getString("message")
                    else -> ""
                }
            }.getOrDefault("")

            val hint = when (statusCode) {
                401 -> "Oturum süresi doldu veya Client ID/Secret hatalı."
                402 -> "X API kredisi veya pay-per-use paket gerekli (console.x.com)."
                403 -> "Uygulama izinleri (scope) veya X API paket erişimi yetersiz."
                429 -> "X API istek sınırı aşıldı. Birkaç dakika sonra tekrar deneyin."
                else -> "X API isteği başarısız oldu."
            }

            return if (detail.isNotBlank()) {
                "$hint ($statusCode: $detail)"
            } else {
                "$hint ($statusCode)"
            }
        }

        internal fun formatRelativeTime(iso: String, nowEpochMillis: Long): String {
            if (iso.isBlank()) return ""
            return runCatching {
                val created = Instant.parse(iso)
                val now = Instant.ofEpochMilli(nowEpochMillis)
                val duration = Duration.between(created, now)
                val seconds = duration.seconds
                when {
                    seconds < 60 -> "Şimdi"
                    seconds < 3600 -> "${seconds / 60}d"
                    seconds < 86400 -> "${seconds / 3600}s"
                    seconds < 7 * 86400 -> "${seconds / 86400}g"
                    else -> {
                        val date = created.atZone(istanbulZone).toLocalDate()
                        "${date.dayOfMonth} ${turkishMonths[date.monthValue - 1]}"
                    }
                }
            }.getOrDefault(if (iso.length >= 10) iso.substring(5, 10) else "")
        }
    }
}
