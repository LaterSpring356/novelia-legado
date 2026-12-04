package io.novelia.app.data.novelia

import io.novelia.app.data.entities.BookChapter

/**
 * Resolves Novelia chapter JP/ZH titles for TOC and reader chrome.
 * Prefers dedicated variables, then [BookChapter.tag] (ZH) / [BookChapter.title] (JP).
 */
object NoveliaChapterTitles {

    fun rawJp(chapter: BookChapter): String {
        return chapter.getVariable(NoveliaBookMirror.VAR_CHAPTER_TITLE_JP)
            .takeIf { it.isNotBlank() }
            ?: chapter.title
    }

    fun rawZh(chapter: BookChapter): String? {
        return chapter.getVariable(NoveliaBookMirror.VAR_CHAPTER_TITLE_ZH)
            .takeIf { it.isNotBlank() }
            ?: chapter.tag?.takeIf { it.isNotBlank() }
    }

    /**
     * Primary + optional secondary line for TOC, following [language] display mode.
     */
    fun tocTitles(
        chapter: BookChapter,
        language: NoveliaWebLanguageMode,
    ): Pair<String, String?> {
        return layout(rawJp(chapter), rawZh(chapter), language)
    }

    fun layout(
        jp: String,
        zh: String?,
        language: NoveliaWebLanguageMode,
        hasJpBody: Boolean = true,
        hasZhBody: Boolean = true,
    ): Pair<String, String?> {
        val jpLine = firstLine(jp)
        val zhLine = firstLine(zh)
        return when (language) {
            NoveliaWebLanguageMode.Jp -> jpLine to null
            NoveliaWebLanguageMode.Zh -> zhLine.ifBlank { jpLine } to null
            NoveliaWebLanguageMode.ZhJp -> when {
                zhLine.isNotBlank() && jpLine.isNotBlank() && zhLine != jpLine && hasJpBody ->
                    zhLine to jpLine
                else -> zhLine.ifBlank { jpLine } to null
            }
            NoveliaWebLanguageMode.JpZh -> when {
                jpLine.isNotBlank() && zhLine.isNotBlank() && zhLine != jpLine && hasZhBody ->
                    jpLine to zhLine
                else -> jpLine.ifBlank { zhLine } to null
            }
        }
    }

    /**
     * In-page / chrome title. Bilingual modes join with a secondary mark.
     */
    fun readerDisplayTitle(
        jp: String?,
        zh: String?,
        language: NoveliaWebLanguageMode,
        hasJpBody: Boolean = true,
        hasZhBody: Boolean = true,
    ): String {
        val (primary, secondary) = layout(
            jp = jp.orEmpty(),
            zh = zh,
            language = language,
            hasJpBody = hasJpBody,
            hasZhBody = hasZhBody,
        )
        return if (secondary.isNullOrBlank() || secondary == primary) {
            primary
        } else {
            "$primary\n$NOVELIA_SECONDARY_MARK$secondary"
        }
    }

    fun primaryLine(displayTitle: String): String {
        return displayTitle.lineSequence()
            .map { it.replace(NOVELIA_SECONDARY_MARK, "").trim() }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
    }

    private fun firstLine(value: String?): String {
        if (value.isNullOrBlank()) return ""
        return value.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
    }

    fun hasBilingualData(chapter: BookChapter): Boolean {
        if (chapter.isVolume) return true
        val zh = rawZh(chapter)
        val jp = rawJp(chapter)
        return !zh.isNullOrBlank() && zh != jp && jp.isNotBlank()
    }
}

