package io.novelia.app.ui.main.novelia.forum

import io.novelia.app.data.novelia.forum.InMemoryForumBlacklistStore
import io.novelia.app.domain.novelia.ForumArticle
import io.novelia.app.domain.novelia.ForumArticleDetail
import io.novelia.app.domain.novelia.ForumComment
import io.novelia.app.domain.novelia.ForumSort
import io.novelia.app.domain.novelia.NoveliaForumRepository
import io.novelia.app.domain.novelia.NoveliaPage
import io.novelia.app.domain.novelia.NoveliaSession
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.novelia.NoveliaUser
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
class NoveliaForumListViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `category state survives switches`() = runTest(testDispatcher) {
        val vm = viewModel(loggedIn = true)
        vm.onIntent(NoveliaForumListIntent.LoadInitial)
        advanceUntilIdle()
        vm.onIntent(NoveliaForumListIntent.SelectCategory(ForumCategory.Feedback))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumListIntent.SelectCategory(ForumCategory.Announcements))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.categories[ForumCategory.Novel.ordinal].items.isNotEmpty())
        assertTrue(vm.uiState.value.categories[ForumCategory.Feedback.ordinal].items.isNotEmpty())
        assertTrue(vm.uiState.value.categories[ForumCategory.Announcements.ordinal].items.isNotEmpty())
    }

    @Test
    fun `requests website category values`() = runTest(testDispatcher) {
        val requested = mutableListOf<String>()
        val repo = object : FakeForumRepository() {
            override suspend fun listArticles(page: Int, category: String, filter: io.novelia.app.domain.novelia.ForumListFilter, force: Boolean): NoveliaPage<ForumArticle> {
                requested += category
                return super.listArticles(page, category, filter, force)
            }
        }
        val vm = NoveliaForumListViewModel(repo, session(loggedIn = true), InMemoryForumBlacklistStore())
        vm.onIntent(NoveliaForumListIntent.LoadInitial)
        advanceUntilIdle()
        vm.onIntent(NoveliaForumListIntent.SelectCategory(ForumCategory.Announcements))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumListIntent.SelectCategory(ForumCategory.Feedback))
        advanceUntilIdle()
        // 列表筛选用真实 slug（写入用数字 id，两者不可混）。
        assertEquals(listOf("novel", "announcements", "feedback"), requested)
    }

    @Test
    fun `publish requires login`() = runTest(testDispatcher) {
        val vm = viewModel(loggedIn = false)
        val deferred = async { vm.effects.first() }
        advanceUntilIdle()
        vm.onIntent(NoveliaForumListIntent.Publish)
        advanceUntilIdle()
        val effect = deferred.await()
        assertTrue(effect is NoveliaForumListEffect.RequireLogin)
    }

    @Test
    fun `open article navigates`() = runTest(testDispatcher) {
        val vm = viewModel(loggedIn = true)
        val deferred = async { vm.effects.first() }
        advanceUntilIdle()
        vm.onIntent(NoveliaForumListIntent.OpenArticle("abc"))
        advanceUntilIdle()
        val effect = deferred.await()
        assertTrue(effect is NoveliaForumListEffect.NavigateToArticle)
        assertEquals("abc", (effect as NoveliaForumListEffect.NavigateToArticle).articleId)
    }

    @Test
    fun `filters stay with their category and pagination uses them`() = runTest(testDispatcher) {
        val requested = mutableListOf<Pair<Int, io.novelia.app.domain.novelia.ForumListFilter>>()
        val repo = object : FakeForumRepository() {
            override suspend fun listArticles(page: Int, category: String,
                filter: io.novelia.app.domain.novelia.ForumListFilter, force: Boolean): NoveliaPage<ForumArticle> {
                requested += page to filter
                return NoveliaPage(listOf(ForumArticle("$page", "post")), page, total = 100)
            }
        }
        val vm = NoveliaForumListViewModel(repo, session(true), InMemoryForumBlacklistStore())
        vm.onIntent(NoveliaForumListIntent.SetKeyword(ForumCategory.Novel, "工具"))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumListIntent.SetTag(ForumCategory.Novel, 2))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumListIntent.SetSort(ForumCategory.Novel,
            io.novelia.app.domain.novelia.ForumSort.Updated))
        advanceUntilIdle()
        vm.onIntent(NoveliaForumListIntent.LoadNextPage(ForumCategory.Novel))
        advanceUntilIdle()
        assertEquals(1, requested.last().first)
        assertEquals("工具", requested.last().second.keyword)
        assertEquals(listOf(2), requested.last().second.tagIds)
        assertEquals(io.novelia.app.domain.novelia.ForumSort.Updated, requested.last().second.sort)
        vm.onIntent(NoveliaForumListIntent.SelectCategory(ForumCategory.Feedback))
        advanceUntilIdle()
        assertEquals("", vm.uiState.value.active.keyword)
        vm.onIntent(NoveliaForumListIntent.SelectCategory(ForumCategory.Novel))
        advanceUntilIdle()
        assertEquals("工具", vm.uiState.value.active.keyword)
        assertEquals(2, vm.uiState.value.active.selectedTagId)
    }

    @Test
    fun `hasActiveFilter covers keyword tag and non-default sort`() {
        assertFalse(ForumCategoryState().hasActiveFilter)
        assertTrue(ForumCategoryState(keyword = "工具").hasActiveFilter)
        assertTrue(ForumCategoryState(selectedTagId = 2).hasActiveFilter)
        assertTrue(ForumCategoryState(sort = ForumSort.Updated).hasActiveFilter)
    }

    private fun viewModel(loggedIn: Boolean): NoveliaForumListViewModel {
        return NoveliaForumListViewModel(FakeForumRepository(), session(loggedIn), InMemoryForumBlacklistStore())
    }

    private fun session(loggedIn: Boolean): NoveliaSessionGateway {
        return object : NoveliaSessionGateway {
            override suspend fun getSession(): NoveliaSession? {
                return if (loggedIn) {
                    NoveliaSession("token", user = NoveliaUser(username = "me"))
                } else {
                    null
                }
            }

            override fun observeSession(): Flow<NoveliaSession?> = flowOf(getSessionBlocking(loggedIn))

            private fun getSessionBlocking(loggedIn: Boolean): NoveliaSession? {
                return if (loggedIn) NoveliaSession("token", user = NoveliaUser(username = "me")) else null
            }
        }
    }
}

private open class FakeForumRepository : NoveliaForumRepository {
    override suspend fun categoryTags(category: String): List<io.novelia.app.domain.novelia.ForumTag> = emptyList()
    override suspend fun listArticles(page: Int, category: String, filter: io.novelia.app.domain.novelia.ForumListFilter, force: Boolean): NoveliaPage<ForumArticle> {
        return NoveliaPage(
            items = listOf(
                ForumArticle(id = "1", title = "Article 1", category = category),
                ForumArticle(id = "2", title = "Article 2", category = category),
            ),
            pageNumber = page,
        )
    }

    override suspend fun getArticle(id: String, page: Int, force: Boolean) =
        ForumArticleDetail(ForumArticle(id = id, title = "t"), "body")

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

    override suspend fun createArticle(category: String, title: String, body: String): String = "created"
    override suspend fun updateArticle(id: String, title: String, body: String, category: String) = Unit
    override suspend fun deleteArticle(id: String) = Unit
    override suspend fun setFavorite(id: String, favorited: Boolean) = Unit
    override suspend fun listMyArticles(page: Int): NoveliaPage<ForumArticle> = NoveliaPage(emptyList(), page)
    override suspend fun listFavoriteArticles(page: Int): NoveliaPage<ForumArticle> = NoveliaPage(emptyList(), page)
    override suspend fun listBlockedUserIds(): Set<String> = emptySet()
    override suspend fun setBlockedUser(userId: String, blocked: Boolean) = Unit
    override suspend fun createComment(articleId: String, body: String, parentId: String?): String = "comment"
    override suspend fun createCommentBySite(site: String, body: String, parentId: String?): String = "comment"
    override suspend fun updateComment(id: String, body: String) = Unit
    override suspend fun deleteComment(id: String) = Unit
}
