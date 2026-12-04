package io.novelia.app.feature.reader.platform

import io.novelia.app.feature.reader.core.model.ReaderPage
import io.novelia.app.feature.reader.core.model.ReaderPageId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class ReaderPaginationBatchTest {
    @Test
    fun chapterLayoutIdentityChangesForPresentationAndResolutionInputs() {
        val identity = layoutIdentity()

        assertFalse(identity == layoutIdentity(displayTitle = "new title"))
        assertFalse(identity == layoutIdentity(isVolume = true))
        assertFalse(identity == layoutIdentity(sourceHash = 2))
        assertFalse(identity == layoutIdentity(chapterBaseUrl = "https://cdn.example/"))
        assertEquals(identity, identity.copy())
    }

    @Test
    fun chapterExceptionBecomesAnExplicitLocalFailure() = runBlocking {
        val result = paginateReaderChapterSafely {
            error("broken chapter")
        }

        assertEquals(
            ReaderChapterPaginationResult.Unsupported("exception:IllegalStateException"),
            result,
        )
    }

    @Test
    fun cancellationStillStopsPaginationGeneration() {
        try {
            runBlocking {
                paginateReaderChapterSafely {
                    throw CancellationException("new generation")
                }
            }
            fail("CancellationException should propagate")
        } catch (_: CancellationException) {
            // Expected: a new pagination generation must stop this one immediately.
        }
    }

    @Test
    fun adjacentFailureKeepsCurrentPagesAndReportsTheFailure() {
        val batch = collectReaderPaginationBatch(
            currentChapterIndex = 2,
            results = listOf(
                1 to ReaderChapterPaginationResult.Unsupported("html"),
                2 to ReaderChapterPaginationResult.Success(listOf(page(2))),
                3 to ReaderChapterPaginationResult.Success(listOf(page(3))),
            ),
        )

        assertTrue(batch.hasCurrentChapter)
        assertEquals(listOf(2, 3), batch.pages.map { it.id.chapterIndex })
        assertEquals(mapOf(1 to "html"), batch.unsupportedChapters)
    }

    @Test
    fun currentFailureIsExplicitEvenWhenAdjacentPagesSucceeded() {
        val batch = collectReaderPaginationBatch(
            currentChapterIndex = 2,
            results = listOf(
                1 to ReaderChapterPaginationResult.Success(listOf(page(1))),
                2 to ReaderChapterPaginationResult.Unsupported("image-size:x"),
            ),
        )

        assertFalse(batch.hasCurrentChapter)
        assertEquals(listOf(1), batch.pages.map { it.id.chapterIndex })
        assertEquals(mapOf(2 to "image-size:x"), batch.unsupportedChapters)
        assertEquals("image-size:x", batch.failureReasonFor(2))
        assertEquals(null, batch.failureReasonFor(1))
    }

    private fun page(chapterIndex: Int) = ReaderPage(
        id = ReaderPageId(chapterIndex, 0),
        chapterTitle = "chapter-$chapterIndex",
        text = "content",
        widthPx = 100,
        heightPx = 100,
        contentTopPx = 0f,
        contentBottomPx = 100f,
        elements = emptyList(),
        revision = 1,
    )

    private fun layoutIdentity(
        displayTitle: String = "chapter",
        isVolume: Boolean = false,
        sourceHash: Int = 1,
        chapterBaseUrl: String = "https://example/",
    ) = ReaderChapterLayoutIdentity(
        chapterIndex = 1,
        chapterUrl = "chapter-url",
        chapterBaseUrl = chapterBaseUrl,
        displayTitle = displayTitle,
        isVolume = isVolume,
        contentHash = 1,
        contentProcessesHash = 1,
        sourceHash = sourceHash,
        bookUrl = "book-url",
        bookOrigin = "origin",
    )
}
