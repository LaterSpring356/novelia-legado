package io.novelia.app.ui.book.info.edit

import android.app.Application
import io.novelia.app.constant.BookType
import io.novelia.app.data.entities.Book
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class BookInfoEditViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val ioDispatcher = Dispatchers.Unconfined

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        RuntimeEnvironment.getApplication().injectAsAppCtx()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `load and edit state preserves immutable kinds type switching and resets`() = runTest(dispatcher) {
        val book = testBook()
        val viewModel = viewModel(FakeBookInfoEditBookStore(book))

        viewModel.onIntent(BookInfoEditIntent.LoadBook(book.bookUrl))
        advanceUntilIdle()

        val loaded = viewModel.uiState.value
        assertTrue(loaded.isLoaded)
        assertEquals(book.name, loaded.name)
        assertEquals(book.author, loaded.author)
        assertEquals(persistentListOf("fantasy", "drama"), loaded.kindList)
        assertEquals(BookInfoEditType.TEXT, loaded.selectedType)

        viewModel.onIntent(BookInfoEditIntent.UpdateName("Changed"))
        viewModel.onIntent(BookInfoEditIntent.UpdateBookType(BookInfoEditType.IMAGE))
        viewModel.onIntent(BookInfoEditIntent.UpdateFixedType(true))
        viewModel.onIntent(BookInfoEditIntent.UpdateKinds(persistentListOf("changed")))
        viewModel.onIntent(BookInfoEditIntent.UpdateCoverUrl("custom-cover"))

        val edited = viewModel.uiState.value
        assertEquals("Changed", edited.name)
        assertEquals(BookInfoEditType.IMAGE, edited.selectedType)
        assertTrue(edited.fixedType)
        assertEquals(persistentListOf("changed"), edited.kindList)
        assertEquals("custom-cover", edited.coverUrl)

        viewModel.onIntent(BookInfoEditIntent.ResetKinds)
        viewModel.onIntent(BookInfoEditIntent.ResetCover)

        val reset = viewModel.uiState.value
        assertEquals(persistentListOf("fantasy", "drama"), reset.kindList)
        assertEquals(book.coverUrl, reset.coverUrl)
    }

    @Test
    fun `cover and cancel intents emit host effects`() = runTest(dispatcher) {
        val book = testBook()
        val viewModel = viewModel(FakeBookInfoEditBookStore(book))
        val effects = collectEffects(viewModel)

        viewModel.onIntent(BookInfoEditIntent.LoadBook(book.bookUrl))
        advanceUntilIdle()
        viewModel.onIntent(BookInfoEditIntent.SelectCoverImage)
        viewModel.onIntent(BookInfoEditIntent.OpenChangeCoverSources)
        viewModel.onIntent(BookInfoEditIntent.Cancel)
        advanceUntilIdle()

        assertEquals(
            listOf(
                BookInfoEditEffect.SelectCoverImage,
                BookInfoEditEffect.OpenChangeCoverSources(book.name, book.author),
                BookInfoEditEffect.NavigateBack,
            ),
            effects,
        )
    }

    @Test
    fun `save succeeds and writes current state`() = runTest(dispatcher) {
        val store = FakeBookInfoEditBookStore(testBook())
        val viewModel = viewModel(store)
        val effects = collectEffects(viewModel)

        viewModel.onIntent(BookInfoEditIntent.LoadBook(store.book!!.bookUrl))
        advanceUntilIdle()
        viewModel.onIntent(BookInfoEditIntent.UpdateBookType(BookInfoEditType.IMAGE))
        viewModel.onIntent(BookInfoEditIntent.UpdateFixedType(true))
        viewModel.onIntent(BookInfoEditIntent.Save)
        advanceUntilIdle()

        val updated = requireNotNull(store.updatedBook) { "effects=$effects, state=${viewModel.uiState.value}" }
        assertEquals(BookType.image, updated.type)
        assertTrue(updated.config.fixedType)
        assertTrue("effects=$effects, updated=$updated", effects.contains(BookInfoEditEffect.SaveSucceeded))
        assertFalse(effects.contains(BookInfoEditEffect.SaveFailed))
    }

    @Test
    fun `save failure emits failure effect and does not report success`() = runTest(dispatcher) {
        val store = FakeBookInfoEditBookStore(testBook(), failOnUpdate = true)
        val viewModel = viewModel(store)
        val effects = collectEffects(viewModel)

        viewModel.onIntent(BookInfoEditIntent.LoadBook(store.book!!.bookUrl))
        advanceUntilIdle()
        viewModel.onIntent(BookInfoEditIntent.Save)
        advanceUntilIdle()

        assertTrue("effects=$effects, state=${viewModel.uiState.value}", effects.contains(BookInfoEditEffect.SaveFailed))
        assertFalse(effects.contains(BookInfoEditEffect.SaveSucceeded))
    }

    private fun viewModel(store: FakeBookInfoEditBookStore): BookInfoEditViewModel =
        BookInfoEditViewModel(RuntimeEnvironment.getApplication(), store, ioDispatcher) { _, _ -> }

    private fun TestScope.collectEffects(
        viewModel: BookInfoEditViewModel,
    ): MutableList<BookInfoEditEffect> {
        val effects = mutableListOf<BookInfoEditEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.effects.collect { effects += it }
        }
        return effects
    }

    private fun testBook() = Book(
        bookUrl = "book-url",
        origin = "source",
        originName = "source",
        name = "Book",
        author = "Author",
        kind = "fantasy\ndrama",
        coverUrl = "cover-url",
        intro = "intro",
        remark = "remark",
        type = BookType.text,
    )

    private class FakeBookInfoEditBookStore(
        val book: Book?,
        private val failOnUpdate: Boolean = false,
    ) : BookInfoEditBookStore {

        var updatedBook: Book? = null

        override suspend fun loadBook(bookUrl: String): Book? = book

        override suspend fun updateBook(book: Book) {
            if (failOnUpdate) error("save failed")
            updatedBook = book
        }
    }
}
