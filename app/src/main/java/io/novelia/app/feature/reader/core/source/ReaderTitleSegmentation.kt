package io.novelia.app.feature.reader.core.source

/** Persisted title options, captured once for a pagination pass. */
data class ReaderTitleSegmentation(
    val type: Int = 0,
    val distance: Int = 4,
    val delimiter: String = "",
    val subtitleScale: Float = 1f,
    /** 辅字标记（Novelia 双语辅标题行前缀）；null = 本书源不使用。 */
    val secondaryMark: String? = null,
    /** 标记行字号缩放（secondaryTextSize/textSize，作用于标题字号底座）。 */
    val secondaryScale: Float = 1f,
) {
    fun blocks(title: String): List<ReaderChapterSourceBlock.Text> {
        var position = 0
        val mark = secondaryMark
        return title.split('\n').map(String::trim).filter(String::isNotBlank).flatMap { rawLine ->
            // 标记行整行走辅字样式（旧 TextChapterLayout 对标记段忽略 titleSegScaling）；
            // 标记可能独立成「空行」（只剩标记），剥掉后按空行丢弃。
            val marked = mark != null && rawLine.contains(mark)
            val line = if (marked) rawLine.replace(mark, "").trim() else rawLine
            if (marked && line.isEmpty()) return@flatMap emptyList()
            split(line).mapIndexed { index, text ->
                ReaderChapterSourceBlock.Text(
                    value = text,
                    chapterPosition = position,
                    isTitle = true,
                    fontSizeScale = when {
                        marked -> secondaryScale
                        index > 0 -> subtitleScale
                        else -> 1f
                    },
                    isSubtitle = index > 0 || marked,
                    isMarked = marked,
                ).also { position += text.length + 1 }
            }
        }
    }

    private fun split(title: String): List<String> = when (type) {
        1 -> if (distance in 1 until title.length) {
            listOf(title.take(distance), title.substring(distance))
        } else listOf(title)
        2, 3 -> {
            val pattern = if (type == 3) delimiter else delimiter.split(',')
                .map(String::trim).filter(String::isNotEmpty).joinToString("|", transform = Regex::escape)
            if (pattern.isEmpty()) listOf(title) else {
                // A malformed imported expression must not make the chapter unreadable.
                val regex = runCatching { Regex("(?<=$pattern)") }.getOrNull()
                if (regex == null) listOf(title) else title.split(regex)
                    .map(String::trim).filter(String::isNotEmpty)
            }
        }
        else -> listOf(title)
    }
}
