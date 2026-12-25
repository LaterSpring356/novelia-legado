package io.novelia.app.data.novelia.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import io.novelia.performance.PreloadEventSink
import java.io.IOException
import java.io.InputStream

class NoveliaHttpException(
    val statusCode: Int,
    message: String,
) : IOException(message)

/**
 * 403：账号受限 / 权限不足（role < member）。
 * 与 401 严格分流 —— 不可当作登录失效，不刷新、不清会话。
 */
class NoveliaForbiddenException(message: String) : IOException(message)

data class NoveliaHttpResponse(
    val body: String,
    val cookies: Map<String, String>,
)

fun interface AuthTokenProvider {
    suspend fun accessToken(): String?
}

fun interface UnauthorizedHandler {
    suspend fun onUnauthorized(failedAccessToken: String): String?
}

class NoveliaHttpClient(
    private val baseUrl: String,
    /** Origin/Referer 随请求发送；forum 流量需用 forum 域（默认阅读站）。 */
    private val siteOrigin: String = "https://n.novelia.cc",
    private val okHttpClient: OkHttpClient = OkHttpClient(),
    private val tokenProvider: AuthTokenProvider = AuthTokenProvider { null },
    private val unauthorizedHandler: UnauthorizedHandler? = null,
) {

    private val siteReferer: String = siteOrigin.trimEnd('/') + "/"
    private val siteOriginHeader: String = siteOrigin.trimEnd('/')

    suspend fun getText(
        path: String,
        query: Map<String, String> = emptyMap(),
        allowAnonymousFallback: Boolean = false,
        retryTransient: Boolean = false,
    ): String {
        val started = System.nanoTime()
        return try {
            var retryCount = 0
            while (true) {
                try {
                    return execute(
                        method = "GET",
                        pathSegments = staticPathSegments(path),
                        query = query,
                        trailingSlash = path.endsWith('/'),
                        allowAnonymousFallback = allowAnonymousFallback,
                    )
                } catch (error: NoveliaHttpException) {
                    if (!retryTransient || error.statusCode != 429 || retryCount >= 2) {
                        throw error
                    }
                    delay(if (retryCount == 0) 700L else 1_800L)
                    retryCount++
                }
            }
            error("unreachable")
        } finally {
            val elapsedMs = (System.nanoTime() - started) / 1_000_000.0
            PreloadEventSink.emit(
                "network.http path=/${staticPathSegments(path).joinToString("/")} " +
                    "duration=${"%.1f".format(elapsedMs)}ms",
            )
        }
    }

    suspend fun postText(
        path: String,
        query: Map<String, String> = emptyMap(),
        body: String = "{}",
    ): String = execute("POST", staticPathSegments(path), query, body)

    suspend fun postTextResponse(
        path: String,
        query: Map<String, String> = emptyMap(),
        body: String = "{}",
    ): NoveliaHttpResponse = executeResponse("POST", staticPathSegments(path), query, body)

    /**
     * Cookie-session POST used by the official auth portal after browser login.
     * [body] null sends an empty body (matches website ky client).
     */
    suspend fun postTextWithCookie(
        path: String,
        cookie: String,
        query: Map<String, String> = emptyMap(),
        body: String? = null,
    ): NoveliaHttpResponse = withContext(Dispatchers.IO) {
        val base = baseUrl.toHttpUrl()
        val builder = base.newBuilder()
        staticPathSegments(path).filter { it.isNotBlank() }.forEach(builder::addPathSegment)
        query.forEach { (key, value) -> builder.addQueryParameter(key, value) }
        val requestBody = body?.toByteArray(Charsets.UTF_8)
            ?.toRequestBody("application/json".toMediaType())
        val requestBuilder = Request.Builder()
            .url(builder.build())
            .header("Accept", "*/*")
            .header("Cookie", cookie)
        if (requestBody != null) {
            requestBuilder.method("POST", requestBody)
        } else {
            // Empty body matches website ky client for cookie refresh.
            requestBuilder.method(
                "POST",
                ByteArray(0).toRequestBody("application/octet-stream".toMediaType()),
            )
        }
        executeOnce(requestBuilder.build()).requireSuccessResponse()
    }

    suspend fun putText(path: String, body: String = "{}"): String =
        execute("PUT", staticPathSegments(path), emptyMap(), body)

    suspend fun patchText(path: String, body: String = "{}"): String =
        execute("PATCH", staticPathSegments(path), emptyMap(), body)

    suspend fun deleteText(path: String): String =
        execute("DELETE", staticPathSegments(path), emptyMap())

    /**
     * Download binary file from a full URL (not path-based, because EPUB files
     * are served from FilesBaseUrl, not baseUrl). EPUB endpoint needs no auth.
     */
    suspend fun getFile(fullUrl: String): InputStream = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(fullUrl)
            .header("Accept", "*/*")
            .header("Referer", siteReferer)
            .header("Origin", siteOriginHeader)
            .get()
            .build()
        val response = okHttpClient.newCall(request).execute()
        if (response.code !in 200..299) {
            val body = response.body?.string().orEmpty()
            response.close()
            throw NoveliaHttpException(response.code, body)
        }
        response.body?.byteStream()
            ?: run {
                response.close()
                throw IOException("响应体为空")
            }
    }

    /**
     * Authenticated binary GET under [baseUrl].
     * Used for wenku assembled file API which 302-redirects to files-temp;
     * OkHttp follows redirects (Authorization is dropped across hosts, which is fine).
     *
     * [query] supports repeated keys (e.g. multiple `translations`).
     * Caller must close the returned stream.
     */
    suspend fun getAuthFile(
        path: String,
        query: List<Pair<String, String>> = emptyList(),
    ): InputStream = withContext(Dispatchers.IO) {
        val base = baseUrl.toHttpUrl()
        val builder = base.newBuilder()
        staticPathSegments(path).filter { it.isNotBlank() }.forEach(builder::addPathSegment)
        query.forEach { (key, value) -> builder.addQueryParameter(key, value) }
        val url = builder.build().toString()
        val accessToken = tokenProvider.accessToken()?.takeIf { it.isNotBlank() }

        fun call(token: String?): okhttp3.Response {
            val requestBuilder = Request.Builder()
                .url(url)
                .header("Accept", "*/*")
                .header("Referer", siteReferer)
                .header("Origin", siteOriginHeader)
                .get()
            token?.let { requestBuilder.header("Authorization", "Bearer $it") }
            return okHttpClient.newCall(requestBuilder.build()).execute()
        }

        var response = call(accessToken)
        if (response.code == 401 && accessToken != null && unauthorizedHandler != null) {
            response.close()
            val refreshed = unauthorizedHandler.onUnauthorized(accessToken)
                ?.takeIf { it.isNotBlank() }
            response = call(refreshed)
        }
        if (response.code !in 200..299) {
            val body = response.body?.string().orEmpty()
            response.close()
            throw NoveliaHttpException(response.code, body)
        }
        response.body?.byteStream()
            ?: run {
                response.close()
                throw IOException("响应体为空")
            }
    }

    private suspend fun execute(
        method: String,
        pathSegments: List<String>,
        query: Map<String, String>,
        body: String? = null,
        trailingSlash: Boolean = false,
        allowAnonymousFallback: Boolean = false,
    ): String = executeResponse(
        method,
        pathSegments,
        query,
        body,
        trailingSlash,
        allowAnonymousFallback,
    ).body

    private suspend fun executeResponse(
        method: String,
        pathSegments: List<String>,
        query: Map<String, String>,
        body: String? = null,
        trailingSlash: Boolean = false,
        allowAnonymousFallback: Boolean = false,
    ): NoveliaHttpResponse = withContext(Dispatchers.IO) {
        val base = baseUrl.toHttpUrl()
        val builder = base.newBuilder()
        pathSegments.filter { it.isNotBlank() }.forEach(builder::addPathSegment)
        if (trailingSlash) builder.addPathSegment("")
        query.forEach { (key, value) -> builder.addQueryParameter(key, value) }
        val requestBody = body?.toByteArray(Charsets.UTF_8)
            ?.toRequestBody("application/json".toMediaType())
        val url = builder.build()
        val accessToken = tokenProvider.accessToken()?.takeIf { it.isNotBlank() }
        val firstResponse = executeOnce(
            buildRequest(url.toString(), method, requestBody, accessToken),
        )
        // 服务端仅对已登录详情请求增加访问量；该非必要写入失败时，公开接口应退回匿名读取。
        if (firstResponse.statusCode == 429 && accessToken != null && allowAnonymousFallback) {
            return@withContext executeOnce(
                buildRequest(url.toString(), method, requestBody, accessToken = null),
            ).requireSuccessResponse()
        }
        // 上游可能 401，也可能 4xx +「Token不合法或者过期」文案
        if (accessToken == null || !firstResponse.looksLikeExpiredToken()) {
            return@withContext firstResponse.requireSuccessResponse()
        }
        val refreshedToken = unauthorizedHandler?.onUnauthorized(accessToken)
            ?.takeIf { it.isNotBlank() }
        if (refreshedToken != null) {
            val retryResponse = executeOnce(
                buildRequest(url.toString(), method, requestBody, refreshedToken),
            )
            if (!retryResponse.looksLikeExpiredToken() || !allowAnonymousFallback) {
                return@withContext retryResponse.requireSuccessResponse()
            }
        }
        if (allowAnonymousFallback) {
            return@withContext executeOnce(
                buildRequest(url.toString(), method, requestBody, accessToken = null),
            ).requireSuccessResponse()
        }
        return@withContext firstResponse.requireSuccessResponse()
    }

    private fun buildRequest(
        url: String,
        method: String,
        requestBody: okhttp3.RequestBody?,
        accessToken: String?,
    ): Request {
        val requestBuilder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Referer", siteReferer)
            .header("Origin", siteOriginHeader)
        if (requestBody != null) {
            requestBuilder.method(method, requestBody)
        } else {
            requestBuilder.method(method, null)
        }
        accessToken?.let { requestBuilder.header("Authorization", "Bearer $it") }
        return requestBuilder.build()
    }

    private fun executeOnce(request: Request): RawResponse {
        okHttpClient.newCall(request).execute().use { response ->
            val body = response.body?.string() ?: ""
            return RawResponse(
                statusCode = response.code,
                body = body,
                cookies = response.headers("Set-Cookie")
                    .mapNotNull(::parseSetCookie)
                    .toMap(),
            )
        }
    }

    private fun RawResponse.requireSuccess(): String {
        if (statusCode !in 200..299) {
            val detail = body.trim().ifBlank { "HTTP $statusCode" }
            // 403 是权限问题，不是登录态问题：绝不能落进 401 刷新链。
            if (statusCode == 403) throw NoveliaForbiddenException(detail)
            throw NoveliaHttpException(statusCode, detail)
        }
        return body
    }

    private fun RawResponse.requireSuccessResponse(): NoveliaHttpResponse {
        requireSuccess()
        return NoveliaHttpResponse(body = body, cookies = cookies)
    }

    private fun RawResponse.looksLikeExpiredToken(): Boolean {
        if (statusCode == 401) return true
        if (statusCode == 403) return false
        if (statusCode !in 400..499) return false
        val text = body
        return text.contains("Token不合法") ||
            text.contains("token", ignoreCase = true) &&
            (
                text.contains("过期") ||
                    text.contains("非法") ||
                    text.contains("invalid", ignoreCase = true) ||
                    text.contains("expired", ignoreCase = true)
                )
    }

    private data class RawResponse(
        val statusCode: Int,
        val body: String,
        val cookies: Map<String, String>,
    )

    private fun parseSetCookie(header: String): Pair<String, String>? {
        val pair = header.substringBefore(';').trim()
        val separator = pair.indexOf('=')
        if (separator <= 0) return null
        return pair.substring(0, separator) to pair.substring(separator + 1)
    }

    private fun staticPathSegments(path: String): List<String> =
        path.split('/').filter { it.isNotBlank() }
}

