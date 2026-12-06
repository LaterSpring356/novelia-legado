package io.novelia.app.help.coil

import coil.intercept.Interceptor
import coil.request.ImageResult
import io.novelia.app.model.analyzeRule.AnalyzeUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CoverInterceptor : Interceptor {

    companion object {
        private const val RESOLVED_URL_CACHE_MAX_SIZE = 100

        /** LRU cache: URL -> resolved URL and explicit request headers. */
        private val resolvedUrlCache = object : LinkedHashMap<String, Pair<String, Map<String, String>>>(
            16, 0.75f, true
        ) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<String, Pair<String, Map<String, String>>>?
            ): Boolean {
                return size > RESOLVED_URL_CACHE_MAX_SIZE
            }
        }

        fun clearResolvedUrlCache() {
            synchronized(resolvedUrlCache) {
                resolvedUrlCache.clear()
            }
        }

        /** Absolute http(s) or protocol-relative URL — safe to load without AnalyzeUrl. */
        private fun isAbsoluteHttpUrl(url: String): Boolean {
            val t = url.trim()
            return t.startsWith("https://", ignoreCase = true)
                || t.startsWith("http://", ignoreCase = true)
                || t.startsWith("//")
        }

    }

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        val data = request.data

        if (data is String && data.isNotBlank()) {
            if (isAbsoluteHttpUrl(data)) return chain.proceed(request)

            val cacheKey = data
            val cached = synchronized(resolvedUrlCache) {
                resolvedUrlCache[cacheKey]
            }

            val (finalUrl, headers) = cached ?: withContext(Dispatchers.IO) {
                AnalyzeUrl(data).getUrlAndHeaders()
            }.also { result ->
                synchronized(resolvedUrlCache) {
                    resolvedUrlCache[cacheKey] = result
                }
            }

            val newRequest = request.newBuilder()
                .data(finalUrl)
                .apply {
                    headers.forEach { (key, value) ->
                        addHeader(key, value)
                    }
                }
                .build()

            return chain.proceed(newRequest)
        }
        return chain.proceed(request)
    }
}
