package io.novelia.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDailyReadTimesTest {

    @Test
    fun `fills missing days with zero and keeps order`() {
        val filled = fillDailyReadTimes(
            start = "2026-03-09",
            end = "2026-03-15",
            raw = mapOf(
                "2026-03-09" to 60_000L,
                "2026-03-12" to 120_000L,
                "2026-03-15" to 30_000L,
            ),
        )

        assertEquals(7, filled.size)
        assertEquals(
            listOf(
                "2026-03-09",
                "2026-03-10",
                "2026-03-11",
                "2026-03-12",
                "2026-03-13",
                "2026-03-14",
                "2026-03-15",
            ),
            filled.map(HomeDailyReadTime::date),
        )
        assertEquals(
            listOf(60_000L, 0L, 0L, 120_000L, 0L, 0L, 30_000L),
            filled.map(HomeDailyReadTime::readTimeMillis),
        )
    }

    @Test
    fun `spans month boundary`() {
        val filled = fillDailyReadTimes(
            start = "2026-02-26",
            end = "2026-03-04",
            raw = mapOf("2026-02-28" to 1L, "2026-03-01" to 2L),
        )

        assertEquals(
            listOf(
                "2026-02-26",
                "2026-02-27",
                "2026-02-28",
                "2026-03-01",
                "2026-03-02",
                "2026-03-03",
                "2026-03-04",
            ),
            filled.map(HomeDailyReadTime::date),
        )
        assertEquals(1L, filled[2].readTimeMillis)
        assertEquals(2L, filled[3].readTimeMillis)
        assertEquals(0L, filled.first().readTimeMillis)
        assertEquals(0L, filled.last().readTimeMillis)
    }

    @Test
    fun `returns empty when end is before start`() {
        assertTrue(
            fillDailyReadTimes(
                start = "2026-03-15",
                end = "2026-03-09",
                raw = mapOf("2026-03-10" to 1L),
            ).isEmpty(),
        )
    }
}