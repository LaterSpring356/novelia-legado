package io.novelia.app.ui.book.info.comment

import io.novelia.app.data.novelia.forum.InMemoryForumBlacklistStore
import io.novelia.app.data.novelia.forum.NoveliaForumWriteGuard
import io.novelia.app.domain.novelia.ForumArticle
import io.novelia.app.domain.novelia.ForumArticleDetail
import io.novelia.app.domain.novelia.ForumComment
import io.novelia.app.domain.novelia.ForumListFilter
import io.novelia.app.domain.novelia.ForumTag
import io.novelia.app.domain.novelia.NoveliaForumRepository
import io.novelia.app.domain.novelia.NoveliaCapabilities
import io.novelia.app.domain.novelia.NoveliaPage
import io.novelia.app.domain.novelia.NoveliaSession
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.novelia.NoveliaUser
import io.novelia.app.domain.novelia.NoveliaUserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WebNovelCommentViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private var writeGuardBeforeTest = true

    @Before
    fun setUp() {
        writeGuardBeforeTest = NoveliaForumWriteGuard.enabled
        NoveliaForumWriteGuard.enabled = true
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        NoveliaForumWriteGuard.enabled = writeGuardBeforeTest
        Dispatchers.resetMain()
    }

    @Test
    fun `open comment requires login when anonymous`() = runTest(testDispatcher) {
        val vm = viewModel(loggedIn = false)
        val effect = async { vm.effects.first() }

        vm.onIntent(WebNovelCommentIntent.OpenComment)
        advanceUntilIdle()

        assertEquals("bookInfo", (effect.await() as WebNovelCommentEffect.RequireLogin).returnTarget)
    }

    @Test
    fun `open reply requires login when anonymous`() = runTest(testDispatcher) {
        val vm = viewModel(loggedIn = false)
        val effect = async { vm.effects.first() }

        vm.onIntent(WebNovelCommentIntent.OpenReply("comment-1", "alice"))
        advanceUntilIdle()

        assertTrue(effect.await() is WebNovelCommentEffect.RequireLogin)
    }

    @Test
    fun `open comment shows composer when logged in`() = runTest(testDispatcher) {
        val vm = viewModel(loggedIn = true)

        vm.onIntent(WebNovelCommentIntent.OpenComment)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.composing)
    }

    @Test
    fun `author edits a comment through the markdown composer`() = runTest(testDispatcher) {
        val repository = TestForumRepository()
        val vm = viewModel(loggedIn = true, repository = repository)
        vm.onIntent(WebNovelCommentIntent.Load("site-key"))
        advanceUntilIdle()

        vm.onIntent(WebNovelCommentIntent.EditComment("comment-1"))
        assertEquals("original body", vm.uiState.value.replyText)
        vm.onIntent(WebNovelCommentIntent.ReplyTextChanged(androidx.compose.ui.text.input.TextFieldValue("edited body")))
        vm.onIntent(WebNovelCommentIntent.SubmitCompose)
        advanceUntilIdle()

        assertEquals("comment-1", repository.updatedId)
        assertEquals("edited body", repository.updatedBody)
        assertFalse(vm.uiState.value.composing)
        assertEquals("edited body", vm.uiState.value.comments.single().content)
    }

    @Test
    fun `comment deletion waits for confirmation and marks deleted after success`() = runTest(testDispatcher) {
        val repository = TestForumRepository()
        val vm = viewModel(loggedIn = true, repository = repository)
        vm.onIntent(WebNovelCommentIntent.Load("site-key"))
        advanceUntilIdle()

        vm.onIntent(WebNovelCommentIntent.DeleteComment("comment-1"))
        assertTrue(repository.deletedId == null)
        assertEquals("comment-1", vm.uiState.value.pendingDeleteCommentId)
        vm.onIntent(WebNovelCommentIntent.ConfirmDeleteComment)
        advanceUntilIdle()

        assertEquals("comment-1", repository.deletedId)
        assertEquals(2, vm.uiState.value.comments.single().status)
        assertTrue(vm.uiState.value.comments.single().content.isEmpty())
    }

    private fun viewModel(
        loggedIn: Boolean,
        repository: NoveliaForumRepository = UnusedForumRepository(),
    ): WebNovelCommentViewModel =
        WebNovelCommentViewModel(
            repository = repository,
            blacklistStore = InMemoryForumBlacklistStore(),
            sessionGateway = SessionGateway(loggedIn),
        )

    private class SessionGateway(private val loggedIn: Boolean) : NoveliaSessionGateway {
        private val session = NoveliaSession(
            accessToken = "token",
            user = NoveliaUser(
                id = "1",
                username = "alice",
                role = NoveliaUserRole.Member,
                createdAtMillis = System.currentTimeMillis() - NoveliaCapabilities.ACCOUNT_AGE_MILLIS,
            ),
        )

        override suspend fun getSession(): NoveliaSession? =
            if (loggedIn) session else null

        override fun observeSession(): Flow<NoveliaSession?> =
            flowOf(if (loggedIn) session else null)
    }

    private open class UnusedForumRepository : NoveliaForumRepository {
        override suspend fun listArticles(
            page: Int,
            category: String,
            filter: ForumListFilter,
            force: Boolean,
        ): NoveliaPage<ForumArticle> = unused()

        override suspend fun categoryTags(category: String): List<ForumTag> = unused()
        override suspend fun getArticle(id: String, page: Int, force: Boolean): ForumArticleDetail = unused()
        override suspend fun listComments(articleId: String, page: Int): NoveliaPage<ForumComment> = unused()
        override suspend fun listReplies(articleId: String, rootId: String, page: Int): NoveliaPage<ForumComment> = unused()
        override suspend fun listCommentsBySite(site: String, page: Int): NoveliaPage<ForumComment> = unused()
        override suspend fun createArticle(category: String, title: String, body: String): String = unused()
        override suspend fun updateArticle(id: String, title: String, body: String, category: String) = unused()
        override suspend fun deleteArticle(id: String) = unused()
        override suspend fun setFavorite(id: String, favorited: Boolean) = unused()
        override suspend fun listMyArticles(page: Int): NoveliaPage<ForumArticle> = unused()
        override suspend fun listFavoriteArticles(page: Int): NoveliaPage<ForumArticle> = unused()
        override suspend fun listBlockedUserIds(): Set<String> = unused()
        override suspend fun setBlockedUser(userId: String, blocked: Boolean) = unused()
        override suspend fun createComment(articleId: String, body: String, parentId: String?): String = unused()
        override suspend fun createCommentBySite(site: String, body: String, parentId: String?): String = unused()
        override suspend fun updateComment(id: String, body: String) = unused()
        override suspend fun deleteComment(id: String) = unused()
        override suspend fun updateCommentBySite(id: String, body: String) {
            unused()
        }
        override suspend fun deleteCommentBySite(id: String) {
            unused()
        }

        private fun unused(): Nothing = error("not used by this test")
    }

    private class TestForumRepository : UnusedForumRepository() {
        private var comments = listOf(
            ForumComment(
                id = "comment-1",
                authorId = "1",
                authorName = "alice",
                content = "original body",
                createdAt = System.currentTimeMillis() - 1_000,
            ),
        )
        var updatedId: String? = null
        var updatedBody: String? = null
        var deletedId: String? = null

        override suspend fun listCommentsBySite(site: String, page: Int) =
            NoveliaPage(items = comments, pageNumber = page, total = comments.size)

        override suspend fun updateCommentBySite(id: String, body: String) {
            updatedId = id
            updatedBody = body
            comments = comments.map { if (it.id == id) it.copy(content = body) else it }
        }

        override suspend fun deleteCommentBySite(id: String) {
            deletedId = id
            comments = comments.map { if (it.id == id) it.copy(content = "", status = 2) else it }
        }
    }
}
