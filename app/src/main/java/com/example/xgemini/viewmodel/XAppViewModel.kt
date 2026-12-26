package com.example.xgemini.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.xgemini.data.ApiKeyProvider
import com.example.xgemini.data.AuthSessionProvider
import com.example.xgemini.data.GeminiRepository
import com.example.xgemini.data.GeminiResult
import com.example.xgemini.data.GeminiVerificationResult
import com.example.xgemini.data.XActionResult
import com.example.xgemini.data.XApiError
import com.example.xgemini.data.XAuthRepository
import com.example.xgemini.data.XCreatePostResult
import com.example.xgemini.data.XOAuthPkce
import com.example.xgemini.data.XProfileResult
import com.example.xgemini.data.XTimelinePageResult
import com.example.xgemini.data.XTokenRefreshResult
import com.example.xgemini.model.AppTab
import com.example.xgemini.model.GeminiAuthMode
import com.example.xgemini.model.GeminiMessage
import com.example.xgemini.model.HomeFeedTab
import com.example.xgemini.model.MessageRole
import com.example.xgemini.model.PendingXOAuthRequest
import com.example.xgemini.model.Post
import com.example.xgemini.model.XAccountSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

data class XAppUiState(
    val selectedTab: AppTab = AppTab.HOME,
    val selectedFeedTab: HomeFeedTab = HomeFeedTab.HOME_TIMELINE,
    val posts: List<Post> = emptyList(),
    val nextPaginationToken: String? = null,
    val isFeedLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val feedError: String? = null,
    val actionFeedback: String? = null,
    val isCreatingPost: Boolean = false,
    val isComposeDialogOpen: Boolean = false,
    val activePostForGemini: Post? = null,
    val postSheetMessages: List<GeminiMessage> = emptyList(),
    val postSheetInteractionId: String? = null,
    val isPostSheetLoading: Boolean = false,
    val geminiChatMessages: List<GeminiMessage> = emptyList(),
    val geminiChatInteractionId: String? = null,
    val isGeminiChatLoading: Boolean = false,
    val hasLiveApiKey: Boolean = false,
    val isApiKeyDialogOpen: Boolean = false,
    val xSession: XAccountSession? = null,
    val geminiAuthMode: GeminiAuthMode = GeminiAuthMode.NONE,
    val xClientId: String = "",
    val xClientSecret: String = "",
    val loginStep: Int = 0,
    val isXAuthLoading: Boolean = false,
    val xAuthError: String? = null,
    val isGeminiVerifying: Boolean = false,
    val geminiVerifyError: String? = null,
    val isAccountDialogOpen: Boolean = false,
    val pendingBrowserUrl: String? = null
) {
    val isXLoggedIn: Boolean
        get() = xSession != null

    val isGeminiConnected: Boolean
        get() = geminiAuthMode == GeminiAuthMode.LIVE && hasLiveApiKey

    val isStartupLoginRequired: Boolean
        get() = !isXLoggedIn || !isGeminiConnected
}

class XAppViewModel(
    private val repository: GeminiRepository,
    private val apiKeyProvider: ApiKeyProvider,
    private val authSessionProvider: AuthSessionProvider,
    private val xAuthRepository: XAuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<XAppUiState> = _uiState.asStateFlow()

    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private var postSheetSessionId: Long = 0L
    private var geminiChatSessionId: Long = 0L
    private var feedRequestSeq: Long = 0L

    init {
        if (!_uiState.value.isStartupLoginRequired) {
            loadFeed(reset = true)
        }
    }

    private fun buildInitialState(): XAppUiState {
        val savedSession = authSessionProvider.getXSession()
        val savedGeminiMode = authSessionProvider.getGeminiAuthMode()
        val hasKey = apiKeyProvider.hasApiKey()
        val effectiveGeminiMode = if (savedGeminiMode == GeminiAuthMode.LIVE && hasKey) {
            GeminiAuthMode.LIVE
        } else {
            GeminiAuthMode.NONE
        }
        val initialStep = if (savedSession != null && effectiveGeminiMode == GeminiAuthMode.NONE) {
            1
        } else {
            0
        }

        return XAppUiState(
            hasLiveApiKey = effectiveGeminiMode == GeminiAuthMode.LIVE,
            xSession = savedSession,
            geminiAuthMode = effectiveGeminiMode,
            xClientId = authSessionProvider.getSavedXClientId(),
            xClientSecret = authSessionProvider.getSavedXClientSecret(),
            loginStep = initialStep
        )
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectFeedTab(tab: HomeFeedTab) {
        if (_uiState.value.selectedFeedTab == tab) return
        _uiState.update {
            it.copy(
                selectedFeedTab = tab,
                posts = emptyList(),
                nextPaginationToken = null,
                feedError = null,
                actionFeedback = null
            )
        }
        loadFeed(reset = true)
    }

    fun refreshFeed() {
        loadFeed(reset = true)
    }

    fun loadMoreFeed() {
        val state = _uiState.value
        if (state.nextPaginationToken.isNullOrBlank() || state.isFeedLoading || state.isLoadingMore) {
            return
        }
        loadFeed(reset = false)
    }

    private fun loadFeed(reset: Boolean) {
        val currentState = _uiState.value
        if (currentState.xSession == null) return
        val tab = currentState.selectedFeedTab
        val tokenToUse = if (reset) null else currentState.nextPaginationToken
        val seq = ++feedRequestSeq

        _uiState.update {
            it.copy(
                isFeedLoading = reset,
                isLoadingMore = !reset,
                feedError = if (reset) null else it.feedError
            )
        }

        viewModelScope.launch {
            val result = executeWithTokenRefresh(
                call = { session ->
                    xAuthRepository.fetchTimeline(
                        tab = tab,
                        userId = session.userId,
                        accessToken = session.accessToken,
                        paginationToken = tokenToUse
                    )
                },
                extractError = { (it as? XTimelinePageResult.Error)?.error }
            )

            if (seq != feedRequestSeq || result == null) {
                return@launch
            }

            when (result) {
                is XTimelinePageResult.Success -> {
                    _uiState.update { state ->
                        val merged = if (reset) {
                            result.posts
                        } else {
                            (state.posts + result.posts).distinctBy { it.id }
                        }
                        state.copy(
                            posts = merged,
                            nextPaginationToken = result.nextToken,
                            isFeedLoading = false,
                            isLoadingMore = false,
                            feedError = null
                        )
                    }
                }

                is XTimelinePageResult.Error -> {
                    _uiState.update { state ->
                        val showFullError = reset && state.posts.isEmpty()
                        state.copy(
                            isFeedLoading = false,
                            isLoadingMore = false,
                            feedError = if (showFullError) result.error.message else state.feedError,
                            actionFeedback = if (!showFullError) result.error.message else state.actionFeedback
                        )
                    }
                }
            }
        }
    }

    private suspend fun <T> executeWithTokenRefresh(
        call: suspend (XAccountSession) -> T,
        extractError: (T) -> XApiError?
    ): T? {
        val initialSession = _uiState.value.xSession ?: return null
        val firstResult = call(initialSession)
        val error = extractError(firstResult) ?: return firstResult
        if (!error.isUnauthorized || initialSession.refreshToken.isNullOrBlank()) {
            return firstResult
        }

        val clientId = authSessionProvider.getSavedXClientId().ifBlank { _uiState.value.xClientId }
        val clientSecret = authSessionProvider.getSavedXClientSecret().ifBlank { _uiState.value.xClientSecret }
        if (clientId.isBlank()) {
            return firstResult
        }

        return when (
            val refreshed = xAuthRepository.refreshAccessToken(
                clientId = clientId,
                clientSecret = clientSecret,
                refreshToken = initialSession.refreshToken
            )
        ) {
            is XTokenRefreshResult.Success -> {
                val updated = initialSession.copy(
                    accessToken = refreshed.accessToken,
                    refreshToken = refreshed.refreshToken ?: initialSession.refreshToken
                )
                authSessionProvider.saveXSession(updated)
                _uiState.update { it.copy(xSession = updated) }
                call(updated)
            }

            is XTokenRefreshResult.Error -> firstResult
        }
    }

    fun selectLoginStep(step: Int) {
        _uiState.update { it.copy(loginStep = step.coerceIn(0, 1)) }
    }

    fun updateXClientId(clientId: String) {
        _uiState.update { it.copy(xClientId = clientId, xAuthError = null) }
    }

    fun updateXClientSecret(clientSecret: String) {
        _uiState.update { it.copy(xClientSecret = clientSecret, xAuthError = null) }
    }

    fun startXOAuthLogin(clientId: String, clientSecret: String) {
        val trimmedId = clientId.trim()
        val trimmedSecret = clientSecret.trim()
        if (trimmedId.isEmpty()) {
            _uiState.update {
                it.copy(xAuthError = "Lütfen geçerli bir X OAuth 2.0 Client ID girin.")
            }
            return
        }

        authSessionProvider.saveXClientId(trimmedId)
        authSessionProvider.saveXClientSecret(trimmedSecret)
        val state = XOAuthPkce.generateState()
        val verifier = XOAuthPkce.generateCodeVerifier()
        val challenge = XOAuthPkce.generateCodeChallenge(verifier)
        authSessionProvider.savePendingXOAuth(
            PendingXOAuthRequest(
                state = state,
                codeVerifier = verifier,
                clientId = trimmedId,
                clientSecret = trimmedSecret
            )
        )

        val authUrl = XOAuthPkce.buildAuthorizationUrl(
            clientId = trimmedId,
            state = state,
            codeChallenge = challenge
        )
        _uiState.update {
            it.copy(
                xClientId = trimmedId,
                xClientSecret = trimmedSecret,
                xAuthError = null,
                pendingBrowserUrl = authUrl
            )
        }
    }

    fun consumePendingBrowserUrl() {
        _uiState.update { it.copy(pendingBrowserUrl = null) }
    }

    fun handleXOAuthCallbackQuery(rawQuery: String?) {
        val params = XOAuthPkce.parseCallbackQuery(rawQuery)
        val pending = authSessionProvider.getPendingXOAuth()

        if (!params.error.isNullOrBlank()) {
            authSessionProvider.clearPendingXOAuth()
            val detail = params.errorDescription ?: params.error
            _uiState.update {
                it.copy(
                    isXAuthLoading = false,
                    loginStep = 0,
                    xAuthError = "X girişi iptal edildi veya reddedildi: $detail"
                )
            }
            return
        }

        if (pending == null) {
            _uiState.update {
                it.copy(
                    isXAuthLoading = false,
                    loginStep = 0,
                    xAuthError = "Bekleyen bir X giriş isteği bulunamadı. Lütfen yeniden deneyin."
                )
            }
            return
        }

        if (params.state != pending.state) {
            authSessionProvider.clearPendingXOAuth()
            _uiState.update {
                it.copy(
                    isXAuthLoading = false,
                    loginStep = 0,
                    xAuthError = "Güvenlik doğrulaması (state) eşleşmedi. Lütfen yeniden giriş yapın."
                )
            }
            return
        }

        val code = params.code
        if (code.isNullOrBlank()) {
            authSessionProvider.clearPendingXOAuth()
            _uiState.update {
                it.copy(
                    isXAuthLoading = false,
                    loginStep = 0,
                    xAuthError = "X yetkilendirme kodu (code) alınamadı."
                )
            }
            return
        }

        authSessionProvider.clearPendingXOAuth()
        _uiState.update { it.copy(isXAuthLoading = true, xAuthError = null, loginStep = 0) }

        viewModelScope.launch {
            when (
                val result = xAuthRepository.exchangeCodeAndFetchProfile(
                    clientId = pending.clientId,
                    clientSecret = pending.clientSecret,
                    code = code,
                    codeVerifier = pending.codeVerifier
                )
            ) {
                is XProfileResult.Success -> {
                    authSessionProvider.saveXSession(result.session)
                    _uiState.update { state ->
                        state.copy(
                            xSession = result.session,
                            isXAuthLoading = false,
                            xAuthError = null,
                            loginStep = if (state.isGeminiConnected) state.loginStep else 1
                        )
                    }
                    loadFeed(reset = true)
                }

                is XProfileResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isXAuthLoading = false,
                            loginStep = 0,
                            xAuthError = result.message
                        )
                    }
                }
            }
        }
    }

    fun verifyAndConnectGemini(apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            _uiState.update {
                it.copy(geminiVerifyError = "Lütfen geçerli bir Gemini API anahtarı girin.")
            }
            return
        }

        _uiState.update { it.copy(isGeminiVerifying = true, geminiVerifyError = null) }

        viewModelScope.launch {
            when (val result = repository.verifyApiKey(trimmed)) {
                is GeminiVerificationResult.Success -> {
                    apiKeyProvider.saveApiKey(trimmed)
                    authSessionProvider.saveGeminiAuthMode(GeminiAuthMode.LIVE)
                    val shouldLoadFeed = _uiState.value.xSession != null && _uiState.value.posts.isEmpty()
                    _uiState.update {
                        it.copy(
                            geminiAuthMode = GeminiAuthMode.LIVE,
                            hasLiveApiKey = true,
                            isGeminiVerifying = false,
                            geminiVerifyError = null
                        )
                    }
                    if (shouldLoadFeed && !_uiState.value.isFeedLoading) {
                        loadFeed(reset = true)
                    }
                }

                is GeminiVerificationResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isGeminiVerifying = false,
                            geminiVerifyError = result.message
                        )
                    }
                }
            }
        }
    }

    fun openAccountDialog() {
        _uiState.update { it.copy(isAccountDialogOpen = true) }
    }

    fun dismissAccountDialog() {
        _uiState.update { it.copy(isAccountDialogOpen = false) }
    }

    fun dismissActionFeedback() {
        _uiState.update { it.copy(actionFeedback = null) }
    }

    fun logoutX() {
        feedRequestSeq++
        authSessionProvider.clearXSession()
        authSessionProvider.clearPendingXOAuth()
        _uiState.update {
            it.copy(
                xSession = null,
                posts = emptyList(),
                nextPaginationToken = null,
                isFeedLoading = false,
                isLoadingMore = false,
                feedError = null,
                actionFeedback = null,
                xAuthError = null,
                isAccountDialogOpen = false,
                loginStep = 0
            )
        }
    }

    fun disconnectGemini() {
        apiKeyProvider.saveApiKey("")
        authSessionProvider.saveGeminiAuthMode(GeminiAuthMode.NONE)
        _uiState.update {
            it.copy(
                geminiAuthMode = GeminiAuthMode.NONE,
                hasLiveApiKey = false,
                geminiVerifyError = null,
                isAccountDialogOpen = false,
                isApiKeyDialogOpen = false,
                loginStep = 1
            )
        }
    }

    fun logoutAll() {
        feedRequestSeq++
        postSheetSessionId++
        geminiChatSessionId++
        authSessionProvider.clearXSession()
        authSessionProvider.clearPendingXOAuth()
        apiKeyProvider.saveApiKey("")
        authSessionProvider.saveGeminiAuthMode(GeminiAuthMode.NONE)
        _uiState.update {
            it.copy(
                xSession = null,
                geminiAuthMode = GeminiAuthMode.NONE,
                hasLiveApiKey = false,
                posts = emptyList(),
                nextPaginationToken = null,
                isFeedLoading = false,
                isLoadingMore = false,
                feedError = null,
                actionFeedback = null,
                xAuthError = null,
                geminiVerifyError = null,
                activePostForGemini = null,
                postSheetMessages = emptyList(),
                postSheetInteractionId = null,
                isPostSheetLoading = false,
                geminiChatMessages = emptyList(),
                geminiChatInteractionId = null,
                isGeminiChatLoading = false,
                isAccountDialogOpen = false,
                isApiKeyDialogOpen = false,
                isComposeDialogOpen = false,
                isCreatingPost = false,
                loginStep = 0
            )
        }
    }

    fun toggleLike(postId: String) {
        _uiState.update {
            it.copy(
                actionFeedback = "Beğeni işlemi X self-serve API'de desteklenmiyor; gösterilen sayı canlı X verisidir."
            )
        }
    }

    fun toggleRepost(postId: String) {
        val currentState = _uiState.value
        val previousPosts = currentState.posts
        val target = previousPosts.firstOrNull { it.id == postId } ?: return
        val nextReposted = !target.isReposted

        _uiState.update { state ->
            state.copy(
                posts = state.posts.map { post ->
                    if (post.id == postId) {
                        post.copy(
                            isReposted = nextReposted,
                            repostCount = (post.repostCount + if (nextReposted) 1 else -1).coerceAtLeast(0)
                        )
                    } else {
                        post
                    }
                }
            )
        }

        viewModelScope.launch {
            val result = executeWithTokenRefresh(
                call = { session ->
                    xAuthRepository.setRepost(
                        userId = session.userId,
                        tweetId = postId,
                        repost = nextReposted,
                        accessToken = session.accessToken
                    )
                },
                extractError = { (it as? XActionResult.Error)?.error }
            )

            if (result is XActionResult.Error) {
                _uiState.update {
                    it.copy(posts = previousPosts, actionFeedback = result.error.message)
                }
            }
        }
    }

    fun toggleBookmark(postId: String) {
        val currentState = _uiState.value
        val previousPosts = currentState.posts
        val target = previousPosts.firstOrNull { it.id == postId } ?: return
        val nextBookmarked = !target.isBookmarked

        _uiState.update { state ->
            val updatedList = if (!nextBookmarked && state.selectedFeedTab == HomeFeedTab.BOOKMARKS) {
                state.posts.filterNot { it.id == postId }
            } else {
                state.posts.map { post ->
                    if (post.id == postId) {
                        post.copy(isBookmarked = nextBookmarked)
                    } else {
                        post
                    }
                }
            }
            state.copy(posts = updatedList)
        }

        viewModelScope.launch {
            val result = executeWithTokenRefresh(
                call = { session ->
                    xAuthRepository.setBookmark(
                        userId = session.userId,
                        tweetId = postId,
                        bookmark = nextBookmarked,
                        accessToken = session.accessToken
                    )
                },
                extractError = { (it as? XActionResult.Error)?.error }
            )

            if (result is XActionResult.Error) {
                _uiState.update {
                    it.copy(posts = previousPosts, actionFeedback = result.error.message)
                }
            }
        }
    }

    fun openComposeDialog() {
        _uiState.update { it.copy(isComposeDialogOpen = true) }
    }

    fun dismissComposeDialog() {
        if (_uiState.value.isCreatingPost) return
        _uiState.update { it.copy(isComposeDialogOpen = false) }
    }

    fun createPost(rawText: String) {
        val text = rawText.trim().take(MAX_POST_LENGTH)
        if (text.isEmpty() || _uiState.value.isCreatingPost) return

        _uiState.update { it.copy(isCreatingPost = true, actionFeedback = null) }

        viewModelScope.launch {
            val result = executeWithTokenRefresh(
                call = { session -> xAuthRepository.createPost(text, session) },
                extractError = { (it as? XCreatePostResult.Error)?.error }
            )

            when (result) {
                is XCreatePostResult.Success -> {
                    _uiState.update { state ->
                        val nextPosts = if (
                            state.selectedFeedTab == HomeFeedTab.HOME_TIMELINE ||
                            state.selectedFeedTab == HomeFeedTab.MY_POSTS
                        ) {
                            listOf(result.post) + state.posts
                        } else {
                            state.posts
                        }
                        state.copy(
                            posts = nextPosts,
                            isCreatingPost = false,
                            isComposeDialogOpen = false,
                            selectedTab = AppTab.HOME,
                            actionFeedback = "Gönderi X'te paylaşıldı."
                        )
                    }
                }

                is XCreatePostResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isCreatingPost = false,
                            isComposeDialogOpen = false,
                            actionFeedback = result.error.message
                        )
                    }
                }

                null -> {
                    _uiState.update {
                        it.copy(
                            isCreatingPost = false,
                            isComposeDialogOpen = false,
                            actionFeedback = "Paylaşım için aktif X oturumu bulunamadı."
                        )
                    }
                }
            }
        }
    }

    fun openAskGeminiForPost(post: Post) {
        postSheetSessionId++
        _uiState.update {
            it.copy(
                activePostForGemini = post,
                postSheetMessages = emptyList(),
                postSheetInteractionId = null,
                isPostSheetLoading = false
            )
        }
    }

    fun dismissAskGeminiSheet() {
        postSheetSessionId++
        _uiState.update {
            it.copy(
                activePostForGemini = null,
                postSheetMessages = emptyList(),
                postSheetInteractionId = null,
                isPostSheetLoading = false
            )
        }
    }

    fun sendPostGeminiQuestion(rawQuestion: String) {
        val question = rawQuestion.trim()
        val currentState = _uiState.value
        val activePost = currentState.activePostForGemini ?: return
        if (question.isEmpty() || currentState.isPostSheetLoading) return

        val sessionId = postSheetSessionId
        val previousId = currentState.postSheetInteractionId
        val userMessage = GeminiMessage(
            id = "pm_u_${UUID.randomUUID()}",
            role = MessageRole.USER,
            text = question,
            timestamp = currentTime(),
            attachedPost = activePost
        )

        _uiState.update {
            it.copy(
                postSheetMessages = it.postSheetMessages + userMessage,
                isPostSheetLoading = true
            )
        }

        viewModelScope.launch {
            val result = repository.askGemini(
                question = question,
                postContext = activePost,
                previousInteractionId = previousId
            )

            if (sessionId != postSheetSessionId) return@launch

            when (result) {
                is GeminiResult.Success -> {
                    val reply = GeminiMessage(
                        id = "pm_g_${UUID.randomUUID()}",
                        role = MessageRole.GEMINI,
                        text = result.text,
                        timestamp = currentTime()
                    )
                    _uiState.update {
                        it.copy(
                            postSheetMessages = it.postSheetMessages + reply,
                            postSheetInteractionId = result.interactionId ?: it.postSheetInteractionId,
                            isPostSheetLoading = false
                        )
                    }
                }

                is GeminiResult.Error -> {
                    val errorMessage = GeminiMessage(
                        id = "pm_e_${UUID.randomUUID()}",
                        role = MessageRole.ERROR,
                        text = result.message,
                        timestamp = currentTime()
                    )
                    _uiState.update {
                        it.copy(
                            postSheetMessages = it.postSheetMessages + errorMessage,
                            isPostSheetLoading = false
                        )
                    }
                }
            }
        }
    }

    fun sendGeminiTabMessage(rawQuestion: String) {
        val question = rawQuestion.trim()
        val currentState = _uiState.value
        if (question.isEmpty() || currentState.isGeminiChatLoading) return

        val sessionId = geminiChatSessionId
        val previousId = currentState.geminiChatInteractionId
        val userMessage = GeminiMessage(
            id = "gc_u_${UUID.randomUUID()}",
            role = MessageRole.USER,
            text = question,
            timestamp = currentTime()
        )

        _uiState.update {
            it.copy(
                geminiChatMessages = it.geminiChatMessages + userMessage,
                isGeminiChatLoading = true
            )
        }

        viewModelScope.launch {
            val result = repository.askGemini(
                question = question,
                postContext = null,
                previousInteractionId = previousId
            )

            if (sessionId != geminiChatSessionId) return@launch

            when (result) {
                is GeminiResult.Success -> {
                    val reply = GeminiMessage(
                        id = "gc_g_${UUID.randomUUID()}",
                        role = MessageRole.GEMINI,
                        text = result.text,
                        timestamp = currentTime()
                    )
                    _uiState.update {
                        it.copy(
                            geminiChatMessages = it.geminiChatMessages + reply,
                            geminiChatInteractionId = result.interactionId ?: it.geminiChatInteractionId,
                            isGeminiChatLoading = false
                        )
                    }
                }

                is GeminiResult.Error -> {
                    val errorMessage = GeminiMessage(
                        id = "gc_e_${UUID.randomUUID()}",
                        role = MessageRole.ERROR,
                        text = result.message,
                        timestamp = currentTime()
                    )
                    _uiState.update {
                        it.copy(
                            geminiChatMessages = it.geminiChatMessages + errorMessage,
                            isGeminiChatLoading = false
                        )
                    }
                }
            }
        }
    }

    fun clearGeminiTabChat() {
        geminiChatSessionId++
        _uiState.update {
            it.copy(
                geminiChatMessages = emptyList(),
                geminiChatInteractionId = null,
                isGeminiChatLoading = false
            )
        }
    }

    fun openApiKeyDialog() {
        _uiState.update { it.copy(isApiKeyDialogOpen = true) }
    }

    fun dismissApiKeyDialog() {
        _uiState.update { it.copy(isApiKeyDialogOpen = false) }
    }

    fun saveApiKey(key: String) {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) {
            disconnectGemini()
            return
        }
        apiKeyProvider.saveApiKey(trimmed)
        authSessionProvider.saveGeminiAuthMode(GeminiAuthMode.LIVE)
        _uiState.update {
            it.copy(
                geminiAuthMode = GeminiAuthMode.LIVE,
                hasLiveApiKey = repository.hasLiveApiKey(),
                isApiKeyDialogOpen = false
            )
        }
    }

    fun currentSavedApiKey(): String = apiKeyProvider.getApiKey()

    private fun currentTime(): String = LocalTime.now().format(timeFormatter)

    companion object {
        const val MAX_POST_LENGTH = 280

        fun provideFactory(
            repository: GeminiRepository,
            apiKeyProvider: ApiKeyProvider,
            authSessionProvider: AuthSessionProvider,
            xAuthRepository: XAuthRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(XAppViewModel::class.java)) {
                    return XAppViewModel(
                        repository = repository,
                        apiKeyProvider = apiKeyProvider,
                        authSessionProvider = authSessionProvider,
                        xAuthRepository = xAuthRepository
                    ) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}
