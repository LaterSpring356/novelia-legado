// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main.novelia.rank

import io.novelia.app.domain.novelia.NoveliaBookSummary
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaDiscoverRepository
import io.novelia.app.domain.novelia.NoveliaPage
import io.novelia.app.domain.novelia.NoveliaSearchFilters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NoveliaRankViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `rank loads official defaults and follows filter changes`() = runTest(dispatcher) {
        val repository = RecordingRankRepository()
        val viewModel = NoveliaRankViewModel("syosetu", "1", repository)
        viewModel.onIntent(NoveliaRankIntent.LoadInitial)

        advanceUntilIdle()
        assertEquals(
            RankRequest(
                providerId = "syosetu",
                typeId = "1",
                page = 0,
                genre = "恋爱：异世界",
                range = "总计",
                status = "全部",
            ),
            repository.requests.single(),
        )
        assertEquals("恋爱：异世界", viewModel.uiState.value.selectedGenre)

        viewModel.onIntent(NoveliaRankIntent.SetRange("每周"))
        advanceUntilIdle()

        assertEquals("每周", viewModel.uiState.value.selectedRange)
        assertEquals("每周", repository.requests.last().range)
        assertEquals(listOf("syosetu:1-0"), viewModel.uiState.value.items.map { it.stableId })
    }

    @Test
    fun `rank paginates syosetu but not kakuyomu`() = runTest(dispatcher) {
        val syosetuRepository = RecordingRankRepository(pageItemCount = 20)
        val syosetu = NoveliaRankViewModel("syosetu", "2", syosetuRepository)
        syosetu.onIntent(NoveliaRankIntent.LoadInitial)
        advanceUntilIdle()

        assertEquals(true, syosetu.uiState.value.hasMore)
        syosetu.onIntent(NoveliaRankIntent.LoadNextPage)
        advanceUntilIdle()
        assertEquals(listOf(0, 1), syosetuRepository.requests.map { it.page })

        val kakuyomuRepository = RecordingRankRepository(pageItemCount = 20)
        val kakuyomu = NoveliaRankViewModel("kakuyomu", "1", kakuyomuRepository)
        kakuyomu.onIntent(NoveliaRankIntent.LoadInitial)
        advanceUntilIdle()
        assertFalse(kakuyomu.uiState.value.hasMore)
    }

    private data class RankRequest(
        val providerId: String,
        val typeId: String,
        val page: Int,
        val genre: String?,
        val range: String?,
        val status: String?,
    )

    private class RecordingRankRepository(
        private val pageItemCount: Int = 1,
    ) : NoveliaDiscoverRepository {
        val requests = mutableListOf<RankRequest>()

        override suspend fun list(
            kind: NoveliaContentKind,
            page: Int,
            pageSize: Int,
            query: String,
            filters: NoveliaSearchFilters,
        ): NoveliaPage<NoveliaBookSummary> = error("not used")

        override suspend fun listRank(
            providerId: String,
            typeId: String,
            page: Int,
            pageSize: Int,
            genre: String?,
            range: String?,
            status: String?,
        ): NoveliaPage<NoveliaBookSummary> {
            requests += RankRequest(providerId, typeId, page, genre, range, status)
            val items = List(pageItemCount) { index ->
                NoveliaBookSummary(
                    stableId = "$providerId:${page + 1}-$index",
                    title = "Rank ${page + 1}-$index",
                )
            }
            return NoveliaPage(items = items, pageNumber = page)
        }
    }
}
