package com.example.xgemini.viewmodel

import com.example.xgemini.data.ApiKeyProvider
import com.example.xgemini.data.AuthSessionProvider
import com.example.xgemini.data.GeminiRepository
import com.example.xgemini.data.GeminiResult
import com.example.xgemini.data.GeminiVerificationResult
import com.example.xgemini.data.XActionResult
import com.example.xgemini.data.XApiError
import com.example.xgemini.data.XAuthRepository
import com.example.xgemini.data.XCreatePostResult
import com.example.xgemini.data.XProfileResult
import com.example.xgemini.data.XTimelinePageResult
import com.example.xgemini.data.XTokenRefreshResult
import com.example.xgemini.model.AppTab
import com.example.xgemini.model.GeminiAuthMode
import com.example.xgemini.model.HomeFeedTab
import com.example.xgemini.model.MessageRole
import com.example.xgemini.model.PendingXOAuthRequest
import com.example.xgemini.model.Post
import com.example.xgemini.model.XAccountSession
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

    private val sampleRealSession = XAccountSession(
        userId = "u_42",
        displayName = "Okan Çelik",
        handle = "@oknncelik",
        avatarInitials = "OÇ",
        isVerified = true,
        accessToken = "tok_1",
        refreshToken = "ref_1"
    )

    private fun samplePost(id: String, text: String = "Tweet $id") = Post(
        id = id,
        authorName = "Selin Kaya",
        authorHandle = "@selinkaya_dev",
        avatarInitials = "SK",
        avatarColorHex = 0xFF1D9BF0L,
        isVerified = true,
        timeAgo = "2d",
        content = text,
        replyCount = 1,
        repostCount = 4,
        likeCount = 10,
        viewCount = 100
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeApiKeyProvider = FakeApiKeyProvider()
        fakeAuthStore = FakeAuthSessionProvider()
        fakeXAuthRepository = FakeXAuthRepository()
        fakeRepository = FakeGeminiRepository(fakeApiKeyProvider)
        viewModel = createViewModel()
    }

    private fun createViewModel() = XAppViewModel(
        repository = fakeRepository,
        apiKeyProvider = fakeApiKeyProvider,
        authSessionProvider = fakeAuthStore,
        xAuthRepository = fakeXAuthRepository
    )

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun freshStart_requiresRealOAuthAndGeminiAndStartsWithEmptyFeed() {
        val state = viewModel.uiState.value
        assertFalse(state.isXLoggedIn)
        assertFalse(state.isGeminiConnected)
        assertTrue(state.isStartupLoginRequired)
        assertTrue(state.posts.isEmpty())
        assertEquals(0, state.loginStep)
    }

    @Test
    fun savedSessions_autoLoadHomeTimelineOnInit() = runTest {
        fakeAuthStore.saveXSession(sampleRealSession)
        fakeApiKeyProvider.saveApiKey("live_key")
        fakeAuthStore.saveGeminiAuthMode(GeminiAuthMode.LIVE)
        fakeXAuthRepository.timelineResponses.addLast(
            XTimelinePageResult.Success(listOf(samplePost("100")), nextToken = "next_1")
        )

        val vm = createViewModel()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isStartupLoginRequired)
        assertEquals(1, vm.uiState.value.posts.size)
        assertEquals("100", vm.uiState.value.posts.first().id)
        assertEquals("next_1", vm.uiState.value.nextPaginationToken)
    }

    @Test
    fun xOAuthFlow_rejectsStateMismatchAndLoadsTimelineOnValidCallback() = runTest {
        viewModel.startXOAuthLogin("client_xyz", "secret_xyz")
        val launchUrl = viewModel.uiState.value.pendingBrowserUrl
        assertNotNull(launchUrl)
        assertTrue(launchUrl!!.startsWith("https://x.com/i/oauth2/authorize?"))
        assertEquals("secret_xyz", fakeAuthStore.getPendingXOAuth()?.clientSecret)

        viewModel.consumePendingBrowserUrl()
        assertNull(viewModel.uiState.value.pendingBrowserUrl)

        viewModel.handleXOAuthCallbackQuery("code=abc&state=wrong_state")
        assertFalse(viewModel.uiState.value.isXLoggedIn)
        assertNotNull(viewModel.uiState.value.xAuthError)

        viewModel.startXOAuthLogin("client_xyz", "secret_xyz")
        val validState = fakeAuthStore.getPendingXOAuth()!!.state
        fakeXAuthRepository.nextProfileResult = XProfileResult.Success(sampleRealSession)
        fakeXAuthRepository.timelineResponses.addLast(
            XTimelinePageResult.Success(listOf(samplePost("101")), nextToken = null)
        )

        viewModel.handleXOAuthCallbackQuery("code=real_code&state=$validState")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isXLoggedIn)
        assertEquals("u_42", viewModel.uiState.value.xSession?.userId)
        assertEquals(1, viewModel.uiState.value.loginStep)
        assertEquals(1, viewModel.uiState.value.posts.size)
        assertEquals("101", viewModel.uiState.value.posts.first().id)
    }

    @Test
    fun selectFeedTab_andLoadMoreFeed_fetchPagesFromXApi() = runTest {
        signInBoth(initialPosts = listOf(samplePost("1")))

        fakeXAuthRepository.timelineResponses.addLast(
            XTimelinePageResult.Success(listOf(samplePost("2")), nextToken = "page_2")
        )
        fakeXAuthRepository.timelineResponses.addLast(
            XTimelinePageResult.Success(listOf(samplePost("3")), nextToken = null)
        )

        viewModel.selectFeedTab(HomeFeedTab.MY_POSTS)
        advanceUntilIdle()
        assertEquals(HomeFeedTab.MY_POSTS, viewModel.uiState.value.selectedFeedTab)
        assertEquals(listOf("2"), viewModel.uiState.value.posts.map { it.id })
        assertEquals("page_2", viewModel.uiState.value.nextPaginationToken)

        viewModel.loadMoreFeed()
        advanceUntilIdle()
        assertEquals(listOf("2", "3"), viewModel.uiState.value.posts.map { it.id })
        assertNull(viewModel.uiState.value.nextPaginationToken)
        assertEquals(HomeFeedTab.MY_POSTS, fakeXAuthRepository.timelineTabsRequested.last())
    }

    @Test
    fun unauthorizedTimeline_refreshesTokenRotatesAndRetriesOnce() = runTest {
        fakeAuthStore.saveXClientId("cid_1")
        fakeAuthStore.saveXSession(sampleRealSession)
        fakeApiKeyProvider.saveApiKey("live_key")
        fakeAuthStore.saveGeminiAuthMode(GeminiAuthMode.LIVE)

        fakeXAuthRepository.timelineResponses.addLast(
            XTimelinePageResult.Error(XApiError(401, "Expired", isUnauthorized = true))
        )
        fakeXAuthRepository.nextRefreshResult = XTokenRefreshResult.Success(
            accessToken = "tok_new",
            refreshToken = "ref_new"
        )
        fakeXAuthRepository.timelineResponses.addLast(
            XTimelinePageResult.Success(listOf(samplePost("200")), nextToken = null)
        )

        val vm = createViewModel()
        advanceUntilIdle()

        assertEquals("tok_new", vm.uiState.value.xSession?.accessToken)
        assertEquals("ref_new", vm.uiState.value.xSession?.refreshToken)
        assertEquals("tok_new", fakeAuthStore.getXSession()?.accessToken)
        assertEquals(listOf("200"), vm.uiState.value.posts.map { it.id })
        assertNull(vm.uiState.value.feedError)
    }

    @Test
    fun createPost_callsRealXApiAndPrependsCreatedPost() = runTest {
        signInBoth(initialPosts = listOf(samplePost("1")))

        fakeXAuthRepository.nextCreateResult = XCreatePostResult.Success(
            samplePost("999", "Gerçek gönderi!")
        )
        viewModel.selectTab(AppTab.GEMINI)
        viewModel.openComposeDialog()
        viewModel.createPost("Gerçek gönderi!")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isComposeDialogOpen)
        assertEquals(AppTab.HOME, viewModel.uiState.value.selectedTab)
        assertEquals("999", viewModel.uiState.value.posts.first().id)
        assertEquals("Gerçek gönderi!", viewModel.uiState.value.posts.first().content)
    }

    @Test
    fun toggleRepostAndBookmark_rollBackOnApiErrorAndLikeShowsHonestFeedback() = runTest {
        signInBoth(initialPosts = listOf(samplePost("1")))

        fakeXAuthRepository.nextActionResult = XActionResult.Error(XApiError(403, "Forbidden"))
        viewModel.toggleRepost("1")
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.posts.first().isReposted)
        assertEquals(4, viewModel.uiState.value.posts.first().repostCount)
        assertEquals("Forbidden", viewModel.uiState.value.actionFeedback)

        fakeXAuthRepository.nextActionResult = XActionResult.Success
        viewModel.toggleBookmark("1")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.posts.first().isBookmarked)

        viewModel.toggleLike("1")
        assertTrue(viewModel.uiState.value.actionFeedback?.contains("X self-serve API") == true)
    }

    @Test
    fun verifyAndConnectGemini_handlesSuccessFailureAndLogout() = runTest {
        viewModel.startXOAuthLogin("cid", "")
        val validState = fakeAuthStore.getPendingXOAuth()!!.state
        fakeXAuthRepository.nextProfileResult = XProfileResult.Success(sampleRealSession)
        fakeXAuthRepository.timelineResponses.addLast(XTimelinePageResult.Success(emptyList(), null))
        viewModel.handleXOAuthCallbackQuery("code=c&state=$validState")
        advanceUntilIdle()

        fakeRepository.nextVerificationResult = GeminiVerificationResult.Error("Geçersiz anahtar")
        viewModel.verifyAndConnectGemini("bad_key")
        advanceUntilIdle()
        assertEquals(GeminiAuthMode.NONE, viewModel.uiState.value.geminiAuthMode)
        assertEquals("Geçersiz anahtar", viewModel.uiState.value.geminiVerifyError)

        fakeRepository.nextVerificationResult = GeminiVerificationResult.Success("gemini-helium")
        viewModel.verifyAndConnectGemini("good_key")
        advanceUntilIdle()
        assertEquals(GeminiAuthMode.LIVE, viewModel.uiState.value.geminiAuthMode)
        assertTrue(viewModel.uiState.value.hasLiveApiKey)
        assertFalse(viewModel.uiState.value.isStartupLoginRequired)

        viewModel.logoutX()
        assertFalse(viewModel.uiState.value.isXLoggedIn)
        assertTrue(viewModel.uiState.value.posts.isEmpty())
        assertTrue(viewModel.uiState.value.isStartupLoginRequired)

        viewModel.logoutAll()
        assertEquals(GeminiAuthMode.NONE, viewModel.uiState.value.geminiAuthMode)
        assertFalse(viewModel.uiState.value.hasLiveApiKey)
    }

    @Test
    fun postGeminiSheet_andTabChat_chainPreviousInteractionId() = runTest {
        val post = samplePost("55")
        viewModel.openAskGeminiForPost(post)
        fakeRepository.nextResponses.addLast(GeminiResult.Success("İlk", "p1"))
        fakeRepository.nextResponses.addLast(GeminiResult.Success("İkinci", "p2"))

        viewModel.sendPostGeminiQuestion("Açıkla")
        advanceUntilIdle()
        viewModel.sendPostGeminiQuestion("Detay")
        advanceUntilIdle()

        assertEquals("p1", fakeRepository.calls[1].previousInteractionId)
        assertEquals(MessageRole.GEMINI, viewModel.uiState.value.postSheetMessages.last().role)

        fakeRepository.nextResponses.addLast(GeminiResult.Success("Selam", "t1"))
        fakeRepository.nextResponses.addLast(GeminiResult.Success("Devam", "t2"))
        viewModel.sendGeminiTabMessage("Merhaba")
        advanceUntilIdle()
        viewModel.sendGeminiTabMessage("Sonra")
        advanceUntilIdle()
        assertEquals("t1", fakeRepository.calls.last().previousInteractionId)

        viewModel.clearGeminiTabChat()
        assertTrue(viewModel.uiState.value.geminiChatMessages.isEmpty())
        assertNull(viewModel.uiState.value.geminiChatInteractionId)
    }

    private fun kotlinx.coroutines.test.TestScope.signInBoth(initialPosts: List<Post>) {
        fakeAuthStore.saveXClientId("cid")
        fakeAuthStore.saveXSession(sampleRealSession)
        fakeApiKeyProvider.saveApiKey("live_key")
        fakeAuthStore.saveGeminiAuthMode(GeminiAuthMode.LIVE)
        fakeXAuthRepository.timelineResponses.addLast(
            XTimelinePageResult.Success(initialPosts, nextToken = null)
        )
        viewModel = createViewModel()
        advanceUntilIdle()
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
        private var clientSecret: String = ""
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

        override fun getSavedXClientSecret(): String = clientSecret
        override fun saveXClientSecret(clientSecret: String) {
            this.clientSecret = clientSecret.trim()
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
        var nextRefreshResult: XTokenRefreshResult = XTokenRefreshResult.Error(XApiError(401, "No refresh"))
        val timelineResponses = ArrayDeque<XTimelinePageResult>()
        val timelineTabsRequested = mutableListOf<HomeFeedTab>()
        var nextCreateResult: XCreatePostResult = XCreatePostResult.Error(XApiError(403, "Unset"))
        var nextActionResult: XActionResult = XActionResult.Success

        override suspend fun exchangeCodeAndFetchProfile(
            clientId: String,
            clientSecret: String,
            code: String,
            codeVerifier: String
        ): XProfileResult = nextProfileResult

        override suspend fun refreshAccessToken(
            clientId: String,
            clientSecret: String,
            refreshToken: String
        ): XTokenRefreshResult = nextRefreshResult

        override suspend fun fetchTimeline(
            tab: HomeFeedTab,
            userId: String,
            accessToken: String,
            paginationToken: String?
        ): XTimelinePageResult {
            timelineTabsRequested.add(tab)
            return if (timelineResponses.isNotEmpty()) {
                timelineResponses.removeFirst()
            } else {
                XTimelinePageResult.Success(emptyList(), null)
            }
        }

        override suspend fun createPost(text: String, session: XAccountSession): XCreatePostResult =
            nextCreateResult

        override suspend fun setRepost(
            userId: String,
            tweetId: String,
            repost: Boolean,
            accessToken: String
        ): XActionResult = nextActionResult

        override suspend fun setBookmark(
            userId: String,
            tweetId: String,
            bookmark: Boolean,
            accessToken: String
        ): XActionResult = nextActionResult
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
                GeminiResult.Success("Varsayılan yanıt", interactionId = null)
            }
        }

        override suspend fun verifyApiKey(apiKey: String): GeminiVerificationResult =
            nextVerificationResult

        override fun hasLiveApiKey(): Boolean = apiKeyProvider.hasApiKey()
    }
}
