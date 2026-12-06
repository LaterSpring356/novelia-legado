// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main.novelia.forum

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.text.input.TextFieldValue
import androidx.test.core.app.ApplicationProvider
import io.novelia.app.R
import io.novelia.app.data.novelia.forum.InMemoryForumBlacklistStore
import io.novelia.app.data.novelia.forum.InMemoryForumDraftStore
import io.novelia.app.domain.model.settings.AppShellSettings
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.domain.novelia.ForumArticle
import io.novelia.app.domain.novelia.ForumArticleDetail
import io.novelia.app.domain.novelia.ForumComment
import io.novelia.app.domain.novelia.ForumListFilter
import io.novelia.app.domain.novelia.ForumTag
import io.novelia.app.domain.novelia.NoveliaForumRepository
import io.novelia.app.domain.novelia.NoveliaPage
import io.novelia.app.domain.novelia.NoveliaSession
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.ui.theme.AppTheme
import org.junit.Before
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import splitties.init.injectAsAppCtx

@RunWith(Parameterized::class)
class ForumScreensEngineTest(
    private val engine: String,
) {

    @get:Rule
    val compose = createComposeRule()

    private val sessions = MutableStateFlow<NoveliaSession?>(null)
    private val repository = RecordedForumRepository()

    private val sessionGateway = object : NoveliaSessionGateway {
        override suspend fun getSession() = sessions.value
        override fun observeSession() = sessions
    }

    @Before
    fun setUp() {
        ApplicationProvider.getApplicationContext<android.app.Application>()
            .injectAsAppCtx()
    }

    @Test
    fun forumDetailRendersWithCurrentEngine() {
        val viewModel = NoveliaForumDetailViewModel(
            repository = repository,
            sessionGateway = sessionGateway,
            blacklistStore = InMemoryForumBlacklistStore(),
            draftStore = InMemoryForumDraftStore(),
        )
        compose.setContent {
            AppTheme(
                configuration = AppUiConfiguration(
                    appShell = AppShellSettings(composeEngine = engine),
                ),
            ) {
                NoveliaForumDetailScreen(
                    articleId = ResearchPost.ID,
                    onBack = {},
                    viewModel = viewModel,
                )
            }
        }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(ResearchPost.TITLE).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodesWithText(ResearchPost.TITLE).onFirst().assertExists()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(ResearchPost.CONTENT_PREFIX, substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodesWithText(ResearchPost.CONTENT_PREFIX, substring = true).onFirst().assertExists()
    }

    @Test
    fun forumRecordedCommentRendersWithCurrentEngine() {
        compose.setContent {
            AppTheme(
                configuration = AppUiConfiguration(
                    appShell = AppShellSettings(composeEngine = engine),
                ),
            ) {
                ForumCommentThread(
                    comment = ResearchPost.comment,
                    blacklist = emptySet(),
                    canReply = false,
                    onReply = { _, _ -> },
                    onBlock = null,
                    onUnblock = null,
                )
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(ResearchPost.FIRST_COMMENT, substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodesWithText(ResearchPost.FIRST_COMMENT, substring = true).onFirst().assertExists()
    }

    @Test
    fun forumEditorRendersWithCurrentEngine() {
        val viewModel = NoveliaForumEditorViewModel(
            repository = repository,
            draftStore = InMemoryForumDraftStore(),
            sessionGateway = sessionGateway,
        )
        compose.setContent {
            AppTheme(
                configuration = AppUiConfiguration(
                    appShell = AppShellSettings(composeEngine = engine),
                ),
            ) {
                NoveliaForumEditorScreen(
                    articleId = null,
                    onBack = {},
                    onSaved = {},
                    viewModel = viewModel,
                )
            }
        }
        val title = ApplicationProvider.getApplicationContext<Context>()
            .getString(R.string.forum_new_post)
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodesWithText(title).onFirst().assertExists()
    }

    @Test
    fun forumCommentComposerRendersWithCurrentEngine() {
        compose.setContent {
            AppTheme(
                configuration = AppUiConfiguration(
                    appShell = AppShellSettings(composeEngine = engine),
                ),
            ) {
                ForumCommentComposer(
                    visible = true,
                    state = NoveliaForumDetailUiState(
                        article = ForumArticle(
                            id = ResearchPost.ID,
                            title = ResearchPost.TITLE,
                        ),
                        replyField = TextFieldValue("Draft comment"),
                    ),
                    compose = ForumDetailSheet.Compose(
                        parentId = null,
                        replyToName = null,
                        replyToTitle = ResearchPost.TITLE,
                        quotingArticle = true,
                    ),
                    onIntent = {},
                )
            }
        }
        val title = ApplicationProvider.getApplicationContext<Context>()
            .getString(R.string.forum_write_comment)
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodesWithText(title).onFirst().assertExists()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(ResearchPost.TITLE, substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodesWithText(ResearchPost.TITLE, substring = true).onFirst().assertExists()
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "engine={0}")
        fun engines(): List<String> = listOf("material", "mochi", "miuix", "coui")
    }

    /**
     * Field snapshot from forum post 558 and its live comment endpoint on 2026-11-16.
     * Sources:
     * https://forum.novelia.cc/api/v1/post/558
     * https://forum.novelia.cc/api/v1/post/558/comment?page=1&page_size=20
     */
    private object ResearchPost {
        const val ID = "558"
        const val TITLE = "【求书集中贴】禁止单独发求书帖"
        const val FIRST_COMMENT = "求 Senran Kagura Shojyo tachi no Seishun，闪乱神乐的书，有愿意上传的或者愿意转卖二手的都行"
        const val CONTENT_PREFIX = "文库小说别人没有义务花钱给你买"
        val comment = ForumComment(
            id = "319875",
            articleId = ID,
            authorName = "孙策伯符",
            authorId = "93957",
            content = FIRST_COMMENT,
            createdAt = java.time.Instant.parse("2026-11-14T16:12:44.522756Z").toEpochMilli(),
        )
        const val CONTENT = "# 文库小说别人没有义务花钱给你买，想看的根据论坛<使用指南>区的<教程>购买提取EPUB上传，没支付方式的去电商平台找代购\n\n---\n\n## 鉴于不看书单并滥发求书贴的行为导致无营养垃圾帖子过多，开个求书集中贴\n## 在评论区发求书内容，楼中楼回复讨论\n如：描述剧情寻书名、求某类型或作者的书、未满月求网址等\n- 某些人作为伸手党只发帖，别人给你解答了连句谢谢都不发，素质低下\n- 对于不带脑子乱发帖的用户会在封号系统上线后给予相应处分\n- 站长长期996开发精力有限，论坛功能的开发优先度低，论坛二级分类功能上线时间未知"
    }

    private class RecordedForumRepository : NoveliaForumRepository {
        private val article = ForumArticle(
            id = ResearchPost.ID,
            title = ResearchPost.TITLE,
            category = ForumCategory.Novel.apiValue,
            authorName = "shoutmon",
            authorId = "195",
            createdAt = java.time.Instant.parse("2025-06-30T03:18:15.102Z").toEpochMilli(),
            updatedAt = java.time.Instant.parse("2026-10-11T09:58:08.158227Z").toEpochMilli(),
            activeAt = java.time.Instant.parse("2026-11-14T16:12:44.524652Z").toEpochMilli(),
            commentCount = 1001,
            viewCount = 32697,
            tags = listOf(ForumTag(id = 6, name = "讨论", color = 5)),
        )

        override suspend fun listArticles(
            page: Int,
            category: String,
            filter: ForumListFilter,
            force: Boolean,
        ) = NoveliaPage<ForumArticle>(emptyList(), pageNumber = page)

        override suspend fun categoryTags(category: String): List<ForumTag> = emptyList()

        override suspend fun getArticle(id: String, page: Int, force: Boolean) =
            ForumArticleDetail(
                article = article,
                content = ResearchPost.CONTENT,
                comments = listOf(ResearchPost.comment),
            )

        override suspend fun listComments(articleId: String, page: Int) =
            NoveliaPage<ForumComment>(emptyList(), pageNumber = page)

        override suspend fun listReplies(articleId: String, rootId: String, page: Int) =
            NoveliaPage<ForumComment>(emptyList(), pageNumber = page)

        override suspend fun listCommentsBySite(site: String, page: Int) =
            NoveliaPage<ForumComment>(emptyList(), pageNumber = page)

        override suspend fun createArticle(category: String, title: String, body: String) = "article-1"

        override suspend fun updateArticle(id: String, title: String, body: String, category: String) = Unit

        override suspend fun deleteArticle(id: String) = Unit

        override suspend fun setFavorite(id: String, favorited: Boolean) = Unit

        override suspend fun listMyArticles(page: Int) =
            NoveliaPage<ForumArticle>(emptyList(), pageNumber = page)

        override suspend fun listFavoriteArticles(page: Int) =
            NoveliaPage<ForumArticle>(emptyList(), pageNumber = page)

        override suspend fun listBlockedUserIds(): Set<String> = emptySet()

        override suspend fun setBlockedUser(userId: String, blocked: Boolean) = Unit

        override suspend fun createComment(articleId: String, body: String, parentId: String?) = "comment-1"

        override suspend fun createCommentBySite(site: String, body: String, parentId: String?) = "comment-1"

        override suspend fun updateComment(id: String, body: String) = Unit

        override suspend fun deleteComment(id: String) = Unit

        override suspend fun updateCommentBySite(id: String, body: String) = Unit

        override suspend fun deleteCommentBySite(id: String) = Unit
    }

}
