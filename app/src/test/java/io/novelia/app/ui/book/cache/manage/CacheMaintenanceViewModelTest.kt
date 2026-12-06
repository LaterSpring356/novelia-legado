package io.novelia.app.ui.book.cache.manage

import io.novelia.app.domain.gateway.BookCacheMaintenanceGateway
import io.novelia.app.domain.model.DeletedChapterCache
import io.novelia.app.domain.model.OrphanedChapterGroup
import io.novelia.app.domain.model.OrphanRecoveryPreview
import io.novelia.app.domain.model.RecoveredChapterCache
import io.novelia.app.domain.model.RecountOutcome
import io.novelia.app.domain.model.WordCountRecountTarget
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CacheMaintenanceViewModelTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `busy scan ignores duplicate start`() = runTest {
        val gateway = FakeGateway()
        val viewModel = CacheMaintenanceViewModel(gateway)

        viewModel.onIntent(CacheMaintenanceIntent.Scan)
        runCurrent()
        viewModel.onIntent(CacheMaintenanceIntent.Scan)
        runCurrent()

        assertEquals(1, gateway.orphanScans)
        assertEquals(CacheMaintenanceBusyKind.Scan, viewModel.uiState.value.busyKind)
    }

    @Test
    fun `switching tabs cancels old scan without writing old results`() = runTest {
        val gateway = FakeGateway()
        val viewModel = CacheMaintenanceViewModel(gateway)

        viewModel.onIntent(CacheMaintenanceIntent.Scan)
        runCurrent()
        viewModel.onIntent(
            CacheMaintenanceIntent.SelectTab(CacheMaintenanceTab.WordCount)
        )
        runCurrent()

        assertEquals(CacheMaintenanceTab.WordCount, viewModel.uiState.value.tab)
        assertFalse(viewModel.uiState.value.isBusy)
        gateway.orphanResult.complete(
            listOf(OrphanedChapterGroup("old", "Old", listOf("stale.nb"), 1, false))
        )
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.orphanGroups.isEmpty())
    }

    @Test
    fun `successful scan keeps immutable result in state`() = runTest {
        val gateway = FakeGateway()
        val viewModel = CacheMaintenanceViewModel(gateway)
        val group = OrphanedChapterGroup("book", "Book", listOf("old.nb"), 12, false)

        viewModel.onIntent(CacheMaintenanceIntent.Scan)
        runCurrent()
        gateway.orphanResult.complete(listOf(group))
        advanceUntilIdle()

        assertEquals(listOf(group), viewModel.uiState.value.orphanGroups)
        assertTrue(viewModel.uiState.value.hasScanned)
        assertEquals(null, viewModel.uiState.value.busyKind)
    }

    @Test
    fun `switching tabs preserves scan state and tab-owned result`() = runTest {
        val gateway = FakeGateway()
        val viewModel = CacheMaintenanceViewModel(gateway)
        val group = OrphanedChapterGroup("book", "Book", listOf("old.nb"), 12, false)

        viewModel.onIntent(CacheMaintenanceIntent.Scan)
        runCurrent()
        gateway.orphanResult.complete(listOf(group))
        advanceUntilIdle()
        viewModel.onIntent(CacheMaintenanceIntent.ToggleOrphanBook(group.bookUrl))
        viewModel.onIntent(CacheMaintenanceIntent.RequestDelete)
        viewModel.onIntent(CacheMaintenanceIntent.ConfirmDelete)
        advanceUntilIdle()

        viewModel.onIntent(CacheMaintenanceIntent.SelectTab(CacheMaintenanceTab.WordCount))
        viewModel.onIntent(CacheMaintenanceIntent.SelectTab(CacheMaintenanceTab.OrphanChapters))

        assertTrue(viewModel.uiState.value.hasScanned)
        assertEquals(CacheMaintenanceTab.OrphanChapters, viewModel.uiState.value.tab)
    }

    @Test
    fun `partial recount keeps skipped chapter count in state`() = runTest {
        val gateway = FakeGateway().apply {
            recountResult = RecountOutcome(updatedChapters = 2, updatedBooks = 0, skippedChapters = 3)
        }
        val viewModel = CacheMaintenanceViewModel(gateway)

        viewModel.onIntent(CacheMaintenanceIntent.SelectTab(CacheMaintenanceTab.WordCount))
        viewModel.onIntent(CacheMaintenanceIntent.ToggleRecountBook("book"))
        viewModel.onIntent(CacheMaintenanceIntent.RecountSelected)
        advanceUntilIdle()

        assertEquals(3, viewModel.uiState.value.lastRecount?.skippedChapters)
    }

    private class FakeGateway : BookCacheMaintenanceGateway {
        val orphanResult = CompletableDeferred<List<OrphanedChapterGroup>>()
        var orphanScans = 0

        override suspend fun scanOrphanedChapters(
            onProgress: (scanned: Int, total: Int) -> Unit,
        ): List<OrphanedChapterGroup> {
            orphanScans++
            return orphanResult.await()
        }

        override suspend fun deleteOrphanedChapters(
            bookUrl: String,
            entryNames: Set<String>,
        ): DeletedChapterCache = DeletedChapterCache(0, 0)

        override suspend fun previewOrphanRecovery(
            bookUrl: String,
            entryNames: Set<String>,
        ): OrphanRecoveryPreview = OrphanRecoveryPreview(bookUrl, "Book", emptyList())

        override suspend fun recoverOrphanedChapters(
            bookUrl: String,
            entryNames: Set<String>,
        ): RecoveredChapterCache = RecoveredChapterCache(0, 0, 0)

        override suspend fun scanRecountTargets(
            onProgress: (scanned: Int, total: Int) -> Unit,
        ): List<WordCountRecountTarget> = emptyList()

        var recountResult = RecountOutcome(0, 0, 0)

        override suspend fun recountWordCounts(
            bookUrls: Set<String>,
            onProgress: (scanned: Int, total: Int) -> Unit,
        ): RecountOutcome = recountResult
    }
}
