package io.novelia.app.ui.main.bookshelf

import org.junit.Assert.assertEquals
import org.junit.Test

class BookshelfGridMetricsTest {

    @Test
    fun `fixed columns and fixed cover preserve legacy sizing`() {
        val metrics = resolveBookshelfGridMetrics(
            availableWidthDp = 336f,
            configuredColumns = 3,
            configuredCoverWidthDp = 120,
            fixedColumns = true,
            fixedCoverWidth = true,
        )

        assertEquals(3, metrics.columns)
        assertEquals(99, metrics.coverWidthDp)
    }

    @Test
    fun `fixed columns and adaptive cover fill each lane`() {
        val metrics = resolveBookshelfGridMetrics(
            availableWidthDp = 336f,
            configuredColumns = 2,
            configuredCoverWidthDp = 120,
            fixedColumns = true,
            fixedCoverWidth = false,
        )

        assertEquals(2, metrics.columns)
        assertEquals(156, metrics.coverWidthDp)
    }

    @Test
    fun `adaptive columns derive from configured cover width`() {
        val metrics = resolveBookshelfGridMetrics(
            availableWidthDp = 336f,
            configuredColumns = 3,
            configuredCoverWidthDp = 120,
            fixedColumns = false,
            fixedCoverWidth = true,
        )

        assertEquals(2, metrics.columns)
        assertEquals(120, metrics.coverWidthDp)
    }

    @Test
    fun `adaptive columns and adaptive cover remain valid`() {
        val metrics = resolveBookshelfGridMetrics(
            availableWidthDp = 336f,
            configuredColumns = 4,
            configuredCoverWidthDp = 120,
            fixedColumns = false,
            fixedCoverWidth = false,
        )

        assertEquals(2, metrics.columns)
        assertEquals(156, metrics.coverWidthDp)
    }

    @Test
    fun `wide adaptive grid keeps configured cover width`() {
        val metrics = resolveBookshelfGridMetrics(
            availableWidthDp = 800f,
            configuredColumns = 7,
            configuredCoverWidthDp = 120,
            fixedColumns = false,
            fixedCoverWidth = true,
        )

        assertEquals(5, metrics.columns)
        assertEquals(120, metrics.coverWidthDp)
    }

    @Test
    fun `narrow fixed grid clamps cover to a positive width`() {
        val metrics = resolveBookshelfGridMetrics(
            availableWidthDp = 156f,
            configuredColumns = 5,
            configuredCoverWidthDp = 120,
            fixedColumns = true,
            fixedCoverWidth = true,
        )

        assertEquals(5, metrics.columns)
        assertEquals(17, metrics.coverWidthDp)
    }
    @Test
    fun `immersive grid uses 1dp spacing and square cover width`() {
        val metrics = resolveBookshelfGridMetrics(
            availableWidthDp = 336f,
            configuredColumns = 3,
            configuredCoverWidthDp = 120,
            fixedColumns = true,
            fixedCoverWidth = true,
            immersive = true,
        )

        assertEquals(3, metrics.columns)
        assertEquals(111, metrics.coverWidthDp)
    }

    @Test
    fun `immersive adaptive columns do not reserve cover padding`() {
        val metrics = resolveBookshelfGridMetrics(
            availableWidthDp = 336f,
            configuredColumns = 3,
            configuredCoverWidthDp = 120,
            fixedColumns = false,
            fixedCoverWidth = true,
            immersive = true,
        )

        assertEquals(2, metrics.columns)
        assertEquals(120, metrics.coverWidthDp)
    }
}
