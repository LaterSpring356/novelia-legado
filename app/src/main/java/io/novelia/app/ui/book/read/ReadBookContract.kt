package io.novelia.app.ui.book.read

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import io.novelia.app.constant.ReadMenuBlurMode
import io.novelia.app.constant.ReadMenuBlurStyle
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookProgress
import io.novelia.app.data.entities.Bookmark
import io.novelia.app.data.entities.HighlightRule
import io.novelia.app.data.entities.HttpTTS
import io.novelia.app.model.TtsReadLanguage
import io.novelia.app.domain.model.readaloud.ReadAloudSpeedLimit
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.ui.book.searchContent.SearchResult
import io.novelia.app.ui.dict.ColorDictApp
import io.novelia.app.ui.dict.ColorDictGeometry
import io.novelia.app.ui.widget.components.importComponents.BaseImportUiState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import java.util.UUID

@Stable
data class ReminderUiState(
    val id: String = UUID.randomUUID().toString(),
    val message: String,
    val actionText: String? = null,
    val actionIntent: ReadBookIntent? = null,
)

@Stable
data class ReadBookMenuState(
    val visible: Boolean = false,
    val routeStack: ImmutableList<ReadBookMenuRoute> = persistentListOf(ReadBookMenuRoute.Main),
) {
    val currentRoute: ReadBookMenuRoute
        get() = routeStack.lastOrNull() ?: ReadBookMenuRoute.Main

    val canNavigateBack: Boolean
        get() = routeStack.size > 1
}

@Immutable
sealed interface ReadBookMenuRoute {
    data object Main : ReadBookMenuRoute
    data object ReadStyle : ReadBookMenuRoute
    data object TextTitle : ReadBookMenuRoute
    data object ReadAloud : ReadBookMenuRoute
    data object AutoRead : ReadBookMenuRoute
    data object PaddingConfig : ReadBookMenuRoute
    data object HeaderFooterConfig : ReadBookMenuRoute
    data object NoveliaWebReader : ReadBookMenuRoute
}

@Stable
data class ReadThemeItem(
    val id: String,
    val name: String,
    val preset: Boolean,
    val backgroundPath: String?,
    val backgroundColor: Int,
    val textColor: Int,
)

@Stable
data class ReadThemeManagerUiState(
    val query: String = "",
    val managing: Boolean = false,
    val flowLayout: Boolean = false,
    val columns: Int = 4,
    val selectedIds: ImmutableSet<String> = persistentSetOf(),
    val deleteIds: ImmutableSet<String> = persistentSetOf(),
)

@Stable
data class ReadBookStyleConfig(
    val styleSelect: Int = 0,
    val styleName: String = "",
    val bgAlpha: Float = 1f,
    // Day mode
    val bgType: Int = 0,
    val bgStr: String = "#EEEEEE",
    val darkStatusIcon: Boolean = true,
    // Night mode
    val bgTypeNight: Int = 0,
    val bgStrNight: String = "#000000",
    val darkStatusIconNight: Boolean = false,
    // E-Ink mode
    val bgTypeEInk: Int = 0,
    val bgStrEInk: String = "#FFFFFF",
    val darkStatusIconEInk: Boolean = true,
    // Text
    val textSize: Int = 20,
    val secondaryTextSize: Int = 20,
    val showSecondaryTypeface: Boolean = false,
    val showNoveliaDisplay: Boolean = false,
    val textColor: String = "#3E3D3B",
    val textColorNight: String = "#CCCCCC",
    val textColorEInk: String = "#000000",
    // Page anim
    val pageAnim: Int = 0,
    val pageAnimEInk: Int = 4,
    val pageAnimSpeed: Int = 2,
    // Layout
    val shareLayout: Boolean = false,
    // Config list for style selector
    val configCount: Int = 1,
    val themeItems: ImmutableList<ReadThemeItem> = persistentListOf(),
) {
    // Computed properties for background mode
    val isDayBgImage: Boolean get() = bgType != 0
    val isNightBgImage: Boolean get() = bgTypeNight != 0
}

@Stable
data class CacheRangePreview(
    val bookUrl: String,
    val start: Int,
    val end: Int,
    val totalChapters: Int,
    val cachedChapters: Int,
    val pendingChapters: Int,
)

@Stable
data class CacheDownloadTaskUiState(
    val waitingCount: Int = 0,
    val runningCount: Int = 0,
    val pausedCount: Int = 0,
    val failedCount: Int = 0,
) {
    val hasUnfinishedWork: Boolean
        get() = waitingCount > 0 || runningCount > 0 || pausedCount > 0 || failedCount > 0
}

@Stable
data class ReadBookUiState(
    val book: Book? = null,
    val bookName: String = "",
    val chapterName: String = "",
    val chapterUrl: String = "",
    val chapterSize: Int = 0,
    val durChapterIndex: Int = 0,
    val durChapterPos: Int = 0,
    val durPageIndex: Int = 0,
    val canReturnToInternalLink: Boolean = false,
    val isLocalBook: Boolean = true,
    val msg: String? = null,
    val isInitFinish: Boolean = false,
    val activeReminder: ReminderUiState? = null,
    // Search
    val searchMenuVisible: Boolean = false,
    val isShowingSearchResult: Boolean = false,
    val searchContentQuery: String = "",
    val searchResultList: ImmutableList<SearchResult> = persistentListOf(),
    val searchResultIndex: Int = 0,
    // Read aloud / auto page
    val isReadAloudRunning: Boolean = false,
    val isReadAloudPaused: Boolean = false,
    val isAutoPage: Boolean = false,
    // Seek bar
    val seekProgress: Int = 0,
    val seekMax: Int = 0,
    // Replace rules
    val replaceRuleEnabled: Boolean = false,
    val effectiveReplaceCount: Int = 0,
    // Translation
    val translationMode: Boolean = false,
    val isTranslationInProgress: Boolean = false,
    val isNoveliaWebBook: Boolean = false,
    val noveliaWebReaderSettings: io.novelia.app.data.novelia.NoveliaWebReaderSettings =
        io.novelia.app.data.novelia.NoveliaWebReaderSettings.Default,
    val defaultNoveliaLanguage: io.novelia.app.data.novelia.NoveliaWebLanguageMode =
        io.novelia.app.data.novelia.NoveliaWebLanguageMode.ZhJp,
    /** Engines with usable paragraphs for the current chapter (from tracks cache). */
    val noveliaChapterAvailableEngines: ImmutableList<io.novelia.app.data.novelia.NoveliaWebEngine> =
        persistentListOf(),
    // Time / battery (from EventBus)
    val time: String = "",
    val battery: Int = 0,
    val menuState: ReadBookMenuState = ReadBookMenuState(),
    // Active sheet / dialog
    val activeSheet: ReadBookSheet? = null,
    val activeDialog: ReadBookDialog? = null,
    val cacheRangePreview: CacheRangePreview? = null,
    val cacheDownloadTask: CacheDownloadTaskUiState = CacheDownloadTaskUiState(),
    /** 支持 ColorDict/GoldenDict 协议的已安装辞典应用（ViewModel 查询）。 */
    val externalDictApps: ImmutableList<ColorDictApp> = persistentListOf(),
    val externalDictLoading: Boolean = false,
    // Menu state (for overflow menu)
    val isLocalTxt: Boolean = false,
    val isEpub: Boolean = false,
    val useReplaceRule: Boolean = false,
    val reSegment: Boolean = false,
    val delRubyTag: Boolean = false,
    val delHTag: Boolean = false,
    val sameTitleRemoved: Boolean = false,
    // Content edit
    val contentEditLoading: Boolean = false,
    val contentEditText: String = "",
    val contentEditTitle: String = "",
    val contentEditCursorOffset: Int = 0,
    val contentEditIsLocalTxt: Boolean = false,
    val contentEditSaveToSource: Boolean = false,
    val ttsEngineItems: ImmutableList<ReadBookTtsEngineItem> = persistentListOf(),
    val selectedTtsEngine: String? = null,
    val speakEngineName: String = "",
    /** 朗读语言偏好（对照阅读模式）。 */
    val ttsReadLanguage: TtsReadLanguage = TtsReadLanguage.Follow,
    /** 当前书的阅读语言模式标签（如「中日」），非对照书为空。 */
    val ttsBookLanguageLabel: String = "",
    /** 引擎面板当前配置的语言槽标签（「中文」/「日文」）。 */
    val ttsEngineSlotLabel: String = "",
    val editingHttpTts: HttpTTS? = null,
    val httpTtsImportState: BaseImportUiState<HttpTTS> = BaseImportUiState.Idle,
    val preDownloadNum: Int = 10,
    val audioCacheCleanTime: Int = 10,
    // Read aloud config
    val readAloudIgnoreAudioFocus: Boolean = false,
    val readAloudPauseOnPhoneCall: Boolean = false,
    val readAloudDetachReminder: Boolean = false,
    val readAloudWakeLock: Boolean = false,
    val readAloudMediaButtonPerNext: Boolean = false,
    val readAloudByPage: Boolean = false,
    val readAloudSystemMediaCompat: Boolean = true,
    val readAloudStreamAudio: Boolean = false,
    val readAloudLoudnessBalance: Boolean = false,
    val readAloudTtsFollowSys: Boolean = false,
    val readAloudTtsSpeechRate: Int = 10,
    val readAloudMaxPlaybackSpeed: Float = ReadAloudSpeedLimit.SYSTEM_TTS_MAX,
    val readAloudTtsTimer: Int = 0,
    val readAloudTimerChapters: Int = 0,
    val readAloudTimerFinishing: Boolean = false,
    // Style config (reactive state for ReadBookConfig)
    val styleConfig: ReadBookStyleConfig = ReadBookStyleConfig(),
    val themeManager: ReadThemeManagerUiState = ReadThemeManagerUiState(),
    // Menu config (from ReadBookConfig via repository)
    val menuConfig: ReadMenuConfig = ReadMenuConfig(),
    val highlightRuleConfig: HighlightRuleConfigUiState = HighlightRuleConfigUiState(),
) {
    val menuVisible: Boolean
        get() = menuState.visible

    /** 仅在线 TTS（HttpReadAloudService / ExoPlayer 链）支持播放端响度平衡。 */
    val supportsReadAloudLoudnessBalance: Boolean
        get() = selectedTtsEngine?.toLongOrNull() != null
}

internal fun ReadBookUiState.canRetranslateCurrentChapter(): Boolean {
    return translationMode && !isTranslationInProgress
}

@Stable
data class HighlightRuleConfigUiState(
    val rules: ImmutableList<HighlightRule> = persistentListOf(),
    val editingRule: HighlightRule? = null,
    val showNewRule: Boolean = false,
    val deleteRule: HighlightRule? = null,
)

@Stable
data class ReadMenuConfig(
    val titleBarIconPosition: Int = 0,
    val showTitleBarIcons: Boolean = false,
    val readMenuFloatingBottomBar: Boolean = false,
    val readMenuBottomCornerRadius: Int = 0,
    val readMenuIconItemsPerRow: Int = 5,
    val readMenuIconRowCount: Int = 1,
    val readMenuBorderWidth: Int = 0,
    val readMenuBorderColor: Int = 0,
    val readMenuBorderColorNight: Int = 0,
    val readMenuBlurAlpha: Int = 60,
    val readMenuBlurColor: Int = 0,
    val readMenuPaletteStyle: String = "",
    val readMenuBlurRadius: Int = 24,
    val readMenuLensRadius: Float = 24f,
    val readMenuTopBarBlurMode: Int = ReadMenuBlurMode.None,
    val readMenuBottomBarBlurMode: Int = ReadMenuBlurMode.None,
    val readMenuTopBarLiquidGlassButtons: Boolean = false,
    val readMenuFloatingIconLiquidGlass: Boolean = false,
    val readMenuTopBarTitleCapsule: Boolean = false,
    val readMenuBottomBarLiquidGlassButtons: Boolean = false,
    val readMenuTopBarBlurStyle: Int = ReadMenuBlurStyle.Progressive,
    val readMenuBottomBarBlurStyle: Int = ReadMenuBlurStyle.Solid,
    val readMenuIconStyle: Int = 0,
    val readMenuIconShowText: Boolean = true,
    val readSliderMode: String = "0",
    val titleBarCustomIcons: ImmutableMap<String, String> = persistentMapOf(),
    val readMenuCustomIcons: ImmutableMap<String, String> = persistentMapOf(),
    val titleBarButtons: ImmutableList<ReadBookButtonConfigItem> = persistentListOf(),
    val bottomBarButtons: ImmutableList<ReadBookButtonConfigItem> = persistentListOf(),
    val titleBarActions: ImmutableList<ReadBookButtonConfigItem> = persistentListOf(),
    val moreActionItems: ImmutableList<ReadBookButtonConfigItem> = persistentListOf(),
    val showBrightnessView: String = "1",
    val brightnessVwPos: String = "1",
    val readBrightness: Int = 100,
    val brightnessAuto: Boolean = true,
    val showMenuIcon: Boolean = true,
)

@Immutable
data class ReadBookTtsEngineItem(
    val title: String,
    val value: String?,
    val loginUrl: String? = null,
)

@Immutable
data class ReadBookButtonConfigItem(
    val id: String,
    val enabled: Boolean,
)

internal val ReadBookButtonIds = listOf(
    "search",
    "auto_page",
    "catalog",
    "read_aloud",
    "setting",
    "addBookmark",
    "theme",
    "prev_chapter",
    "next_chapter",
    "replace",
    "replace_badge",
    "translate",
    "novelia_display",
    "ai_chat",
    "more_actions",
)

sealed interface ReadBookIntent {
    // Initialization
    data class InitData(val intent: android.content.Intent) : ReadBookIntent
    data class InitReadBookConfig(val intent: android.content.Intent) : ReadBookIntent
    data class CheckSwitchDayNight(val lux: Float) : ReadBookIntent
    data object DismissReminder : ReadBookIntent

    // Navigation
    data object NextChapter : ReadBookIntent
    data object PrevChapter : ReadBookIntent
    data class OpenChapter(val index: Int, val pos: Int = 0) : ReadBookIntent
    data class OpenReaderLink(val link: String) : ReadBookIntent
    data object RestoreInternalLinkProgress : ReadBookIntent
    data class SkipToPage(val pageIndex: Int) : ReadBookIntent

    // Menu
    data object ToggleMenu : ReadBookIntent
    data object ShowMenu : ReadBookIntent
    data object HideMenu : ReadBookIntent
    data class OpenReadMenuRoute(val route: ReadBookMenuRoute) : ReadBookIntent
    data object ReadMenuBack : ReadBookIntent

    // Search
    data class OpenSearch(val word: String?) : ReadBookIntent
    data object ExitSearch : ReadBookIntent
    data object ShowSearchMenu : ReadBookIntent
    data object HideSearchMenu : ReadBookIntent
    data class SetSearchResults(val results: List<SearchResult>, val index: Int, val query: String? = null) : ReadBookIntent
    data class SetSearchResultIndex(val index: Int) : ReadBookIntent
    data class SetShowingSearchResult(val value: Boolean) : ReadBookIntent
    data class NavigateSearchResultByOffset(val offset: Int) : ReadBookIntent
    data class NavigateToSearchResult(val result: SearchResult, val index: Int) : ReadBookIntent
    data object RestoreLastBookProgress : ReadBookIntent
    data object KeepCurrentBookProgress : ReadBookIntent

    // Read aloud
    data object ToggleReadAloud : ReadBookIntent

    // Auto page
    data object ToggleAutoPage : ReadBookIntent
    data object StopAutoPage : ReadBookIntent

    // Content operations
    data object RefreshCurrentChapter : ReadBookIntent
    data object RefreshAllChapters : ReadBookIntent
    data object RefreshContentAfter : ReadBookIntent
    data class ChangeReplaceRule(val enabled: Boolean) : ReadBookIntent
    data object ToggleTranslation : ReadBookIntent
    data class UpdateNoveliaWebReaderSettings(
        val settings: io.novelia.app.data.novelia.NoveliaWebReaderSettings,
    ) : ReadBookIntent
    data class SetDefaultNoveliaLanguage(
        val language: io.novelia.app.data.novelia.NoveliaWebLanguageMode,
    ) : ReadBookIntent

    // Change source

    // Activity result intents
    data class OpenChapterResult(val index: Int, val chapterPos: Int) : ReadBookIntent
    data object ReplaceRuleResult : ReadBookIntent
    data class BookInfoResult(val bookDeleted: Boolean) : ReadBookIntent
    data class FontFolderSelected(val uri: Uri) : ReadBookIntent

    // Progress sync
    data class SureNewProgress(val progress: BookProgress) : ReadBookIntent

    // Bookmark
    data object AddBookmark : ReadBookIntent
    data class SaveBookmark(val bookmark: io.novelia.app.data.entities.Bookmark) : ReadBookIntent
    data class DeleteBookmark(val bookmark: io.novelia.app.data.entities.Bookmark) : ReadBookIntent

    // Text selection
    data object CancelSelect : ReadBookIntent

    // System UI
    data object UpSystemUiVisibility : ReadBookIntent
    data object UpContent : ReadBookIntent

    // Brightness
    data class SetBrightness(val value: Int) : ReadBookIntent
    data class ToggleBrightnessAuto(val auto: Boolean) : ReadBookIntent

    // Seek bar jump
    data class SeekToChapter(val index: Int) : ReadBookIntent

    // Sheet / Dialog
    data class ShowSheet(val sheet: ReadBookSheet) : ReadBookIntent
    data object DismissSheet : ReadBookIntent
    data class SetActiveSheet(val sheet: ReadBookSheet?) : ReadBookIntent
    data class ShowDialog(val dialog: ReadBookDialog) : ReadBookIntent
    data object DismissDialog : ReadBookIntent

    // Source actions
    data object ConfirmOpenNextWenkuVolume : ReadBookIntent
    data object OpenBookInfo : ReadBookIntent
    data object OpenChapterList : ReadBookIntent
    data object OpenChapterUrl : ReadBookIntent
    data object ToggleReadUrlInBrowser : ReadBookIntent

    // Content edit
    data object OpenContentEdit : ReadBookIntent
    data object LoadContentEdit : ReadBookIntent
    data class SaveContentEdit(val content: String, val saveToSource: Boolean) : ReadBookIntent
    data object ResetContentEdit : ReadBookIntent
    data class SetContentEditText(val text: String) : ReadBookIntent
    data class SetContentEditSaveToSource(val value: Boolean) : ReadBookIntent

    // Tools
    data class RefreshImage(val src: String) : ReadBookIntent
    data class SaveImage(val src: String) : ReadBookIntent
    data object ReverseContent : ReadBookIntent
    data object ReverseRemoveSameTitle : ReadBookIntent
    data object RetranslateCurrentChapter : ReadBookIntent

    // Menu actions (moved from Activity)
    data object MenuUpdateToc : ReadBookIntent
    data object MenuSameTitleRemoved : ReadBookIntent
    data class MenuImageStyle(val style: String) : ReadBookIntent
    data object MenuSettingReplace : ReadBookIntent
    data object MenuTocRegex : ReadBookIntent
    data class TocRegexResult(val tocRegex: String) : ReadBookIntent
    data object MenuRefreshDur : ReadBookIntent
    data object MenuRefreshAfter : ReadBookIntent
    data object MenuRefreshAll : ReadBookIntent
    data object MenuEnableReplace : ReadBookIntent
    data object MenuReSegment : ReadBookIntent
    data object MenuDelRubyTag : ReadBookIntent
    data object MenuDelHTag : ReadBookIntent
    data object MenuReverseContent : ReadBookIntent

    // Page anim config (selector dialog, needs Activity context)
    data object ShowPageAnimConfig : ReadBookIntent

    // Replace editor (needs Activity context for ActivityResult)
    data class OpenReplaceEditor(val id: Long, val pattern: String?) : ReadBookIntent
    data object ReplaceRuleChanged : ReadBookIntent

    // Font folder picker (needs Activity context for ActivityResult)
    data object OpenFontFolderPicker : ReadBookIntent

    // Read style SAF actions
    data object OpenReadStyleImagePicker : ReadBookIntent
    data class OpenReadStyleImagePickerForMode(val isNight: Boolean) : ReadBookIntent
    data object OpenReadStyleImport : ReadBookIntent
    data object OpenReadStyleExport : ReadBookIntent
    data object OpenAiChat : ReadBookIntent
    data class OpenThemeImport(val asNew: Boolean) : ReadBookIntent
    data class ExportThemes(val share: Boolean) : ReadBookIntent
    data class ThemeQuery(val value: String) : ReadBookIntent
    data class ThemeManage(val enabled: Boolean) : ReadBookIntent
    data class ThemeFlowLayout(val enabled: Boolean) : ReadBookIntent
    data class ThemeColumns(val value: Int) : ReadBookIntent
    data class ToggleTheme(val id: String) : ReadBookIntent
    data object SelectAllThemes : ReadBookIntent
    data object InvertThemeSelection : ReadBookIntent
    data class MoveTheme(val fromId: String, val toId: String) : ReadBookIntent
    data class MoveThemesToEdge(val toTop: Boolean) : ReadBookIntent
    data object RequestDeleteThemes : ReadBookIntent
    data object ConfirmDeleteThemes : ReadBookIntent
    data object CancelDeleteThemes : ReadBookIntent
    data class ReadStyleImageSelected(val uri: Uri) : ReadBookIntent
    data class ReadStyleImageSelectedForMode(val uri: Uri, val isNight: Boolean) : ReadBookIntent
    data class ReadStyleConfigImportSelected(val uri: Uri) : ReadBookIntent
    data class ReadStyleConfigExportSelected(val uri: Uri) : ReadBookIntent
    data object SaveReadStyleConfig : ReadBookIntent
    data object AddReadStyleConfig : ReadBookIntent
    data object DeleteCurrentReadStyleConfig : ReadBookIntent
    data class ApplyPresetTheme(val presetIndex: Int) : ReadBookIntent

    // Bookshelf
    data object RemoveFromBookshelf : ReadBookIntent

    // Config update (triggers ReadView upBg/upStyle etc.)
    data class OnConfigUpdated(val actions: Set<ConfigUpdateAction>) : ReadBookIntent

    // Typed config mutation — single entry point for all ReadBookConfig changes
    data class UpdateConfig(val update: ConfigUpdate) : ReadBookIntent

    // Highlight rules
    data object AddHighlightRule : ReadBookIntent
    data object AddHighlightRulePresets : ReadBookIntent
    data class EditHighlightRule(val rule: HighlightRule) : ReadBookIntent
    data class ToggleHighlightRule(val rule: HighlightRule, val enabled: Boolean) : ReadBookIntent
    data class SaveHighlightRule(val rule: HighlightRule) : ReadBookIntent
    data object DismissHighlightRuleEdit : ReadBookIntent
    data class RequestDeleteHighlightRule(val rule: HighlightRule) : ReadBookIntent
    data object ConfirmDeleteHighlightRule : ReadBookIntent
    data object DismissDeleteHighlightRule : ReadBookIntent

    // Icon picker — file IO handled by ViewModel
    data class SaveMenuCustomIcon(val id: String, val uri: Uri) : ReadBookIntent
    data class SaveTitleBarCustomIcon(val id: String, val uri: Uri) : ReadBookIntent
    data class OpenMenuCustomIconPicker(val id: String) : ReadBookIntent
    data class OpenTitleBarCustomIconPicker(val id: String) : ReadBookIntent
    data object OpenBookmarkBadgeImagePicker : ReadBookIntent
    data class SaveBookmarkBadgeImage(val uri: Uri) : ReadBookIntent
    data object ClearBookmarkBadgeImage : ReadBookIntent
    data class SaveMenuButtonConfig(val items: List<ReadBookButtonConfigItem>) : ReadBookIntent
    data class SaveTitleBarButtonConfig(val items: List<ReadBookButtonConfigItem>) : ReadBookIntent
    data class SaveTitleBarActionConfig(val items: List<ReadBookButtonConfigItem>) : ReadBookIntent
    data class SaveMoreActionsConfig(val items: List<ReadBookButtonConfigItem>) : ReadBookIntent

    // BgTextConfig (needs Activity for DialogFragment)
    data class OpenBgTextConfig(val index: Int) : ReadBookIntent

    // Day/night toggle
    data object ToggleDayNight : ReadBookIntent
    /** 选区菜单长按：切换朗读选中/从选处连续读（0=朗读选中，1=从选处连续读）。 */
    data object ToggleContentSelectSpeakMod : ReadBookIntent

    // Default font picker (needs Activity for AlertDialog)
    // Text action menu (moved from Activity)
    data class TextActionAloud(
        val text: String,
        /** Compose 选区起点（引擎 chapterPosition 空间）：「从选处连续朗读」的起播游标。 */
        val chapterPos: Int? = null,
    ) : ReadBookIntent
    data class TextActionBookmark(val bookmark: Bookmark) : ReadBookIntent
    data class TextActionReplace(val text: String) : ReadBookIntent
    data class TextActionSearchContent(val text: String) : ReadBookIntent
    data class TextActionDict(val text: String) : ReadBookIntent
    data class TextActionExternalDict(
        val text: String,
        val gravity: Int? = null,
        val height: Int? = null,
        val width: Int? = null,
    ) : ReadBookIntent
    /** 加载支持 ColorDict/GoldenDict 协议的已安装辞典应用。 */
    data object LoadExternalDictApps : ReadBookIntent
    /** 按设置直达默认辞典，否则弹出应用列表。 */
    data class RequestExternalDict(
        val text: String,
        val gravity: Int? = null,
        val height: Int? = null,
        val width: Int? = null,
    ) : ReadBookIntent
    /** 用户在应用列表中点选了一个辞典应用。 */
    data class SelectExternalDictApp(
        val app: ColorDictApp,
        val text: String,
        val gravity: Int? = null,
        val height: Int? = null,
        val width: Int? = null,
    ) : ReadBookIntent

    /** Compose 渲染器（C3）下滑手势：页范围由窗口提供，不读 View 排版态 curTextChapter。 */
    data class ToggleBookmarkAt(
        val chapterIndex: Int,
        val chapterPos: Int,
        val startPos: Int,
        val endPos: Int,
        val pageText: String,
        val chapterTitle: String,
    ) : ReadBookIntent

    // Screen / selection config
    data class KeepLightChanged(val value: String) : ReadBookIntent
    data class SetOrientation(val value: String) : ReadBookIntent
    data class TextSelectAbleChanged(val enabled: Boolean) : ReadBookIntent

    // Media / TTS
    data class MediaButtonPressed(val play: Boolean) : ReadBookIntent
    // TtsProgress 意图已随 View 排版链退役移除：朗读位置现由服务直写
    // ReadBook.composeReadAloudPosition（脱离提示/高亮状态源），不再经 VM 效果链

    // Dialog callback bridge
    data object ReadAloudAction : ReadBookIntent
    data object OpenReadAloudPlayer : ReadBookIntent
    data object ConfirmAddCurrentBookToBookshelf : ReadBookIntent
    data object ExitWithoutAddingCurrentBookToBookshelf : ReadBookIntent
    data class SelectFavoredFolder(val favoredId: String) : ReadBookIntent
    data class CreateFavoredFolder(val title: String, val onCreated: (String?) -> Unit) : ReadBookIntent

    // Read aloud config (needs Activity for DialogFragment)
    data object ShowReadAloudConfig : ReadBookIntent
    data object SelectSpeakEngine : ReadBookIntent
    data object OpenPreDownloadNumPicker : ReadBookIntent
    data object OpenCacheCleanTimePicker : ReadBookIntent
    data class ApplySpeakEngine(val value: String?) : ReadBookIntent
    data class SetTtsReadLanguage(val language: TtsReadLanguage) : ReadBookIntent
    data class ApplyPreDownloadNum(val value: Int) : ReadBookIntent
    data class ApplyAudioCacheCleanTime(val value: Int) : ReadBookIntent
    data class EditHttpTts(val engineId: Long? = null) : ReadBookIntent
    data class DeleteHttpTts(val engineId: Long) : ReadBookIntent
    data class SaveHttpTts(val httpTTS: HttpTTS) : ReadBookIntent
    data class ApplySpeakEnginePerBook(val value: String?) : ReadBookIntent
    data class OpenHttpTtsLogin(val engineId: Long) : ReadBookIntent
    data class ImportHttpTtsJson(val json: String) : ReadBookIntent
    data class ImportHttpTtsSource(val text: String) : ReadBookIntent
    data object ImportHttpTtsFile : ReadBookIntent
    data class ImportHttpTtsFileSelected(val uri: Uri) : ReadBookIntent
    data object CancelHttpTtsImport : ReadBookIntent
    data class ToggleHttpTtsImportSelection(val index: Int) : ReadBookIntent
    data class ToggleHttpTtsImportAll(val isSelected: Boolean) : ReadBookIntent
    data class UpdateHttpTtsImportItem(val index: Int, val httpTTS: HttpTTS) : ReadBookIntent
    data object SaveImportedHttpTts : ReadBookIntent
    data object ExportAllHttpTts : ReadBookIntent
    data object ExportAllHttpTtsAsUrl : ReadBookIntent
    data class ExportHttpTtsToFile(val uri: Uri) : ReadBookIntent
    data class SetReadAloudIgnoreAudioFocus(val value: Boolean) : ReadBookIntent
    data class SetReadAloudDetachReminder(val value: Boolean) : ReadBookIntent
    data class SetReadAloudPauseOnPhoneCall(val value: Boolean) : ReadBookIntent
    data class SetReadAloudWakeLock(val value: Boolean) : ReadBookIntent
    data class SetReadAloudMediaButtonPerNext(val value: Boolean) : ReadBookIntent
    data class SetReadAloudByPage(val value: Boolean) : ReadBookIntent
    data class SetReadAloudSystemMediaCompat(val value: Boolean) : ReadBookIntent
    data class SetReadAloudStreamAudio(val value: Boolean) : ReadBookIntent
    data class SetReadAloudLoudnessBalance(val value: Boolean) : ReadBookIntent
    data object ReadAloudPrevParagraph : ReadBookIntent
    data object ReadAloudTogglePause : ReadBookIntent
    data object ReadAloudStop : ReadBookIntent
    data object ReadAloudNextParagraph : ReadBookIntent
    data object ReadAloudPrevChapter : ReadBookIntent
    data object ReadAloudNextChapter : ReadBookIntent
    data class SetReadAloudTtsTimer(val value: Int) : ReadBookIntent
    data class SaveReadAloudTtsTimer(val value: Int) : ReadBookIntent
    data class SetReadAloudTtsFollowSys(val value: Boolean) : ReadBookIntent
    data class SetReadAloudTtsSpeechRate(val value: Int) : ReadBookIntent
    data object OpenSystemTtsSettings : ReadBookIntent
    data object OpenTtsCache : ReadBookIntent
    data object ClearTtsCache : ReadBookIntent
    data class SelectFont(val path: String) : ReadBookIntent
    data class SelectTitleFont(val path: String) : ReadBookIntent
    data class SelectSecondaryFont(val path: String) : ReadBookIntent
    data class SelectTitleSystemTypeface(val index: Int) : ReadBookIntent
    data class SelectSystemTypeface(val index: Int) : ReadBookIntent
    data class SelectSecondarySystemTypeface(val index: Int) : ReadBookIntent
    data class ColorSelected(val dialogId: Int, val color: Int) : ReadBookIntent

    // Simulated reading apply (clear chapter cache + reinit)
    data object ApplySimulatedReading : ReadBookIntent

    // Page anim changed (reload content + update view)
    data object PageAnimChanged : ReadBookIntent

    // Download chapters
    data class DownloadChapters(val start: Int, val end: Int) : ReadBookIntent
    data class PreviewCacheRange(val start: Int, val end: Int) : ReadBookIntent

    // Save chapter content (from chapter source change)
    data class SaveChapterContent(val content: String, val chapterIndex: Int) : ReadBookIntent

    // Lifecycle (from route DisposableEffect)
    data object OnResume : ReadBookIntent
    data object OnPause : ReadBookIntent
    data object OnDispose : ReadBookIntent
    data class CloseReadBook(val keepReadAloud: Boolean = false) : ReadBookIntent
    data object OpenBooksDirPicker : ReadBookIntent
    data class BooksDirSelected(val uri: Uri) : ReadBookIntent
}

sealed interface ReadBookEffect {
    // Toast
    data class ShowToast(val message: String) : ReadBookEffect
    data object UpBookmarkBadge : ReadBookEffect
    data class LongToast(val message: String) : ReadBookEffect
    data class TtsCacheCleared(val message: String) : ReadBookEffect
    data object OpenTtsCacheScreen : ReadBookEffect
    data object OpenReadAloudPlayer : ReadBookEffect
    data class OpenNoveliaAuth(val returnTarget: String = "reader") : ReadBookEffect

    // Navigation / lifecycle
    data object Finish : ReadBookEffect
    data object Recreate : ReadBookEffect

    // ReadView operations (require Activity/View reference)
    data class UpdateReadViewConfig(val actions: Set<ConfigUpdateAction>) : ReadBookEffect
    data class UpContent(
        val relativePosition: Int,
        val resetPageOffset: Boolean,
        val success: (() -> Unit)? = null,
    ) : ReadBookEffect
    data class UpPageAnim(val upRecorder: Boolean) : ReadBookEffect
    data object UpTime : ReadBookEffect
    data class UpBattery(val level: Int) : ReadBookEffect
    data object UpSeekBar : ReadBookEffect
    data object UpMenuView : ReadBookEffect
    data object PageChanged : ReadBookEffect
    data object ContentLoadFinish : ReadBookEffect
    data object RefreshBookContent : ReadBookEffect

    // Menu / UI actions
    data object AddBookmark : ReadBookEffect
    data object CancelSelect : ReadBookEffect
    data object UpSystemUiVisibility : ReadBookEffect
    data class SetBrightness(val value: Int) : ReadBookEffect
    data class ToggleBrightnessAuto(val auto: Boolean, val value: Int) : ReadBookEffect

    // Read aloud / auto page
    data object ToggleReadAloud : ReadBookEffect
    data object ToggleAutoPage : ReadBookEffect
    data object StopAutoPage : ReadBookEffect

    // Search
    data class OpenSearchActivity(val word: String?, val bookUrl: String) : ReadBookEffect
    data class NavigateToSearchResult(
        val result: SearchResult,
        val chapterIndex: Int,
        val pageIndex: Int,
        val lineIndex: Int,
        val startCharIndex: Int,
        val endRelativePage: Int,
        val endLineIndex: Int,
        val endCharIndex: Int,
    ) : ReadBookEffect
    data object ExitSearch : ReadBookEffect

    // Source actions
    data class OpenBookInfo(val name: String, val author: String, val bookUrl: String) : ReadBookEffect
    data class OpenChapterList(val bookUrl: String) : ReadBookEffect
    data class OpenWebView(
        val title: String,
        val url: String,
        val html: String? = null,
    ) : ReadBookEffect

    // Menu actions that need Activity
    data object MenuSettingReplace : ReadBookEffect
    data class MenuTocRegex(val bookUrl: String, val tocRegex: String?) : ReadBookEffect
    data class MenuImageStyleChanged(val style: String) : ReadBookEffect

    // Text action menu (needs Activity for View operations)
    data class TextActionSpeak(val text: String) : ReadBookEffect
    data class TextActionReplace(val text: String, val bookName: String?) : ReadBookEffect

    // 应用辞典：由 Route/Activity 构造并启动外部辞典 Intent
    data class LaunchExternalDict(
        val app: ColorDictApp,
        val text: String,
        val geometry: ColorDictGeometry?,
    ) : ReadBookEffect

    // Screen / selection
    data object UpScreenTimeOut : ReadBookEffect
    data class UpTextSelectAble(val enabled: Boolean) : ReadBookEffect

    // TTS
    // UpTtsAloudSpan 效果已随 View 排版链退役移除：朗读高亮改由
    // ReadBook.composeReadAloudPosition 状态驱动（服务直写，画布窗口装饰消费）

    // Dialogs (Activity-driven)
    data object ShowConfirmSkipToChapter : ReadBookEffect
    // Replace editor (needs Activity context for ActivityResult)
    data class OpenReplaceEditor(val id: Long, val pattern: String?) : ReadBookEffect

    // Font folder picker
    data object OpenFontFolderPicker : ReadBookEffect

    // Read style SAF actions
    data object OpenReadStyleImagePicker : ReadBookEffect
    data class OpenReadStyleImagePickerForMode(val isNight: Boolean) : ReadBookEffect
    data object OpenReadStyleImport : ReadBookEffect
    data object OpenReadStyleExport : ReadBookEffect
    data class OpenAiChat(val context: io.novelia.app.domain.model.AiReadingContext) : ReadBookEffect
    data class ShareThemeFile(val file: java.io.File) : ReadBookEffect
    data class OpenMenuCustomIconPicker(val id: String) : ReadBookEffect
    data class OpenTitleBarCustomIconPicker(val id: String) : ReadBookEffect
    data object OpenBookmarkBadgeImagePicker : ReadBookEffect
    data object OpenSystemTtsSettings : ReadBookEffect
    data object OpenHttpTtsImportPicker : ReadBookEffect
    data object OpenHttpTtsExportPicker : ReadBookEffect
    data class OpenHttpTtsLogin(val engineId: Long) : ReadBookEffect

    // Day/night toggle
    data object ToggleDayNight : ReadBookEffect

    // Page anim changed — Activity calls readView.upPageAnim() + ReadBook.loadContent(false)
    data object PageAnimChanged : ReadBookEffect

    // Download chapters — Activity calls CacheBook.start()；只带真正需要下载的章节。
    data class DownloadChapters(val indices: List<Int>) : ReadBookEffect

    // 时间/电量广播注册已改为 Controller.onResume/onPause 直连（上游 cef92e41ff），
    // 不再经 effect 中转——resume 时 effect 收集器可能尚未启动会漏注册。
    data object SetOrientation : ReadBookEffect
    data object OpenBooksDirPicker : ReadBookEffect
    data object BackupNow : ReadBookEffect

    // Export — Activity handles file writing
    data class ExportJson(val json: String) : ReadBookEffect
}

@Immutable
sealed interface ReadBookSheet {
    data object ThemeManager : ReadBookSheet
    data object PageAnim : ReadBookSheet
    data object Download : ReadBookSheet
    data object Charset : ReadBookSheet
    data object SimulatedReading : ReadBookSheet
    data object ToolButtonConfig : ReadBookSheet
    data object TitleBarIconConfig : ReadBookSheet
    data object TitleBarActionConfig : ReadBookSheet
    data object MoreActions : ReadBookSheet
    data object EffectiveReplaces : ReadBookSheet
    data object ContentEdit : ReadBookSheet
    data object AppLog : ReadBookSheet
    data object ShadowSet : ReadBookSheet
    data object UnderlineConfig : ReadBookSheet
    data object FontSelect : ReadBookSheet
    data object TitleFontSelect : ReadBookSheet
    data object SecondaryFontSelect : ReadBookSheet
    data object HighlightRuleConfig : ReadBookSheet
    data object MoreConfig : ReadBookSheet
    data object BgTextConfig : ReadBookSheet
    data object ReadAloudConfig : ReadBookSheet
    data object SpeakEngineConfig : ReadBookSheet
    data object TtsReadLanguageConfig : ReadBookSheet
    data class HttpTtsEdit(val engineId: Long? = null) : ReadBookSheet
    data object PreDownloadConfig : ReadBookSheet
    data object AudioCacheCleanConfig : ReadBookSheet
    data object ClickActionConfig : ReadBookSheet
    data object PageKeyConfig : ReadBookSheet
    data object TextSelectMenuFilterConfig : ReadBookSheet
    data object InfoConfig : ReadBookSheet
    data class Dict(val word: String) : ReadBookSheet
    data class ExternalDict(
        val word: String,
        val gravity: Int? = null,
        val height: Int? = null,
        val width: Int? = null,
    ) : ReadBookSheet
    data class Bookmark(
        val bookmark: io.novelia.app.data.entities.Bookmark,
        val editPos: Int = -1,
    ) : ReadBookSheet

    data class Photo(
        val src: String,
        val sourceOrigin: String? = null,
    ) : ReadBookSheet

    data class FavoredFolderPicker(
        val kind: NoveliaContentKind,
        val currentFavoredId: String? = null,
    ) : ReadBookSheet
}

@Immutable
sealed interface ReadBookDialog {
    data class ConfirmRestoreProgress(val progress: BookProgress) : ReadBookDialog
    data object RestoreLastBookProgress : ReadBookDialog
    data object ConfirmSkipToChapter : ReadBookDialog
    data class ConfirmAddToBookshelf(val bookName: String) : ReadBookDialog
    data class ConfirmNextWenkuVolume(val nextTitle: String) : ReadBookDialog
    data object ConfirmRetranslate : ReadBookDialog
}

/**
 * Typed config update actions — replaces magic integer codes.
 * Each action represents a specific UI update operation.
 */
@Immutable
sealed interface ConfigUpdateAction {
    data object UpdateSystemUi : ConfigUpdateAction
    data object UpdateBackground : ConfigUpdateAction
    data object UpdateStyle : ConfigUpdateAction
    data object UpdateBackgroundAlpha : ConfigUpdateAction
    data object UpdatePageSlopSquare : ConfigUpdateAction
    data object ReloadContent : ConfigUpdateAction
    data object UpdateContent : ConfigUpdateAction
    data object UpdateChapterStyle : ConfigUpdateAction
    data object InvalidateTextPage : ConfigUpdateAction
    data object UpdateLayout : ConfigUpdateAction
    data object SubmitRenderTask : ConfigUpdateAction
    data object UpdatePageAnim : ConfigUpdateAction
}

/**
 * Typed config mutations — replaces direct `ReadBookConfig.xxx = value` + `postEvent(UP_CONFIG, ...)`.
 * Each variant carries [actions] that describe which UI updates are needed.
 */
@Immutable
sealed interface ConfigUpdate {
    val actions: Set<ConfigUpdateAction>

    // --- Text style ---
    data class TextSize(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class LetterSpacing(val value: Float) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class LineSpacing(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class ParagraphSpacing(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class ParagraphIndent(val value: String) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class TextItalic(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class TextBold(val value: Int) : ConfigUpdate {
        // 字重影响度量 + 辅字行会把 typeface 烘焙进 TextLine，必须重排
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class TextColor(val color: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.ReloadContent, ConfigUpdateAction.InvalidateTextPage)
    }
    data class TextAccentColor(val color: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.ReloadContent, ConfigUpdateAction.InvalidateTextPage)
    }
    data class SecondaryFont(val path: String) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class SecondaryTextColor(val color: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.ReloadContent, ConfigUpdateAction.InvalidateTextPage)
    }
    data class SecondaryTextSize(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class SecondaryTextBold(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class SecondaryTextItalic(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }

    // --- Title style ---
    data class TitleMode(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.ReloadContent)
    }
    data class TitleBold(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class TitleSegScaling(val value: Float) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class TitleLineSpacingExtra(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class TitleLineSpacingSub(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class TitleSize(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class TitleTopSpacing(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class TitleBottomSpacing(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class TitleColor(val color: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.ReloadContent, ConfigUpdateAction.InvalidateTextPage)
    }
    data class TitleFont(val path: String) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class TitleSegType(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class TitleSegDistance(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class TitleSegFlag(val value: String) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }

    // --- Header / footer tips ---
    data class HeaderMode(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle)
    }
    data class FooterMode(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle)
    }
    data class TipHeaderLeft(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.UpdateContent)
    }
    data class TipHeaderMiddle(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.UpdateContent)
    }
    data class TipHeaderRight(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.UpdateContent)
    }
    data class TipFooterLeft(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.UpdateContent)
    }
    data class TipFooterMiddle(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.UpdateContent)
    }
    data class TipFooterRight(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.UpdateContent)
    }

    data class CustomTipHeaderLeft(val value: String) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.UpdateContent)
    }
    data class CustomTipHeaderMiddle(val value: String) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.UpdateContent)
    }
    data class CustomTipHeaderRight(val value: String) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.UpdateContent)
    }
    data class CustomTipFooterLeft(val value: String) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.UpdateContent)
    }
    data class CustomTipFooterMiddle(val value: String) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.UpdateContent)
    }
    data class CustomTipFooterRight(val value: String) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.UpdateContent)
    }
    data class HeaderFont(val path: String) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle)
    }
    data class HeaderFontSize(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle)
    }
    data class TipHeaderColor(val color: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle)
    }
    data class TipFooterColor(val color: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle)
    }
    data class TipDividerColor(val color: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle)
    }

    // --- Layout / style ---
    data class StyleSelect(val index: Int) : ConfigUpdate {
        override val actions = setOf(
            ConfigUpdateAction.UpdateBackground,
            ConfigUpdateAction.UpdateStyle,
            ConfigUpdateAction.ReloadContent,
            ConfigUpdateAction.UpdateSystemUi,
            ConfigUpdateAction.UpdatePageAnim
        )
    }
    data class ShareLayout(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(
            ConfigUpdateAction.UpdateBackground,
            ConfigUpdateAction.UpdateStyle,
            ConfigUpdateAction.ReloadContent,
            ConfigUpdateAction.UpdatePageAnim
        )
    }
    data class PageAnim(val value: Int) : ConfigUpdate {
        override val actions = setOf(
            ConfigUpdateAction.UpdateBackground,
            ConfigUpdateAction.UpdatePageAnim,
            ConfigUpdateAction.ReloadContent
        )
    }

    data class PageAnimSpeed(val value: Int) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }

    // --- Menu colors ---
    data class MenuBgColor(val color: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateBackground, ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.ReloadContent, ConfigUpdateAction.UpdateSystemUi)
    }
    data class MenuAccentColor(val color: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateBackground, ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.ReloadContent)
    }
    data class MenuContainerColor(val color: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateBackground, ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.ReloadContent)
    }
    data class MenuBgColorNight(val color: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateBackground, ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.ReloadContent, ConfigUpdateAction.UpdateSystemUi)
    }
    data class MenuAccentColorNight(val color: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateBackground, ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.ReloadContent)
    }
    data class MenuContainerColorNight(val color: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateBackground, ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.ReloadContent)
    }
    data class MenuColorMode(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateSystemUi)
    }
    data class ReadBarStyle(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateSystemUi)
    }

    // --- Menu bar border ---
    data class BorderWidth(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateBackground, ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.ReloadContent)
    }
    data class BorderColor(val color: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateBackground, ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.ReloadContent)
    }
    data class BorderColorNight(val color: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateBackground, ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.ReloadContent)
    }

    // --- Shadow ---
    data class TextShadow(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class ShadowRadius(val value: Float) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class ShadowDx(val value: Float) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class ShadowDy(val value: Float) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
    }
    data class ShadowColor(val color: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.ReloadContent, ConfigUpdateAction.InvalidateTextPage)
    }

    // --- Underline ---
    data class Underline(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateContent, ConfigUpdateAction.InvalidateTextPage, ConfigUpdateAction.SubmitRenderTask)
    }
    data class DottedLine(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateContent, ConfigUpdateAction.InvalidateTextPage, ConfigUpdateAction.SubmitRenderTask)
    }
    data class UnderlineExtend(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateContent, ConfigUpdateAction.InvalidateTextPage, ConfigUpdateAction.SubmitRenderTask)
    }
    data class UnderlineHeight(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.InvalidateTextPage, ConfigUpdateAction.UpdateContent)
    }
    data class UnderlinePadding(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.InvalidateTextPage, ConfigUpdateAction.UpdateContent)
    }
    data class DottedBase(val value: Float) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateContent, ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.UpdateLayout)
    }
    data class DottedRatio(val value: Float) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateContent, ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.UpdateLayout)
    }
    data class UnderlineColor(val color: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle)
    }

    // --- Body padding ---
    data class PaddingTop(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateLayout, ConfigUpdateAction.ReloadContent)
    }
    data class PaddingBottom(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateLayout, ConfigUpdateAction.ReloadContent)
    }
    data class PaddingLeft(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateLayout, ConfigUpdateAction.ReloadContent)
    }
    data class PaddingRight(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateLayout, ConfigUpdateAction.ReloadContent)
    }

    // --- Header padding ---
    data class HeaderPaddingTop(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle)
    }
    data class HeaderPaddingBottom(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle)
    }
    data class HeaderPaddingLeft(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle)
    }
    data class HeaderPaddingRight(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle)
    }
    data class ShowHeaderLine(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle)
    }

    // --- Footer padding ---
    data class FooterPaddingTop(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle)
    }
    data class FooterPaddingBottom(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle)
    }
    data class FooterPaddingLeft(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle)
    }
    data class FooterPaddingRight(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle)
    }
    data class ShowFooterLine(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle)
    }

    // --- Background / display ---
    data class BgStr(val value: String) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateBackground, ConfigUpdateAction.UpdateBackgroundAlpha, ConfigUpdateAction.ReloadContent, ConfigUpdateAction.UpdateSystemUi)
    }
    data class BgStrNight(val value: String) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateBackground, ConfigUpdateAction.UpdateBackgroundAlpha, ConfigUpdateAction.ReloadContent, ConfigUpdateAction.UpdateSystemUi)
    }
    data class BgStrEInk(val value: String) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateBackground, ConfigUpdateAction.UpdateBackgroundAlpha, ConfigUpdateAction.ReloadContent, ConfigUpdateAction.UpdateSystemUi)
    }
    data class BgType(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateBackground, ConfigUpdateAction.UpdateBackgroundAlpha, ConfigUpdateAction.ReloadContent, ConfigUpdateAction.UpdateSystemUi)
    }
    data class BgTypeNight(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateBackground, ConfigUpdateAction.UpdateBackgroundAlpha, ConfigUpdateAction.ReloadContent, ConfigUpdateAction.UpdateSystemUi)
    }
    data class BgTypeEInk(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateBackground, ConfigUpdateAction.UpdateBackgroundAlpha, ConfigUpdateAction.ReloadContent, ConfigUpdateAction.UpdateSystemUi)
    }
    data class BgAlpha(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateBackgroundAlpha)
    }
    data class StatusIconDark(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.ReloadContent)
    }
    data class StyleName(val value: String) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MenuIconShowText(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MenuIconStyle(val value: Int) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MenuIconItemsPerRow(val value: Int) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MenuIconRowCount(val value: Int) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MenuBottomCornerRadius(val value: Int) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class FloatingBottomBar(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MenuTopBarBlurMode(val value: Int) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MenuBottomBarBlurMode(val value: Int) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MenuTopBarLiquidGlassButtons(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MenuFloatingIconLiquidGlass(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MenuTopBarTitleCapsule(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MenuBottomBarLiquidGlassButtons(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MenuTopBarBlurSelection(val mode: Int, val style: Int) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MenuBottomBarBlurStyle(val value: Int) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MenuBlurRadius(val value: Int) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MenuBlurAlpha(val value: Int) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MenuBlurColor(val color: Int) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MenuPaletteStyle(val value: String) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MenuLensRadius(val value: Float) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MenuCustomIcon(val id: String, val path: String) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class TitleBarCustomIcon(val id: String, val path: String) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class TitleBarIconPosition(val value: Int) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class ShowTitleBarIcons(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }

    // --- System UI (also updates AppConfig) ---
    data class HideStatusBar(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateSystemUi, ConfigUpdateAction.UpdateStyle)
    }
    data class HideNavigationBar(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateSystemUi, ConfigUpdateAction.UpdateStyle)
    }

    // --- Display toggles ---
    data class PaddingDisplayCutouts(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.UpdateStyle)
    }
    data class TitleBarMode(val value: String) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class ShowMenuIcon(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class ReadBodyToLh(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.ReloadContent)
    }
    data class TextFullJustify(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.ReloadContent)
    }
    data class TextBottomJustify(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.ReloadContent)
    }
    data class AdaptSpecialStyle(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.ReloadContent)
    }
    data class UseZhLayout(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.ReloadContent)
    }
    data class ShowBrightnessView(val value: String) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }

    data class BrightnessVwPos(val value: String) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }

    data class BrightnessAuto(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class UseUnderlineGlobal(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.ReloadContent)
    }
    data class ReadSliderMode(val value: String) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class DoubleHorizontalPage(val value: String) : ConfigUpdate {
        override val actions = setOf(
            ConfigUpdateAction.UpdateLayout,
            ConfigUpdateAction.ReloadContent,
        )
    }
    data class ProgressBarBehavior(val value: String) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class MouseWheelPage(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class VolumeKeyPage(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class VolumeKeyPageOnPlay(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class KeyPageOnLongPress(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class SliderVibrator(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class SelectVibrator(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }

    data class AutoSuggestDayNight(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class SelectText(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class SwipeToAddBookmark(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class BookmarkBadgeImage(val value: String) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class BookmarkBadgeSize(val value: Int) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class BookmarkBadgePosition(val value: String) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class BookmarkBadgeOffsetX(val value: Int) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class BookmarkBadgeOffsetY(val value: Int) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class NoAnimScrollPage(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class OptimizeRender(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(
            ConfigUpdateAction.UpdateChapterStyle,
            ConfigUpdateAction.ReloadContent,
            ConfigUpdateAction.SubmitRenderTask,
        )
    }
    data class ClickImgWay(val value: String) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class ShowImageLink(val value: Boolean) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.ReloadContent)
    }
    data class DisableReturnKey(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class ExpandTextMenu(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class ShowSelectMenuIcon(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class TextSelectMenuFilter(val value: String) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class ExternalDictDirectLaunch(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class ExternalDictApp(val value: String) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }
    data class ShowReadTitleAddition(val value: Boolean) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }

    // --- Auto read ---
    data class AutoReadSpeed(val value: Int) : ConfigUpdate {
        override val actions = emptySet<ConfigUpdateAction>()
    }

    // --- Chinese converter ---
    data class ChineseConverterType(val value: Int) : ConfigUpdate {
        override val actions = setOf(ConfigUpdateAction.ReloadContent)
    }
}

