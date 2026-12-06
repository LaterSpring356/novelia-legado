package io.novelia.app.data.novelia

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import io.novelia.app.data.entities.Book
import io.novelia.app.help.config.LocalConfig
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

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class NoveliaDefaultLanguageTest {
    @Before
    fun setUp() {
        val application = RuntimeEnvironment.getApplication()
        application.injectAsAppCtx()
        application.getSharedPreferences("novelia_web_reader_settings", Context.MODE_PRIVATE).edit { clear() }
        LocalConfig.edit { clear() }
    }

    @Test
    fun `fresh install retains bilingual default`() {
        assertEquals(NoveliaWebLanguageMode.ZhJp, Book(bookUrl = "new").getNoveliaWebReaderSettings().language)
    }

    @Test
    fun `new web and wenku books inherit chosen language`() {
        NoveliaWebReaderSettingsStore.saveDefaultLanguage(NoveliaWebLanguageMode.Jp)
        listOf(NoveliaBookMirror.ORIGIN_WEB, NoveliaBookMirror.ORIGIN_WENKU).forEach { origin ->
            val book = Book(bookUrl = "new-$origin", origin = origin)
            assertEquals(NoveliaWebLanguageMode.Jp, book.getNoveliaWebReaderSettings().language)
        }
    }

    @Test
    fun `per book preference takes precedence over onboarding default`() {
        val book = Book(bookUrl = "individual")
        book.setNoveliaWebReaderSettings(NoveliaWebReaderSettings(language = NoveliaWebLanguageMode.JpZh))
        NoveliaWebReaderSettingsStore.saveDefaultLanguage(NoveliaWebLanguageMode.Zh)
        assertEquals(NoveliaWebLanguageMode.JpZh, book.getNoveliaWebReaderSettings().language)
    }

    @Test
    fun `legacy book config language takes precedence over onboarding default`() {
        val book = Book(bookUrl = "legacy").apply { config.noveliaWebLanguage = "jp" }
        NoveliaWebReaderSettingsStore.saveDefaultLanguage(NoveliaWebLanguageMode.Zh)
        assertEquals(NoveliaWebLanguageMode.Jp, book.getNoveliaWebReaderSettings().language)
    }

    @Test
    fun `reading first open flag does not consume onboarding`() {
        assertTrue(LocalConfig.isFirstOpenApp)
        assertTrue(LocalConfig.isFirstOpenApp)
        LocalConfig.edit { putBoolean("firstOpen", false) }
        assertFalse(LocalConfig.isFirstOpenApp)
    }
}
