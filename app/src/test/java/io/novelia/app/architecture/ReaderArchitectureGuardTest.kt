// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.architecture

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 防止仍在迁移中的阅读器把新的调用点接回退役 View 排版链。
 *
 * 迁移期间允许现存挂点暂时存在；每清除一个文件后，应同时从 [ALLOWED_LEGACY_PAGE_IMPORTS]
 * 删除该文件，最终 allowlist 为空。
 */
class ReaderArchitectureGuardTest {

    private val sourceRoot = File("src/main/java/io/novelia/app")

    @Test
    fun activeSourcesDoNotAddLegacyReaderPageImports() {
        assertFalse(
            "旧 View 排版目录应保持删除",
            File(sourceRoot, "ui/book/read/page").exists(),
        )
        val offenders = sourceRoot.walkTopDown()
            .filter { file ->
                file.isFile &&
                    file.extension == "kt" &&
                    !file.relativeTo(sourceRoot).invariantSeparatorsPath
                        .startsWith("ui/book/read/page/")
            }
            .flatMap { file ->
                val relativePath = file.relativeTo(sourceRoot).invariantSeparatorsPath
                file.readLines().withIndex().mapNotNull { (index, line) ->
                    val import = line.trim()
                    if (import.startsWith(LEGACY_READER_PAGE_IMPORT) &&
                        relativePath !in ALLOWED_LEGACY_PAGE_IMPORTS
                    ) {
                        "$relativePath:${index + 1}: $import"
                    } else {
                        null
                    }
                }
            }
            .toList()

        assertTrue(
            "活动代码新增了旧阅读页 import。请改用 ReaderPageWindow/ReaderPage/reader core，" +
                "或先显式更新迁移 allowlist：\n${offenders.joinToString("\n")}",
            offenders.isEmpty(),
        )
    }


    @Test
    fun activeSourcesDoNotReferenceLegacyReaderAdapters() {
        val offenders = sourceRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                val relativePath = file.relativeTo(sourceRoot).invariantSeparatorsPath
                file.readLines().withIndex().mapNotNull { (index, line) ->
                    if (line.contains("LegacyReader")) "$relativePath:${index + 1}: ${line.trim()}" else null
                }
            }
            .toList()

        assertTrue(
            "LegacyReader 适配器已退役，不能重新引入：\n${offenders.joinToString("\n")}",
            offenders.isEmpty(),
        )
    }

    @Test
    fun readerFeatureBoundaryOnlyAllowsConfiguredSettingsBoundaryImports() {
        val readerRoot = File(sourceRoot, "feature/reader")
        val allowed = setOf(
            "core/settings/ReaderSettingsSnapshot.kt",
        )
        val forbiddenImports = listOf(
            "import io.novelia.app.help.config.ReadBookConfig",
            "import io.novelia.app.ui.config.readConfig.ReadConfig",
            "import io.novelia.app.help.config.AppConfig",
        )
        val offenders = readerRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                val relativePath = file.relativeTo(readerRoot).invariantSeparatorsPath
                if (relativePath in allowed) emptyList() else file.readLines().withIndex().mapNotNull { (index, line) ->
                    forbiddenImports.firstOrNull { line.trim().startsWith(it) }
                        ?.let { "$relativePath:${index + 1}: ${line.trim()}" }
                }
            }
            .toList()

        assertTrue(
            "reader feature 不得绕过 ReaderSettingsSnapshot 直接读取全局配置：\n${offenders.joinToString("\n")}",
            offenders.isEmpty(),
        )
    }

    private companion object {
        const val LEGACY_READER_PAGE_IMPORT = "import io.novelia.app.ui.book.read.page."

        val ALLOWED_LEGACY_PAGE_IMPORTS = emptySet<String>()
    }
}