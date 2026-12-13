// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.feature.reader.core.navigation

import io.novelia.app.feature.reader.core.model.ReaderElement
import io.novelia.app.feature.reader.core.model.ReaderPageWindow

/** Stable chapter-local reading position shared by page, scroll, search and restore paths. */
data class ReaderReadAnchor(
    val chapterIndex: Int,
    val chapterPosition: Int,
)

/**
 * Distinguishes a live scroll-position report from an externally requested restore.
 *
 * The scroll reader writes the first visible body anchor back to the host. Without this
 * guard the same anchor immediately re-enters the restore effect and snaps an arbitrary
 * in-line scroll offset to the line top.
 */
object ReaderScrollAnchorFeedbackPolicy {
    fun isOwnEcho(
        saved: ReaderReadAnchor?,
        lastReported: ReaderReadAnchor?,
    ): Boolean = saved != null && saved == lastReported
}

/** Resolves a chapter-local character anchor to the scroll offset that puts it at the viewport top. */
object ReaderScrollAnchorResolver {
    fun offsetForPosition(
        window: ReaderPageWindow,
        anchor: ReaderReadAnchor,
    ): Float? {
        val page = window.current ?: return null
        if (page.isPlaceholder || page.id.chapterIndex != anchor.chapterIndex) return null

        val bodyTexts = page.elements
            .asSequence()
            .filterIsInstance<ReaderElement.Text>()
            .filterNot { it.emphasized }
            .toList()
        if (bodyTexts.isEmpty()) return null

        fun start(text: ReaderElement.Text): Int = text.chapterPosition
        val pageStart = bodyTexts.minOf(::start)
        val pageEnd = bodyTexts.maxOf { start(it) + it.value.length.coerceAtLeast(1) }
        if (anchor.chapterPosition !in pageStart until pageEnd) return null
        fun end(text: ReaderElement.Text): Int =
            text.chapterPosition + text.value.length.coerceAtLeast(1)

        val target = bodyTexts.firstOrNull { anchor.chapterPosition in start(it) until end(it) }
            ?: bodyTexts.filter { start(it) >= anchor.chapterPosition }
                .minWithOrNull(compareBy<ReaderElement.Text> { start(it) }.thenBy { it.bounds.top })
            ?: bodyTexts.filter { start(it) <= anchor.chapterPosition }
                .maxWithOrNull(compareBy<ReaderElement.Text> { start(it) }.thenBy { it.bounds.top })
            ?: return null

        val viewportExtent = (page.contentBottomPx - page.contentTopPx).coerceAtLeast(0f)
        val minOffset = minOf(0f, viewportExtent - page.scrollExtentPx)
        return (page.contentTopPx - target.bounds.top).coerceIn(minOffset, 0f)
    }
}
