package io.novelia.app.ui.main.novelia.forum

import io.novelia.app.R
import io.novelia.app.data.novelia.forum.InMemoryForumBlacklistStore
import io.novelia.app.data.novelia.forum.InMemoryForumDraftStore
import io.novelia.app.data.novelia.forum.NoveliaForumWriteGuard
import io.novelia.app.domain.novelia.ForumArticle
import io.novelia.app.domain.novelia.ForumArticleDetail
import io.novelia.app.domain.novelia.ForumComment
import io.novelia.app.domain.novelia.NoveliaForumRepository
import io.novelia.app.domain.novelia.NoveliaPage
import io.novelia.app.domain.novelia.NoveliaSession
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.novelia.NoveliaUser
import io.novelia.app.ui.main.novelia.editor.PaletteActionIds
import androidx.compose.ui.text.input.TextFieldValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NoveliaForumDetailViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        NoveliaForumWriteGuard.enabled = false
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        NoveliaForumWriteGuard.enabled = false
    }

    @Test
    fun `reply requires login when anonymous`() = runTest(testDispatcher) {
        val vm = viewModel(loggedIn = false)
        vm.onIntent(NoveliaForumDetailIntent.Load("1"))
        advanceUntilIdle()
        val deferred = async { vm.effects.first() }
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.OpenReply("root", "alice"))
        advanceUntilIdle()
        assertTrue(deferred.await() is NoveliaForumDetailEffect.RequireLogin)
    }

    @Test
    fun `submit compose blocked by write guard`() = runTest(testDispatcher) {
        val vm = viewModel(loggedIn = true)
        vm.onIntent(NoveliaForumDetailIntent.Load("1"))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.OpenTopLevelComment)
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.ReplyTextChanged(TextFieldValue("hello")))
        val deferred = async { vm.effects.first { it is NoveliaForumDetailEffect.ShowToast } }
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.SubmitCompose)
        advanceUntilIdle()
        val toast = deferred.await() as NoveliaForumDetailEffect.ShowToast.Res
        // 文案已迁到资源 ID：纯 JVM 单测里 splitties appCtx 未初始化（见 NoveliaAuthContract 的规则），
        // 所以只断言走的是哪个资源，不断言具体文案。
        assertEquals(R.string.forum_write_disabled, toast.messageRes)
    }

    @Test
    fun `restores reply draft when reopening compose`() = runTest(testDispatcher) {
        val drafts = InMemoryForumDraftStore()
        drafts.saveDraft(
            NoveliaForumDetailViewModel.replyDraftKey("1", null),
            title = "",
            body = "saved draft",
        )
        val vm = viewModel(loggedIn = true, drafts = drafts)
        vm.onIntent(NoveliaForumDetailIntent.Load("1"))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.OpenTopLevelComment)
        advanceUntilIdle()
        assertEquals("saved draft", vm.uiState.value.replyText)
    }

    @Test
    fun `dismiss saves draft and reopen restores it`() = runTest(testDispatcher) {
        val drafts = InMemoryForumDraftStore()
        val vm = viewModel(loggedIn = true, drafts = drafts)
        vm.onIntent(NoveliaForumDetailIntent.Load("1"))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.OpenTopLevelComment)
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.ReplyTextChanged(TextFieldValue("work in progress")))
        advanceTimeBy(600)
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.DismissSheet)
        advanceUntilIdle()
        assertNull(vm.uiState.value.activeSheet)

        vm.onIntent(NoveliaForumDetailIntent.OpenTopLevelComment)
        advanceUntilIdle()
        assertEquals("work in progress", vm.uiState.value.replyText)
    }

    @Test
    fun `submit success clears draft`() = runTest(testDispatcher) {
        NoveliaForumWriteGuard.enabled = true
        val drafts = InMemoryForumDraftStore()
        val repo = RecordingDetailRepository()
        val vm = viewModel(loggedIn = true, drafts = drafts, repository = repo)
        vm.onIntent(NoveliaForumDetailIntent.Load("1"))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.OpenTopLevelComment)
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.ReplyTextChanged(TextFieldValue("hello world")))
        advanceTimeBy(600)
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.SubmitCompose)
        advanceUntilIdle()

        val key = NoveliaForumDetailViewModel.replyDraftKey("1", null)
        assertNull(drafts.observeDraft(key).first())
        assertNull(vm.uiState.value.activeSheet)
        assertEquals("hello world", repo.lastCreatedBody)
    }

    @Test
    fun `empty submit does not call repository`() = runTest(testDispatcher) {
        NoveliaForumWriteGuard.enabled = true
        val repo = RecordingDetailRepository()
        val vm = viewModel(loggedIn = true, repository = repo)
        vm.onIntent(NoveliaForumDetailIntent.Load("1"))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.OpenTopLevelComment)
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.SubmitCompose)
        advanceUntilIdle()
        assertEquals(ForumReplyError.Res(R.string.forum_reply_empty), vm.uiState.value.replyError)
        assertNull(repo.lastCreatedBody)
        assertTrue(vm.uiState.value.activeSheet is ForumDetailSheet.Compose)
    }

    @Test
    fun `compose mode switches to preview`() = runTest(testDispatcher) {
        val vm = viewModel(loggedIn = true)
        vm.onIntent(NoveliaForumDetailIntent.Load("1"))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.OpenTopLevelComment)
        advanceUntilIdle()
        assertEquals(ForumReplyComposeMode.Edit, vm.uiState.value.replyComposeMode)
        vm.onIntent(NoveliaForumDetailIntent.SetComposeMode(ForumReplyComposeMode.Preview))
        assertEquals(ForumReplyComposeMode.Preview, vm.uiState.value.replyComposeMode)
    }

    @Test
    fun `compose opens compact and can expand`() = runTest(testDispatcher) {
        val vm = viewModel(loggedIn = true)
        vm.onIntent(NoveliaForumDetailIntent.Load("1"))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.OpenTopLevelComment)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.replyComposerExpanded)
        vm.onIntent(NoveliaForumDetailIntent.SetReplyComposerExpanded(true))
        assertTrue(vm.uiState.value.replyComposerExpanded)
        vm.onIntent(NoveliaForumDetailIntent.SetReplyComposerExpanded(false))
        assertFalse(vm.uiState.value.replyComposerExpanded)
        assertEquals(ForumReplyComposeMode.Edit, vm.uiState.value.replyComposeMode)
    }

    @Test
    fun `open top level comment quotes article`() = runTest(testDispatcher) {
        val vm = viewModel(loggedIn = true)
        vm.onIntent(NoveliaForumDetailIntent.Load("1"))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.OpenTopLevelComment)
        advanceUntilIdle()
        val sheet = vm.uiState.value.activeSheet as ForumDetailSheet.Compose
        assertNull(sheet.parentId)
        assertEquals("me", sheet.replyToName)
        assertEquals("## hi", sheet.replyToContent)
        assertTrue(sheet.quotingArticle)
    }

    @Test
    fun `open reply quotes comment content`() = runTest(testDispatcher) {
        val vm = viewModel(loggedIn = true)
        vm.onIntent(NoveliaForumDetailIntent.Load("1"))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.OpenReply("root", "alice"))
        advanceUntilIdle()
        val sheet = vm.uiState.value.activeSheet as ForumDetailSheet.Compose
        assertEquals("root", sheet.parentId)
        assertEquals("alice", sheet.replyToName)
        assertEquals("root", sheet.replyToContent)
        assertFalse(sheet.quotingArticle)
    }

    @Test
    fun `open nested reply quotes nested comment`() = runTest(testDispatcher) {
        val vm = viewModel(loggedIn = true)
        vm.onIntent(NoveliaForumDetailIntent.Load("1"))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.OpenReply("child", "bob"))
        advanceUntilIdle()
        val sheet = vm.uiState.value.activeSheet as ForumDetailSheet.Compose
        assertEquals("child", sheet.parentId)
        assertEquals("bob", sheet.replyToName)
        assertEquals("child", sheet.replyToContent)
        assertFalse(sheet.quotingArticle)
    }

    @Test
    fun `apply palette inserts bold placeholder`() = runTest(testDispatcher) {
        val vm = viewModel(loggedIn = true)
        vm.onIntent(NoveliaForumDetailIntent.Load("1"))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.OpenTopLevelComment)
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.ApplyPalette(PaletteActionIds.Bold))
        assertEquals("**bold**", vm.uiState.value.replyText)
        assertEquals(ForumReplyComposeMode.Edit, vm.uiState.value.replyComposeMode)
    }

    @Test
    fun `canSubmitReply false when blank`() = runTest(testDispatcher) {
        val vm = viewModel(loggedIn = true)
        vm.onIntent(NoveliaForumDetailIntent.Load("1"))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.OpenTopLevelComment)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.canSubmitReply)
        vm.onIntent(NoveliaForumDetailIntent.ReplyTextChanged(TextFieldValue("x")))
        assertTrue(vm.uiState.value.canSubmitReply)
    }

    @Test
    fun `builds two level tree from a flat comment list`() = runTest(testDispatcher) {
        val vm = viewModel(loggedIn = true, repository = FlatCommentRepository())
        vm.onIntent(NoveliaForumDetailIntent.Load("1"))
        advanceUntilIdle()
        val top = vm.uiState.value.comments
        assertEquals(1, top.size)
        assertEquals("root", top.single().id)
        // 回复一律按 rootId 归并到顶层（含回复的回复）。
        assertEquals(listOf("child", "grandchild"), top.single().replies.map { it.id })
    }

    @Test
    fun `loads truncated replies when replyCount exceeds embedded`() = runTest(testDispatcher) {
        val repo = PagedReplyRepository()
        val vm = viewModel(loggedIn = true, repository = repo)
        vm.onIntent(NoveliaForumDetailIntent.Load("1"))
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.comments.single().replies.size)

        vm.onIntent(NoveliaForumDetailIntent.LoadMoreReplies("root"))
        advanceUntilIdle()

        val replies = vm.uiState.value.comments.single().replies.map { it.id }
        // 已嵌入的 root-child 不重复，补齐 tail。
        assertEquals(listOf("root-child", "tail"), replies)
        assertEquals(0, repo.lastReplyPage)
    }

    @Test
    fun `reply is attached to the root comment not the replied one`() = runTest(testDispatcher) {
        NoveliaForumWriteGuard.enabled = true
        val repo = RecordingDetailRepository()
        val vm = viewModel(loggedIn = true, repository = repo)
        vm.onIntent(NoveliaForumDetailIntent.Load("1"))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.OpenReply("child", "bob"))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumDetailIntent.ReplyTextChanged(TextFieldValue("hello")))
        vm.onIntent(NoveliaForumDetailIntent.SubmitCompose)
        advanceUntilIdle()
        // child 的 rootId 是 root → 发送时必须挂 root。
        assertEquals("root", repo.lastCreatedParentId)
    }

    @Test
    fun `author edit window is 20 minutes and admins are exempt`() {
        val created = 1_000_000L
        assertTrue(
            canAuthorEditArticle(true, isAdmin = false, createdAt = created, now = created + 19 * 60_000L)
        )
        assertFalse(
            canAuthorEditArticle(true, isAdmin = false, createdAt = created, now = created + 21 * 60_000L)
        )
        assertTrue(
            canAuthorEditArticle(true, isAdmin = true, createdAt = created, now = created + 10 * 24 * 3_600_000L)
        )
        assertFalse(canAuthorEditArticle(false, isAdmin = true, createdAt = created, now = created))
        assertFalse(canAuthorEditArticle(true, isAdmin = false, createdAt = null, now = created))
    }

    private fun viewModel(
        loggedIn: Boolean,
        drafts: InMemoryForumDraftStore = InMemoryForumDraftStore(),
        repository: NoveliaForumRepository = FakeDetailRepository(),
    ): NoveliaForumDetailViewModel {
        return NoveliaForumDetailViewModel(
            repository = repository,
            sessionGateway = object : NoveliaSessionGateway {
                override suspend fun getSession(): NoveliaSession? {
                    return if (loggedIn) {
                        NoveliaSession("tok", user = NoveliaUser(username = "me"))
                    } else null
                }

                override fun observeSession(): Flow<NoveliaSession?> = flowOf(
                    if (loggedIn) NoveliaSession("tok", user = NoveliaUser(username = "me")) else null
                )
            },
            blacklistStore = InMemoryForumBlacklistStore(),
            draftStore = drafts,
        )
    }
}

private open class FakeDetailRepository : NoveliaForumRepository {
    override suspend fun categoryTags(category: String): List<io.novelia.app.domain.novelia.ForumTag> = emptyList()
    override suspend fun listArticles(page: Int, category: String, filter: io.novelia.app.domain.novelia.ForumListFilter, force: Boolean): NoveliaPage<ForumArticle> {
        return NoveliaPage(emptyList(), 0)
    }

    override suspend fun getArticle(id: String, page: Int, force: Boolean): ForumArticleDetail {
        val root = ForumComment(id = "root", content = "root", rootId = null)
        val child = ForumComment(id = "child", content = "child", parentId = "root", rootId = "root")
        return ForumArticleDetail(
            article = ForumArticle(id = id, title = "Test", authorName = "me"),
            content = "## hi",
            comments = listOf(root.copy(replies = listOf(child))),
        )
    }

    override suspend fun listComments(articleId: String, page: Int): NoveliaPage<ForumComment> {
        return listCommentsBySite("article-$articleId", page)
    }

    override suspend fun listCommentsBySite(site: String, page: Int): NoveliaPage<ForumComment> {
        return NoveliaPage(emptyList(), page)
    }

    override suspend fun listReplies(articleId: String, rootId: String, page: Int): NoveliaPage<ForumComment> {
        return NoveliaPage(emptyList(), page)
    }

    override suspend fun updateCommentBySite(id: String, body: String) = Unit
    override suspend fun deleteCommentBySite(id: String) = Unit

    override suspend fun createArticle(category: String, title: String, body: String): String = error("no write")
    override suspend fun updateArticle(id: String, title: String, body: String, category: String) = error("no write")
    override suspend fun deleteArticle(id: String) = error("no write")
    override suspend fun setFavorite(id: String, favorited: Boolean) = error("no write")
    override suspend fun listMyArticles(page: Int): NoveliaPage<ForumArticle> = NoveliaPage(emptyList(), page)
    override suspend fun listFavoriteArticles(page: Int): NoveliaPage<ForumArticle> = NoveliaPage(emptyList(), page)
    override suspend fun listBlockedUserIds(): Set<String> = emptySet()
    override suspend fun setBlockedUser(userId: String, blocked: Boolean) = Unit
    override suspend fun createComment(articleId: String, body: String, parentId: String?): String = error("no write")
    override suspend fun createCommentBySite(site: String, body: String, parentId: String?): String = error("no write")
    override suspend fun updateComment(id: String, body: String) = error("no write")
    override suspend fun deleteComment(id: String) = error("no write")
}

private class FlatCommentRepository : FakeDetailRepository() {
    override suspend fun getArticle(id: String, page: Int, force: Boolean): ForumArticleDetail {
        return ForumArticleDetail(
            article = ForumArticle(id = id, title = "Test", authorName = "me"),
            content = "## hi",
            comments = listOf(
                ForumComment(id = "child", rootId = "root", content = "child"),
                ForumComment(id = "root", content = "root"),
                ForumComment(id = "grandchild", rootId = "root", content = "gc"),
            ),
        )
    }
}

private class PagedReplyRepository : FakeDetailRepository() {
    var lastReplyPage: Int = -1
        private set

    override suspend fun getArticle(id: String, page: Int, force: Boolean): ForumArticleDetail {
        return ForumArticleDetail(
            article = ForumArticle(id = id, title = "Test", authorName = "me"),
            content = "## hi",
            comments = listOf(
                ForumComment(
                    id = "root",
                    content = "root",
                    replyCount = 2,
                    replies = listOf(ForumComment(id = "root-child", rootId = "root")),
                ),
            ),
        )
    }

    override suspend fun listReplies(
        articleId: String,
        rootId: String,
        page: Int,
    ): NoveliaPage<ForumComment> {
        lastReplyPage = page
        return NoveliaPage(
            items = listOf(
                ForumComment(id = "root-child", rootId = rootId),
                ForumComment(id = "tail", rootId = rootId),
            ),
            pageNumber = page,
            total = 2,
        )
    }
}

private class RecordingDetailRepository : FakeDetailRepository() {
    var lastCreatedBody: String? = null
        private set
    var lastCreatedParentId: String? = null
        private set

    override suspend fun createComment(articleId: String, body: String, parentId: String?): String {
        lastCreatedBody = body
        lastCreatedParentId = parentId
        return "new-comment"
    }

    override suspend fun createCommentBySite(site: String, body: String, parentId: String?): String {
        lastCreatedBody = body
        return "new-comment"
    }
}
