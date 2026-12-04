package io.novelia.app.data.novelia

import android.content.Context.MODE_PRIVATE
import androidx.core.content.edit
import splitties.init.appCtx

/**
 * Persists Novelia Web reader display settings by [bookUrl], independent of bookshelf
 * membership. Not-shelf books are wiped on startup, so Book.readConfig alone is not enough.
 */
object NoveliaWebReaderSettingsStore {

    private const val PREFS = "novelia_web_reader_settings"
    private const val DEFAULT_LANGUAGE = "default_language"

    private val sp get() = appCtx.getSharedPreferences(PREFS, MODE_PRIVATE)

    fun defaultLanguage(): NoveliaWebLanguageMode =
        NoveliaWebLanguageMode.fromWire(sp.getString(DEFAULT_LANGUAGE, null))

    fun saveDefaultLanguage(language: NoveliaWebLanguageMode) {
        sp.edit { putString(DEFAULT_LANGUAGE, language.wire) }
    }

    fun load(bookUrl: String): NoveliaWebReaderSettings? {
        if (bookUrl.isBlank()) return null
        val raw = sp.getString(bookUrl, null) ?: return null
        return decode(raw)
    }

    fun save(bookUrl: String, settings: NoveliaWebReaderSettings) {
        if (bookUrl.isBlank()) return
        sp.edit {
            putString(bookUrl, encode(settings))
        }
    }

    private fun encode(settings: NoveliaWebReaderSettings): String {
        return listOf(
            settings.language.wire,
            settings.translationMode.wire,
            NoveliaWebEngine.encodeOrder(settings.effectiveEngines),
            if (settings.showTranslationSource) "1" else "0",
        ).joinToString("\u0001")
    }

    private fun decode(raw: String): NoveliaWebReaderSettings? {
        val parts = raw.split('\u0001')
        if (parts.size < 3) return null
        return NoveliaWebReaderSettings(
            language = NoveliaWebLanguageMode.fromWire(parts.getOrNull(0)),
            translationMode = NoveliaWebTranslationMode.fromWire(parts.getOrNull(1)),
            engines = NoveliaWebEngine.parseOrder(parts.getOrNull(2)),
            showTranslationSource = parts.getOrNull(3) == "1",
        )
    }
}

