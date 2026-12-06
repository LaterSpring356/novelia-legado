package io.novelia.app.ui.book.cache.manage

import androidx.lifecycle.ViewModel
import io.novelia.app.R
import io.novelia.app.domain.model.RecoveredChapterCache
import androidx.lifecycle.viewModelScope
import io.novelia.app.domain.gateway.BookCacheMaintenanceGateway
import io.novelia.app.domain.model.DeletedChapterCache
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

class CacheMaintenanceViewModel(
    private val maintenanceGateway: BookCacheMaintenanceGateway,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CacheMaintenanceUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<CacheMaintenanceEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    private var runningJob: Job? = null
    private var operationGeneration = 0L

    fun onIntent(intent: CacheMaintenanceIntent) {
        when (intent) {
            is CacheMaintenanceIntent.SelectTab -> {
                if (intent.tab == _uiState.value.tab) return
                operationGeneration++
                runningJob?.cancel()
                _uiState.update {
                    it.copy(
                        tab = intent.tab,
                        busyKind = null,
                        showDeleteConfirm = false,
                    )
                }
            }
            CacheMaintenanceIntent.Scan -> scan()
            CacheMaintenanceIntent.Cancel -> {
                operationGeneration++
                runningJob?.cancel()
                _uiState.update {
                    it.copy(
                        busyKind = null,
                        scannedTabs = (it.scannedTabs - it.tab).toImmutableSet(),
                    )
                }
            }
            is CacheMaintenanceIntent.ToggleOrphanBook -> toggleOrphan(intent.bookUrl)
            CacheMaintenanceIntent.ToggleAllOrphanBooks -> toggleAllOrphans()
            is CacheMaintenanceIntent.ToggleRecountBook -> toggleRecount(intent.bookUrl)
            CacheMaintenanceIntent.ToggleAllRecountBooks -> toggleAllRecounts()
            CacheMaintenanceIntent.RequestDelete -> if (!_uiState.value.isBusy) {
                _uiState.update { it.copy(showDeleteConfirm = true) }
            }
            CacheMaintenanceIntent.DismissDeleteConfirm -> _uiState.update {
                it.copy(showDeleteConfirm = false)
            }
            CacheMaintenanceIntent.ConfirmDelete -> deleteSelected()
            CacheMaintenanceIntent.RecountSelected -> recountSelected()
            CacheMaintenanceIntent.PreviewRecoverySelected -> previewRecoverySelected()
            CacheMaintenanceIntent.DismissRecoveryConfirm -> _uiState.update { it.copy(recoveryPreview = null) }
            CacheMaintenanceIntent.ConfirmRecoverySelected -> recoverSelected()
        }
    }

    private fun toggleOrphan(bookUrl: String) {
        if (_uiState.value.isBusy) return
        _uiState.update { state ->
            val selected = if (bookUrl in state.selectedOrphanBookUrls) {
                state.selectedOrphanBookUrls - bookUrl
            } else {
                state.selectedOrphanBookUrls + bookUrl
            }
            state.copy(selectedOrphanBookUrls = selected.toImmutableSet())
        }
    }

    private fun toggleAllOrphans() {
        if (_uiState.value.isBusy) return
        _uiState.update { state ->
            val selected = if (state.selectedOrphanBookUrls.size == state.orphanGroups.size) {
                persistentSetOf()
            } else {
                state.orphanGroups.mapTo(mutableSetOf()) { it.bookUrl }.toImmutableSet()
            }
            state.copy(selectedOrphanBookUrls = selected)
        }
    }

    private fun toggleRecount(bookUrl: String) {
        if (_uiState.value.isBusy) return
        _uiState.update { state ->
            val selected = if (bookUrl in state.selectedRecountBookUrls) {
                state.selectedRecountBookUrls - bookUrl
            } else {
                state.selectedRecountBookUrls + bookUrl
            }
            state.copy(selectedRecountBookUrls = selected.toImmutableSet())
        }
    }

    private fun toggleAllRecounts() {
        if (_uiState.value.isBusy) return
        _uiState.update { state ->
            val selected = if (state.selectedRecountBookUrls.size == state.recountTargets.size) {
                persistentSetOf()
            } else {
                state.recountTargets.mapTo(mutableSetOf()) { it.bookUrl }.toImmutableSet()
            }
            state.copy(selectedRecountBookUrls = selected)
        }
    }

    private fun scan() {
        if (_uiState.value.isBusy) return
        val tab = _uiState.value.tab
        val generation = ++operationGeneration
        resetResultFor(tab)
        runningJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    busyKind = CacheMaintenanceBusyKind.Scan,
                    scannedTabs = (it.scannedTabs - tab).toImmutableSet(),
                    scannedBooks = 0,
                    totalBooks = 0,
                )
            }
            try {
                val progress: (Int, Int) -> Unit = { current, total ->
                    _uiState.update { it.copy(scannedBooks = current, totalBooks = total) }
                }
                when (tab) {
                    CacheMaintenanceTab.OrphanChapters -> {
                        val groups = maintenanceGateway.scanOrphanedChapters(progress)
                        if (generation != operationGeneration) return@launch
                        _uiState.update {
                            it.copy(
                                orphanGroups = groups.toImmutableList(),
                                selectedOrphanBookUrls = persistentSetOf(),
                            )
                        }
                    }
                    CacheMaintenanceTab.WordCount -> {
                        val targets = maintenanceGateway.scanRecountTargets(progress)
                        if (generation != operationGeneration) return@launch
                        _uiState.update {
                            it.copy(
                                recountTargets = targets.toImmutableList(),
                                selectedRecountBookUrls = persistentSetOf(),
                            )
                        }
                    }
                }
                _uiState.update {
                    it.copy(scannedTabs = (it.scannedTabs + tab).toImmutableSet())
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                reportFailure(error)
            } finally {
                finishJob(currentCoroutineContext().job)
            }
        }
    }

    private fun deleteSelected() {
        if (_uiState.value.isBusy) return
        val groups = _uiState.value.selectedOrphanBooks
        if (groups.isEmpty()) return
        val generation = ++operationGeneration
        _uiState.update { it.copy(showDeleteConfirm = false, lastDeletion = null) }
        runningJob = viewModelScope.launch {
            _uiState.update { it.copy(busyKind = CacheMaintenanceBusyKind.Delete) }
            try {
                var deletedEntries = 0
                var freedBytes = 0L
                var skippedBooks = 0
                groups.forEach { group ->
                    val deleted = maintenanceGateway.deleteOrphanedChapters(
                        bookUrl = group.bookUrl,
                        entryNames = group.entryNames.toSet(),
                    )
                    deletedEntries += deleted.deletedEntries
                    freedBytes += deleted.freedBytes
                    val removed = deleted.skippedBooks == 0
                    if (!removed) {
                        skippedBooks += deleted.skippedBooks
                    }
                    // 逐组回写：长书取消时界面保留已完成删除与仍未处理的组，
                    // 不再等整批结束后才一次性写状态。
                    _uiState.update { state ->
                        state.copy(
                            lastDeletion = DeletedChapterCache(deletedEntries, freedBytes, skippedBooks),
                            orphanGroups = if (removed) {
                                state.orphanGroups.filterNot { it.bookUrl == group.bookUrl }.toImmutableList()
                            } else {
                                state.orphanGroups
                            },
                            selectedOrphanBookUrls = if (removed) {
                                (state.selectedOrphanBookUrls - group.bookUrl).toImmutableSet()
                            } else {
                                state.selectedOrphanBookUrls
                            },
                        )
                    }
                }
                if (generation != operationGeneration) return@launch
                _uiState.update {
                    it.copy(
                        selectedOrphanBookUrls = persistentSetOf(),
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                reportFailure(error)
            } finally {
                finishJob(currentCoroutineContext().job)
            }
        }
    }

    private fun previewRecoverySelected() {
        if (_uiState.value.isBusy) return
        val group = _uiState.value.selectedOrphanBooks.singleOrNull()
        if (group == null) {
            _effects.tryEmit(
                CacheMaintenanceEffect.ShowMessageRes(R.string.cache_maintenance_select_one)
            )
            return
        }
        val generation = ++operationGeneration
        runningJob = viewModelScope.launch {
            _uiState.update { it.copy(busyKind = CacheMaintenanceBusyKind.Recover) }
            try {
                val preview = maintenanceGateway.previewOrphanRecovery(
                    group.bookUrl,
                    group.entryNames.toSet(),
                )
                if (generation != operationGeneration) return@launch
                if (preview.privateLocked) {
                    _effects.tryEmit(
                        CacheMaintenanceEffect.ShowMessageRes(
                            R.string.cache_maintenance_private_locked
                        )
                    )
                } else {
                    _uiState.update { it.copy(recoveryPreview = preview) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                reportFailure(error)
            } finally {
                finishJob(currentCoroutineContext().job)
            }
        }
    }

    private fun recoverSelected() {
        if (_uiState.value.isBusy) return
        val preview = _uiState.value.recoveryPreview ?: return
        val group = _uiState.value.orphanGroups.firstOrNull { it.bookUrl == preview.bookUrl }
            ?: return
        val generation = ++operationGeneration
        runningJob = viewModelScope.launch {
            _uiState.update { it.copy(busyKind = CacheMaintenanceBusyKind.Recover) }
            try {
                val restored = maintenanceGateway.recoverOrphanedChapters(
                    bookUrl = group.bookUrl,
                    entryNames = group.entryNames.toSet(),
                )
                if (generation != operationGeneration) return@launch
                val refreshed = maintenanceGateway.scanOrphanedChapters()
                _uiState.update {
                    it.copy(
                        recoveryPreview = null,
                        lastRecovery = restored,
                        orphanGroups = refreshed.toImmutableList(),
                        selectedOrphanBookUrls = persistentSetOf(),
                        scannedTabs = (it.scannedTabs + CacheMaintenanceTab.OrphanChapters).toImmutableSet(),
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                reportFailure(error)
            } finally {
                finishJob(currentCoroutineContext().job)
            }
        }
    }
    private fun recountSelected() {
        if (_uiState.value.isBusy) return
        val bookUrls = _uiState.value.selectedRecountBookUrls
        if (bookUrls.isEmpty()) return
        val generation = ++operationGeneration
        _uiState.update { it.copy(lastRecount = null) }
        runningJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    busyKind = CacheMaintenanceBusyKind.Recount,
                    scannedBooks = 0,
                    totalBooks = 0,
                )
            }
            try {
                val progress: (Int, Int) -> Unit = { current, total ->
                    _uiState.update { it.copy(scannedBooks = current, totalBooks = total) }
                }
                val outcome = maintenanceGateway.recountWordCounts(bookUrls, progress)
                if (generation != operationGeneration) return@launch
                _uiState.update {
                    it.copy(
                        lastRecount = outcome,
                        recountTargets = it.recountTargets
                            .filterNot { target -> target.bookUrl in bookUrls }
                            .toImmutableList(),
                        selectedRecountBookUrls = persistentSetOf(),
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                reportFailure(error)
            } finally {
                finishJob(currentCoroutineContext().job)
            }
        }
    }

    private fun resetResultFor(tab: CacheMaintenanceTab) {
        _uiState.update {
            when (tab) {
                CacheMaintenanceTab.OrphanChapters -> it.copy(
                    lastDeletion = null,
                    orphanGroups = persistentListOf(),
                    selectedOrphanBookUrls = persistentSetOf(),
                )
                CacheMaintenanceTab.WordCount -> it.copy(
                    lastRecount = null,
                    recountTargets = persistentListOf(),
                    selectedRecountBookUrls = persistentSetOf(),
                )
            }
        }
    }

    private fun finishJob(job: Job) {
        if (runningJob === job) {
            _uiState.update { it.copy(busyKind = null) }
        }
    }

    private fun reportFailure(error: Throwable) {
        _effects.tryEmit(
            CacheMaintenanceEffect.ShowMessage(
                error.localizedMessage ?: error.javaClass.simpleName,
            )
        )
    }
}
