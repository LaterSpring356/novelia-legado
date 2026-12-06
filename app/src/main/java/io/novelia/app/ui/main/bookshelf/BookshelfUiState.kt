package io.novelia.app.ui.main.bookshelf

import androidx.compose.runtime.Stable
import io.novelia.app.data.entities.BookGroup
import io.novelia.app.domain.model.PrivateAccessState
import io.novelia.app.domain.model.PrivateUnlockTarget
import io.novelia.app.domain.model.settings.PrivateAccessSettings
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.ui.widget.components.list.ListUiState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf

@Stable
data class BookshelfGroupSelectorState(
    val isInitialLoading: Boolean = true,
    val groups: ImmutableList<BookGroupUi> = persistentListOf(),
    val selectedGroupIndex: Int = 0,
    val selectedGroupId: Long = BookGroup.IdAll
)

@Stable
data class BookshelfSeriesUi(
    val name: String,
    val cover: String?,
    val books: ImmutableList<BookUiItem>,
)

sealed interface BookshelfOverlay {
    data object ExportSheet : BookshelfOverlay
    data object ConfigSheet : BookshelfOverlay
    data class CreateSeries(val bookUrls: Set<String>) : BookshelfOverlay
    data class RenameSeries(val name: String) : BookshelfOverlay
    data class DissolveSeries(val name: String) : BookshelfOverlay
    /** 云夹管理（当前 kind） */
    data object FavoredFolderManage : BookshelfOverlay
    data object LogSheet : BookshelfOverlay
    data object GroupMenu : BookshelfOverlay
    data class GroupEditSheet(val groupId: Long) : BookshelfOverlay
    /** 单本 / 多选换夹：复用 FavoredFolderPickerSheet，仅云书 */
    data class MoveToFavored(val bookUrls: Set<String>) : BookshelfOverlay
    data object BatchDownloadConfirmDialog : BookshelfOverlay
    data object ClearLocalShelfConfirmDialog : BookshelfOverlay
    data object CloudFilterSheet : BookshelfOverlay

    /** 应用内密码解锁（生物不可用、用户点了"使用密码"，或设备不支持时的兜底）（上游 7b1e90e02a） */
    data class PrivatePassword(val target: PrivateUnlockTarget) : BookshelfOverlay
}

@Stable
data class BookshelfUiState(
    override val items: ImmutableList<BookUiItem> = persistentListOf(),
    override val selectedIds: ImmutableSet<Any> = persistentSetOf(),
    override val searchKey: String = "",
    override val isSearch: Boolean = false,
    override val isLoading: Boolean = false,
    val isInitialLoading: Boolean = true,
    val groups: ImmutableList<BookGroupUi> = persistentListOf(),
    val allGroups: ImmutableList<BookGroupUi> = persistentListOf(),
    val groupPreviews: ImmutableMap<Long, ImmutableList<BookUiItem>> = persistentMapOf(),
    val groupBookCounts: ImmutableMap<Long, Int> = persistentMapOf(),
    val currentGroupBookCount: Int = 0,
    val allBooksCount: Int = 0,
    val selectedGroupIndex: Int = 0,
    val selectedGroupId: Long = BookGroup.IdNoveliaAll,
    /** 当前书架内容种类；UI segmented */
    val contentKind: NoveliaContentKind = NoveliaContentKind.Web,
    val isLoggedIn: Boolean = false,
    val canViewNsfw: Boolean = false,
    val loadingText: String? = null,
    val upBooksCount: Int = 0,
    val updatingBooks: ImmutableSet<String> = persistentSetOf(),
    val activeOverlay: BookshelfOverlay? = null,
    val isEditMode: Boolean = false,
    val selectedBookUrls: ImmutableSet<String> = persistentSetOf(),
    val isInFolderRoot: Boolean = false,
    val isRefreshing: Boolean = false,
    val isShelfSyncing: Boolean = false,
    val bookGroupStyle: Int = 0,
    val bookshelfSort: Int = 0,
    val bookshelfSortOrder: Int = 1,
    val title: String = "",
    val subtitle: String? = null,
    val currentGroupName: String? = null,
    val draggingBooks: ImmutableList<BookUiItem>? = null,
    val pendingSavedBooks: ImmutableList<BookUiItem>? = null,
    val series: ImmutableList<BookshelfSeriesUi> = persistentListOf(),
    val expandedSeriesIds: ImmutableSet<String> = persistentSetOf(),
    val allGroupBooks: ImmutableMap<Long, ImmutableList<BookUiItem>> = persistentMapOf(),
    val cloudWebFilter: CloudWebFilter = CloudWebFilter(),
    val cloudWenkuFilter: CloudWenkuFilter = CloudWenkuFilter(),
    /** 私密内容解锁状态；未设置本地密码时 hasPassword=false，私密功能不可用（上游 7b1e90e02a） */
    val privateAccess: PrivateAccessState = PrivateAccessState(),
    /** 验证时机与频率设置；决定哪些私密内容此刻处于锁定态 */
    val privateSettings: PrivateAccessSettings = PrivateAccessSettings(),

    /**
     * 等待解锁后打开的书：解锁是一件"一致性关键"的事，打开书籍因此落成状态而不是
     * 一次性 Effect——否则列表尚未重新过滤出这本书时事件就丢了。
     */
    val pendingOpenBookUrl: String? = null,
) : ListUiState<BookUiItem> {

    fun isBookLocked(bookUi: BookUiItem): Boolean =
        bookUi.isLocked(privateAccess, privateSettings.verifyOnOpenBook)

    /**
     * 某个分组当前是否处于锁定态。
     *
     * 判定放在这里而不是 ViewModel：只有锁定的是**这个分组自己的内容区**，
     * 分页容器与相邻分组保持可交互，否则用户会被卡在锁定页里无法切走。
     */
    fun isGroupLocked(group: BookGroupUi): Boolean =
        group.isPrivate &&
                privateSettings.verifyOnEnterGroup &&
                !privateAccess.isTargetGranted(null, group.groupId)

    /** 当前选中分组是否锁定 */
    val selectedGroupLocked: Boolean
        get() = groups.firstOrNull { it.groupId == selectedGroupId }?.let(::isGroupLocked) == true
}

/**
 * 书架私密解锁相关的一次性事件。（上游以统一 BookshelfEffect 承载，
 * 本仓书架 VM 无统一 effects 流，单列窄流等价）
 */
sealed interface PrivateShelfEffect {
    /** 交给宿主弹出系统生物验证框（需要 FragmentActivity） */
    data class RequestBiometricUnlock(val target: PrivateUnlockTarget) : PrivateShelfEffect

    /** 私密功能需要本地密码，引导去设置页 */
    data object NavigateToLocalPasswordSettings : PrivateShelfEffect

    /** 锁定/标记操作的轻提示 */
    data class ShowMessage(val message: String) : PrivateShelfEffect
}

