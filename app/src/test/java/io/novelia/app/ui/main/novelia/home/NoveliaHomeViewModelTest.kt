package io.novelia.app.ui.main.novelia.home

import io.novelia.app.data.entities.Book
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.domain.gateway.HomeDashboardGateway
import io.novelia.app.domain.model.HomeDashboardSection
import io.novelia.app.domain.model.HomeReadingBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class NoveliaHomeViewModelTest {

    @Test
    fun `hero is first recent book and rest split by kind`() = homeTest {
        val vm = viewModelWith(
            recent = listOf(
                book("wenku-1", NoveliaBookMirror.ORIGIN_WENKU),
                book("web-1", NoveliaBookMirror.ORIGIN_WEB),
                book("wenku-2", NoveliaBookMirror.ORIGIN_WENKU),
            ),
            added = listOf(
                book("added-web", NoveliaBookMirror.ORIGIN_WEB),
                book("added-wenku", NoveliaBookMirror.ORIGIN_WENKU),
            ),
        )
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals("wenku-1", state.continueHero?.bookUrl)
        assertEquals(listOf("web-1"), state.continueWeb.map { it.bookUrl })
        assertEquals(listOf("wenku-2"), state.continueWenku.map { it.bookUrl })
        assertEquals(listOf("added-web"), state.addedWeb.map { it.bookUrl })
        assertEquals(listOf("added-wenku"), state.addedWenku.map { it.bookUrl })
        assertEquals(120_000L, state.totalReadTimeMillis)
        assertEquals(3, state.totalReadBooks)
    }

    @Test
    fun `statistics failure keeps book sections`() = homeTest {
        val vm = viewModelWith(
            recent = listOf(book("wenku-1", NoveliaBookMirror.ORIGIN_WENKU)),
            added = listOf(book("added-web", NoveliaBookMirror.ORIGIN_WEB)),
            statisticsError = IOException("stats"),
        )
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals("wenku-1", state.continueHero?.bookUrl)
        assertEquals(listOf("added-web"), state.addedWeb.map { it.bookUrl })
        assertTrue(state.statisticsError?.isNotBlank() == true)
    }

    @Test
    fun `open book info uses dashboard item`() = homeTest {
        val vm = viewModelWith(
            recent = listOf(book("wenku-1", NoveliaBookMirror.ORIGIN_WENKU, cover = "cover.png")),
        )
        advanceUntilIdle()
        val effects = collectEffects(vm)
        advanceUntilIdle()

        vm.onIntent(NoveliaHomeIntent.OpenBookInfo("wenku-1"))
        advanceUntilIdle()

        assertEquals(
            NoveliaHomeEffect.OpenBookInfo(
                name = "Test Book",
                author = "Author",
                bookUrl = "wenku-1",
                origin = NoveliaBookMirror.ORIGIN_WENKU,
                coverPath = "cover.png",
            ),
            effects.single(),
        )
    }

    @Test
    fun `open book emits entity from lookup`() = homeTest {
        val entity = Book(bookUrl = "wenku-1", name = "Test Book")
        val vm = viewModelWith(
            recent = listOf(book("wenku-1", NoveliaBookMirror.ORIGIN_WENKU)),
            getBook = { url -> entity.takeIf { url == "wenku-1" } },
        )
        advanceUntilIdle()
        val effects = collectEffects(vm)

        vm.onIntent(NoveliaHomeIntent.OpenBook("wenku-1"))
        advanceUntilIdle()

        assertEquals(NoveliaHomeEffect.OpenBook(entity), effects.single())
    }

    @Test
    fun `missing lookup does not emit open book`() = homeTest {
        val vm = viewModelWith(
            recent = listOf(book("wenku-1", NoveliaBookMirror.ORIGIN_WENKU)),
            getBook = { null },
        )
        advanceUntilIdle()
        val effects = collectEffects(vm)

        vm.onIntent(NoveliaHomeIntent.OpenBook("wenku-1"))
        advanceUntilIdle()

        assertTrue(effects.isEmpty())
        assertNull(vm.uiState.value.continueError)
    }

    private fun homeTest(block: suspend TestScope.() -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            block()
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun TestScope.collectEffects(
        vm: NoveliaHomeViewModel,
    ): MutableList<NoveliaHomeEffect> {
        val effects = mutableListOf<NoveliaHomeEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.effects.collect { effects.add(it) }
        }
        return effects
    }

    private fun book(
        bookUrl: String,
        origin: String,
        cover: String? = null,
    ) = HomeReadingBook(
        bookUrl = bookUrl,
        name = "Test Book",
        author = "Author",
        origin = origin,
        coverPath = cover,
        chapterTitle = "Chapter 1",
        chapterProgress = 0.5f,
    )

    private fun viewModelWith(
        recent: List<HomeReadingBook> = emptyList(),
        added: List<HomeReadingBook> = emptyList(),
        statisticsError: IOException? = null,
        getBook: suspend (String) -> Book? = { null },
    ): NoveliaHomeViewModel {
        return NoveliaHomeViewModel(
            gateway = FakeHomeDashboardGateway(
                recentBooksValue = recent,
                addedBooksValue = added,
                totalReadTime = 120_000L,
                totalReadBooks = 3,
                totalReadTimeError = statisticsError,
            ),
            getBook = getBook,
        )
    }
}

private class FakeHomeDashboardGateway(
    val recentBooksValue: List<HomeReadingBook> = emptyList(),
    val addedBooksValue: List<HomeReadingBook> = emptyList(),
    val totalReadTime: Long = 0L,
    val totalReadBooks: Int = 0,
    val totalReadTimeError: IOException? = null,
) : HomeDashboardGateway {
    override fun observeTotalReadBooks(): Flow<Int> = flowOf(totalReadBooks)
    override fun observeTotalReadTime(): Flow<Long> =
        if (totalReadTimeError != null) flow { throw totalReadTimeError } else flowOf(totalReadTime)
    override fun observeReadTime(date: String): Flow<Long> = flowOf(0L)
    override fun observeReadTimeByDateRange(startDate: String, endDate: String): Flow<Map<String, Long>> =
        flowOf(emptyMap())
    override fun observeRecentBooks(limit: Int): Flow<List<HomeReadingBook>> = flowOf(recentBooksValue)
    override fun observeRecentlyAddedBooks(limit: Int): Flow<List<HomeReadingBook>> =
        flowOf(addedBooksValue)
    override fun observeDailyGoal(defaultValue: Int): Flow<Int> = flowOf(defaultValue)
    override fun observeSelectedSourceSetUrl(): Flow<String?> = flowOf(null)
    override fun observeVisibleSections(): Flow<Set<HomeDashboardSection>> = flowOf(emptySet())
    override suspend fun updateDailyGoal(minutes: Int) {}
    override suspend fun updateSelectedSourceSetUrl(sourceUrl: String) {}
    override suspend fun updateVisibleSections(sections: Set<HomeDashboardSection>) {}
}
