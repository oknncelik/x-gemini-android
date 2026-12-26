package com.example.xgemini.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.xgemini.data.ApiKeyProvider
import com.example.xgemini.data.GeminiRepository
import com.example.xgemini.data.GeminiResult
import com.example.xgemini.data.SamplePosts
import com.example.xgemini.model.AppTab
import com.example.xgemini.model.GeminiMessage
import com.example.xgemini.model.MessageRole
import com.example.xgemini.model.Post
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
    val isApiKeyDialogOpen: Boolean = false
) {
    val displayedPosts: List<Post>
        get() = if (selectedFeedTab == 1) {
            posts.filter { it.isFollowing }
        } else {
            posts
        }
}

class XAppViewModel(
    private val repository: GeminiRepository,
    private val apiKeyProvider: ApiKeyProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        XAppUiState(hasLiveApiKey = repository.hasLiveApiKey())
    )
    val uiState: StateFlow<XAppUiState> = _uiState.asStateFlow()

    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private var postSheetSessionId: Long = 0L
    private var geminiChatSessionId: Long = 0L

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectFeedTab(index: Int) {
        _uiState.update { it.copy(selectedFeedTab = index.coerceIn(0, 1)) }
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

        val newPost = Post(
            id = "user_${UUID.randomUUID()}",
            authorName = "Sen",
            authorHandle = "@seninhesabin",
            avatarInitials = "SN",
            avatarColorHex = 0xFF1D9BF0,
            isVerified = false,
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
        apiKeyProvider.saveApiKey(key)
        _uiState.update {
            it.copy(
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
            apiKeyProvider: ApiKeyProvider
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(XAppViewModel::class.java)) {
                    return XAppViewModel(repository, apiKeyProvider) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}
