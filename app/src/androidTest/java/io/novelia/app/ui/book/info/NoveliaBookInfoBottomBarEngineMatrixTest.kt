// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.info

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import io.novelia.app.domain.model.settings.AppShellSettings
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.ui.theme.AppTheme
import java.io.File
import java.io.FileOutputStream
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import splitties.init.injectAsAppCtx

@RunWith(Parameterized::class)
class NoveliaBookInfoBottomBarEngineMatrixTest(
    private val engine: String,
    private val outerPane: Boolean,
    private val floating: Boolean,
    private val blur: Boolean,
) {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        ApplicationProvider.getApplicationContext<android.app.Application>().injectAsAppCtx()
        ThemeConfig.useFloatingBottomBar = floating
        ThemeConfig.useFloatingBottomBarLiquidGlass = blur
        ThemeConfig.enableBlur = blur
    }

    @After
    fun tearDown() {
        ThemeConfig.useFloatingBottomBar = false
        ThemeConfig.useFloatingBottomBarLiquidGlass = false
        ThemeConfig.enableBlur = false
    }

    @Test
    fun compactAndFloatingBottomBarStaysInsideItsHostPane() {
        compose.setContent {
            AppTheme(
                configuration = AppUiConfiguration(
                    appShell = AppShellSettings(composeEngine = engine),
                ),
            ) {
                BottomBarFixture(outerPane = outerPane)
            }
        }

        compose.onNodeWithTag("bottom_bar_root").assertExistsAndDisplayed()
        compose.onNodeWithText("收藏").assertIsDisplayed()
        compose.onNodeWithText("目录").assertIsDisplayed()
        compose.onNodeWithText("开始阅读").assertIsDisplayed()
        compose.onNodeWithText("comment_end").assertIsDisplayed()

        val bitmap = capture(
            "book-info-${engine}-outer-${outerPane}-floating-${floating}-blur-${blur}",
        )
        assertBarInsideHostPane(bitmap)
        if (outerPane || floating) {
            assertNoSquareBacking(bitmap)
        }
    }

    @Composable
    private fun BottomBarFixture(outerPane: Boolean) {
        val detailWidth = 860.dp
        val backdrop = rememberLayerBackdrop {
            drawRect(Color.Magenta)
            drawContent()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Magenta)
                .testTag("bottom_bar_root"),
        ) {
            Box(
                modifier = Modifier
                    .align(if (outerPane) Alignment.CenterEnd else Alignment.Center)
                    .fillMaxHeight()
                    .then(if (outerPane) Modifier.width(detailWidth) else Modifier.fillMaxWidth())
                    .background(Color.Magenta)
                    .layerBackdrop(backdrop),
            ) {
                androidx.compose.material3.Text(
                    text = "comment_end",
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .background(Color.Magenta),
                )
            }
            NoveliaWebBookInfoBottomBar(
                inBookshelf = false,
                canContinueRead = false,
                onReadClick = {},
                onTocClick = {},
                onShelfClick = {},
                onShelfLongClick = {},
                backdrop = backdrop,
                modifier = if (outerPane) {
                    Modifier.align(Alignment.BottomEnd).width(detailWidth)
                } else {
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                },
            )
        }
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertExistsAndDisplayed() {
        assertExists()
        assertIsDisplayed()
    }

    private fun assertBarInsideHostPane(bitmap: Bitmap) {
        val density = compose.activity.resources.displayMetrics.density
        val hostLeftPx = if (outerPane) {
            (bitmap.width - 860f * density).coerceAtLeast(0f)
        } else {
            0f
        }
        val readBounds = compose.onNodeWithText("开始阅读").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Bottom bar starts outside host pane: ${readBounds.left} < $hostLeftPx",
            readBounds.left >= hostLeftPx,
        )
        assertTrue(
            "Bottom bar ends outside screenshot: ${readBounds.right} > ${bitmap.width}",
            readBounds.right <= bitmap.width,
        )
        assertTrue(
            "Bottom bar is clipped vertically: ${readBounds.bottom} > ${bitmap.height}",
            readBounds.bottom <= bitmap.height,
        )
    }

    private fun assertNoSquareBacking(bitmap: Bitmap) {
        val density = compose.activity.resources.displayMetrics.density
        val detailWidthPx = 860f * density
        val paneLeftPx = if (outerPane) (bitmap.width - detailWidthPx).coerceAtLeast(0f) else 0f
        val readBounds = compose.onNodeWithText("开始阅读").fetchSemanticsNode().boundsInRoot
        val sampleX = (paneLeftPx + 4f * density).toInt().coerceIn(0, bitmap.width - 1)
        val sampleY = ((readBounds.top + readBounds.bottom) / 2f).toInt().coerceIn(0, bitmap.height - 1)
        val pixel = bitmap.getPixel(sampleX, sampleY)
        val red = AndroidColor.red(pixel) / 255f
        val blue = AndroidColor.blue(pixel) / 255f
        assertTrue(
            "Expected transparent capsule backing at ($sampleX,$sampleY), actual pixel=${Integer.toHexString(pixel)}",
            red > 0.65f && blue > 0.65f,
        )
    }

    private fun capture(fileName: String): Bitmap {
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val directory = InstrumentationRegistry.getInstrumentation().targetContext
            .getExternalFilesDir("book-info-bottom-bar-matrix")
            ?.apply { mkdirs() }
            ?: error("external evidence directory unavailable")
        FileOutputStream(File(directory, "$fileName.png")).use { output ->
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
        }
        return bitmap
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}-outer-{1}-floating-{2}-blur-{3}")
        fun parameters(): List<Array<Any>> = buildList {
            for (engine in listOf("material", "miuix", "mochi", "coui")) {
                for (outerPane in listOf(true, false)) {
                    for (floating in listOf(true, false)) {
                        for (blur in listOf(true, false)) {
                            add(arrayOf(engine, outerPane, floating, blur))
                        }
                    }
                }
            }
        }
    }
}
