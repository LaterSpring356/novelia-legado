// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.constant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoveliaComplianceTest {
    private val repository = "https://github.com/example/novelia/"

    @Test
    fun `release versions link to their matching source tag`() {
        assertEquals(
            "https://github.com/example/novelia/tree/3.27.0",
            NoveliaCompliance.sourceCodeUrl(repository, "3.27.0"),
        )
        assertEquals(
            "https://github.com/example/novelia/tree/3.27.0-beta.2",
            NoveliaCompliance.sourceCodeUrl(repository, "3.27.0-beta.2"),
        )
    }

    @Test
    fun `development versions link to the repository root`() {
        assertEquals(
            "https://github.com/example/novelia",
            NoveliaCompliance.sourceCodeUrl(repository, "3.27.0_debug"),
        )
        assertEquals(
            "https://github.com/example/novelia",
            NoveliaCompliance.sourceCodeUrl(repository, "3.27.0-noR8"),
        )
        assertEquals(
            "",
            NoveliaCompliance.sourceCodeUrl("", "3.27.0"),
        )
    }

    @Test
    fun `release feed and semantic version comparison use the product line`() {
        assertEquals(
            "https://github.com/example/novelia/releases",
            NoveliaCompliance.releasesUrl(repository),
        )
        assertTrue(NoveliaCompliance.isNewerVersion("0.1.0-beta.12", "0.1.0-beta.11"))
        assertTrue(NoveliaCompliance.isNewerVersion("0.1.0", "0.1.0-beta.12"))
        assertTrue(NoveliaCompliance.isNewerVersion("0.2.0-beta.1", "0.1.9"))
        assertFalse(NoveliaCompliance.isNewerVersion("0.1.0-beta.11", "0.1.0-beta.11"))
        assertFalse(NoveliaCompliance.isNewerVersion("0.1.0-beta.10", "0.1.0-beta.11"))
        assertFalse(NoveliaCompliance.isNewerVersion("0.0.9", "0.1.0-beta.11"))
        assertFalse(NoveliaCompliance.isNewerVersion("0.1.0", "0.1.0_debug"))
        assertFalse(NoveliaCompliance.isNewerVersion("not-a-release", "0.1.0"))
    }
}
