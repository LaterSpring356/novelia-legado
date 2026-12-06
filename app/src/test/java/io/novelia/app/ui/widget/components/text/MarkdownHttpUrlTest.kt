package io.novelia.app.ui.widget.components.text

import io.novelia.app.utils.isPublicHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownHttpUrlTest {

    @Test
    fun `accepts public http and https hosts`() {
        assertTrue(isPublicHttpUrl("https://p.sda1.dev/34/abc/image.png"))
        assertTrue(isPublicHttpUrl("http://cdn.example.com/a.webp"))
        assertTrue(isPublicHttpUrl("https://n.novelia.cc/uploads/a.png"))
    }

    @Test
    fun `rejects localhost loopback private and reserved addresses`() {
        assertFalse(isPublicHttpUrl("http://localhost/a.png"))
        assertFalse(isPublicHttpUrl("https://127.0.0.1/a.png"))
        assertFalse(isPublicHttpUrl("http://192.168.1.2/a.png"))
        assertFalse(isPublicHttpUrl("http://10.0.0.8/a.png"))
        assertFalse(isPublicHttpUrl("http://172.16.0.1/a.png"))
        assertFalse(isPublicHttpUrl("http://169.254.1.1/a.png"))
        assertFalse(isPublicHttpUrl("http://0.0.0.0/a.png"))
        assertFalse(isPublicHttpUrl("http://[::1]/a.png"))
        assertFalse(isPublicHttpUrl("javascript:alert(1)"))
        assertFalse(isPublicHttpUrl("file:///tmp/a.png"))
        assertFalse(isPublicHttpUrl(""))
    }

    @Test
    fun `sanitize strips titles and angle brackets`() {
        assertEquals(
            "https://p.sda1.dev/a.png",
            sanitizeMarkdownImageUrl("""https://p.sda1.dev/a.png "cover""""),
        )
        assertEquals(
            "https://p.sda1.dev/a.png",
            sanitizeMarkdownImageUrl("<https://p.sda1.dev/a.png>"),
        )
        assertNull(sanitizeMarkdownImageUrl("http://127.0.0.1/secret.png"))
    }
}
