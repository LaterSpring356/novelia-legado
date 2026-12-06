// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.constant

object NoveliaCompliance {
    const val UpstreamLegadoUrl = "https://github.com/gedoor/legado"
    const val UpstreamMd3Url = "https://github.com/HapeLee/legado-with-MD3"

    private val ReleaseTag = Regex("""^(\d+)\.(\d+)\.(\d+)(?:-beta\.(\d+))?$""")

    fun sourceCodeUrl(repositoryUrl: String, versionName: String): String {
        val repository = repositoryUrl.trim().trimEnd('/')
        if (repository.isEmpty()) return ""
        return if (ReleaseTag.matches(versionName)) {
            "$repository/tree/$versionName"
        } else {
            repository
        }
    }

    fun releasesUrl(repositoryUrl: String): String {
        val repository = repositoryUrl.trim().trimEnd('/')
        return if (repository.isEmpty()) "" else "$repository/releases"
    }

    fun isNewerVersion(candidate: String, current: String): Boolean {
        val candidateVersion = parseVersion(candidate) ?: return false
        val currentVersion = parseVersion(current) ?: return false
        if (candidateVersion.major != currentVersion.major) {
            return candidateVersion.major > currentVersion.major
        }
        if (candidateVersion.minor != currentVersion.minor) {
            return candidateVersion.minor > currentVersion.minor
        }
        if (candidateVersion.patch != currentVersion.patch) {
            return candidateVersion.patch > currentVersion.patch
        }
        if (candidateVersion.beta == null) return currentVersion.beta != null
        if (currentVersion.beta == null) return false
        return candidateVersion.beta > currentVersion.beta
    }

    private data class ParsedVersion(
        val major: Int,
        val minor: Int,
        val patch: Int,
        val beta: Int?,
    )

    private fun parseVersion(value: String): ParsedVersion? {
        val match = ReleaseTag.matchEntire(value.trim()) ?: return null
        return ParsedVersion(
            major = match.groupValues[1].toIntOrNull() ?: return null,
            minor = match.groupValues[2].toIntOrNull() ?: return null,
            patch = match.groupValues[3].toIntOrNull() ?: return null,
            beta = match.groupValues[4].takeIf { it.isNotEmpty() }?.toIntOrNull(),
        )
    }
}
