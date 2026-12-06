// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.help.http

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URI
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppProxyRuntimeTest {
    @Test
    fun globalProxyIsAppliedToBothHttpClients() {
        val previous = AppProxySettings.current()
        try {
            AppProxySettings.update(
                AppProxyConfig(
                    enabled = true,
                    type = AppProxyType.Http,
                    host = "127.0.0.1",
                    port = 18080,
                )
            )
            val uri = URI("https://example.com")

            listOf(okHttpClient, noveliaOkHttpClient).forEach { client ->
                val proxy = client.proxySelector.select(uri).single()
                val address = proxy.address() as InetSocketAddress
                assertEquals(Proxy.Type.HTTP, proxy.type())
                assertEquals("127.0.0.1", address.hostString)
                assertEquals(18080, address.port)
            }
        } finally {
            AppProxySettings.update(previous)
        }
    }
}
