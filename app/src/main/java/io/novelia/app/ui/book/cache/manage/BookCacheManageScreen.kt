package io.novelia.app.ui.book.cache.manage

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.adaptiveContentPadding
import io.novelia.app.ui.widget.components.AppFloatingActionButton
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.button.AppIconButton
import io.novelia.app.ui.widget.components.button.series.SmallTonalButton
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.card.TextCard
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.image.cover.BookCoverImage
import io.novelia.app.ui.widget.components.progressIndicator.AppCircularProgressIndicator
import io.novelia.app.ui.widget.components.progressIndicator.AppLinearProgressIndicator
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarActionButton
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import io.novelia.app.utils.toastOnUi
import coil.size.Size
import org.koin.androidx.compose.koinViewModel

@Composable
fun BookCacheManageRouteScreen(
    onBackClick: () -> Unit,
    viewModel: BookCacheManageViewModel = koinViewModel()
) {
    LaunchedEffect(Unit) {
        viewModel.onIntent(BookCacheManageIntent.Initialize)
    }
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is BookCacheManageEffect.ShowMessage -> context.toastOnUi(effect.message)
            }
        }
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BookCacheManageScreen(
        state = state,
        onBackClick = onBackClick,
        onIntent = viewModel::onIntent
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookCacheManageScreen(
    state: BookCacheManageUiState,
    onBackClick: () -> Unit,
    onIntent: (BookCacheManageIntent) -> Unit,
) {
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()
    var pendingDeleteBook by remember { mutableStateOf<BookCacheBookItem?>(null) }
    var pendingDeleteChapter by remember { mutableStateOf<Pair<BookCacheBookItem, BookCacheChapterItem>?>(null) }
    var searchVisible by rememberSaveable { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val allBooks = state.shelfBooks + state.notShelfBooks
    val hasRunningDownload = allBooks.any { it.hasActiveDownload }
    val hasDownloadTarget = allBooks.any { !it.isWenku && it.cachedCount < it.totalCount }
    val shelfBooksTitle = stringResource(R.string.cache_manage_shelf_books)
    val shelfEmptyText = stringResource(R.string.cache_manage_shelf_empty)
    val notShelfTitle = stringResource(R.string.cache_manage_not_shelf)
    val notShelfEmptyText = stringResource(R.string.cache_manage_not_shelf_empty)

    AppScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            GlassMediumFlexibleTopAppBar(
                title = stringResource(R.string.cache_management),
                subtitle = state.downloadSummary.takeIf { it.isNotBlank() },
                navigationIcon = {
                    TopBarNavigationButton(onClick = onBackClick)
                },
                actions = {
                    TopBarActionButton(
                        onClick = { searchVisible = true },
                        imageVector = Icons.Default.Search,
                        contentDescription = stringResource(R.string.cache_manage_search)
                    )
                    TopBarActionButton(
                        onClick = { onIntent(BookCacheManageIntent.Refresh) },
                        imageVector = Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.refresh)
                    )
                },
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            if (hasRunningDownload || hasDownloadTarget) {
                AppFloatingActionButton(
                    onClick = {
                        if (hasRunningDownload) {
                            onIntent(BookCacheManageIntent.StopAllDownloads)
                        } else {
                            onIntent(BookCacheManageIntent.StartAllDownloads)
                        }
                    },
                    icon = if (hasRunningDownload) Icons.Default.Stop else Icons.Default.Download,
                    tooltipText = stringResource(
                        if (hasRunningDownload) R.string.cache_manage_stop_download
                        else R.string.cache_manage_start_download
                    )
                )
            }
        }
    ) { paddingValues ->
        if (state.isLoading) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                AppCircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = paddingValues.calculateTopPadding())
            ) {
                AnimatedVisibility(
                    visible = searchVisible,
                    enter = expandVertically(),
                    exit = shrinkVertically(),
                ) {
                    CacheSearchField(
                        query = state.searchQuery,
                        focusRequester = searchFocusRequester,
                        onQueryChange = {
                            onIntent(BookCacheManageIntent.SearchQueryChanged(it))
                        },
                        onFocusLost = {
                            searchVisible = false
                            if (state.searchQuery.isNotEmpty()) {
                                onIntent(BookCacheManageIntent.SearchQueryChanged(""))
                            }
                        },
                    )
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .pointerInput(searchVisible) {
                            if (!searchVisible) return@pointerInput
                            awaitPointerEventScope {
                                awaitPointerEvent(PointerEventPass.Initial)
                                focusManager.clearFocus(force = true)
                            }
                        },
                    contentPadding = adaptiveContentPadding(
                        top = 0.dp,
                        bottom = paddingValues.calculateBottomPadding() + 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                if (state.searchQuery.isNotBlank() && allBooks.isEmpty()) {
                    item(key = "cache-search-empty") {
                        TextCard(
                            text = stringResource(R.string.cache_manage_no_match),
                            modifier = Modifier.fillMaxWidth(),
                            verticalPadding = 12.dp,
                            horizontalPadding = 12.dp
                        )
                    }
                } else {
                    if (state.searchQuery.isBlank() || state.shelfBooks.isNotEmpty()) {
                        cacheSection(
                            title = shelfBooksTitle,
                            emptyText = shelfEmptyText,
                            books = state.shelfBooks,
                            expandedBookUrls = state.expandedBookUrls,
                            chaptersByBookUrl = state.chaptersByBookUrl,
                            onToggleExpanded = { bookUrl ->
                                onIntent(BookCacheManageIntent.ToggleBookExpanded(bookUrl))
                            },
                            onIntent = onIntent,
                            onDeleteBook = { pendingDeleteBook = it },
                            onDeleteChapter = { book, chapter -> pendingDeleteChapter = book to chapter }
                        )
                    }
                    if (state.searchQuery.isBlank() || state.notShelfBooks.isNotEmpty()) {
                        cacheSection(
                            title = notShelfTitle,
                            emptyText = notShelfEmptyText,
                            books = state.notShelfBooks,
                            expandedBookUrls = state.expandedBookUrls,
                            chaptersByBookUrl = state.chaptersByBookUrl,
                            onToggleExpanded = { bookUrl ->
                                onIntent(BookCacheManageIntent.ToggleBookExpanded(bookUrl))
                            },
                            onIntent = onIntent,
                            onDeleteBook = { pendingDeleteBook = it },
                            onDeleteChapter = { book, chapter -> pendingDeleteChapter = book to chapter }
                        )
                    }
                }
            }
        }
    }
    }

    DeleteBookCacheDialog(
        item = pendingDeleteBook,
        onConfirm = { item ->
            onIntent(BookCacheManageIntent.DeleteBookCache(item.bookUrl))
            pendingDeleteBook = null
        },
        onDismiss = { pendingDeleteBook = null }
    )
    DeleteChapterCacheDialog(
        item = pendingDeleteChapter,
        onConfirm = { book, chapter ->
            onIntent(
                BookCacheManageIntent.DeleteChapterCache(
                    book.bookUrl,
                    chapter.chapterUrl,
                    chapter.title,
                    chapter.index,
                )
            )
            pendingDeleteChapter = null
        },
        onDismiss = { pendingDeleteChapter = null }
    )
}

@Composable
private fun CacheSearchField(
    query: String,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    onFocusLost: () -> Unit,
) {
    var hadFocus by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .focusRequester(focusRequester)
            .onFocusChanged { focusState ->
                if (focusState.isFocused) {
                    hadFocus = true
                } else if (hadFocus) {
                    hadFocus = false
                    onFocusLost()
                }
            },
        placeholder = { AppText(stringResource(R.string.cache_manage_search_hint)) },
        leadingIcon = {
            AppIcon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
            )
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                AppIconButton(onClick = { onQueryChange("") }) {
                    AppIcon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.cache_manage_clear_search),
                    )
                }
            }
        } else {
            null
        },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
    )
}

private fun LazyListScope.cacheSection(
    title: String,
    emptyText: String,
    books: List<BookCacheBookItem>,
    expandedBookUrls: Set<String>,
    chaptersByBookUrl: Map<String, List<BookCacheChapterItem>>,
    onToggleExpanded: (String) -> Unit,
    onIntent: (BookCacheManageIntent) -> Unit,
    onDeleteBook: (BookCacheBookItem) -> Unit,
    onDeleteChapter: (BookCacheBookItem, BookCacheChapterItem) -> Unit,
) {
    item(key = "$title-header") {
        AppText(
            text = title,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            style = LegadoTheme.typography.titleSmallEmphasized,
            color = LegadoTheme.colorScheme.primary
        )
    }
    if (books.isEmpty()) {
        item(key = "$title-empty") {
            TextCard(
                text = emptyText,
                modifier = Modifier.fillMaxWidth(),
                verticalPadding = 12.dp,
                horizontalPadding = 12.dp
            )
        }
    } else {
        books.forEach { item ->
            val bookUrl = item.bookUrl
            val expanded = expandedBookUrls.contains(bookUrl)
            item(key = "$title-book-$bookUrl") {
                BookCacheBookCard(
                    item = item,
                    expanded = expanded,
                    onToggleExpanded = { onToggleExpanded(bookUrl) },
                    onIntent = onIntent,
                    onDeleteBook = onDeleteBook,
                    modifier = Modifier.animateItem()
                )
            }
            if (expanded) {
                items(
                    items = chaptersByBookUrl[bookUrl].orEmpty(),
                    key = { chapter -> "$title-chapter-$bookUrl-${chapter.chapterUrl}" }
                ) { chapter ->
                    BookCacheChapterRow(
                        item = chapter,
                        modifier = Modifier.animateItem(),
                        onDownload = {
                            onIntent(
                                BookCacheManageIntent.DownloadChapter(
                                    bookUrl,
                                    chapter.index
                                )
                            )
                        },
                        onStop = {
                            onIntent(
                                BookCacheManageIntent.StopChapterDownload(
                                    bookUrl,
                                    chapter.index
                                )
                            )
                        },
                        onDelete = { onDeleteChapter(item, chapter) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BookCacheBookCard(
    item: BookCacheBookItem,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onIntent: (BookCacheManageIntent) -> Unit,
    onDeleteBook: (BookCacheBookItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        label = "BookCacheExpandArrow"
    )
    NormalCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onToggleExpanded,
        containerColor = LegadoTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (item.isWenku) {
                    BookCoverImage(
                        name = item.name,
                        author = item.author,
                        path = item.coverPath,
                        sourceOrigin = item.sourceOrigin,
                        memoryCacheKey = item.coverPath?.let { "$it#book-cache-manage" },
                        modifier = Modifier
                            .width(48.dp)
                            .height(72.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        warmSeedColor = false,
                        requestBuilder = {
                            size(Size(96, 144))
                        },
                    )
                }
                AppIcon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer(rotationZ = arrowRotation)
                )
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = item.name,
                        style = LegadoTheme.typography.titleSmallEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    AppText(
                        text = item.author,
                        style = LegadoTheme.typography.labelSmallEmphasized,
                        color = LegadoTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextCard(
                    text = if (item.isWenku) {
                        stringResource(
                            R.string.cache_manage_volume_count,
                            item.cachedCount,
                            item.totalCount,
                        )
                    } else {
                        "${item.cachedCount}/${item.totalCount}"
                    },
                    backgroundColor = LegadoTheme.colorScheme.cardContainer,
                )
            }
            AppLinearProgressIndicator(
                progress = item.progress,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppText(
                    text = if (item.isWenku) {
                        stringResource(
                            R.string.cache_manage_wenku_summary,
                            item.cachedCount,
                            item.totalCount,
                        )
                    } else {
                        stringResource(
                            R.string.cache_manage_download_status,
                            item.downloadingCount,
                            item.waitingCount,
                            item.pausedCount,
                            item.errorCount,
                        )
                    },
                    modifier = Modifier.weight(1f),
                    style = LegadoTheme.typography.labelMediumEmphasized,
                    color = LegadoTheme.colorScheme.onSurfaceVariant
                )
                if (!item.isWenku && (item.hasDownloadTask || item.cachedCount < item.totalCount)) {
                    SmallTonalButton(
                        onClick = {
                            if (item.hasActiveDownload) {
                                onIntent(BookCacheManageIntent.StopBookDownload(item.bookUrl))
                            } else {
                                onIntent(BookCacheManageIntent.StartBookDownload(item.bookUrl))
                            }
                        },
                        icon = if (item.hasActiveDownload) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = stringResource(
                            when {
                                item.hasActiveDownload -> R.string.cache_manage_pause_book
                                item.isPaused -> R.string.cache_manage_resume_book
                                else -> R.string.cache_manage_start_book
                            }
                        )
                    )
                }
                SmallTonalButton(
                    onClick = { onDeleteBook(item) },
                    icon = Icons.Default.Delete,
                    contentDescription = stringResource(R.string.delete)
                )
            }
        }
    }
}

@Composable
private fun BookCacheChapterRow(
    item: BookCacheChapterItem,
    modifier: Modifier = Modifier,
    onDownload: () -> Unit,
    onStop: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = 12.dp,
                vertical = 4.dp
            ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            AppText(
                text = item.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = LegadoTheme.typography.titleSmallEmphasized
            )
            AppText(
                text = chapterStatusText(item),
                maxLines = 1,
                style = LegadoTheme.typography.labelSmall,
                color = if (item.isError) {
                    LegadoTheme.colorScheme.error
                } else if (item.isCached) {
                    LegadoTheme.colorScheme.primary
                } else {
                    LegadoTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        if (item.isWaiting || item.isDownloading) {
            SmallTonalButton(
                onClick = onStop,
                icon = Icons.Default.Stop,
                contentDescription = stringResource(R.string.cache_manage_pause_chapter)
            )
        } else if (!item.isWenkuVolume && (item.isPaused || !item.isCached)) {
            SmallTonalButton(
                onClick = onDownload,
                icon = Icons.Default.Download,
                contentDescription = stringResource(
                    if (item.isPaused) R.string.cache_manage_resume_chapter
                    else R.string.cache_manage_download_chapter
                )
            )
        }
        SmallTonalButton(
            onClick = onDelete,
            icon = Icons.Default.Delete,
            contentDescription = stringResource(R.string.delete)
        )
    }
}

@Composable
private fun chapterStatusText(item: BookCacheChapterItem): String {
    return when {
        item.isDownloading -> stringResource(R.string.cache_manage_status_downloading)
        item.isWaiting -> stringResource(R.string.cache_manage_status_waiting)
        item.isPaused -> stringResource(R.string.cache_manage_status_paused)
        item.isError -> stringResource(R.string.cache_manage_status_failed)
        item.isCached -> stringResource(R.string.cache_manage_status_cached)
        else -> stringResource(R.string.cache_manage_status_not_cached)
    }
}

@Composable
private fun DeleteBookCacheDialog(
    item: BookCacheBookItem?,
    onConfirm: (BookCacheBookItem) -> Unit,
    onDismiss: () -> Unit,
) {
    AppAlertDialog(
        show = item != null,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.delete),
        text = stringResource(
            R.string.cache_manage_delete_book_message,
            item?.name.orEmpty(),
        ),
        confirmText = stringResource(android.R.string.ok),
        onConfirm = { item?.let(onConfirm) },
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = onDismiss
    )
}

@Composable
private fun DeleteChapterCacheDialog(
    item: Pair<BookCacheBookItem, BookCacheChapterItem>?,
    onConfirm: (BookCacheBookItem, BookCacheChapterItem) -> Unit,
    onDismiss: () -> Unit,
) {
    AppAlertDialog(
        show = item != null,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.delete),
        text = if (item?.second?.isWenkuVolume == true) {
            stringResource(
                R.string.cache_manage_delete_volume_message,
                item.second.title,
            )
        } else {
            stringResource(
                R.string.cache_manage_delete_chapter_message,
                item?.second?.title.orEmpty(),
            )
        },
        confirmText = stringResource(android.R.string.ok),
        onConfirm = { item?.let { onConfirm(it.first, it.second) } },
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = onDismiss
    )
}

