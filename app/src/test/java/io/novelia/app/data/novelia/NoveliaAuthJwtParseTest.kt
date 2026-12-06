package io.novelia.app.data.novelia

import io.novelia.app.data.novelia.auth.NoveliaJwtClaims
import io.novelia.app.domain.novelia.NoveliaUserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class NoveliaAuthJwtParseTest {

    @Test
    fun `looksLikeJwt accepts three segment tokens`() {
        assertTrue(NoveliaAuthRepositoryImpl.looksLikeJwt("aaa.bbb.ccc"))
    }

    @Test
    fun `jwtSubject reads sub claim`() {
        val header = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"alg":"HS256"}""".toByteArray())
        val payload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"sub":"alice","role":"member"}""".toByteArray())
        val token = "$header.$payload.sig"
        assertEquals("alice", NoveliaAuthRepositoryImpl.jwtSubject(token))
    }

    @Test
    fun `parse reads uid role creation and expiration claims`() {
        val token = token(
            """{"uid":"42","sub":"alice","role":"trusted","crat":1700000000,"iat":1700000100,"exp":2700000000}""",
        )

        val claims = NoveliaJwtClaims.parse(token)!!

        assertEquals("42", claims.userId)
        assertEquals("alice", claims.subject)
        assertEquals(NoveliaUserRole.Trusted, claims.role)
        assertEquals(1_700_000_000_000L, claims.createdAtMillis)
        assertEquals(2_700_000_000_000L, claims.expiresAtMillis)
    }

    @Test
    fun `malformed jwt returns null`() {
        assertNull(NoveliaJwtClaims.parse("not-a-jwt"))
        assertNull(NoveliaJwtClaims.parse("a.%%%.c"))
    }

    private fun token(payload: String): String {
        val header = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"alg":"HS256"}""".toByteArray())
        val encodedPayload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(payload.toByteArray())
        return "$header.$encodedPayload.sig"
    }
}
