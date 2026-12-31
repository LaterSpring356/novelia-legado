// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.storage

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupZipExtractorTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `extracts safe nested files`() {
        val zip = zipOf("bookshelf.json" to "[]", "nested/theme.json" to "{}")
        val target = folder.newFolder("target")

        val files = BackupZipExtractor.extract(ByteArrayInputStream(zip), target)

        assertEquals(2, files.size)
        assertEquals("[]", File(target, "bookshelf.json").readText())
        assertEquals("{}", File(target, "nested/theme.json").readText())
    }

    @Test
    fun `rejects traversal absolute duplicate and invalid entry names`() {
        val target = folder.newFolder("target")
        listOf("../outside.txt", "/absolute.txt", "C:\\evil.txt", "D:relative.txt").forEach { entry ->
            assertThrows(IllegalStateException::class.java) {
                BackupZipExtractor.extract(ByteArrayInputStream(zipOf(entry to "bad")), target)
            }
        }
        assertThrows(IllegalStateException::class.java) {
            BackupZipExtractor.extract(
                ByteArrayInputStream(zipOf("a.txt" to "1", "./a.txt" to "2")),
                target,
            )
        }
        assertThrows(IllegalStateException::class.java) {
            BackupZipExtractor.extract(
                ByteArrayInputStream(zipOf("A.txt" to "1", "a.txt" to "2")),
                target,
            )
        }
        assertFalse(File(folder.root, "outside.txt").exists())
    }

    @Test
    fun `enforces entry count and byte limits`() {
        val target = folder.newFolder("target")
        assertThrows(IllegalStateException::class.java) {
            BackupZipExtractor.extract(
                ByteArrayInputStream(zipOf("1.txt" to "1", "2.txt" to "2", "3.txt" to "3")),
                target,
                BackupZipExtractor.Limits(maxEntryCount = 2),
            )
        }
        assertThrows(IllegalStateException::class.java) {
            BackupZipExtractor.extract(
                ByteArrayInputStream(zipOf("1.txt" to "1234", "2.txt" to "5678")),
                target,
                BackupZipExtractor.Limits(maxEntryBytes = 10, maxTotalBytes = 6),
            )
        }
    }

    @Test
    fun `rejects empty or non-zip input and validate does not write files`() {
        val target = folder.newFolder("target")
        assertThrows(IllegalStateException::class.java) {
            BackupZipExtractor.extract(ByteArrayInputStream("not a zip".toByteArray()), target)
        }
        assertThrows(IllegalStateException::class.java) {
            BackupZipExtractor.extract(ByteArrayInputStream(zipOf()), target)
        }

        val valid = zipOf("bookshelf.json" to "[]")
        assertTrue(BackupZipExtractor.validate(ByteArrayInputStream(valid)))
        assertFalse(BackupZipExtractor.validate(ByteArrayInputStream(zipOf("../bad.txt" to "x"))))
        assertFalse(BackupZipExtractor.validate(ByteArrayInputStream(zipOf())))
    }

    @Test
    fun `propagates cancellation`() {
        val zip = zipOf("a.txt" to "1", "b.txt" to "2")
        val target = folder.newFolder("cancelled")
        var checks = 0
        assertThrows(CancellationException::class.java) {
            BackupZipExtractor.extract(
                input = ByteArrayInputStream(zip),
                targetDir = target,
                checkCancelled = {
                    if (++checks >= 2) throw CancellationException("cancelled")
                },
            )
        }
    }

    private fun zipOf(vararg entries: Pair<String, String>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }
}