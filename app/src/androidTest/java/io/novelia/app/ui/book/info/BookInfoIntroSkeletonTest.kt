package io.novelia.app.ui.book.info

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.theme.AppTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class BookInfoIntroSkeletonTest(private val fontScale: Float) {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun placeholderMatchesSixTextLinesAtCurrentFontScale() {
        val intro = mutableStateOf<String?>(null)
        composeRule.setContent {
            AppTheme(configuration = AppUiConfiguration()) {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale),
                ) {
                    BookInfoIntro(intro = intro.value, isLoading = true)
                }
            }
        }
        val placeholderHeight = composeRule.onNodeWithTag("book-intro-skeleton")
            .fetchSemanticsNode().size.height
        capture("intro-loading")
        val text = (1..6).joinToString("\n") { "简介第 $it 行" }
        composeRule.runOnIdle { intro.value = text }
        val contentHeight = composeRule.onNodeWithText(text).fetchSemanticsNode().size.height
        assertEquals(placeholderHeight.toFloat(), contentHeight.toFloat(), 1f)
        composeRule.onNodeWithTag("book-intro-skeleton").assertDoesNotExist()
        capture("intro-loaded")
    }

    private fun capture(name: String) {
        val image = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val cache = InstrumentationRegistry.getInstrumentation().targetContext.externalCacheDir
        File(cache, "$name-$fontScale.png").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "fontScale={0}")
        fun fontScales() = listOf(arrayOf(1f), arrayOf(1.6f))
    }
}
