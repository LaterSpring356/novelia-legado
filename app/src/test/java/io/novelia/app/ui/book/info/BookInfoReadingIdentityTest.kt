// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.info

import android.app.Application
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import coil.ImageLoader
import io.novelia.app.data.AppDatabase
import io.novelia.app.data.entities.Book
import io.novelia.app.data.novelia.NoveliaFavoredFolderStore
import io.novelia.app.data.novelia.api.AuthTokenProvider
import io.novelia.app.data.repository.BookGroupRepository
import io.novelia.app.data.repository.BookRepository
import io.novelia.app.data.repository.ReadRecordRepository
import io.novelia.app.domain.tagdict.TagDictRepository
import io.novelia.app.domain.usecase.ClearBookCacheUseCase
import io.novelia.app.domain.usecase.FindBookshelfConflictUseCase
import io.novelia.app.model.AudioPlay
import io.novelia.app.model.ReadBook
import io.novelia.app.model.cache.BookInfoMemoryCache
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class BookInfoReadingIdentityTest {

    private lateinit var application: Application
    private lateinit var database: AppDatabase
    private lateinit var imageLoader: ImageLoader
    private lateinit var viewModel: BookInfoViewModel
    private var previousReadBook: Book? = null
    private var previousAudioBook: Book? = null

    @Before
    fun setUp() {
        application = RuntimeEnvironment.getApplication()
        application.injectAsAppCtx()
        database = Room.inMemoryDatabaseBuilder(application, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        imageLoader = ImageLoader.Builder(application).build()
        previousReadBook = ReadBook.book
        previousAudioBook = AudioPlay.book
        Dispatchers.setMain(Dispatchers.Unconfined)

        val records = ReadRecordRepository(database.readRecordDao, database)
        val books = BookRepository(database.bookDao, database.bookChapterDao, database)
        val auth = object : AuthTokenProvider {
            override suspend fun accessToken(): String? = null
        }
        viewModel = BookInfoViewModel(
            application = application,
            readRecordRepository = records,
            clearBookCacheUseCase = ClearBookCacheUseCase(unusedDependency()),
            bookGroupRepository = BookGroupRepository(database.bookGroupDao),
            imageLoader = imageLoader,
            noveliaShelfGateway = unusedDependency(),
            noveliaFavoredFolderStore = NoveliaFavoredFolderStore(),
            authTokenProvider = auth,
            bookInfoMemoryCache = BookInfoMemoryCache(),
            tagDictRepository = TagDictRepository(unusedDependency()),
            findBookshelfConflictUseCase = FindBookshelfConflictUseCase(books),
            bookRepository = books,
        )
    }

    @After
    fun tearDown() {
        viewModel.viewModelScope.cancel()
        imageLoader.shutdown()
        database.close()
        ReadBook.book = previousReadBook
        AudioPlay.book = previousAudioBook
        Dispatchers.resetMain()
    }

    @Test
    fun savingCopyADoesNotReplaceCurrentCopyBOrMoveItsProgress() = runBlocking {
        val copyA = Book(
            bookUrl = "novelia://web/copy-a",
            name = "Same title",
            author = "Same author",
            order = 1,
            durChapterIndex = 2,
            durChapterPos = 11,
            durChapterTitle = "A chapter",
        )
        val copyB = Book(
            bookUrl = "novelia://web/copy-b",
            name = "Same title",
            author = "Same author",
            order = 1,
            durChapterIndex = 8,
            durChapterPos = 29,
            durChapterTitle = "B chapter",
        )
        database.bookDao.insert(copyA, copyB)
        ReadBook.book = copyB
        val editedA = copyA.copy(name = "Renamed copy A")

        val saved = CompletableDeferred<Unit>()
        viewModel.saveBook(editedA) { saved.complete(Unit) }
        withTimeout(5_000) { saved.await() }

        assertSame(copyB, ReadBook.book)
        val storedA = requireNotNull(database.bookDao.getBook(copyA.bookUrl))
        val storedB = requireNotNull(database.bookDao.getBook(copyB.bookUrl))
        assertEquals("Renamed copy A", storedA.name)
        assertEquals(2, storedA.durChapterIndex)
        assertEquals(11, storedA.durChapterPos)
        assertEquals("A chapter", storedA.durChapterTitle)
        assertEquals(copyB, storedB)
    }

    private inline fun <reified T> unusedDependency(): T = Proxy.newProxyInstance(
        T::class.java.classLoader,
        arrayOf(T::class.java),
    ) { _, method, _ -> error("Unexpected dependency call: ${method.name}") } as T
}
