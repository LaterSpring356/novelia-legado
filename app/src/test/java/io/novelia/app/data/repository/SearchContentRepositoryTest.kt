package io.novelia.app.data.repository

import android.app.Application
import io.novelia.app.data.entities.Book
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SearchContentRepositoryTest {

    @Before
    fun setUp() {
        RuntimeEnvironment.getApplication().injectAsAppCtx()
    }

    @Test
    fun `beginSearch remembers latest search parameters for the book`() {
        val repository = SearchContentRepository(paragraphIndentProvider = { "" })

        repository.beginSearch(
            book = Book(bookUrl = "book-1"),
            query = "keyword",
            replaceEnabled = true,
            regexReplace = false,
        )

        val session = repository.getLastSession("book-1")
        assertEquals("keyword", session?.query)
        assertEquals(true, session?.replaceEnabled)
        assertEquals(false, session?.regexReplace)
        assertEquals(emptyList<Any>(), session?.results)
    }

    @Test
    fun `getLastSession does not return another book search`() {
        val repository = SearchContentRepository(paragraphIndentProvider = { "" })
        repository.beginSearch(
            book = Book(bookUrl = "book-1"),
            query = "keyword",
            replaceEnabled = false,
            regexReplace = false,
        )

        assertNull(repository.getLastSession("book-2"))
    }
}
