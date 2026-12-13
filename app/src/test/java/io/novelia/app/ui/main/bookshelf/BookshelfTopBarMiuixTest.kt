// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main.bookshelf

import io.novelia.app.ui.theme.ComposeEngine
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BookshelfTopBarMiuixTest {

    @Test
    fun `only miuix bookshelf title uses native string collapse path`() {
        assertTrue(
            shouldUseBookshelfNativeKindTitle(ComposeEngine.Miuix, isLoading = false)
        )
        listOf(
            ComposeEngine.Material,
            ComposeEngine.Mochi,
            ComposeEngine.Coui,
            ComposeEngine.Oxygen,
        ).forEach { engine ->
            assertFalse(
                shouldUseBookshelfNativeKindTitle(engine, isLoading = false)
            )
        }
    }

    @Test
    fun `loading never uses native kind title`() {
        ComposeEngine.entries.forEach { engine ->
            assertFalse(
                shouldUseBookshelfNativeKindTitle(engine, isLoading = true)
            )
        }
    }

    @Test
    fun `miuix native kind title bypasses custom composable title slot`() {
        val source = projectPath(
            "app/src/main/java/io/novelia/app/ui/main/bookshelf/BookshelfScreen.kt"
        ).readText()

        assertTrue(
            "Miuix 标题必须作为原生字符串标题传入",
            source.contains("useNativeKindTitle -> kindTitle"),
        )
        assertTrue(
            "Miuix 原生标题路径不能再向 GlassTopAppBar 传 Composable 标题",
            source.contains("titleContent = if (uiState.isLoading || useNativeKindTitle)"),
        )
        assertTrue(
            "Miuix 原生标题必须保留点击切换网络/文库",
            source.contains("onTitleClick = if (useNativeKindTitle) onToggleContentKind else null"),
        )
    }

    @Test
    fun `miuix kind title click reaches native title text`() {
        val flexible = projectPath(
            "app/src/main/java/io/novelia/app/ui/widget/components/topbar/GlassMediumFlexibleTopAppBar.kt"
        ).readText()
        val native = projectPath(
            "app/src/main/java/io/novelia/app/ui/widget/components/topbar/MiuixNativeTopBar.kt"
        ).readText()
        val basic = projectPath(
            "modules/miuix/miuix-ui/src/commonMain/kotlin/top/yukonga/miuix/kmp/basic/TopAppBar.kt"
        ).readText()

        assertTrue(
            "Miuix flexible top bar must forward title click",
            flexible.contains("onTitleClick = onTitleClick"),
        )
        assertTrue(
            "Miuix native glass bar must forward title click",
            native.contains("onTitleClick = onTitleClick"),
        )
        assertTrue(
            "Miuix title text must consume the title click",
            basic.contains("Modifier.clickable(onClick = onTitleClick)"),
        )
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
