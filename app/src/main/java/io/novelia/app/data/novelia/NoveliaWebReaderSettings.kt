package io.novelia.app.data.novelia

import android.content.res.Resources
import androidx.annotation.StringRes
import io.novelia.app.R
/**
 * Novelia Web reader display settings (aligned with n.novelia.cc).
 */
enum class NoveliaWebLanguageMode(val wire: String) {
    Jp("jp"),
    Zh("zh"),
    ZhJp("zh-jp"),
    JpZh("jp-zh");

    val isBilingual: Boolean
        get() = this == ZhJp || this == JpZh

    companion object {
        fun fromWire(value: String?): NoveliaWebLanguageMode =
            entries.firstOrNull { it.wire == value } ?: ZhJp
    }
}

enum class NoveliaWebTranslationMode(val wire: String) {
    /** Pick first available engine by order. */
    Priority("priority"),

    /** Stack all enabled engines under each paragraph. */
    Parallel("parallel");

    companion object {
        fun fromWire(value: String?): NoveliaWebTranslationMode =
            entries.firstOrNull { it.wire == value } ?: Priority
    }
}

enum class NoveliaWebEngine(
    val wire: String,
    val label: String,
    @StringRes val labelRes: Int? = null,
) {
    Sakura("sakura", "Sakura"),
    Gpt("gpt", "GPT"),
    Youdao("youdao", "有道", R.string.ui_engine_youdao),
    Baidu("baidu", "百度", R.string.ui_engine_baidu);

    companion object {
        val defaultOrder: List<NoveliaWebEngine> = listOf(Sakura, Gpt, Youdao, Baidu)

        fun fromWire(value: String): NoveliaWebEngine? =
            entries.firstOrNull { it.wire == value }

        fun parseOrder(raw: String?): List<NoveliaWebEngine> {
            if (raw.isNullOrBlank()) return defaultOrder
            val parsed = raw.split(',')
                .mapNotNull { fromWire(it.trim()) }
                .distinct()
            return if (parsed.isEmpty()) defaultOrder else parsed
        }

        fun encodeOrder(engines: List<NoveliaWebEngine>): String =
            engines.joinToString(",") { it.wire }
    }
}

data class NoveliaWebReaderSettings(
    val language: NoveliaWebLanguageMode = NoveliaWebLanguageMode.ZhJp,
    val translationMode: NoveliaWebTranslationMode = NoveliaWebTranslationMode.Priority,
    /** Ordered enabled engines; empty falls back to [NoveliaWebEngine.defaultOrder]. */
    val engines: List<NoveliaWebEngine> = NoveliaWebEngine.defaultOrder,
    val showTranslationSource: Boolean = false,
) {
    val effectiveEngines: List<NoveliaWebEngine>
        get() = engines.ifEmpty { NoveliaWebEngine.defaultOrder }

    /** 详情页摘要，例如「中日 · 优先 · Sakura,GPT」 */
    fun summaryLabel(resources: Resources): String {
        val lang = languageLabel(resources)
        if (language == NoveliaWebLanguageMode.Jp) return lang
        val mode = when (translationMode) {
            NoveliaWebTranslationMode.Priority ->
                resources.getString(R.string.translation_mode_priority)
            NoveliaWebTranslationMode.Parallel ->
                resources.getString(R.string.translation_mode_parallel)
        }
        val eng = effectiveEngines.joinToString(",") { engine ->
            engine.labelRes?.let(resources::getString) ?: engine.label
        }
        return "$lang · $mode · $eng"
    }

    /** 仅语言标签，例如「中日」 */
    fun languageLabel(resources: Resources): String = when (language) {
        NoveliaWebLanguageMode.Jp -> resources.getString(R.string.read_language_japanese)
        NoveliaWebLanguageMode.Zh -> resources.getString(R.string.read_language_chinese)
        NoveliaWebLanguageMode.ZhJp -> resources.getString(R.string.ui_language_zh_jp)
        NoveliaWebLanguageMode.JpZh -> resources.getString(R.string.ui_language_jp_zh)
    }

    companion object {
        val Default = NoveliaWebReaderSettings()
    }
}

