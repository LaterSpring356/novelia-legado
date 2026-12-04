package io.novelia.app.data.novelia.api

import android.content.res.Resources
import androidx.annotation.StringRes
import io.novelia.app.R
import io.novelia.app.base.AppContextWrapper
import kotlinx.serialization.SerializationException
import splitties.init.appCtx
import java.io.EOFException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.ProtocolException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * 将异常转换为符合当前应用语言的用户提示。
 *
 * 中文服务端文案仅在中文界面原样透出；其余按异常类型或常见网络错误归类为本地化文案；
 * 无法识别时使用 [fallbackRes]。
 */
fun Throwable.toUserMessage(
    @StringRes fallbackRes: Int = R.string.novelia_error_operation_failed,
): String {
    val resources = localizedErrorResources()
    return toUserMessage(
        resources = resources,
        fallback = resources.text(
            id = fallbackRes,
            fallback = DEFAULT_OPERATION_FAILED,
        ),
    )
}

fun Throwable.toUserMessage(fallback: String): String =
    toUserMessage(localizedErrorResources(), fallback)

internal fun Throwable.toUserMessage(resources: Resources?, fallback: String): String {
    var current: Throwable? = this
    while (current != null) {
        val text = current.message.orEmpty().trim()
        if (text.isNotEmpty() && text.containsChinese() &&
            (resources == null || resources.isChineseLocale())
        ) {
            return text
        }
        mappedByType(current, resources)?.let { return it }
        mappedByKeyword(text, resources)?.let { return it }
        current = current.cause
    }
    return fallback
}

private fun mappedByType(error: Throwable, resources: Resources?): String? = when (error) {
    // 403 由 NoveliaHttpClient 单独抛出：账号受限/无权限，与 401 登录失效严格分流。
    is NoveliaForbiddenException -> resources.text(
        R.string.novelia_error_account_restricted,
        DEFAULT_ACCOUNT_RESTRICTED,
    )
    is NoveliaHttpException -> when (error.statusCode) {
        401 -> resources.text(R.string.novelia_error_login_expired, DEFAULT_LOGIN_EXPIRED)
        403 -> resources.text(R.string.novelia_error_account_restricted, DEFAULT_ACCOUNT_RESTRICTED)
        404 -> resources.text(R.string.novelia_error_content_missing, DEFAULT_CONTENT_MISSING)
        429 -> resources.text(R.string.novelia_error_too_many_requests, DEFAULT_TOO_MANY_REQUESTS)
        in 500..599 -> resources.text(R.string.novelia_error_server_unavailable, DEFAULT_SERVER_UNAVAILABLE)
        else -> resources.text(
            id = R.string.novelia_error_http_status,
            argument = error.statusCode,
            fallback = DEFAULT_HTTP_STATUS.format(error.statusCode),
        )
    }
    is SocketTimeoutException -> resources.text(R.string.novelia_error_request_timeout, DEFAULT_TIMEOUT)
    is InterruptedIOException -> resources.text(R.string.novelia_error_request_timeout, DEFAULT_TIMEOUT)
    is UnknownHostException -> resources.text(R.string.novelia_error_unknown_host, DEFAULT_UNKNOWN_HOST)
    is NoRouteToHostException -> resources.text(R.string.novelia_error_no_route, DEFAULT_NO_ROUTE)
    is ConnectException -> resources.text(R.string.novelia_error_connect_failed, DEFAULT_CONNECT_FAILED)
    is SSLException -> resources.text(R.string.novelia_error_secure_connection, DEFAULT_SECURE_CONNECTION)
    is ProtocolException -> resources.text(R.string.novelia_error_protocol, DEFAULT_PROTOCOL)
    is EOFException -> resources.text(R.string.novelia_error_connection_interrupted, DEFAULT_INTERRUPTED)
    is SocketException -> mappedByKeyword(error.message.orEmpty(), resources)
        ?: resources.text(R.string.novelia_error_connection_lost, DEFAULT_CONNECTION_LOST)
    else -> null
}

private fun mappedByKeyword(raw: String, resources: Resources?): String? {
    if (raw.isBlank()) return null
    val text = raw.lowercase()
    return when {
        "connection reset" in text ||
            "connection_reset" in text ||
            "econnreset" in text -> resources.text(R.string.novelia_error_connection_reset, DEFAULT_RESET)
        "software caused connection abort" in text ||
            "connection abort" in text -> resources.text(
            R.string.novelia_error_connection_interrupted,
            DEFAULT_INTERRUPTED,
        )
        "broken pipe" in text -> resources.text(
            R.string.novelia_error_connection_interrupted,
            DEFAULT_INTERRUPTED,
        )
        "stream was reset" in text ||
            "stream reset" in text ||
            "http2_error" in text -> resources.text(R.string.novelia_error_connection_reset, DEFAULT_RESET)
        "unexpected end of stream" in text ||
            "end of stream" in text -> resources.text(
            R.string.novelia_error_connection_interrupted,
            DEFAULT_INTERRUPTED,
        )
        "failed to connect" in text ||
            "connection refused" in text -> resources.text(
            R.string.novelia_error_connection_refused,
            DEFAULT_CONNECTION_REFUSED,
        )
        "unable to resolve host" in text ||
            "unknown host" in text ||
            "no address associated" in text -> resources.text(
            R.string.novelia_error_unknown_host,
            DEFAULT_UNKNOWN_HOST,
        )
        "network is unreachable" in text ||
            "no route to host" in text -> resources.text(
            R.string.novelia_error_network_unreachable,
            DEFAULT_NETWORK_UNREACHABLE,
        )
        "ssl handshake" in text ||
            "certificate" in text ||
            "trust anchor" in text -> resources.text(
            R.string.novelia_error_secure_connection,
            DEFAULT_SECURE_CONNECTION,
        )
        "cleartext" in text -> resources.text(
            R.string.novelia_error_cleartext_not_allowed,
            DEFAULT_CLEARTEXT_NOT_ALLOWED,
        )
        "timeout" in text ||
            "timed out" in text -> resources.text(R.string.novelia_error_request_timeout, DEFAULT_TIMEOUT)
        else -> null
    }
}

private fun localizedErrorResources(): Resources? = runCatching {
    AppContextWrapper.wrap(appCtx).resources
}.getOrNull()

private fun Resources?.isChineseLocale(): Boolean =
    this?.configuration?.locales?.get(0)?.language == "zh"

private fun Resources?.text(@StringRes id: Int, fallback: String): String =
    this?.getString(id) ?: fallback

private fun Resources?.text(@StringRes id: Int, argument: Int, fallback: String): String =
    this?.getString(id, argument) ?: fallback

private fun String.containsChinese(): Boolean =
    any { it in '\u4e00'..'\u9fff' }

private const val DEFAULT_OPERATION_FAILED = "Operation failed. Please try again."
private const val DEFAULT_ACCOUNT_RESTRICTED =
    "Your account is restricted. Posting and comments are unavailable."
private const val DEFAULT_LOGIN_EXPIRED = "Your session has expired. Please sign in again."
private const val DEFAULT_CONTENT_MISSING = "This content does not exist or has been removed."
private const val DEFAULT_TOO_MANY_REQUESTS = "Too many requests. Please try again later."
private const val DEFAULT_SERVER_UNAVAILABLE = "The server is unavailable. Please try again later."
private const val DEFAULT_HTTP_STATUS = "Request failed (HTTP %d)"
private const val DEFAULT_TIMEOUT = "The request timed out. Check your connection and try again."
private const val DEFAULT_UNKNOWN_HOST = "Network connection failed. Check your network settings."
private const val DEFAULT_NO_ROUTE = "Cannot reach the server. Check your connection and try again."
private const val DEFAULT_CONNECT_FAILED = "Cannot connect to the server. Please try again later."
private const val DEFAULT_SECURE_CONNECTION = "Secure connection failed. Please try again later."
private const val DEFAULT_PROTOCOL = "Network protocol error. Please try again later."
private const val DEFAULT_INTERRUPTED = "The connection was interrupted. Please try again later."
private const val DEFAULT_RESET = "The connection was reset. Please try again later."
private const val DEFAULT_CONNECTION_REFUSED = "The server refused the connection. Please try again later."
private const val DEFAULT_NETWORK_UNREACHABLE =
    "The network is unreachable. Check your connection and try again."
private const val DEFAULT_CLEARTEXT_NOT_ALLOWED = "Cleartext connections are not allowed on this network."
private const val DEFAULT_CONNECTION_LOST = "The connection was lost. Check your connection and try again."
