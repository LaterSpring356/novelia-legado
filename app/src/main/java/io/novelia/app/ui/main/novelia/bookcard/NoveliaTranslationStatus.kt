package io.novelia.app.ui.main.novelia.bookcard

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.novelia.app.R
import io.novelia.app.domain.novelia.NoveliaTranslationProgress
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.text.AppText

@Composable
internal fun NoveliaTranslationStatus(
    progress: NoveliaTranslationProgress?,
    wenku: Boolean = false,
) {
    if (progress == null) return
    val unit = stringResource(
        if (wenku) R.string.novelia_translation_segments else R.string.novelia_translation_chapters,
    )
    val engines = listOf(
        stringResource(R.string.novelia_translation_original) to progress.jp,
        "Sakura" to progress.sakura,
        "GPT" to progress.gpt,
        stringResource(R.string.novelia_translation_youdao) to progress.youdao,
        stringResource(R.string.novelia_translation_baidu) to progress.baidu,
    )
    val parts = engines.mapNotNull { (name, count) ->
        count?.takeIf { it >= 0 }?.let {
            val total = progress.total?.takeIf { it > 0 }
            if (total != null) "$name $it/$total $unit" else "$name $it $unit"
        }
    }.toMutableList()
    progress.uploadedVolumes?.let {
        parts += stringResource(R.string.novelia_translation_uploaded_volumes, it)
    }
    AppText(
        text = parts.joinToString(" · ").ifEmpty {
            stringResource(R.string.novelia_translation_unknown)
        },
        style = LegadoTheme.typography.labelSmall,
        color = LegadoTheme.colorScheme.onSurfaceVariant,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
}
