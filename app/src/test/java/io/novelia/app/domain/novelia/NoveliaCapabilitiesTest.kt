package io.novelia.app.domain.novelia

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoveliaCapabilitiesTest {

    private val now = 2_000_000_000_000L

    @Test
    fun `role and account age gate novel and nsfw access`() {
        val accountCreated = now - NoveliaCapabilities.ACCOUNT_AGE_MILLIS

        assertFalse(capabilities(NoveliaUserRole.Banned, accountCreated).hasNsfwAccess)
        assertFalse(capabilities(NoveliaUserRole.Restricted, accountCreated).hasNovelAccess)
        assertTrue(capabilities(NoveliaUserRole.Restricted, accountCreated).hasNsfwAccess)
        assertTrue(capabilities(NoveliaUserRole.Member, accountCreated).hasNovelAccess)
        assertFalse(capabilities(NoveliaUserRole.Member, now - 1).hasNovelAccess)
        assertTrue(capabilities(NoveliaUserRole.Admin, accountCreated).isAdmin)
    }

    @Test
    fun `unknown role missing age and expired session fail closed`() {
        val oldEnough = now - NoveliaCapabilities.ACCOUNT_AGE_MILLIS
        assertFalse(capabilities(NoveliaUserRole.Unknown, oldEnough).hasNovelAccess)
        assertFalse(capabilities(NoveliaUserRole.Member, null).hasNovelAccess)
        assertFalse(capabilities(NoveliaUserRole.Admin, oldEnough, now).isSignedIn)
    }

    @Test
    fun `missing legacy claims defer write denial to server`() {
        assertTrue(NoveliaCapabilities.mayAttemptWrite(null, null, now))
        assertTrue(
            NoveliaCapabilities.mayAttemptWrite(
                NoveliaUser(username = "legacy"),
                null,
                now,
            )
        )
    }

    private fun capabilities(
        role: NoveliaUserRole,
        createdAtMillis: Long?,
        expiresAtMillis: Long? = null,
    ) = NoveliaCapabilities.from(
        user = NoveliaUser(username = "alice", role = role, createdAtMillis = createdAtMillis),
        expiresAtMillis = expiresAtMillis,
        nowMillis = now,
    )
}
