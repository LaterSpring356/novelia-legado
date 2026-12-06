// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.theme

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class OxygenImportBoundaryTest {

    @Test
    fun oxygenxImportsStayInsideThemeAndAppComponentAdapters() {
        val root = sequenceOf(File("src/main/java/io/novelia/app"), File("app/src/main/java/io/novelia/app"))
            .firstOrNull { it.isDirectory }
            ?: error("Cannot locate app source root from " + File(".").absolutePath)
        val offenders = root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { file ->
                file.readText().contains("io.oxygenx") &&
                    file.relativeTo(root).invariantSeparatorsPath.let { relative ->
                        !relative.startsWith("ui/theme/") &&
                            !relative.startsWith("ui/widget/components/")
                    }
            }
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .sorted()
            .toList()

        assertTrue(
            "OxygenX imports leaked outside allowed adapters: " + offenders,
            offenders.isEmpty(),
        )
    }
}
