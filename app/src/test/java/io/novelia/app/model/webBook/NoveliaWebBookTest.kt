package io.novelia.app.model.webBook

import android.app.Application
import androidx.room.Room
import io.novelia.app.data.AppDatabase
import io.novelia.app.data.entities.KeyboardAssist
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.data.novelia.*
import io.novelia.app.domain.novelia.*
import io.novelia.app.domain.usecase.GetChapterContentUseCase
import io.novelia.app.help.book.BookHelp
import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class NoveliaWebBookTest {
    private val book = Book(bookUrl = NoveliaBookMirror.webBookUrl("syosetu", "retirement-test"),
        origin = NoveliaBookMirror.ORIGIN_WEB, name = "Native", author = "Author")
    private val chapter = BookChapter(bookUrl = book.bookUrl, baseUrl = book.bookUrl,
        url = "chapter/one", title = "Chapter", index = 1)
    private var trackRequests = 0
    private var historyUpdates = 0
    private var cancelDownload = false
    private val tracks = NoveliaChapterTracks(jp = listOf("Japanese"), sakura = listOf("Chinese"))

    @Before
    fun setup() {
        val application = RuntimeEnvironment.getApplication()
        application.injectAsAppCtx()
        // A populated retained config avoids the platform asset loader in the Windows JVM.
        val database = Room.databaseBuilder(application, AppDatabase::class.java, AppDatabase.DATABASE_NAME)
            .allowMainThreadQueries().build()
        database.keyboardAssistsDao.insert(KeyboardAssist(key = "fixture", value = "fixture"))
        database.close()
        startKoin { modules(module {
            single<NoveliaContentRepository> { proxy { method ->
                when (method) {
                    "getWebNovelDetail" -> NoveliaWebNovelDetail(titleJp = "Native", authors = listOf("Author"),
                        introductionZh = "Introduction", toc = listOf(
                            NoveliaWebTocItem(titleJp = "Volume"),
                            NoveliaWebTocItem(titleJp = "Chapter", titleZh = "Translated", chapterId = "one")))
                    "getWebChapterTracks" -> {
                        trackRequests++
                        if (cancelDownload) throw kotlinx.coroutines.CancellationException("cancelled")
                        tracks
                    }
                    else -> error("Unexpected content call: $method")
                }
            } }
            single<NoveliaShelfRepository> { proxy { method ->
                check(method == "updateWebReadHistory")
                historyUpdates++
                Unit
            } }
        }) }
    }

    @After
    fun cleanup() {
        BookHelp.delContent(book, chapter)
        stopKoin()
    }

    @Test
    fun nativeDetailAndTocKeepIdentifiersAndBilingualTitles() = runBlocking {
        NoveliaWebBook.getBookInfo(book)
        assertEquals("Introduction", book.intro)
        val toc = GetChapterContentUseCase().getToc(book)
        assertTrue(toc.first().isVolume)
        assertEquals("chapter/one", toc[1].url)
        assertEquals(book.bookUrl, toc[1].bookUrl)
        assertEquals("Translated", toc[1].tag)
        assertEquals(1, GetChapterContentUseCase().getDurChapterIndex(1, "Chapter", toc, toc.size))
    }

    @Test
    fun contentSavesTracksAndReadsOfflineAfterLanguageSwitch() = runBlocking {
        book.setNoveliaWebReaderSettings(NoveliaWebReaderSettings(language = NoveliaWebLanguageMode.Jp))
        assertEquals("Japanese", NoveliaWebBook.getContent(book, chapter))
        assertEquals(tracks, BookHelp.getNoveliaTracks(book, chapter))
        book.setNoveliaWebReaderSettings(NoveliaWebReaderSettings(language = NoveliaWebLanguageMode.Zh))
        assertEquals("Chinese", BookHelp.getContent(book, chapter))
        assertEquals(1, trackRequests)
        assertEquals(1, historyUpdates)
    }

    @Test
    fun cancellationDoesNotProduceCacheAndCanBeRetried() = runBlocking {
        cancelDownload = true
        try {
            NoveliaWebBook.getContent(book, chapter)
            fail("Cancellation must propagate")
        } catch (_: kotlinx.coroutines.CancellationException) { }
        assertNull(BookHelp.getNoveliaTracks(book, chapter))
        cancelDownload = false
        NoveliaWebBook.getContent(book, chapter)
        assertEquals(tracks, BookHelp.getNoveliaTracks(book, chapter))
    }

    @Test
    fun wenkuParentKeepsEmptyTocAndNeverRequestsChapterBody() = runBlocking {
        val parent = Book(bookUrl = NoveliaBookMirror.wenkuBookUrl("retirement-test"),
            origin = NoveliaBookMirror.ORIGIN_WENKU)
        assertTrue(NoveliaWebBook.getChapterList(parent).isEmpty())
        try {
            NoveliaWebBook.getContent(parent, chapter)
            fail("Wenku parent must open an EPUB volume")
        } catch (_: io.novelia.app.exception.NoStackTraceException) { }
        assertEquals(0, trackRequests)
        assertFalse(NoveliaWebBook.isNoveliaBook(Book(origin = "https://legacy.example")))
        assertFalse(NoveliaWebBook.isNoveliaBook(Book(origin = NoveliaBookMirror.ORIGIN_WENKU_VOLUME)))
    }

    private inline fun <reified T> proxy(crossinline handler: (String) -> Any): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ ->
            handler(method.name)
        } as T
}
