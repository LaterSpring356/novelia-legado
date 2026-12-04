// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.help.http

import io.novelia.app.constant.PreferKey
import io.novelia.app.ui.config.prefDelegate
import okhttp3.Credentials
import okhttp3.OkHttpClient
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI

enum class AppProxyType(val value: String) {
    Http("http"),
    Socks5("socks5"),
    ;

    companion object {
        fun fromValue(value: String): AppProxyType {
            return entries.firstOrNull { it.value == value } ?: Http
        }
    }
}

data class AppProxyConfig(
    val enabled: Boolean = false,
    val type: AppProxyType = AppProxyType.Http,
    val host: String = "",
    val port: Int = 0,
    val username: String = "",
    val password: String = "",
) {
    fun proxyOrNull(): Proxy? {
        if (!enabled || host.isBlank() || port !in 1..65535) return null
        val proxyType = when (type) {
            AppProxyType.Http -> Proxy.Type.HTTP
            AppProxyType.Socks5 -> Proxy.Type.SOCKS
        }
        return Proxy(
            proxyType,
            InetSocketAddress.createUnresolved(host.trim(), port),
        )
    }

    val requiresAuthentication: Boolean
        get() = type == AppProxyType.Http && username.isNotBlank() && password.isNotEmpty()

    val displayAddress: String
        get() = "${type.value}://${host.trim()}:$port"
}

object AppProxySettings {
    var enabled by prefDelegate(PreferKey.proxyEnabled, false)
    var type by prefDelegate(PreferKey.proxyType, AppProxyType.Http.value)
    var host by prefDelegate(PreferKey.proxyHost, "")
    var port by prefDelegate(PreferKey.proxyPort, 0)
    var username by prefDelegate(PreferKey.proxyUsername, "")
    var password by prefDelegate(PreferKey.proxyPassword, "")

    fun current(): AppProxyConfig {
        return AppProxyConfig(
            enabled = enabled,
            type = AppProxyType.fromValue(type),
            host = host,
            port = port,
            username = username,
            password = password,
        )
    }

    fun update(config: AppProxyConfig) {
        enabled = config.enabled
        type = config.type.value
        host = config.host.trim()
        port = config.port
        username = config.username
        password = config.password
    }
}

private object AppProxySelector : ProxySelector() {
    override fun select(uri: URI): List<Proxy> {
        return listOf(AppProxySettings.current().proxyOrNull() ?: Proxy.NO_PROXY)
    }

    override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: java.io.IOException?) = Unit
}

fun OkHttpClient.Builder.applyAppProxy(): OkHttpClient.Builder {
    proxySelector(AppProxySelector)
    proxyAuthenticator { _, response ->
        val config = AppProxySettings.current()
        if (!config.requiresAuthentication) {
            null
        } else {
            response.request.newBuilder()
                .header(
                    "Proxy-Authorization",
                    Credentials.basic(config.username, config.password),
                )
                .build()
        }
    }
    return this
}
