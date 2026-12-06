package io.novelia.app.ui.main.novelia.bookcard

import androidx.compose.runtime.Stable
import io.novelia.app.R
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.domain.novelia.NoveliaBookSummary
import io.novelia.app.domain.novelia.NoveliaTranslationProgress
import io.novelia.app.ui.main.bookshelf.BookShelfItem
import io.novelia.app.utils.GSON
import io.novelia.app.utils.fromJsonObject
import io.novelia.app.utils.splitNotBlank
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import splitties.init.appCtx

/** Lazy contentType values for Novelia book cards. */
object NoveliaBookCardContentType {
    const val WebList = "novelia-web-list"
    const val WenkuList = "novelia-wenku-list"
    const val WenkuGrid = "novelia-wenku-grid"
}

@Stable
data class WebBookCardTagPart(
    val text: String,
    /** Serialization/status segment rendered bold on the card tags line. */
    val isStatus: Boolean = false,
    /** Attention/warning tags render in error color on the card tags line. */
    val isAttention: Boolean = false,
)

@Stable
data class WebBookCardUi(
    val stableId: String,
    val titlePrimary: String,
    val titleSecondary: String?,
    val tagParts: ImmutableList<WebBookCardTagPart> = persistentListOf(),
    val metaLine: String,
    val progressLine: String? = null,
    val isFavorite: Boolean = false,
    val totalCharacters: Int? = null,
    val translation: NoveliaTranslationProgress? = null,
)

@Stable
data class WenkuBookCardUi(
    val stableId: String,
    val titlePrimary: String,
    val titleSecondary: String?,
    /** Grid title: Chinese preferred, Japanese fallback. */
    val gridTitle: String,
    val coverUrl: String?,
    val placeholderGlyph: String,
    val tagParts: ImmutableList<WebBookCardTagPart> = persistentListOf(),
    val progressLine: String? = null,
    val isFavorite: Boolean = false,
    val translation: NoveliaTranslationProgress? = null,
)

object NoveliaBookCardMapper {

    private val absoluteUpdateFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm")

    fun webFromSummary(
        summary: NoveliaBookSummary,
        nowMs: Long = System.currentTimeMillis(),
        progressLine: String? = null,
        isFavorite: Boolean = false,
    ): WebBookCardUi {
        val (primary, secondary) = bilingualTitles(summary.title, summary.titleZh)
        return WebBookCardUi(
            stableId = summary.stableId,
            titlePrimary = primary,
            titleSecondary = secondary,
            tagParts = buildTagParts(summary.status, summary.attentions, summary.tags),
            metaLine = buildMetaLine(summary.updatedAt, summary.total, nowMs),
            progressLine = progressLine,
            isFavorite = isFavorite,
            totalCharacters = summary.totalCharacters,
            translation = summary.translation,
        )
    }

    fun wenkuFromSummary(
        summary: NoveliaBookSummary,
        progressLine: String? = null,
        isFavorite: Boolean = false,
    ): WenkuBookCardUi {
        val (primary, secondary) = bilingualTitles(summary.title, summary.titleZh)
        val gridTitle = summary.titleZh?.takeIf { it.isNotBlank() }
            ?: primary
        return WenkuBookCardUi(
            stableId = summary.stableId,
            titlePrimary = primary,
            titleSecondary = secondary,
            gridTitle = gridTitle,
            coverUrl = summary.cover,
            placeholderGlyph = placeholderGlyph(gridTitle),
            tagParts = buildTagParts(summary.status, summary.attentions, summary.tags),
            progressLine = progressLine,
            isFavorite = isFavorite,
            translation = summary.translation,
        )
    }

    fun webFromShelfItem(
        item: BookShelfItem,
        nowMs: Long = System.currentTimeMillis(),
        showTags: Boolean = true,
        showCustomTags: Boolean = false,
        showSourceTags: Boolean = true,
        showWordCount: Boolean = false,
    ): WebBookCardUi {
        val vars = parseVariable(item.variable)
        val titleJp = vars[NoveliaBookMirror.VAR_TITLE_JP]?.takeIf { it.isNotBlank() }
            ?: item.name
        val titleZh = vars[NoveliaBookMirror.VAR_TITLE_ZH]?.takeIf { it.isNotBlank() }
        val status = vars[NoveliaBookMirror.VAR_STATUS]?.takeIf { it.isNotBlank() }
            ?: item.latestChapterTitle
        val attentions = vars[NoveliaBookMirror.VAR_ATTENTIONS]
            ?.splitNotBlank(",")
            ?.toList()
            .orEmpty()
        val tags = item.getDisplayTags(showCustomTags, showSourceTags, showWordCount)
        val (primary, secondary) = bilingualTitles(titleJp, titleZh)
        return WebBookCardUi(
            stableId = item.bookUrl,
            titlePrimary = primary,
            titleSecondary = secondary,
            tagParts = if (showTags) buildTagParts(status, attentions, tags) else persistentListOf(),
            metaLine = buildMetaLine(item.latestChapterTime, item.totalChapterNum, nowMs),
            progressLine = shelfProgressLine(item),
        )
    }

    fun wenkuFromShelfItem(
        item: BookShelfItem,
        showTags: Boolean = false,
        showCustomTags: Boolean = true,
        showSourceTags: Boolean = true,
        showWordCount: Boolean = true,
    ): WenkuBookCardUi {
        val vars = parseVariable(item.variable)
        val titleJp = vars[NoveliaBookMirror.VAR_TITLE_JP]?.takeIf { it.isNotBlank() }
            ?: item.name
        val titleZh = vars[NoveliaBookMirror.VAR_TITLE_ZH]?.takeIf { it.isNotBlank() }
        val (primary, secondary) = bilingualTitles(titleJp, titleZh)
        val gridTitle = titleZh?.takeIf { it.isNotBlank() } ?: primary
        return WenkuBookCardUi(
            stableId = item.bookUrl,
            titlePrimary = primary,
            titleSecondary = secondary,
            gridTitle = gridTitle,
            coverUrl = item.getDisplayCover(),
            placeholderGlyph = placeholderGlyph(gridTitle),
            tagParts = if (showTags) buildTagParts(null, emptyList(),
                item.getDisplayTags(showCustomTags, showSourceTags, showWordCount)) else persistentListOf(),
            progressLine = shelfProgressLine(item),
        )
    }

    /**
     * A2 + B3: Japanese primary above Chinese; missing Chinese → Japanese alone;
     * missing Japanese → Chinese alone as primary.
     */
    fun bilingualTitles(titleJp: String?, titleZh: String?): Pair<String, String?> {
        val jp = titleJp?.trim().orEmpty()
        val zh = titleZh?.trim().orEmpty()
        return when {
            jp.isNotEmpty() && zh.isNotEmpty() && zh != jp -> jp to zh
            jp.isNotEmpty() -> jp to null
            zh.isNotEmpty() -> zh to null
            else -> "" to null
        }
    }

    fun buildTagParts(
        status: String?,
        attentions: List<String>,
        keywords: List<String>,
    ): ImmutableList<WebBookCardTagPart> {
        val parts = ArrayList<WebBookCardTagPart>(1 + attentions.size + keywords.size)
        status?.trim()?.takeIf { it.isNotEmpty() }?.let {
            parts += WebBookCardTagPart(text = it, isStatus = true)
        }
        val seenAttentions = LinkedHashSet<String>()
        attentions.forEach { tag ->
            val trimmed = tag.trim()
            if (trimmed.isNotEmpty() && seenAttentions.add(trimmed)) {
                parts += WebBookCardTagPart(text = trimmed, isAttention = true)
            }
        }
        keywords.forEach { tag ->
            val trimmed = tag.trim()
            if (trimmed.isNotEmpty() && trimmed !in seenAttentions) {
                parts += WebBookCardTagPart(text = trimmed)
            }
        }
        return parts.toImmutableList()
    }

    fun formatTagsLine(parts: List<WebBookCardTagPart>): String =
        parts.joinToString(" / ") { it.text }

    fun buildMetaLine(updatedAt: Long?, total: Int?, nowMs: Long): String {
        val time = formatUpdateTime(updatedAt, nowMs)
        val chapters = total?.takeIf { it > 0 }?.let {
            localizedText(R.string.ui_msg_chapter_count, "$it chapters", it)
        }
        return listOfNotNull(time, chapters).joinToString(" · ")
    }

    /**
     * T3: relative while same calendar day; otherwise `yyyy/MM/dd HH:mm`.
     * Upstream `updateAt` is unix seconds; tolerate millis.
     */
    fun formatUpdateTime(updatedAt: Long?, nowMs: Long): String? {
        if (updatedAt == null || updatedAt <= 0L) return null
        val ts = normalizeEpochMs(updatedAt)
        if (!isSameDay(ts, nowMs)) {
            return absoluteUpdateFormatter.format(Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()))
        }
        val delta = (nowMs - ts).coerceAtLeast(0L)
        val seconds = TimeUnit.MILLISECONDS.toSeconds(delta)
        return when {
            seconds < 60 -> localizedText(
                R.string.ui_relative_seconds,
                "$seconds seconds ago",
                seconds,
            )
            seconds < 3600 -> localizedText(
                R.string.ui_relative_minutes,
                "${seconds / 60} minutes ago",
                seconds / 60,
            )
            else -> localizedText(
                R.string.ui_relative_hours,
                "${seconds / 3600} hours ago",
                seconds / 3600,
            )
        }
    }

    fun placeholderGlyph(title: String): String {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return localizedText(R.string.ui_cover_placeholder, "Book")
        return trimmed.take(2)
    }

    fun shelfProgressLine(item: BookShelfItem): String? {
        val title = item.durChapterTitle?.trim()?.takeIf { it.isNotEmpty() }
        if (title != null) {
            return localizedText(R.string.ui_reading_until_title, "Read to $title", title)
        }
        if (item.durChapterIndex > 0 || item.totalChapterNum > 0) {
            return localizedText(
                R.string.ui_reading_until_chapter,
                "Read to chapter ${item.durChapterIndex + 1}",
                item.durChapterIndex + 1,
            )
        }
        return null
    }

    fun normalizeEpochMs(raw: Long): Long =
        if (raw < 10_000_000_000L) raw * 1000L else raw

    private fun isSameDay(aMs: Long, bMs: Long): Boolean {
        val calA = Calendar.getInstance().apply { timeInMillis = aMs }
        val calB = Calendar.getInstance().apply { timeInMillis = bMs }
        return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
            calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
    }

    private fun localizedText(id: Int, fallback: String, vararg args: Any): String =
        runCatching { appCtx.getString(id, *args) }.getOrDefault(fallback)

    private fun parseVariable(variable: String?): Map<String, String> {
        if (variable.isNullOrBlank()) return emptyMap()
        return GSON.fromJsonObject<HashMap<String, String>>(variable).getOrNull().orEmpty()
    }
}

