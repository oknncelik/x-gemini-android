package com.example.xgemini.data

import com.example.xgemini.model.HomeFeedTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class XOAuthClientTest {

    @Test
    fun buildBasicAuthHeader_encodesClientIdAndSecret() {
        val header = XOAuthClient.buildBasicAuthHeader("cid", "sec")
        assertEquals("Basic Y2lkOnNlYw==", header)
    }

    @Test
    fun buildTokenFormBody_supportsPublicAndConfidentialClients() {
        val publicBody = XOAuthClient.buildTokenFormBody(
            clientId = "client_1",
            code = "auth_code_99",
            codeVerifier = "verifier_abc",
            includeClientId = true
        )
        assertTrue(publicBody.contains("code=auth_code_99"))
        assertTrue(publicBody.contains("grant_type=authorization_code"))
        assertTrue(publicBody.contains("client_id=client_1"))
        assertTrue(publicBody.contains("redirect_uri=xgemini%3A%2F%2Fauth%2Fx%2Fcallback"))
        assertTrue(publicBody.contains("code_verifier=verifier_abc"))

        val confidentialBody = XOAuthClient.buildTokenFormBody(
            clientId = "client_1",
            code = "auth_code_99",
            codeVerifier = "verifier_abc",
            includeClientId = false
        )
        assertFalse(confidentialBody.contains("client_id="))
    }

    @Test
    fun buildRefreshFormBody_supportsPublicAndConfidentialClients() {
        val publicBody = XOAuthClient.buildRefreshFormBody("client_1", "ref_tok", includeClientId = true)
        assertTrue(publicBody.contains("grant_type=refresh_token"))
        assertTrue(publicBody.contains("refresh_token=ref_tok"))
        assertTrue(publicBody.contains("client_id=client_1"))

        val confidentialBody = XOAuthClient.buildRefreshFormBody("client_1", "ref_tok", includeClientId = false)
        assertTrue(confidentialBody.contains("grant_type=refresh_token"))
        assertFalse(confidentialBody.contains("client_id="))
    }

    @Test
    fun buildTimelineUrl_buildsAllThreeTabsAndPaginationToken() {
        val home = XOAuthClient.buildTimelineUrl(HomeFeedTab.HOME_TIMELINE, "42")
        assertTrue(home.startsWith("https://api.x.com/2/users/42/timelines/reverse_chronological?"))
        assertTrue(home.contains("max_results=20"))
        assertTrue(home.contains("expansions=author_id"))
        assertFalse(home.contains("pagination_token="))

        val myPosts = XOAuthClient.buildTimelineUrl(HomeFeedTab.MY_POSTS, "42", "tok+1")
        assertTrue(myPosts.startsWith("https://api.x.com/2/users/42/tweets?"))
        assertTrue(myPosts.contains("pagination_token=tok%2B1"))

        val bookmarks = XOAuthClient.buildTimelineUrl(HomeFeedTab.BOOKMARKS, "42")
        assertTrue(bookmarks.startsWith("https://api.x.com/2/users/42/bookmarks?"))
    }

    @Test
    fun parseTokenResponse_extractsAccessAndRefreshTokens() {
        val parsed = XOAuthClient.parseTokenResponse(
            """{"token_type":"bearer","access_token":"tok_a","refresh_token":"tok_r"}"""
        )
        assertNotNull(parsed)
        assertEquals("tok_a", parsed?.first)
        assertEquals("tok_r", parsed?.second)

        assertNull(XOAuthClient.parseTokenResponse("""{"error":"invalid_grant"}"""))
    }

    @Test
    fun parseUserMeResponse_buildsRealOAuthSession() {
        val raw = """
            {
              "data": {
                "id": "42",
                "name": "Okan Çelik",
                "username": "oknncelik",
                "verified": true
              }
            }
        """.trimIndent()

        val session = XOAuthClient.parseUserMeResponse(
            responseBody = raw,
            accessToken = "acc_1",
            refreshToken = "ref_1"
        )
        assertNotNull(session)
        assertEquals("42", session?.userId)
        assertEquals("Okan Çelik", session?.displayName)
        assertEquals("@oknncelik", session?.handle)
        assertEquals("OÇ", session?.avatarInitials)
        assertTrue(session?.isVerified == true)
        assertEquals("acc_1", session?.accessToken)
        assertEquals("ref_1", session?.refreshToken)
    }

    @Test
    fun parseTimelinePage_usesRawTweetIdsParsesNextTokenAndRelativeTime() {
        val nowMillis = Instant.parse("2026-12-26T12:00:00Z").toEpochMilli()
        val raw = """
            {
              "data": [
                {
                  "id": "189999000111",
                  "text": "Canlı X gönderisi!",
                  "author_id": "7",
                  "created_at": "2026-12-26T11:45:00.000Z",
                  "public_metrics": {
                    "retweet_count": 3,
                    "reply_count": 2,
                    "like_count": 15,
                    "impression_count": 250
                  }
                }
              ],
              "includes": {
                "users": [
                  {
                    "id": "7",
                    "name": "Selin Kaya",
                    "username": "selinkaya_dev",
                    "verified": true
                  }
                ]
              },
              "meta": {
                "next_token": "page_2_token"
              }
            }
        """.trimIndent()

        val (posts, nextToken) = XOAuthClient.parseTimelinePage(
            responseBody = raw,
            markBookmarked = true,
            nowEpochMillis = nowMillis
        )
        assertEquals("page_2_token", nextToken)
        assertEquals(1, posts.size)
        val post = posts.first()
        assertEquals("189999000111", post.id)
        assertEquals("Selin Kaya", post.authorName)
        assertEquals("@selinkaya_dev", post.authorHandle)
        assertEquals("SK", post.avatarInitials)
        assertEquals("15d", post.timeAgo)
        assertEquals("Canlı X gönderisi!", post.content)
        assertEquals(3, post.repostCount)
        assertEquals(2, post.replyCount)
        assertEquals(15, post.likeCount)
        assertEquals(250, post.viewCount)
        assertTrue(post.isBookmarked)
    }

    @Test
    fun parseCreatedTweetId_andExtractXApiErrorMessage() {
        assertEquals("777888", XOAuthClient.parseCreatedTweetId("""{"data":{"id":"777888","text":"hi"}}"""))
        assertNull(XOAuthClient.parseCreatedTweetId("""{"errors":[]}"""))

        val err402 = XOAuthClient.extractXApiErrorMessage(402, """{"detail":"Credits required"}""")
        assertTrue(err402.contains("402"))
        assertTrue(err402.contains("Credits required"))
        assertTrue(err402.contains("console.x.com"))
    }
}
