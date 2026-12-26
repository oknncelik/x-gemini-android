package com.example.xgemini.data

import com.example.xgemini.model.XAuthMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class XOAuthClientTest {

    @Test
    fun buildTokenFormBody_encodesPkceParameters() {
        val body = XOAuthClient.buildTokenFormBody(
            clientId = "client_1",
            code = "auth_code_99",
            codeVerifier = "verifier_abc"
        )

        assertTrue(body.contains("code=auth_code_99"))
        assertTrue(body.contains("grant_type=authorization_code"))
        assertTrue(body.contains("client_id=client_1"))
        assertTrue(body.contains("redirect_uri=xgemini%3A%2F%2Fauth%2Fx%2Fcallback"))
        assertTrue(body.contains("code_verifier=verifier_abc"))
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
    fun parseUserMeResponse_buildsOAuthSession() {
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
        assertEquals(XAuthMode.OAUTH, session?.mode)
        assertEquals("Okan Çelik", session?.displayName)
        assertEquals("@oknncelik", session?.handle)
        assertEquals("OÇ", session?.avatarInitials)
        assertEquals("42", session?.userId)
        assertTrue(session?.isVerified == true)
        assertEquals("acc_1", session?.accessToken)
        assertEquals("ref_1", session?.refreshToken)
    }

    @Test
    fun parseTimelineResponse_mapsTweetsAndIncludesUsers() {
        val raw = """
            {
              "data": [
                {
                  "id": "101",
                  "text": "Merhaba X!",
                  "author_id": "7",
                  "created_at": "2026-12-26T10:00:00.000Z",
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
              }
            }
        """.trimIndent()

        val posts = XOAuthClient.parseTimelineResponse(raw)
        assertEquals(1, posts.size)
        val post = posts.first()
        assertEquals("x_101", post.id)
        assertEquals("Selin Kaya", post.authorName)
        assertEquals("@selinkaya_dev", post.authorHandle)
        assertEquals("SK", post.avatarInitials)
        assertEquals("Merhaba X!", post.content)
        assertEquals(3, post.repostCount)
        assertEquals(2, post.replyCount)
        assertEquals(15, post.likeCount)
        assertEquals(250, post.viewCount)
    }
}
