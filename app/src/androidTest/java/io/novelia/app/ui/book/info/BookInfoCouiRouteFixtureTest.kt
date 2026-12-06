// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.info

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.domain.model.settings.AppShellSettings
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.theme.AppTheme
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BookInfoCouiRouteFixtureTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun completeBookInfoRendersInCouiAndContinueReadDispatchesIntent() {
        val clicked = AtomicBoolean(false)
        val state = BookInfoUiState(
            book = BookInfoBookUi(
                bookUrl = "https://fixture.example/coui-book",
                name = "灯影尽头的旧书店",
                author = "白石 澪",
                realAuthor = "白石 澪",
                origin = "https://fixture.example",
                originName = "Novelia 网络书城",
                coverPath = null,
                group = 0L,
                isLocal = false,
                type = 0,
                canUpdate = true,
                splitLongChapter = false,
                durChapterTitle = "第十二章 风从海上来",
                latestChapterTitle = "第十八章 回声",
                totalChapterNum = 18,
                durChapterIndex = 11,
                remark = null,
                displayIntro = "旧书店每晚会多出一本没有作者的书。店员循着书页里的风声，" +
                    "开始寻找一座被城市遗忘的灯塔。",
            ),
            hasChapters = true,
            inBookshelf = true,
            isLoggedIn = true,
        )

        compose.setContent {
            AppTheme(
                configuration = AppUiConfiguration(
                    appShell = AppShellSettings(composeEngine = "coui"),
                ),
            ) {
                BookInfoScreen(
                    state = state,
                    onIntent = { intent ->
                        if (intent == BookInfoIntent.ReadClick) clicked.set(true)
                    },
                    onBack = {},
                )
            }
        }

        compose.onAllNodesWithText(state.book!!.name).onFirst().assertExists()
        compose.onAllNodesWithText(state.book.displayIntro!!).onFirst().assertExists()
        compose.onAllNodesWithText(state.book.durChapterTitle!!, substring = true).onFirst().assertExists()
        capture("book-info-coui-complete.png")

        val rootBounds = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val clickableNodes = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        val readFabIndex = clickableNodes.indexOfFirst { node ->
            val bounds = node.boundsInRoot
            bounds.center.x >= rootBounds.width * 0.75f &&
                bounds.center.y >= rootBounds.height * 0.65f
        }
        assertTrue(
            "COUI reader FAB must be a bottom-right clickable semantics node: " +
                clickableNodes.map { it.boundsInRoot.toString() },
            readFabIndex >= 0,
        )
        compose.onAllNodes(hasClickAction())[readFabIndex].performClick()
        compose.waitForIdle()
        assertTrue("COUI continue-read action must dispatch ReadClick", clicked.get())
    }

    private fun capture(fileName: String) {
        val bitmap: Bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val directory = InstrumentationRegistry.getInstrumentation().targetContext
            .getExternalFilesDir("theme-engine-evidence")
            ?.apply { mkdirs() }
            ?: error("external evidence directory unavailable")
        FileOutputStream(File(directory, fileName)).use { output ->
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
        }
    }
}
