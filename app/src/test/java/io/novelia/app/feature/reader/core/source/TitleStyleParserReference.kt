// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.feature.reader.core.source

/**
 * Test-only reference implementation retained from the retired View title parser.
 * Production title segmentation lives in [ReaderTitleSegmentation].
 */
object TitleStyleParserReference {

    fun getSegments(
        rawTitle: String,
        segType: Int,
        segDistance: Int,
        segFlag: String,
        scaling: Float,
    ): List<TitleSegmentReference> {
        if (rawTitle.isBlank()) return emptyList()

        val results = when (segType) {
            1 -> {
                if (segDistance <= 0 || segDistance >= rawTitle.length) {
                    listOf(rawTitle)
                } else {
                    listOf(rawTitle.take(segDistance), rawTitle.substring(segDistance))
                }
            }

            2, 3 -> {
                if (segFlag.isEmpty()) {
                    listOf(rawTitle)
                } else {
                    val regex = if (segType == 3) {
                        Regex("(?<=$segFlag)")
                    } else {
                        val flags = segFlag.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        val pattern = flags.joinToString("|") { Regex.escape(it) }
                        Regex("(?<=$pattern)")
                    }
                    rawTitle.split(regex).map { it.trim() }.filter { it.isNotEmpty() }
                }
            }

            else -> listOf(rawTitle)
        }

        return results.mapIndexed { index, text ->
            TitleSegmentReference(
                text = text,
                isMainTitle = index == 0,
                scale = if (index == 0) 1.0f else scaling,
            )
        }
    }
}

data class TitleSegmentReference(
    val text: String,
    val isMainTitle: Boolean,
    val scale: Float,
)