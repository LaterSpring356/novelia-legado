package io.novelia.app.ui.book.readaloud.cache

import io.novelia.app.R
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import io.novelia.app.constant.AppLog
import io.novelia.app.utils.FileUtils
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import splitties.init.appCtx
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 朗读缓存管理（上游 b6b1551227..readaloud/cache 行为移植）。
 *
 * 与上游差异（fork wins ties，plans/compose-gap-port-plan-2026-09-19.md R1a）：
 * - 本分支 HttpReadAloudService 的缓存文件名为 MD5（url-|-语速-|-内容），
 *   不存在上游的 tts_cache_index.json 文字索引，故文件列表无"分片文字"摘要，
 *   详情展示哈希名/大小/时间；删除与清空保留（清空的落盘语义与
 *   TTSCacheUtils.clearTtsCache 一致：httpTTS 目录 + httpTTS_cache ExoPlayer 缓存）。
 */
class TtsCacheViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(TtsCacheUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<TtsCacheEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    private val ttsCacheDir: File?
        get() {
            val baseDir = appCtx.externalCacheDir ?: appCtx.cacheDir
            return File(baseDir, "httpTTS").takeIf { it.exists() }
        }

    init {
        loadCache()
        loadLogs()
    }

    fun onIntent(intent: TtsCacheIntent) {
        when (intent) {
            TtsCacheIntent.LoadCache -> loadCache()
            TtsCacheIntent.LoadLogs -> loadLogs()
            is TtsCacheIntent.SelectTab ->
                _uiState.update { it.copy(selectedTab = intent.tab) }
            is TtsCacheIntent.ShowDeleteFileDialog ->
                _uiState.update { it.copy(activeDialog = TtsCacheDialog.DeleteFile(intent.name)) }
            is TtsCacheIntent.DeleteFile -> {
                _uiState.update { it.copy(activeDialog = null) }
                deleteFile(intent.name)
            }
            TtsCacheIntent.ClearAll -> clearAll()
            TtsCacheIntent.ShowClearAllDialog ->
                _uiState.update { it.copy(activeDialog = TtsCacheDialog.ClearAll) }
            TtsCacheIntent.DismissDialog ->
                _uiState.update { it.copy(activeDialog = null) }
            is TtsCacheIntent.ShowFileDetail -> _uiState.update {
                it.copy(
                    detailTitle = intent.name,
                    detailContent = buildString {
            append(appCtx.getString(R.string.ui_tts_file_size, formatSize(intent.sizeBytes)))
            append("\n")
            append(
                appCtx.getString(
                    R.string.ui_tts_cache_time,
                    detailDateFormat.format(Date(intent.lastModified)),
                )
            )
            append("\n")
            append(appCtx.getString(R.string.ui_tts_file_name, "${intent.name}.mp3"))
                    },
                    showDetail = true,
                )
            }
            is TtsCacheIntent.ShowLogDetail -> _uiState.update {
                it.copy(
                    detailTitle = detailTimeFormat.format(Date(intent.timestamp)),
                    detailContent = intent.fullContent,
                    showDetail = true,
                )
            }
            TtsCacheIntent.DismissDetail -> _uiState.update { it.copy(showDetail = false) }
        }
    }

    private fun loadCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val dir = ttsCacheDir
            if (dir == null) {
                _uiState.update {
                    it.copy(loading = false, files = persistentListOf(), totalSizeBytes = 0)
                }
                return@launch
            }
            val files = dir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".mp3") }
                ?.sortedByDescending { it.lastModified() }
                ?.map { file ->
                    TtsCacheFileUi(
                        name = file.nameWithoutExtension,
                        sizeBytes = file.length(),
                        lastModified = file.lastModified(),
                    )
                } ?: emptyList()
            _uiState.update {
                it.copy(
                    loading = false,
                    files = files.toImmutableList(),
                    totalSizeBytes = files.sumOf { f -> f.sizeBytes },
                )
            }
        }
    }

    private fun loadLogs() {
        viewModelScope.launch(Dispatchers.Default) {
            val ttsKeywords =
                listOf("TTS", "预合成", "预下载", "朗读", "听书", "httpTTS", "朗读下载")
            val logs = AppLog.logs
                .filter { (_, message, _) ->
                    ttsKeywords.any { keyword -> message.contains(keyword, ignoreCase = true) }
                }
                .map { (timestamp, message, throwable) ->
                    TtsLogEntryUi(
                        timestamp = timestamp,
                        message = message,
                        hasError = throwable != null,
                        fullContent = if (throwable != null) {
                            "$message\n${throwable.stackTraceToString()}"
                        } else {
                            message
                        },
                    )
                }
            _uiState.update {
                it.copy(logs = logs.toImmutableList())
            }
        }
    }

    private fun deleteFile(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val dir = ttsCacheDir ?: return@launch
            val file = File(dir, "$name.mp3")
            val fileDeleted = file.exists() && file.delete()
            // 同一段音频在预下载链路还会经 SimpleCache(httpTTS_cache) 落一份；
            // 单文件删除必须同步移除同 key 资源，否则界面显示已删但磁盘只释放一半。
            val baseDir = appCtx.externalCacheDir ?: appCtx.cacheDir
            val simpleRemoved = runCatching<Boolean> {
                val cache = SimpleCache(File(baseDir, "httpTTS_cache"), NoOpCacheEvictor())
                try {
                    cache.removeResource(name)
                    true
                } finally {
                    cache.release()
                }
            }.getOrDefault(false)
            if (fileDeleted || simpleRemoved) {
                _effects.tryEmit(TtsCacheEffect.ShowToast(R.string.ui_msg_deleted))
                loadCache()
            } else {
                _effects.tryEmit(TtsCacheEffect.ShowToast(R.string.error))
            }
        }
    }

    private fun clearAll() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(activeDialog = null) }
            // 与既有 TTSCacheUtils.clearTtsCache 同语义：音频目录 + ExoPlayer SimpleCache
            val baseDir = appCtx.externalCacheDir ?: appCtx.cacheDir
            FileUtils.delete(baseDir.absolutePath + File.separator + "httpTTS")
            FileUtils.delete(baseDir.absolutePath + File.separator + "httpTTS_cache")
            _effects.tryEmit(TtsCacheEffect.ShowToast(R.string.clear_cache_success))
            loadCache()
        }
    }

    companion object {
        private val detailDateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        private val detailTimeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

        fun formatSize(bytes: Long): String {
            return when {
                bytes < 1024 -> "$bytes B"
                bytes < 1024 * 1024 -> "${bytes / 1024} KB"
                else -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
            }
        }
    }
}
