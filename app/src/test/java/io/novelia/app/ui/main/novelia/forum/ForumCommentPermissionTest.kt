package io.novelia.app.ui.main.novelia.forum

import io.novelia.app.domain.novelia.ForumComment
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForumCommentPermissionTest {

    private val createdAt = 1_000_000L

    @Test
    fun `author can edit within twenty minutes but not after`() {
        val comment = ForumComment(
            id = "1",
            authorId = "42",
            authorName = "alice",
            createdAt = createdAt,
        )

        assertTrue(canEditComment(comment, "42", "alice", false, createdAt + 1))
        assertTrue(
            canEditComment(
                comment,
                "42",
                "alice",
                false,
                createdAt + COMMENT_AUTHOR_EDIT_WINDOW_MS,
            )
        )
        assertFalse(
            canEditComment(
                comment,
                "42",
                "alice",
                false,
                createdAt + COMMENT_AUTHOR_EDIT_WINDOW_MS + 1,
            )
        )
    }

    @Test
    fun `admin can edit and unrelated user cannot`() {
        val comment = ForumComment(
            id = "1",
            authorId = "42",
            authorName = "alice",
            createdAt = createdAt,
        )

        assertTrue(canEditComment(comment, "7", "admin", true, Long.MAX_VALUE))
        assertFalse(canEditComment(comment, "7", "bob", false, createdAt + 1))
    }
}
