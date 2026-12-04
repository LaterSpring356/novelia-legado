package io.novelia.app.ui.book.info

import android.content.res.Resources
import androidx.compose.runtime.Stable
import io.novelia.app.R
import io.novelia.app.data.entities.Book
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.ui.main.novelia.bookcard.NoveliaBookCardMapper
import io.novelia.app.utils.splitNotBlank
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import java.text.NumberFormat

@Stable
data class NoveliaWebDetailUi(
    val titlePrimary: String,
    val titleSecondary: String?,
    val author: String,
    val status: String?,
    val attentions: ImmutableList<String> = persistentListOf(),
    val keywords: ImmutableList<String> = persistentListOf(),
    val introZh: String?,
    val introJp: String?,
    val translationLine: String,
    val charCountLabel: String?,
    val visitsLabel: String?,
    val updateTimeLabel: String?,
    /** e.g. ★8.8k */
    val pointsStarLabel: String?,
    /** e.g. 8830 pt */
    val pointsPtLabel: String?,
    val chapterCountLabel: String?,
)

fun Book.toNoveliaWebDetailUiOrNull(
    resources: Resources,
    nowMs: Long = System.currentTimeMillis(),
): NoveliaWebDetailUi? {
    if (origin != NoveliaBookMirror.ORIGIN_WEB) return null
    val titleJp = getVariable(NoveliaBookMirror.VAR_TITLE_JP).takeIf { it.isNotBlank() } ?: name
    val titleZh = getVariable(NoveliaBookMirror.VAR_TITLE_ZH).takeIf { it.isNotBlank() }
    val (primary, secondary) = NoveliaBookCardMapper.bilingualTitles(titleJp, titleZh)
    val status = getVariable(NoveliaBookMirror.VAR_STATUS).takeIf { it.isNotBlank() }
        ?: latestChapterTitle?.takeIf { it.isNotBlank() }
    val attentions = getVariable(NoveliaBookMirror.VAR_ATTENTIONS)
        .splitNotBlank(",")
        .toList()
        .toImmutableList()
    val wordCountPattern = Regex(""".*?\d.*字$""")
    val keywords = getVariable(NoveliaBookMirror.VAR_KEYWORDS)
        .splitNotBlank(",")
        .toList()
        .ifEmpty {
            kind?.splitNotBlank(",", "\n")?.toList().orEmpty()
        }
        .filter { tag ->
            tag != status && !wordCountPattern.matches(tag.trim())
        }
        .toImmutableList()
    val introJp = getVariable(NoveliaBookMirror.VAR_INTRO_JP).takeIf { it.isNotBlank() }
    val introZh = getVariable(NoveliaBookMirror.VAR_INTRO_ZH).takeIf { it.isNotBlank() }
        ?: intro?.takeIf { it.isNotBlank() && it != introJp }
    val totalChars = getVariable(NoveliaBookMirror.VAR_TOTAL_CHARS).toIntOrNull()
    val points = getVariable(NoveliaBookMirror.VAR_POINTS).toIntOrNull()
    val visited = getVariable(NoveliaBookMirror.VAR_VISITED).toIntOrNull()
    val syncAt = getVariable(NoveliaBookMirror.VAR_SYNC_AT).toLongOrNull()
        ?: latestChapterTime.takeIf { it > 0L }
    val trJp = getVariable(NoveliaBookMirror.VAR_TR_JP).toIntOrNull() ?: 0
    val trBaidu = getVariable(NoveliaBookMirror.VAR_TR_BAIDU).toIntOrNull() ?: 0
    val trYoudao = getVariable(NoveliaBookMirror.VAR_TR_YOUDAO).toIntOrNull() ?: 0
    val trGpt = getVariable(NoveliaBookMirror.VAR_TR_GPT).toIntOrNull() ?: 0
    val trSakura = getVariable(NoveliaBookMirror.VAR_TR_SAKURA).toIntOrNull() ?: 0
    val chapterTotal = listOf(trJp, trBaidu, trYoudao, trGpt, trSakura).maxOrNull()?.coerceAtLeast(0)
        ?: 0
    val denom = chapterTotal.takeIf { it > 0 } ?: totalChapterNum.coerceAtLeast(0)
    return NoveliaWebDetailUi(
        titlePrimary = primary,
        titleSecondary = secondary,
        author = getRealAuthor().ifBlank { author },
        status = status,
        attentions = attentions,
        keywords = keywords,
        introZh = introZh,
        introJp = introJp,
        translationLine = buildTranslationLine(resources, denom, trJp, trBaidu, trYoudao, trGpt, trSakura),
        charCountLabel = totalChars?.takeIf { it > 0 }?.let { formatChars(resources, it) }
            ?: wordCount?.takeIf { it.isNotBlank() },
        visitsLabel = visited?.takeIf { it > 0 }?.let {
            resources.getString(R.string.ui_msg_view_count, it)
        },
        updateTimeLabel = NoveliaBookCardMapper.formatUpdateTime(syncAt, nowMs),
        pointsStarLabel = points?.takeIf { it > 0 }?.let { formatPointsStar(it) },
        pointsPtLabel = points?.takeIf { it > 0 }?.let { "$it pt" },
        chapterCountLabel = denom.takeIf { it > 0 }?.let {
            resources.getString(R.string.ui_msg_chapter_count, it)
        },
    )
}

private fun buildTranslationLine(
    resources: Resources,
    total: Int,
    jp: Int,
    baidu: Int,
    youdao: Int,
    gpt: Int,
    sakura: Int,
): String = resources.getString(
    R.string.ui_detail_translation_summary,
    total.coerceAtLeast(0),
    jp,
    sakura,
    gpt,
    youdao,
    baidu,
)

private fun formatPointsStar(points: Int): String {
    if (points < 1000) return "★$points"
    val text = String.format("%.1f", points / 1000.0).trimEnd('0').trimEnd('.')
    return "★${text}k"
}

private fun formatChars(resources: Resources, count: Int): String =
    resources.getString(
        R.string.ui_format_char_count,
        NumberFormat.getIntegerInstance(resources.configuration.locales[0]).format(count),
    )

