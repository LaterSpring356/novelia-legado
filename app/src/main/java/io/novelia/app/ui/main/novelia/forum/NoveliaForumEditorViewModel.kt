package io.novelia.app.ui.main.novelia.forum

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.R
import io.novelia.app.data.novelia.api.toUserMessage
import io.novelia.app.data.novelia.forum.ForumDraftGateway
import io.novelia.app.data.novelia.forum.NoveliaForumWriteDisabledException
import io.novelia.app.data.novelia.auth.NoveliaJwtClaims
import io.novelia.app.data.novelia.forum.NoveliaForumWriteGuard
import io.novelia.app.domain.novelia.NoveliaForumRepository
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.novelia.NoveliaCapabilities
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import splitties.init.appCtx

class NoveliaForumEditorViewModel(
    private val repository: NoveliaForumRepository,
    private val draftStore: ForumDraftGateway,
    private val sessionGateway: NoveliaSessionGateway,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NoveliaForumEditorUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<NoveliaForumEditorEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    private var draftKey: String = DRAFT_NEW

    init {
        viewModelScope.launch {
            sessionGateway.observeSession().collect { session ->
                _uiState.update {
                    it.copy(canPostAnnouncements = NoveliaJwtClaims.isAdmin(session?.accessToken))
                }
            }
        }
    }

    fun onIntent(intent: NoveliaForumEditorIntent) {
        when (intent) {
            is NoveliaForumEditorIntent.Load -> load(intent.articleId)
            is NoveliaForumEditorIntent.ChangeTitle -> {
                _uiState.update { it.copy(title = intent.value, error = null, errorRes = null) }
                persistDraft()
            }
            is NoveliaForumEditorIntent.ChangeBody -> {
                _uiState.update { it.copy(bodyField = intent.value, error = null, errorRes = null) }
                persistDraft()
            }
            is NoveliaForumEditorIntent.ApplyPalette -> {
                _uiState.update {
                    it.copy(
                        bodyField = it.bodyField.applyPalette(intent.actionId),
                        error = null,
                        errorRes = null,
                        composeMode = ForumReplyComposeMode.Edit,
                    )
                }
                persistDraft()
            }
            is NoveliaForumEditorIntent.SetComposeMode -> {
                _uiState.update { it.copy(composeMode = intent.mode) }
            }
            is NoveliaForumEditorIntent.ChangeCategory -> {
                _uiState.update { it.copy(category = intent.value) }
                persistDraft()
            }
            is NoveliaForumEditorIntent.Submit -> submit()
        }
    }

    private fun load(articleId: String?) {
        draftKey = articleId?.let { "edit_$it" } ?: DRAFT_NEW
        if (articleId.isNullOrBlank()) {
            _uiState.update {
                it.copy(articleId = null, loading = false, category = ForumCategory.Novel.apiValue)
            }
            viewModelScope.launch {
                val value = draftStore.observeDraft(draftKey).first()
                if (value != null) {
                    _uiState.update { state ->
                        if (state.title.isEmpty() && state.body.isEmpty()) {
                            state.copy(
                                title = value.title,
                                bodyField = bodyFieldFromText(value.body),
                                // 旧草稿的分类是 General/Guide/Support：归一为 slug，正文照旧恢复。
                                category = normalizeForumCategorySlug(value.category),
                                draftSavedAt = value.updatedAt.takeIf { it > 0L },
                            )
                        } else {
                            state.copy(
                                draftSavedAt = value.updatedAt.takeIf { it > 0L },
                            )
                        }
                    }
                }
            }
            return
        }
        _uiState.update { it.copy(loading = true, error = null, errorRes = null, articleId = articleId) }
        viewModelScope.launch {
            try {
                val detail = repository.getArticle(articleId, page = 0, force = false)
                _uiState.update {
                    it.copy(
                        loading = false,
                        articleId = articleId,
                        title = detail.article.title,
                        bodyField = bodyFieldFromText(detail.content),
                        category = detail.article.category ?: ForumCategory.Novel.apiValue,
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        loading = false,
                        error = e.forumErrorText(),
                        errorRes = R.string.forum_load_post_failed,
                    )
                }
            }
        }
    }

    private fun persistDraft() {
        val state = _uiState.value
        viewModelScope.launch {
            draftStore.saveDraft(draftKey, state.title, state.body, category = state.category)
            val savedAt = System.currentTimeMillis()
            _uiState.update { it.copy(draftSavedAt = savedAt) }
        }
    }

    private fun submit() {
        val state = _uiState.value
        if (state.title.isBlank() || state.body.isBlank()) {
            _effects.tryEmit(NoveliaForumEditorEffect.ShowToastRes(R.string.forum_editor_empty))
            return
        }
        if (!NoveliaForumWriteGuard.enabled) {
            _effects.tryEmit(NoveliaForumEditorEffect.ShowToastRes(R.string.forum_write_disabled))
            return
        }
        viewModelScope.launch {
            val session = sessionGateway.getSession()
            if (!NoveliaCapabilities.mayAttemptWrite(
                    session?.user,
                    session?.expiresAtMillis,
                    System.currentTimeMillis(),
                )
            ) {
                _effects.tryEmit(NoveliaForumEditorEffect.ShowToastRes(R.string.novelia_write_permission_required))
                return@launch
            }
            submitAuthorized(state)
        }
    }

    private fun submitAuthorized(state: NoveliaForumEditorUiState) {
        _uiState.update { it.copy(submitting = true, error = null, errorRes = null) }
        viewModelScope.launch {
            try {
                if (state.articleId != null) {
                    repository.updateArticle(
                        id = state.articleId,
                        title = state.title,
                        body = state.body,
                        category = state.category,
                    )
                } else {
                    repository.createArticle(state.category, state.title, state.body)
                }
                draftStore.clearDraft(draftKey)
                _uiState.update { it.copy(submitting = false, saved = true, draftSavedAt = null) }
                _effects.tryEmit(NoveliaForumEditorEffect.Saved)
            } catch (e: NoveliaForumWriteDisabledException) {
                _uiState.update { it.copy(submitting = false, error = e.message, errorRes = null) }
                _effects.tryEmit(
                    NoveliaForumEditorEffect.ShowToastText(
                        e.message ?: appCtx.getString(R.string.forum_editor_write_closed),
                    )
                )
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        submitting = false,
                        error = e.forumErrorText(),
                        errorRes = R.string.forum_submit_failed,
                    )
                }
            }
        }
    }

    /**
     * 服务端/异常自带的文案优先；没有可透出的文案时回落 [NoveliaForumEditorUiState.errorRes]。
     * 这里不能触发 splitties appCtx —— 提交失败路径在纯 JVM 单测覆盖内。
     */
    private fun Throwable.forumErrorText(): String? =
        toUserMessage(fallback = "").takeIf { it.isNotBlank() }

    private companion object {
        const val DRAFT_NEW = "new"
    }
}
