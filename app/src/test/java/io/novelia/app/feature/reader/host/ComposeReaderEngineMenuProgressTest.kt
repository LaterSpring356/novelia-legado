package io.novelia.app.feature.reader.host

import android.app.Application
import androidx.room.Room
import io.novelia.app.data.AppDatabase
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.KeyboardAssist
import io.novelia.app.feature.reader.core.model.ReaderElement
import io.novelia.app.feature.reader.core.model.ReaderPage
import io.novelia.app.feature.reader.core.model.ReaderPageId
import io.novelia.app.feature.reader.core.model.ReaderRect
import io.novelia.app.model.ReadBook
import io.novelia.app.feature.reader.core.settings.ReaderSettingsSnapshot
import java.lang.reflect.Proxy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ComposeReaderEngineMenuProgressTest {
    private lateinit var engine: ComposeReaderEngine
    private var menuProgress = 3 to 4
    private var menuChapter = 1
    private var menuUpdates = 0
    private var pageChanges = 0

    @Before
    fun setUp() {
        val application = RuntimeEnvironment.getApplication()
        application.injectAsAppCtx()
        // Avoid platform asset loading when opening the production database on Windows JVM.
        Room.databaseBuilder(application, AppDatabase::class.java, AppDatabase.DATABASE_NAME)
            .allowMainThreadQueries().build().also { database ->
                database.keyboardAssistsDao.insert(KeyboardAssist(key = "fixture", value = "fixture"))
                database.close()
            }
        val chapters = listOf(3, 5, 7).mapIndexed { chapter, count ->
            chapter to List(count) { index ->
                ReaderPage(
                    id = ReaderPageId(chapter, index),
                    chapterTitle = "chapter $chapter",
                    text = "page $index",
                    widthPx = 1080,
                    heightPx = 2280,
                    contentTopPx = 0f,
                    contentBottomPx = 2280f,
                    elements = listOf(ReaderElement.Spacer(ReaderRect(0f, 0f, 100f, 100f), index * 100, index)),
                    revision = 1,
                )
            }
        }.toMap()
        val engineBook = Book(bookUrl = "test://menu-progress")
        engine = ComposeReaderEngine(
            engineBook, 1080, 2280,
            settings = ReaderSettingsSnapshot.default(),
        )
        field("pagesByChapter").let { field ->
            @Suppress("UNCHECKED_CAST")
            (field.get(engine) as MutableMap<Int, List<ReaderPage>>).putAll(chapters)
        }
        field("chapterCount").setInt(engine, chapters.size)
        field("host").set(engine, NoveliaReaderWindow(chapters, chapters.size, 1, 3))
        ReadBook.book = engineBook
        ReadBook.chapterSize = chapters.size
        ReadBook.durChapterIndex = 1
        ReadBook.durChapterPos = 300
        ReadBook.composeDurPageIndex = 3
        ReadBook.composePageBoundaries = listOf(0, 100, 200, 300, 400)
        ReadBook.composeChapterTitle = "chapter 1"
        ReadBook.composePageState = ReadBook.ComposePageState(1, 5, 3, 300, 400, "page 3")
        // Keep the menu subscribed while the screen follows an external chapter/page change.
        ReadBook.callBack = Proxy.newProxyInstance(
            ReadBook.CallBack::class.java.classLoader,
            arrayOf(ReadBook.CallBack::class.java),
        ) { _, method, _ ->
            if (method.name == "pageChanged") pageChanges++
            if (method.name == "upMenuView" || method.name == "pageChanged") {
                menuProgress = ReadBook.durPageIndex to ((ReadBook.composePageState?.pageCount ?: 1) - 1)
                menuChapter = ReadBook.durChapterIndex
                menuUpdates++
            }
            null
        } as ReadBook.CallBack
    }

    @After
    fun tearDown() {
        ReadBook.callBack = null
        ReadBook.book = null
        ReadBook.durChapterIndex = 0
        ReadBook.durChapterPos = 0
        ReadBook.chapterSize = 0
        ReadBook.composeDurPageIndex = null
        ReadBook.composePageBoundaries = null
        ReadBook.composePageState = null
        ReadBook.composeChapterTitle = ""
    }

    @Test
    fun nextChapterUpdatesOpenMenuWithoutReopeningIt() {
        follow(2, 0)
        assertEquals(0 to 6, menuProgress)
        assertEquals(2, menuChapter)
        assertEquals("chapter 2", ReadBook.composeChapterTitle)
        assertEquals(listOf(0, 100, 200, 300, 400, 500, 600), ReadBook.composePageBoundaries)
        assertEquals(0, pageChanges)
    }

    @Test
    fun previousChapterUpdatesOpenMenuWithoutReopeningIt() {
        follow(0, 0)
        assertEquals(0 to 2, menuProgress)
        assertEquals(0, menuChapter)
    }

    @Test
    fun pageSeekUpdatesOpenMenuAndPreservesCharacterPosition() {
        follow(1, 115)
        assertEquals(1 to 4, menuProgress)
        assertEquals(115, ReadBook.durChapterPos)
        assertEquals(100, ReadBook.composePageState?.rangeStart)
        assertEquals(200, ReadBook.composePageState?.rangeEnd)
    }

    @Test
    fun repeatedPositionWithinSamePageDoesNotRepublishMenu() {
        follow(1, 350)
        assertEquals(0, menuUpdates)
        assertEquals(350, ReadBook.durChapterPos)
    }

    @Test
    fun nextThenPreviousPublishesBothChapterRanges() {
        follow(2, 200)
        assertEquals(2 to 6, menuProgress)
        follow(1, 0)
        assertEquals(0 to 4, menuProgress)
        assertEquals(2, menuUpdates)
    }

    @Test
    fun contentRefreshPublishesNewPageCountWithoutPageTurnSideEffects() {
        ReadBook.durChapterPos = 350
        ReadBook.composePageState = ReadBook.composePageState!!.copy(pageCount = 9)
        ComposeReaderEngine::class.java.getDeclaredMethod(
            "persistPosition", NoveliaReaderWindow::class.java,
            Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType,
        ).apply {
            isAccessible = true
            invoke(engine, field("host").get(engine), false, false)
        }
        assertEquals(3 to 4, menuProgress)
        assertEquals(1, menuUpdates)
        assertEquals(350, ReadBook.durChapterPos)
        assertEquals(0, pageChanges)
    }

    @Test
    fun unloadedChapterDoesNotPublishPreviousChapterAsNewProgress() {
        @Suppress("UNCHECKED_CAST")
        (field("pagesByChapter").get(engine) as MutableMap<Int, List<ReaderPage>>).remove(2)
        ReadBook.durChapterIndex = 2
        ReadBook.durChapterPos = 0
        assertNull(engine.locatePage(2, 0))
        assertEquals(0, menuUpdates)
        assertEquals(1, menuChapter)
    }

    private fun follow(chapter: Int, position: Int) {
        ReadBook.durChapterIndex = chapter
        ReadBook.durChapterPos = position
        assertNotNull(engine.locatePage(chapter, position))
    }

    private fun field(name: String) = ComposeReaderEngine::class.java.getDeclaredField(name).apply {
        isAccessible = true
    }
}
