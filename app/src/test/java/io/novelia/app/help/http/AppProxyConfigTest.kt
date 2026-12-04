// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.help.http

import java.net.InetSocketAddress
import java.net.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppProxyConfigTest {
    @Test
    fun `http proxy uses an unresolved proxy address`() {
        val config = AppProxyConfig(
            enabled = true,
            type = AppProxyType.Http,
            host = "proxy.example.com",
            port = 7890,
            username = "reader",
            password = "secret",
        )

        val proxy = requireNotNull(config.proxyOrNull())
        val address = proxy.address() as InetSocketAddress
        assertEquals(Proxy.Type.HTTP, proxy.type())
        assertEquals("proxy.example.com", address.hostString)
        assertEquals(7890, address.port)
        assertTrue(address.isUnresolved)
        assertTrue(config.requiresAuthentication)
        assertEquals("http://proxy.example.com:7890", config.displayAddress)
    }

    @Test
    fun `socks5 proxy never uses http authentication`() {
        val config = AppProxyConfig(
            enabled = true,
            type = AppProxyType.Socks5,
            host = "127.0.0.1",
            port = 1080,
            username = "reader",
            password = "secret",
        )

        assertEquals(Proxy.Type.SOCKS, config.proxyOrNull()?.type())
        assertFalse(config.requiresAuthentication)
    }

    @Test
    fun `disabled and invalid proxies are ignored`() {
        assertNull(AppProxyConfig().proxyOrNull())
        assertNull(
            AppProxyConfig(
                enabled = true,
                host = "proxy.example.com",
                port = 70000,
            ).proxyOrNull()
        )
        assertNull(
            AppProxyConfig(
                enabled = true,
                host = "",
                port = 7890,
            ).proxyOrNull()
        )
    }
}
