package io.novelia.app.utils

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private val IPV4_REGEX = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")

fun isPublicHttpUrl(raw: String): Boolean {
    val url = raw.trim().toHttpUrlOrNull() ?: return false
    if (url.scheme != "http" && url.scheme != "https") return false
    val host = url.host.trim().trim('.').lowercase()
    if (host.isEmpty()) return false
    if (host == "localhost" || host.endsWith(".localhost")) return false
    if (host == "0.0.0.0") return false
    if (host.contains(':')) return isPublicIpv6(host)
    val ipv4 = parseIpv4(host)
    if (ipv4 != null) return isPublicIpv4(ipv4)
    return when {
        host.endsWith(".local") ||
            host.endsWith(".internal") ||
            host.endsWith(".intranet") ||
            host.endsWith(".lan") ||
            host.endsWith(".home") ||
            host.endsWith(".corp") -> false
        else -> true
    }
}

private fun parseIpv4(host: String): IntArray? {
    val match = IPV4_REGEX.matchEntire(host) ?: return null
    val octets = IntArray(4)
    for (index in 0..3) {
        val value = match.groupValues[index + 1].toInt()
        if (value > 255) return null
        octets[index] = value
    }
    return octets
}

private fun isPublicIpv4(octets: IntArray): Boolean {
    val first = octets[0]
    val second = octets[1]
    return when {
        first == 0 -> false
        first == 10 -> false
        first == 127 -> false
        first == 169 && second == 254 -> false
        first == 172 && second in 16..31 -> false
        first == 192 && second == 168 -> false
        first == 100 && second in 64..127 -> false
        first == 192 && second == 0 && octets[2] == 2 -> false
        first == 198 && second == 51 && octets[2] == 100 -> false
        first == 203 && second == 0 && octets[2] == 113 -> false
        first >= 224 -> false
        else -> true
    }
}

private fun isPublicIpv6(host: String): Boolean {
    if (host == "::1" || host == "::") return false
    if (host.startsWith("fe8") || host.startsWith("fe9") ||
        host.startsWith("fea") || host.startsWith("feb")
    ) {
        return false
    }
    val head = host.substringBefore(':')
    if (head.length >= 2) {
        val prefix = head.take(2).toIntOrNull(16)
        if (prefix != null && prefix and 0xfe == 0xfc) return false
    }
    if (host.startsWith("::ffff:")) {
        val mapped = host.removePrefix("::ffff:")
        val ipv4 = parseIpv4(mapped) ?: return false
        return isPublicIpv4(ipv4)
    }
    return true
}
