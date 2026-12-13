package io.novelia.app.ui.about

import android.app.Application
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.viewModelScope
import io.novelia.app.BuildConfig
import io.novelia.app.R
import io.novelia.app.base.BaseViewModel
import io.novelia.app.constant.AppLog
import io.novelia.app.constant.NoveliaCompliance
import io.novelia.app.data.release.GitHubReleaseClient
import io.novelia.app.help.CrashHandler
import io.novelia.app.help.config.AppConfig
import io.novelia.app.utils.FileDoc
import io.novelia.app.utils.FileUtils
import io.novelia.app.utils.compress.ZipUtils
import io.novelia.app.utils.createFileIfNotExist
import io.novelia.app.utils.createFolderIfNotExist
import io.novelia.app.utils.delete
import io.novelia.app.utils.externalCache
import io.novelia.app.utils.find
import io.novelia.app.utils.getFile
import io.novelia.app.utils.list
import io.novelia.app.utils.openInputStream
import io.novelia.app.utils.openOutputStream
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.io.FileFilter

class AboutViewModel(application: Application) : BaseViewModel(application) {

    private val _uiState = MutableStateFlow(AboutUiState())
    val uiState: StateFlow<AboutUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<AboutEffect>(extraBufferCapacity = 8)
    val effects = _effects.asSharedFlow()

    init {
        checkForUpdates(userInitiated = false)
    }

    fun onIntent(intent: AboutIntent) {
        when (intent) {
            is AboutIntent.DismissSheet -> _uiState.update { it.copy(sheet = AboutSheet.None) }
            AboutIntent.CheckUpdate -> checkForUpdates(userInitiated = true)
            AboutIntent.OpenRelease -> openRelease()
            AboutIntent.ShowUpdateNotes -> showUpdateNotes()
            is AboutIntent.ShowMdFile -> showMdFile(intent.title, intent.fileName)
            is AboutIntent.ShowCrashLogs -> showCrashLogs()
            AboutIntent.OpenSourceCode -> _effects.tryEmit(
                AboutEffect.OpenUrl(
                    NoveliaCompliance.sourceCodeUrl(
                        repositoryUrl = BuildConfig.SOURCE_CODE_URL,
                        versionName = BuildConfig.VERSION_NAME,
                    )
                )
            )
            is AboutIntent.SaveLog -> saveLog()
            is AboutIntent.CreateHeapDump -> createHeapDump()
            is AboutIntent.ClearCrashLogs -> clearCrashLogs()
            is AboutIntent.ReadCrashFile -> readCrashFile(intent.fileDoc)
        }
    }

    private fun checkForUpdates(userInitiated: Boolean) {
        if (_uiState.value.checkingUpdate) return
        _uiState.update { it.copy(checkingUpdate = true, updateCheckFailed = false) }
        execute {
            GitHubReleaseClient.latestRelease(
                repositoryUrl = BuildConfig.SOURCE_CODE_URL,
                currentVersion = BuildConfig.VERSION_NAME,
            )
        }.onSuccess { release ->
            val updateAvailable = release != null && NoveliaCompliance.isNewerVersion(
                release.tagName,
                BuildConfig.VERSION_NAME,
            )
            _uiState.update { state ->
                if (release == null) {
                    state.copy(
                        latestRelease = null,
                        updateAvailable = false,
                        checkingUpdate = false,
                        updateCheckFailed = false,
                    )
                } else {
                    state.copy(
                        latestRelease = AboutReleaseUi(
                            tagName = release.tagName,
                            title = release.title.ifBlank { release.tagName },
                            notes = release.body,
                            htmlUrl = release.htmlUrl,
                            prerelease = release.prerelease,
                        ),
                        updateAvailable = updateAvailable,
                        checkingUpdate = false,
                        updateCheckFailed = false,
                    )
                }
            }
            if (userInitiated) {
                val toast = when {
                    release == null -> "当前已是最新版本"
                    updateAvailable -> "发现新版本：${release.tagName}"
                    else -> "当前已是最新版本（${release.tagName}）"
                }
                _effects.tryEmit(AboutEffect.ShowToast(toast))
            }
        }.onError { error ->
            _uiState.update {
                it.copy(checkingUpdate = false, updateCheckFailed = true)
            }
            if (userInitiated) {
                val detail = error.localizedMessage?.takeIf { it.isNotBlank() } ?: "网络异常"
                _effects.tryEmit(AboutEffect.ShowToast(context.getString(R.string.about_update_failed_detail, detail)))
            }
        }
    }

    private fun openRelease() {
        val url = _uiState.value.latestRelease?.htmlUrl
            ?.takeIf { it.isNotBlank() }
            ?: NoveliaCompliance.releasesUrl(BuildConfig.SOURCE_CODE_URL)
        if (url.isNotBlank()) openUrl(url)
    }

    private fun showUpdateNotes() {
        val release = _uiState.value.latestRelease ?: return
        _uiState.update {
            it.copy(
                sheet = AboutSheet.Markdown(
                    title = release.title.ifBlank { release.tagName },
                    content = release.notes.ifBlank { context.getString(R.string.about_no_data) },
                )
            )
        }
    }

    private fun openUrl(url: String) {
        if (url.isNotBlank()) _effects.tryEmit(AboutEffect.OpenUrl(url))
    }

    private fun showMdFile(title: String, fileName: String) {
        execute {
            String(context.assets.open(fileName).readBytes())
        }.onSuccess { content ->
            _uiState.update { it.copy(sheet = AboutSheet.Markdown(title, content)) }
        }
    }

    private fun showCrashLogs() {
        execute {
            loadCrashLogFiles()
        }.onSuccess { files ->
            _uiState.update {
                it.copy(
                    crashLogFiles = files,
                    sheet = AboutSheet.CrashLogs
                )
            }
        }
    }

    private fun readCrashFile(fileDoc: FileDoc) {
        execute {
            String(fileDoc.readBytes())
        }.onSuccess { content ->
            _uiState.update { it.copy(sheet = AboutSheet.Markdown(fileDoc.name, content)) }
        }.onError {
            _effects.tryEmit(AboutEffect.ShowToast(it.localizedMessage ?: ""))
        }
    }

    private fun clearCrashLogs() {
        execute {
            context.externalCacheDir
                ?.getFile("crash")
                ?.let { FileUtils.delete(it, false) }
            val backupPath = AppConfig.backupPath
            if (!backupPath.isNullOrEmpty()) {
                val uri = Uri.parse(backupPath)
                FileDoc.fromUri(uri, true)
                    .find("crash")
                    ?.delete()
            }
        }.onError {
            _effects.tryEmit(AboutEffect.ShowToast(it.localizedMessage ?: ""))
        }.onFinally {
            execute {
                loadCrashLogFiles()
            }.onSuccess { files ->
                _uiState.update { it.copy(crashLogFiles = files) }
            }
        }
    }

    private fun loadCrashLogFiles(): List<FileDoc> {
        val list = arrayListOf<FileDoc>()
        context.externalCacheDir
            ?.getFile("crash")
            ?.listFiles(FileFilter { it.isFile })
            ?.forEach { list.add(FileDoc.fromFile(it)) }
        val backupPath = AppConfig.backupPath
        if (!backupPath.isNullOrEmpty()) {
            val uri = Uri.parse(backupPath)
            FileDoc.fromUri(uri, true)
                .find("crash")
                ?.list { !it.isDir }
                ?.let { list.addAll(it) }
        }
        return list.sortedByDescending { it.name }.distinctBy { it.name }
    }

    private fun saveLog() {
        execute {
            val backupPath = AppConfig.backupPath ?: run {
                _effects.tryEmit(AboutEffect.ShowToast(context.getString(R.string.about_backup_dir_not_set)))
                return@execute
            }
            if (!AppConfig.recordLog) {
                _effects.tryEmit(AboutEffect.ShowToast(context.getString(R.string.about_log_recording_disabled)))
                delay(3000)
            }
            val doc = FileDoc.fromUri(backupPath.toUri(), true)
            copyLogs(doc)
            copyHeapDump(doc)
            _effects.tryEmit(AboutEffect.ShowToast(context.getString(R.string.about_saved_to_backup_dir)))
        }.onError {
            AppLog.put("保存日志出错\n${it.localizedMessage}", it, true)
        }
    }

    private fun createHeapDump() {
        execute {
            val backupPath = AppConfig.backupPath ?: run {
                _effects.tryEmit(AboutEffect.ShowToast(context.getString(R.string.about_backup_dir_not_set)))
                return@execute
            }
            if (!AppConfig.recordHeapDump) {
                _effects.tryEmit(AboutEffect.ShowToast(context.getString(R.string.about_heap_dump_recording_disabled)))
                delay(3000)
            }
            _effects.tryEmit(AboutEffect.ShowToast(context.getString(R.string.about_heap_dump_creating)))
            System.gc()
            CrashHandler.doHeapDump(true)
            val doc = FileDoc.fromUri(backupPath.toUri(), true)
            if (!copyHeapDump(doc)) {
                _effects.tryEmit(AboutEffect.ShowToast(context.getString(R.string.about_heap_dump_not_found)))
            } else {
                _effects.tryEmit(AboutEffect.ShowToast(context.getString(R.string.about_saved_to_backup_dir)))
            }
        }.onError {
            AppLog.put("保存堆转储失败\n${it.localizedMessage}", it)
        }
    }

    private fun copyLogs(doc: FileDoc) {
        val cacheDir = context.externalCache
        val logFiles = File(cacheDir, "logs")
        val crashFiles = File(cacheDir, "crash")
        val logcatFile = File(cacheDir, "logcat.txt")
        dumpLogcat(logcatFile)
        val zipFile = File(cacheDir, "logs.zip")
        ZipUtils.zipFiles(arrayListOf(logFiles, crashFiles, logcatFile), zipFile)
        doc.find("logs.zip")?.delete()
        zipFile.inputStream().use { input ->
            doc.createFileIfNotExist("logs.zip").openOutputStream().getOrNull()
                ?.use { input.copyTo(it) }
        }
        zipFile.delete()
    }

    private fun copyHeapDump(doc: FileDoc): Boolean {
        val heapFile = FileDoc.fromFile(File(context.externalCache, "heapDump")).list()
            ?.firstOrNull() ?: return false
        doc.find("heapDump")?.delete()
        val heapDumpDoc = doc.createFolderIfNotExist("heapDump")
        heapFile.openInputStream().getOrNull()?.use { input ->
            heapDumpDoc.createFileIfNotExist(heapFile.name).openOutputStream().getOrNull()
                ?.use { input.copyTo(it) }
        }
        return true
    }

    private fun dumpLogcat(file: File) {
        try {
            val process = Runtime.getRuntime().exec("logcat -d")
            file.outputStream().use { process.inputStream.copyTo(it) }
        } catch (e: Exception) {
            AppLog.put("保存Logcat失败\n$e", e)
        }
    }
}

