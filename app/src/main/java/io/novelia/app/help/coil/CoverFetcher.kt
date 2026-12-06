package io.novelia.app.help.coil

import android.net.Uri
import android.util.Base64
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.network.HttpException
import coil.request.Options
import io.novelia.app.utils.isPublicHttpUrl
import io.novelia.app.utils.isWifiConnect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.Buffer
import splitties.init.appCtx
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class CoverFetcher(
    private val url: String,
    private val options: Options,
    private val callFactory: Call.Factory,
    private val loadOnlyWifi: Boolean,
) : Fetcher {

    companion object {
        /** Tag applied to cover requests so [cacheControlInterceptor] can identify them. */
        val COVER_REQUEST_TAG = Unit

        private const val FAIL_CACHE_TTL_MS = 5 * 60 * 1000L // 5 minutes

        /** URL -> failure timestamp. Prevents infinite retries for permanently broken URLs. */
        private val failCache = ConcurrentHashMap<String, Long>()

        fun isFailed(url: String): Boolean {
            val ts = failCache[url] ?: return false
            if (System.currentTimeMillis() - ts > FAIL_CACHE_TTL_MS) {
                failCache.remove(url)
                return false
            }
            return true
        }

        fun markFailed(url: String) {
            failCache[url] = System.currentTimeMillis()
        }

        fun clearFailCache() {
            failCache.clear()
        }

        /**
         * Lazy lists cancel in-flight Coil requests when items leave the viewport.
         * Those cancellations must not poison [failCache], or covers never load when
         * the item scrolls back into view.
         */
        /**
         * Forum / generic public images should use Coil's default streaming HTTP fetcher.
         * CoverFetcher handles data URIs and rejects private hosts.
         * Private hosts still go through CoverFetcher so [isPublicHttpUrl] can reject them.
         */
        internal fun shouldUseCoverFetcher(
            scheme: String?,
            url: String,
        ): Boolean {
            if (scheme == "data") return true
            if (scheme != "http" && scheme != "https") return false
            return !isPublicHttpUrl(url)
        }

        internal fun shouldCacheFailure(error: Throwable): Boolean {
            if (error is CancellationException) return false
            if (error is IOException) {
                val msg = error.message.orEmpty()
                if (msg.equals("Canceled", ignoreCase = true)) return false
                if (msg.contains("Canceled", ignoreCase = true)) return false
            }
            return true
        }
    }

    override suspend fun fetch(): FetchResult {

        if (!url.startsWith("data:", true) && !isPublicHttpUrl(url)) {
            throw IOException("Blocked non-public image URL")
        }

        if (url.startsWith("data:", true)) {
            val base64Data = url.substringAfter("base64,", "")
            if (base64Data.isEmpty()) {
                throw IOException("Invalid data URI")
            }
            val bytes = Base64.decode(base64Data, Base64.DEFAULT)
            return SourceResult(
                source = ImageSource(source = Buffer().write(bytes), context = options.context),
                mimeType = null,
                dataSource = DataSource.MEMORY
            )
        }

        if (loadOnlyWifi && !appCtx.isWifiConnect) {
            throw IOException("WiFi not available, loadOnlyWifi enabled")
        }

        if (isFailed(url)) {
            throw IOException("URL previously failed, skipping: $url")
        }

        // Try OkHttp HTTP cache: FORCE_CACHE serves from cache or returns 504 on miss
        val cacheRequest = Request.Builder()
            .url(url)
            .headers(options.headers)
            .cacheControl(CacheControl.FORCE_CACHE)
            .build()

        var fromCache = false
        val rawBytes = try {
            withContext(Dispatchers.IO) {
                val cacheResponse = callFactory.newCall(cacheRequest).execute()
                if (cacheResponse.isSuccessful) {
                    fromCache = true
                    cacheResponse.body.use { it.bytes() }
                } else {
                    cacheResponse.close()
                    // Cache miss, fetch from network
                    val networkRequest = Request.Builder()
                        .url(url)
                        .headers(options.headers)
                        .tag(COVER_REQUEST_TAG)
                        .cacheControl(
                            CacheControl.Builder()
                                .maxAge(30, TimeUnit.DAYS)
                                .build()
                        )
                        .build()
                    val networkResponse = callFactory.newCall(networkRequest).execute()
                    val body = networkResponse.body
                    if (!networkResponse.isSuccessful) {
                        body.close()
                        throw HttpException(networkResponse)
                    }
                    body.use { it.bytes() }
                }
            }
        } catch (e: Exception) {
            if (shouldCacheFailure(e)) {
                markFailed(url)
            }
            throw e
        }

        return SourceResult(
            source = ImageSource(source = Buffer().write(rawBytes), context = options.context),
            mimeType = null,
            dataSource = if (fromCache) DataSource.DISK else DataSource.NETWORK
        )
    }

    class Factory(
        private val okHttpClient: OkHttpClient,
    ) : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            val scheme = data.scheme
            val url = data.toString()
            if (!shouldUseCoverFetcher(scheme, url)) return null

            val loadOnlyWifi = options.parameters.value("loadOnlyWifi") as? Boolean == true
            return CoverFetcher(url, options, okHttpClient, loadOnlyWifi)
        }
    }
}

