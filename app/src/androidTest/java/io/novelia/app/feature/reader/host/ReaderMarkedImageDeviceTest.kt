// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.feature.reader.host

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.constant.BookType
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.feature.reader.core.model.ReaderElement
import io.novelia.app.feature.reader.core.navigation.ReaderReadAnchor
import io.novelia.app.feature.reader.ReaderCanvasSurface
import io.novelia.app.feature.reader.core.gesture.ReaderTapActionGrid
import io.novelia.app.feature.reader.core.model.ReaderPadding
import io.novelia.app.feature.reader.core.transition.ReaderPageTurnSpeed
import io.novelia.app.feature.reader.core.transition.ReaderTransitionMode
import io.novelia.app.help.book.BookHelp
import io.novelia.app.model.ImageProvider
import io.novelia.app.model.ReadBook
import io.novelia.app.ui.book.read.ReaderLayoutMode
import io.novelia.app.ui.book.read.ReaderSettingsSnapshotFactory
import io.novelia.app.ui.config.readConfig.ReadConfig
import io.novelia.app.ui.theme.AppTheme
import io.novelia.performance.DevicePerformanceTier
import io.novelia.performance.PreloadEnvironment
import io.novelia.performance.PreloadMode
import io.novelia.performance.PreloadPolicyResolver
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 设备侧验证：无扩展名图片接口通过 `<图片>` 标记进入真实图片下载与 Canvas 绘制链。
 * 本地 HTTP 服务返回高辨识度洋红 PNG，抓屏后按像素确认图片确实显示。
 */
@RunWith(AndroidJUnit4::class)
class ReaderMarkedImageDeviceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val bookUrl = "e2e://marked-image-book"

    @Test
    fun markedExtensionlessImageRendersThroughReader() {
        val imageBytes = Bitmap.createBitmap(160, 100, Bitmap.Config.ARGB_8888).let { bitmap ->
            try {
                bitmap.eraseColor(Color.MAGENTA)
                ByteArrayOutputStream().use { output ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
                    output.toByteArray()
                }
            } finally {
                bitmap.recycle()
            }
        }
        val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        val serverError = arrayOfNulls<Throwable>(1)
        val serverThread = thread(name = "reader-image-test-server", isDaemon = true) {
            while (!server.isClosed) {
                try {
                    server.accept().use { socket ->
                        val reader = socket.getInputStream().bufferedReader()
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                        }
                        val output = socket.getOutputStream()
                        output.write(
                            (
                                "HTTP/1.1 200 OK\r\n" +
                                    "Content-Type: image/png\r\n" +
                                    "Content-Length: ${imageBytes.size}\r\n" +
                                    "Connection: close\r\n\r\n"
                                ).toByteArray()
                        )
                        output.write(imageBytes)
                        output.flush()
                    }
                } catch (_: SocketException) {
                    // Closing the server interrupts accept(); the image assertions above
                    // are the authoritative signal that the HTTP exchange succeeded.
                } catch (error: Throwable) {
                    serverError[0] = error
                }
            }
        }
        val imageUrl =
            "http://127.0.0.1:${server.localPort}/userpageimage/viewimagebig/icode/i124000"
        val book = Book(
            name = "图片标记实机测试",
            author = "测试",
            bookUrl = bookUrl,
            origin = "e2e://origin",
            type = BookType.text,
        )
        val chapter = BookChapter(
            url = "e2e://marked-image-chapter",
            title = "图片标记章节",
            baseUrl = bookUrl,
            bookUrl = bookUrl,
            index = 0,
        )
        try {
            ReadConfig.showImageLink = true
            appDb.bookDao.insert(book)
            appDb.bookChapterDao.insert(chapter)
            runBlocking {
                BookHelp.saveText(
                    book,
                    chapter,
                    """
                    <h1>图片标记章节</h1>
                    <p>图片前文</p>
                    <p><图片>$imageUrl</p>
                    <p>图片后文</p>
                    """.trimIndent(),
                )
            }
            ReadBook.book = book
            ReadBook.durChapterIndex = 0
            ReadBook.durChapterPos = 0

            val settings = ReaderSettingsSnapshotFactory.create(book)
            val preloadPolicy = PreloadPolicyResolver.resolve(
                mode = PreloadMode.BALANCED,
                environment = PreloadEnvironment(
                    tier = DevicePerformanceTier.STANDARD,
                    meteredNetwork = false,
                    powerSaveMode = false,
                ),
                allowMeteredNetworkPrefetch = false,
            )
            val engine = ComposeReaderEngine(
                book = book,
                viewportWidthPx = 1080,
                viewportHeightPx = 2280,
                contentPadding = ReaderPadding(),
                layoutMode = ReaderLayoutMode.PAGED,
                settings = settings,
                preloadPolicy = preloadPolicy,
            )
            val firstWindow = runBlocking { engine.bootstrap() } ?: error("bootstrap returned null")
            var imageWindow = firstWindow
            for (attempt in 0 until 10) {
                val hasImage = imageWindow.current?.elements?.any { it is ReaderElement.Image } == true
                if (hasImage) break
                imageWindow = engine.turnSync(next = true) ?: break
            }
            val imageElement = imageWindow.current?.elements
                ?.filterIsInstance<ReaderElement.Image>()
                ?.firstOrNull { it.source == imageUrl }
            assertTrue("图片元素应进入真实分页结果", imageElement != null)
            val image = requireNotNull(imageElement)
            val imageFile = BookHelp.getImage(book, imageUrl)
            val downloadDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15)
            while (!imageFile.exists() && System.nanoTime() < downloadDeadline) {
                Thread.sleep(100)
            }
            assertTrue("图片应由真实下载链落盘: ${imageFile.absolutePath}", imageFile.exists())
            assertTrue("图片文件不应为空", imageFile.length() > 0)
            val directBitmap = ImageProvider.getImage(
                book = book,
                src = imageUrl,
                width = image.bounds.width.toInt().coerceAtLeast(1),
                height = image.bounds.height.toInt().takeIf { it > 0 },
            )
            Log.i(
                "ReaderMarkedImageDevice",
                "elementBounds=${image.bounds} directMagenta=${countMagentaPixels(directBitmap)}",
            )
            assertTrue("ImageProvider 应成功解码无扩展名 PNG", countMagentaPixels(directBitmap) > 0)

            composeRule.setContent {
                AppTheme {
                    ReaderCanvasSurface(
                        hostPages = imageWindow,
                        transitionMode = ReaderTransitionMode.NONE,
                        backgroundColor = ComposeColor.Transparent,
                        backgroundImage = null,
                        backgroundRevision = 0L,
                        backgroundImageAlpha = 0f,
                        selectionColor = ComposeColor(0x44888888),
                        textAccentColor = ComposeColor.Black,
                        autoPageIndicatorColor = ComposeColor.Transparent,
                        onPreviousPage = { null },
                        onNextPage = { null },
                        onPageBoundaryReached = {},
                        hasNextChapter = { false },
                        hasPreviousChapter = { false },
                        onToggleMenu = {},
                        onToggleBookmark = {},
                        swipeToBookmarkEnabled = false,
                        hasBookmarkOnCurrentPage = { false },
                        cachedImage = { element ->
                            directBitmap.takeIf { element.source == imageUrl && !it.isRecycled }
                        },
                        loadImage = { element ->
                            directBitmap.takeIf { element.source == imageUrl && !it.isRecycled }
                        },
                        autoPageActive = false,
                        autoPagePaused = false,
                        autoReadSpeedSeconds = 10,
                        isEInkMode = false,
                        onAutoPageStop = {},
                        onShowSelectionMenu = { _, _, _ -> },
                        onDismissSelectionMenu = {},
                        onElementClick = { false },
                        onElementLongPress = { _, _, _ -> false },
                        selectionEnabled = false,
                        selectionHapticsEnabled = false,
                        tapActionGrid = ReaderTapActionGrid.fromLegacyValues(-1, -1, -1, -1, -1, -1, -1, -1, -1),
                        onTapAction = {},
                        onReaderInteraction = {},
                        configuredTouchSlopPx = 0,
                        noAnimationScrollPage = false,
                        pageTurnSpeed = ReaderPageTurnSpeed.Default,
                        externalPageTurns = emptyFlow(),
                        externalSelectionCancels = emptyFlow(),
                        externalSelections = emptyFlow(),
                        onVisibleBodyTextPositionProvider = {},
                        savedScrollAnchor = ReaderReadAnchor(0, 0),
                        paperBackColor = ComposeColor(0xFFE8F8E8),
                    )
                }
            }
            composeRule.waitForIdle()

            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15)
            var magentaPixels = 0
            while (System.nanoTime() < deadline) {
                val captured: Bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
                try {
                    magentaPixels = countMagentaPixels(captured)
                } finally {
                    captured.recycle()
                }
                if (magentaPixels >= 1000) break
                Thread.sleep(100)
            }
            val finalCapture: Bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
            try {
                magentaPixels = countMagentaPixels(finalCapture)
                val screenshot = File(
                    InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null),
                    "reader-marked-image-final.png",
                )
                FileOutputStream(screenshot).use { output ->
                    finalCapture.compress(Bitmap.CompressFormat.PNG, 100, output)
                }
                Log.i(
                    "ReaderMarkedImageDevice",
                    "finalMagenta=$magentaPixels screenshot=${screenshot.absolutePath}",
                )
            } finally {
                finalCapture.recycle()
            }
            assertTrue("图片像素未绘制，magentaPixels=$magentaPixels", magentaPixels >= 1000)
        } finally {
            server.close()
            serverThread.join(1_000)
            serverError[0]?.let { throw AssertionError("测试 HTTP 服务异常", it) }
            runCatching { BookHelp.delContent(book, chapter) }
            runCatching { appDb.bookChapterDao.delByBook(bookUrl) }
            runCatching { appDb.bookDao.delete(book) }
            runCatching { ReadBook.book = null }
            runCatching { ReadBook.composeDurPageIndex = null }
        }
    }

    private fun countMagentaPixels(bitmap: Bitmap): Int {
        var count = 0
        val step = 2
        for (y in 0 until bitmap.height step step) {
            for (x in 0 until bitmap.width step step) {
                val pixel = bitmap.getPixel(x, y)
                if (Color.red(pixel) >= 240 && Color.green(pixel) <= 20 && Color.blue(pixel) >= 240) {
                    count++
                }
            }
        }
        return count
    }
}