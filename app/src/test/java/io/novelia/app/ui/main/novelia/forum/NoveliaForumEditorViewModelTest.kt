package io.novelia.app.ui.main.novelia.forum

import io.novelia.app.R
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
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class NoveliaForumEditorViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        NoveliaForumWriteGuard.enabled = true
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        NoveliaForumWriteGuard.enabled = false
    }

    @Test
    fun `submit failure preserves editor text`() = runTest(testDispatcher) {
        val vm = editorViewModel(submitError = IOException("offline"))
        vm.onIntent(NoveliaForumEditorIntent.Load(null))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumEditorIntent.ChangeTitle("Title"))
        vm.onIntent(NoveliaForumEditorIntent.ChangeBody(TextFieldValue("draft")))
        vm.onIntent(NoveliaForumEditorIntent.Submit)
        advanceUntilIdle()
        assertEquals("draft", vm.uiState.value.body)
        // 提交失败文案已迁到资源 ID：纯 JVM 单测里 splitties appCtx 未初始化（见 NoveliaAuthContract
        // 的规则），所以只断言兜底资源，不断言具体文案。
        assertEquals(R.string.forum_submit_failed, vm.uiState.value.errorRes)
    }

    @Test
    fun `submit blocked when write guard disabled`() = runTest(testDispatcher) {
        NoveliaForumWriteGuard.enabled = false
        val vm = editorViewModel()
        vm.onIntent(NoveliaForumEditorIntent.Load(null))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumEditorIntent.ChangeTitle("Title"))
        vm.onIntent(NoveliaForumEditorIntent.ChangeBody(TextFieldValue("draft")))
        vm.onIntent(NoveliaForumEditorIntent.Submit)
        advanceUntilIdle()
        assertEquals("draft", vm.uiState.value.body)
        assertTrue(!vm.uiState.value.saved)
    }

    @Test
    fun `apply palette wraps selection`() = runTest(testDispatcher) {
        val vm = editorViewModel()
        vm.onIntent(NoveliaForumEditorIntent.Load(null))
        advanceUntilIdle()
        vm.onIntent(
            NoveliaForumEditorIntent.ChangeBody(
                TextFieldValue("hello", TextRange(0, 5)),
            ),
        )
        vm.onIntent(NoveliaForumEditorIntent.ApplyPalette(PaletteActionIds.Bold))
        advanceUntilIdle()
        assertEquals("**hello**", vm.uiState.value.body)
        assertTrue(vm.uiState.value.draftSavedAt != null && vm.uiState.value.draftSavedAt!! > 0L)
    }

    @Test
    fun `draftTimeOf relative labels`() {
        val now = 1_700_000_000_000L
        // 只判形状：文案（刚刚保存 / N 分钟前 / N 小时前）在 Composable 调用地解析。
        assertEquals(DraftTime.JustNow, draftTimeOf(now - 10_000L, now))
        assertEquals(DraftTime.Minutes(3), draftTimeOf(now - 3 * 60_000L, now))
        assertEquals(DraftTime.Hours(2), draftTimeOf(now - 2 * 3_600_000L, now))

        // 超过 24h 仍用设备时钟格式。
        val older = now - 25 * 3_600_000L
        val clock = draftTimeOf(older, now)
        assertTrue(clock is DraftTime.Clock)
        assertEquals(
            SimpleDateFormat("M/d HH:mm", Locale.getDefault()).format(Date(older)),
            (clock as DraftTime.Clock).text,
        )
    }

    @Test
    fun `legacy draft category falls back to novel without losing the body`() = runTest(testDispatcher) {
        val drafts = InMemoryForumDraftStore()
        drafts.saveDraft("new", title = "旧标题", body = "旧正文", category = "General")
        val vm = editorViewModel(drafts = drafts)
        vm.onIntent(NoveliaForumEditorIntent.Load(null))
        advanceUntilIdle()
        assertEquals("novel", vm.uiState.value.category)
        assertEquals("旧正文", vm.uiState.value.body)
        assertEquals("旧标题", vm.uiState.value.title)
    }

    @Test
    fun `draft keeps the newly selected slug`() = runTest(testDispatcher) {
        val drafts = InMemoryForumDraftStore()
        val vm = editorViewModel(drafts = drafts)
        vm.onIntent(NoveliaForumEditorIntent.Load(null))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumEditorIntent.ChangeTitle("t"))
        vm.onIntent(NoveliaForumEditorIntent.ChangeBody(TextFieldValue("b")))
        vm.onIntent(NoveliaForumEditorIntent.ChangeCategory(ForumCategory.Feedback.apiValue))
        advanceUntilIdle()
        assertEquals(
            ForumCategory.Feedback.apiValue,
            drafts.observeDraft("new").first()?.category,
        )
    }

    @Test
    fun `announcements selector only opens for admins`() = runTest(testDispatcher) {
        val member = editorViewModel(admin = false)
        member.onIntent(NoveliaForumEditorIntent.Load(null))
        advanceUntilIdle()
        assertTrue(!member.uiState.value.canPostAnnouncements)

        val admin = editorViewModel(admin = true)
        admin.onIntent(NoveliaForumEditorIntent.Load(null))
        advanceUntilIdle()
        assertTrue(admin.uiState.value.canPostAnnouncements)
    }

    private fun editorViewModel(
        submitError: IOException? = null,
        drafts: InMemoryForumDraftStore = InMemoryForumDraftStore(),
        admin: Boolean = false,
    ): NoveliaForumEditorViewModel {
        return NoveliaForumEditorViewModel(
            repository = FakeEditorRepository(submitError),
            draftStore = drafts,
            sessionGateway = sessionGateway(admin),
        )
    }

    private fun sessionGateway(admin: Boolean): NoveliaSessionGateway {
        val token = if (admin) jwt(role = "admin") else jwt(role = "member")
        val session = NoveliaSession(token, user = NoveliaUser(username = "me"))
        return object : NoveliaSessionGateway {
            override suspend fun getSession(): NoveliaSession = session
            override fun observeSession(): Flow<NoveliaSession?> = flowOf(session)
        }
    }

    companion object {
        fun jwt(role: String): String {
            fun encode(value: String): String =
                java.util.Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(value.toByteArray())
            val header = encode("""{"alg":"HS256"}""")
            val payload = encode("""{"sub":"me","role":"$role"}""")
            return "$header.$payload.sig"
        }
    }
}

private class FakeEditorRepository(
    private val submitError: IOException?,
) : NoveliaForumRepository {
    override suspend fun categoryTags(category: String): List<io.novelia.app.domain.novelia.ForumTag> = emptyList()
    override suspend fun listArticles(page: Int, category: String, filter: io.novelia.app.domain.novelia.ForumListFilter, force: Boolean): NoveliaPage<ForumArticle> {
        return NoveliaPage(emptyList(), 0)
    }

    override suspend fun getArticle(id: String, page: Int, force: Boolean): ForumArticleDetail {
        return ForumArticleDetail(ForumArticle(id = id, title = ""), "", emptyList())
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

    override suspend fun createArticle(category: String, title: String, body: String): String {
        submitError?.let { throw it }
        return "created"
    }

    override suspend fun updateArticle(id: String, title: String, body: String, category: String) {
        submitError?.let { throw it }
    }

    override suspend fun deleteArticle(id: String) {}
    override suspend fun setFavorite(id: String, favorited: Boolean) {}
    override suspend fun listMyArticles(page: Int): NoveliaPage<ForumArticle> = NoveliaPage(emptyList(), page)
    override suspend fun listFavoriteArticles(page: Int): NoveliaPage<ForumArticle> = NoveliaPage(emptyList(), page)
    override suspend fun listBlockedUserIds(): Set<String> = emptySet()
    override suspend fun setBlockedUser(userId: String, blocked: Boolean) = Unit

    override suspend fun createComment(articleId: String, body: String, parentId: String?): String = "comment"

    override suspend fun createCommentBySite(site: String, body: String, parentId: String?): String = "comment"

    override suspend fun updateComment(id: String, body: String) {}

    override suspend fun deleteComment(id: String) {}
}
