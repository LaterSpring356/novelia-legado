package io.novelia.app.data.novelia

import android.app.Application
import androidx.room.Room
import io.novelia.app.constant.BookType
import io.novelia.app.data.AppDatabase
import io.novelia.app.data.entities.Book
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class WenkuParentProgressMirrorTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        RuntimeEnvironment.getApplication().injectAsAppCtx()
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `read aloud parent update only changes display progress columns`() = runBlocking {
        val parent = Book(
            bookUrl = "https://n.novelia.cc/api/wenku/1",
            origin = NoveliaBookMirror.ORIGIN_WENKU,
            name = "Parent",
            author = "Author",
            group = 0b100,
            isPrivate = true,
            durChapterTitle = "old",
            latestChapterTime = 1L,
        )
        db.bookDao.insert(parent)

        db.bookDao.upWenkuParentProgress(parent.bookUrl, "第2卷 · 第三章", 123L)

        val updated = db.bookDao.getBook(parent.bookUrl)!!
        assertEquals("第2卷 · 第三章", updated.durChapterTitle)
        assertEquals(123L, updated.durChapterTime)
        assertEquals(123L, updated.latestChapterTime)
        assertEquals(0b100, updated.group)
        assertTrue(updated.isPrivate)
        assertEquals(BookType.text, updated.type)
    }
}
