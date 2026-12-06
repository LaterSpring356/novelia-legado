package io.novelia.app.ui.book.info

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.R
import io.novelia.app.data.entities.Book
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class BookInfoIntroLoadingTest(private val origin: String) {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun detailRequestReservesIntroEvenWhenTocIsNotLoading() {
        val state = uiState(intro = null, loading = true)
        composeRule.setContent {
            AppTheme(configuration = AppUiConfiguration()) {
                BookInfoScreen(state = state, onIntent = {}, onBack = {})
            }
        }
        composeRule.onNodeWithTag("book-intro-skeleton").assertExists()
        composeRule.onNodeWithText(emptyIntro()).assertDoesNotExist()
    }

    @Test
    fun cachedIntroStaysVisibleDuringRefresh() {
        val state = uiState(intro = "Cached introduction", loading = true)
        composeRule.setContent {
            AppTheme(configuration = AppUiConfiguration()) {
                BookInfoScreen(state = state, onIntent = {}, onBack = {})
            }
        }
        composeRule.onNodeWithText("Cached introduction").assertExists()
        composeRule.onNodeWithTag("book-intro-skeleton").assertDoesNotExist()
    }

    @Test
    fun responseReplacesSkeletonWithIntro() {
        val state = mutableStateOf(uiState(intro = null, loading = true))
        composeRule.setContent {
            AppTheme(configuration = AppUiConfiguration()) {
                BookInfoScreen(state = state.value, onIntent = {}, onBack = {})
            }
        }
        composeRule.onNodeWithTag("book-intro-skeleton").assertExists()
        composeRule.runOnIdle {
            state.value = uiState(intro = "Loaded introduction", loading = false)
        }
        composeRule.onNodeWithText("Loaded introduction").assertExists()
        composeRule.onNodeWithTag("book-intro-skeleton").assertDoesNotExist()
    }

    @Test
    fun emptyResponseOrErrorDoesNotLeaveSkeletonRunning() {
        val state = mutableStateOf(uiState(intro = null, loading = true))
        composeRule.setContent {
            AppTheme(configuration = AppUiConfiguration()) {
                BookInfoScreen(state = state.value, onIntent = {}, onBack = {})
            }
        }
        composeRule.onNodeWithTag("book-intro-skeleton").assertExists()
        composeRule.runOnIdle { state.value = uiState(intro = null, loading = false) }
        composeRule.onNodeWithTag("book-intro-skeleton").assertDoesNotExist()
        if (origin != NoveliaBookMirror.ORIGIN_WEB) {
            composeRule.onNodeWithText(emptyIntro()).assertExists()
        }
    }

    private fun uiState(intro: String?, loading: Boolean): BookInfoUiState {
        val book = Book(bookUrl = "intro://book", name = "Intro book", author = "Author", origin = origin, intro = intro)
        return BookInfoUiState(
            book = BookInfoBookUi(
                bookUrl = book.bookUrl, name = book.name, author = book.author, realAuthor = book.author,
                origin = origin, originName = "Source", coverPath = null, group = 0L,
                isLocal = false, type = 0, canUpdate = true, splitLongChapter = false,
                durChapterTitle = null, latestChapterTitle = null, totalChapterNum = 0,
                durChapterIndex = 0, remark = null, displayIntro = intro,
            ),
            noveliaWebDetail = book.toNoveliaWebDetailUiOrNull(InstrumentationRegistry.getInstrumentation().targetContext.resources),
            noveliaWenkuDetail = book.toNoveliaWenkuDetailUiOrNull(InstrumentationRegistry.getInstrumentation().targetContext.resources),
            isDetailLoading = loading,
            isTocLoading = false,
        )
    }

    private fun emptyIntro() = InstrumentationRegistry.getInstrumentation().targetContext
        .getString(R.string.intro_show_null)

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "origin={0}")
        fun origins() = listOf(
            arrayOf(NoveliaBookMirror.ORIGIN_WEB),
            arrayOf(NoveliaBookMirror.ORIGIN_WENKU),
            arrayOf("https://intro.invalid"),
        )
    }
}
