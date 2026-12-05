// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ResidualParityGuardsTest {

    @Test
    fun `swipe bookmark removal stays badge only`() {
        val source = projectFile(
            "app/src/main/java/io/novelia/app/ui/book/read/ReadBookViewModel.kt"
        ).readText()
        assertFalse(source.contains("bookmark_removed"))
        assertTrue(source.contains("appDb.bookmarkDao.delete(nearest)"))
    }

    @Test
    fun `book intro stays in compose text instead of webview sampling`() {
        val source = projectFile(
            "app/src/main/java/io/novelia/app/ui/book/info/BookInfoIntro.kt"
        ).readText()
        assertTrue(source.contains("AppText("))
        assertFalse(source.contains("WebView"))
    }

    @Test
    fun `theme mode selector remains the shared appearance control`() {
        val source = projectFile(
            "app/src/main/java/io/novelia/app/ui/config/themeConfig/ThemeConfigScreen.kt"
        ).readText()
        assertTrue(source.contains("ThemeModeSelector("))
    }

    private fun projectFile(relativePath: String): File {
        var directory: File? = File("").absoluteFile
        while (directory != null) {
            val candidate = File(directory, relativePath)
            if (candidate.exists()) return candidate
            directory = directory.parentFile
        }
        error("cannot locate $relativePath")
    }
}