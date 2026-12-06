// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.feature.reader.host

import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.swipeLeft
import androidx.test.espresso.action.ViewActions.swipeRight
import androidx.test.espresso.action.ViewActions.swipeUp
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.constant.BookType
import io.novelia.app.constant.PageAnim
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.config.LocalConfig
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.model.ReadBook
import io.novelia.app.ui.main.MainActivity
import io.novelia.app.ui.main.MainIntent
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Device fixture for the complete reader route. It seeds a deterministic book inside the
 * instrumentation process, opens the real MainActivity `book/read` route, captures frames, and
 * exercises the same root-level gestures a user performs.
 */
@RunWith(AndroidJUnit4::class)
class ComposeReaderRouteDeviceTest {

    private val bookUrl = "device://reader-route-fixture"
    private val chapters = (0..2).map { index ->
        BookChapter(
            url = "device://reader-route-fixture/ch$index",
            title = "第${index + 1}章 正文验收",
            baseUrl = bookUrl,
            bookUrl = bookUrl,
            index = index,
        )
    }
    private var scenario: ActivityScenario<MainActivity>? = null
    private var originalConfig: ReaderConfigSnapshot? = null

    @After
    fun tearDown() {
        runCatching { scenario?.close() }
        scenario = null
        cleanupBook()
        originalConfig?.restore()
        originalConfig = null
    }

    @Test
    fun readerRouteSamplesRealInsetsRendersInsideAndCapturesFrame() {
        seedBook()
        configureReader(PageAnim.noAnim)

        scenario = ActivityScenario.launch(MainIntent.createReadBookIntent(
            InstrumentationRegistry.getInstrumentation().targetContext,
            bookUrl = bookUrl,
            inBookshelf = false,
        ))
        scenario?.moveToState(Lifecycle.State.RESUMED)
        val page = awaitReaderPage()
        Thread.sleep(1_000)
        assertEquals("reader initialization must not end on an error message", null, ReadBook.msg)
        assertTrue("fixture should paginate into the seeded chapter", page.pageCount > 1)
        assertTrue("first page should contain the seeded body", page.pageText.contains("第1章第1段"))

        val instrumentation = InstrumentationRegistry.getInstrumentation()
        var statusTop = 0
        var navigationBottom = 0
        scenario?.onActivity { activity ->
            val insets = requireNotNull(ViewCompat.getRootWindowInsets(activity.window.decorView))
            statusTop = insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars()).top
            navigationBottom =
                insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars()).bottom
        }
        instrumentation.waitForIdleSync()
        assertTrue("real device must expose a non-zero status-bar inset", statusTop > 0)
        assertTrue("real device must expose a non-zero navigation inset", navigationBottom > 0)

        val frame = capture("reader-route-insets.png")
        val darkSamples = countReaderInk(
            frame,
            top = statusTop,
            bottom = navigationBottom,
        )
        assertTrue("reader text must draw between sampled system insets; dark=$darkSamples", darkSamples > 100)
    }

    @Test
    fun rootSwipesTurnPagesAndScrollModeChangesVisibleFrame() {
        seedBook()
        configureReader(PageAnim.noAnim)

        val bootstrapStarted = SystemClock.elapsedRealtime()
        scenario = ActivityScenario.launch(MainIntent.createReadBookIntent(
            InstrumentationRegistry.getInstrumentation().targetContext,
            bookUrl = bookUrl,
            inBookshelf = false,
        ))
        scenario?.moveToState(Lifecycle.State.RESUMED)
        val first = awaitReaderPage()
        val bootstrapMillis = SystemClock.elapsedRealtime() - bootstrapStarted
        assertTrue("reader bootstrap must stay under 20s; actual=${bootstrapMillis}ms", bootstrapMillis < 20_000)
        val firstPageIndex = first.pageIndex
        val firstPos = ReadBook.durChapterPos
        resetFrameStats()

        onView(isRoot()).perform(swipeLeft())
        val forwarded = awaitReaderPage { it.pageIndex != firstPageIndex || ReadBook.durChapterPos > firstPos }
        assertTrue("left swipe should advance the real reader route", forwarded.pageIndex != firstPageIndex)

        onView(isRoot()).perform(swipeRight())
        val restored = awaitReaderPage { it.pageIndex == firstPageIndex }
        assertEquals("right swipe should return to the first page", firstPageIndex, restored.pageIndex)

        scenario?.close()
        scenario = null
        configureReader(PageAnim.scrollPageAnim)
        ReadBook.durChapterIndex = 0
        ReadBook.durChapterPos = 0
        scenario = ActivityScenario.launch(MainIntent.createReadBookIntent(
            InstrumentationRegistry.getInstrumentation().targetContext,
            bookUrl = bookUrl,
            inBookshelf = false,
        ))
        scenario?.moveToState(Lifecycle.State.RESUMED)
        awaitReaderPage()
        val before = capture("reader-route-scroll-before.png")
        onView(isRoot()).perform(swipeUp())
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        val after = capture("reader-route-scroll-after.png")
        val changed = sampledPixelDifference(before, after)
        assertTrue("scroll-mode swipe should change the visible body frame; changed=$changed", changed > 10_000)

        Thread.sleep(500)
        val frameStats = collectFrameStats()
        val totalFrames = Regex("""Total frames rendered:\s*(\d+)""")
            .find(frameStats)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
            ?: 0
        assertTrue("reader gestures must render FRAMES; gfxinfo=$frameStats", totalFrames > 0)
        writeEvidence(
            fileName = "reader-frame-stats.txt",
            text = buildString {
                appendLine("bootstrap_ms=$bootstrapMillis")
                appendLine("sampled_render_frames=$totalFrames")
                appendLine("scroll_changed_samples=$changed")
                appendLine()
                append(frameStats)
            },
        )
    }

    private fun configureReader(pageAnim: Int) {
        if (originalConfig == null) {
            originalConfig = ReaderConfigSnapshot(
                hideStatusBar = ReadBookConfig.hideStatusBar,
                hideNavigationBar = ReadBookConfig.hideNavigationBar,
                pageAnim = ReadBookConfig.pageAnim,
                firstOpen = LocalConfig.getBoolean("firstOpen", true),
                welcomeStepPresent = LocalConfig.contains("welcomeStep"),
                welcomeStep = LocalConfig.getInt("welcomeStep", 0),
            )
        }
        LocalConfig.edit(commit = true) { putBoolean("firstOpen", false) }
        ReadBookConfig.hideStatusBar = false
        ReadBookConfig.hideNavigationBar = false
        ReadBookConfig.pageAnim = pageAnim
        ReadBook.durChapterIndex = 0
        ReadBook.durChapterPos = 0
    }

    private data class ReaderConfigSnapshot(
        val hideStatusBar: Boolean,
        val hideNavigationBar: Boolean,
        val pageAnim: Int,
        val firstOpen: Boolean,
        val welcomeStepPresent: Boolean,
        val welcomeStep: Int,
    ) {
        fun restore() {
            ReadBookConfig.hideStatusBar = hideStatusBar
            ReadBookConfig.hideNavigationBar = hideNavigationBar
            ReadBookConfig.pageAnim = pageAnim
            LocalConfig.edit(commit = true) {
                putBoolean("firstOpen", firstOpen)
                if (welcomeStepPresent) putInt("welcomeStep", welcomeStep)
                else remove("welcomeStep")
            }
        }
    }

    private fun seedBook() {
        cleanupBook()
        val book = Book(
            name = "阅读路由验收",
            author = "测试作者",
            bookUrl = bookUrl,
            origin = "device://reader-route-origin",
            tocUrl = bookUrl,
            type = BookType.text,
        )
        appDb.bookDao.insert(book)
        appDb.bookChapterDao.insert(*chapters.toTypedArray())
        runBlocking {
            chapters.forEach { chapter ->
                val body = buildString {
                    for (index in 1..180) {
                        append("第${chapter.index + 1}章第${index}段：阅读器正文路由验收样本。")
                        append("风穿过树梢，远处的灯火一盏盏亮起，翻页与滚动都应保持稳定。")
                        append("这一段刻意保持较长，用于形成多页和连续滚动内容。\n\n")
                    }
                }
                BookHelp.saveText(book, chapter, body)
            }
        }
    }

    private fun cleanupBook() {
        val book = runCatching { appDb.bookDao.getBook(bookUrl) }.getOrNull()
        if (book != null) {
            runCatching { chapters.forEach { BookHelp.delContent(book, it) } }
        }
        runCatching { appDb.bookChapterDao.delByBook(bookUrl) }
        runCatching { book?.let { appDb.bookDao.delete(it) } }
        runCatching { if (ReadBook.book?.bookUrl == bookUrl) ReadBook.book = null }
        runCatching { ReadBook.composePageState = null }
        runCatching { ReadBook.composeDurPageIndex = null }
        runCatching { ReadBook.upMsg(null) }
    }

    private fun awaitReaderPage(
        predicate: (ReadBook.ComposePageState) -> Boolean = { true },
    ): ReadBook.ComposePageState {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(25)
        var state: ReadBook.ComposePageState? = null
        while (System.nanoTime() < deadline) {
            state = ReadBook.composePageState
            if (state != null && predicate(state)) return state
            Thread.sleep(100)
        }
        throw AssertionError("reader route did not produce the requested page before timeout: $state")
    }

    private fun resetFrameStats() {
        shell("dumpsys gfxinfo ${InstrumentationRegistry.getInstrumentation().targetContext.packageName} reset")
    }

    private fun collectFrameStats(): String =
        shell("dumpsys gfxinfo ${InstrumentationRegistry.getInstrumentation().targetContext.packageName}")

    private fun shell(command: String): String {
        val descriptor = InstrumentationRegistry.getInstrumentation()
            .uiAutomation
            .executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(descriptor)
            .bufferedReader()
            .use { it.readText() }
    }

    private fun writeEvidence(fileName: String, text: String) {
        val directory = InstrumentationRegistry.getInstrumentation().targetContext
            .getExternalFilesDir("theme-engine-evidence")
            ?.apply { mkdirs() }
            ?: error("external evidence directory unavailable")
        File(directory, fileName).writeText(text)
    }

    private fun capture(fileName: String): Bitmap {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        val bitmap = requireNotNull(
            InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot(),
        ) { "uiAutomation screenshot unavailable" }
        val directory = InstrumentationRegistry.getInstrumentation().targetContext
            .getExternalFilesDir("theme-engine-evidence")
            ?.apply { mkdirs() }
            ?: error("external evidence directory unavailable")
        FileOutputStream(File(directory, fileName)).use { output ->
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
        }
        return bitmap
    }

    private fun countReaderInk(bitmap: Bitmap, top: Int, bottom: Int): Int {
        var count = 0
        val xStart = bitmap.width / 8
        val xEnd = bitmap.width * 7 / 8
        val yStart = top + 16
        val yEnd = max(yStart + 1, bitmap.height - bottom - 16)
        for (y in yStart until yEnd step 3) {
            for (x in xStart until xEnd step 3) {
                val color = bitmap.getPixel(x, y)
                val luminance = (
                    android.graphics.Color.red(color) * 3 +
                        android.graphics.Color.green(color) * 6 +
                        android.graphics.Color.blue(color)
                    ) / 10
                if (luminance < 170) count++
            }
        }
        return count
    }

    private fun sampledPixelDifference(first: Bitmap, second: Bitmap): Int {
        var changed = 0
        val width = minOf(first.width, second.width)
        val height = minOf(first.height, second.height)
        for (y in 0 until height step 2) {
            for (x in 0 until width step 2) {
                if (first.getPixel(x, y) != second.getPixel(x, y)) changed++
            }
        }
        return changed
    }
}
