package io.novelia.app.data.tagdict

import android.app.Application
import androidx.room.Room
import io.novelia.app.data.local.preferences.LocalPreferencesRepository
import io.novelia.app.domain.tagdict.TagDictRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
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
class TagDictReplacementTest {
    private lateinit var database: TagDictDatabase
    private lateinit var repository: TagDictRepository
    private lateinit var service: TagDictImportService

    @Before
    fun setUp() {
        val application = RuntimeEnvironment.getApplication()
        application.injectAsAppCtx()
        database = Room.inMemoryDatabaseBuilder(application, TagDictDatabase::class.java)
            .allowMainThreadQueries().build()
        repository = TagDictRepository(database.tagDictDao)
        service = TagDictImportService(database.tagDictDao, repository, LocalPreferencesRepository(application))
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun freshInstallHasNoDictionaryAndUnknownTagsRemainSearchable() {
        assertEquals(0, repository.count())
        assertTrue(repository.getSources().isEmpty())
        assertEquals("新标签", repository.sourceTagForSearch("新标签", emptyList()))
    }

    @Test
    fun reimportReplacesOnlySelectedSourceAndInvalidatesTranslations() = runTest {
        val dao = database.tagDictDao
        dao.upsertSource(TagDictSourceEntity("one", "我的词典", "", entryCount = 1))
        dao.upsertSource(TagDictSourceEntity("two", "其他词典", "", entryCount = 1))
        dao.upsertAll(listOf(
            TagDictEntity("old", "旧译名", "", "one"),
            TagDictEntity("other", "其他标签", "", "two"),
        ))
        assertEquals("旧译名", repository.translateSrcToDst("old"))
        service.replaceSourceText("one", """[{"src":"new","dst":"新译名"}]""")
        assertNull(repository.translateSrcToDst("old"))
        assertEquals("新译名", repository.translateSrcToDst("new"))
        assertEquals("其他标签", repository.translateSrcToDst("other"))
        assertEquals(2, repository.getSources().size)
        assertEquals("我的词典", repository.getSource("one")?.name)
    }

    @Test
    fun invalidReplacementKeepsExistingEntriesAndDisabledState() {
        val dao = database.tagDictDao
        dao.upsertSource(TagDictSourceEntity("one", "停用词典", "", enabled = false, entryCount = 1))
        dao.upsertAll(listOf(TagDictEntity("old", "旧译名", "", "one")))
        assertThrows(IllegalArgumentException::class.java) {
            runTest { service.replaceSourceText("one", "[]") }
        }
        assertEquals("old", dao.getAll().single().src)
        assertEquals(false, repository.getSource("one")?.enabled)
    }

    @Test
    fun exportJsonRoundTripsEnabledEntries() = runTest {
        val dao = database.tagDictDao
        dao.upsertSource(TagDictSourceEntity("one", "导出词典", "", entryCount = 1))
        dao.upsertAll(listOf(TagDictEntity("old", "旧译名", "分类", "one")))

        val parsed = TagDictJsonParser.parse(service.exportJson())

        assertEquals(listOf(TagDictEntity("old", "旧译名", "分类")), parsed)
    }
}
