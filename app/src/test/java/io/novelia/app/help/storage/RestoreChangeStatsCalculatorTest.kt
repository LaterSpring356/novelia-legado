// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.storage

import org.junit.Assert.assertEquals
import org.junit.Test

class RestoreChangeStatsCalculatorTest {

    @Test
    fun `calculates added updated and deleted stable identities`() {
        val before = mapOf(
            "bookshelf" to """[
                {"bookUrl":"a","name":"旧A","durChapterIndex":1},
                {"bookUrl":"b","name":"B","durChapterIndex":2}
            ]""",
        )
        val after = mapOf(
            "bookshelf" to """[
                {"bookUrl":"a","name":"新A","durChapterIndex":3},
                {"bookUrl":"c","name":"C","durChapterIndex":4}
            ]""",
        )

        val stats = RestoreChangeStatsCalculator.calculate("bookshelf", before, after)

        assertEquals(1, stats.addedCount)
        assertEquals(1, stats.updatedCount)
        assertEquals(1, stats.deletedCount)
    }

    @Test
    fun `calculates preference key changes independently`() {
        val before = mapOf("settingsPrefs" to """{"a":1,"b":2}""")
        val after = mapOf("settingsPrefs" to """{"b":3,"c":4}""")

        val stats = RestoreChangeStatsCalculator.calculate("settings", before, after)

        assertEquals(1, stats.addedCount)
        assertEquals(1, stats.updatedCount)
        assertEquals(1, stats.deletedCount)
    }
}