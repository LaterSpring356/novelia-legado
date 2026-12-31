package io.novelia.app.ui.main.bookshelf

import android.content.ClipData
import android.content.res.Configuration
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.BookmarkRemove
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.base.BaseRuleEvent
import io.novelia.app.data.entities.BookGroup
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.data.novelia.favoredIdOfBooks
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.model.PrivateUnlockTarget
import io.novelia.app.help.security.BiometricUnlockLauncher
import io.novelia.app.ui.config.bookshelfConfig.BookshelfChromeMode
import io.novelia.app.ui.config.bookshelfConfig.BookshelfConfig
import io.novelia.app.ui.config.bookshelfConfig.BookshelfHeaderStyle
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.ui.main.bookCoverSharedElementKey
import io.novelia.app.ui.main.bookWebSharedElementKey
import io.novelia.app.ui.main.novelia.bookcard.NoveliaBookCardContentType
import io.novelia.app.ui.main.novelia.bookcard.NoveliaBookCardMapper
import io.novelia.app.ui.main.novelia.bookcard.WebBookCard
import io.novelia.app.ui.main.novelia.bookcard.WenkuBookCard
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.ThemeResolver
import io.novelia.app.ui.main.LocalMainPaneWidthAnimating
import io.novelia.app.ui.theme.adaptiveContentPaddingBookshelf
import io.novelia.app.ui.theme.adaptiveHorizontalPadding
import io.novelia.app.ui.theme.adaptiveHorizontalPaddingTab
import io.novelia.app.ui.widget.components.AppPullToRefresh
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.AppTextField
import io.novelia.app.ui.widget.components.EmptyMessage
import io.novelia.app.ui.widget.components.SearchBar
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.privacy.PrivateLockedPage
import io.novelia.app.ui.widget.components.privacy.findFragmentActivity
import io.novelia.app.ui.widget.components.button.series.SmallPlainButton
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.card.TextCard
import io.novelia.app.ui.widget.components.divider.PillHeaderDivider
import io.novelia.app.ui.widget.components.filePicker.FilePickerSheet
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.icon.AppIcons
import io.novelia.app.ui.widget.components.lazylist.FastScrollLazyVerticalGrid
import io.novelia.app.ui.widget.components.list.TopFloatingStickyItem
import io.novelia.app.ui.widget.components.log.AppLogSheet
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenu
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenuItem
import io.novelia.app.ui.widget.components.progressIndicator.AppCircularProgressIndicator
import io.novelia.app.ui.widget.components.tabRow.AppTabRow
import io.novelia.app.ui.widget.components.tabRow.AppTabRowIconButton
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarScrollBehavior
import io.novelia.app.ui.widget.components.topbar.TopBarActionButton
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import io.novelia.app.ui.main.MainUiWarmup
import io.novelia.app.ui.main.pager.LocalMainPageIndex
import io.novelia.app.ui.main.pager.LocalMainPagerBottomBarState
import io.novelia.app.ui.main.pager.LocalMainPagerBottomTabsEnabled
import io.novelia.app.ui.main.pager.LocalMainPagerTopBarHost
import io.novelia.app.ui.main.pager.MainPagerBottomTabBar
import io.novelia.app.ui.main.pager.MainPagerPageChromeEffect
import org.koin.androidx.compose.koinViewModel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState

@OptIn(
    ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class,
    ExperimentalMaterial3ExpressiveApi::class, ExperimentalSharedTransitionApi::class,
    ExperimentalAnimationApi::class
)
@Composable
fun BookshelfScreen(
    viewModel: BookshelfViewModel = koinViewModel(),
    scrollToTopRequest: Long = 0L,
    onBookClick: (BookShelfItem) -> Unit,
    onBookLongClick: (book: BookShelfItem, sharedCoverKey: String?) -> Unit,
    onNavigateToSearch: (String) -> Unit,
    onNavigateToCache: (Long, NoveliaContentKind?) -> Unit,
    onRequireLogin: (String) -> Unit = {},
    // 私密功能需要本地密码，未设置时引导去设置页（上游 7b1e90e02a）
    onNavigateToSettings: () -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    ReportDrawnWhen { !uiState.isInitialLoading }

    // Let the useful bookshelf frame and one follow-up frame commit before warm work starts.
    LaunchedEffect(uiState.isInitialLoading) {
        if (uiState.isInitialLoading) return@LaunchedEffect
        withFrameNanos { }
        withFrameNanos { }
        MainUiWarmup.markWarm()
    }

    val clipboardManager = LocalClipboard.current
    val snackbarHostState = remember { SnackbarHostState() }

    // ===== 私密内容解锁（上游 7b1e90e02a）=====
    val context = LocalContext.current
    val unlockTitle = stringResource(R.string.private_unlock_title)
    val unlockSubtitle = stringResource(R.string.private_unlock_subtitle)
    val unlockUsePassword = stringResource(R.string.private_unlock_use_password)

    /** 系统生物验证框必须由 FragmentActivity 承载；拿不到宿主就直接用应用内密码 */
    fun launchBiometricUnlock(target: PrivateUnlockTarget) {
        val activity = context.findFragmentActivity()
        if (activity == null) {
            viewModel.showOverlay(BookshelfOverlay.PrivatePassword(target))
            return
        }
        val envelope = viewModel.biometricEnvelopeSnapshot()
        BiometricUnlockLauncher.launch(
            activity = activity,
            title = unlockTitle,
            subtitle = unlockSubtitle,
            negativeButtonText = unlockUsePassword,
            ciphertext = envelope?.first,
            iv = envelope?.second,
            onPassword = { password ->
                viewModel.submitPrivatePassword(target, password)
            },
            onFallback = {
                viewModel.showOverlay(BookshelfOverlay.PrivatePassword(target))
            },
            onError = { message ->
                scope.launch { snackbarHostState.showSnackbar(message) }
            },
        )
    }

    LaunchedEffect(Unit) {
        viewModel.privateEffects.collect { effect ->
            when (effect) {
                is PrivateShelfEffect.RequestBiometricUnlock -> launchBiometricUnlock(effect.target)
                PrivateShelfEffect.NavigateToLocalPasswordSettings -> onNavigateToSettings()
                is PrivateShelfEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
            }
        }
    }

    // 解锁是"一致性关键"的动作：等这本书不再是锁定态、且重新出现在列表里之后再打开，
    // 否则事件会早于状态更新而丢失（privateAccess 必须进 key："每次验证"频率下
    // 验证成功只把目标写进授权集合，列表内容一眼不变）。
    LaunchedEffect(
        uiState.pendingOpenBookUrl,
        uiState.privateAccess,
        uiState.items,
        uiState.allGroupBooks
    ) {
        val url = uiState.pendingOpenBookUrl ?: return@LaunchedEffect
        val bookUi = uiState.items.firstOrNull { it.book.bookUrl == url }
            ?: uiState.allGroupBooks.values.asSequence()
                .flatMap { it.asSequence() }
                .firstOrNull { it.book.bookUrl == url }
            ?: return@LaunchedEffect
        if (uiState.isBookLocked(bookUi)) return@LaunchedEffect
        viewModel.consumePendingOpenBook()
        onBookClick(bookUi.book)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is BaseRuleEvent.ShowSnackbar -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = event.actionLabel,
                        withDismissAction = true
                    )
                    if (result == SnackbarResult.ActionPerformed && event.url != null) {
                        clipboardManager.setClipEntry(
                            ClipEntry(
                                ClipData.newPlainText(
                                    "url",
                                    event.url
                                )
                            )
                        )
                    }
                }
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri ->
            uri?.let { viewModel.exportToUri(it, uiState.items) }
        }
    )

    // 静默同步：per-page LifecycleOwner 的 ON_RESUME 同时覆盖「切到书架 Tab」与「应用回前台」
    // （MainScreen 每页独立生命周期：非前台页封顶 STARTED，前台页跟随 Activity）。
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.silentSyncIfStale()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val activeOverlay = uiState.activeOverlay
    val showGroupMenu = activeOverlay == BookshelfOverlay.GroupMenu
    val isEditMode = uiState.isEditMode
    val selectedBookUrls = uiState.selectedBookUrls
    val isInFolderRoot = uiState.isInFolderRoot
    val bookGroupStyle = uiState.bookGroupStyle

    val transitionState = remember { SeekableTransitionState(isInFolderRoot) }
    val folderTransition = rememberTransition(transitionState, label = "FolderTransition")
    LaunchedEffect(isInFolderRoot) {
        if (transitionState.targetState != isInFolderRoot) {
            transitionState.animateTo(isInFolderRoot)
        }
    }

    val pagerState = rememberPagerState(
        initialPage = uiState.selectedGroupIndex.coerceAtLeast(0),
        pageCount = { uiState.groups.size }
    )
    val latestGroups by rememberUpdatedState(uiState.groups)
    val latestSelectedGroupId by rememberUpdatedState(uiState.selectedGroupId)

    LaunchedEffect(uiState.selectedGroupIndex, uiState.groups.size) {
        if (uiState.groups.isNotEmpty()
            && uiState.selectedGroupIndex in uiState.groups.indices
            && pagerState.currentPage != uiState.selectedGroupIndex
        ) {
            pagerState.scrollToPage(uiState.selectedGroupIndex)
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val groups = latestGroups
                if (groups.isNotEmpty() && page in groups.indices) {
                    val targetGroupId = groups[page].groupId
                    if (latestSelectedGroupId != targetGroupId) {
                        viewModel.changeGroup(targetGroupId)
                    }
                }
            }
    }

    // pagerState.settledPage 是高频快照读，留在 derivedStateOf 内以免扩散到整个 Screen 作用域；
    // remember 的 key 必须覆盖 lambda 读到的 uiState 字段，否则会永久缓存首次组合的 uiState。
    val currentTabGroupId by remember(uiState.groups) {
        derivedStateOf {
            uiState.groups.getOrNull(pagerState.settledPage)?.groupId ?: BookGroup.IdAll
        }
    }
    val searchGroupExists =
        uiState.allGroups.any { it.groupId == uiState.selectedGroupId }
    val currentGroupId by remember(uiState.isSearch, uiState.selectedGroupId, searchGroupExists) {
        derivedStateOf {
            if (uiState.isSearch && searchGroupExists) {
                uiState.selectedGroupId
            } else {
                currentTabGroupId
            }
        }
    }
    val isUsingStandaloneSearchGroup by remember(uiState.isSearch, uiState.groups) {
        derivedStateOf {
            uiState.isSearch && uiState.groups.none { it.groupId == currentGroupId }
        }
    }
    val currentGroupBookCount = uiState.currentGroupBookCount

    val clearSelection = {
        viewModel.clearSelection()
    }
    val exitEditMode = {
        viewModel.exitEditMode()
    }
    val toggleEditMode = {
        viewModel.toggleEditMode()
    }
    val toggleBookSelection: (String) -> Unit = { bookUrl ->
        viewModel.toggleBookSelection(bookUrl)
    }

    val latestIsInFolderRoot by rememberUpdatedState(uiState.isInFolderRoot)
    LaunchedEffect(Unit) {
        // currentPage 读进 snapshotFlow：不要作为 LaunchedEffect key 在组合期订阅
        // （拖拽过半屏 currentPage 翻转会连带 BookshelfScreen 本体重组）
        snapshotFlow { pagerState.currentPage to latestIsInFolderRoot }
            .collect { viewModel.clearSelection() }
    }

    BackHandler(enabled = isEditMode) {
        if (selectedBookUrls.isNotEmpty()) {
            clearSelection()
        } else {
            exitEditMode()
        }
    }

    val currentGroupName = uiState.currentGroupName

    PredictiveBackHandler(enabled = bookGroupStyle == 2 && !isInFolderRoot && !isEditMode) { progress ->
        try {
            progress.collect { backEvent ->
                transitionState.seekTo(backEvent.progress, targetState = true)
            }
            viewModel.setInFolderRoot(true)
            transitionState.animateTo(true)
        } catch (e: CancellationException) {
            transitionState.animateTo(false)
        }
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val folderLayout by remember(isLandscape) {
        derivedStateOf { BookshelfConfig.layout(BookshelfChromeMode.Folder, isLandscape) }
    }
    val bookshelfFolderLayoutMode = folderLayout.mode
    val bookshelfFolderLayoutGrid = folderLayout.gridColumns
    val bookshelfFolderLayoutList = folderLayout.listColumns
    val currentMenuGroupId by remember(uiState.isSearch, uiState.selectedGroupId) {
        derivedStateOf { if (uiState.isSearch) uiState.selectedGroupId else currentTabGroupId }
    }
    val editStickySummary = if (uiState.isEditMode) {
        BookshelfEditStickySummary(
            selectedCount = uiState.selectedBookUrls.size,
            currentGroupTotalCount = currentGroupBookCount,
            groupName = currentGroupName,
            showGroupName = uiState.bookGroupStyle != 0
        )
    } else {
        null
    }

    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()
    var showTopBarMenu by remember { mutableStateOf(false) }
    val toggleContentKind: () -> Unit = {
        if (!isEditMode) {
            val next = if (uiState.contentKind == NoveliaContentKind.Web) {
                NoveliaContentKind.Wenku
            } else {
                NoveliaContentKind.Web
            }
            viewModel.changeContentKind(next)
        }
    }
    val onSearchClick = {
        if (BookshelfConfig.bookshelfSearchActionDirectToSearchState.value) {
            onNavigateToSearch(uiState.searchKey.trim())
        } else {
            val active = !uiState.isSearch
            viewModel.onIntent(BookshelfIntent.SetSearchMode(active))
            if (!active && uiState.selectedGroupId != currentTabGroupId) {
                viewModel.changeGroup(currentTabGroupId)
            }
        }
    }

    val pagerTopBarHost = LocalMainPagerTopBarHost.current
    val pagerBottomBarState = LocalMainPagerBottomBarState.current
    val pagerBottomTabsEnabled = LocalMainPagerBottomTabsEnabled.current
    val mainPageIndex = LocalMainPageIndex.current
    LaunchedEffect(pagerState.currentPage) {
        pagerBottomBarState?.reveal()
    }
    val bookshelfTopBarActions: @Composable RowScope.() -> Unit = {
        AnimatedVisibility(visible = isEditMode) {
            TopBarActionButton(
                onClick = { viewModel.selectAllVisible() },
                imageVector = Icons.Default.SelectAll,
                contentDescription = stringResource(R.string.select_all)
            )
        }
        AnimatedVisibility(visible = isEditMode) {
            TopBarActionButton(
                onClick = { viewModel.invertVisibleSelection() },
                imageVector = Icons.Default.Refresh,
                contentDescription = stringResource(R.string.revert_selection)
            )
        }
        AnimatedVisibility(visible = isEditMode) {
            TopBarActionButton(
                onClick = {
                    if (selectedBookUrls.isNotEmpty()) {
                        viewModel.showOverlay(BookshelfOverlay.BatchDownloadConfirmDialog)
                    }
                },
                imageVector = Icons.Default.Download,
                contentDescription = stringResource(R.string.action_download)
            )
        }
        AnimatedVisibility(visible = isEditMode) {
            TopBarActionButton(
                onClick = {
                    if (selectedBookUrls.isNotEmpty()) {
                        viewModel.showOverlay(
                            BookshelfOverlay.MoveToFavored(selectedBookUrls)
                        )
                    }
                },
                imageVector = Icons.Default.Bookmarks,
                contentDescription = stringResource(R.string.bookshelf_move_to_favored)
            )
        }
        AnimatedVisibility(visible = isEditMode) {
            TopBarActionButton(
                onClick = { viewModel.requestCreateSeries() },
                imageVector = Icons.Default.Bookmarks,
                contentDescription = stringResource(R.string.bookshelf_group_as_series)
            )
        }
        AnimatedVisibility(visible = isEditMode && uiState.privateAccess.hasPassword) {
            val targetPrivate = uiState.items.none {
                it.book.bookUrl in selectedBookUrls && it.isPrivate
            }
            TopBarActionButton(
                onClick = {
                    if (selectedBookUrls.isNotEmpty()) {
                        viewModel.setBooksPrivate(selectedBookUrls, targetPrivate)
                    }
                },
                imageVector = Icons.Default.Lock,
                contentDescription = stringResource(
                    if (targetPrivate) {
                        R.string.private_mark_book
                    } else {
                        R.string.private_unmark_book
                    }
                )
            )
        }

        if (!isEditMode) {
            val isCloudTab = NoveliaShelfTabs.isCloudTab(currentTabGroupId)
            val filterActive = if (uiState.contentKind == NoveliaContentKind.Web) {
                uiState.cloudWebFilter.isActive
            } else {
                uiState.cloudWenkuFilter.isActive
            }
            AnimatedVisibility(visible = isCloudTab) {
                TopBarActionButton(
                    onClick = {
                        viewModel.showOverlay(BookshelfOverlay.CloudFilterSheet)
                    },
                    imageVector = AppIcons.Filter,
                    tint = if (filterActive) {
                        LegadoTheme.colorScheme.primary
                    } else {
                        LegadoTheme.colorScheme.onSurface
                    },
                    contentDescription = stringResource(R.string.screen)
                )
            }
            Box {
                TopBarActionButton(
                    onClick = { showTopBarMenu = true },
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.more_menu)
                )
                RoundDropdownMenu(
                    expanded = showTopBarMenu,
                    onDismissRequest = { showTopBarMenu = false }
                ) { dismiss ->
                    RoundDropdownMenuItem(
                        text = stringResource(R.string.update_toc),
                        onClick = { viewModel.upToc(uiState.items); dismiss() },
                        leadingIcon = { Icon(Icons.Default.Refresh, null) }
                    )
                    RoundDropdownMenuItem(
                        text = stringResource(R.string.layout_setting),
                        onClick = {
                            viewModel.showOverlay(BookshelfOverlay.ConfigSheet)
                            dismiss()
                        },
                        leadingIcon = { Icon(Icons.Default.GridView, null) }
                    )
                    RoundDropdownMenuItem(
                        text = stringResource(R.string.group_manage),
                        onClick = {
                            viewModel.showOverlay(BookshelfOverlay.FavoredFolderManage)
                            dismiss()
                        },
                        leadingIcon = { Icon(Icons.Outlined.ViewCarousel, null) }
                    )
                    RoundDropdownMenuItem(
                        text = stringResource(R.string.selection_mode),
                        onClick = {
                            toggleEditMode()
                            dismiss()
                        },
                        leadingIcon = { Icon(Icons.Default.Edit, null) }
                    )
                    if (!uiState.isLoggedIn) {
                        RoundDropdownMenuItem(
                            text = stringResource(R.string.bookshelf_clear_local_cache),
                            onClick = {
                                viewModel.showOverlay(
                                    BookshelfOverlay.ClearLocalShelfConfirmDialog
                                )
                                dismiss()
                            },
                            leadingIcon = { Icon(Icons.Default.Delete, null) }
                        )
                    }
                    RoundDropdownMenuItem(
                        text = stringResource(R.string.bookshelf_management),
                        onClick = {
                            val groupId =
                                uiState.groups.getOrNull(uiState.selectedGroupIndex)?.groupId
                                    ?: -1L
                            onNavigateToCache(groupId, uiState.contentKind)
                            dismiss()
                        },
                        leadingIcon = { Icon(Icons.Default.Bookmarks, null) }
                    )
                    RoundDropdownMenuItem(
                        text = stringResource(R.string.export_bookshelf),
                        onClick = {
                            viewModel.showOverlay(BookshelfOverlay.ExportSheet)
                            dismiss()
                        },
                        leadingIcon = { Icon(Icons.Default.UploadFile, null) }
                    )
                    RoundDropdownMenuItem(
                        text = stringResource(R.string.log),
                        onClick = {
                            viewModel.showOverlay(BookshelfOverlay.LogSheet)
                            dismiss()
                        },
                        leadingIcon = { Icon(Icons.Default.History, null) }
                    )
                }
            }
        }

}
    val bookshelfGroupTabs: @Composable () -> Unit = {
        if (bookGroupStyle == 0 && uiState.groups.isEmpty()) {
            // groups 异步到达前以空 tab 行占位：顶栏高度保持稳定，
            // 避免数据到达后一帧长高把整页顶下去（冷启动跳动）
            AppTabRow(
                tabTitles = emptyList(),
                selectedTabIndex = 0,
                onTabSelected = {},
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (bookGroupStyle == 0 && uiState.groups.isNotEmpty()) {
            val selectedTabIndex =
                pagerState.currentPage.coerceIn(0, uiState.groups.size - 1)
            val tabTitles = remember(uiState.groups) {
                uiState.groups.map { it.groupName }
            }
            val showExpandButton by BookshelfConfig.shouldShowExpandButtonState

            AppTabRow(
                tabTitles = tabTitles,
                selectedTabIndex = selectedTabIndex,
                onTabSelected = { index ->
                    scope.launch { pagerState.animateScrollToPage(index) }
                },
                horizontalPadding = 12.dp,
                trailingAction = if (showExpandButton) {
                    {
                        Box(modifier = Modifier) {
                            AppTabRowIconButton(
                                icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                                contentDescription = stringResource(R.string.group_manage),
                                onClick = {
                                    if (showGroupMenu) {
                                        viewModel.dismissOverlay()
                                    } else {
                                        viewModel.showOverlay(BookshelfOverlay.GroupMenu)
                                    }
                                },
                                checked = showGroupMenu,
                            )
                            RoundDropdownMenu(
                            expanded = showGroupMenu,
                            onDismissRequest = { viewModel.dismissOverlay() }
                        ) { dismiss ->
                            uiState.groups.forEachIndexed { index, group ->
                                RoundDropdownMenuItem(
                                    text = group.groupName,
                                    onClick = {
                                        if (uiState.isSearch) {
                                            viewModel.changeGroup(group.groupId)
                                        }
                                        scope.launch {
                                            pagerState.animateScrollToPage(index)
                                        }
                                        dismiss()
                                    },
                                    trailingIcon = {
                                        val isSelected = if (uiState.isSearch) {
                                            uiState.selectedGroupId == group.groupId
                                        } else {
                                            selectedTabIndex == index
                                        }
                                        if (isSelected) {
                                            Icon(
                                                Icons.Default.Check,
                                                null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                )
                            }

                            if (uiState.isSearch) {
                                val allGroup = uiState.allGroups.firstOrNull {
                                    it.groupId == BookGroup.IdAll
                                }
                                val hiddenGroups = uiState.allGroups.filter {
                                    !it.show && it.groupId != BookGroup.IdAll
                                }

                                if (allGroup != null || hiddenGroups.isNotEmpty()) {
                                    PillHeaderDivider(
                                        title = "${stringResource(R.string.all)} / ${
                                            stringResource(R.string.hide)
                                        }"
                                    )

                                    allGroup?.let { group ->
                                        RoundDropdownMenuItem(
                                            text = group.groupName,
                                            onClick = {
                                                viewModel.changeGroup(group.groupId)
                                                dismiss()
                                            },
                                            trailingIcon = {
                                                if (uiState.selectedGroupId == group.groupId) {
                                                    Icon(
                                                        Icons.Default.Check,
                                                        null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        )
                                    }

                                    hiddenGroups.forEach { group ->
                                        RoundDropdownMenuItem(
                                            text = group.groupName,
                                            onClick = {
                                                viewModel.changeGroup(group.groupId)
                                                dismiss()
                                            },
                                            trailingIcon = {
                                                if (uiState.selectedGroupId == group.groupId) {
                                                    Icon(
                                                        Icons.Default.Check,
                                                        null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        }
                    }
                } else null,
            )
        }

}
    val bookshelfSearchContent: @Composable () -> Unit = {
        AnimatedVisibility(
            modifier = Modifier.adaptiveHorizontalPadding(),
            visible = uiState.isSearch,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            SearchBar(
                query = uiState.searchKey,
                onQueryChange = { viewModel.setSearchKey(it) },
                onSearch = { },
            )
        }
    }
    if (pagerTopBarHost != null) {
        MainPagerPageChromeEffect(
            host = pagerTopBarHost,
            pageIndex = mainPageIndex,
            subtitle = uiState.subtitle,
            actions = {
                TopBarActionButton(
                    onClick = onSearchClick,
                    onLongClick = {
                        if (BookshelfConfig.bookshelfSearchActionDirectToSearch) {
                            viewModel.onIntent(BookshelfIntent.SetSearchMode(true))
                        } else {
                            onNavigateToSearch(uiState.searchKey.trim())
                        }
                    },
                    imageVector = AppIcons.Search,
                    contentDescription = stringResource(R.string.search),
                )
                TopBarActionButton(
                    onClick = toggleContentKind,
                    imageVector = Icons.Default.SwapHoriz,
                    contentDescription = stringResource(R.string.novelia_switch_kind),
                )
                bookshelfTopBarActions()
            },
            bottomContent = {
                bookshelfSearchContent()
                if (!pagerBottomTabsEnabled) bookshelfGroupTabs()
            },
        )
    }

    AppScaffold(
        modifier = if (pagerTopBarHost != null) {
            Modifier
        } else {
            Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
        },
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (pagerTopBarHost != null && pagerBottomTabsEnabled) {
                MainPagerBottomTabBar(
                    visible = bookGroupStyle == 0 &&
                        uiState.groups.isNotEmpty() &&
                        !uiState.isEditMode &&
                        pagerBottomBarState?.hidden != true,
                ) {
                    bookshelfGroupTabs()
                }
            }
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .padding(
                        bottom = 72.dp + WindowInsets.navigationBars
                            .asPaddingValues()
                            .calculateBottomPadding()
                    )
            )
        },
        topBar = {
            if (pagerTopBarHost == null) {
                BookshelfTopBar(
                    uiState = uiState,
                    scrollBehavior = scrollBehavior,
                    onSearchClick = onSearchClick,
                    onSearchLongClick = {
                        if (BookshelfConfig.bookshelfSearchActionDirectToSearch) {
                            viewModel.onIntent(BookshelfIntent.SetSearchMode(true))
                        } else {
                            onNavigateToSearch(uiState.searchKey.trim())
                        }
                    },
                    onSearchQueryChange = { viewModel.setSearchKey(it) },
                    onSearchSubmit = { },
                    onClearSearch = { viewModel.setSearchKey("") },
                    onToggleContentKind = toggleContentKind,
                    actions = bookshelfTopBarActions,
                    bottomContent = { bookshelfGroupTabs() }
                )
            }
        }
    ) { paddingValues ->
        val currentGroup by remember {
            derivedStateOf {
                if (uiState.isSearch) {
                    uiState.allGroups.firstOrNull { it.groupId == currentGroupId }
                } else {
                    uiState.groups.getOrNull(pagerState.settledPage)
                }
            }
        }
        val pullToRefreshEnabled by remember {
            derivedStateOf { (currentGroup?.enableRefresh ?: true) && !isEditMode }
        }

        Box(Modifier.fillMaxSize()) {
            AppPullToRefresh(
                isRefreshing = uiState.isRefreshing,
                onRefresh = { viewModel.refreshBooks(uiState.items) },
                modifier = Modifier,
                enabled = pullToRefreshEnabled,
                topPadding = paddingValues.calculateTopPadding()
            ) {
                folderTransition.AnimatedContent(
                transitionSpec = {
                    val easing = FastOutSlowInEasing
                    val duration = 480
                    if (targetState) {
                        (fadeIn(animationSpec = tween(duration, easing = easing)) +
                                scaleIn(
                                    initialScale = 1.2f,
                                    animationSpec = tween(duration, easing = easing)
                                ))
                            .togetherWith(fadeOut(animationSpec = tween(duration, easing = easing)) +
                                    scaleOut(
                                        targetScale = 0.8f,
                                        animationSpec = tween(duration, easing = easing)
                                    )
                            )
                    } else {
                        (fadeIn(animationSpec = tween(duration, easing = easing)) +
                                scaleIn(
                                    initialScale = 0.8f,
                                    animationSpec = tween(duration, easing = easing)
                                ))
                            .togetherWith(fadeOut(animationSpec = tween(duration, easing = easing)) +
                                    scaleOut(
                                        targetScale = 1.2f,
                                        animationSpec = tween(duration, easing = easing)
                                    )
                            )
                    }
                }
            ) { isRoot ->
                if (uiState.groups.isEmpty() && !uiState.isSearch) {
                    if (!uiState.isInitialLoading) {
                        EmptyMessage(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    top = paddingValues.calculateTopPadding(),
                                    bottom = 120.dp
                                ),
                            messageResId = R.string.bookshelf_empty
                        )
                    }
                } else if (bookGroupStyle == 2 && isRoot && !isUsingStandaloneSearchGroup) {
                    // 网络小说没有封面网格形态：文件夹根层强制单列文字列表，不拼封面。
                    val forceWebFolderList = uiState.contentKind == NoveliaContentKind.Web
                    val isGridMode = !forceWebFolderList && bookshelfFolderLayoutMode != 0
                    val folderColumns = when {
                        forceWebFolderList -> 1
                        bookshelfFolderLayoutMode == 0 -> bookshelfFolderLayoutList
                        else -> bookshelfFolderLayoutGrid
                    }
                    val folderCells = if (
                        isGridMode && !BookshelfConfig.bookshelfGridFixedColumns
                    ) {
                        GridCells.Adaptive(
                            minSize = bookshelfGridAdaptiveMinWidthDp(
                                BookshelfConfig.bookshelfGridCoverWidth
                            ).dp
                        )
                    } else {
                        GridCells.Fixed(folderColumns.coerceAtLeast(1))
                    }
                    FastScrollLazyVerticalGrid(
                        columns = folderCells,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                with(sharedTransitionScope) {
                                    if (this != null) Modifier.skipToLookaheadSize() else Modifier
                                }
                            ),
                        contentPadding = adaptiveContentPaddingBookshelf(
                            top = paddingValues.calculateTopPadding(),
                            bottom = if (ThemeConfig.useFloatingBottomBar || ThemeConfig.enableBlur) 120.dp else 8.dp,
                            horizontal = 4.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(if (isGridMode) 8.dp else 0.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        showFastScroll = BookshelfConfig.showBookshelfFastScrollerState.value
                    ) {
                        itemsIndexed(
                            uiState.groups,
                            key = { _, it -> it.groupId }) { index, group ->
                            val countText = if (BookshelfConfig.showBookCountState.value) {
                                uiState.groupBookCounts[group.groupId]?.let {
                                    stringResource(R.string.book_count, it)
                                }
                            } else {
                                null
                            }
                            if (!isGridMode) {
                                BookGroupItemList(
                                    group = group,
                                    previewBooks = uiState.groupPreviews[group.groupId]
                                        ?: emptyList(),
                                    countText = countText,
                                    isCompact = BookshelfConfig.bookshelfLayoutCompactState.value,
                                    titleSmallFont = BookshelfConfig.bookshelfTitleSmallFontState.value,
                                    titleCenter = BookshelfConfig.bookshelfTitleCenterState.value,
                                    titleMaxLines = BookshelfConfig.bookshelfTitleMaxLinesState.value,
                                    coverShadow = BookshelfConfig.bookshelfCoverShadowState.value,
                                    showCoverPreview = !forceWebFolderList,
                                    onClick = {
                                        scope.launch { pagerState.scrollToPage(index) }
                                        viewModel.setInFolderRoot(false)
                                    },
                                    onLongClick = {
                                        viewModel.showOverlay(BookshelfOverlay.GroupEditSheet(group.groupId))
                                    },
                                    onBookClick = if (forceWebFolderList) null else onBookClick
                                )
                            } else {
                                BookGroupItemGrid(
                                    group = group,
                                    previewBooks = uiState.groupPreviews[group.groupId]
                                        ?: emptyList(),
                                    countText = countText,
                                    gridStyle = BookshelfConfig.bookshelfGridLayoutState.value,
                                    titleSmallFont = BookshelfConfig.bookshelfTitleSmallFontState.value,
                                    titleCenter = BookshelfConfig.bookshelfTitleCenterState.value,
                                    titleMaxLines = BookshelfConfig.bookshelfTitleMaxLinesState.value,
                                    coverShadow = BookshelfConfig.bookshelfCoverShadowState.value,
                                    onClick = {
                                        scope.launch { pagerState.scrollToPage(index) }
                                        viewModel.setInFolderRoot(false)
                                    },
                                    onLongClick = {
                                        viewModel.showOverlay(BookshelfOverlay.GroupEditSheet(group.groupId))
                                    }
                                )
                            }
                        }
                    }
                } else {
                    if (isUsingStandaloneSearchGroup) {
                        BookshelfPage(
                            scrollToTopRequest = scrollToTopRequest,
                            paddingValues = paddingValues,
                            books = uiState.items,
                            groupId = uiState.selectedGroupId,
                            contentKind = uiState.contentKind,
                            isLoggedIn = uiState.isLoggedIn,
                            onRequireLogin = { onRequireLogin("bookshelf") },
                            isSearch = uiState.isSearch,
                            isInitialLoading = uiState.isInitialLoading,
                            isShelfSyncing = uiState.isShelfSyncing,
                            updatingBooks = uiState.updatingBooks,
                            isEditMode = uiState.isEditMode,
                            searchKey = uiState.searchKey,
                            selectedBookUrls = selectedBookUrls,
                            canReorderBooks = false,
                            onToggleBookSelection = { toggleBookSelection(it.book.bookUrl) },
                            draggingBooks = null,
                            pendingSavedBooks = null,
                            onDragStarted = {},
                            onMoveBook = { _, _, _ -> },
                            onDragFinished = {},
                            onGlobalSearch = { onNavigateToSearch(uiState.searchKey.trim()) },
                            onBookClick = onBookClick,
                            onBookLongClick = onBookLongClick,
                            isBookLocked = uiState::isBookLocked,
                            onUnlockBook = { url ->
                                viewModel.requestPrivateUnlock(PrivateUnlockTarget.Book(url))
                            },
                            onMoveToFolder = { url ->
                                viewModel.showOverlay(BookshelfOverlay.MoveToFavored(setOf(url)))
                            },
                            onTogglePinned = { url ->
                                viewModel.toggleBookPinned(url)
                            },
                            onRemoveFavorite = { url ->
                                viewModel.removeFavoriteFromShelf(url)
                            },
                            isCurrentPage = true,
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                        )
                    } else {
                        key(uiState.contentKind) {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(
                                        with(sharedTransitionScope) {
                                            if (this != null) Modifier.skipToLookaheadSize() else Modifier
                                        }
                                    ),
                                // 预组相邻分组页：beyond=0 时邻页在拖拽中途才组合，120Hz 下
                                // 一帧装不下整页内容，表现为滑动不跟手（实测 39ms 尖峰）
                                beyondViewportPageCount = 1,
                                key = { pageIndex ->
                                    val groupKey = uiState.groups.getOrNull(pageIndex)?.groupId ?: pageIndex
                                    uiState.contentKind to groupKey
                                }
                            ) { pageIndex ->
                                val group = uiState.groups.getOrNull(pageIndex)
                                if (group != null) {
                                    val isSelectedGroup = group.groupId == uiState.selectedGroupId
                                    val books = if (isSelectedGroup && uiState.isSearch) {
                                        uiState.items
                                    } else {
                                        uiState.allGroupBooks[group.groupId]
                                            ?: persistentListOf()
                                    }
                                    val canReorderBooks = isEditMode &&
                                            !uiState.isSearch &&
                                            (group.bookSort.takeIf { it >= 0 }
                                                ?: uiState.bookshelfSort) == 3 &&
                                            isSelectedGroup
                                    if (uiState.isGroupLocked(group)) {
                                        // 私密分组整页锁定：只有这个分组自己的内容区被替换，
                                        // 分页容器与相邻分组保持可交互（上游 7b1e90e02a）
                                        if (isSelectedGroup) {
                                            PrivateLockedPage(
                                                title = stringResource(R.string.private_locked_group_title),
                                                description = stringResource(
                                                    if (uiState.privateAccess.hasPassword) {
                                                        R.string.private_locked_group_desc
                                                    } else {
                                                        R.string.private_content_no_password
                                                    }
                                                ),
                                                actionText = stringResource(
                                                    if (uiState.privateAccess.hasPassword) {
                                                        R.string.private_verify_and_view
                                                    } else {
                                                        R.string.set_local_password
                                                    }
                                                ),
                                                onAction = {
                                                    if (uiState.privateAccess.hasPassword) {
                                                        viewModel.requestPrivateUnlock(
                                                            PrivateUnlockTarget.Group(group.groupId)
                                                        )
                                                    } else {
                                                        onNavigateToSettings()
                                                    }
                                                },
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(
                                                        top = paddingValues.calculateTopPadding()
                                                    ),
                                            )
                                        }
                                    } else BookshelfPage(
                                        scrollToTopRequest = scrollToTopRequest,
                                        paddingValues = paddingValues,
                                        books = books,
                                        groupId = group.groupId,
                                        contentKind = uiState.contentKind,
                                        isLoggedIn = uiState.isLoggedIn,
                                        onRequireLogin = { onRequireLogin("bookshelf") },
                                        isSearch = uiState.isSearch,
                                        isInitialLoading = uiState.isInitialLoading,
                                        isShelfSyncing = uiState.isShelfSyncing,
                                        updatingBooks = uiState.updatingBooks,
                                        isEditMode = uiState.isEditMode,
                                        searchKey = uiState.searchKey,
                                        selectedBookUrls = selectedBookUrls,
                                        series = uiState.series,
                                        expandedSeriesIds = uiState.expandedSeriesIds,
                                        onToggleSeriesExpanded = viewModel::toggleSeriesExpanded,
                                        onRenameSeries = viewModel::requestRenameSeries,
                                        onDissolveSeries = viewModel::requestDissolveSeries,
                                        onSetSeriesCover = viewModel::setSeriesCoverFromFirstBook,
                                        canReorderBooks = canReorderBooks,
                                        onToggleBookSelection = { toggleBookSelection(it.book.bookUrl) },
                                        draggingBooks = if (isSelectedGroup) {
                                            uiState.draggingBooks
                                        } else {
                                            null
                                        },
                                        pendingSavedBooks = if (isSelectedGroup) {
                                            uiState.pendingSavedBooks
                                        } else {
                                            null
                                        },
                                        onDragStarted = {
                                            if (isSelectedGroup) viewModel.startDraggingBooks(it)
                                        },
                                        onMoveBook = { from, to, currentBooks ->
                                            if (isSelectedGroup) {
                                                viewModel.moveDraggingBook(from, to, currentBooks)
                                            }
                                        },
                                        onDragFinished = {
                                            if (isSelectedGroup) viewModel.finishDraggingBooks()
                                        },
                                        onGlobalSearch = { onNavigateToSearch(uiState.searchKey.trim()) },
                                        onBookClick = onBookClick,
                                        onBookLongClick = onBookLongClick,
                                        isBookLocked = uiState::isBookLocked,
                                        onUnlockBook = { url ->
                                            viewModel.requestPrivateUnlock(
                                                PrivateUnlockTarget.Book(url)
                                            )
                                        },
                                        onMoveToFolder = { url ->
                                            viewModel.showOverlay(BookshelfOverlay.MoveToFavored(setOf(url)))
                                        },
                                        onTogglePinned = { url ->
                                            viewModel.toggleBookPinned(url)
                                        },
                                        onRemoveFavorite = { url ->
                                            viewModel.removeFavoriteFromShelf(url)
                                        },
                                        isCurrentPage = isSelectedGroup,
                                        sharedTransitionScope = sharedTransitionScope,
                                        animatedVisibilityScope = animatedVisibilityScope,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }

            TopFloatingStickyItem(
                item = editStickySummary,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = paddingValues.calculateTopPadding() + 6.dp),
            ) { summary ->
                Box {
                    NormalCard(
                        cornerRadius = 32.dp,
                        containerColor = LegadoTheme.colorScheme.surfaceContainer,
                        contentColor = LegadoTheme.colorScheme.onCardContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(all = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextCard(
                                icon = AppIcons.Close,
                                backgroundColor = LegadoTheme.colorScheme.surfaceContainerHighest,
                                cornerRadius = 16.dp,
                                verticalPadding = 8.dp,
                                horizontalPadding = 8.dp,
                                onClick = exitEditMode
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AppText(
                                text = stringResource(
                                    R.string.bookshelf_selected_count,
                                    summary.selectedCount
                                ),
                                style = LegadoTheme.typography.labelSmallEmphasized
                            )
                            AppText(
                                text = " · ${
                                    stringResource(
                                        R.string.bookshelf_total_count,
                                        summary.currentGroupTotalCount
                                    )
                                }",
                                style = LegadoTheme.typography.labelSmallEmphasized
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            if (summary.showGroupName && !summary.groupName.isNullOrBlank()) {
                                TextCard(
                                    text = summary.groupName,
                                    textStyle = LegadoTheme.typography.labelSmallEmphasized,
                                    backgroundColor = LegadoTheme.colorScheme.surfaceContainerHighest,
                                    cornerRadius = 16.dp,
                                    verticalPadding = 8.dp,
                                    horizontalPadding = 12.dp,
                                    onClick = {
                                        viewModel.showOverlay(BookshelfOverlay.GroupMenu)
                                    }
                                )
                            }
                        }
                    }


                    if (summary.showGroupName) {
                        RoundDropdownMenu(
                            expanded = showGroupMenu,
                            onDismissRequest = { viewModel.dismissOverlay() }
                        ) { dismiss ->
                            uiState.groups.forEach { group ->
                                RoundDropdownMenuItem(
                                    text = group.groupName,
                                    onClick = {
                                        val targetIndex =
                                            uiState.groups.indexOfFirst { it.groupId == group.groupId }
                                        if (targetIndex >= 0) {
                                            scope.launch {
                                                if (pagerState.currentPage != targetIndex) {
                                                    pagerState.animateScrollToPage(targetIndex)
                                                }
                                            }
                                        }
                                        if (uiState.isSearch || uiState.selectedGroupId != group.groupId) {
                                            viewModel.changeGroup(group.groupId)
                                        }
                                        if (bookGroupStyle == 2) {
                                            viewModel.setInFolderRoot(false)
                                        }
                                        dismiss()
                                    },
                                    trailingIcon = {
                                        if (currentMenuGroupId == group.groupId) {
                                            Icon(
                                                Icons.Default.Check,
                                                null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

        }
    }

    BookshelfOverlays(
        activeOverlay = activeOverlay,
        uiState = uiState,
        viewModel = viewModel,
        selectedBookUrls = selectedBookUrls,
        exportLauncher = exportLauncher,
        clearSelection = clearSelection
    )
}

internal fun shouldUseBookshelfNativeKindTitle(
    engine: ComposeEngine,
    isLoading: Boolean,
): Boolean = engine == ComposeEngine.Miuix && !isLoading

@Composable
private fun BookshelfTopBar(
    uiState: BookshelfUiState,
    scrollBehavior: GlassTopAppBarScrollBehavior,
    onSearchClick: () -> Unit,
    onSearchLongClick: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: (String) -> Unit,
    onClearSearch: () -> Unit,
    onToggleContentKind: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: @Composable ColumnScope.() -> Unit = {}
) {
    val searchContentDescription = stringResource(R.string.search)
    val filterContentDescription = stringResource(R.string.bookshelf_filter)
    val searchFirst = BookshelfConfig.bookshelfSearchActionDirectToSearch
    val isCoui = LegadoTheme.composeEngine == ComposeEngine.Coui
    val useNativeKindTitle = shouldUseBookshelfNativeKindTitle(
        LegadoTheme.composeEngine,
        uiState.isLoading,
    )
    val kindTitle = "${stringResource(R.string.novelia_kind_web)} / ${
        stringResource(R.string.novelia_kind_wenku)
    }"
    GlassMediumFlexibleTopAppBar(
        modifier = Modifier.fillMaxWidth(),
        // Miuix 只有字符串标题能进入 GlassTopAppBar 的原生 large/compact title 槽，
        // 从而获得与上游一致的收缩、居中和状态栏 inset。Composable 标题会绕过该布局。
        title = when {
            uiState.isLoading -> stringResource(R.string.loading)
            useNativeKindTitle -> kindTitle
            else -> uiState.title.ifEmpty { stringResource(R.string.bookshelf) }
        },
        useCharMode = uiState.isLoading,
        subtitle = uiState.subtitle,
        // COUI 的操作区较宽，用稍小一号标题避免横向截断。
        titleContent = if (uiState.isLoading || useNativeKindTitle) {
            null
        } else {
            {
                if (isCoui) {
                    CompositionLocalProvider(
                        LocalTextStyle provides LegadoTheme.typography.headlineSmall
                    ) {
                        BookshelfKindTitle(
                            kind = uiState.contentKind,
                            enabled = !uiState.isEditMode,
                            onToggle = onToggleContentKind,
                        )
                    }
                } else {
                    BookshelfKindTitle(
                        kind = uiState.contentKind,
                        enabled = !uiState.isEditMode,
                        onToggle = onToggleContentKind,
                    )
                }
            }
        },
        onTitleClick = if (useNativeKindTitle) onToggleContentKind else null,
        scrollBehavior = scrollBehavior,
        actions = {
            TopBarActionButton(
                onClick = onSearchClick,
                onLongClick = onSearchLongClick,
                onLongClickLabel = if (searchFirst) filterContentDescription else searchContentDescription,
                imageVector = AppIcons.Search,
                contentDescription = if (searchFirst) searchContentDescription else filterContentDescription,
            )
            actions()
        },
        bottomContent = {
            AnimatedVisibility(
                modifier = Modifier.adaptiveHorizontalPadding(),
                visible = uiState.isSearch,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                SearchBar(
                    query = uiState.searchKey,
                    onQueryChange = onSearchQueryChange,
                    onSearch = onSearchSubmit,
                    trailingIcon = {
                        if (uiState.searchKey.isNotEmpty()) {
                            SmallPlainButton(
                                modifier = Modifier.padding(horizontal = 4.dp),
                                onClick = onClearSearch,
                                icon = AppIcons.Close,
                                contentDescription = stringResource(R.string.clear)
                            )
                        }
                    }
                )
            }
            bottomContent()
        }
    )
}

@Composable
private fun BookshelfOverlays(
    activeOverlay: BookshelfOverlay?,
    uiState: BookshelfUiState,
    viewModel: BookshelfViewModel,
    selectedBookUrls: Set<String>,
    exportLauncher: ManagedActivityResultLauncher<String, Uri?>,
    clearSelection: () -> Unit
) {
    val contentKind = uiState.contentKind
    // 应用内密码解锁（生物不可用/用户选了"使用密码"时的兜底）（上游 7b1e90e02a）
    if (activeOverlay is BookshelfOverlay.PrivatePassword) {
        var password by remember { mutableStateOf("") }
        AppAlertDialog(
            show = true,
            onDismissRequest = { viewModel.dismissOverlay() },
            title = stringResource(R.string.private_unlock_password_title),
            content = {
                AppTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = stringResource(R.string.private_unlock_password_title),
                    backgroundColor = LegadoTheme.colorScheme.surface,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmText = stringResource(R.string.ok),
            onConfirm = {
                viewModel.submitPrivatePassword(activeOverlay.target, password)
            },
            dismissText = stringResource(R.string.cancel),
            onDismiss = { viewModel.dismissOverlay() },
        )
    }
    BookshelfConfigSheet(
        show = activeOverlay == BookshelfOverlay.ConfigSheet,
        onIntent = viewModel::onIntent,
        onDismissRequest = { viewModel.dismissOverlay() },
        kind = contentKind,
        isLoggedIn = uiState.isLoggedIn,
        onRefreshCache = {
            viewModel.refreshShelfCache()
            viewModel.dismissOverlay()
        },
    )
    // 云夹管理（当前 kind）；不再走 Legado book_groups 管理壳
    val favoredFolderBookCounts = remember(uiState.groups, uiState.allGroupBooks) {
        buildMap {
            for (group in uiState.groups) {
                val favoredId = group.noveliaFavoredId ?: continue
                put(favoredId, uiState.allGroupBooks[group.groupId]?.size ?: 0)
            }
        }
    }
    FavoredFolderManageSheet(
        show = activeOverlay == BookshelfOverlay.FavoredFolderManage,
        kind = contentKind,
        onDismissRequest = { viewModel.dismissOverlay() },
        onCreate = { title, done -> viewModel.createFavoredFolder(title, done) },
        onRename = { id, title, done -> viewModel.renameFavoredFolder(id, title, done) },
        onDelete = { id -> viewModel.onDeleteFolderRequested(id) },
        onReorder = { orderedIds -> viewModel.reorderFavoredFolders(orderedIds) },
        isLoggedIn = uiState.isLoggedIn,
        bookCounts = favoredFolderBookCounts,
        showBookCount = BookshelfConfig.showBookCountState.value,
    )

    if (activeOverlay is BookshelfOverlay.GroupEditSheet) {
        val editGroupUi = uiState.groups.firstOrNull { it.groupId == activeOverlay.groupId }
        val favoredId = editGroupUi?.noveliaFavoredId
        if (favoredId != null) {
            // 合成夹 tab 长按 -> 进入该夹 rename（initialFavoredId 驱动自动进入 Rename）
            FavoredFolderManageSheet(
                show = true,
                kind = contentKind,
                onDismissRequest = { viewModel.dismissOverlay() },
                onCreate = { title, done -> viewModel.createFavoredFolder(title, done) },
                onRename = { id, title, done -> viewModel.renameFavoredFolder(id, title, done) },
                onDelete = { id -> viewModel.onDeleteFolderRequested(id) },
                onReorder = { orderedIds -> viewModel.reorderFavoredFolders(orderedIds) },
                isLoggedIn = uiState.isLoggedIn,
                initialFavoredId = favoredId,
                bookCounts = favoredFolderBookCounts,
                showBookCount = BookshelfConfig.showBookCountState.value,
            )
        }
    }

    val moveOverlay = activeOverlay as? BookshelfOverlay.MoveToFavored
    val moveCurrentFavoredId = remember(moveOverlay?.bookUrls, uiState.allGroupBooks) {
        val urls = moveOverlay?.bookUrls ?: return@remember null
        favoredIdOfBooks(urls) { url ->
            uiState.allGroupBooks.values.firstNotNullOfOrNull { books ->
                books.firstOrNull { it.book.bookUrl == url }
            }?.let { NoveliaShelfTabs.favoredIdFromVariable(it.book.variable) }
        }
    }
    FavoredFolderPickerSheet(
        show = moveOverlay != null,
        kind = contentKind,
        title = stringResource(R.string.bookshelf_move_to_favored),
        currentFavoredId = moveCurrentFavoredId,
        onDismissRequest = { viewModel.dismissOverlay() },
        onConfirm = { favoredId ->
            val urls = moveOverlay?.bookUrls.orEmpty()
            viewModel.moveBooksToFavoredFolder(urls, favoredId)
            viewModel.dismissOverlay()
            if (urls.size > 1) clearSelection()
        },
        isLoggedIn = uiState.isLoggedIn,
        onCreate = { title, onCreated ->
            viewModel.createFavoredFolderForResult(title, onCreated)
        },
        onDelete = { id -> viewModel.onDeleteFolderFromPicker(id) },
    )

    val createSeriesOverlay = activeOverlay as? BookshelfOverlay.CreateSeries
    BookshelfSeriesNameDialog(
        show = createSeriesOverlay != null,
        title = stringResource(R.string.bookshelf_series_name),
        initialName = "",
        confirmText = stringResource(R.string.bookshelf_series_create),
        onConfirm = viewModel::createSeries,
        onDismiss = { viewModel.dismissOverlay() },
    )

    val renameSeriesOverlay = activeOverlay as? BookshelfOverlay.RenameSeries
    BookshelfSeriesNameDialog(
        show = renameSeriesOverlay != null,
        title = stringResource(R.string.bookshelf_series_rename),
        initialName = renameSeriesOverlay?.name.orEmpty(),
        confirmText = stringResource(R.string.ok),
        onConfirm = { newName ->
            renameSeriesOverlay?.let { viewModel.renameSeries(it.name, newName) }
        },
        onDismiss = { viewModel.dismissOverlay() },
    )

    val dissolveSeriesOverlay = activeOverlay as? BookshelfOverlay.DissolveSeries
    AppAlertDialog(
        show = dissolveSeriesOverlay != null,
        onDismissRequest = { viewModel.dismissOverlay() },
        title = stringResource(R.string.bookshelf_series_dissolve),
        text = stringResource(
            R.string.bookshelf_series_dissolve_confirm,
            dissolveSeriesOverlay?.name.orEmpty(),
        ),
        confirmText = stringResource(R.string.ok),
        onConfirm = {
            dissolveSeriesOverlay?.let { viewModel.dissolveSeries(it.name) }
        },
        dismissText = stringResource(R.string.cancel),
        onDismiss = { viewModel.dismissOverlay() },
    )

    FilePickerSheet(
        show = activeOverlay == BookshelfOverlay.ExportSheet,
        onDismissRequest = { viewModel.dismissOverlay() },
        title = stringResource(R.string.export_bookshelf),
        onSelectSysDir = {
            viewModel.dismissOverlay()
            exportLauncher.launch("bookshelf.json")
        },
        onUpload = {
            viewModel.dismissOverlay()
            viewModel.uploadBookshelf(uiState.items)
        }
    )

    AppLogSheet(
        show = activeOverlay == BookshelfOverlay.LogSheet,
        onDismissRequest = { viewModel.dismissOverlay() }
    )

    AppAlertDialog(
        show = activeOverlay == BookshelfOverlay.ClearLocalShelfConfirmDialog,
        onDismissRequest = { viewModel.dismissOverlay() },
        title = stringResource(R.string.bookshelf_clear_local_cache),
        text = stringResource(R.string.bookshelf_clear_local_cache_confirm),
        confirmText = stringResource(R.string.clear),
        onConfirm = { viewModel.clearLocalShelf() },
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = { viewModel.dismissOverlay() }
    )

    AppAlertDialog(
        show = activeOverlay == BookshelfOverlay.BatchDownloadConfirmDialog,
        onDismissRequest = { viewModel.dismissOverlay() },
        title = stringResource(R.string.draw),
        text = stringResource(R.string.sure_cache_book),
        confirmText = stringResource(android.R.string.ok),
        onConfirm = {
            viewModel.dismissOverlay()
            viewModel.downloadBooks(selectedBookUrls)
        },
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = { viewModel.dismissOverlay() }
    )

    if (uiState.isLoading) {
        Dialog(onDismissRequest = {}) {
            NormalCard(
                cornerRadius = 12.dp,
                containerColor = LegadoTheme.colorScheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppCircularProgressIndicator()
                    uiState.loadingText?.let {
                        AppText(
                            text = it,
                            modifier = Modifier.padding(top = 16.dp),
                            style = LegadoTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }

    BookshelfCloudFilterSheet(
        show = activeOverlay == BookshelfOverlay.CloudFilterSheet,
        kind = uiState.contentKind,
        webFilter = uiState.cloudWebFilter,
        wenkuFilter = uiState.cloudWenkuFilter,
        canViewNsfw = uiState.canViewNsfw,
        onDismissRequest = { viewModel.dismissOverlay() },
        onToggleProvider = { viewModel.toggleCloudWebProvider(it) },
        onInvertProviders = { viewModel.invertCloudWebProviders() },
        onSetWebType = { viewModel.setCloudWebFilter(type = it) },
        onSetWebLevel = { viewModel.setCloudWebFilter(level = it) },
        onSetWenkuLevel = { viewModel.setCloudWenkuFilter(it) },
        onClear = {
            if (uiState.contentKind == NoveliaContentKind.Web) {
                viewModel.clearCloudWebFilter()
            } else {
                viewModel.clearCloudWenkuFilter()
            }
        },
    )
}

private data class BookshelfEditStickySummary(
    val selectedCount: Int,
    val currentGroupTotalCount: Int,
    val groupName: String?,
    val showGroupName: Boolean,
)

@Composable
fun BookshelfPage(
    scrollToTopRequest: Long,
    paddingValues: PaddingValues,
    books: ImmutableList<BookUiItem>,
    groupId: Long,
    contentKind: NoveliaContentKind = NoveliaContentKind.Web,
    isLoggedIn: Boolean = true,
    onRequireLogin: () -> Unit = {},
    isSearch: Boolean,
    isInitialLoading: Boolean,
    isShelfSyncing: Boolean,
    updatingBooks: ImmutableSet<String>,
    isEditMode: Boolean,
    searchKey: String,
    selectedBookUrls: ImmutableSet<String>,
    series: ImmutableList<BookshelfSeriesUi> = persistentListOf(),
    expandedSeriesIds: ImmutableSet<String> = persistentSetOf(),
    onToggleSeriesExpanded: (String) -> Unit = {},
    onRenameSeries: (String) -> Unit = {},
    onDissolveSeries: (String) -> Unit = {},
    onSetSeriesCover: (String) -> Unit = {},
    canReorderBooks: Boolean,
    onToggleBookSelection: (BookUiItem) -> Unit,
    draggingBooks: ImmutableList<BookUiItem>?,
    pendingSavedBooks: ImmutableList<BookUiItem>?,
    onDragStarted: (ImmutableList<BookUiItem>) -> Unit,
    onMoveBook: (fromIndex: Int, toIndex: Int, currentBooks: ImmutableList<BookUiItem>) -> Unit,
    onDragFinished: () -> Unit,
    onGlobalSearch: () -> Unit,
    onBookClick: (BookShelfItem) -> Unit,
    onBookLongClick: (BookShelfItem, String?) -> Unit,
    /** 私密书锁定判定（上游 7b1e90e02a）：锁定卡片走脱敏渲染，点击转解锁 */
    isBookLocked: (BookUiItem) -> Boolean = { false },
    onUnlockBook: (String) -> Unit = {},
    onMoveToFolder: (String) -> Unit = {},
    onTogglePinned: (String) -> Unit = {},
    onRemoveFavorite: (String) -> Unit = {},
    isCurrentPage: Boolean = true,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    if (books.isEmpty()) {
        if (!isCurrentPage) return
        if (isSearch) {
            EmptyMessage(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = paddingValues.calculateTopPadding(),
                        bottom = 120.dp
                    ),
                message = stringResource(R.string.bookshelf_empty_global_search),
                buttonText = stringResource(R.string.global_search),
                onButtonClick = onGlobalSearch
            )
        } else if (isShelfSyncing) {
            EmptyMessage(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = paddingValues.calculateTopPadding(),
                        bottom = 120.dp
                    ),
                message = stringResource(R.string.bookshelf_syncing),
                isLoading = true,
            )
        } else if (!isInitialLoading) {
            val showLoginCta = !isLoggedIn && NoveliaShelfTabs.isCloudTab(groupId)
            EmptyMessage(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = paddingValues.calculateTopPadding(),
                        bottom = 120.dp
                    ),
                message = if (showLoginCta) {
                    stringResource(R.string.bookshelf_cloud_login_hint)
                } else {
                    stringResource(R.string.bookshelf_empty)
                },
                buttonText = if (showLoginCta) stringResource(R.string.login) else stringResource(R.string.search),
                onButtonClick = if (showLoginCta) onRequireLogin else onGlobalSearch,
            )
        }
        return
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val tabLayout by remember(isLandscape) {
        derivedStateOf { BookshelfConfig.layout(BookshelfChromeMode.Tab, isLandscape) }
    }
    val bookshelfLayoutMode = tabLayout.mode
    val bookshelfLayoutGrid = tabLayout.gridColumns
    val bookshelfLayoutList = tabLayout.listColumns
    // 网络 kind 的云 Tab 默认列表；文库 / 本地跟配置
    val forceWebList = NoveliaShelfTabs.isCloudTab(groupId) && contentKind == NoveliaContentKind.Web
    val columns by remember(groupId, contentKind, tabLayout) {
        derivedStateOf {
            when {
                forceWebList -> 1
                bookshelfLayoutMode == 0 -> bookshelfLayoutList
                else -> bookshelfLayoutGrid
            }
        }
    }
    val isGridMode by remember(groupId, contentKind, tabLayout) {
        derivedStateOf {
            !forceWebList && bookshelfLayoutMode != 0
        }
    }
    val bookItemGridStyle by BookshelfConfig.bookshelfGridLayoutState
    val bookItemImmersive by BookshelfConfig.bookshelfGridImmersiveState
    val immersiveGrid = isGridMode && bookItemGridStyle != 0 && bookItemImmersive
    val bookItemIsCompact by BookshelfConfig.bookshelfLayoutCompactState
    val bookItemTitleSmallFont by BookshelfConfig.bookshelfTitleSmallFontState
    val bookItemTitleCenter by BookshelfConfig.bookshelfTitleCenterState
    val bookItemTitleMaxLines by BookshelfConfig.bookshelfTitleMaxLinesState
    val showShelfTags = BookshelfConfig.bookshelfShowTag
    val showCustomTags = BookshelfConfig.bookshelfShowCustomTags
    val showSourceTags = BookshelfConfig.bookshelfShowSourceTags
    val showWordCount = BookshelfConfig.bookshelfShowWordCount
    val bookItemCoverShadow by BookshelfConfig.bookshelfCoverShadowState
    val bookItemShowDivider by BookshelfConfig.bookshelfShowDividerState
    val bookItemListCoverWidth by BookshelfConfig.bookshelfListCoverWidthState
    val bookItemGridCoverWidth by BookshelfConfig.bookshelfGridCoverWidthState
    val bookItemGridFixedCoverWidth by BookshelfConfig.bookshelfGridFixedCoverWidthState
    val showFastScroll by BookshelfConfig.showBookshelfFastScrollerState
    val totalHorizontalPadding =
        if (immersiveGrid) 0.dp
        else if (ThemeResolver.isMiuixEngine(LegadoTheme.composeEngine)) 12.dp else 16.dp
    val gridContentHorizontalPadding = totalHorizontalPadding / 2
    val gridInnerHorizontalPadding = totalHorizontalPadding / 2
    val hapticFeedback = LocalHapticFeedback.current
    val displayBooks = draggingBooks ?: pendingSavedBooks ?: books
    val foldedBooks = if (draggingBooks != null || pendingSavedBooks != null) {
        displayBooks
    } else {
        foldSeriesBooks(displayBooks, series, expandedSeriesIds)
    }
    val reorderEnabled = canReorderBooks && series.isEmpty()
    val gridState = rememberLazyGridState()
    LaunchedEffect(scrollToTopRequest, isCurrentPage) {
        if (scrollToTopRequest > 0L && isCurrentPage) {
            gridState.animateScrollToItem(0)
        }
    }
    val reorderableState = rememberReorderableLazyGridState(gridState) { from, to ->
        if (reorderEnabled) {
            onMoveBook(from.index, to.index, displayBooks)
            hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
    }
    LaunchedEffect(reorderableState.isAnyItemDragging) {
        if (!reorderableState.isAnyItemDragging) {
            onDragFinished()
        }
    }

    // 云书长按动作菜单（移到收藏夹 / 打开阅读器）
    var bookActionTarget by remember { mutableStateOf<BookUiItem?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .then(
                with(sharedTransitionScope) {
                    if (this != null) Modifier.skipToLookaheadSize() else Modifier
                }
            )
    ) {
        // 固定列数时必须严格采用用户配置，不能再按封面宽度二次收敛。
        val effectiveColumns = if (isGridMode) {
            resolveBookshelfGridMetrics(
                availableWidthDp = maxWidth.value - if (immersiveGrid) 0f else 16f,
                configuredColumns = columns,
                configuredCoverWidthDp = BookshelfConfig.bookshelfGridCoverWidth,
                fixedColumns = BookshelfConfig.bookshelfGridFixedColumns,
                fixedCoverWidth = BookshelfConfig.bookshelfGridFixedCoverWidth,
                immersive = immersiveGrid,
            ).columns
        } else {
            columns.coerceAtLeast(1)
        }
        val gridCells = if (isGridMode && !BookshelfConfig.bookshelfGridFixedColumns) {
            GridCells.Adaptive(
                minSize = bookshelfGridAdaptiveMinWidthDp(
                    BookshelfConfig.bookshelfGridCoverWidth,
                    immersiveGrid,
                ).dp
            )
        } else {
            GridCells.Fixed(effectiveColumns)
        }
        FastScrollLazyVerticalGrid(
            columns = gridCells,
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                .semantics(mergeDescendants = true) { contentDescription = "bookshelf_list" }
                .then(
                    with(sharedTransitionScope) {
                        if (this != null) Modifier.skipToLookaheadSize() else Modifier
                    }
                ),
            contentPadding = adaptiveContentPaddingBookshelf(
                top = paddingValues.calculateTopPadding(),
                bottom = if (ThemeConfig.useFloatingBottomBar || ThemeConfig.enableBlur) 120.dp else 8.dp,
                horizontal = if (immersiveGrid) 0.dp else 8.dp
            ),
            verticalArrangement = Arrangement.spacedBy(
                when {
                    immersiveGrid -> 1.dp
                    isGridMode -> 8.dp
                    else -> 0.dp
                }
            ),
            horizontalArrangement = Arrangement.spacedBy(if (immersiveGrid) 1.dp else 8.dp),
            showFastScroll = showFastScroll,
            beyondBoundsItemCount = if (isGridMode) effectiveColumns * 2 else 0,
        ) {
            val headerStyle = BookshelfConfig.bookshelfHeaderStyle
            if (headerStyle != BookshelfHeaderStyle.Hidden) {
                item(
                    key = "bookshelf-header",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    BookshelfHeader(
                        style = headerStyle,
                        books = books.map { it.book },
                        onOpen = onBookClick,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
            }
            if (series.isNotEmpty()) {
                item(
                    key = "bookshelf-series-row",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    BookshelfSeriesRow(
                        series = series,
                        expandedSeriesIds = expandedSeriesIds,
                        onToggleExpanded = onToggleSeriesExpanded,
                        onRename = onRenameSeries,
                        onDissolve = onDissolveSeries,
                        onSetCover = onSetSeriesCover,
                        modifier = Modifier.padding(vertical = if (immersiveGrid) 2.dp else 8.dp),
                    )
                }
            }
            items(
                items = foldedBooks,
                key = { it.book.bookUrl },
                contentType = { bookUi ->
                    when {
                        bookUi.book.origin == NoveliaBookMirror.ORIGIN_WEB ->
                            NoveliaBookCardContentType.WebList
                        bookUi.book.origin == NoveliaBookMirror.ORIGIN_WENKU && isGridMode ->
                            NoveliaBookCardContentType.WenkuGrid
                        bookUi.book.origin == NoveliaBookMirror.ORIGIN_WENKU ->
                            NoveliaBookCardContentType.WenkuList
                        else -> if (isGridMode) "bookshelf-grid" else "bookshelf-list"
                    }
                },
            ) { bookUi ->
                            val isSelected = selectedBookUrls.contains(bookUi.book.bookUrl)
                            val isNoveliaWeb = bookUi.book.origin == NoveliaBookMirror.ORIGIN_WEB
                            val isNoveliaWenku = bookUi.book.origin == NoveliaBookMirror.ORIGIN_WENKU
                            val itemLocked = isBookLocked(bookUi)
                val sharedElementKey = if (isCurrentPage) {
                    if (isNoveliaWeb) {
                        bookWebSharedElementKey(
                            bookUi.book.bookUrl,
                            "bookshelf:$groupId",
                        )
                    } else {
                        bookCoverSharedElementKey(
                            bookUi.book.bookUrl,
                            "bookshelf:$groupId",
                        )
                    }
                } else {
                    null
                }
                // Network novels are list-only even if BookshelfConfig is grid.
                val effectiveGrid = isGridMode && !isNoveliaWeb
                ReorderableItem(
                    state = reorderableState,
                    key = bookUi.book.bookUrl,
                    enabled = reorderEnabled
                ) { isDragging ->
                    val itemModifier = Modifier
                        .then(
                            if (isGridMode &&
                                LocalMainPaneWidthAnimating.current &&
                                !gridState.isScrollInProgress &&
                                !reorderableState.isAnyItemDragging
                            ) {
                                Modifier.animateItem(
                                    fadeInSpec = null,
                                    placementSpec = tween(180, easing = FastOutSlowInEasing),
                                    fadeOutSpec = null,
                                )
                            } else {
                                Modifier
                            }
                        )
                        .then(                            if (reorderEnabled) {
                                Modifier.longPressDraggableHandle(
                                    onDragStarted = {
                                        onDragStarted(displayBooks)
                                        hapticFeedback.performHapticFeedback(
                                            HapticFeedbackType.GestureThresholdActivate
                                        )
                                    },
                                    onDragStopped = {
                                        hapticFeedback.performHapticFeedback(
                                            HapticFeedbackType.GestureEnd
                                        )
                                    }
                                )
                            } else {
                                Modifier
                            }
                        )
                        .graphicsLayer {
                            alpha = if (isDragging) 0.5f else 1f
                        }
                    val onItemClick = {
                        if (isEditMode) {
                            onToggleBookSelection(bookUi)
                        } else if (isBookLocked(bookUi)) {
                            // 点击脱敏的私密书籍：等同于点了一次"验证"（上游 7b1e90e02a）
                            onUnlockBook(bookUi.book.bookUrl)
                        } else if (isNoveliaWeb || isNoveliaWenku) {
                            // Novelia cards open detail first; long-press opens reader.
                            onBookLongClick(bookUi.book, sharedElementKey)
                        } else {
                            onBookClick(bookUi.book)
                        }
                    }
                    val onItemLongClick: (() -> Unit)? = if (reorderEnabled) {
                        null
                    } else {
                        {
                            if (isEditMode) {
                                onToggleBookSelection(bookUi)
                            } else if (isBookLocked(bookUi)) {
                                onUnlockBook(bookUi.book.bookUrl)
                            } else if (isNoveliaWeb || isNoveliaWenku) {
                                bookActionTarget = bookUi
                            } else {
                                onBookLongClick(bookUi.book, sharedElementKey)
                            }
                        }
                    }
                        when {
                            // 锁定的私密书一律走通用脱敏卡片：Novelia 云卡/文库卡里
                            // 是真实书名/简介的直排文本，改造成本高且易漏，统一兜底
                            itemLocked -> {
                                BookItem(
                                    bookUi = bookUi,
                                    modifier = itemModifier,
                                    layoutMode = if (effectiveGrid) bookshelfLayoutMode else 0,
                                    isSelected = isSelected,
                                    gridStyle = bookItemGridStyle,
                                    immersive = immersiveGrid,
                                    isCompact = bookItemIsCompact,
                                    isUpdating = updatingBooks.contains(bookUi.book.bookUrl),
                                    isLocked = true,
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    sharedCoverKey = sharedElementKey,
                                    onClick = onItemClick,
                                    onLongClick = onItemLongClick,
                                )
                            }
                            isNoveliaWeb -> {
                            val card = remember(bookUi, showShelfTags, showCustomTags, showSourceTags, showWordCount) {
                                NoveliaBookCardMapper.webFromShelfItem(bookUi.book,
                                    showTags = showShelfTags, showCustomTags = showCustomTags,
                                    showSourceTags = showSourceTags, showWordCount = showWordCount)
                            }
                            WebBookCard(
                                item = card,
                                modifier = itemModifier,
                                titleMaxLines = bookItemTitleMaxLines,
                                titleSmallFont = bookItemTitleSmallFont,
                                showDivider = bookItemShowDivider,
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                sharedCardKey = sharedElementKey,
                                showPinned = bookUi.book.isPinned,
                                isSelected = isSelected,
                                onClick = onItemClick,
                                onLongClick = onItemLongClick,
                            )
                        }
                        isNoveliaWenku -> {
                            val card = remember(bookUi, showShelfTags, showCustomTags, showSourceTags, showWordCount) {
                                NoveliaBookCardMapper.wenkuFromShelfItem(bookUi.book,
                                    showTags = showShelfTags, showCustomTags = showCustomTags,
                                    showSourceTags = showSourceTags, showWordCount = showWordCount)
                            }
                            WenkuBookCard(
                                item = card,
                                adaptCoverAspectRatio = false,
                                isGrid = effectiveGrid,
                                modifier = itemModifier,
                                titleMaxLines = bookItemTitleMaxLines,
                                titleSmallFont = bookItemTitleSmallFont,
                                gridStyle = bookItemGridStyle,
                                coverShadow = bookItemCoverShadow,
                                showDivider = bookItemShowDivider,
                                listCoverWidth = bookItemListCoverWidth,
                                gridCoverWidth = if (immersiveGrid || !bookItemGridFixedCoverWidth) {
                                    null
                                } else {
                                    bookItemGridCoverWidth
                                },
                                immersive = immersiveGrid,
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                sharedCoverKey = sharedElementKey,
                                showPinned = bookUi.book.isPinned,
                                isSelected = isSelected,
                                onClick = onItemClick,
                                onLongClick = onItemLongClick,
                            )
                        }
                        else -> {
                                BookItem(
                                    bookUi = bookUi,
                                    modifier = itemModifier,
                                    layoutMode = if (effectiveGrid) bookshelfLayoutMode else 0,
                                    isSelected = isSelected,
                                    gridStyle = bookItemGridStyle,
                                    immersive = immersiveGrid,
                                    isCompact = bookItemIsCompact,
                                    isUpdating = updatingBooks.contains(bookUi.book.bookUrl),
                                    titleSmallFont = bookItemTitleSmallFont,
                                    titleCenter = bookItemTitleCenter,
                                    titleMaxLines = bookItemTitleMaxLines,
                                    coverShadow = bookItemCoverShadow,
                                    isSearchMode = isSearch,
                                    searchKey = searchKey,
                                    isLocked = itemLocked,
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    sharedCoverKey = sharedElementKey,
                                    onClick = onItemClick,
                                    onLongClick = onItemLongClick,
                                )
                        }
                    }
                }
            }
        }

        // 云书长按动作菜单
        var showRemoveConfirm by remember { mutableStateOf<String?>(null) }
        bookActionTarget?.let { targetBook ->
            RoundDropdownMenu(
                expanded = true,
                onDismissRequest = { bookActionTarget = null },
            ) { dismiss ->
                RoundDropdownMenuItem(
                    text = stringResource(R.string.to_top),
                    onClick = {
                        val url = targetBook.book.bookUrl
                        dismiss()
                        bookActionTarget = null
                        onTogglePinned(url)
                    },
                    leadingIcon = { Icon(Icons.Default.PushPin, null) },
                    isSelected = targetBook.book.isPinned,
                )
                RoundDropdownMenuItem(
                    text = stringResource(R.string.bookshelf_move_to_favored),
                    onClick = {
                        val url = targetBook.book.bookUrl
                        dismiss()
                        bookActionTarget = null
                        onMoveToFolder(url)
                    },
                    leadingIcon = { Icon(Icons.Default.Bookmarks, null) },
                )
                RoundDropdownMenuItem(
                    text = stringResource(R.string.bookshelf_remove_favorite),
                    onClick = {
                        val url = targetBook.book.bookUrl
                        dismiss()
                        bookActionTarget = null
                        showRemoveConfirm = url
                    },
                    leadingIcon = { Icon(Icons.Default.BookmarkRemove, null) },
                )
                RoundDropdownMenuItem(
                    text = stringResource(R.string.read),
                    onClick = {
                        val book = targetBook.book
                        if (isBookLocked(targetBook)) {
                            dismiss()
                            bookActionTarget = null
                            onUnlockBook(book.bookUrl)
                            return@RoundDropdownMenuItem
                        }
                        val key = if (book.origin == NoveliaBookMirror.ORIGIN_WEB) {
                            bookWebSharedElementKey(book.bookUrl, "bookshelf:$groupId")
                        } else {
                            bookCoverSharedElementKey(book.bookUrl, "bookshelf:$groupId")
                        }
                        dismiss()
                        bookActionTarget = null
                        onBookClick(book)
                    },
                    leadingIcon = { Icon(Icons.Default.Link, null) },
                )
            }
        }
        RemoveFavoriteConfirmDialog(
            show = showRemoveConfirm != null,
            onDismiss = { showRemoveConfirm = null },
            onConfirm = {
                val url = showRemoveConfirm
                showRemoveConfirm = null
                if (url != null) onRemoveFavorite(url)
            },
        )
    }
}
