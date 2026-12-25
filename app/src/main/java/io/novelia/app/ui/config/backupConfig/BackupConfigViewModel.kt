package io.novelia.app.ui.config.backupConfig

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.R
import io.novelia.app.domain.usecase.BackupRestoreUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx

class BackupConfigViewModel(
    private val backupRestoreUseCase: BackupRestoreUseCase,
) : ViewModel() {

    fun backup(backupPath: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                backupRestoreUseCase.backup(backupPath)
                withContext(Dispatchers.Main) {
                    onSuccess()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onError(e.localizedMessage ?: appCtx.getString(R.string.backup_error))
                }
            }
        }
    }

    fun restore(uri: Uri, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                backupRestoreUseCase.restoreLocal(uri.toString())
                withContext(Dispatchers.Main) {
                    onSuccess()
                }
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
