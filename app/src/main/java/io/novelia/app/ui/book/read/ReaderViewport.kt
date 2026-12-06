// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.read

import androidx.compose.runtime.Immutable
import io.novelia.app.feature.reader.core.model.ReaderPadding
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

@Immutable
enum class ReaderLayoutMode {
    PAGED,
    SCROLL,
    DOUBLE_PAGE,
}

@Immutable
data class ReaderViewport(
    val widthPx: Int,
    val heightPx: Int,
    val density: Float,
    val contentPadding: ReaderPadding = ReaderPadding(),
    val mode: ReaderLayoutMode = ReaderLayoutMode.PAGED,
) {
    val contentWidthPx: Int get() = (widthPx - contentPadding.left - contentPadding.right).coerceAtLeast(0)
    val contentHeightPx: Int get() = (heightPx - contentPadding.top - contentPadding.bottom).coerceAtLeast(0)
    val isReady: Boolean get() = contentWidthPx > 0 && contentHeightPx > 0 && density > 0f
}

@Immutable
data class ReaderLayoutResult(
    val revision: Long,
    val pageIndex: Int,
    val viewport: ReaderViewport,
)

interface ReaderLayoutController {
    val viewport: StateFlow<ReaderViewport?>
    val layoutResults: Flow<ReaderLayoutResult>

    fun updateViewport(viewport: ReaderViewport)

    fun requestRelayout()

    suspend fun awaitViewport(timeoutMillis: Long = VIEWPORT_WAIT_TIMEOUT_MILLIS): ReaderViewport?

    companion object {
        const val VIEWPORT_WAIT_TIMEOUT_MILLIS = 2_000L
    }
}

/**
 * Publishes the Compose viewport to the Canvas pagination environment and exposes layout revisions.
 */
internal class ReaderLayoutCoordinator(
    private val updateLayoutSize: (width: Int, height: Int) -> Unit,
    private val relayoutContent: () -> Unit,
) : ReaderLayoutController {

    private val _viewport = MutableStateFlow<ReaderViewport?>(null)
    override val viewport: StateFlow<ReaderViewport?> = _viewport.asStateFlow()

    private val _layoutResults = MutableSharedFlow<ReaderLayoutResult>(extraBufferCapacity = 16)
    override val layoutResults: Flow<ReaderLayoutResult> = _layoutResults.asSharedFlow()

    private var appliedContentWidth = 0
    private var appliedContentHeight = 0
    private var layoutRevision = 0L

    override fun updateViewport(viewport: ReaderViewport) {
        if (!viewport.isReady) return
        _viewport.value = viewport
        if (
            viewport.contentWidthPx == appliedContentWidth &&
            viewport.contentHeightPx == appliedContentHeight
        ) return
        appliedContentWidth = viewport.contentWidthPx
        appliedContentHeight = viewport.contentHeightPx
        updateLayoutSize(appliedContentWidth, appliedContentHeight)
    }

    override fun requestRelayout() {
        relayoutContent()
    }

    override suspend fun awaitViewport(timeoutMillis: Long): ReaderViewport? {
        return withTimeoutOrNull(timeoutMillis) {
            viewport.filter { it?.isReady == true }.first()
        }
    }

    fun publishPageLayout(pageIndex: Int) {
        val currentViewport = _viewport.value ?: return
        _layoutResults.tryEmit(
            ReaderLayoutResult(
                revision = ++layoutRevision,
                pageIndex = pageIndex,
                viewport = currentViewport,
            )
        )
    }
}