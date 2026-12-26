package com.example.xgemini.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class XOAuthPkceTest {

    @Test
    fun generateCodeVerifier_returnsUrlSafeNonEmptyString() {
        val v1 = XOAuthPkce.generateCodeVerifier()
        val v2 = XOAuthPkce.generateCodeVerifier()

        assertTrue(v1.length in 43..128)
        assertNotEquals(v1, v2)
        assertTrue(v1.matches(Regex("^[A-Za-z0-9\\-_]+$")))
    }

    @Test
    fun generateCodeChallenge_matchesRfc7636TestVector() {
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val expectedChallenge = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
        assertEquals(expectedChallenge, XOAuthPkce.generateCodeChallenge(verifier))
    }

    @Test
    fun buildAuthorizationUrl_encodesAllRequiredOAuthParamsAndScopes() {
        val url = XOAuthPkce.buildAuthorizationUrl(
            clientId = "my_client_id",
            state = "state_123",
            codeChallenge = "challenge_xyz"
        )

        assertTrue(url.startsWith("https://x.com/i/oauth2/authorize?"))
        assertTrue(url.contains("response_type=code"))
        assertTrue(url.contains("client_id=my_client_id"))
        assertTrue(url.contains("redirect_uri=xgemini%3A%2F%2Fauth%2Fx%2Fcallback"))
        assertTrue(
            url.contains("scope=tweet.read%20tweet.write%20users.read%20bookmark.read%20bookmark.write%20offline.access")
        )
        assertFalse(url.contains("like.write"))
        assertTrue(url.contains("state=state_123"))
        assertTrue(url.contains("code_challenge=challenge_xyz"))
        assertTrue(url.contains("code_challenge_method=S256"))
    }

    @Test
    fun parseCallbackQuery_parsesSuccessAndErrorQueries() {
        val success = XOAuthPkce.parseCallbackQuery("code=abc123&state=st_456")
        assertEquals("abc123", success.code)
        assertEquals("st_456", success.state)
        assertNull(success.error)

        val err = XOAuthPkce.parseCallbackQuery("?error=access_denied&error_description=User+cancelled&state=st_456")
        assertNull(err.code)
        assertEquals("st_456", err.state)
        assertEquals("access_denied", err.error)
        assertEquals("User cancelled", err.errorDescription)
    }
}
