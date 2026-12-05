package io.novelia.app.ui.book.cache.manage

import androidx.annotation.StringRes
import androidx.compose.runtime.Stable
import io.novelia.app.domain.model.DeletedChapterCache
import io.novelia.app.domain.model.OrphanedChapterGroup
import io.novelia.app.domain.model.OrphanRecoveryPreview
import io.novelia.app.domain.model.RecoveredChapterCache
import io.novelia.app.domain.model.RecountOutcome
import io.novelia.app.domain.model.WordCountRecountTarget
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList

enum class CacheMaintenanceTab { OrphanChapters, WordCount }

enum class CacheMaintenanceBusyKind { Scan, Delete, Recover, Recount }

@Stable
data class CacheMaintenanceUiState(
    val tab: CacheMaintenanceTab = CacheMaintenanceTab.OrphanChapters,
    val busyKind: CacheMaintenanceBusyKind? = null,
    val scannedBooks: Int = 0,
    val totalBooks: Int = 0,
    val scannedTabs: ImmutableSet<CacheMaintenanceTab> = persistentSetOf(),
    val orphanGroups: ImmutableList<OrphanedChapterGroup> = persistentListOf(),
    val selectedOrphanBookUrls: ImmutableSet<String> = persistentSetOf(),
    val recountTargets: ImmutableList<WordCountRecountTarget> = persistentListOf(),
    val selectedRecountBookUrls: ImmutableSet<String> = persistentSetOf(),
    val lastDeletion: DeletedChapterCache? = null,
    val recoveryPreview: OrphanRecoveryPreview? = null,
    val lastRecovery: RecoveredChapterCache? = null,
    val lastRecount: RecountOutcome? = null,
    val showDeleteConfirm: Boolean = false,
) {
    val isBusy: Boolean get() = busyKind != null
    val hasScanned: Boolean get() = tab in scannedTabs

    val selectedOrphanBooks: ImmutableList<OrphanedChapterGroup>
        get() = orphanGroups.filter { it.bookUrl in selectedOrphanBookUrls }.toImmutableList()
}

sealed interface CacheMaintenanceIntent {
    data class SelectTab(val tab: CacheMaintenanceTab) : CacheMaintenanceIntent
    data object Scan : CacheMaintenanceIntent
    data object Cancel : CacheMaintenanceIntent
    data class ToggleOrphanBook(val bookUrl: String) : CacheMaintenanceIntent
    data object ToggleAllOrphanBooks : CacheMaintenanceIntent
    data class ToggleRecountBook(val bookUrl: String) : CacheMaintenanceIntent
    data object ToggleAllRecountBooks : CacheMaintenanceIntent
    data object RequestDelete : CacheMaintenanceIntent
    data object DismissDeleteConfirm : CacheMaintenanceIntent
    data object ConfirmDelete : CacheMaintenanceIntent
    data object RecountSelected : CacheMaintenanceIntent
    data object PreviewRecoverySelected : CacheMaintenanceIntent
    data object DismissRecoveryConfirm : CacheMaintenanceIntent
    data object ConfirmRecoverySelected : CacheMaintenanceIntent
}

sealed interface CacheMaintenanceEffect {
    data class ShowMessage(val message: String) : CacheMaintenanceEffect
    data class ShowMessageRes(
        @param:StringRes val messageRes: Int,
        val formatArgs: List<Any> = emptyList(),
    ) : CacheMaintenanceEffect
}
