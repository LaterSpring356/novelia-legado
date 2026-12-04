package io.novelia.app.ui.book.info

import android.net.Uri
import androidx.compose.runtime.Stable
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.readRecord.ReadRecordTimelineDay
import io.novelia.app.domain.model.ConflictBookSummary
import io.novelia.app.data.novelia.NoveliaWebEngine
import io.novelia.app.data.novelia.NoveliaWebReaderSettings
import io.novelia.app.ui.main.novelia.discover.DiscoverSection
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

const val READER_RESULT_DELETED = 100

@Stable
data class HighlightedTag(
    val matchedLabels: List<String>,
    val title: String?,
)

@Stable
data class BookInfoUiState(
    val book: BookInfoBookUi? = null,
    val noveliaWebDetail: NoveliaWebDetailUi? = null,
    val noveliaWenkuDetail: NoveliaWenkuDetailUi? = null,
    /** 文库父书阅读版本（语言 / 译源）；网络书不用 */
    val noveliaWenkuReaderSettings: NoveliaWebReaderSettings = NoveliaWebReaderSettings.Default,
    val noveliaWenkuAvailableEngines: ImmutableList<NoveliaWebEngine> = persistentListOf(),
    val hasChapters: Boolean = false,
    val webFiles: List<BookInfoWebFile> = emptyList(),
    val highlightedTags: List<HighlightedTag> = emptyList(),
    val kindLabels: List<String> = emptyList(),
    val groupNames: String? = null,
    val hasCustomGroup: Boolean = false,
    val readRecordTotalTime: Long = 0L,
    val readRecordTimelineDays: List<ReadRecordTimelineDay> = emptyList(),
    val inBookshelf: Boolean = false,
    /** 书架上同名同作者的其他副本（「书架操作」Sheet 展示用，上游 45a9425c87/38af86b817）。 */
    val shelfCopies: List<ConflictBookSummary> = emptyList(),
    val isLoggedIn: Boolean = false,
    val isTocLoading: Boolean = false,
    val isDetailLoading: Boolean = false,
    val isBusy: Boolean = false,
    /** 正在缓存/打开的分卷 asin；仅在对应封面显示轻量 loading */
    val loadingVolumeAsin: String? = null,
    /** 可取阅画廊当前放大卷 asin；null = 无放大（底栏续读） */
    val focusedVolumeAsin: String? = null,
    /** 当前放大卷的阅读进度；null = 未查询/无数据 */
    val volumeProgress: VolumeProgress? = null,
    val deleteAlertEnabled: Boolean = true,
    val deleteOriginal: Boolean = false,
    val showAppLogSheet: Boolean = false,
    val sheet: BookInfoSheet = BookInfoSheet.None,
    val dialog: BookInfoDialog? = null,
) {
    val isNoveliaWebDetail: Boolean get() = noveliaWebDetail != null
    val isNoveliaWenkuDetail: Boolean get() = noveliaWenkuDetail != null
    /** Shared: web + wenku both host the Novelia comment section. */
    val isNoveliaCloudDetail: Boolean get() = isNoveliaWebDetail || isNoveliaWenkuDetail
}

@Stable
data class BookInfoBookUi(
    val bookUrl: String,
    val name: String,
    val author: String,
    val realAuthor: String,
    val origin: String,
    val originName: String,
    val coverPath: String?,
    val group: Long,
    val isLocal: Boolean,
    val type: Int,
    val canUpdate: Boolean,
    val splitLongChapter: Boolean,
    val durChapterTitle: String?,
    val latestChapterTitle: String?,
    val totalChapterNum: Int,
    val durChapterIndex: Int,
    val remark: String?,
    val displayIntro: String?,
    /** 云收藏夹 id；非云书为 null */
    val favoredId: String? = null,
    val variable: String? = null,
    val disableReadRecord: Boolean = false,
)

sealed interface BookInfoSheet {
    data object None : BookInfoSheet
    data object CoverPicker : BookInfoSheet
    data object GroupPicker : BookInfoSheet
    /** 云收藏夹选择（新收藏 / 换夹） */
    data object FavoredFolderPicker : BookInfoSheet
    /** 已入架书籍的「书架操作」：其他副本 / 分组 / 删除（上游 45a9425c87） */
    data object ShelfActions : BookInfoSheet
    data object ReadRecord : BookInfoSheet
    data class WebFiles(val openAfterImport: Boolean) : BookInfoSheet
    data class ArchiveEntries(
        val archiveUri: Uri,
        val entries: List<String>,
        val openAfterImport: Boolean,
    ) : BookInfoSheet
}

sealed interface BookInfoDialog {
    data class DeleteBook(val isLocal: Boolean) : BookInfoDialog
    data object RemoveFavorite : BookInfoDialog
    data class EditRemark(val remark: String?) : BookInfoDialog
    data class PhotoPreview(val path: String) : BookInfoDialog
    data class UnsupportedWebFile(
        val webFile: BookInfoWebFile,
        val openAfterImport: Boolean,
    ) : BookInfoDialog
    data class SelectWenkuWebNovel(val webIds: ImmutableList<String>) : BookInfoDialog
}

data class BookInfoWebFile(
    val url: String,
    val name: String,
) {
    override fun toString(): String = name
}

sealed interface BookInfoIntent {
    data object DismissSheet : BookInfoIntent
    data object DismissDialog : BookInfoIntent
    data object DismissAppLogSheet : BookInfoIntent
    data class MenuAction(val action: BookInfoMenuAction) : BookInfoIntent
    data class AuthorClick(
        val author: String,
        val longClick: Boolean = false,
    ) : BookInfoIntent
    data class BookNameClick(val longClick: Boolean) : BookInfoIntent
    data class SearchTagClick(val tag: String) : BookInfoIntent
    data class SearchArtistClick(val artist: String) : BookInfoIntent
    data class SearchPublisherClick(val publisher: String) : BookInfoIntent
    data object OriginClick : BookInfoIntent
    data object ReadClick : BookInfoIntent
    data object ShelfClick : BookInfoIntent
    /** 「书架操作」Sheet 的删除键：按云端/本地回放原有删除确认框（上游 45a9425c87 保留路径）。 */
    data object DeleteCurrentBook : BookInfoIntent
    data object TocClick : BookInfoIntent
    data object CoverClick : BookInfoIntent
    data object CoverLongClick : BookInfoIntent
    data object GroupClick : BookInfoIntent
    data object ReadRecordClick : BookInfoIntent
    data object RemarkClick : BookInfoIntent
    data class SaveCover(val path: String) : BookInfoIntent
    data class ConfirmDelete(val deleteOriginal: Boolean) : BookInfoIntent
    data object ConfirmRemoveFavorite : BookInfoIntent
    data class UpdateRemark(val remark: String) : BookInfoIntent
    data class SelectGroup(val groupId: Long) : BookInfoIntent
    data class SelectFavoredFolder(val favoredId: String) : BookInfoIntent
    data class CreateFavoredFolder(
        val title: String,
        val onCreated: (String?) -> Unit,
    ) : BookInfoIntent
    data class DeleteFavoredFolder(val folderId: String) : BookInfoIntent
    data class SelectCover(val coverUrl: String) : BookInfoIntent
    data class SelectWebFile(
        val webFile: BookInfoWebFile,
        val openAfterImport: Boolean,
    ) : BookInfoIntent
    data class OpenUnsupportedWebFile(
        val webFile: BookInfoWebFile,
    ) : BookInfoIntent
    data class SelectArchiveEntry(
        val archiveUri: Uri,
        val entryName: String,
        val openAfterImport: Boolean,
    ) : BookInfoIntent

    data object WenkuWebNovelClick : BookInfoIntent
    data class SelectWenkuWebNovel(val webId: String) : BookInfoIntent
    data class WenkuVolumeClick(val asin: String) : BookInfoIntent
    /** 可取阅画廊：取消聚焦（滚动/点空白等） */
    data object WenkuGalleryDismiss : BookInfoIntent
    /** 长按分卷封面：大图预览 */
    data class WenkuVolumeCoverLongClick(val cover: String) : BookInfoIntent
    /** 文库详情：阅读前选择版本（写父书，打开分卷时再下载） */
    data class UpdateWenkuReaderSettings(
        val settings: NoveliaWebReaderSettings,
    ) : BookInfoIntent
}

sealed interface BookInfoEffect {
    data class Finish(
        val resultCode: Int? = null,
        val afterTransition: Boolean = false,
    ) : BookInfoEffect

    data class OpenBookInfoEdit(val bookUrl: String) : BookInfoEffect
    data class OpenToc(val bookUrl: String) : BookInfoEffect
    data class OpenReader(
        val book: Book,
        val inBookshelf: Boolean,
        val chapterChanged: Boolean,
    ) : BookInfoEffect
    data object OpenSelectBooksDir : BookInfoEffect
    data class OpenFile(val uri: Uri, val mimeType: String) : BookInfoEffect
    data class PerformAction(
        val action: BookInfoAction,
    ) : BookInfoEffect
    data class NavigateToBookInfo(
        val name: String?,
        val author: String?,
        val bookUrl: String,
        val origin: String?,
        val coverPath: String?,
    ) : BookInfoEffect
    data class RequireLogin(val returnTarget: String = "bookInfo") : BookInfoEffect

    data class OpenSearch(
        val key: String,
        val section: DiscoverSection? = null,
    ) : BookInfoEffect
}

sealed interface BookInfoAction {
    data class Search(
        val keyword: String,
        val section: DiscoverSection? = null,
    ) : BookInfoAction
    data class ShareText(val chooserTitle: String, val text: String) : BookInfoAction
    data class CopyText(val text: String) : BookInfoAction
    data object ClearCache : BookInfoAction
}

enum class BookInfoMenuAction {
    Edit,
    Share,
    Refresh,
    ReadRecord,
    Top,
    CopyBookUrl,
    CopyTocUrl,
    ToggleCanUpdate,
    ToggleReadRecordDisabled,
    ToggleSplitLongChapter,
    ToggleDeleteAlert,
    ClearCache,
    ShowLog,
}

/** 放大态分卷的阅读进度 */
data class VolumeProgress(
    val durChapterIndex: Int,
    val totalChapterNum: Int,
    val durChapterTitle: String?,
)

