package com.example.xgemini.viewmodel

import com.example.xgemini.data.ApiKeyProvider
import com.example.xgemini.data.GeminiRepository
import com.example.xgemini.data.GeminiResult
import com.example.xgemini.model.AppTab
import com.example.xgemini.model.MessageRole
import com.example.xgemini.model.Post
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class XAppViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeApiKeyProvider: FakeApiKeyProvider
    private lateinit var fakeRepository: FakeGeminiRepository
    private lateinit var viewModel: XAppViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeApiKeyProvider = FakeApiKeyProvider()
        fakeRepository = FakeGeminiRepository(fakeApiKeyProvider)
        viewModel = XAppViewModel(fakeRepository, fakeApiKeyProvider)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun selectFeedTab_filtersFollowingPosts() {
        val allPosts = viewModel.uiState.value.displayedPosts
        assertTrue(allPosts.isNotEmpty())
        assertTrue(allPosts.any { !it.isFollowing })

        viewModel.selectFeedTab(1)
        val followingPosts = viewModel.uiState.value.displayedPosts
        assertTrue(followingPosts.isNotEmpty())
        assertTrue(followingPosts.all { it.isFollowing })
    }

    @Test
    fun toggleLikeRepostBookmark_updatesStateAndCounts() {
        val target = viewModel.uiState.value.posts.first()

        viewModel.toggleLike(target.id)
        viewModel.toggleRepost(target.id)
        viewModel.toggleBookmark(target.id)

        val updated = viewModel.uiState.value.posts.first { it.id == target.id }
        assertTrue(updated.isLiked)
        assertEquals(target.likeCount + 1, updated.likeCount)
        assertTrue(updated.isReposted)
        assertEquals(target.repostCount + 1, updated.repostCount)
        assertTrue(updated.isBookmarked)

        viewModel.toggleLike(target.id)
        viewModel.toggleRepost(target.id)
        viewModel.toggleBookmark(target.id)

        val reverted = viewModel.uiState.value.posts.first { it.id == target.id }
        assertFalse(reverted.isLiked)
        assertEquals(target.likeCount, reverted.likeCount)
        assertFalse(reverted.isReposted)
        assertEquals(target.repostCount, reverted.repostCount)
        assertFalse(reverted.isBookmarked)
    }

    @Test
    fun createPost_prependsToFeedAndClosesDialog() {
        val initialSize = viewModel.uiState.value.posts.size
        viewModel.selectTab(AppTab.GEMINI)
        viewModel.openComposeDialog()
        assertTrue(viewModel.uiState.value.isComposeDialogOpen)

        viewModel.createPost("Yeni bir test gönderisi!")

        val state = viewModel.uiState.value
        assertFalse(state.isComposeDialogOpen)
        assertEquals(AppTab.HOME, state.selectedTab)
        assertEquals(initialSize + 1, state.posts.size)
        assertEquals("Yeni bir test gönderisi!", state.posts.first().content)
    }

    @Test
    fun postGeminiSheet_chainsPreviousInteractionIdAndPassesPostContext() = runTest {
        val post = viewModel.uiState.value.posts.first()
        viewModel.openAskGeminiForPost(post)

        fakeRepository.nextResponses.addLast(
            GeminiResult.Success("İlk yanıt", interactionId = "post_int_1", isDemoMode = false)
        )
        fakeRepository.nextResponses.addLast(
            GeminiResult.Success("İkinci yanıt", interactionId = "post_int_2", isDemoMode = false)
        )

        viewModel.sendPostGeminiQuestion("Bu gönderiyi açıkla")
        advanceUntilIdle()

        assertEquals(1, fakeRepository.calls.size)
        assertEquals(post.id, fakeRepository.calls[0].postContext?.id)
        assertNull(fakeRepository.calls[0].previousInteractionId)
        assertEquals("post_int_1", viewModel.uiState.value.postSheetInteractionId)

        viewModel.sendPostGeminiQuestion("Biraz daha detay ver")
        advanceUntilIdle()

        assertEquals(2, fakeRepository.calls.size)
        assertEquals(post.id, fakeRepository.calls[1].postContext?.id)
        assertEquals("post_int_1", fakeRepository.calls[1].previousInteractionId)
        assertEquals("post_int_2", viewModel.uiState.value.postSheetInteractionId)
        assertEquals(4, viewModel.uiState.value.postSheetMessages.size)
        assertEquals(MessageRole.GEMINI, viewModel.uiState.value.postSheetMessages.last().role)
    }

    @Test
    fun geminiTabChat_chainsInteractionIdAndClearResetsSession() = runTest {
        fakeRepository.nextResponses.addLast(
            GeminiResult.Success("Merhaba kullanıcı!", interactionId = "tab_int_1", isDemoMode = false)
        )
        fakeRepository.nextResponses.addLast(
            GeminiResult.Success("Hatırladım!", interactionId = "tab_int_2", isDemoMode = false)
        )

        viewModel.sendGeminiTabMessage("Merhaba")
        advanceUntilIdle()

        assertEquals("tab_int_1", viewModel.uiState.value.geminiChatInteractionId)
        assertEquals(2, viewModel.uiState.value.geminiChatMessages.size)

        viewModel.sendGeminiTabMessage("Beni hatırlıyor musun?")
        advanceUntilIdle()

        assertEquals("tab_int_1", fakeRepository.calls.last().previousInteractionId)
        assertEquals("tab_int_2", viewModel.uiState.value.geminiChatInteractionId)
        assertEquals(4, viewModel.uiState.value.geminiChatMessages.size)

        viewModel.clearGeminiTabChat()
        assertTrue(viewModel.uiState.value.geminiChatMessages.isEmpty())
        assertNull(viewModel.uiState.value.geminiChatInteractionId)
        assertFalse(viewModel.uiState.value.isGeminiChatLoading)
    }

    @Test
    fun saveApiKey_updatesHasLiveApiKey() {
        assertFalse(viewModel.uiState.value.hasLiveApiKey)
        viewModel.openApiKeyDialog()
        assertTrue(viewModel.uiState.value.isApiKeyDialogOpen)

        viewModel.saveApiKey("test-key-123")
        assertTrue(viewModel.uiState.value.hasLiveApiKey)
        assertFalse(viewModel.uiState.value.isApiKeyDialogOpen)
        assertNotNull(viewModel.currentSavedApiKey())

        viewModel.saveApiKey("")
        assertFalse(viewModel.uiState.value.hasLiveApiKey)
    }

    private class FakeApiKeyProvider : ApiKeyProvider {
        private var key: String = ""
        override fun getApiKey(): String = key
        override fun saveApiKey(key: String) {
            this.key = key.trim()
        }
    }

    private class FakeGeminiRepository(
        private val apiKeyProvider: ApiKeyProvider
    ) : GeminiRepository {
        data class Call(
            val question: String,
            val postContext: Post?,
            val previousInteractionId: String?
        )

        val calls = mutableListOf<Call>()
        val nextResponses = ArrayDeque<GeminiResult>()

        override suspend fun askGemini(
            question: String,
            postContext: Post?,
            previousInteractionId: String?
        ): GeminiResult {
            calls.add(Call(question, postContext, previousInteractionId))
            return if (nextResponses.isNotEmpty()) {
                nextResponses.removeFirst()
            } else {
                GeminiResult.Success("Varsayılan yanıt", interactionId = null, isDemoMode = true)
            }
        }

        override fun hasLiveApiKey(): Boolean = apiKeyProvider.hasApiKey()
    }
}
