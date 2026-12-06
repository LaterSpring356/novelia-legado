package io.novelia.app.ui.main.novelia.forum

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.R
import io.novelia.app.ui.main.novelia.NoveliaFeatureFlags
import io.novelia.app.data.novelia.api.toUserMessage
import io.novelia.app.data.novelia.auth.NoveliaJwtClaims
import io.novelia.app.data.novelia.forum.ForumBlacklistGateway
import io.novelia.app.data.novelia.forum.ForumDraftGateway
import io.novelia.app.data.novelia.forum.NoveliaForumWriteDisabledException
import io.novelia.app.data.novelia.forum.NoveliaForumWriteGuard
import io.novelia.app.domain.novelia.ForumComment
import io.novelia.app.domain.novelia.NoveliaForumRepository
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.novelia.NoveliaCapabilities
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import splitties.init.appCtx

class NoveliaForumDetailViewModel(
    private val repository: NoveliaForumRepository,
    private val sessionGateway: NoveliaSessionGateway,
    private val blacklistStore: ForumBlacklistGateway,
    private val draftStore: ForumDraftGateway,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NoveliaForumDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<NoveliaForumDetailEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    private var articleId: String = ""
    private var loadJob: Job? = null
    private var draftSaveJob: Job? = null
    private var activeDraftKey: String? = null

    init {
        viewModelScope.launch {
            blacklistStore.observe().collect { names ->
                _uiState.update { it.copy(blacklist = names.toImmutableSet()) }
            }
        }
        viewModelScope.launch {
            sessionGateway.observeSession().collect { session ->
                _uiState.update {
                    it.copy(
                        currentUsername = session?.user?.username,
                        currentUserId = session?.user?.id,
                        isAdmin = NoveliaJwtClaims.isAdmin(session?.accessToken),
                    )
                }
            }
        }
    }

    fun onIntent(intent: NoveliaForumDetailIntent) {
        when (intent) {
            is NoveliaForumDetailIntent.Load -> loadArticle(intent.articleId, force = false)
            is NoveliaForumDetailIntent.Refresh -> loadArticle(articleId, force = true)
            is NoveliaForumDetailIntent.LoadMoreComments -> loadMoreComments()
            is NoveliaForumDetailIntent.LoadMoreReplies -> loadMoreReplies(intent.rootId)
            is NoveliaForumDetailIntent.OpenTopLevelComment -> openCompose(
                parentId = null,
                replyToName = null,
                forArticle = true,
            )
            is NoveliaForumDetailIntent.OpenReply -> openCompose(
                parentId = intent.commentId,
                replyToName = intent.authorName,
                forArticle = false,
            )
            is NoveliaForumDetailIntent.DismissSheet -> dismissComposeSheet()
            is NoveliaForumDetailIntent.ReplyTextChanged -> onReplyTextChanged(intent.value)
            is NoveliaForumDetailIntent.SetComposeMode -> _uiState.update {
                it.copy(replyComposeMode = intent.mode)
            }
            is NoveliaForumDetailIntent.SetReplyComposerExpanded -> _uiState.update {
                it.copy(
                    replyComposerExpanded = intent.expanded,
                    replyComposeMode = if (intent.expanded) it.replyComposeMode else ForumReplyComposeMode.Edit,
                )
            }
            is NoveliaForumDetailIntent.ApplyPalette -> applyPalette(intent.actionId)
            is NoveliaForumDetailIntent.SubmitCompose -> submitCompose()
            is NoveliaForumDetailIntent.EditComment -> editComment(intent.commentId)
            is NoveliaForumDetailIntent.DeleteComment -> _uiState.update {
                it.copy(pendingDeleteCommentId = intent.commentId)
            }
            NoveliaForumDetailIntent.ConfirmDeleteComment -> confirmDeleteComment()
            NoveliaForumDetailIntent.CancelDeleteComment -> _uiState.update {
                it.copy(pendingDeleteCommentId = null)
            }
            is NoveliaForumDetailIntent.EditArticle -> {
                val id = articleId.ifBlank { return }
                val state = _uiState.value
                if (!state.isAuthor) {
                    _effects.tryEmit(NoveliaForumDetailEffect.ShowToast.Res(R.string.forum_edit_author_only))
                    return
                }
                if (!state.canEditArticle) {
                    _effects.tryEmit(NoveliaForumDetailEffect.ShowToast.Res(R.string.forum_edit_window_expired))
                    return
                }
                _effects.tryEmit(NoveliaForumDetailEffect.NavigateToEditor(id))
            }
            is NoveliaForumDetailIntent.ToggleFavorite -> toggleFavorite()
            is NoveliaForumDetailIntent.BlockUser -> setBlocked(intent.userId, intent.username, blocked = true)
            is NoveliaForumDetailIntent.UnblockUser -> setBlocked(intent.userId, intent.username, blocked = false)
        }
    }

    /**
     * 拉黑/解除拉黑对齐网页：服务端黑名单按 userId 是唯一事实源（列表由服务端剔除
     * 被拉黑作者的帖子/评论），因此必须带对 id——评论拉黑=评论作者，帖子拉黑=贴主
     * （此前评论拉黑误发贴主 id）。需登录；成功才提示，失败回滚乐观剔除。
     */
    private fun setBlocked(userId: String?, username: String, blocked: Boolean) {
        viewModelScope.launch {
            if (sessionGateway.getSession()?.accessToken.isNullOrBlank()) {
                _effects.tryEmit(NoveliaForumDetailEffect.RequireLogin("forum/article/$articleId"))
                return@launch
            }
            var success = false
            if (!userId.isNullOrBlank()) {
                runCatching { repository.setBlockedUser(userId, blocked) }
                    .onSuccess { success = true }
                    .onFailure {
                        _effects.tryEmit(
                            NoveliaForumDetailEffect.ShowToast.Res(
                                R.string.forum_block_failed,
                                listOf(it.message.orEmpty()),
                            )
                        )
                    }
            }
            if (success) {
                if (blocked) blacklistStore.add(username) else blacklistStore.remove(username)
                // 乐观翻转帖子与评论的 authorBlocked 字段，服务端已剔除由整页重取同步
                _uiState.update { state ->
                    val updatedArticle = state.article?.takeIf { it.authorId == userId }
                        ?.copy(authorBlocked = blocked)
                        ?: state.article
                    val updatedComments = state.comments.map { comment ->
                        if (comment.authorId == userId) comment.copy(authorBlocked = blocked) else comment
                    }.toImmutableList()
                    state.copy(article = updatedArticle, comments = updatedComments)
                }
                // 整页重取对齐网页（服务端已剔除被拉黑作者内容，与网页 refreshBlacklist 语义一致）
                loadArticle(articleId, force = true)
                _effects.tryEmit(
                    NoveliaForumDetailEffect.ShowToast.Res(
                        if (blocked) R.string.forum_user_blocked else R.string.forum_user_unblocked,
                        listOf(username),
                    )
                )
            }
        }
    }

    /**
     * 收藏是无 body 的 PUT/DELETE，服务端成功返回 204 —— 先乐观更新，失败回滚。
     * 未登录时不发请求，走 RequireLogin 回到登录页（与发评论一致）。
     */
    private fun toggleFavorite() {
        val article = _uiState.value.article ?: return
        if (_uiState.value.favoritePending) return
        viewModelScope.launch {
            if (sessionGateway.getSession()?.accessToken.isNullOrBlank()) {
                _effects.tryEmit(NoveliaForumDetailEffect.RequireLogin("forum/article/$articleId"))
                return@launch
            }
            val target = !article.favorited
            _uiState.update {
                it.copy(favoritePending = true, article = it.article?.copy(favorited = target))
            }
            try {
                repository.setFavorite(article.id, target)
                _uiState.update { it.copy(favoritePending = false) }
                _effects.tryEmit(
                    NoveliaForumDetailEffect.ShowToast.Res(
                        if (target) R.string.forum_favorite_added else R.string.forum_favorite_removed,
                    )
                )
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        favoritePending = false,
                        article = it.article?.copy(favorited = article.favorited),
                    )
                }
                _effects.tryEmit(
                    NoveliaForumDetailEffect.ShowToast.Text(
                        e.toUserMessage(R.string.forum_favorite_failed),
                    )
                )
            }
        }
    }

    private fun onReplyTextChanged(value: androidx.compose.ui.text.input.TextFieldValue) {
        _uiState.update { it.copy(replyField = value, replyError = null) }
        scheduleDraftSave()
    }

    private fun scheduleDraftSave() {
        val key = activeDraftKey ?: return
        draftSaveJob?.cancel()
        draftSaveJob = viewModelScope.launch {
            delay(DRAFT_DEBOUNCE_MS)
            persistDraft(key, _uiState.value.replyText)
        }
    }

    private fun dismissComposeSheet() {
        draftSaveJob?.cancel()
        val key = activeDraftKey
        val text = _uiState.value.replyText
        viewModelScope.launch {
            if (key != null) {
                persistDraft(key, text)
            }
            activeDraftKey = null
            _uiState.update {
                it.copy(
                    activeSheet = null,
                    replyField = bodyFieldFromText(""),
                    replyError = null,
                    replyComposeMode = ForumReplyComposeMode.Edit,
                    replyComposerExpanded = false,
                    editingCommentId = null,
                )
            }
        }
    }

    private fun openCompose(parentId: String?, replyToName: String?, forArticle: Boolean) {
        if (!_uiState.value.canComment) {
            _effects.tryEmit(NoveliaForumDetailEffect.ShowToast.Res(R.string.forum_post_locked))
            return
        }
        viewModelScope.launch {
            val token = sessionGateway.getSession()?.accessToken
            if (token.isNullOrBlank()) {
                _effects.tryEmit(
                    NoveliaForumDetailEffect.RequireLogin("forum/article/$articleId")
                )
                return@launch
            }
            val session = sessionGateway.getSession()
            if (!NoveliaCapabilities.mayAttemptWrite(
                    session?.user,
                    session?.expiresAtMillis,
                    System.currentTimeMillis(),
                )
            ) {
                _effects.tryEmit(
                    NoveliaForumDetailEffect.ShowToast.Res(R.string.novelia_write_permission_required)
                )
                return@launch
            }
            draftSaveJob?.cancel()
            val key = replyDraftKey(articleId, parentId)
            activeDraftKey = key
            val draftBody = draftStore.observeDraft(key).first()?.body.orEmpty()
            val snapshot = _uiState.value
            val composeTarget = if (forArticle) {
                ForumDetailSheet.Compose(
                    parentId = null,
                    replyToName = snapshot.article?.authorName,
                    replyToContent = snapshot.content,
                    replyToTitle = snapshot.article?.title,
                    quotingArticle = true,
                )
            } else {
                val comment = findComment(snapshot.comments, parentId.orEmpty())
                ForumDetailSheet.Compose(
                    parentId = parentId,
                    replyToName = replyToName ?: comment?.authorName,
                    replyToContent = comment?.content,
                    replyToTitle = null,
                    quotingArticle = false,
                )
            }
            _uiState.update {
                it.copy(
                    activeSheet = composeTarget,
                    replyField = bodyFieldFromText(draftBody),
                    replyError = null,
                    replyComposeMode = ForumReplyComposeMode.Edit,
                    replyComposerExpanded = false,
                    editingCommentId = null,
                )
            }
        }
    }

    private fun findComment(comments: List<ForumComment>, id: String): ForumComment? {
        if (id.isBlank()) return null
        for (comment in comments) {
            if (comment.id == id) return comment
            comment.replies.firstOrNull { it.id == id }?.let { return it }
        }
        return null
    }

    private fun applyPalette(actionId: String) {
        _uiState.update {
            it.copy(
                replyField = it.replyField.applyPalette(actionId),
                replyError = null,
                replyComposeMode = ForumReplyComposeMode.Edit,
            )
        }
        scheduleDraftSave()
    }

    private fun submitCompose() {
        val sheet = _uiState.value.activeSheet as? ForumDetailSheet.Compose ?: return
        val text = _uiState.value.replyText.trim()
        if (text.isEmpty()) {
            _uiState.update {
                it.copy(replyError = ForumReplyError.Res(R.string.forum_reply_empty))
            }
            return
        }
        if (!NoveliaForumWriteGuard.enabled) {
            _effects.tryEmit(
                NoveliaForumDetailEffect.ShowToast.Res(R.string.forum_write_disabled)
            )
            return
        }
        _uiState.update { it.copy(replySubmitting = true, replyError = null) }
        viewModelScope.launch {
            try {
                val editingId = _uiState.value.editingCommentId
                if (editingId != null) {
                    repository.updateComment(editingId, text)
                } else {
                    repository.createComment(
                        articleId = articleId,
                        body = text,
                        // 回复一律挂顶层 rootId，不是被回复评论的 id。
                        parentId = resolveReplyRootId(_uiState.value.comments, sheet.parentId),
                    )
                }
                draftSaveJob?.cancel()
                val key = activeDraftKey
                if (key != null) {
                    draftStore.clearDraft(key)
                }
                activeDraftKey = null
                _uiState.update {
                    it.copy(
                        replySubmitting = false,
                        comments = if (editingId != null) {
                            updateCommentContent(it.comments, editingId, text).toImmutableList()
                        } else it.comments,
                        activeSheet = null,
                        replyField = bodyFieldFromText(""),
                        replyComposeMode = ForumReplyComposeMode.Edit,
                        replyComposerExpanded = false,
                        editingCommentId = null,
                    )
                }
                _effects.tryEmit(
                    NoveliaForumDetailEffect.ShowToast.Res(
                        if (editingId == null) R.string.forum_reply_sent else R.string.forum_comment_updated,
                    )
                )
                loadArticle(articleId, force = true)
            } catch (e: NoveliaForumWriteDisabledException) {
                _uiState.update {
                    it.copy(
                        replySubmitting = false,
                        // e.message 非空，故测试路径不会触碰 appCtx。
                        replyError = ForumReplyError.Text(
                            e.message ?: appCtx.getString(R.string.forum_write_disabled),
                        ),
                    )
                }
            } catch (e: Exception) {
                // 空哨兵：服务端中文原文优先，取不到才回落到本地化文案。
                val serverText = e.toUserMessage("")
                _uiState.update {
                    it.copy(
                        replySubmitting = false,
                        replyError = if (serverText.isBlank()) {
                            ForumReplyError.Res(R.string.forum_send_failed)
                        } else {
                            ForumReplyError.Text(serverText)
                        },
                    )
                }
            }
        }
    }

    private fun editComment(commentId: String) {
        if (!NoveliaFeatureFlags.commentActionsEnabled) return
        val comment = findComment(_uiState.value.comments, commentId) ?: return
        if (!canEditComment(
                comment = comment,
                currentUserId = _uiState.value.currentUserId,
                currentUsername = _uiState.value.currentUsername,
                isAdmin = _uiState.value.isAdmin,
                now = System.currentTimeMillis(),
            )
        ) {
            _effects.tryEmit(NoveliaForumDetailEffect.ShowToast.Res(R.string.forum_edit_window_expired))
            return
        }
        _uiState.update {
            it.copy(
                activeSheet = ForumDetailSheet.Compose(
                    parentId = null,
                    replyToName = comment.authorName,
                    replyToContent = null,
                    replyToTitle = null,
                    quotingArticle = false,
                ),
                replyField = bodyFieldFromText(comment.content),
                editingCommentId = comment.id,
                replyError = null,
                replyComposeMode = ForumReplyComposeMode.Edit,
                replyComposerExpanded = true,
            )
        }
    }

    private fun confirmDeleteComment() {
        if (!NoveliaFeatureFlags.commentActionsEnabled) return
        val commentId = _uiState.value.pendingDeleteCommentId ?: return
        viewModelScope.launch {
            try {
                val comment = findComment(_uiState.value.comments, commentId)
                if (comment == null || !canEditComment(
                        comment,
                        _uiState.value.currentUserId,
                        _uiState.value.currentUsername,
                        _uiState.value.isAdmin,
                        System.currentTimeMillis(),
                    )
                ) {
                    _effects.tryEmit(NoveliaForumDetailEffect.ShowToast.Res(R.string.forum_edit_window_expired))
                    _uiState.update { it.copy(pendingDeleteCommentId = null) }
                    return@launch
                }
                repository.deleteComment(commentId)
                _uiState.update {
                    it.copy(
                        comments = markCommentDeleted(it.comments, commentId).toImmutableList(),
                        pendingDeleteCommentId = null,
                    )
                }
                _effects.tryEmit(NoveliaForumDetailEffect.ShowToast.Res(R.string.forum_comment_delete_success))
            } catch (e: Exception) {
                _uiState.update { it.copy(pendingDeleteCommentId = null) }
                _effects.tryEmit(NoveliaForumDetailEffect.ShowToast.Text(e.toUserMessage(R.string.forum_delete_failed)))
            }
        }
    }

    private fun markCommentDeleted(comments: List<ForumComment>, id: String): List<ForumComment> =
        comments.map { comment ->
            if (comment.id == id) {
                comment.copy(content = "", status = 2)
            } else {
                comment.copy(replies = markCommentDeleted(comment.replies, id))
            }
        }

    private fun updateCommentContent(
        comments: List<ForumComment>,
        id: String,
        content: String,
    ): List<ForumComment> = comments.map { comment ->
        if (comment.id == id) {
            comment.copy(content = content)
        } else {
            comment.copy(replies = updateCommentContent(comment.replies, id, content))
        }
    }

    private suspend fun persistDraft(key: String, text: String) {
        if (text.isBlank()) {
            draftStore.clearDraft(key)
        } else {
            draftStore.saveDraft(key, title = "", body = text)
        }
    }

    private fun loadMoreComments() {
        val state = _uiState.value
        if (state.commentsLoadingMore || !state.commentsHasMore || articleId.isBlank()) return
        val nextPage = state.commentPage + 1
        _uiState.update { it.copy(commentsLoadingMore = true, commentsAppendError = null) }
        viewModelScope.launch {
            try {
                val page = repository.listComments(articleId, nextPage)
                _uiState.update { s ->
                    val merged = (s.comments + page.items).distinctBy { it.id }
                    s.copy(
                        comments = merged.toImmutableList(),
                        commentPage = nextPage,
                        commentsHasMore = page.items.size >= COMMENT_PAGE_SIZE,
                        commentsLoadingMore = false,
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        commentsLoadingMore = false,
                        commentsAppendError = e.toUserMessage(
                            R.string.forum_load_more_comments_failed
                        ),
                    )
                }
            }
        }
    }

    /**
     * 展开某条顶层评论的回复：嵌入的 replies 可能被服务端截断（replyCount > replies.size）。
     * 按已加载条数推页（上游 20/页），与已嵌入的回复合并去重。
     */
    private fun loadMoreReplies(rootId: String) {
        if (rootId.isBlank() || articleId.isBlank()) return
        val target = _uiState.value.comments.firstOrNull { it.id == rootId } ?: return
        if (target.replyCount <= target.replies.size) return
        val page = target.replies.size / REPLY_PAGE_SIZE
        viewModelScope.launch {
            try {
                val loaded = repository.listReplies(articleId, rootId, page)
                _uiState.update { state ->
                    state.copy(
                        comments = state.comments.map { top ->
                            if (top.id != rootId) {
                                top
                            } else {
                                top.copy(
                                    replies = (top.replies + loaded.items).distinctBy { it.id },
                                )
                            }
                        }.toImmutableList(),
                    )
                }
            } catch (e: Exception) {
                _effects.tryEmit(
                    NoveliaForumDetailEffect.ShowToast.Text(
                        e.toUserMessage(R.string.forum_load_replies_failed)
                    )
                )
            }
        }
    }

    /**
     * 新契约是扁平两层：回复一律挂 rootId（不是父评论 id），顶层 rootId == null。
     * 若服务端把回复也混进 items，按 rootId 归并回顶层 —— 回复的回复同样归到同一条 rootId。
     */
    private fun buildTwoLevelTree(items: List<ForumComment>): List<ForumComment> {
        val topLevel = items.filter { it.rootId == null }
        val repliesByRoot = items.filter { it.rootId != null }.groupBy { it.rootId }
        if (repliesByRoot.isEmpty()) return topLevel
        return topLevel.map { top ->
            val known = top.replies.mapTo(HashSet()) { it.id }
            val extra = repliesByRoot[top.id].orEmpty().filter { it.id !in known }
            if (extra.isEmpty()) top else top.copy(replies = top.replies + extra)
        }
    }

    private fun loadArticle(id: String, force: Boolean) {
        if (id.isBlank()) return
        articleId = id
        loadJob?.cancel()
        _uiState.update { it.copy(loading = true, error = null) }
        loadJob = viewModelScope.launch {
            try {
                val detail = repository.getArticle(id, page = 0, force = force)
                _uiState.update {
                    it.copy(
                        loading = false,
                        article = detail.article,
                        content = detail.content,
                        comments = buildTwoLevelTree(detail.comments).toImmutableList(),
                        commentPage = 0,
                        commentsHasMore = detail.comments.size >= COMMENT_PAGE_SIZE,
                        commentsAppendError = null,
                        error = null,
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        loading = false,
                        error = e.toUserMessage(R.string.forum_load_failed),
                    )
                }
            }
        }
    }

    companion object {
        private const val COMMENT_PAGE_SIZE = 10

        /** 帖内回复分页（上游固定 20/页）。 */
        private const val REPLY_PAGE_SIZE = 20

        private const val DRAFT_DEBOUNCE_MS = 500L

        fun replyDraftKey(articleId: String, parentId: String?): String {
            return "reply_${articleId}_${parentId ?: "root"}"
        }
    }
}

