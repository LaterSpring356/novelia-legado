package io.novelia.app.ui.main.bookshelf

import kotlin.math.roundToInt

internal const val BOOKSHELF_GRID_SPACING_DP = 8
internal const val BOOKSHELF_GRID_COVER_PADDING_DP = 4
internal const val BOOKSHELF_GRID_IMMERSIVE_SPACING_DP = 1

internal data class BookshelfGridMetrics(
    val columns: Int,
    val coverWidthDp: Int,
)

internal fun bookshelfGridAdaptiveMinWidthDp(
    configuredCoverWidthDp: Int,
    immersive: Boolean = false,
): Int = configuredCoverWidthDp.coerceAtLeast(1) +
        if (immersive) 0 else 2 * BOOKSHELF_GRID_COVER_PADDING_DP

/**
 * 书架网格的纯尺寸换算，口径必须与 Compose 侧一致：
 * - 关闭固定列数时，列数按封面设置宽度 + 卡片左右各 4dp 推出；
 * - 关闭固定封面宽度时，封面铺满列宽；
 * - 固定封面宽度时，封面宽度不超过设置值。
 */
internal fun resolveBookshelfGridMetrics(
    availableWidthDp: Float,
    configuredColumns: Int,
    configuredCoverWidthDp: Int,
    fixedColumns: Boolean,
    fixedCoverWidth: Boolean,
    immersive: Boolean = false,
): BookshelfGridMetrics {
    val spacing = if (immersive) BOOKSHELF_GRID_IMMERSIVE_SPACING_DP.toFloat()
    else BOOKSHELF_GRID_SPACING_DP.toFloat()
    val coverPadding = if (immersive) 0 else BOOKSHELF_GRID_COVER_PADDING_DP
    val minCellWidth = bookshelfGridAdaptiveMinWidthDp(configuredCoverWidthDp, immersive).toFloat()
    val columns = if (fixedColumns) {
        configuredColumns.coerceAtLeast(1)
    } else {
        ((availableWidthDp + spacing) / (minCellWidth + spacing))
            .toInt()
            .coerceAtLeast(1)
    }
    val cellWidth = (availableWidthDp - (columns - 1) * spacing) / columns
    val filledCoverWidth = (cellWidth - 2 * coverPadding)
        .roundToInt()
        .coerceAtLeast(1)
    return BookshelfGridMetrics(
        columns = columns,
        coverWidthDp = if (fixedCoverWidth) {
            minOf(filledCoverWidth, configuredCoverWidthDp)
        } else {
            filledCoverWidth
        },
    )
}
