package io.novelia.app.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class HardcodedUiTextTest {

    @Test
    fun userFacingUiTextUsesStringResources() {
        val root = projectRoot()
        val uiRoot = File(root, "app/src/main/java/io/novelia/app/ui")
        val callPattern = Regex(
            "(?i)(toast|upMsg|ShowToast|ShowMessage|Snackbar|ToastRes|Text\\s*\\(|" +
                "title\\s*=|summary\\s*=|message\\s*=|label\\s*=|buttonText\\s*=|" +
                "contentDescription\\s*=|placeholder\\s*=|labelText\\s*=|" +
                "supportingText\\s*=|headline\\s*=)"
        )
        val stringDefaultPattern = Regex(":\\s*String\\s*=\\s*\"[^\"]*[\\u4e00-\\u9fff][^\"]*\"")
        val chineseLiteral = Regex("\"[^\"]*[\\u4e00-\\u9fff][^\"]*\"")

        val violations = uiRoot.walkTopDown()
            .filter { it.isFile && it.extension in setOf("kt", "java") }
            .flatMap { file ->
                file.readLines().asSequence().mapIndexedNotNull { index, line ->
                    val trimmed = line.trim()
                    if (trimmed.startsWith("//") || trimmed.startsWith("*") || trimmed.startsWith("/*")) {
                        return@mapIndexedNotNull null
                    }
                    if (trimmed.contains("paint.measureText(\"一\")")) {
                        return@mapIndexedNotNull null
                    }
                    val mustUseResource = callPattern.containsMatchIn(line) ||
                        stringDefaultPattern.containsMatchIn(line)
                    if (mustUseResource && chineseLiteral.containsMatchIn(line)) {
                        "${file.relativeTo(root).invariantSeparatorsPath}:${index + 1}: $trimmed"
                    } else {
                        null
                    }
                }
            }
            .toList()

        assertTrue(
            "User-facing UI text must use string resources:\n${violations.joinToString("\n")}",
            violations.isEmpty(),
        )
    }

    private fun projectRoot(): File {
        val workingDirectory = requireNotNull(System.getProperty("user.dir"))
        return generateSequence(File(workingDirectory)) { it.parentFile }
            .firstOrNull {
                File(it, "settings.gradle.kts").isFile || File(it, "settings.gradle").isFile
            }
            ?: error("Could not locate project root from $workingDirectory")
    }
}
