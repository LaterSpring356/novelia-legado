package io.novelia.app.data.tagdict

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TagDictSourceUrlTest {

    @Test
    fun github_blob_becomes_raw() {
        val input = "https://github.com/auto-novel/auto-novel/blob/main/web/src/util/web/translate/tags.json"
        assertEquals(
            "https://raw.githubusercontent.com/auto-novel/auto-novel/main/web/src/util/web/translate/tags.json",
            TagDictSourceUrl.toDownloadUrl(input),
        )
    }

    @Test
    fun www_github_blob_becomes_raw() {
        val input = "https://www.github.com/owner/repo/blob/v1.0/dict.json"
        assertEquals(
            "https://raw.githubusercontent.com/owner/repo/v1.0/dict.json",
            TagDictSourceUrl.toDownloadUrl(input),
        )
    }

    @Test
    fun raw_url_stays_unchanged() {
        val input = "https://raw.githubusercontent.com/owner/repo/main/tags.json"
        assertEquals(input, TagDictSourceUrl.toDownloadUrl(input))
    }

    @Test
    fun rejects_blank_and_non_http() {
        assertThrows(IllegalArgumentException::class.java) {
            TagDictSourceUrl.requirePublicHttpUrl("")
        }
        assertThrows(IllegalArgumentException::class.java) {
            TagDictSourceUrl.requirePublicHttpUrl("ftp://example.com/a.json")
        }
        assertThrows(IllegalArgumentException::class.java) {
            TagDictSourceUrl.requirePublicHttpUrl("file:///tmp/a.json")
        }
    }

    @Test
    fun rejects_localhost_and_private_hosts() {
        assertThrows(IllegalArgumentException::class.java) {
            TagDictSourceUrl.requirePublicHttpUrl("http://localhost/tags.json")
        }
        assertThrows(IllegalArgumentException::class.java) {
            TagDictSourceUrl.requirePublicHttpUrl("http://127.0.0.1/tags.json")
        }
        assertThrows(IllegalArgumentException::class.java) {
            TagDictSourceUrl.requirePublicHttpUrl("http://192.168.1.8/tags.json")
        }
        assertThrows(IllegalArgumentException::class.java) {
            TagDictSourceUrl.requirePublicHttpUrl("http://10.0.0.2/tags.json")
        }
        assertThrows(IllegalArgumentException::class.java) {
            TagDictSourceUrl.requirePublicHttpUrl("http://172.16.0.1/tags.json")
        }
        assertThrows(IllegalArgumentException::class.java) {
            TagDictSourceUrl.requirePublicHttpUrl("http://[::1]/tags.json")
        }
    }

    @Test
    fun accepts_public_https_url() {
        assertEquals(
            "https://example.com/tags.json",
            TagDictSourceUrl.requirePublicHttpUrl("https://example.com/tags.json"),
        )
    }
}
