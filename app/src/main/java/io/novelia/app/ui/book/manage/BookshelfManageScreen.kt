package io.novelia.app.ui.book.manage

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Checkbox
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.constant.IntentAction
import io.novelia.app.data.entities.Book
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.help.book.getExportFileName
import io.novelia.app.help.book.isLocal
import io.novelia.app.help.book.tryParesExportFileName
import io.novelia.app.service.ExportBookService
import io.novelia.app.ui.book.info.GroupSelectSheet
import io.novelia.app.ui.main.bookshelf.FavoredFolderPickerSheet
import io.novelia.app.ui.main.bookshelf.NoveliaShelfTabs
import io.novelia.app.ui.main.bookshelf.RemoveFavoriteConfirmDialog
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.LegadoTheme.composeEngine
import io.novelia.app.ui.theme.ThemeResolver
import io.novelia.app.ui.theme.adaptiveContentPadding
import io.novelia.app.ui.theme.adaptiveHorizontalPadding
import io.novelia.app.ui.widget.components.AppFloatingActionButtonMenu
import io.novelia.app.ui.widget.components.AppTextField
import io.novelia.app.ui.widget.components.FabMenuItem
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.button.series.SmallTonalButton
import io.novelia.app.ui.widget.components.card.GlassCard
import io.novelia.app.ui.widget.components.card.TextCard
import io.novelia.app.ui.widget.components.divider.PillDivider
import io.novelia.app.ui.widget.components.filePicker.FilePickerSheet
import io.novelia.app.ui.widget.components.icon.AppIcons
import io.novelia.app.ui.widget.components.list.ListScaffold
import io.novelia.app.ui.widget.components.list.ListUiState
import io.novelia.app.ui.widget.components.log.AppLogSheet
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenu
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenuItem
import io.novelia.app.ui.widget.components.modalBottomSheet.OptionCard
import io.novelia.app.ui.widget.components.modalBottomSheet.OptionSheet
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.TopBarActionButton
import io.novelia.app.utils.ACache
import io.novelia.app.utils.FileDoc
import io.novelia.app.utils.checkWrite
import io.novelia.app.utils.isContentScheme
import io.novelia.app.utils.startService
import io.novelia.app.utils.toastOnUi
import io.novelia.app.utils.verificationField
import org.koin.androidx.compose.koinViewModel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private data class BookshelfManageListState(
    override val items: List<Book> = emptyList(),
    override val selectedIds: Set<Any> = emptySet(),
    override val searchKey: String = "",
    override val isSearch: Boolean = false,
    override val isLoading: Boolean = false
) : ListUiState<Book>

@Composable
fun BookshelfManageRouteScreen(
    groupId: Long,
    kind: NoveliaContentKind? = null,
    onBackClick: () -> Unit,
    onOpenBookInfo: (name: String, author: String, bookUrl: String) -> Unit,
    viewModel: BookshelfManageScreenViewModel = koinViewModel()
) {
    LaunchedEffect(groupId, kind) {
        viewModel.dispatch(BookshelfManageScreenIntent.Initialize(groupId, kind))
    }
    BookshelfManageScreen(
        viewModel = viewModel,
        onBackClick = onBackClick,
        onOpenBookInfo = onOpenBookInfo
    )
}

@Composable
private fun BookshelfManageScreen(
    viewModel: BookshelfManageScreenViewModel,
    onBackClick: () -> Unit,
    onOpenBookInfo: (name: String, author: String, bookUrl: String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showGroupMenu by remember { mutableStateOf(false) }
    var showFilePickerSheet by remember { mutableStateOf(false) }
    var showDownloadAllConfirmDialog by remember { mutableStateOf(false) }
    var showBatchDownloadConfirmDialog by remember { mutableStateOf(false) }
    var showExportTypeDialog by remember { mutableStateOf(false) }
    var showExportFileNameDialog by remember { mutableStateOf(false) }
    var showCharsetDialog by remember { mutableStateOf(false) }
    var showLogSheet by remember { mutableStateOf(false) }
    var showGroupSelectSheet by remember { mutableStateOf(false) }
    var showDeleteBookConfirmDialog by remember { mutableStateOf(false) }
    var showCustomExportDialog by remember { mutableStateOf(false) }
    var pendingMoveGroupBookUrl by remember { mutableStateOf<String?>(null) }
    var groupPickerCurrentGroupId by remember { mutableLongStateOf(0L) }
    var moreMenuBookUrl by remember { mutableStateOf<String?>(null) }
    var pendingDeleteBookUrls by remember { mutableStateOf<Set<String>>(emptySet()) }
    var fabMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var pendingExportBookUrl by remember { mutableStateOf<String?>(null) }
    var pendingExportAll by remember { mutableStateOf(false) }
    var pendingExportSelection by remember { mutableStateOf<Set<String>>(emptySet()) }
    var customExportPath by remember { mutableStateOf("") }
    var customExportBook by remember { mutableStateOf<Book?>(null) }
    var customExportAllChapter by remember { mutableStateOf(false) }
    var customEpubScopeInput by remember { mutableStateOf("") }
    var customEpubScopeError by remember { mutableStateOf<String?>(null) }
    var customEpubSizeInput by remember { mutableStateOf("1") }
    var customEpisodeExportNameInput by remember { mutableStateOf(state.exportConfig.episodeExportFileName) }
    var exportFileNameInput by remember { mutableStateOf(state.exportConfig.bookExportFileName.orEmpty()) }
    var exportCharsetInput by remember { mutableStateOf(state.exportConfig.exportCharset) }
    var isSearchMode by remember { mutableStateOf(false) }
    var searchKey by remember { mutableStateOf("") }
    var selectedBookUrls by remember { mutableStateOf<Set<String>>(emptySet()) }
    var deleteOriginalBookFile by remember { mutableStateOf(state.deleteBookOriginal) }
    val exportBookPathKey = remember { "exportBookPath" }
    val exportTypes = remember { arrayListOf("txt", "epub") }
    val commonCharsets = remember { listOf("UTF-8", "GBK", "GB2312", "GB18030", "Big5", "UTF-16") }
    val focusRequester = remember { FocusRequester() }
    val exportFolderText = stringResource(R.string.export_folder)
    val exportAllText = stringResource(R.string.export_all)
    val exportChapterIndexText = stringResource(R.string.export_chapter_index)
    val fileContainsNumberText = stringResource(R.string.file_contains_number)
    val exportFileNameText = stringResource(R.string.export_file_name)
    val resultAnalyzedText = stringResource(R.string.result_analyzed)
    val errorScopeInputText = stringResource(R.string.error_scope_input)
    val noGroupText = stringResource(R.string.no_group)
    val exportFileNameHintText = stringResource(R.string.export_file_name_template_hint)
    val exportFileNameHelpText = stringResource(R.string.export_file_name_template_help)
    val booksByUrl = remember(state.books) { state.books.associateBy { it.bookUrl } }
    val userGroups = remember(state.groupList) { state.groupList.filter { it.groupId > 0L } }

    val groupNameResolver: (Book) -> String = remember(
        userGroups,
        noGroupText,
        state.isCloudManage,
        state.folderNames,
    ) {
        { book ->
            if (state.isCloudManage || NoveliaBookMirror.isCloudOrigin(book.origin)) {
                val favoredId = NoveliaShelfTabs.favoredIdFromVariable(book.variable)
                favoredId?.let { state.folderNames[it] ?: it }.orEmpty()
            } else if (book.group <= 0L) {
                noGroupText
            } else {
                val groups = userGroups.filter {
                    (book.group and it.groupId) > 0L
                }
                if (groups.isEmpty()) noGroupText
                else groups.joinToString("、") { it.groupName }
            }
        }
    }
    val filteredBooks = remember(state.books, searchKey, isSearchMode, groupNameResolver) {
        if (!isSearchMode || searchKey.isBlank()) {
            state.books
        } else {
            val key = searchKey.trim()
            state.books.filter { book ->
                book.name.contains(key, true) ||
                        book.getRealAuthor().contains(key, true) ||
                        book.originName.contains(key, true) ||
                        groupNameResolver(book).contains(key, true)
            }
        }
    }
    val listUiState = remember(filteredBooks, selectedBookUrls, searchKey, isSearchMode) {
        BookshelfManageListState(
            items = filteredBooks,
            selectedIds = selectedBookUrls.mapTo(linkedSetOf()) { it as Any },
            searchKey = searchKey,
            isSearch = isSearchMode,
            isLoading = false
        )
    }
    val inSelectionMode = selectedBookUrls.isNotEmpty()
    val hasLocalBookInDeleteTarget = remember(state.books, pendingDeleteBookUrls) {
        state.books.any { pendingDeleteBookUrls.contains(it.bookUrl) && it.isLocal }
    }
    val clearSelection = {
        selectedBookUrls = emptySet()
    }
    val toggleBookSelection: (Book) -> Unit = { book ->
        selectedBookUrls = if (selectedBookUrls.contains(book.bookUrl)) {
            selectedBookUrls - book.bookUrl
        } else {
            selectedBookUrls + book.bookUrl
        }
    }

    BackHandler(enabled = selectedBookUrls.isNotEmpty()) {
        clearSelection()
    }

    LaunchedEffect(state.books) {
        val visibleBookUrls = booksByUrl.keys
        selectedBookUrls = selectedBookUrls.intersect(visibleBookUrls)
    }

    val exportDir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        var isReadyPath = false
        var dirPath = ""
        uri?.let {
            if (uri.isContentScheme()) {
                ACache.get().put(exportBookPathKey, uri.toString())
                dirPath = uri.toString()
                isReadyPath = true
            } else {
                uri.path?.let { path ->
                    ACache.get().put(exportBookPathKey, path)
                    dirPath = path
                    isReadyPath = true
                }
            }
        }
        if (!isReadyPath) return@rememberLauncherForActivityResult
        if (pendingExportSelection.isNotEmpty()) {
            pendingExportSelection.forEach { bookUrl ->
                booksByUrl[bookUrl]?.let { book ->
                    startExport(context, dirPath, book, state.exportConfig.exportType)
                }
            }
            return@rememberLauncherForActivityResult
        }
        if (pendingExportAll) {
            state.books.forEach { book ->
                startExport(context, dirPath, book, state.exportConfig.exportType)
            }
            return@rememberLauncherForActivityResult
        }
        val bookUrl = pendingExportBookUrl ?: return@rememberLauncherForActivityResult
        val book = booksByUrl[bookUrl] ?: return@rememberLauncherForActivityResult
        if (state.exportConfig.enableCustomExport) {
            customExportPath = dirPath
            customExportBook = book
            customExportAllChapter = false
            customEpubScopeInput = ""
            customEpubScopeError = null
            customEpubSizeInput = "1"
            customEpisodeExportNameInput = state.exportConfig.episodeExportFileName
            showCustomExportDialog = true
        } else {
            startExport(context, dirPath, book, state.exportConfig.exportType)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is BookshelfManageScreenEffect.ShowMessage -> context.toastOnUi(effect.message)
                is BookshelfManageScreenEffect.NotifyBookChanged -> Unit
                is BookshelfManageScreenEffect.OpenBookInfo -> {
                    onOpenBookInfo(effect.name, effect.author, effect.bookUrl)
                }
            }
        }
    }

    fun selectExportFolder(
        bookUrl: String? = null,
        forAll: Boolean = false,
        selection: Set<String> = emptySet()
    ) {
        pendingExportBookUrl = bookUrl
        pendingExportAll = forAll
        pendingExportSelection = selection
        showFilePickerSheet = true
    }

    fun exportBook(book: Book) {
        val path = ACache.get().getAsString(exportBookPathKey)
        if (path.isNullOrEmpty() || !FileDoc.fromDir(path).checkWrite()) {
            selectExportFolder(book.bookUrl)
        } else if (state.exportConfig.enableCustomExport) {
            customExportPath = path
            customExportBook = book
            customExportAllChapter = false
            customEpubScopeInput = ""
            customEpubScopeError = null
            customEpubSizeInput = "1"
            customEpisodeExportNameInput = state.exportConfig.episodeExportFileName
            showCustomExportDialog = true
        } else {
            startExport(context, path, book, state.exportConfig.exportType)
        }
    }

    fun exportAll() {
        val path = ACache.get().getAsString(exportBookPathKey)
        if (path.isNullOrEmpty()) {
            selectExportFolder(forAll = true)
        } else {
            state.books.forEach { book ->
                startExport(context, path, book, state.exportConfig.exportType)
            }
        }
    }

    fun exportSelected() {
        if (selectedBookUrls.isEmpty()) return
        val path = ACache.get().getAsString(exportBookPathKey)
        if (path.isNullOrEmpty() || !FileDoc.fromDir(path).checkWrite()) {
            selectExportFolder(selection = selectedBookUrls)
        } else {
            selectedBookUrls.forEach { bookUrl ->
                booksByUrl[bookUrl]?.let { book ->
                    startExport(context, path, book, state.exportConfig.exportType)
                }
            }
        }
    }
    fun resolveSelectionGroupMask(): Long {
        val targetBooks = selectedBookUrls.mapNotNull { booksByUrl[it] }
        if (targetBooks.isEmpty()) return 0L
        val firstGroup = targetBooks.first().group.coerceAtLeast(0L)
        return if (targetBooks.all { it.group == firstGroup }) firstGroup else 0L
    }
    val fabItems = listOf(
        FabMenuItem(
            Icons.Default.SelectAll,
            stringResource(R.string.select_all)
        ) {
            selectedBookUrls = filteredBooks.mapTo(hashSetOf()) { it.bookUrl }
        },
        FabMenuItem(
            Icons.Default.Refresh,
            stringResource(R.string.revert_selection)
        ) {
            val filteredUrls = filteredBooks.map { it.bookUrl }.toSet()
            selectedBookUrls = (selectedBookUrls - filteredUrls) + (filteredUrls - selectedBookUrls)
        },
        FabMenuItem(
            Icons.Default.Download,
                            stringResource(R.string.ui_action_cache_selected)
        ) {
            if (selectedBookUrls.isNotEmpty()) {
                showBatchDownloadConfirmDialog = true
            }
        },
        FabMenuItem(
            Icons.Default.Bookmarks,
            stringResource(
                if (state.isCloudManage) R.string.bookshelf_move_to_favored else R.string.move_to_group
            )
        ) {
            if (selectedBookUrls.isNotEmpty()) {
                groupPickerCurrentGroupId = resolveSelectionGroupMask()
                pendingMoveGroupBookUrl = null
                showGroupSelectSheet = true
            }
        },
        FabMenuItem(
            Icons.Default.Upload,
                            stringResource(R.string.export_selection)
        ) {
            exportSelected()
        },
        FabMenuItem(
            Icons.Default.Delete,
            stringResource(R.string.clear_cache)
        ) {
            viewModel.dispatch(BookshelfManageScreenIntent.ClearCachesForBooks(selectedBookUrls))
            clearSelection()
        },
        FabMenuItem(
            Icons.Default.Delete,
            stringResource(
                if (state.isCloudManage) R.string.bookshelf_remove_favorite else R.string.delete
            )
        ) {
            if (selectedBookUrls.isNotEmpty()) {
                pendingDeleteBookUrls = selectedBookUrls
            deleteOriginalBookFile = state.deleteBookOriginal
                showDeleteBookConfirmDialog = true
            }
        }
    )
    val listState = rememberLazyListState()
    val canReorderBooks = state.bookSort == 3 && !isSearchMode && selectedBookUrls.isEmpty()
    val reorderableState = rememberReorderableLazyListState(listState) { from, to ->
        if (canReorderBooks) {
            viewModel.dispatch(
                BookshelfManageScreenIntent.MoveBookOrder(
                    fromIndex = from.index,
                    toIndex = to.index
                )
            )
        }
    }
    ListScaffold(
        title = if (inSelectionMode) {
                        stringResource(
                            R.string.selected_count,
                            selectedBookUrls.size,
                            filteredBooks.size,
                        )
        } else {
            state.groupName ?: stringResource(R.string.offline_cache)
        },
        state = listUiState,
        onBackClick = onBackClick,
        onSearchToggle = { active ->
            isSearchMode = active
            if (!active) {
                searchKey = ""
            }
        },
        onClearSelection = clearSelection,
        onSearchQueryChange = { searchKey = it },
        searchPlaceholder = stringResource(R.string.ui_msg_manage_filter_hint),
        topBarActions = {
            if (state.groupList.isNotEmpty()) {
                TopBarActionButton(
                    onClick = { showGroupMenu = true },
                    imageVector = AppIcons.Filter,
                    contentDescription = null
                )
                RoundDropdownMenu(
                    expanded = showGroupMenu,
                    onDismissRequest = { showGroupMenu = false }
                ) { dismiss ->
                    state.groupList.forEach { group ->
                        RoundDropdownMenuItem(
                            text = group.groupName,
                            isSelected = group.groupId == state.groupId,
                            onClick = {
                                dismiss()
                                viewModel.dispatch(BookshelfManageScreenIntent.ChangeGroup(group.groupId))
                            }
                        )
                    }
                }
            }
        },
        dropDownMenuContent = { dismiss ->
            var showCharsetMenu by remember { mutableStateOf(false) }
            RoundDropdownMenuItem(
                text = stringResource(R.string.download_all),
                onClick = {
                    dismiss()
                    if (state.isDownloadRunning) {
                        viewModel.dispatch(BookshelfManageScreenIntent.StopDownload)
                    } else {
                        showDownloadAllConfirmDialog = true
                    }
                }
            )
            RoundDropdownMenuItem(
                text = stringResource(R.string.export_all),
                onClick = { dismiss(); exportAll() }
            )
            PillDivider()
            RoundDropdownMenuItem(
                text = stringResource(R.string.export_folder),
                onClick = { dismiss(); selectExportFolder() }
            )
            RoundDropdownMenuItem(
                text = stringResource(R.string.export_file_name),
                onClick = {
                    dismiss()
                    exportFileNameInput = state.exportConfig.bookExportFileName.orEmpty()
                    showExportFileNameDialog = true
                }
            )
            RoundDropdownMenuItem(
                text = "${stringResource(R.string.export_type)} (${exportTypes.getOrElse(state.exportConfig.exportType) { exportTypes[0] }})",
                onClick = {
                    dismiss()
                    showExportTypeDialog = true
                }
            )
            Box {
                RoundDropdownMenuItem(
                    text = "${stringResource(R.string.export_charset)} (${state.exportConfig.exportCharset})",
                    onClick = { showCharsetMenu = true }
                )
                RoundDropdownMenu(
                    expanded = showCharsetMenu,
                    onDismissRequest = { showCharsetMenu = false }
                ) { subDismiss ->
                    commonCharsets.forEach { charset ->
                        RoundDropdownMenuItem(
                            text = charset,
                            isSelected = state.exportConfig.exportCharset == charset,
                            onClick = {
                                viewModel.dispatch(BookshelfManageScreenIntent.SetExportCharset(charset))
                                subDismiss()
                                dismiss()
                            }
                        )
                    }
                    PillDivider()
                    RoundDropdownMenuItem(
                        text = stringResource(R.string.custom_ellipsis),
                        onClick = {
                            subDismiss()
                            exportCharsetInput = state.exportConfig.exportCharset
                            showCharsetDialog = true
                        }
                    )
                }
            }
            PillDivider()
            RoundDropdownMenuItem(
                text = stringResource(R.string.replace_purify),
                isSelected = state.exportConfig.exportUseReplace,
                onClick = {
                    dismiss()
                    viewModel.dispatch(
                        BookshelfManageScreenIntent.SetExportUseReplace(!state.exportConfig.exportUseReplace)
                    )
                }
            )
            RoundDropdownMenuItem(
                text = stringResource(R.string.custom_export),
                isSelected = state.exportConfig.enableCustomExport,
                onClick = {
                    dismiss()
                    viewModel.dispatch(
                        BookshelfManageScreenIntent.SetEnableCustomExport(!state.exportConfig.enableCustomExport)
                    )
                }
            )
            RoundDropdownMenuItem(
                text = stringResource(R.string.export_include_chapter_name),
                isSelected = !state.exportConfig.exportNoChapterName,
                onClick = {
                    dismiss()
                    viewModel.dispatch(
                        BookshelfManageScreenIntent.SetExportNoChapterName(!state.exportConfig.exportNoChapterName)
                    )
                }
            )
            RoundDropdownMenuItem(
                text = stringResource(R.string.export_pics_file),
                isSelected = state.exportConfig.exportPictureFile,
                onClick = {
                    dismiss()
                    viewModel.dispatch(
                        BookshelfManageScreenIntent.SetExportPictureFile(!state.exportConfig.exportPictureFile)
                    )
                }
            )
            RoundDropdownMenuItem(
                text = stringResource(R.string.novelia_export_organized),
                isSelected = state.exportConfig.exportOrganizeFolders,
                onClick = {
                    dismiss()
                    viewModel.dispatch(
                        BookshelfManageScreenIntent.SetExportOrganizeFolders(!state.exportConfig.exportOrganizeFolders),
                    )
                },
            )
            RoundDropdownMenuItem(
                text = stringResource(R.string.parallel_export_book),
                isSelected = state.exportConfig.parallelExportBook,
                onClick = {
                    dismiss()
                    viewModel.dispatch(
                        BookshelfManageScreenIntent.SetParallelExportBook(!state.exportConfig.parallelExportBook)
                    )
                }
            )
            PillDivider()
            RoundDropdownMenuItem(
                text = stringResource(R.string.log),
                onClick = {
                    dismiss()
                    showLogSheet = true
                }
            )
        },
        floatingActionButton = {
            AppFloatingActionButtonMenu(
                modifier = Modifier.offset(x = 16.dp, y = 16.dp),
                expanded = fabMenuExpanded,
                onExpandedChange = { fabMenuExpanded = it },
                items = fabItems,
                visible = true,
                focusRequester = focusRequester
            )
        }
    ) { paddingValues ->
        val renderVersion by rememberUpdatedState(state.cacheVersion)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = adaptiveContentPadding(
                top = paddingValues.calculateTopPadding(),
                bottom = paddingValues.calculateBottomPadding()
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredBooks, key = { it.bookUrl }) { book ->
                val cacheCount = remember(renderVersion, book.bookUrl) {
                    viewModel.getCacheCount(book.bookUrl) ?: 0
                }
                val isPreparingDownload = viewModel.isBookPreparingDownload(book.bookUrl)
                val isDownloadingInCacheModel = viewModel.isBookDownloading(book.bookUrl)
                val isDownloading = isPreparingDownload || isDownloadingInCacheModel
                val downloadFailureText = viewModel.getDownloadFailureMessage(book.bookUrl)?.let {
                    stringResource(R.string.cache_download_failed, it)
                }
                val isSelected = selectedBookUrls.contains(book.bookUrl)
                val isMiuix = ThemeResolver.isMiuixEngine(composeEngine)
                val animatedContainerColor by animateColorAsState(
                    targetValue = if (isSelected)
                        LegadoTheme.colorScheme.secondaryContainer
                    else
                        if (isMiuix) LegadoTheme.colorScheme.surfaceContainer else LegadoTheme.colorScheme.surfaceContainerLow,
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                    label = "CardColor"
                )
                val exportMsg = remember(renderVersion, book.bookUrl) {
                    ExportBookService.exportMsg[book.bookUrl]
                }
                ReorderableItem(
                    state = reorderableState,
                    key = book.bookUrl,
                    enabled = canReorderBooks
                ) {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (canReorderBooks) {
                                    Modifier.longPressDraggableHandle()
                                } else {
                                    Modifier
                                }
                            ),
                        onClick = { toggleBookSelection(book) },
                        onLongClick = { toggleBookSelection(book) },
                        containerColor = animatedContainerColor
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveHorizontalPadding(vertical = 12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    AppText(
                                        text = book.name,
                                        style = LegadoTheme.typography.titleSmallEmphasized,
                                        maxLines = 1
                                    )
                                    AppText(
                                        text = book.getRealAuthor(),
                                        style = LegadoTheme.typography.bodySmall
                                    )
                                    AppText(
                                        text = "${groupNameResolver(book)} | ${book.originName.ifBlank { book.origin }}",
                                        style = LegadoTheme.typography.labelSmallEmphasized.copy(color = LegadoTheme.colorScheme.primary)
                                    )
                                    if (exportMsg != null) {
                                        AppText(text = exportMsg, modifier = Modifier.padding(top = 2.dp))
                                    }
                                }
                                TextCard(
                                    text = if (book.isLocal) {
                                        stringResource(R.string.local_book)
                                    } else {
                                        stringResource(
                                            R.string.download_count,
                                            cacheCount,
                                            book.totalChapterNum
                                        )
                                    }
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (downloadFailureText != null) {
                                    AppText(
                                        text = downloadFailureText,
                                        modifier = Modifier.weight(1f),
                                        style = LegadoTheme.typography.labelSmall,
                                        color = LegadoTheme.colorScheme.error,
                                        maxLines = 1
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    RoundDropdownMenu(
                                        expanded = moreMenuBookUrl == book.bookUrl,
                                        onDismissRequest = { moreMenuBookUrl = null }
                                    ) { dismiss ->

                                        RoundDropdownMenuItem(
                                            text = if (state.isCloudManage) {
                                                stringResource(R.string.bookshelf_remove_favorite)
                                            } else {
                stringResource(R.string.ui_action_delete_books)
                                            },
                                            onClick = {
                                                pendingDeleteBookUrls = setOf(book.bookUrl)
                                                deleteOriginalBookFile = state.deleteBookOriginal
                                                showDeleteBookConfirmDialog = true
                                                dismiss()
                                            }
                                        )
                                        RoundDropdownMenuItem(
                                            text = stringResource(R.string.delete_cache),
                                            onClick = {
                                                viewModel.dispatch(
                                                    BookshelfManageScreenIntent.ClearCachesForBooks(
                                                        setOf(book.bookUrl)
                                                    )
                                                )
                                                dismiss()
                                            }
                                        )
                                    }
                                    SmallTonalButton(
                                        onClick = {
                                            if (!book.isLocal) {
                                                viewModel.dispatch(BookshelfManageScreenIntent.ToggleBookDownload(book))
                                            }
                                        },
                                        icon = if (isDownloading) Icons.Default.Stop else Icons.Default.Download,
                                        contentDescription = "download"
                                    )
                                    SmallTonalButton(
                                        onClick = { exportBook(book) },
                                        icon = Icons.Default.Upload,
                                        contentDescription = "upload"
                                    )
                                    SmallTonalButton(
                                        onClick = {
                                            pendingMoveGroupBookUrl = book.bookUrl
                                            groupPickerCurrentGroupId = book.group.coerceAtLeast(0L)
                                            showGroupSelectSheet = true
                                        },
                                        icon = Icons.Default.Bookmarks,
                                        contentDescription = "group"
                                    )
                                    SmallTonalButton(
                                        onClick = { moreMenuBookUrl = book.bookUrl },
                                        icon = Icons.Default.MoreVert,
                                        contentDescription = "more"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    FilePickerSheet(
        show = showFilePickerSheet,
        onDismissRequest = { showFilePickerSheet = false },
        title = exportFolderText,
        onSelectSysDir = {
            showFilePickerSheet = false
            exportDir.launch(null)
        }
    )

    AppAlertDialog(
        show = showBatchDownloadConfirmDialog,
        onDismissRequest = { showBatchDownloadConfirmDialog = false },
        title = stringResource(R.string.draw),
        text = stringResource(R.string.sure_cache_book),
        confirmText = stringResource(android.R.string.ok),
        onConfirm = {
            showBatchDownloadConfirmDialog = false
            viewModel.dispatch(
                BookshelfManageScreenIntent.DownloadBooks(
                    bookUrls = selectedBookUrls,
                    downloadAllChapters = false
                )
            )
        },
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = { showBatchDownloadConfirmDialog = false }
    )

    RemoveFavoriteConfirmDialog(
        show = showDeleteBookConfirmDialog && state.isCloudManage,
        onDismiss = { showDeleteBookConfirmDialog = false },
        onConfirm = {
            showDeleteBookConfirmDialog = false
            viewModel.dispatch(
                BookshelfManageScreenIntent.RemoveFavorites(pendingDeleteBookUrls)
            )
            pendingDeleteBookUrls = emptySet()
            clearSelection()
        },
    )

    AppAlertDialog(
        show = showDeleteBookConfirmDialog && !state.isCloudManage,
        onDismissRequest = { showDeleteBookConfirmDialog = false },
        title = stringResource(R.string.draw),
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppText(text = stringResource(R.string.sure_del))
                if (hasLocalBookInDeleteTarget) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start
                    ) {
                        Checkbox(
                            checked = deleteOriginalBookFile,
                            onCheckedChange = { checked ->
                                deleteOriginalBookFile = checked
                            }
                        )
                        AppText(
                            text = stringResource(R.string.delete_book_file),
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                }
            }
        },
        confirmText = stringResource(android.R.string.ok),
        onConfirm = {
            showDeleteBookConfirmDialog = false
            viewModel.dispatch(
                BookshelfManageScreenIntent.DeleteBooks(
                    bookUrls = pendingDeleteBookUrls,
                    deleteOriginal = deleteOriginalBookFile
                )
            )
            pendingDeleteBookUrls = emptySet()
            clearSelection()
        },
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = { showDeleteBookConfirmDialog = false }
    )

    GroupSelectSheet(
        show = showGroupSelectSheet && !state.isCloudManage,
        groups = userGroups,
        currentGroupId = groupPickerCurrentGroupId,
        onDismissRequest = { showGroupSelectSheet = false },
        onConfirm = { groupId ->
            val moveSet = pendingMoveGroupBookUrl?.let { setOf(it) } ?: selectedBookUrls
            val targetGroupId = groupId.coerceAtLeast(0L)
            viewModel.dispatch(
                BookshelfManageScreenIntent.MoveBooksToGroup(
                    bookUrls = moveSet,
                    groupId = targetGroupId
                )
            )
            pendingMoveGroupBookUrl = null
            groupPickerCurrentGroupId = 0L
            showGroupSelectSheet = false
            clearSelection()
        }
    )

    val moveFavoredId = remember(pendingMoveGroupBookUrl, selectedBookUrls, booksByUrl) {
        val urls = pendingMoveGroupBookUrl?.let { setOf(it) } ?: selectedBookUrls
        val ids = urls.mapNotNull { url ->
            booksByUrl[url]?.let { NoveliaShelfTabs.favoredIdFromVariable(it.variable) }
        }.toSet()
        ids.singleOrNull()
    }
    FavoredFolderPickerSheet(
        show = showGroupSelectSheet && state.isCloudManage,
        kind = state.kind,
        currentFavoredId = moveFavoredId,
        title = stringResource(R.string.bookshelf_move_to_favored),
        onDismissRequest = {
            showGroupSelectSheet = false
            pendingMoveGroupBookUrl = null
        },
        onConfirm = { favoredId ->
            val moveSet = pendingMoveGroupBookUrl?.let { setOf(it) } ?: selectedBookUrls
            viewModel.dispatch(
                BookshelfManageScreenIntent.MoveBooksToFavoredFolder(
                    bookUrls = moveSet,
                    favoredId = favoredId,
                )
            )
            pendingMoveGroupBookUrl = null
            showGroupSelectSheet = false
            clearSelection()
        },
        isLoggedIn = viewModel.isLoggedIn(),
        onCreate = { title, onCreated -> viewModel.createFavoredFolder(title, onCreated) },
        onDelete = { id -> viewModel.deleteFavoredFolder(id) },
    )

    AppAlertDialog(
        show = showDownloadAllConfirmDialog,
        onDismissRequest = { showDownloadAllConfirmDialog = false },
        title = stringResource(R.string.draw),
        text = stringResource(R.string.sure_cache_book),
        confirmText = stringResource(android.R.string.ok),
        onConfirm = {
            showDownloadAllConfirmDialog = false
            viewModel.dispatch(
                BookshelfManageScreenIntent.StartDownloadForVisibleBooks(
                    books = state.books,
                    downloadAllChapters = true
                )
            )
        },
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = { showDownloadAllConfirmDialog = false }
    )

    OptionSheet(
        show = showExportTypeDialog,
        onDismissRequest = { showExportTypeDialog = false },
        title = stringResource(R.string.export_type)
    ) {
        exportTypes.forEachIndexed { index, type ->
            OptionCard(
                icon = if (type == "epub") Icons.Default.Upload else Icons.Default.Download,
                text = type,
                onClick = {
                    viewModel.dispatch(BookshelfManageScreenIntent.SetExportType(index))
                    showExportTypeDialog = false
                }
            )
        }
    }

    AppAlertDialog(
        show = showExportFileNameDialog,
        onDismissRequest = { showExportFileNameDialog = false },
        title = stringResource(R.string.export_file_name),
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppText(text = exportFileNameHelpText)
                AppTextField(
                    value = exportFileNameInput,
                    onValueChange = { exportFileNameInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = exportFileNameText,
                    placeholder = { AppText(exportFileNameHintText) }
                )
            }
        },
        confirmText = stringResource(android.R.string.ok),
        onConfirm = {
            viewModel.dispatch(BookshelfManageScreenIntent.SetBookExportFileName(exportFileNameInput))
            showExportFileNameDialog = false
        },
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = { showExportFileNameDialog = false }
    )

    AppAlertDialog(
        show = showCharsetDialog,
        onDismissRequest = { showCharsetDialog = false },
        title = stringResource(R.string.set_charset),
        content = {
            AppTextField(
                value = exportCharsetInput,
                onValueChange = { exportCharsetInput = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.set_charset)
            )
        },
        confirmText = stringResource(android.R.string.ok),
        onConfirm = {
            viewModel.dispatch(
                BookshelfManageScreenIntent.SetExportCharset(
                    exportCharsetInput.ifBlank { "UTF-8" }
                )
            )
            showCharsetDialog = false
        },
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = { showCharsetDialog = false }
    )

    AppLogSheet(
        show = showLogSheet,
        onDismissRequest = { showLogSheet = false }
    )

    val currentCustomBook = customExportBook
    AppAlertDialog(
        show = showCustomExportDialog && currentCustomBook != null,
        onDismissRequest = {
            showCustomExportDialog = false
            customEpubScopeError = null
        },
        title = stringResource(R.string.select_section_export),
        content = {
            val episodeTemplateValid = customEpisodeExportNameInput.isNotBlank()
                && tryParesExportFileName(customEpisodeExportNameInput)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RadioButton(
                        selected = customExportAllChapter,
                        onClick = { customExportAllChapter = true }
                    )
                    AppText(
                        text = exportAllText,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RadioButton(
                        selected = !customExportAllChapter,
                        onClick = { customExportAllChapter = false }
                    )
                    AppText(
                        text = exportChapterIndexText,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
                if (!customExportAllChapter) {
                    AppTextField(
                        value = customEpubScopeInput,
                        onValueChange = {
                            customEpubScopeInput = it
                            customEpubScopeError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = exportChapterIndexText,
                        placeholder = { AppText("1-5,8,10-18") },
                        supportingText = {
                            customEpubScopeError?.let { msg ->
                                AppText(text = msg)
                            }
                        },
                        isError = customEpubScopeError != null
                    )
                    AppTextField(
                        value = customEpubSizeInput,
                        onValueChange = { customEpubSizeInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = fileContainsNumberText
                    )
                    AppTextField(
                        value = customEpisodeExportNameInput,
                        onValueChange = { customEpisodeExportNameInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = exportFileNameText,
                        placeholder = { AppText(exportFileNameHintText) }
                    )
                    if (episodeTemplateValid) {
                        AppText(
                            text = "$resultAnalyzedText: ${
                                currentCustomBook?.getExportFileName(
                                    "epub",
                                    1,
                                    customEpisodeExportNameInput
                                ).orEmpty()
                            }"
                        )
                    } else if (customEpisodeExportNameInput.isNotBlank()) {
                        AppText(text = "Error")
                    }
                }
            }
        },
        confirmText = stringResource(android.R.string.ok),
        onConfirm = {
            val book = customExportBook ?: return@AppAlertDialog
            if (customExportAllChapter) {
                context.startService<ExportBookService> {
                    action = IntentAction.start
                    putExtra("bookUrl", book.bookUrl)
                    putExtra("exportType", "epub")
                    putExtra("exportPath", customExportPath)
                }
                showCustomExportDialog = false
                return@AppAlertDialog
            }
            if (!verificationField(customEpubScopeInput)) {
                customEpubScopeError = errorScopeInputText
                return@AppAlertDialog
            }
            customEpubScopeError = null
            if (customEpisodeExportNameInput.isNotBlank() && tryParesExportFileName(
                    customEpisodeExportNameInput
                )
            ) {
                viewModel.dispatch(BookshelfManageScreenIntent.SetEpisodeExportFileName(customEpisodeExportNameInput))
            }
            val epubSize = customEpubSizeInput.toIntOrNull()?.coerceAtLeast(1) ?: 1
            context.startService<ExportBookService> {
                action = IntentAction.start
                putExtra("bookUrl", book.bookUrl)
                putExtra("exportType", "epub")
                putExtra("exportPath", customExportPath)
                putExtra("epubSize", epubSize)
                putExtra("epubScope", customEpubScopeInput)
            }
            showCustomExportDialog = false
        },
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = {
            showCustomExportDialog = false
            customEpubScopeError = null
        }
    )
}

private fun startExport(
    context: android.content.Context,
    path: String,
    book: Book,
    exportTypeIndex: Int
) {
    val exportType = if (exportTypeIndex == 1) "epub" else "txt"
    context.startService<ExportBookService> {
        action = IntentAction.start
        putExtra("bookUrl", book.bookUrl)
        putExtra("exportType", exportType)
        putExtra("exportPath", path)
    }
}

