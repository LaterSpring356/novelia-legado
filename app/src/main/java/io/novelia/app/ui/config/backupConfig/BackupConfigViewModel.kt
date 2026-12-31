// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.config.backupConfig

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.R
import io.novelia.app.domain.model.RestoreMode
import io.novelia.app.domain.model.RestoreOperationResult
import io.novelia.app.domain.model.RestorePreview
import io.novelia.app.domain.usecase.BackupRestoreUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx

class BackupConfigViewModel(
    private val backupRestoreUseCase: BackupRestoreUseCase,
) : ViewModel() {

    // 恢复配置会触发 Activity 重建（主题/界面配置变更），结果状态放在 ViewModel 里
    // 才能在重建后继续显示恢复结果对话框。
    private val _restoreResult = MutableStateFlow<RestoreOperationResult?>(null)
    val restoreResult: StateFlow<RestoreOperationResult?> = _restoreResult.asStateFlow()

    fun onRestoreFinished(result: RestoreOperationResult) {
        _restoreResult.value = result
    }

    fun clearRestoreResult() {
        _restoreResult.value = null
    }

    fun backup(backupPath: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                backupRestoreUseCase.backup(backupPath)
                withContext(Dispatchers.Main) { onSuccess() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onError(e.localizedMessage ?: appCtx.getString(R.string.backup_error))
                }
            }
        }
    }

    fun preview(
        uri: Uri,
        onSuccess: (RestorePreview) -> Unit,
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val preview = backupRestoreUseCase.previewBackup(uri.toString())
                withContext(Dispatchers.Main) { onSuccess(preview) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onError(e.localizedMessage ?: appCtx.getString(R.string.invalid_format))
                }
            }
        }
    }

    fun restore(
        uri: Uri,
        selectedCategories: Set<String>?,
        mode: RestoreMode,
        onSuccess: (RestoreOperationResult) -> Unit,
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val result = backupRestoreUseCase.restoreLocal(
                    uri = uri.toString(),
                    selectedCategories = selectedCategories,
                    mode = mode,
                )
                withContext(Dispatchers.Main) { onSuccess(result) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onError(e.localizedMessage ?: appCtx.getString(R.string.restore_error))
                }
            }
        }
    }
}
