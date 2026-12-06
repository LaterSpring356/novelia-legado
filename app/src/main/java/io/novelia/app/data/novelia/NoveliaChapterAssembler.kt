package io.novelia.app.data.novelia

import kotlinx.serialization.Serializable

/**
 * Multi-track chapter body from Novelia Web API.
 * [jp] is always the Japanese source paragraphs.
 */
@Serializable
data class NoveliaChapterTracks(
    val jp: List<String> = emptyList(),
    val sakura: List<String> = emptyList(),
    val gpt: List<String> = emptyList(),
    val youdao: List<String> = emptyList(),
    val baidu: List<String> = emptyList(),
    val titleJp: String? = null,
    val titleZh: String? = null,
) {
    fun track(engine: NoveliaWebEngine): List<String> = when (engine) {
        NoveliaWebEngine.Sakura -> sakura
        NoveliaWebEngine.Gpt -> gpt
        NoveliaWebEngine.Youdao -> youdao
        NoveliaWebEngine.Baidu -> baidu
    }

    fun availableEngines(order: List<NoveliaWebEngine>): List<NoveliaWebEngine> =
        order.filter { engine -> track(engine).any { it.isNotBlank() } }

    fun firstAvailableEngine(order: List<NoveliaWebEngine>): NoveliaWebEngine? =
        availableEngines(order).firstOrNull()

    fun hasUsableTranslation(order: List<NoveliaWebEngine>): Boolean =
        firstAvailableEngine(order) != null

    val logicalParagraphCount: Int
        get() = maxOf(
            jp.size,
            sakura.size,
            gpt.size,
            youdao.size,
            baidu.size,
        )
}

/**
 * Invisible marker prefix for secondary (muted) lines in assembled reader text.
 * Stripped during layout; used for weak contrast styling.
 */
const val NOVELIA_SECONDARY_MARK = "\uE000"

object NoveliaChapterAssembler {

    fun assemble(
        tracks: NoveliaChapterTracks,
        settings: NoveliaWebReaderSettings,
    ): AssembledChapter {
        val engines = settings.effectiveEngines
        val zhTracks: List<Pair<NoveliaWebEngine, List<String>>> = when (settings.translationMode) {
            NoveliaWebTranslationMode.Priority -> {
                val engine = tracks.firstAvailableEngine(engines)
                if (engine == null) emptyList()
                else listOf(engine to tracks.track(engine))
            }
            NoveliaWebTranslationMode.Parallel -> {
                tracks.availableEngines(engines).map { it to tracks.track(it) }
            }
        }
        val hasZh = zhTracks.isNotEmpty()
        val groups: List<List<String>> = when (settings.language) {
            NoveliaWebLanguageMode.Jp -> tracks.jp.map { listOf(NoveliaBilingualText.stripLeadingIndent(it)) }
            NoveliaWebLanguageMode.Zh -> {
                val zh = if (!hasZh) tracks.jp else zhTracks.first().second
                zh.map { listOf(NoveliaBilingualText.stripLeadingIndent(it)) }
            }
            NoveliaWebLanguageMode.ZhJp -> assembleBilingualGroups(
                primaryZh = true,
                jp = tracks.jp,
                zhTracks = zhTracks,
                showSource = settings.showTranslationSource,
            )
            NoveliaWebLanguageMode.JpZh -> assembleBilingualGroups(
                primaryZh = false,
                jp = tracks.jp,
                zhTracks = zhTracks,
                showSource = settings.showTranslationSource,
            )
        }
        val text = groups.joinToString("\n") { it.joinToString("\n") }
        val starts = IntArray(groups.size)
        var offset = 0
        groups.forEachIndexed { index, group ->
            starts[index] = offset
            offset += group.joinToString("\n").length
            if (index < groups.lastIndex) offset += 1
        }
        return AssembledChapter(
            text = text,
            title = displayTitle(tracks, settings.language, engines = engines),
            logicalParagraphCount = tracks.logicalParagraphCount,
            logicalStarts = starts,
            usedZhEngines = zhTracks.map { it.first },
            fellBackToJp = settings.language != NoveliaWebLanguageMode.Jp && !hasZh,
            bilingual = settings.language.isBilingual && hasZh,
        )
    }

    fun displayTitle(
        tracks: NoveliaChapterTracks,
        language: NoveliaWebLanguageMode,
        fallbackJp: String? = null,
        fallbackZh: String? = null,
        engines: List<NoveliaWebEngine> = NoveliaWebEngine.defaultOrder,
    ): String {
        return NoveliaChapterTitles.readerDisplayTitle(
            jp = tracks.titleJp?.takeIf { it.isNotBlank() } ?: fallbackJp,
            zh = tracks.titleZh?.takeIf { it.isNotBlank() } ?: fallbackZh,
            language = language,
            hasJpBody = tracks.jp.any { it.isNotBlank() },
            hasZhBody = tracks.hasUsableTranslation(engines),
        )
    }

    fun logicalIndexAt(charPos: Int, logicalStarts: IntArray): Int {
        if (logicalStarts.isEmpty()) return 0
        val pos = charPos.coerceAtLeast(0)
        var index = 0
        for (i in logicalStarts.indices) {
            if (logicalStarts[i] <= pos) index = i else break
        }
        return index
    }

    fun charPosForLogicalIndex(logicalIndex: Int, logicalStarts: IntArray): Int {
        if (logicalStarts.isEmpty()) return 0
        val i = logicalIndex.coerceIn(0, logicalStarts.lastIndex)
        return logicalStarts[i]
    }

    private fun assembleBilingualGroups(
        primaryZh: Boolean,
        jp: List<String>,
        zhTracks: List<Pair<NoveliaWebEngine, List<String>>>,
        showSource: Boolean,
    ): List<List<String>> {
        if (zhTracks.isEmpty()) {
            return jp.map { listOf(NoveliaBilingualText.stripLeadingIndent(it)) }
        }
        val count = maxOf(jp.size, zhTracks.maxOf { it.second.size })
        return List(count) { i ->
            val jpText = jp.getOrNull(i)
                ?.let { NoveliaBilingualText.stripLeadingIndent(it) }
                ?.takeIf { it.isNotBlank() }
            val zhLines = zhTracks.mapNotNull { (engine, paras) ->
                val text = paras.getOrNull(i)
                    ?.let { NoveliaBilingualText.stripLeadingIndent(it) }
                    ?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                if (showSource) "$text 〔${engine.label}〕" else text
            }
            buildList {
                if (primaryZh) {
                    if (zhLines.isNotEmpty()) {
                        zhLines.forEachIndexed { index, line ->
                            add(if (index == 0) line else secondary(line))
                        }
                        jpText?.let { add(secondary(it)) }
                    } else {
                        // No Chinese at this index — show Japanese as primary, no placeholder.
                        jpText?.let { add(it) }
                    }
                } else {
                    if (jpText != null) {
                        add(jpText)
                        zhLines.forEach { add(secondary(it)) }
                    } else {
                        // No Japanese at this index — show Chinese as primary, no placeholder.
                        zhLines.forEachIndexed { index, line ->
                            add(if (index == 0) line else secondary(line))
                        }
                    }
                }
            }
        }.filter { it.isNotEmpty() }
    }

    private fun secondary(text: String): String = NOVELIA_SECONDARY_MARK + text
}

data class AssembledChapter(
    val text: String,
    val title: String,
    val logicalParagraphCount: Int,
    val logicalStarts: IntArray,
    val usedZhEngines: List<NoveliaWebEngine>,
    val fellBackToJp: Boolean,
    val bilingual: Boolean,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AssembledChapter) return false
        return text == other.text &&
            title == other.title &&
            logicalParagraphCount == other.logicalParagraphCount &&
            logicalStarts.contentEquals(other.logicalStarts) &&
            usedZhEngines == other.usedZhEngines &&
            fellBackToJp == other.fellBackToJp &&
            bilingual == other.bilingual
    }

    override fun hashCode(): Int {
        var result = text.hashCode()
        result = 31 * result + title.hashCode()
        result = 31 * result + logicalParagraphCount
        result = 31 * result + logicalStarts.contentHashCode()
        result = 31 * result + usedZhEngines.hashCode()
        result = 31 * result + fellBackToJp.hashCode()
        result = 31 * result + bilingual.hashCode()
        return result
    }
}

