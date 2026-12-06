package io.novelia.app.data.tagdict

import okhttp3.HttpUrl.Companion.toHttpUrl

object TagDictSourceUrl {

    private val githubBlob = Regex(
        """^https?://(?:www\.)?github\.com/([^/]+)/([^/]+)/blob/(.+)$""",
        RegexOption.IGNORE_CASE,
    )

    fun toDownloadUrl(raw: String): String {
        val trimmed = raw.trim()
        val match = githubBlob.matchEntire(trimmed) ?: return trimmed
        val owner = match.groupValues[1]
        val repo = match.groupValues[2]
        val rest = match.groupValues[3]
        return "https://raw.githubusercontent.com/$owner/$repo/$rest"
    }

    fun requirePublicHttpUrl(raw: String): String {
        val candidate = toDownloadUrl(raw)
        if (candidate.isBlank()) {
            throw IllegalArgumentException("词典源 URL 不能为空")
        }
        val httpUrl = runCatching { candidate.toHttpUrl() }.getOrElse {
            throw IllegalArgumentException("词典源 URL 无效")
        }
        val scheme = httpUrl.scheme.lowercase()
        if (scheme != "http" && scheme != "https") {
            throw IllegalArgumentException("词典源仅支持 http/https")
        }
        val host = httpUrl.host.lowercase()
        if (isBlockedHost(host)) {
            throw IllegalArgumentException("词典源不能指向本地或内网地址")
        }
        return httpUrl.toString()
    }

    private fun isBlockedHost(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".localhost") || host == "0.0.0.0") {
            return true
        }
        if (host == "::1" || host == "[::1]") return true
        val ipv4 = parseIpv4(host) ?: return false
        val first = ipv4[0]
        val second = ipv4[1]
        return when {
            first == 127 -> true
            first == 10 -> true
            first == 0 -> true
            first == 169 && second == 254 -> true
            first == 192 && second == 168 -> true
            first == 172 && second in 16..31 -> true
            first == 100 && second in 64..127 -> true
            else -> false
        }
    }

    private fun parseIpv4(host: String): IntArray? {
        val parts = host.split('.')
        if (parts.size != 4) return null
        val values = IntArray(4)
        parts.forEachIndexed { index, part ->
            val value = part.toIntOrNull() ?: return null
            if (value !in 0..255) return null
            values[index] = value
        }
        return values
    }
}
