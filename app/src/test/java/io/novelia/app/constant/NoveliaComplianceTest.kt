// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.constant

import org.junit.Assert.assertEquals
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
}
