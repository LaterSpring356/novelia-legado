// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.novelia.app.ui.book.toc.TocScreen
import io.novelia.app.ui.book.toc.TocViewModel
import io.novelia.app.ui.replace.ReplaceEditRoute
import io.novelia.app.ui.theme.LegadoTheme
import org.koin.androidx.compose.koinViewModel

/**
 * 阅读器内目录覆盖层。
 *
 * TOC 不再作为独立 Nav3 scene 替换阅读器；Dialog 让阅读器 composition 保持存活，
 * 关闭目录时无需重新加载、分页和重绘正文。
 */
@Composable
internal fun ReaderTocOverlay(
    visible: Boolean,
    bookUrl: String,
    onDismiss: () -> Unit,
    onChapterClick: (index: Int, chapterPos: Int) -> Unit,
    onOpenReplaceRule: (ReplaceEditRoute?) -> Unit,
    onOpenTxtTocRule: (String?) -> Unit,
) {
    if (!visible) return

    val viewModel = koinViewModel<TocViewModel>(key = "ReaderToc:$bookUrl")
    LaunchedEffect(bookUrl, viewModel) {
        viewModel.initialize(bookUrl)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = LegadoTheme.colorScheme.surface,
        ) {
            TocScreen(
                viewModel = viewModel,
                onBackClick = onDismiss,
                onChapterClick = { index -> onChapterClick(index, 0) },
                onOpenReplaceRule = onOpenReplaceRule,
                onOpenTxtTocRule = onOpenTxtTocRule,
                onBookmarkClick = onChapterClick,
            )
        }
    }
}
