package io.novelia.app.ui.book.info.comment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.R
import io.novelia.app.ui.main.novelia.NoveliaFeatureFlags
import io.novelia.app.constant.AppLog
import io.novelia.app.data.novelia.api.NoveliaHttpException
import io.novelia.app.data.novelia.api.toUserMessage
import io.novelia.app.data.novelia.forum.ForumBlacklistGateway
import io.novelia.app.data.novelia.forum.NoveliaForumWriteDisabledException
import io.novelia.app.data.novelia.forum.NoveliaForumWriteGuard
import io.novelia.app.domain.novelia.ForumComment
import io.novelia.app.domain.novelia.NoveliaForumRepository
import io.novelia.app.domain.novelia.NoveliaPage
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.novelia.NoveliaCapabilities
import io.novelia.app.domain.novelia.NoveliaUserRole
import io.novelia.app.ui.main.novelia.forum.ForumReplyComposeMode
import io.novelia.app.ui.main.novelia.forum.ForumReplyError
import io.novelia.app.ui.main.novelia.forum.applyPalette
import io.novelia.app.ui.main.novelia.forum.bodyFieldFromText
import io.novelia.app.ui.main.novelia.forum.resolveReplyRootId
import io.novelia.app.ui.main.novelia.forum.canEditComment
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.SerializationException
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import splitties.init.appCtx
import java.io.IOException

class WebNovelCommentViewModel(
    private val repository: NoveliaForumRepository,
    private val blacklistStore: ForumBlacklistGateway,
    private val sessionGateway: NoveliaSessionGateway,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WebNovelCommentUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<WebNovelCommentEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    private var loadJob: Job? = null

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
                        currentUserId = session?.user?.id,
                        currentUsername = session?.user?.username,
                        isAdmin = session?.user?.role == NoveliaUserRole.Admin,
                    )
                }
            }
        }
    }

    fun onIntent(intent: WebNovelCommentIntent) {
        when (intent) {
            is WebNovelCommentIntent.Load -> load(intent.site, force = false)
            WebNovelCommentIntent.Refresh -> {
                val site = _uiState.value.site
                if (site.isNotBlank()) load(site, force = true)
            }
            WebNovelCommentIntent.LoadMore -> loadMore()
            WebNovelCommentIntent.OpenComment -> openCompose(
                parentId = null,
                replyToName = null,
                replyToContent = null,
                replyToTitle = null,
                quotingArticle = true,
            )
            is WebNovelCommentIntent.OpenReply -> {
                val comment = findComment(_uiState.value.comments, intent.commentId)
                openCompose(
                    parentId = intent.commentId,
                    replyToName = intent.authorName ?: comment?.authorName,
                    replyToContent = comment?.content,
                    replyToTitle = null,
                    quotingArticle = false,
                )
            }
            WebNovelCommentIntent.DismissCompose -> dismissCompose()
            is WebNovelCommentIntent.ReplyTextChanged -> _uiState.update {
                it.copy(replyField = intent.value, replyError = null)
            }
            is WebNovelCommentIntent.SetComposeMode -> _uiState.update {
                it.copy(replyComposeMode = intent.mode)
            }
            is WebNovelCommentIntent.SetComposerExpanded -> _uiState.update {
                it.copy(replyComposerExpanded = intent.expanded)
            }
            is WebNovelCommentIntent.ApplyPalette -> applyPalette(intent.actionId)
            WebNovelCommentIntent.SubmitCompose -> submitCompose()
            is WebNovelCommentIntent.EditComment -> editComment(intent.commentId)
            is WebNovelCommentIntent.DeleteComment -> _uiState.update {
                it.copy(pendingDeleteCommentId = intent.commentId)
            }
            WebNovelCommentIntent.ConfirmDeleteComment -> confirmDeleteComment()
            WebNovelCommentIntent.CancelDeleteComment -> _uiState.update {
                it.copy(pendingDeleteCommentId = null)
            }
            is WebNovelCommentIntent.BlockUser -> viewModelScope.launch {
                blacklistStore.add(intent.username)
                _effects.tryEmit(
                    WebNovelCommentEffect.ShowToast(
                        appCtx.getString(R.string.forum_user_blocked, intent.username)
                    )
                )
            }
            is WebNovelCommentIntent.UnblockUser -> viewModelScope.launch {
                blacklistStore.remove(intent.username)
                _effects.tryEmit(
                    WebNovelCommentEffect.ShowToast(
                        appCtx.getString(R.string.forum_user_unblocked, intent.username)
                    )
                )
            }
        }
    }

    private fun openCompose(
        parentId: String?,
        replyToName: String?,
        replyToContent: String?,
        replyToTitle: String?,
        quotingArticle: Boolean,
    ) {
        viewModelScope.launch {
            val token = sessionGateway.getSession()?.accessToken
            if (token.isNullOrBlank()) {
                _effects.tryEmit(WebNovelCommentEffect.RequireLogin())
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
                    WebNovelCommentEffect.ShowToast(appCtx.getString(R.string.novelia_write_permission_required))
                )
                return@launch
            }
            _uiState.update {
                it.copy(
                    compose = WebNovelCommentCompose(
                        parentId = parentId,
                        replyToName = replyToName,
                        replyToContent = replyToContent,
                        replyToTitle = replyToTitle,
                        quotingArticle = quotingArticle,
                    ),
                    replyField = bodyFieldFromText(""),
                    replyError = null,
                    replySubmitting = false,
                    replyComposeMode = ForumReplyComposeMode.Edit,
                    replyComposerExpanded = false,
                    editingCommentId = null,
                )
            }
        }
    }

    private fun dismissCompose() {
        _uiState.update {
            it.copy(
                compose = null,
                replyField = bodyFieldFromText(""),
                replyError = null,
                replySubmitting = false,
                replyComposeMode = ForumReplyComposeMode.Edit,
                replyComposerExpanded = false,
                editingCommentId = null,
            )
        }
    }

    private fun applyPalette(actionId: String) {
        _uiState.update {
            it.copy(
                replyField = it.replyField.applyPalette(actionId),
                replyError = null,
                replyComposeMode = ForumReplyComposeMode.Edit,
            )
        }
    }

    private fun submitCompose() {
        val compose = _uiState.value.compose ?: return
        val site = _uiState.value.site
        val text = _uiState.value.replyText.trim()
        if (site.isBlank()) return
        if (text.isEmpty()) {
            _uiState.update { it.copy(replyError = ForumReplyError.Res(R.string.forum_reply_empty)) }
            return
        }
        if (!NoveliaForumWriteGuard.enabled) {
            _effects.tryEmit(
                WebNovelCommentEffect.ShowToast(
                    appCtx.getString(R.string.novelia_comment_write_disabled)
                )
            )
            return
        }
        _uiState.update { it.copy(replySubmitting = true, replyError = null) }
        viewModelScope.launch {
            try {
                val editingId = _uiState.value.editingCommentId
                if (editingId != null) {
                    repository.updateCommentBySite(editingId, text)
                } else {
                    repository.createCommentBySite(
                        site = site,
                        body = text,
                        // 回复一律挂顶层 rootId，不是被回复评论的 id。
                        parentId = resolveReplyRootId(_uiState.value.comments, compose.parentId),
                    )
                }
                _uiState.update {
                    it.copy(
                        replySubmitting = false,
                        compose = null,
                        comments = if (editingId != null) {
                            updateCommentContent(it.comments, editingId, text).toImmutableList()
                        } else it.comments,
                        replyField = bodyFieldFromText(""),
                        replyComposeMode = ForumReplyComposeMode.Edit,
                        replyComposerExpanded = false,
                        editingCommentId = null,
                    )
                }
                if (editingId == null) {
                    _effects.tryEmit(WebNovelCommentEffect.ShowToast(appCtx.getString(R.string.forum_reply_sent)))
                } else {
                    _effects.tryEmit(WebNovelCommentEffect.ShowToastRes(R.string.forum_comment_updated))
                }
                load(site, force = true)
            } catch (e: NoveliaForumWriteDisabledException) {
                _uiState.update {
                    it.copy(
                        replySubmitting = false,
                        replyError = ForumReplyError.Text(
                            e.message ?: appCtx.getString(R.string.novelia_comment_write_disabled),
                        ),
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        replySubmitting = false,
                        replyError = ForumReplyError.Text(
                            e.toUserMessage(R.string.forum_send_failed),
                        ),
                    )
                }
            }
        }
    }

    private fun editComment(commentId: String) {
        if (!NoveliaFeatureFlags.commentActionsEnabled) return
        val comment = findComment(_uiState.value.comments, commentId) ?: return
        if (!canEditComment(
                comment,
                _uiState.value.currentUserId,
                _uiState.value.currentUsername,
                _uiState.value.isAdmin,
                System.currentTimeMillis(),
            )
        ) {
            _effects.tryEmit(WebNovelCommentEffect.ShowToast(appCtx.getString(R.string.forum_edit_window_expired)))
            return
        }
        _uiState.update {
            it.copy(
                compose = WebNovelCommentCompose(
                    parentId = null,
                    replyToName = comment.authorName,
                    replyToContent = null,
                    replyToTitle = null,
                    quotingArticle = false,
                ),
                replyField = bodyFieldFromText(comment.content),
                editingCommentId = comment.id,
                replyComposeMode = ForumReplyComposeMode.Edit,
                replyComposerExpanded = true,
            )
        }
    }

    private fun confirmDeleteComment() {
        if (!NoveliaFeatureFlags.commentActionsEnabled) return
        val id = _uiState.value.pendingDeleteCommentId ?: return
        viewModelScope.launch {
            try {
                val comment = findComment(_uiState.value.comments, id)
                if (comment == null || !canEditComment(
                        comment,
                        _uiState.value.currentUserId,
                        _uiState.value.currentUsername,
                        _uiState.value.isAdmin,
                        System.currentTimeMillis(),
                    )
                ) {
                    _effects.tryEmit(WebNovelCommentEffect.ShowToast(appCtx.getString(R.string.forum_edit_window_expired)))
                } else {
                    repository.deleteCommentBySite(id)
                    _uiState.update {
                        it.copy(comments = markCommentDeleted(it.comments, id).toImmutableList())
                    }
                    _effects.tryEmit(WebNovelCommentEffect.ShowToast(appCtx.getString(R.string.forum_comment_delete_success)))
                }
            } catch (e: Exception) {
                _effects.tryEmit(WebNovelCommentEffect.ShowToast(e.toUserMessage(R.string.forum_delete_failed)))
            } finally {
                _uiState.update { it.copy(pendingDeleteCommentId = null) }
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

    private fun findComment(comments: List<ForumComment>, id: String): ForumComment? {
        if (id.isBlank()) return null
        for (comment in comments) {
            if (comment.id == id) return comment
            comment.replies.firstOrNull { it.id == id }?.let { return it }
        }
        return null
    }

    private fun load(site: String, force: Boolean) {
        if (site.isBlank()) return
        if (!force && site == _uiState.value.site && _uiState.value.comments.isNotEmpty()) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    site = site,
                    loading = true,
                    loadingMore = false,
                    error = null,
                    appendError = null,
                    comments = if (force || site != it.site) {
                        persistentListOf()
                    } else {
                        it.comments
                    },
                    commentPage = -1,
                    hasMore = true,
                )
            }
            try {
                val page = fetchCommentsWithRetry(site, page = 0)
                if (!isActive) return@launch
                _uiState.update {
                    it.copy(
                        loading = false,
                        comments = page.items.toImmutableList(),
                        commentPage = 0,
                        hasMore = page.hasMore(COMMENT_PAGE_SIZE),
                        error = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isActive) return@launch
                AppLog.put("加载网络小说评论失败 site=$site\n${e.localizedMessage}", e)
                _uiState.update {
                    it.copy(
                        loading = false,
                        error = e.toUserMessage(R.string.novelia_comment_load_failed),
                    )
                }
            }
        }
    }

    private fun loadMore() {
        val state = _uiState.value
        if (state.loadingMore || !state.hasMore || state.site.isBlank() || state.loading) return
        if (state.comments.isEmpty()) return
        val nextPage = state.commentPage + 1
        viewModelScope.launch {
            _uiState.update { it.copy(loadingMore = true, appendError = null) }
            try {
                val page = fetchCommentsWithRetry(state.site, page = nextPage)
                _uiState.update {
                    val merged = (it.comments + page.items).distinctBy { c -> c.id }
                    it.copy(
                        loadingMore = false,
                        comments = merged.toImmutableList(),
                        commentPage = nextPage,
                        hasMore = page.hasMore(COMMENT_PAGE_SIZE),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        loadingMore = false,
                        appendError = e.toUserMessage(R.string.forum_load_more_failed),
                    )
                }
            }
        }
    }

    private suspend fun fetchCommentsWithRetry(
        site: String,
        page: Int,
    ): NoveliaPage<ForumComment> {
        var lastError: Exception? = null
        repeat(COMMENT_FETCH_ATTEMPTS) { attempt ->
            try {
                return repository.listCommentsBySite(site, page)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (attempt < COMMENT_FETCH_ATTEMPTS - 1 && e.isRetryableConnectionError()) {
                    delay(COMMENT_RETRY_DELAY_MS * (attempt + 1))
                } else {
                    throw e
                }
            }
        }
        throw lastError ?: IOException(appCtx.getString(R.string.novelia_comment_load_failed))
    }

    companion object {
        private const val COMMENT_PAGE_SIZE = 10
        private const val COMMENT_FETCH_ATTEMPTS = 4
        private const val COMMENT_RETRY_DELAY_MS = 700L
    }
}

private fun Exception.isRetryableConnectionError(): Boolean {
    // NoveliaHttpException 继承 IOException：只有网络语义状态码值得重试，
    // 其余 4xx（404/403 等）重试没有意义；200 但响应体非 JSON（截断/CDN 拦截）
    // 走 SerializationException，同样值得重试
    if (this is NoveliaHttpException) {
        return statusCode in 500..599 || statusCode == 408 || statusCode == 429
    }
    if (this is SerializationException) return true
    val message = (localizedMessage ?: message).orEmpty().lowercase()
    return this is IOException ||
        message.contains("connection") ||
        message.contains("reset") ||
        message.contains("closed") ||
        message.contains("timeout") ||
        message.contains("unreachable")
}

