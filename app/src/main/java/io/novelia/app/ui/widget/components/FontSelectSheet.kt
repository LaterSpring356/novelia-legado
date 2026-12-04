package io.novelia.app.ui.widget.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import io.novelia.app.R
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetAction
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetMenuAction
import io.novelia.app.utils.FileDoc
import kotlinx.collections.immutable.toImmutableList

@Composable
fun FontSelectSheet(
    show: Boolean = true,
    title: String,
    folderState: FontFolderState,
    selectedFontPath: String?,
    onDismissRequest: () -> Unit,
    onSelectFont: (FileDoc) -> Unit,
    onOpenFolderPicker: () -> Unit,
    startSheetAction: SheetAction? = null,
    folderIcon: ImageVector = Icons.Default.FolderOpen,
    folderContentDescription: String? = null,
    onSelectSystemTypeface: ((Int) -> Unit)? = null,
    systemTypefaces: Array<String>? = null,
    emptyText: String? = null,
) {
    val context = LocalContext.current
    val selectedFontName = remember(selectedFontPath) {
        selectedFontPath?.let {
            runCatching {
                // 本地路径不走 DocumentFile：file:// 的空 Cursor 会刷警告
                val uri = it.toUri()
                if (uri.scheme == "content") {
                    DocumentFile.fromSingleUri(context, uri)?.name
                } else {
                    java.io.File(uri.path ?: it).name
                }
            }.getOrNull()
        }
    }
    val typefaceMenuActions = remember(systemTypefaces) {
        systemTypefaces.orEmpty().mapIndexed { index, name ->
            SheetMenuAction(
                id = "typeface-$index",
                label = name,
                onClick = {
                    onSelectSystemTypeface?.invoke(index)
                    onDismissRequest()
                },
            )
        }.toImmutableList()
    }

    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        title = title,
        startSheetAction = startSheetAction ?: if (systemTypefaces != null && onSelectSystemTypeface != null) {
            SheetAction(
                icon = Icons.Default.TextFields,
                contentDescription = stringResource(R.string.select_font),
                compact = true,
                menu = typefaceMenuActions,
            )
        } else {
            null
        },
        endSheetAction = SheetAction(
            onClick = onOpenFolderPicker,
            icon = folderIcon,
            contentDescription = folderContentDescription
                ?: stringResource(R.string.select_folder),
            compact = true,
        ),
    ) {
        FontSelectGrid(
            folderState = folderState,
            selectedFontName = selectedFontName,
            onSelectFont = { doc ->
                onSelectFont(doc)
                onDismissRequest()
            },
            emptyText = emptyText,
        )
    }
}

