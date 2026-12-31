package io.novelia.app.ui.book.read

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.data.repository.ReadSettingsRepository
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.ui.book.read.sheet.BgTextConfigSheet
import io.novelia.app.ui.book.read.sheet.CharsetConfigSheet
import io.novelia.app.ui.book.read.sheet.ClickActionConfigSheet
import io.novelia.app.ui.book.read.sheet.ContentEditSheet
import io.novelia.app.ui.dict.DictSheet
import io.novelia.app.ui.dict.ExternalDictSheet
import io.novelia.app.ui.book.read.sheet.DownloadSheet
import io.novelia.app.ui.book.read.sheet.EffectiveReplacesSheet
import io.novelia.app.ui.book.read.sheet.HighlightRuleConfigSheet
import io.novelia.app.ui.book.read.sheet.HttpTtsEditSheet
import io.novelia.app.ui.book.read.sheet.MoreConfigSheet
import io.novelia.app.ui.book.read.sheet.PageAnimConfigSheet
import io.novelia.app.ui.book.read.sheet.PageKeyConfigSheet
import io.novelia.app.ui.book.read.sheet.PhotoSheet
import io.novelia.app.ui.book.read.sheet.ReadAloudConfigSheet
import io.novelia.app.ui.book.read.sheet.ReadAloudNumberConfigSheet
import io.novelia.app.ui.book.read.sheet.ReaderMoreActionsSheet
import io.novelia.app.ui.book.read.sheet.ShadowSetSheet
import io.novelia.app.ui.book.read.sheet.SimulatedReadingSheet
import io.novelia.app.ui.book.read.sheet.SpeakEngineConfigSheet
import io.novelia.app.ui.book.read.sheet.TtsReadLanguageConfigSheet
import io.novelia.app.ui.book.read.sheet.TitleBarActionConfigSheet
import io.novelia.app.ui.book.read.sheet.TitleBarIconSheet
import io.novelia.app.ui.book.read.sheet.ToolButtonConfigSheet
import io.novelia.app.ui.book.read.sheet.UnderlineConfigSheet
import io.novelia.app.ui.main.bookshelf.FavoredFolderPickerSheet
import io.novelia.app.ui.widget.components.FontFolderState
import io.novelia.app.ui.widget.components.FontSelectSheet
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.bookmark.BookmarkEditSheet
import io.novelia.app.ui.widget.components.log.AppLogSheet
import io.novelia.app.ui.config.readConfig.TextSelectMenuFilterSheet

/**
 * Stateless ReadBook screen — renders BackHandler + dialogs + sheets.
 * ReadView is hosted in the XML layout, not here.
 */
@Composable
fun ReadBookScreen(
    state: ReadBookUiState,
    onIntent: (ReadBookIntent) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler {
        when {
            state.isShowingSearchResult -> onIntent(ReadBookIntent.ExitSearch)
            state.menuVisible -> onIntent(ReadBookIntent.ReadMenuBack)
            state.isAutoPage -> onIntent(ReadBookIntent.StopAutoPage)
            state.canReturnToInternalLink -> onIntent(ReadBookIntent.RestoreInternalLinkProgress)
            else -> onIntent(ReadBookIntent.CloseReadBook())
        }
    }

    // Dialogs driven by activeDialog state
    val restoreDialog = state.activeDialog as? ReadBookDialog.ConfirmRestoreProgress
    val restoreLastProgressDialog = state.activeDialog as? ReadBookDialog.RestoreLastBookProgress
    val skipDialog = state.activeDialog as? ReadBookDialog.ConfirmSkipToChapter
    val addToBookshelfDialog = state.activeDialog as? ReadBookDialog.ConfirmAddToBookshelf
    val nextWenkuVolumeDialog = state.activeDialog as? ReadBookDialog.ConfirmNextWenkuVolume
    val retranslateDialog = state.activeDialog as? ReadBookDialog.ConfirmRetranslate

    AppAlertDialog(
        show = restoreDialog != null,
        onDismissRequest = { onIntent(ReadBookIntent.DismissDialog) },
        title = stringResource(R.string.restore_progress),
        text = stringResource(R.string.found_cloud_progress),
        confirmText = stringResource(R.string.ok),
        onConfirm = {
            restoreDialog?.let { onIntent(ReadBookIntent.SureNewProgress(it.progress)) }
            onIntent(ReadBookIntent.DismissDialog)
        },
        dismissText = stringResource(R.string.cancel),
        onDismiss = { onIntent(ReadBookIntent.DismissDialog) },
    )
    AppAlertDialog(
        show = restoreLastProgressDialog != null,
        onDismissRequest = { onIntent(ReadBookIntent.KeepCurrentBookProgress) },
        title = stringResource(R.string.draw),
        text = stringResource(R.string.restore_last_book_process),
        confirmText = stringResource(R.string.ok),
        onConfirm = { onIntent(ReadBookIntent.RestoreLastBookProgress) },
        dismissText = stringResource(R.string.cancel),
        onDismiss = { onIntent(ReadBookIntent.KeepCurrentBookProgress) },
    )
    AppAlertDialog(
        show = skipDialog != null,
        onDismissRequest = { onIntent(ReadBookIntent.DismissDialog) },
        title = stringResource(R.string.chapter_list),
        text = stringResource(R.string.confirm_skip_to_chapter),
        confirmText = stringResource(R.string.ok),
        onConfirm = { onIntent(ReadBookIntent.DismissDialog) },
        dismissText = stringResource(R.string.cancel),
        onDismiss = { onIntent(ReadBookIntent.DismissDialog) },
    )

    AppAlertDialog(
        show = addToBookshelfDialog != null,
        onDismissRequest = { onIntent(ReadBookIntent.ExitWithoutAddingCurrentBookToBookshelf) },
        title = stringResource(R.string.add_to_bookshelf),
        text = stringResource(
            R.string.check_add_bookshelf,
            addToBookshelfDialog?.bookName.orEmpty()
        ),
        confirmText = stringResource(R.string.ok),
        onConfirm = { onIntent(ReadBookIntent.ConfirmAddCurrentBookToBookshelf) },
        dismissText = stringResource(R.string.cancel),
        onDismiss = { onIntent(ReadBookIntent.ExitWithoutAddingCurrentBookToBookshelf) },
    )
    AppAlertDialog(
        show = nextWenkuVolumeDialog != null,
        onDismissRequest = { onIntent(ReadBookIntent.DismissDialog) },
            title = stringResource(R.string.next_volume),
            text = stringResource(
                R.string.next_volume_message,
                nextWenkuVolumeDialog?.nextTitle.orEmpty(),
            ),
        confirmText = stringResource(R.string.ok),
        onConfirm = { onIntent(ReadBookIntent.ConfirmOpenNextWenkuVolume) },
        dismissText = stringResource(R.string.cancel),
        onDismiss = { onIntent(ReadBookIntent.DismissDialog) },
    )
    AppAlertDialog(
        show = retranslateDialog != null,
        onDismissRequest = { onIntent(ReadBookIntent.DismissDialog) },
        title = stringResource(R.string.retranslate_chapter),
        text = stringResource(R.string.retranslate_confirm),
        confirmText = stringResource(R.string.ok),
        onConfirm = {
            onIntent(ReadBookIntent.DismissDialog)
            onIntent(ReadBookIntent.RetranslateCurrentChapter)
        },
        dismissText = stringResource(R.string.cancel),
        onDismiss = { onIntent(ReadBookIntent.DismissDialog) },
    )

    // AppModalBottomSheet-based sheets — always composed, controlled by show flag
    // for proper enter/exit animations
    val dismissSheet = { onIntent(ReadBookIntent.DismissSheet) }

    ShadowSetSheet(
        show = state.activeSheet is ReadBookSheet.ShadowSet,
        onDismissRequest = dismissSheet,
        onIntent = onIntent,
    )
    EffectiveReplacesSheet(
        show = state.activeSheet is ReadBookSheet.EffectiveReplaces,
        onDismissRequest = dismissSheet,
        onOpenReplaceEditor = { id, pattern ->
            onIntent(ReadBookIntent.OpenReplaceEditor(id, pattern))
        },
        onReplaceRuleChanged = { onIntent(ReadBookIntent.ReplaceRuleChanged) },
        onNavigateToTextEffects = {
            onIntent(ReadBookIntent.DismissSheet)
            onIntent(ReadBookIntent.OpenReadMenuRoute(ReadBookMenuRoute.TextTitle))
        },
    )
    UnderlineConfigSheet(
        show = state.activeSheet is ReadBookSheet.UnderlineConfig,
        onDismissRequest = dismissSheet,
        onIntent = onIntent,
    )
    val fontSelectReadSettings: ReadSettingsRepository = org.koin.compose.koinInject()
    val fontSelectPreferences by fontSelectReadSettings.preferences.collectAsStateWithLifecycle(
        initialValue = null
    )
    val fontSelectFolderState = remember(fontSelectPreferences) {
        val pref = fontSelectPreferences
        if (pref == null) {
            FontFolderState.Loading
        } else {
            FontFolderState.Loaded(pref.fontFolder.takeIf { it.isNotEmpty() }?.toUri())
        }
    }
    val fontSelectSystemTypefaces = stringArrayResource(R.array.system_typefaces)
    FontSelectSheet(
        show = state.activeSheet is ReadBookSheet.FontSelect,
        title = stringResource(R.string.select_font),
        folderState = fontSelectFolderState,
        selectedFontPath = ReadBookConfig.textFont,
        onDismissRequest = dismissSheet,
        onSelectFont = { onIntent(ReadBookIntent.SelectFont(it.uri.toString())) },
        onSelectSystemTypeface = { onIntent(ReadBookIntent.SelectSystemTypeface(it)) },
        onOpenFolderPicker = { onIntent(ReadBookIntent.OpenFontFolderPicker) },
        systemTypefaces = fontSelectSystemTypefaces,
    )
    FontSelectSheet(
        show = state.activeSheet is ReadBookSheet.TitleFontSelect,
        title = stringResource(R.string.read_config_title_settings),
        folderState = fontSelectFolderState,
        selectedFontPath = ReadBookConfig.titleFont,
        onDismissRequest = dismissSheet,
        onSelectFont = { onIntent(ReadBookIntent.SelectTitleFont(it.uri.toString())) },
        onSelectSystemTypeface = { onIntent(ReadBookIntent.SelectTitleSystemTypeface(it)) },
        onOpenFolderPicker = { onIntent(ReadBookIntent.OpenFontFolderPicker) },
        systemTypefaces = fontSelectSystemTypefaces,
    )
    FontSelectSheet(
        show = state.activeSheet is ReadBookSheet.SecondaryFontSelect,
        title = stringResource(R.string.secondary_font),
        folderState = fontSelectFolderState,
        selectedFontPath = ReadBookConfig.secondaryFont,
        onDismissRequest = dismissSheet,
        onSelectFont = { onIntent(ReadBookIntent.SelectSecondaryFont(it.uri.toString())) },
        onSelectSystemTypeface = { onIntent(ReadBookIntent.SelectSecondarySystemTypeface(it)) },
        onOpenFolderPicker = { onIntent(ReadBookIntent.OpenFontFolderPicker) },
        systemTypefaces = fontSelectSystemTypefaces,
    )
    ToolButtonConfigSheet(
        show = state.activeSheet is ReadBookSheet.ToolButtonConfig,
        items = state.menuConfig.bottomBarButtons,
        customIcons = state.menuConfig.readMenuCustomIcons,
        onDismissRequest = dismissSheet,
        onIntent = onIntent,
    )
    TitleBarIconSheet(
        show = state.activeSheet is ReadBookSheet.TitleBarIconConfig,
        items = state.menuConfig.titleBarButtons,
        customIcons = state.menuConfig.titleBarCustomIcons,
        onDismissRequest = dismissSheet,
        onIntent = onIntent,
    )
    TitleBarActionConfigSheet(
        show = state.activeSheet is ReadBookSheet.TitleBarActionConfig,
        items = state.menuConfig.titleBarActions,
        customIcons = state.menuConfig.titleBarCustomIcons,
        onDismissRequest = dismissSheet,
        onIntent = onIntent,
    )
    ReaderMoreActionsSheet(
        show = state.activeSheet is ReadBookSheet.MoreActions,
        state = state,
        onIntent = onIntent,
        onDismissRequest = dismissSheet,
    )
    HighlightRuleConfigSheet(
        show = state.activeSheet is ReadBookSheet.HighlightRuleConfig,
        state = state.highlightRuleConfig,
        onDismissRequest = dismissSheet,
        onIntent = onIntent,
    )
    ContentEditSheet(
        show = state.activeSheet is ReadBookSheet.ContentEdit,
        state = state,
        onIntent = onIntent,
        onDismissRequest = dismissSheet,
    )
    MoreConfigSheet(
        show = state.activeSheet is ReadBookSheet.MoreConfig,
        onDismissRequest = dismissSheet,
        onIntent = onIntent,
        externalDictApps = state.externalDictApps,
        onOpenClickRegionalConfig = {
            onIntent(ReadBookIntent.DismissSheet)
            onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.ClickActionConfig))
        },
        onOpenPageKeyConfig = {
            onIntent(ReadBookIntent.DismissSheet)
            onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.PageKeyConfig))
        },
        onOpenTextSelectMenuFilterConfig = {
            onIntent(ReadBookIntent.DismissSheet)
            onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.TextSelectMenuFilterConfig))
        },
    )
    ReadAloudConfigSheet(
        show = state.activeSheet is ReadBookSheet.ReadAloudConfig,
        state = state,
        onIntent = onIntent,
        onDismissRequest = dismissSheet,
    )
    SpeakEngineConfigSheet(
        show = state.activeSheet is ReadBookSheet.SpeakEngineConfig,
        state = state,
        onIntent = onIntent,
        onDismissRequest = {
            onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.ReadAloudConfig))
        },
    )
    TtsReadLanguageConfigSheet(
        show = state.activeSheet is ReadBookSheet.TtsReadLanguageConfig,
        state = state,
        onIntent = onIntent,
        onDismissRequest = {
            onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.ReadAloudConfig))
        },
    )
    HttpTtsEditSheet(
        show = state.activeSheet is ReadBookSheet.HttpTtsEdit,
        httpTTS = state.editingHttpTts,
        onIntent = onIntent,
        onDismissRequest = {
            onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.SpeakEngineConfig))
        },
    )
    ReadAloudNumberConfigSheet(
        show = state.activeSheet is ReadBookSheet.PreDownloadConfig,
        title = stringResource(R.string.read_aloud_preload),
        description = stringResource(R.string.read_aloud_preload_summary, state.preDownloadNum),
        value = state.preDownloadNum,
        defaultValue = 10,
        valueRange = 0f..100f,
        onValueChange = { onIntent(ReadBookIntent.ApplyPreDownloadNum(it)) },
        onDismissRequest = {
            onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.ReadAloudConfig))
        },
    )
    ReadAloudNumberConfigSheet(
        show = state.activeSheet is ReadBookSheet.AudioCacheCleanConfig,
        title = stringResource(R.string.audio_cache_clean_time),
        description = stringResource(
            R.string.audio_cache_clean_time_summary,
            state.audioCacheCleanTime
        ),
        value = state.audioCacheCleanTime,
        defaultValue = 10,
        valueRange = 0f..10080f,
        onValueChange = { onIntent(ReadBookIntent.ApplyAudioCacheCleanTime(it)) },
        onDismissRequest = {
            onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.ReadAloudConfig))
        },
    )
    AppLogSheet(
        show = state.activeSheet is ReadBookSheet.AppLog,
        onDismissRequest = dismissSheet,
    )
    BgTextConfigSheet(
        show = state.activeSheet is ReadBookSheet.BgTextConfig,
        onDismissRequest = dismissSheet,
        onIntent = onIntent,
        onSelectImage = { onIntent(ReadBookIntent.OpenReadStyleImagePicker) },
        onSelectImageForMode = { isNight ->
            onIntent(ReadBookIntent.OpenReadStyleImagePickerForMode(isNight))
        },
        onImportConfig = { onIntent(ReadBookIntent.OpenReadStyleImport) },
        onExportConfig = { onIntent(ReadBookIntent.OpenReadStyleExport) },
        styleConfig = state.styleConfig,
    )
    val dictSheet = state.activeSheet as? ReadBookSheet.Dict
    DictSheet(
        show = dictSheet != null,
        word = dictSheet?.word ?: "",
        onDismissRequest = dismissSheet,
    )
    val externalDictSheet = state.activeSheet as? ReadBookSheet.ExternalDict
    ExternalDictSheet(
        show = externalDictSheet != null,
        apps = state.externalDictApps,
        loading = state.externalDictLoading,
        onSelect = { app ->
            externalDictSheet?.let { sheet ->
                onIntent(
                    ReadBookIntent.SelectExternalDictApp(
                        app = app,
                        text = sheet.word,
                        gravity = sheet.gravity,
                        height = sheet.height,
                        width = sheet.width,
                    )
                )
                dismissSheet()
            }
        },
        onDismissRequest = dismissSheet,
    )
    val photoSheet = state.activeSheet as? ReadBookSheet.Photo
    PhotoSheet(
        show = photoSheet != null,
        src = photoSheet?.src ?: "",
        sourceOrigin = photoSheet?.sourceOrigin,
        onDismissRequest = dismissSheet,
    )
    val bookmarkSheet = state.activeSheet as? ReadBookSheet.Bookmark
    bookmarkSheet?.let { sheet ->
        BookmarkEditSheet(
            show = true,
            bookmark = sheet.bookmark,
            onDismiss = dismissSheet,
            onSave = { onIntent(ReadBookIntent.SaveBookmark(it)) },
            onDelete = { onIntent(ReadBookIntent.DeleteBookmark(it)) },
        )
    }
    val favoredFolderPicker = state.activeSheet as? ReadBookSheet.FavoredFolderPicker
    FavoredFolderPickerSheet(
        show = favoredFolderPicker != null,
        kind = favoredFolderPicker?.kind ?: NoveliaContentKind.Web,
        currentFavoredId = favoredFolderPicker?.currentFavoredId,
        title = stringResource(R.string.bookshelf_select_favored),
        onDismissRequest = dismissSheet,
        onConfirm = { onIntent(ReadBookIntent.SelectFavoredFolder(it)) },
        isLoggedIn = true,
        onCreate = { title, onCreated ->
            onIntent(ReadBookIntent.CreateFavoredFolder(title, onCreated))
        },
    )

    // AlertDialog-based sheets and special cases — conditionally composed
    if (state.activeSheet is ReadBookSheet.ThemeManager) {
        io.novelia.app.ui.book.read.sheet.ReadThemeManagerSheet(
            state = state.themeManager,
            style = state.styleConfig,
            onIntent = onIntent,
            onDismiss = dismissSheet,
        )
    }
    when (state.activeSheet) {
        is ReadBookSheet.ClickActionConfig -> {
            ClickActionConfigSheet(
                onDismissRequest = dismissSheet,
            )
        }

        is ReadBookSheet.PageKeyConfig -> {
            PageKeyConfigSheet(
                onDismissRequest = dismissSheet,
            )
        }

        is ReadBookSheet.TextSelectMenuFilterConfig -> {
            TextSelectMenuFilterSheet(
                show = true,
                onDismissRequest = dismissSheet,
                onFilterChanged = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.TextSelectMenuFilter(it)))
                }
            )
        }

        is ReadBookSheet.PageAnim -> {
            PageAnimConfigSheet(
                onDismissRequest = dismissSheet,
                onAnimChanged = { onIntent(ReadBookIntent.PageAnimChanged) },
                pageAnimSpeed = state.styleConfig.pageAnimSpeed,
                onPageAnimSpeedChanged = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.PageAnimSpeed(it)))
                },
            )
        }

        is ReadBookSheet.Download -> {
            DownloadSheet(
                bookUrl = state.book?.bookUrl.orEmpty(),
                totalChapters = state.chapterSize,
                currentIndex = state.durChapterIndex,
                preview = state.cacheRangePreview,
                downloadTask = state.cacheDownloadTask,
                onScanRange = { start, end ->
                    onIntent(ReadBookIntent.PreviewCacheRange(start, end))
                },
                onDismissRequest = dismissSheet,
                onDownload = { start, end ->
                    onIntent(ReadBookIntent.DismissSheet)
                    onIntent(ReadBookIntent.DownloadChapters(start, end))
                },
            )
        }

        is ReadBookSheet.Charset -> {
            CharsetConfigSheet(
                onDismissRequest = dismissSheet,
            )
        }

        is ReadBookSheet.SimulatedReading -> {
            SimulatedReadingSheet(
                onDismissRequest = dismissSheet,
                onApply = { onIntent(ReadBookIntent.ApplySimulatedReading) },
            )
        }

        is ReadBookSheet.Bookmark -> Unit

        is ReadBookSheet.InfoConfig -> {
            // Integrated into ReadStyleSheet's HeaderFooterPage
            LaunchedEffect(state.activeSheet) {
                onIntent(ReadBookIntent.DismissSheet)
            }
        }

        null -> {}

        // Sheets using AppModalBottomSheet are composed unconditionally above
        else -> {}
    }

    ActionReminder(
        reminder = state.activeReminder,
        onAction = { reminder -> reminder.actionIntent?.let { onIntent(it) } },
        onDismiss = { onIntent(ReadBookIntent.DismissReminder) },
    )
}

