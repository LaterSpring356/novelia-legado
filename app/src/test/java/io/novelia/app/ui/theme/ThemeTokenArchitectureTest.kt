// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

/**
 * 页面级颜色必须读取项目统一色板，确保 Material、Miuix、Mochi 宿主使用同一份覆盖。
 * shapes/typography 仍可按页面需要读取 MaterialTheme，不在本契约范围内。
 */
class ThemeTokenArchitectureTest {

    private val pageSources = listOf(
        "app/src/main/java/io/novelia/app/ui/about/AboutSheets.kt",
        "app/src/main/java/io/novelia/app/ui/book/read/sheet/AutoReadSheet.kt",
        "app/src/main/java/io/novelia/app/ui/book/read/sheet/PageKeyConfigSheet.kt",
        "app/src/main/java/io/novelia/app/ui/book/read/sheet/UnderlineConfigSheet.kt",
        "app/src/main/java/io/novelia/app/ui/config/coverConfig/CoverConfigScreen.kt",
        "app/src/main/java/io/novelia/app/ui/config/customTheme/CustomThemeScreen.kt",
        "app/src/main/java/io/novelia/app/ui/config/labConfig/LabConfigScreen.kt",
        "app/src/main/java/io/novelia/app/ui/config/themeConfig/ThemeConfigScreen.kt",
        "app/src/main/java/io/novelia/app/ui/config/themeManage/EditThemeSheet.kt",
        "app/src/main/java/io/novelia/app/ui/config/themeManage/ThemeManageScreen.kt",
        "app/src/main/java/io/novelia/app/ui/main/bookshelf/BookshelfConfigSheet.kt",
    )

    @Test
    fun `page color tokens use project color scheme`() {
        pageSources.forEach { path ->
            val source = projectPath(path).readText()
            assertFalse(
                "$path must use LegadoTheme.colorScheme instead of MaterialTheme.colorScheme",
                source.contains("MaterialTheme.colorScheme"),
            )
        }
    }

    private fun projectPath(relativePath: String): File {
        val candidates = listOf(relativePath, relativePath.removePrefix("app/"))
        var directory: File? = File("").absoluteFile
        while (directory != null) {
            candidates.forEach { candidatePath ->
                val candidate = File(directory, candidatePath)
                if (candidate.exists()) return candidate
            }
            directory = directory.parentFile
        }
        error("cannot locate $relativePath")
    }
}
