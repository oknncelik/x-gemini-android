package com.example.xgemini.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.xgemini.data.ApiKeyProvider
import com.example.xgemini.data.AuthSessionProvider
import com.example.xgemini.data.GeminiRepository
import com.example.xgemini.data.GeminiResult
import com.example.xgemini.data.GeminiVerificationResult
import com.example.xgemini.data.SamplePosts
import com.example.xgemini.data.XAuthRepository
import com.example.xgemini.data.XOAuthPkce
import com.example.xgemini.data.XProfileResult
import com.example.xgemini.data.XTimelineResult
import com.example.xgemini.model.AppTab
import com.example.xgemini.model.GeminiAuthMode
import com.example.xgemini.model.GeminiMessage
import com.example.xgemini.model.MessageRole
import com.example.xgemini.model.PendingXOAuthRequest
import com.example.xgemini.model.Post
import com.example.xgemini.model.XAccountSession
import com.example.xgemini.model.XAuthMode
import com.example.xgemini.model.computeAvatarInitials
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
    val selectedFeedTab: Int = 0,
    val posts: List<Post> = SamplePosts.initialPosts,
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
    val loginStep: Int = 0,
    val isXAuthLoading: Boolean = false,
    val xAuthError: String? = null,
    val xTimelineNotice: String? = null,
    val isGeminiVerifying: Boolean = false,
    val geminiVerifyError: String? = null,
    val isAccountDialogOpen: Boolean = false,
    val pendingBrowserUrl: String? = null
) {
    val displayedPosts: List<Post>
        get() = if (selectedFeedTab == 1) {
            posts.filter { it.isFollowing }
        } else {
            posts
        }

    val isXLoggedIn: Boolean
        get() = xSession != null

    val isGeminiConnected: Boolean
        get() = geminiAuthMode != GeminiAuthMode.NONE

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

    private fun buildInitialState(): XAppUiState {
        val savedSession = authSessionProvider.getXSession()
        val savedGeminiMode = authSessionProvider.getGeminiAuthMode()
        val effectiveGeminiMode = if (
            savedGeminiMode == GeminiAuthMode.LIVE && !apiKeyProvider.hasApiKey()
        ) {
            GeminiAuthMode.NONE
        } else {
            savedGeminiMode
        }
        val initialStep = if (savedSession != null && effectiveGeminiMode == GeminiAuthMode.NONE) {
            1
        } else {
            0
        }

        return XAppUiState(
            hasLiveApiKey = effectiveGeminiMode == GeminiAuthMode.LIVE && apiKeyProvider.hasApiKey(),
            xSession = savedSession,
            geminiAuthMode = effectiveGeminiMode,
            xClientId = authSessionProvider.getSavedXClientId(),
            loginStep = initialStep
        )
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectFeedTab(index: Int) {
        _uiState.update { it.copy(selectedFeedTab = index.coerceIn(0, 1)) }
    }

    fun selectLoginStep(step: Int) {
        _uiState.update { it.copy(loginStep = step.coerceIn(0, 1)) }
    }

    fun updateXClientId(clientId: String) {
        _uiState.update { it.copy(xClientId = clientId, xAuthError = null) }
    }

    fun startXOAuthLogin(clientId: String) {
        val trimmed = clientId.trim()
        if (trimmed.isEmpty()) {
            _uiState.update {
                it.copy(xAuthError = "Lütfen geçerli bir X OAuth 2.0 Client ID girin.")
            }
            return
        }

        authSessionProvider.saveXClientId(trimmed)
        val state = XOAuthPkce.generateState()
        val verifier = XOAuthPkce.generateCodeVerifier()
        val challenge = XOAuthPkce.generateCodeChallenge(verifier)
        authSessionProvider.savePendingXOAuth(
            PendingXOAuthRequest(
                state = state,
                codeVerifier = verifier,
                clientId = trimmed
            )
        )

        val authUrl = XOAuthPkce.buildAuthorizationUrl(
            clientId = trimmed,
            state = state,
            codeChallenge = challenge
        )
        _uiState.update {
            it.copy(
                xClientId = trimmed,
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
                    refreshXTimeline()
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

    fun loginWithLocalXAccount(displayName: String, handle: String, password: String) {
        val cleanName = displayName.trim()
        val rawHandle = handle.trim().removePrefix("@")

        when {
            cleanName.isEmpty() -> {
                _uiState.update { it.copy(xAuthError = "Lütfen görünen adınızı girin.") }
                return
            }
            rawHandle.isEmpty() || rawHandle.contains(" ") -> {
                _uiState.update { it.copy(xAuthError = "Lütfen boşluksuz geçerli bir kullanıcı adı girin.") }
                return
            }
            password.length < 4 -> {
                _uiState.update { it.copy(xAuthError = "Şifre en az 4 karakter olmalıdır.") }
                return
            }
        }

        val normalizedHandle = "@$rawHandle"
        val session = XAccountSession(
            mode = XAuthMode.LOCAL,
            displayName = cleanName,
            handle = normalizedHandle,
            avatarInitials = computeAvatarInitials(cleanName, normalizedHandle),
            isVerified = false
        )
        authSessionProvider.saveXSession(session)

        _uiState.update { state ->
            state.copy(
                xSession = session,
                xAuthError = null,
                xTimelineNotice = null,
                loginStep = if (state.isGeminiConnected) state.loginStep else 1
            )
        }
    }

    fun verifyAndConnectGemini(apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            _uiState.update {
                it.copy(geminiVerifyError = "Lütfen bir Gemini API anahtarı girin veya Demo Modu ile devam edin.")
            }
            return
        }

        _uiState.update { it.copy(isGeminiVerifying = true, geminiVerifyError = null) }

        viewModelScope.launch {
            when (val result = repository.verifyApiKey(trimmed)) {
                is GeminiVerificationResult.Success -> {
                    apiKeyProvider.saveApiKey(trimmed)
                    authSessionProvider.saveGeminiAuthMode(GeminiAuthMode.LIVE)
                    _uiState.update {
                        it.copy(
                            geminiAuthMode = GeminiAuthMode.LIVE,
                            hasLiveApiKey = true,
                            isGeminiVerifying = false,
                            geminiVerifyError = null
                        )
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

    fun continueGeminiInDemoMode() {
        authSessionProvider.saveGeminiAuthMode(GeminiAuthMode.DEMO)
        _uiState.update {
            it.copy(
                geminiAuthMode = GeminiAuthMode.DEMO,
                hasLiveApiKey = apiKeyProvider.hasApiKey(),
                geminiVerifyError = null,
                isGeminiVerifying = false
            )
        }
    }

    fun refreshXTimeline() {
        val session = _uiState.value.xSession ?: return
        val userId = session.userId
        val accessToken = session.accessToken
        if (session.mode != XAuthMode.OAUTH || userId.isNullOrBlank() || accessToken.isNullOrBlank()) {
            return
        }

        viewModelScope.launch {
            when (val result = xAuthRepository.fetchHomeTimeline(userId, accessToken)) {
                is XTimelineResult.Success -> {
                    _uiState.update {
                        it.copy(posts = result.posts, xTimelineNotice = null)
                    }
                }

                is XTimelineResult.Unavailable -> {
                    _uiState.update {
                        it.copy(xTimelineNotice = result.reason)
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

    fun logoutX() {
        authSessionProvider.clearXSession()
        authSessionProvider.clearPendingXOAuth()
        _uiState.update {
            it.copy(
                xSession = null,
                posts = SamplePosts.initialPosts,
                xTimelineNotice = null,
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
                loginStep = 1
            )
        }
    }

    fun logoutAll() {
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
                posts = SamplePosts.initialPosts,
                xTimelineNotice = null,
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
                loginStep = 0
            )
        }
    }

    fun toggleLike(postId: String) {
        _uiState.update { state ->
            state.copy(
                posts = state.posts.map { post ->
                    if (post.id == postId) {
                        val nextLiked = !post.isLiked
                        post.copy(
                            isLiked = nextLiked,
                            likeCount = (post.likeCount + if (nextLiked) 1 else -1).coerceAtLeast(0)
                        )
                    } else {
                        post
                    }
                }
            )
        }
    }

    fun toggleRepost(postId: String) {
        _uiState.update { state ->
            state.copy(
                posts = state.posts.map { post ->
                    if (post.id == postId) {
                        val nextReposted = !post.isReposted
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
    }

    fun toggleBookmark(postId: String) {
        _uiState.update { state ->
            state.copy(
                posts = state.posts.map { post ->
                    if (post.id == postId) {
                        post.copy(isBookmarked = !post.isBookmarked)
                    } else {
                        post
                    }
                }
            )
        }
    }

    fun openComposeDialog() {
        _uiState.update { it.copy(isComposeDialogOpen = true) }
    }

    fun dismissComposeDialog() {
        _uiState.update { it.copy(isComposeDialogOpen = false) }
    }

    fun createPost(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return

        val session = _uiState.value.xSession
        val newPost = Post(
            id = "user_${UUID.randomUUID()}",
            authorName = session?.displayName ?: "Sen",
            authorHandle = session?.handle ?: "@seninhesabin",
            avatarInitials = session?.avatarInitials ?: "SN",
            avatarColorHex = 0xFF1D9BF0,
            isVerified = session?.isVerified ?: false,
            timeAgo = "Şimdi",
            content = text.take(MAX_POST_LENGTH),
            replyCount = 0,
            repostCount = 0,
            likeCount = 0,
            viewCount = 1,
            isFollowing = true,
            topicTag = "Yeni Gönderi"
        )

        _uiState.update { state ->
            state.copy(
                posts = listOf(newPost) + state.posts,
                isComposeDialogOpen = false,
                selectedTab = AppTab.HOME
            )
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
                        timestamp = currentTime(),
                        isDemoMode = result.isDemoMode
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
                        timestamp = currentTime(),
                        isDemoMode = result.isDemoMode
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
        apiKeyProvider.saveApiKey(trimmed)
        val nextMode = if (trimmed.isNotEmpty()) GeminiAuthMode.LIVE else GeminiAuthMode.DEMO
        authSessionProvider.saveGeminiAuthMode(nextMode)
        _uiState.update {
            it.copy(
                geminiAuthMode = nextMode,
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
