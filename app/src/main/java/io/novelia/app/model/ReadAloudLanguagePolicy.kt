package io.novelia.app.model

import io.novelia.app.R
import io.novelia.app.data.entities.Book
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.data.novelia.NoveliaWebLanguageMode
import io.novelia.app.data.novelia.WenkuVolumeBooks
import splitties.init.appCtx

/**
 * 朗读语言偏好（对照阅读模式）：跟随阅读语言模式主字段 / 只读中文 / 只读日文。
 */
enum class TtsReadLanguage(val wire: String) {
    Follow("follow"),
    Zh("zh"),
    Jp("jp");

    companion object {
        fun fromWire(value: String?): TtsReadLanguage =
            entries.firstOrNull { it.wire == value } ?: Follow
    }
}

/** 段落/目标语言（对照内容主辅字段的语种）。 */
enum class TtsLang {
    Zh,
    Jp;

    fun other(): TtsLang = if (this == Zh) Jp else Zh

    fun label(): String = appCtx.getString(
        if (this == Zh) R.string.read_language_chinese else R.string.read_language_japanese
    )
}

/**
 * 中日对照朗读语言策略：对照模式下 TTS 只读用户选定语言，跳过另一语言段落。
 *
 * 段落语言为结构化判定（BookContent.secondaryParagraphIndexes + 书的阅读语言模式
 * 推主辅方向），不做文本启发式。非 Novelia 书源无双语组装内容，恒不过滤。
 */
object ReadAloudLanguagePolicy {

    /** 书的双语语言模式；非 Novelia 书源或设置不可得时为 null（不过滤）。 */
    fun bookLanguageMode(book: Book?): NoveliaWebLanguageMode? {
        book ?: return null
        if (!NoveliaBookMirror.isNoveliaOrigin(book.origin)) return null
        return runCatching { WenkuVolumeBooks.readerSettingsOf(book).language }.getOrNull()
    }

    /** 语言模式的展示标签（如「中日」）；null 为空串。 */
    fun modeLabel(mode: NoveliaWebLanguageMode?): String = when (mode) {
        NoveliaWebLanguageMode.ZhJp -> appCtx.getString(R.string.ui_language_zh_jp)
        NoveliaWebLanguageMode.JpZh -> appCtx.getString(R.string.ui_language_jp_zh)
        NoveliaWebLanguageMode.Zh -> appCtx.getString(R.string.read_language_chinese)
        NoveliaWebLanguageMode.Jp -> appCtx.getString(R.string.read_language_japanese)
        null -> ""
    }

    /** 语言模式 × 用户偏好 → 目标朗读语言；null = 不做语言过滤（非双语内容）。 */
    fun resolveTarget(mode: NoveliaWebLanguageMode?, pref: TtsReadLanguage): TtsLang? {
        if (mode?.isBilingual != true) return null
        return when (pref) {
            TtsReadLanguage.Follow -> if (mode == NoveliaWebLanguageMode.ZhJp) TtsLang.Zh else TtsLang.Jp
            TtsReadLanguage.Zh -> TtsLang.Zh
            TtsReadLanguage.Jp -> TtsLang.Jp
        }
    }

    /** 段落是否进入朗读队列：非双语内容一律读；双语内容按目标语言过滤。 */
    fun shouldRead(
        isSecondaryParagraph: Boolean,
        mode: NoveliaWebLanguageMode?,
        pref: TtsReadLanguage,
    ): Boolean {
        val target = resolveTarget(mode, pref) ?: return true
        val primary = if (mode == NoveliaWebLanguageMode.ZhJp) TtsLang.Zh else TtsLang.Jp
        val paragraphLang = if (isSecondaryParagraph) primary.other() else primary
        return paragraphLang == target
    }
}
