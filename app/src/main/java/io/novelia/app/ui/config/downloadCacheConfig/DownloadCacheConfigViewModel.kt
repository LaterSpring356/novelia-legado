package io.novelia.app.ui.config.downloadCacheConfig

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.ImageLoader
import coil.annotation.ExperimentalCoilApi
import com.bumptech.glide.Glide
import io.novelia.app.R
import io.novelia.app.constant.AppLog
import io.novelia.app.domain.usecase.ClearBookCacheUseCase
import io.novelia.app.domain.usecase.ClearUnfavoritedWenkuUseCase
import io.novelia.app.domain.usecase.ShrinkDatabaseUseCase
import io.novelia.app.help.CacheManager
import io.novelia.app.help.config.AppConfig
import io.novelia.app.help.coil.CoverFetcher
import io.novelia.app.help.coil.CoverInterceptor
import io.novelia.app.help.http.HttpCacheType
import io.novelia.app.help.http.clearHttpCache
import io.novelia.app.help.http.getHttpCacheSize
import io.novelia.app.model.ImageProvider
import io.novelia.app.model.localBook.EpubFile
import io.novelia.app.model.localBook.MobiFile
import io.novelia.app.model.localBook.TextFile
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoilApi::class)
class DownloadCacheConfigViewModel(
    private val clearBookCacheUseCase: ClearBookCacheUseCase,
    private val clearUnfavoritedWenkuUseCase: ClearUnfavoritedWenkuUseCase,
    private val shrinkDatabaseUseCase: ShrinkDatabaseUseCase,
    private val coilImageLoader: ImageLoader,
) : ViewModel() {

    var coverCacheSize by mutableDoubleStateOf(0.0)

    init {
        loadCacheSizes()
    }

    fun loadCacheSizes() {
        viewModelScope.launch(Dispatchers.IO) {
            coverCacheSize = currentCoverCacheBytes() / (1024.0 * 1024.0)
        }
    }

    fun clearCoverCache(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                coilImageLoader.memoryCache?.clear()
                coilImageLoader.diskCache?.clear()
            }.onFailure { AppLog.put("Clear Coil cover cache failed", it) }
            runCatching { clearHttpCache(HttpCacheType.COVER) }
                .onFailure { AppLog.put("Clear OkHttp cover cache failed", it) }
            CoverFetcher.clearFailCache()
            CoverInterceptor.clearResolvedUrlCache()
            runCatching { Glide.get(context.applicationContext).clearDiskCache() }
                .onFailure { AppLog.put("Clear Glide cover cache failed", it) }
            withContext(Dispatchers.Main) {
                runCatching { Glide.get(context.applicationContext).clearMemory() }
                    .onFailure { AppLog.put("Clear Glide memory cache failed", it) }
            }
            coverCacheSize = currentCoverCacheBytes() / (1024.0 * 1024.0)
        }
    }

    private fun currentCoverCacheBytes(): Long =
        getHttpCacheSize(HttpCacheType.COVER) + (coilImageLoader.diskCache?.size ?: 0L)

    fun clearBookCache(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                ImageProvider.clear()
                EpubFile.clear()
                TextFile.clear()
                MobiFile.clear()
                clearBookCacheUseCase.executeAll()
            }.onSuccess {
                context.toastOnUi(R.string.clear_cache_success)
            }.onFailure {
                AppLog.put("Clear book cache failed", it)
                context.toastOnUi(R.string.error)
            }
        }
    }

    fun clearUnfavoritedWenku(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                clearUnfavoritedWenkuUseCase.execute()
            }.onSuccess { result ->
                if (result.isEmpty) {
                    context.toastOnUi(R.string.clear_unfavorited_wenku_none)
                } else {
                    context.toastOnUi(
                        context.getString(
                            R.string.clear_unfavorited_wenku_success,
                            result.parentCount,
                            result.volumeCount,
                        )
                    )
                }
            }.onFailure {
                AppLog.put("Clear unfavorited Wenku failed", it)
                context.toastOnUi(R.string.error)
            }
        }
    }

    /** 清空书源 KV 缓存（caches 表 + 内存 LRU）：书源变量、登录信息等，清后需重新登录书源 */
    fun clearSourceCache(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            CacheManager.clearAll()
            context.toastOnUi(R.string.clear_cache_success)
        }
    }

    fun shrinkDatabase() {
        viewModelScope.launch(Dispatchers.IO) {
            shrinkDatabaseUseCase.execute()
        }
    }

    fun updateBitmapCacheSize(size: Int) {
        AppConfig.bitmapCacheSize = size
        ImageProvider.bitmapLruCache.resize(ImageProvider.cacheSize)
    }

    fun saveUserAgent(input: String) {
        DownloadCacheConfig.userAgent = input
    }
}

