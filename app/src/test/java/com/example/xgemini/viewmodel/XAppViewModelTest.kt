package com.example.xgemini.viewmodel

import com.example.xgemini.data.ApiKeyProvider
import com.example.xgemini.data.AuthSessionProvider
import com.example.xgemini.data.GeminiRepository
import com.example.xgemini.data.GeminiResult
import com.example.xgemini.data.GeminiVerificationResult
import com.example.xgemini.data.XAuthRepository
import com.example.xgemini.data.XOAuthPkce
import com.example.xgemini.data.XProfileResult
import com.example.xgemini.data.XTimelineResult
import com.example.xgemini.model.AppTab
import com.example.xgemini.model.GeminiAuthMode
import com.example.xgemini.model.MessageRole
import com.example.xgemini.model.PendingXOAuthRequest
import com.example.xgemini.model.Post
import com.example.xgemini.model.XAccountSession
import com.example.xgemini.model.XAuthMode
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
    private lateinit var fakeAuthStore: FakeAuthSessionProvider
    private lateinit var fakeXAuthRepository: FakeXAuthRepository
    private lateinit var fakeRepository: FakeGeminiRepository
    private lateinit var viewModel: XAppViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeApiKeyProvider = FakeApiKeyProvider()
        fakeAuthStore = FakeAuthSessionProvider()
        fakeXAuthRepository = FakeXAuthRepository()
        fakeRepository = FakeGeminiRepository(fakeApiKeyProvider)
        viewModel = XAppViewModel(
            repository = fakeRepository,
            apiKeyProvider = fakeApiKeyProvider,
            authSessionProvider = fakeAuthStore,
            xAuthRepository = fakeXAuthRepository
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun freshStart_requiresStartupLogin() {
        val state = viewModel.uiState.value
        assertFalse(state.isXLoggedIn)
        assertFalse(state.isGeminiConnected)
        assertTrue(state.isStartupLoginRequired)
        assertEquals(0, state.loginStep)
    }

    @Test
    fun localXLoginAndDemoGemini_completesStartupGate() {
        viewModel.loginWithLocalXAccount("Okan Çelik", "oknncelik", "1234")
        assertTrue(viewModel.uiState.value.isXLoggedIn)
        assertEquals("@oknncelik", viewModel.uiState.value.xSession?.handle)
        assertEquals(XAuthMode.LOCAL, viewModel.uiState.value.xSession?.mode)
        assertEquals(1, viewModel.uiState.value.loginStep)
        assertTrue(viewModel.uiState.value.isStartupLoginRequired)

        viewModel.continueGeminiInDemoMode()
        assertEquals(GeminiAuthMode.DEMO, viewModel.uiState.value.geminiAuthMode)
        assertFalse(viewModel.uiState.value.isStartupLoginRequired)
    }

    @Test
    fun xOAuthFlow_rejectsStateMismatchAndAcceptsValidCallback() = runTest {
        viewModel.startXOAuthLogin("client_xyz")
        val launchUrl = viewModel.uiState.value.pendingBrowserUrl
        assertNotNull(launchUrl)
        assertTrue(launchUrl!!.startsWith("https://x.com/i/oauth2/authorize?"))
        val pending = fakeAuthStore.getPendingXOAuth()
        assertNotNull(pending)

        viewModel.consumePendingBrowserUrl()
        assertNull(viewModel.uiState.value.pendingBrowserUrl)

        // CSRF mismatch rejected
        viewModel.handleXOAuthCallbackQuery("code=abc&state=wrong_state")
        assertFalse(viewModel.uiState.value.isXLoggedIn)
        assertNotNull(viewModel.uiState.value.xAuthError)

        // Restart valid flow
        viewModel.startXOAuthLogin("client_xyz")
        val validState = fakeAuthStore.getPendingXOAuth()!!.state
        val oauthSession = XAccountSession(
            mode = XAuthMode.OAUTH,
            displayName = "Okan Çelik",
            handle = "@oknncelik",
            avatarInitials = "OÇ",
            userId = "u_1",
            isVerified = true,
            accessToken = "tok_123"
        )
        fakeXAuthRepository.nextProfileResult = XProfileResult.Success(oauthSession)
        fakeXAuthRepository.nextTimelineResult = XTimelineResult.Unavailable("Free tier")

        viewModel.handleXOAuthCallbackQuery("code=real_code&state=$validState")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isXLoggedIn)
        assertEquals(XAuthMode.OAUTH, viewModel.uiState.value.xSession?.mode)
        assertEquals("u_1", viewModel.uiState.value.xSession?.userId)
        assertEquals(1, viewModel.uiState.value.loginStep)
        assertEquals("Free tier", viewModel.uiState.value.xTimelineNotice)
        assertTrue(XOAuthPkce.REDIRECT_URI.startsWith("xgemini://"))
    }

    @Test
    fun verifyAndConnectGemini_handlesSuccessAndFailure() = runTest {
        viewModel.loginWithLocalXAccount("Okan Çelik", "@oknncelik", "1234")

        fakeRepository.nextVerificationResult = GeminiVerificationResult.Error("API anahtarı geçersiz")
        viewModel.verifyAndConnectGemini("bad_key")
        advanceUntilIdle()

        assertEquals(GeminiAuthMode.NONE, viewModel.uiState.value.geminiAuthMode)
        assertEquals("API anahtarı geçersiz", viewModel.uiState.value.geminiVerifyError)
        assertFalse(viewModel.uiState.value.hasLiveApiKey)

        fakeRepository.nextVerificationResult = GeminiVerificationResult.Success("gemini-helium")
        viewModel.verifyAndConnectGemini("good_key")
        advanceUntilIdle()

        assertEquals(GeminiAuthMode.LIVE, viewModel.uiState.value.geminiAuthMode)
        assertTrue(viewModel.uiState.value.hasLiveApiKey)
        assertFalse(viewModel.uiState.value.isStartupLoginRequired)
        assertEquals("good_key", fakeApiKeyProvider.getApiKey())
    }

    @Test
    fun logoutXAndLogoutAll_resetSessionsAndStartupGate() = runTest {
        viewModel.loginWithLocalXAccount("Okan Çelik", "@oknncelik", "1234")
        fakeRepository.nextVerificationResult = GeminiVerificationResult.Success("gemini-helium")
        viewModel.verifyAndConnectGemini("good_key")
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isStartupLoginRequired)

        viewModel.logoutX()
        assertFalse(viewModel.uiState.value.isXLoggedIn)
        assertEquals(GeminiAuthMode.LIVE, viewModel.uiState.value.geminiAuthMode)
        assertTrue(viewModel.uiState.value.isStartupLoginRequired)
        assertEquals(0, viewModel.uiState.value.loginStep)

        viewModel.loginWithLocalXAccount("Okan Çelik", "@oknncelik", "1234")
        viewModel.logoutAll()
        assertFalse(viewModel.uiState.value.isXLoggedIn)
        assertEquals(GeminiAuthMode.NONE, viewModel.uiState.value.geminiAuthMode)
        assertFalse(viewModel.uiState.value.hasLiveApiKey)
        assertTrue(viewModel.uiState.value.isStartupLoginRequired)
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
    fun createPost_usesSignedInXProfileAndPrependsToFeed() {
        viewModel.loginWithLocalXAccount("Deniz Aksoy", "@deniz_dev", "1234")
        val initialSize = viewModel.uiState.value.posts.size
        viewModel.selectTab(AppTab.GEMINI)
        viewModel.openComposeDialog()
        assertTrue(viewModel.uiState.value.isComposeDialogOpen)

        viewModel.createPost("Yeni bir test gönderisi!")

        val state = viewModel.uiState.value
        assertFalse(state.isComposeDialogOpen)
        assertEquals(AppTab.HOME, state.selectedTab)
        assertEquals(initialSize + 1, state.posts.size)
        val created = state.posts.first()
        assertEquals("Yeni bir test gönderisi!", created.content)
        assertEquals("Deniz Aksoy", created.authorName)
        assertEquals("@deniz_dev", created.authorHandle)
        assertEquals("DA", created.avatarInitials)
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
    fun saveApiKey_updatesHasLiveApiKeyAndAuthMode() {
        assertFalse(viewModel.uiState.value.hasLiveApiKey)
        viewModel.openApiKeyDialog()
        assertTrue(viewModel.uiState.value.isApiKeyDialogOpen)

        viewModel.saveApiKey("test-key-123")
        assertTrue(viewModel.uiState.value.hasLiveApiKey)
        assertEquals(GeminiAuthMode.LIVE, viewModel.uiState.value.geminiAuthMode)
        assertFalse(viewModel.uiState.value.isApiKeyDialogOpen)
        assertNotNull(viewModel.currentSavedApiKey())

        viewModel.saveApiKey("")
        assertFalse(viewModel.uiState.value.hasLiveApiKey)
        assertEquals(GeminiAuthMode.DEMO, viewModel.uiState.value.geminiAuthMode)
    }

    private class FakeApiKeyProvider : ApiKeyProvider {
        private var key: String = ""
        override fun getApiKey(): String = key
        override fun saveApiKey(key: String) {
            this.key = key.trim()
        }
    }

    private class FakeAuthSessionProvider : AuthSessionProvider {
        private var session: XAccountSession? = null
        private var clientId: String = ""
        private var pending: PendingXOAuthRequest? = null
        private var geminiMode: GeminiAuthMode = GeminiAuthMode.NONE

        override fun getXSession(): XAccountSession? = session
        override fun saveXSession(session: XAccountSession) {
            this.session = session
        }

        override fun clearXSession() {
            session = null
        }

        override fun getSavedXClientId(): String = clientId
        override fun saveXClientId(clientId: String) {
            this.clientId = clientId.trim()
        }

        override fun savePendingXOAuth(request: PendingXOAuthRequest) {
            pending = request
        }

        override fun getPendingXOAuth(): PendingXOAuthRequest? = pending
        override fun clearPendingXOAuth() {
            pending = null
        }

        override fun getGeminiAuthMode(): GeminiAuthMode = geminiMode
        override fun saveGeminiAuthMode(mode: GeminiAuthMode) {
            geminiMode = mode
        }
    }

    private class FakeXAuthRepository : XAuthRepository {
        var nextProfileResult: XProfileResult = XProfileResult.Error("Unset")
        var nextTimelineResult: XTimelineResult = XTimelineResult.Unavailable("Unset")

        override suspend fun exchangeCodeAndFetchProfile(
            clientId: String,
            code: String,
            codeVerifier: String
        ): XProfileResult = nextProfileResult

        override suspend fun fetchHomeTimeline(
            userId: String,
            accessToken: String
        ): XTimelineResult = nextTimelineResult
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
        var nextVerificationResult: GeminiVerificationResult =
            GeminiVerificationResult.Success("gemini-helium")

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

        override suspend fun verifyApiKey(apiKey: String): GeminiVerificationResult =
            nextVerificationResult

        override fun hasLiveApiKey(): Boolean = apiKeyProvider.hasApiKey()
    }
}
