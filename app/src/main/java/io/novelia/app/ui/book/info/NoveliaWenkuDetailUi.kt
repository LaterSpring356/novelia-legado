package io.novelia.app.ui.book.info

import android.content.res.Resources
import androidx.compose.runtime.Stable
import io.novelia.app.R
import io.novelia.app.data.entities.Book
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.data.novelia.WenkuVolumeBooks
import io.novelia.app.data.novelia.WenkuVolumeStorage
import io.novelia.app.ui.main.novelia.bookcard.NoveliaBookCardMapper
import io.novelia.app.utils.splitNotBlank
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@Stable
data class NoveliaWenkuVolumeUi(
    val asin: String,
    val title: String,
    /** 列表缩略图 */
    val cover: String?,
    /** 预览高清；缺省回退 cover */
    val coverHires: String? = null,
    /** 本地 EPUB 已缓存，可离线打开 */
    val isCached: Boolean = false,
) {
    val previewCover: String?
        get() = coverHires?.takeIf { it.isNotBlank() } ?: cover?.takeIf { it.isNotBlank() }
}

@Stable
data class NoveliaWenkuDetailUi(
    val titlePrimary: String,
    val titleSecondary: String?,
    val author: String,
    val artist: String?,
    val coverPath: String?,
    val intro: String?,
    val keywords: ImmutableList<String> = persistentListOf(),
    val levelLabel: String?,
    val publisherLabel: String?,
    val updateTimeLabel: String?,
    val visitsLabel: String?,
    val webIds: ImmutableList<String> = persistentListOf(),
    val volumes: ImmutableList<NoveliaWenkuVolumeUi> = persistentListOf(),
    val volumeCountLabel: String?,
)

fun Book.toNoveliaWenkuDetailUiOrNull(
    resources: Resources,
    nowMs: Long = System.currentTimeMillis(),
): NoveliaWenkuDetailUi? {
    if (origin != NoveliaBookMirror.ORIGIN_WENKU) return null
    val novelId = NoveliaBookMirror.parseWenkuBookUrl(bookUrl)
    val titleJp = getVariable(NoveliaBookMirror.VAR_TITLE_JP).takeIf { it.isNotBlank() } ?: name
    val titleZh = getVariable(NoveliaBookMirror.VAR_TITLE_ZH).takeIf { it.isNotBlank() }
    val (primary, secondary) = NoveliaBookCardMapper.bilingualTitles(titleJp, titleZh)
    val keywords = getVariable(NoveliaBookMirror.VAR_KEYWORDS)
        .splitNotBlank(",")
        .toList()
        .ifEmpty { kind?.splitNotBlank(",", "\n")?.toList().orEmpty() }
        .toImmutableList()
    val publisher = getVariable(NoveliaBookMirror.VAR_PUBLISHER).takeIf { it.isNotBlank() }
    val imprint = getVariable(NoveliaBookMirror.VAR_IMPRINT).takeIf { it.isNotBlank() }
    val publisherLabel = listOfNotNull(publisher, imprint)
        .distinct()
        .joinToString(" / ")
        .takeIf { it.isNotBlank() }
    val syncAt = getVariable(NoveliaBookMirror.VAR_SYNC_AT).toLongOrNull()
        ?: latestChapterTime.takeIf { it > 0L }
    val visited = getVariable(NoveliaBookMirror.VAR_VISITED).toIntOrNull()
    val volumes = WenkuVolumeStorage.decode(getVariable(NoveliaBookMirror.VAR_WENKU_VOLUMES))
        .map { volume ->
            val filename = volume.filename?.takeIf { it.isNotBlank() }
            NoveliaWenkuVolumeUi(
                asin = volume.asin,
                title = volume.title,
                cover = volume.cover,
                coverHires = volume.coverHires,
                isCached = novelId != null && filename != null &&
                    WenkuVolumeBooks.isEpubReadyForCurrentSettings(this@toNoveliaWenkuDetailUiOrNull, filename),
            )
        }
        .toImmutableList()
    return NoveliaWenkuDetailUi(
        titlePrimary = primary,
        titleSecondary = secondary,
        author = getRealAuthor().ifBlank { author },
        artist = getVariable(NoveliaBookMirror.VAR_ARTISTS).takeIf { it.isNotBlank() },
        coverPath = getDisplayCover(),
        intro = getVariable(NoveliaBookMirror.VAR_INTRO_ZH).takeIf { it.isNotBlank() }
            ?: intro?.takeIf { it.isNotBlank() },
        keywords = keywords,
        levelLabel = getVariable(NoveliaBookMirror.VAR_LEVEL).takeIf { it.isNotBlank() },
        publisherLabel = publisherLabel,
        updateTimeLabel = NoveliaBookCardMapper.formatUpdateTime(syncAt, nowMs),
        visitsLabel = visited?.takeIf { it > 0 }?.let {
            resources.getString(R.string.ui_msg_view_count, it)
        },
        webIds = getVariable(NoveliaBookMirror.VAR_WEB_IDS)
            .splitNotBlank(",")
            .toList()
            .toImmutableList(),
        volumes = volumes,
        volumeCountLabel = volumes.size.takeIf { it > 0 }?.let {
            resources.getString(R.string.ui_msg_volume_count, it)
        },
    )
}
