// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportIntegrityRulesTest {

    @Test
    fun `txt requires non-empty bytes`() {
        assertFalse(ExportIntegrityRules.isValidTxt(byteArrayOf()))
        assertTrue(ExportIntegrityRules.isValidTxt("chapter".toByteArray()))
    }

    @Test
    fun `epub requires zip local file signature`() {
        assertTrue(
            ExportIntegrityRules.isValidEpub(
                byteArrayOf('P'.code.toByte(), 'K'.code.toByte(), 3, 4, 0)
            )
        )
        assertFalse(
            ExportIntegrityRules.isValidEpub(
                byteArrayOf('P'.code.toByte(), 'K'.code.toByte(), 5, 6)
            )
        )
        assertFalse(ExportIntegrityRules.isValidEpub(byteArrayOf()))
    }

    @Test
    fun `missing image scan preserves only unreadable urls`() {
        val missing = ExportIntegrityRules.missingImages(
            imageUrls = listOf("a", "b", "c"),
            exists = { it != "b" },
        )
        assertEquals(setOf("b"), missing)
    }
}
